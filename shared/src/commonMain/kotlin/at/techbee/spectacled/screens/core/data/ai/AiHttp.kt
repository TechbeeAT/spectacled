package at.techbee.spectacled.screens.core.data.ai

import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/**
 * Time an AI request may take. Far above the shared client's 30 s: models answer only once they
 * are done, and reasoning models (gpt-5-*, Claude with long input) or a local model on modest
 * hardware routinely need more than a minute before the first byte arrives.
 */
const val AI_REQUEST_TIMEOUT_MILLIS = 180_000L

/** Overrides the shared client's timeouts for one AI request, see [AI_REQUEST_TIMEOUT_MILLIS]. */
fun HttpRequestBuilder.aiRequestTimeout() = timeout {
    requestTimeoutMillis = AI_REQUEST_TIMEOUT_MILLIS
    socketTimeoutMillis = AI_REQUEST_TIMEOUT_MILLIS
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
