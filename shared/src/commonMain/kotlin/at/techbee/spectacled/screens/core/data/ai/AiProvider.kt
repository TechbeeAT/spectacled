package at.techbee.spectacled.screens.core.data.ai

import at.techbee.spectacled.screens.core.data.CHATGPT_API_KEY
import at.techbee.spectacled.screens.core.data.CHATGPT_MODEL
import at.techbee.spectacled.screens.core.data.CLAUDE_MODEL
import at.techbee.spectacled.screens.core.data.CLAUDE_USER_API_KEY
import at.techbee.spectacled.screens.core.data.OPENAI_API_KEY
import at.techbee.spectacled.screens.core.data.OPENAI_BASE_URL
import at.techbee.spectacled.screens.core.data.OPENAI_MODEL
import org.jetbrains.compose.resources.StringResource
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.ai_api_key_info
import spectacled.shared.generated.resources.ai_provider_chatgpt
import spectacled.shared.generated.resources.ai_provider_claude
import spectacled.shared.generated.resources.ai_provider_disabled
import spectacled.shared.generated.resources.ai_provider_openai
import spectacled.shared.generated.resources.anthropic_api_key
import spectacled.shared.generated.resources.openai_api_key
import spectacled.shared.generated.resources.openai_hosted_api_key
import spectacled.shared.generated.resources.openai_info

/** The wire protocol a provider speaks; decides which [AiDeriveEntriesDataSource] is used. */
enum class AiApiType {
    /** Anthropic Messages API, `POST {baseUrl}/v1/messages`. */
    ANTHROPIC_MESSAGES,
    /** OpenAI Chat Completions API, `POST {baseUrl}/v1/chat/completions`. */
    OPENAI_CHAT_COMPLETIONS,
}

/**
 * Which backend fulfils the "derive entries from text" AI feature, and everything that differs
 * between the backends. The settings page and [at.techbee.spectacled.screens.list.presentation.ListViewModel]
 * are driven entirely by these properties, so adding a provider means adding an entry here.
 *
 * Every provider keeps its settings under its own preference keys ([baseUrlPrefKey], [modelPrefKey],
 * [apiKeyPrefKey]), so switching provider never loses another provider's settings. These key strings
 * are what existing installs have stored - never rename them.
 *
 * @property apiType protocol to use; `null` only for [DISABLED].
 * @property fixedBaseUrl server root for hosted providers; `null` means the user enters it.
 * @property knownModels model ids offered as suggestions. The user can always type any other id,
 *   so a stale list only means stale suggestions. Ordered as they should appear in the dropdown.
 * @property defaultModel used while the user has not entered a model; `null` means a model is required.
 * @property modelHint placeholder for the model field when there is no [defaultModel] to show.
 * @property apiKeyRequired whether requests can't work without an API key.
 * @property apiKeyUrl where to get an API key, shown as a button (may be an affiliate link); `null` hides it.
 */
enum class AiProvider(
    val providerNameRes: StringResource,
    val apiType: AiApiType?,
    val fixedBaseUrl: String?,
    val knownModels: List<String>,
    val defaultModel: String?,
    val modelHint: String?,
    val apiKeyRequired: Boolean,
    val apiKeyUrl: String?,
    val apiKeyLabelRes: StringResource?,
    val infoRes: StringResource?,
    val baseUrlPrefKey: String?,
    val modelPrefKey: String?,
    val apiKeyPrefKey: String?,
) {
    DISABLED(
        providerNameRes = Res.string.ai_provider_disabled,
        apiType = null,
        fixedBaseUrl = null,
        knownModels = emptyList(),
        defaultModel = null,
        modelHint = null,
        apiKeyRequired = false,
        apiKeyUrl = null,
        apiKeyLabelRes = null,
        infoRes = null,
        baseUrlPrefKey = null,
        modelPrefKey = null,
        apiKeyPrefKey = null,
    ),

    /** Hosted Anthropic API with the user's own API key. Models ordered cheapest first. */
    CLAUDE(
        providerNameRes = Res.string.ai_provider_claude,
        apiType = AiApiType.ANTHROPIC_MESSAGES,
        fixedBaseUrl = "https://api.anthropic.com",
        knownModels = listOf(
            "claude-haiku-4-5",
            "claude-sonnet-5",
            "claude-sonnet-4-6",
            "claude-opus-4-6",
            "claude-opus-5",
        ),
        defaultModel = "claude-sonnet-5",
        modelHint = null,
        apiKeyRequired = true,
        apiKeyUrl = "https://console.anthropic.com/settings/keys",   // TODO: Replace with affiliate link
        apiKeyLabelRes = Res.string.anthropic_api_key,
        infoRes = Res.string.ai_api_key_info,
        baseUrlPrefKey = null,
        modelPrefKey = CLAUDE_MODEL,
        apiKeyPrefKey = CLAUDE_USER_API_KEY,
    ),

    /** Hosted OpenAI API with the user's own API key. Models ordered cheapest first. */
    CHATGPT(
        providerNameRes = Res.string.ai_provider_chatgpt,
        apiType = AiApiType.OPENAI_CHAT_COMPLETIONS,
        fixedBaseUrl = "https://api.openai.com",
        knownModels = listOf(
            "gpt-6-luna",
            "gpt-6.1-terra",
            "gpt-6.2-sol",
        ),
        // OpenAI's named replacement for gpt-5-mini, which was shut down on 2026-12-11.
        defaultModel = "gpt-6.1-terra",
        modelHint = null,
        apiKeyRequired = true,
        apiKeyUrl = "https://platform.openai.com/api-keys",   // TODO: Replace with affiliate link
        apiKeyLabelRes = Res.string.openai_hosted_api_key,
        infoRes = Res.string.ai_api_key_info,
        baseUrlPrefKey = null,
        modelPrefKey = CHATGPT_MODEL,
        apiKeyPrefKey = CHATGPT_API_KEY,
    ),

    /**
     * Any server exposing the OpenAI `/v1/chat/completions` endpoint - typically an open-source model
     * the user runs themselves (Ollama, LM Studio, llama.cpp server, LocalAI, ...). The user supplies
     * the server URL and model; the API key is optional (Ollama needs none).
     */
    OPENAI_COMPATIBLE(
        providerNameRes = Res.string.ai_provider_openai,
        apiType = AiApiType.OPENAI_CHAT_COMPLETIONS,
        fixedBaseUrl = null,
        knownModels = emptyList(),
        defaultModel = null,
        modelHint = "llama3.2",
        apiKeyRequired = false,
        apiKeyUrl = null,
        apiKeyLabelRes = Res.string.openai_api_key,
        infoRes = Res.string.openai_info,
        baseUrlPrefKey = OPENAI_BASE_URL,
        modelPrefKey = OPENAI_MODEL,
        apiKeyPrefKey = OPENAI_API_KEY,
    );

    /** The model to send: the user's [storedModel] if they entered one, else [defaultModel]. */
    fun resolveModel(storedModel: String?): String? = storedModel?.takeIf { it.isNotBlank() } ?: defaultModel

    /** The server root to use: [fixedBaseUrl] for hosted providers, else the user's [storedBaseUrl]. */
    fun resolveBaseUrl(storedBaseUrl: String?): String? = fixedBaseUrl ?: storedBaseUrl?.takeIf { it.isNotBlank() }

    /** Whether the stored settings are enough to send a request. */
    fun isConfigured(storedBaseUrl: String?, storedModel: String?, storedApiKey: String?): Boolean =
        apiType != null
                && resolveBaseUrl(storedBaseUrl) != null
                && resolveModel(storedModel) != null
                && (!apiKeyRequired || !storedApiKey.isNullOrBlank())

    companion object {
        fun fromString(value: String?): AiProvider = entries.find { it.name == value } ?: DISABLED
    }
}
