package at.techbee.spectacled.screens.core.data.ai

import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.core.data.claude.KtorRemoteClaudeDataSource
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * The shared client doesn't fail on error statuses, so each AI data source has to notice them
 * itself and pass the server's reason on - otherwise a wrong key or model only shows "no text".
 */
class AiErrorResponseTest {

    private fun client(status: HttpStatusCode, body: String) = HttpClient(MockEngine) {
        // Like the real client: per-request timeouts need HttpTimeout, the JSON bodies ContentNegotiation.
        install(HttpTimeout)
        install(ContentNegotiation) { json() }
        engine {
            addHandler {
                respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
            }
        }
    }

    private suspend fun AiDeriveEntriesDataSource.failureDetails(): String? {
        val result = deriveEntries("buy milk", SpectacledVariant.TASKS, createSubtasks = false, existingCategories = emptyList())
        return assertIs<AiDeriveEntriesResult.Failed>(result).details
    }

    @Test
    fun openAi_unauthorized_reportsApiMessage() = runTest {
        val body = """{"error":{"message":"Incorrect API key provided","type":"invalid_request_error","code":"invalid_api_key"}}"""
        val dataSource = OpenAiCompatibleDataSource(client(HttpStatusCode.Unauthorized, body), "https://api.openai.com", "gpt-5-mini", "sk-wrong")
        assertEquals("HTTP 401: Incorrect API key provided", dataSource.failureDetails())
    }

    @Test
    fun ollama_stringError_reportsMessage() = runTest {
        val body = """{"error":"model \"llama9\" not found, try pulling it first"}"""
        val dataSource = OpenAiCompatibleDataSource(client(HttpStatusCode.NotFound, body), "http://localhost:11434", "llama9", null)
        assertEquals("HTTP 404: model \"llama9\" not found, try pulling it first", dataSource.failureDetails())
    }

    @Test
    fun nonJsonError_fallsBackToBody() = runTest {
        val dataSource = OpenAiCompatibleDataSource(client(HttpStatusCode.BadGateway, "Bad Gateway"), "http://localhost:11434", "llama3.2", null)
        assertEquals("HTTP 502: Bad Gateway", dataSource.failureDetails())
    }

    @Test
    fun claude_error_reportsApiMessage() = runTest {
        val body = """{"type":"error","error":{"type":"not_found_error","message":"model: claude-sonet-5"}}"""
        val dataSource = KtorRemoteClaudeDataSource(client(HttpStatusCode.NotFound, body), "https://api.anthropic.com", "claude-sonet-5", "sk-ant")
        assertEquals("HTTP 404: model: claude-sonet-5", dataSource.failureDetails())
    }
}
