package at.techbee.spectacled.screens.core.data.ai

import at.techbee.spectacled.SpectacledVariant
import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.jetbrains.compose.resources.getString
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.ai_response_failed
import spectacled.shared.generated.resources.ai_response_no_text
import kotlin.coroutines.cancellation.CancellationException

/**
 * Derives entries via any server that speaks the OpenAI `POST /v1/chat/completions` API - i.e. an
 * open-source model the user runs themselves (Ollama, LM Studio, llama.cpp server, LocalAI, ...).
 * Fits the app's self-hosting ethos and works on every platform since it is plain HTTP over the
 * [HttpClient] it is given - in the app the proxy-free [AiHttpClient].
 *
 * [baseUrl] is the server root, e.g. `http://localhost:11434`; `/v1/chat/completions` is appended.
 * [model] is the served model name, e.g. `llama3.2`. [apiKey] is optional - sent as a bearer token
 * only when non-blank (Ollama needs none; some servers do).
 *
 * Also backs the hosted [AiProvider.CHATGPT], with [baseUrl] set to its fixed base URL.
 */
class OpenAiCompatibleDataSource(
    private val client: HttpClient,
    private val baseUrl: String,
    private val model: String,
    private val apiKey: String?,
) : AiDeriveEntriesDataSource {

    override suspend fun deriveEntries(
        rawText: String,
        variant: SpectacledVariant,
        createSubtasks: Boolean,
        existingCategories: List<String>,
    ): AiDeriveEntriesResult {

        val prompt = buildDeriveEntriesPrompt(rawText, variant, createSubtasks, existingCategories)
        // Default a scheme-less base URL to http:// - local model servers (Ollama, LM Studio, ...)
        // serve plaintext HTTP, and without a scheme the request would otherwise be sent as https,
        // failing the TLS handshake ("Unable to parse TLS packet header"). An explicit https:// is
        // kept as-is for anyone fronting their server with TLS.
        val normalizedBaseUrl = when {
            baseUrl.startsWith("http://", ignoreCase = true) -> baseUrl
            baseUrl.startsWith("https://", ignoreCase = true) -> baseUrl
            else -> "http://$baseUrl"
        }
        val endpoint = normalizedBaseUrl.trimEnd('/') + "/v1/chat/completions"

        return try {
            val httpResponse = client.post(endpoint) {
                contentType(ContentType.Application.Json)
                if (!apiKey.isNullOrBlank()) header(HttpHeaders.Authorization, "Bearer $apiKey")
                setBody(buildJsonObject {
                    put("model", model)
                    put("stream", false)
                    // Ask servers that support it to constrain output to a JSON object. Servers that
                    // ignore the hint still work: parseDerivedEntries() extracts the JSON defensively.
                    putJsonObject("response_format") { put("type", "json_object") }
                    putJsonArray("messages") {
                        addJsonObject {
                            put("role", "user")
                            put("content", prompt)
                        }
                    }
                })
            }
            // The shared client doesn't fail on error statuses, and an error body would decode into
            // an empty choices list - so check first and pass the server's reason on.
            if (!httpResponse.status.isSuccess())
                return AiDeriveEntriesResult.Failed(
                    message = getString(Res.string.ai_response_failed),
                    details = httpResponse.aiErrorDetails()
                )
            val response = httpResponse.body<OpenAiChatResponseDto>()

            val text = response.choices.firstOrNull()?.message?.content
                ?: return AiDeriveEntriesResult.Failed(getString(Res.string.ai_response_no_text))

            AiDeriveEntriesResult.Success(parseDerivedEntries(text))

        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // Throwable, not Exception: the browser engines report network failures as
            // kotlin.Error ("Fail to fetch"), which would otherwise escape and leave the UI processing.
            Napier.e("AI derive-entries request (OpenAI-compatible) failed", e)
            AiDeriveEntriesResult.Failed(
                message = getString(Res.string.ai_response_failed),
                details = e.message
            )
        }
    }
}

@Serializable
data class OpenAiChatResponseDto(
    @SerialName("choices") val choices: List<OpenAiChoiceDto> = emptyList()
)

@Serializable
data class OpenAiChoiceDto(
    @SerialName("message") val message: OpenAiMessageDto? = null
)

@Serializable
data class OpenAiMessageDto(
    @SerialName("content") val content: String? = null
)
