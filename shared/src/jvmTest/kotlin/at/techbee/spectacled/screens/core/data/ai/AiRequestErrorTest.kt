package at.techbee.spectacled.screens.core.data.ai

import at.techbee.spectacled.SpectacledVariant
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * The browser engines report network failures (blocked, CORS, offline) as kotlin.Error, not as an
 * Exception. Both data sources must turn that into Failed instead of letting it escape, which left
 * the UI processing forever. JVM only: the Failed path resolves a string resource, which the JS/Wasm
 * browser test runs can't load.
 */
class AiRequestErrorTest {

    private fun failingClient() = HttpClient(MockEngine) {
        install(ContentNegotiation) { json() }
        engine { addHandler { throw Error("Fail to fetch") } }
    }

    @Test
    fun openAiCompatible_errorThrownByEngine_returnsFailed() = runTest {
        val result = OpenAiCompatibleDataSource(failingClient(), "http://192.168.1.17:11434", "llama3.2", null)
            .deriveEntries("buy milk", SpectacledVariant.TASKS, createSubtasks = false, existingCategories = emptyList())

        assertEquals("Fail to fetch", assertIs<AiDeriveEntriesResult.Failed>(result).details)
    }

    @Test
    fun claude_errorThrownByEngine_returnsFailed() = runTest {
        val result = KtorRemoteClaudeDataSource(failingClient(), "https://api.anthropic.com", "claude-sonnet-5", "sk-ant")
            .deriveEntries("buy milk", SpectacledVariant.TASKS, createSubtasks = false, existingCategories = emptyList())

        assertEquals("Fail to fetch", assertIs<AiDeriveEntriesResult.Failed>(result).details)
    }
}
