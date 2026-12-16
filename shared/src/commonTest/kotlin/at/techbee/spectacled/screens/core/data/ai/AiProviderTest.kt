package at.techbee.spectacled.screens.core.data.ai

import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.core.data.CLAUDE_MODEL
import at.techbee.spectacled.screens.core.data.CLAUDE_USER_API_KEY
import at.techbee.spectacled.screens.core.data.OPENAI_API_KEY
import at.techbee.spectacled.screens.core.data.OPENAI_BASE_URL
import at.techbee.spectacled.screens.core.data.OPENAI_MODEL
import at.techbee.spectacled.screens.core.data.UserAppPreferencesStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AiProviderTest {

    private class InMemoryStore : UserAppPreferencesStore {
        val values = mutableMapOf<String, String>()
        override val variant = SpectacledVariant.NOTES
        override fun save(key: String, value: String) { values[key] = value }
        override fun saveEncrypted(key: String, value: String) { values[key] = value }
        override fun load(key: String): String? = values[key]
        override fun loadAsFlow(key: String): Flow<String?> = flowOf(values[key])
        override fun remove(key: String) { values.remove(key) }
    }

    @Test
    fun everyProviderStoresUnderItsOwnKeys() {
        val keys = AiProvider.entries.flatMap { listOfNotNull(it.baseUrlPrefKey, it.modelPrefKey, it.apiKeyPrefKey) }
        assertEquals(keys.size, keys.toSet().size, "Two providers share a preference key: $keys")
    }

    @Test
    fun existingPreferenceKeysAreKept() {
        // Existing installs have their settings stored under these keys.
        assertEquals(CLAUDE_MODEL, AiProvider.CLAUDE.modelPrefKey)
        assertEquals(CLAUDE_USER_API_KEY, AiProvider.CLAUDE.apiKeyPrefKey)
        assertEquals(OPENAI_BASE_URL, AiProvider.OPENAI_COMPATIBLE.baseUrlPrefKey)
        assertEquals(OPENAI_MODEL, AiProvider.OPENAI_COMPATIBLE.modelPrefKey)
        assertEquals(OPENAI_API_KEY, AiProvider.OPENAI_COMPATIBLE.apiKeyPrefKey)
    }

    @Test
    fun hostedProvidersAreConsistent() {
        AiProvider.entries.filter { it.fixedBaseUrl != null }.forEach { provider ->
            val default = provider.defaultModel
            assertTrue(default != null && default in provider.knownModels, "$provider: default model must be a known model")
            assertTrue(provider.apiKeyRequired, "$provider: hosted providers need an API key")
        }
    }

    @Test
    fun switchingProviderKeepsOtherProvidersSettings() {
        val store = InMemoryStore()
        store.setAiApiKey(AiProvider.CLAUDE, "sk-ant")
        store.setAiApiKey(AiProvider.CHATGPT, "sk-openai")
        store.setAiBaseUrl(AiProvider.OPENAI_COMPATIBLE, "http://localhost:11434")
        store.setAiModel(AiProvider.OPENAI_COMPATIBLE, "llama3.2")

        store.aiProvider = AiProvider.OPENAI_COMPATIBLE
        store.aiProvider = AiProvider.CLAUDE

        assertEquals("sk-ant", store.getAiApiKey(AiProvider.CLAUDE))
        assertEquals("sk-openai", store.getAiApiKey(AiProvider.CHATGPT))
        assertEquals("http://localhost:11434", store.getAiBaseUrl(AiProvider.OPENAI_COMPATIBLE))
        assertEquals("llama3.2", store.getAiModel(AiProvider.OPENAI_COMPATIBLE))
        assertNull(store.getAiApiKey(AiProvider.OPENAI_COMPATIBLE))
    }

    @Test
    fun blankModelFallsBackToDefault() {
        val store = InMemoryStore()
        store.setAiModel(AiProvider.CHATGPT, "gpt-custom")
        store.setAiModel(AiProvider.CHATGPT, "  ")
        assertNull(store.getAiModel(AiProvider.CHATGPT))
        assertEquals(AiProvider.CHATGPT.defaultModel, AiProvider.CHATGPT.resolveModel(store.getAiModel(AiProvider.CHATGPT)))
        assertEquals("gpt-custom", AiProvider.CHATGPT.resolveModel("gpt-custom"))
    }

    @Test
    fun isConfigured() {
        assertFalse(AiProvider.DISABLED.isConfigured(null, null, null))

        assertFalse(AiProvider.CLAUDE.isConfigured(null, null, null))
        assertTrue(AiProvider.CLAUDE.isConfigured(null, null, "key"))

        assertFalse(AiProvider.OPENAI_COMPATIBLE.isConfigured("http://localhost:11434", null, null))
        assertFalse(AiProvider.OPENAI_COMPATIBLE.isConfigured(null, "llama3.2", null))
        assertTrue(AiProvider.OPENAI_COMPATIBLE.isConfigured("http://localhost:11434", "llama3.2", null))
    }
}
