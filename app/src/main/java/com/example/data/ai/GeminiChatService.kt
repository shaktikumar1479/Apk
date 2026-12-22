package com.example.data.ai

import android.util.Log
import com.example.data.model.ChatMessage
import com.example.data.model.MessageRole
import com.example.data.model.PersonaPreset
import com.example.data.model.ResponseLength
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiChatService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class StreamResult(
    val fullText: String,
    val modelUsed: String,
)

class GeminiChatService {

    private fun buildSystemInstruction(
        persona: PersonaPreset,
        responseLength: ResponseLength,
        customInstructions: String,
    ): Content = content {
        val sb = StringBuilder()
        sb.appendLine(persona.systemPrompt)
        sb.appendLine()
        sb.appendLine(responseLength.instruction)
        sb.appendLine("Use clean Markdown formatting when helpful (short headings, bold highlights, bullet lists, and fenced code blocks with language labels).")
        val custom = customInstructions.trim()
        if (custom.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("User preference instructions:")
            sb.appendLine(custom)
        }
        text(sb.toString())
    }

    private fun createModel(
        modelName: String,
        thinkingLevel: ThinkingLevel,
        systemInstruction: Content,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                this.thinkingLevel = thinkingLevel
            }
        },
        systemInstruction = systemInstruction,
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    suspend fun streamReply(
        history: List<ChatMessage>,
        userPrompt: String,
        persona: PersonaPreset,
        responseLength: ResponseLength,
        customInstructions: String,
        onChunk: (accumulatedText: String, modelUsed: String) -> Unit,
    ): StreamResult {
        val sysInstruction = buildSystemInstruction(persona, responseLength, customInstructions)
        val sdkHistory = history.map { msg ->
            content(if (msg.role == MessageRole.MODEL) "model" else "user") {
                text(msg.text)
            }
        }

        val primary by lazy {
            // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; use LOW.
            createModel(PRIMARY_MODEL, ThinkingLevel.LOW, sysInstruction)
        }
        val fallback by lazy {
            createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sysInstruction)
        }

        suspend fun executeOn(model: GenerativeModel, modelName: String): StreamResult {
            val chat = model.startChat(history = sdkHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString(), modelName)
                }
            }
            return StreamResult(accumulated.toString(), modelName)
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                executeOn(primary, PRIMARY_MODEL)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back to $FALLBACK_MODEL", e)
        }

        return withTimeout(FALLBACK_TIMEOUT_MS) {
            executeOn(fallback, FALLBACK_MODEL)
        }
    }
}
