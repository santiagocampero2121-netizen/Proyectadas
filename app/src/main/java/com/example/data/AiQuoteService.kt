package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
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
import org.json.JSONObject

private const val TAG = "AiQuoteService"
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

data class GeneratedQuote(
    val text: String,
    val reflection: String,
    val question: String,
    val emotion: String
)

class AiQuoteService {
    private val quoteSchema = Schema.obj(
        properties = mapOf(
            "quote" to Schema.string(
                description = "Una frase triste de desamor profunda y original en español, de 1 a 2 oraciones, sin comillas externas."
            ),
            "reflection" to Schema.string(
                description = "Reflexión breve y serena en español (2 a 3 oraciones) que profundice en el significado humano de la frase."
            ),
            "question" to Schema.string(
                description = "Una sola pregunta introspectiva y respetuosa que invite a pensar en silencio."
            ),
            "emotion" to Schema.string(
                description = "Una sola palabra emocional en español: Silencio, Nostalgia, Despedida, Olvido, Herida o Aceptación."
            )
        )
    )

    private val systemPrompt = content {
        text(
            """
            Eres un escritor literario en español especializado en reflexiones sobre el desamor, la nostalgia y el duelo emocional.
            Tu tono es sobrio, íntimo, honesto y profundamente poético, nunca cursi, nunca melodramático ni lleno de clichés.
            Escribe frases que hagan detenerse a pensar en silencio, con imágenes cotidianas y verdades humanas universales.
            No uses hashtags, emojis ni nombres de autores falsos.
            Mantén el respeto por la vida y el bienestar emocional: habla de pérdida, memoria, silencio y sanación honesta, nunca de autolesión ni desesperanza extrema.
            """.trimIndent()
        )
    }

    private fun createConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = quoteSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        // gemini-4-hydrogen requires ThinkingLevel.LOW or higher (never MINIMAL).
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = createConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = createConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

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

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateQuote(emotion: QuoteEmotion, userContext: String): GeneratedQuote {
        val contextPart = if (userContext.isNotBlank()) {
            "El usuario comparte este sentir personal: \"${userContext.trim()}\"."
        } else {
            "Inspírate en los pequeños silencios y gestos cotidianos después de una ruptura."
        }

        val prompt = """
            Genera una frase inédita de desamor profundo en español centrada en la emoción "${emotion.label}".
            $contextPart
            Hazla memorable, distinta a cualquier frase común, que deje al lector pensando largo rato.
            Responde estrictamente en JSON según el esquema configurado.
        """.trimIndent()

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("La respuesta llegó vacía. Intenta de nuevo.")
        }

        val json = JSONObject(jsonString)
        return GeneratedQuote(
            text = json.getString("quote").trim().trim('“', '”', '"'),
            reflection = json.getString("reflection").trim(),
            question = json.getString("question").trim(),
            emotion = json.optString("emotion", emotion.label).trim().ifBlank { emotion.label }
        )
    }
}
