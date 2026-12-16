package at.techbee.spectacled.screens.core.data.ai

import at.techbee.spectacled.screens.core.data.HttpClientFactory
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/**
 * Time an AI request may take. Far above the shared client's 30 s: models answer only once they
 * are done, and reasoning models (OpenAI's, Claude with long input) or a local model on modest
 * hardware routinely need more than a minute before the first byte arrives.
 */
const val AI_REQUEST_TIMEOUT_MILLIS = 180_000L

/**
 * The [HttpClient] for AI requests, kept apart from the shared one that CalDAV uses.
 *
 * It never goes through the web build's CORS proxy: the user's API key and the text they paste go
 * only to the provider they chose, and a custom endpoint on `localhost` or in the LAN stays reachable
 * (a remote proxy would resolve those against itself). In the browser this needs the provider to
 * allow cross-origin requests - Anthropic does with the `anthropic-dangerous-direct-browser-access`
 * header, OpenAI does, and local servers do once configured (e.g. `OLLAMA_ORIGINS`).
 *
 * A wrapper type rather than a named Koin binding, so constructor injection stays by type.
 */
class AiHttpClient(val client: HttpClient) {
    companion object {
        fun create(engine: HttpClientEngine) = AiHttpClient(
            HttpClientFactory.create(
                engine = engine,
                proxyUrlProvider = { null },
                requestTimeoutMillis = AI_REQUEST_TIMEOUT_MILLIS,
                socketTimeoutMillis = AI_REQUEST_TIMEOUT_MILLIS,
            )
        )
    }
}

/**
 * Describes a failed AI response for the user, e.g. `HTTP 401: Incorrect API key provided`.
 *
 * Reads the error message from the body where the server sends one: Anthropic and OpenAI send
 * `{"error": {"message": "..."}}`, Ollama and some other servers `{"error": "..."}`. Anything else
 * falls back to the start of the raw body, or the status description.
 */
suspend fun HttpResponse.aiErrorDetails(): String {
    val body = runCatching { bodyAsText() }.getOrNull().orEmpty()
    val message = runCatching {
        when (val error = Json.parseToJsonElement(body).jsonObject["error"]) {
            is JsonObject -> (error["message"] as? JsonPrimitive)?.contentOrNull
            is JsonPrimitive -> error.contentOrNull
            else -> null
        }
    }.getOrNull()
    val reason = message?.takeIf { it.isNotBlank() }
        ?: body.trim().take(300).ifBlank { status.description }
    return "HTTP ${status.value}: $reason"
}
