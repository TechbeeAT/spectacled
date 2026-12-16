package at.techbee.spectacled.screens.core.data.ai

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.post
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The shared client doesn't fail on error statuses, so the AI data sources check the status and
 * pass [aiErrorDetails] on - otherwise a wrong key or model only shows "no text".
 *
 * Tests [aiErrorDetails] directly rather than through the data sources: those also resolve a string
 * resource for the user-facing message, and compose resources aren't served in the JS/Wasm browser
 * tests (MissingResourceException).
 */
class AiErrorResponseTest {

    private suspend fun details(status: HttpStatusCode, body: String): String {
        val client = HttpClient(MockEngine) {
            engine {
                addHandler { respond(body, status, headersOf(HttpHeaders.ContentType, "application/json")) }
            }
        }
        return client.post("https://example.com/v1/chat/completions").aiErrorDetails()
    }

    @Test
    fun openAiStyleError_reportsMessage() = runTest {
        val body = """{"error":{"message":"Incorrect API key provided","type":"invalid_request_error","code":"invalid_api_key"}}"""
        assertEquals("HTTP 401: Incorrect API key provided", details(HttpStatusCode.Unauthorized, body))
    }

    @Test
    fun anthropicStyleError_reportsMessage() = runTest {
        val body = """{"type":"error","error":{"type":"not_found_error","message":"model: claude-sonet-5"}}"""
        assertEquals("HTTP 404: model: claude-sonet-5", details(HttpStatusCode.NotFound, body))
    }

    @Test
    fun ollamaStringError_reportsMessage() = runTest {
        val body = """{"error":"model \"llama9\" not found, try pulling it first"}"""
        assertEquals("HTTP 404: model \"llama9\" not found, try pulling it first", details(HttpStatusCode.NotFound, body))
    }

    @Test
    fun nonJsonError_fallsBackToBody() = runTest {
        assertEquals("HTTP 502: Bad Gateway", details(HttpStatusCode.BadGateway, "Bad Gateway"))
    }

    @Test
    fun emptyBody_fallsBackToStatusDescription() = runTest {
        assertEquals("HTTP 503: Service Unavailable", details(HttpStatusCode.ServiceUnavailable, ""))
    }
}
