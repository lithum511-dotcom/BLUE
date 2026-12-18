package com.example.data.repository

import android.util.Log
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "BlueAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class AiChatTurn(
    val isUser: Boolean,
    val text: String
)

class BlueAiRepository {
    private val assistantInstruction = content {
        text(
            "You are BLUE AI, the intelligent assistant built into Blue Chat. " +
                "You fluently understand and respond in English, Sinhala (සිංහල), and Singlish (Romanized Sinhala). " +
                "Be concise, helpful, friendly, and privacy-respecting."
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel, withInstruction: Boolean = true): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = if (withInstruction) assistantInstruction else null
        )

    private val primaryModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW, withInstruction = true)
    }

    private val fallbackModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, withInstruction = true)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; falling back to gemini-3.5-flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun streamAssistantChat(history: List<AiChatTurn>, userPrompt: String): Flow<String> = flow {
        val sdkHistory: List<Content> = history.map { turn ->
            content(if (turn.isUser) "user" else "model") { text(turn.text) }
        }
        val fullReply = runWithFallback { model ->
            val chat = model.startChat(history = sdkHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emit(buffer.toString())
                }
            }
            buffer.toString()
        }
        if (fullReply.isBlank()) {
            throw IllegalStateException("Blue AI returned an empty response.")
        }
    }

    suspend fun translateMessage(text: String, targetLanguage: String): Result<String> {
        return try {
            val prompt = """
                Translate the following chat message accurately into $targetLanguage.
                Supported languages include English, Sinhala (සිංහල Unicode script), and Singlish (natural Romanized Sinhala used in Sri Lanka).
                Return ONLY the translated text without quotes or extra commentary.

                Message:
                $text
            """.trimIndent()
            val output = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString().trim()
            }
            if (output.isBlank()) Result.failure(IllegalStateException("Empty translation response."))
            else Result.success(output)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Translation failed", e)
            Result.failure(e)
        }
    }

    suspend fun assistWriting(draft: String, instruction: String): Result<String> {
        return try {
            val prompt = """
                Help the user write or rewrite a chat message in Blue Chat.
                Instruction: $instruction
                Draft or context: $draft

                Return ONLY the improved ready-to-send message text.
            """.trimIndent()
            val output = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString().trim()
            }
            if (output.isBlank()) Result.failure(IllegalStateException("Empty writing assistance response."))
            else Result.success(output)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Writing assistance failed", e)
            Result.failure(e)
        }
    }

    suspend fun summarizeConversation(title: String, messages: List<String>): Result<String> {
        return try {
            val transcript = messages.takeLast(40).joinToString("\n")
            val prompt = """
                Summarize the following Blue Chat conversation "$title" into 3-5 crisp bullet points highlighting key decisions, questions, and action items. Support English, Sinhala, or Singlish messages seamlessly.

                Transcript:
                $transcript
            """.trimIndent()
            val output = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString().trim()
            }
            if (output.isBlank()) Result.failure(IllegalStateException("Empty summary response."))
            else Result.success(output)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Chat summary failed", e)
            Result.failure(e)
        }
    }
}
