package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ai.GeminiChatService
import com.example.data.local.ConversationEntity
import com.example.data.local.SettingsStore
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSettings
import com.example.data.model.GenerationState
import com.example.data.model.MessageRole
import com.example.data.model.PersonaPreset
import com.example.data.repository.ChatRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ChatViewModel"

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val repository: ChatRepository,
    private val settingsStore: SettingsStore,
    private val aiService: GeminiChatService = GeminiChatService(),
) : ViewModel() {

    private val _settings = MutableStateFlow(settingsStore.load())
    val settings: StateFlow<ChatSettings> = _settings.asStateFlow()

    private val _activeConversationId = MutableStateFlow<Long?>(null)
    val activeConversationId: StateFlow<Long?> = _activeConversationId.asStateFlow()

    private val _activePersona = MutableStateFlow(_settings.value.defaultPersona)
    val activePersona: StateFlow<PersonaPreset> = _activePersona.asStateFlow()

    private val _composerText = MutableStateFlow("")
    val composerText: StateFlow<String> = _composerText.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _generationState = MutableStateFlow<GenerationState>(GenerationState.Idle)
    val generationState: StateFlow<GenerationState> = _generationState.asStateFlow()

    private var activeGenerationJob: Job? = null

    val conversations: StateFlow<List<ConversationEntity>> = combine(
        repository.conversations,
        _searchQuery,
    ) { list, query ->
        val q = query.trim()
        if (q.isEmpty()) list
        else list.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.lastSnippet.contains(q, ignoreCase = true)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val allConversationCount: StateFlow<Int> = combine(
        repository.conversations,
        flowOf(Unit),
    ) { list, _ -> list.size }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0,
    )

    val messages: StateFlow<List<ChatMessage>> = _activeConversationId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList())
            else repository.observeMessages(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    fun updateComposerText(text: String) {
        _composerText.value = text
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun startNewChat() {
        stopGeneration(persistPartial = true)
        _activeConversationId.value = null
        _activePersona.value = _settings.value.defaultPersona
        _composerText.value = ""
        _generationState.value = GenerationState.Idle
    }

    fun selectConversation(conversation: ConversationEntity) {
        if (_activeConversationId.value == conversation.id) return
        stopGeneration(persistPartial = true)
        _activeConversationId.value = conversation.id
        _activePersona.value = PersonaPreset.fromId(conversation.personaId)
        _generationState.value = GenerationState.Idle
    }

    fun selectPersona(persona: PersonaPreset) {
        _activePersona.value = persona
        val convId = _activeConversationId.value
        if (convId != null) {
            viewModelScope.launch {
                repository.updateConversationPersona(convId, persona)
            }
        }
    }

    fun updateSettings(newSettings: ChatSettings) {
        val personaChangedDefault = newSettings.defaultPersona != _settings.value.defaultPersona
        _settings.value = newSettings
        settingsStore.save(newSettings)
        if (_activeConversationId.value == null && personaChangedDefault) {
            _activePersona.value = newSettings.defaultPersona
        }
    }

    fun sendMessage(rawPrompt: String = _composerText.value) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty()) return
        if (_generationState.value is GenerationState.Thinking ||
            _generationState.value is GenerationState.Streaming
        ) {
            return
        }

        _composerText.value = ""
        val persona = _activePersona.value

        activeGenerationJob = viewModelScope.launch {
            val convId = _activeConversationId.value ?: run {
                val created = repository.createConversation(prompt, persona)
                _activeConversationId.value = created
                created
            }

            // Capture history BEFORE adding the new user turn
            val priorHistory = repository.getMessages(convId)
            repository.addMessage(
                conversationId = convId,
                role = MessageRole.USER,
                text = prompt,
                persona = persona,
            )

            runAiTurn(
                conversationId = convId,
                history = priorHistory,
                userPrompt = prompt,
                persona = persona,
            )
        }
    }

    fun retryLastError() {
        val state = _generationState.value
        if (state !is GenerationState.Error) return
        val convId = state.conversationId
        val prompt = state.retryPrompt ?: return

        activeGenerationJob = viewModelScope.launch {
            val allMessages = repository.getMessages(convId)
            val last = allMessages.lastOrNull()
            val history = if (last != null && last.role == MessageRole.USER && last.text == prompt) {
                allMessages.dropLast(1)
            } else {
                allMessages
            }
            runAiTurn(
                conversationId = convId,
                history = history,
                userPrompt = prompt,
                persona = _activePersona.value,
            )
        }
    }

    fun regenerateMessage(message: ChatMessage) {
        if (_generationState.value is GenerationState.Thinking ||
            _generationState.value is GenerationState.Streaming
        ) {
            return
        }
        activeGenerationJob = viewModelScope.launch {
            val allMessages = repository.getMessages(message.conversationId)
            val targetIdx = allMessages.indexOfFirst { it.id == message.id }
            if (targetIdx <= 0) return@launch
            val userMsg = allMessages[targetIdx - 1]
            if (userMsg.role != MessageRole.USER) return@launch

            val historyBeforeUser = allMessages.take(targetIdx - 1)
            repository.deleteMessagesFrom(message.conversationId, message.id)

            runAiTurn(
                conversationId = message.conversationId,
                history = historyBeforeUser,
                userPrompt = userMsg.text,
                persona = _activePersona.value,
            )
        }
    }

    fun editAndResend(message: ChatMessage, updatedText: String) {
        val trimmed = updatedText.trim()
        if (trimmed.isEmpty()) return
        stopGeneration(persistPartial = false)

        activeGenerationJob = viewModelScope.launch {
            val allMessages = repository.getMessages(message.conversationId)
            val targetIdx = allMessages.indexOfFirst { it.id == message.id }
            if (targetIdx < 0) return@launch
            val historyBefore = allMessages.take(targetIdx)
            repository.deleteMessagesFrom(message.conversationId, message.id)

            val persona = _activePersona.value
            repository.addMessage(
                conversationId = message.conversationId,
                role = MessageRole.USER,
                text = trimmed,
                persona = persona,
            )

            runAiTurn(
                conversationId = message.conversationId,
                history = historyBefore,
                userPrompt = trimmed,
                persona = persona,
            )
        }
    }

    fun stopGeneration(persistPartial: Boolean = true) {
        val currentState = _generationState.value
        activeGenerationJob?.cancel()
        activeGenerationJob = null

        if (persistPartial &&
            currentState is GenerationState.Streaming &&
            currentState.partialText.isNotBlank()
        ) {
            val convId = currentState.conversationId
            val partial = currentState.partialText
            val persona = currentState.persona
            val modelUsed = currentState.modelUsed
            viewModelScope.launch {
                repository.addMessage(
                    conversationId = convId,
                    role = MessageRole.MODEL,
                    text = partial,
                    persona = persona,
                    modelUsed = modelUsed,
                )
            }
        }
        _generationState.value = GenerationState.Idle
    }

    fun deleteConversation(id: Long) {
        viewModelScope.launch {
            if (_activeConversationId.value == id) {
                startNewChat()
            }
            repository.deleteConversation(id)
        }
    }

    fun clearAllConversations() {
        viewModelScope.launch {
            startNewChat()
            repository.deleteAllConversations()
        }
    }

    private suspend fun runAiTurn(
        conversationId: Long,
        history: List<ChatMessage>,
        userPrompt: String,
        persona: PersonaPreset,
    ) {
        _generationState.value = GenerationState.Thinking(conversationId)
        val currentSettings = _settings.value
        try {
            val result = aiService.streamReply(
                history = history,
                userPrompt = userPrompt,
                persona = persona,
                responseLength = currentSettings.responseLength,
                customInstructions = currentSettings.customInstructions,
                onChunk = { accumulated, modelUsed ->
                    _generationState.value = GenerationState.Streaming(
                        conversationId = conversationId,
                        partialText = accumulated,
                        persona = persona,
                        modelUsed = modelUsed,
                    )
                },
            )
            if (result.fullText.isNotBlank()) {
                repository.addMessage(
                    conversationId = conversationId,
                    role = MessageRole.MODEL,
                    text = result.fullText,
                    persona = persona,
                    modelUsed = result.modelUsed,
                )
                _generationState.value = GenerationState.Idle
            } else {
                _generationState.value = GenerationState.Error(
                    conversationId = conversationId,
                    message = "The model returned an empty response. Try rephrasing your prompt.",
                    retryPrompt = userPrompt,
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Chat generation timed out after fallback attempt", e)
            _generationState.value = GenerationState.Error(
                conversationId = conversationId,
                message = "Response timed out. Check your connection and try again.",
                retryPrompt = userPrompt,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Chat generation failed", e)
            val detail = e.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Couldn’t reach Gemini right now. Please try again."
            _generationState.value = GenerationState.Error(
                conversationId = conversationId,
                message = detail,
                retryPrompt = userPrompt,
            )
        } finally {
            activeGenerationJob = null
        }
    }

    class Factory(
        private val repository: ChatRepository,
        private val settingsStore: SettingsStore,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChatViewModel(repository, settingsStore) as T
        }
    }
}
