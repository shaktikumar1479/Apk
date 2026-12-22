package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.ChatMessage
import com.example.data.model.GenerationState
import com.example.data.model.MessageRole
import com.example.data.model.PersonaPreset
import com.example.ui.components.AssistantMessageCard
import com.example.ui.components.ComposerBar
import com.example.ui.components.ErrorBanner
import com.example.ui.components.HistoryDrawerContent
import com.example.ui.components.SettingsSheet
import com.example.ui.components.ThinkingIndicatorCard
import com.example.ui.components.UserMessageBubble
import com.example.ui.components.WelcomeScreen
import com.example.ui.components.presetIcon
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    modifier: Modifier = Modifier,
) {
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val totalConversationCount by viewModel.allConversationCount.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val activePersona by viewModel.activePersona.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val composerText by viewModel.composerText.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val generationState by viewModel.generationState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var showSettings by remember { mutableStateOf(false) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val activeTitle = remember(conversations, activeConversationId) {
        conversations.firstOrNull { it.id == activeConversationId }?.title
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        if (!isExpanded && drawerState.isOpen) {
            BackHandler {
                scope.launch { drawerState.close() }
            }
        }

        val drawerContent: @Composable () -> Unit = {
            HistoryDrawerContent(
                conversations = conversations,
                totalCount = totalConversationCount,
                activeConversationId = activeConversationId,
                searchQuery = searchQuery,
                onSearchChange = viewModel::updateSearchQuery,
                onNewChat = {
                    viewModel.startNewChat()
                    if (!isExpanded) scope.launch { drawerState.close() }
                },
                onSelectConversation = { conv ->
                    viewModel.selectConversation(conv)
                    if (!isExpanded) scope.launch { drawerState.close() }
                },
                onDeleteConversation = viewModel::deleteConversation,
                onClearAll = viewModel::clearAllConversations,
            )
        }

        val chatBody: @Composable () -> Unit = {
            ChatScaffold(
                title = activeTitle ?: stringResource(R.string.app_name),
                activePersona = activePersona,
                messages = messages,
                activeConversationId = activeConversationId,
                composerText = composerText,
                generationState = generationState,
                showMenuButton = !isExpanded,
                onOpenDrawer = { scope.launch { drawerState.open() } },
                onNewChat = viewModel::startNewChat,
                onOpenSettings = { showSettings = true },
                onSelectPersona = viewModel::selectPersona,
                onComposerChange = viewModel::updateComposerText,
                onSend = { viewModel.sendMessage() },
                onPickStarterPrompt = { viewModel.sendMessage(it) },
                onStop = { viewModel.stopGeneration(persistPartial = true) },
                onRetry = viewModel::retryLastError,
                onRegenerate = viewModel::regenerateMessage,
                onEditMessage = { editingMessage = it },
            )
        }

        if (isExpanded) {
            PermanentNavigationDrawer(
                drawerContent = {
                    PermanentDrawerSheet(
                        drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        drawerTonalElevation = 0.dp,
                    ) {
                        drawerContent()
                    }
                },
                content = chatBody,
            )
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        drawerContent()
                    }
                },
                content = chatBody,
            )
        }
    }

    if (showSettings) {
        SettingsSheet(
            currentSettings = settings,
            onSave = viewModel::updateSettings,
            onDismiss = { showSettings = false },
        )
    }

    val toEdit = editingMessage
    if (toEdit != null) {
        EditMessageDialog(
            initialText = toEdit.text,
            onDismiss = { editingMessage = null },
            onResend = { updated ->
                editingMessage = null
                viewModel.editAndResend(toEdit, updated)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatScaffold(
    title: String,
    activePersona: PersonaPreset,
    messages: List<ChatMessage>,
    activeConversationId: Long?,
    composerText: String,
    generationState: GenerationState,
    showMenuButton: Boolean,
    onOpenDrawer: () -> Unit,
    onNewChat: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectPersona: (PersonaPreset) -> Unit,
    onComposerChange: (String) -> Unit,
    onSend: () -> Unit,
    onPickStarterPrompt: (String) -> Unit,
    onStop: () -> Unit,
    onRetry: () -> Unit,
    onRegenerate: (ChatMessage) -> Unit,
    onEditMessage: (ChatMessage) -> Unit,
) {
    val isGenerating = generationState is GenerationState.Thinking ||
        generationState is GenerationState.Streaming
    val showThinking = generationState is GenerationState.Thinking &&
        generationState.conversationId == activeConversationId
    val streamingState = (generationState as? GenerationState.Streaming)
        ?.takeIf { it.conversationId == activeConversationId }
    val errorState = (generationState as? GenerationState.Error)
        ?.takeIf { it.conversationId == activeConversationId }

    var showPersonaMenu by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    LaunchedEffect(
        messages.size,
        streamingState?.partialText?.length,
        showThinking,
        errorState != null,
    ) {
        val total = messages.size +
            (if (showThinking || streamingState != null) 1 else 0) +
            (if (errorState != null) 1 else 0)
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                    navigationIcon = {
                        if (showMenuButton) {
                            IconButton(
                                onClick = onOpenDrawer,
                                modifier = Modifier.testTag("open_drawer_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Menu,
                                    contentDescription = stringResource(R.string.open_history),
                                )
                            }
                        }
                    },
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Box {
                                Surface(
                                    onClick = { showPersonaMenu = true },
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("topbar_persona_selector"),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    ) {
                                        Icon(
                                            imageVector = presetIcon(activePersona),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Text(
                                            text = activePersona.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = showPersonaMenu,
                                    onDismissRequest = { showPersonaMenu = false },
                                ) {
                                    PersonaPreset.entries.forEach { preset ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(
                                                        text = preset.label,
                                                        style = MaterialTheme.typography.labelLarge,
                                                    )
                                                    Text(
                                                        text = preset.shortDesc,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = presetIcon(preset),
                                                    contentDescription = null,
                                                    tint = if (preset == activePersona)
                                                        MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            },
                                            onClick = {
                                                showPersonaMenu = false
                                                onSelectPersona(preset)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    },
                    actions = {
                        if (messages.isNotEmpty() || activeConversationId != null) {
                            IconButton(
                                onClick = onNewChat,
                                modifier = Modifier.testTag("topbar_new_chat_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.new_chat),
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("open_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = stringResource(R.string.open_settings),
                            )
                        }
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.background.copy(alpha = 0.96f),
                tonalElevation = 0.dp,
            ) {
                ComposerBar(
                    text = composerText,
                    isGenerating = isGenerating,
                    onTextChange = onComposerChange,
                    onSend = onSend,
                    onStop = onStop,
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (messages.isEmpty() && !showThinking && streamingState == null && errorState == null) {
                WelcomeScreen(
                    activePersona = activePersona,
                    onSelectPersona = onSelectPersona,
                    onPickPrompt = onPickStarterPrompt,
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(top = 18.dp, bottom = 24.dp),
                ) {
                    itemsIndexed(
                        items = messages,
                        key = { _, msg -> msg.id },
                    ) { index, msg ->
                        if (msg.role == MessageRole.USER) {
                            UserMessageBubble(
                                message = msg,
                                onEditClick = { onEditMessage(msg) },
                            )
                        } else {
                            val canRegen = !isGenerating && index > 0 &&
                                messages[index - 1].role == MessageRole.USER
                            AssistantMessageCard(
                                text = msg.text,
                                persona = PersonaPreset.fromId(msg.personaId),
                                isStreaming = false,
                                modelUsed = msg.modelUsed,
                                onRegenerate = if (canRegen) {
                                    { onRegenerate(msg) }
                                } else null,
                            )
                        }
                    }

                    if (showThinking) {
                        item(key = "thinking_indicator") {
                            ThinkingIndicatorCard(persona = activePersona)
                        }
                    }

                    if (streamingState != null) {
                        item(key = "streaming_reply") {
                            AssistantMessageCard(
                                text = streamingState.partialText,
                                persona = streamingState.persona,
                                isStreaming = true,
                                modelUsed = streamingState.modelUsed,
                                onRegenerate = null,
                            )
                        }
                    }

                    if (errorState != null) {
                        item(key = "error_banner") {
                            ErrorBanner(
                                message = errorState.message,
                                canRetry = errorState.retryPrompt != null,
                                onRetry = onRetry,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.size(0.dp))
        }
    }
}

@Composable
private fun EditMessageDialog(
    initialText: String,
    onDismiss: () -> Unit,
    onResend: (String) -> Unit,
) {
    var draft by remember(initialText) { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_message_title)) },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                minLines = 2,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_message_input"),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onResend(draft) },
                enabled = draft.trim().isNotEmpty(),
                modifier = Modifier.testTag("confirm_edit_resend_button"),
            ) {
                Text(stringResource(R.string.resend))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
