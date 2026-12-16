package at.techbee.spectacled.screens.core.data.ai

import at.techbee.spectacled.SpectacledVariant
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * Only covers successful responses: the failure paths resolve a string resource, which the JS/Wasm
 * browser test runs can't load (see AiErrorResponseTest).
 */
class KtorRemoteClaudeDataSourceTest {

    private fun dataSource(responseBody: String) = KtorRemoteClaudeDataSource(
        client = HttpClient(MockEngine) {
            // Like the real client (HttpClientFactory): unknown response fields are ignored.
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            engine {
                addHandler { respond(responseBody, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json")) }
            }
        },
        baseUrl = "https://api.anthropic.com",
        model = "claude-sonnet-5",
        claudeUserApiKey = "sk-ant",
    )

    private suspend fun KtorRemoteClaudeDataSource.derive() =
        deriveEntries("buy milk", SpectacledVariant.TASKS, createSubtasks = false, existingCategories = emptyList())

    @Test
    fun thinkingBlockBeforeText_usesTextBlock() = runTest {
        // Current models think by default: an (empty, "omitted") thinking block comes before the answer.
        val body = """
            {
              "id": "msg_01", "type": "message", "role": "assistant", "model": "claude-sonnet-5",
              "content": [
                {"type": "thinking", "thinking": "", "signature": "EqQBCkYIBxgCKkB"},
                {"type": "text", "text": "{\"entries\":[{\"summary\":\"Buy milk\",\"subtasks\":[]}]}"}
              ],
              "stop_reason": "end_turn", "stop_sequence": null,
              "usage": {"input_tokens": 120, "output_tokens": 40}
            }
        """.trimIndent()

        val result = assertIs<AiDeriveEntriesResult.Success>(dataSource(body).derive())
        assertEquals(listOf("Buy milk"), result.entries.map { it.summary })
    }

    @Test
    fun textOnlyResponse_stillWorks() = runTest {
        val body = """{"content": [{"type": "text", "text": "{\"entries\":[{\"summary\":\"Call Anna\",\"subtasks\":[]}]}"}]}"""

        val result = assertIs<AiDeriveEntriesResult.Success>(dataSource(body).derive())
        assertEquals(listOf("Call Anna"), result.entries.map { it.summary })
    }
}
