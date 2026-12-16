package at.techbee.spectacled.screens.core.data

import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.core.data.ai.AiProvider
import at.techbee.spectacled.screens.core.data.ai.ClaudeModel
import at.techbee.spectacled.screens.list.presentation.datastructures.ListFilterCriteria
import at.techbee.spectacled.screens.list.presentation.datastructures.ListLayout
import at.techbee.spectacled.screens.list.presentation.datastructures.ListSortedBy
import at.techbee.spectacled.theme.LanguageOption
import at.techbee.spectacled.theme.ThemeFont
import at.techbee.spectacled.theme.ThemeOption
import com.materialkolor.PaletteStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

const val APP_PREFERENCES_FILE_NAME = "app_preferences"

const val LAST_USED_CALENDAR_ID = "last_used_calendar_id"
const val LIST_SORTED_BY = "list_sorted_by"
const val LIST_SORTED_BY_ASCENDING = "list_sorted_by_ascending"
const val LIST_LAYOUT = "list_layout"
const val LIST_COLLAPSED_GROUPS = "list_collapsed_groups"
const val LIST_COLLAPSED_GROUP_TRASHBIN = "list_collapsed_group_trashbin"
const val LIST_COLLAPSED_GROUP_PINNED = "list_collapsed_group_pinned"
const val LIST_COLLAPSED_GROUP_NO_CRITERIA = "list_collapsed_group_no_criteria"
const val LIST_FILTER_CRITERIA = "list_filter_criteria"

const val SPLIT_FRACTION_ACCOUNTS_LIST = "split_fraction_accounts_list"
const val SPLIT_FRACTION_LIST_DETAILS = "split_fraction_list_details"
const val SPLIT_FRACTION_MIN = 0.15f
const val SPLIT_FRACTION_MAX = 0.85f
const val SPLIT_FRACTION_DEFAULT = 0.4f

const val LANGUAGE_OPTION = "language_option"
const val THEME_OPTION = "theme_option"
const val THEME_DYNAMIC_COLORS_ENABLED = "theme_dynamic_colors_enabled"
const val THEME_PALETTE_STYLE = "theme_palette_style"
const val THEME_AMOLED = "theme_amoled"
const val THEME_FONT = "theme_font"

const val CLAUDE_USER_API_KEY = "claude_user_api_key"
const val USER_PROXY_SERVER = "user_proxy_server"
const val HOSTED_PROXY_CONSENT_URL = "hosted_proxy_consent_url"

const val AI_PROVIDER = "ai_provider"
const val CLAUDE_MODEL = "claude_model"
const val OPENAI_BASE_URL = "openai_base_url"
const val OPENAI_MODEL = "openai_model"
const val OPENAI_API_KEY = "openai_api_key"
const val CHATGPT_MODEL = "chatgpt_model"
const val CHATGPT_API_KEY = "chatgpt_api_key"

/** Set once the notification permission was asked for on its own, see DetailsScreenRoot. */
const val NOTIFICATION_PERMISSION_REQUESTED = "notification_permission_requested"

/** Returns the stored split fraction, falling back to the default and keeping it in the valid range. */
private fun UserAppPreferencesStore.loadSplitFraction(key: String): Float =
    load(key)?.toFloatOrNull()
        ?.takeIf { it.isFinite() }
        ?.coerceIn(SPLIT_FRACTION_MIN, SPLIT_FRACTION_MAX)
        ?: SPLIT_FRACTION_DEFAULT

private fun UserAppPreferencesStore.saveSplitFraction(key: String, value: Float) {
    if (value.isFinite())
        save(key, value.coerceIn(SPLIT_FRACTION_MIN, SPLIT_FRACTION_MAX).toString())
}

interface UserAppPreferencesStore {

    val variant: SpectacledVariant

    fun save(key: String, value: String)
    fun saveEncrypted(key: String, value: String)
    fun load(key: String): String?
    fun loadAsFlow(key: String): Flow<String?>
    fun remove(key: String)

    /** No-op everywhere except Web, where it awaits KSafe's async key setup. */
    suspend fun awaitReady() {}

    var lastUsedCalendarId: Long?
        get() = this.load(LAST_USED_CALENDAR_ID)?.toLongOrNull()
        set(value) {
            if (value == null) this.remove(LAST_USED_CALENDAR_ID)
            else this.save(LAST_USED_CALENDAR_ID, value.toString())
        }

    var splitFractionAccountsList: Float
        get() = loadSplitFraction(SPLIT_FRACTION_ACCOUNTS_LIST)
        set(value) { saveSplitFraction(SPLIT_FRACTION_ACCOUNTS_LIST, value) }

    var splitFractionListDetails: Float
        get() = loadSplitFraction(SPLIT_FRACTION_LIST_DETAILS)
        set(value) { saveSplitFraction(SPLIT_FRACTION_LIST_DETAILS, value) }

    var listSortedBy: ListSortedBy
        get() = this.load(LIST_SORTED_BY)?.let { savedSortedBy -> ListSortedBy.entries.find { savedSortedBy == it.name } } ?: variant.defaultListSortedBy
        set(value) { this.save(LIST_SORTED_BY, value.name) }

    var listSortedByAscending: Boolean
        get() = this.load(LIST_SORTED_BY_ASCENDING)?.toBooleanStrictOrNull() ?: false
        set(value) = this.save(LIST_SORTED_BY_ASCENDING, if(value) "true" else "false")

    var listLayout: ListLayout
        get() = this.load(LIST_LAYOUT)?.let { savedLayout -> ListLayout.entries.find { savedLayout == it.name } } ?: variant.defaultListLayout
        set(value) { this.save(LIST_LAYOUT, value.name) }

    var listCollapsedGroups: Set<String>
        get() = this.load(LIST_COLLAPSED_GROUPS)
            ?.split("|")?.toSet() ?: setOf(LIST_COLLAPSED_GROUP_NO_CRITERIA, LIST_COLLAPSED_GROUP_TRASHBIN)
        set(value) = this.save(LIST_COLLAPSED_GROUPS, value.joinToString("|"))

    var listFilterCriteria: Map<Long, ListFilterCriteria>
        get() = this.load(LIST_FILTER_CRITERIA)?.let { json ->
            runCatching {
                ListFilterCriteria.mapperJson.decodeFromString<Map<Long, ListFilterCriteria>>(json)
            }.getOrNull()
        } ?: emptyMap()
        set(value) = this.save(LIST_FILTER_CRITERIA, ListFilterCriteria.mapperJson.encodeToString(value))


    /* SETTINGS */
    /** False where the platform cannot switch the app language (Android below 13). */
    val languageSelectionSupported: Boolean get() = true
    var languageOption: LanguageOption
        get() = LanguageOption.fromString(this.load(LANGUAGE_OPTION))
        set(value) = this.save(LANGUAGE_OPTION, value.name)
    fun getLanguageOptionAsFlow(): Flow<LanguageOption> = this.loadAsFlow(LANGUAGE_OPTION).map { LanguageOption.fromString(it) }

    var themeOption: ThemeOption
        get() = ThemeOption.fromString(this.load(THEME_OPTION))
        set(value) = this.save(THEME_OPTION, value.name)
    fun getThemeOptionAsFlow(): Flow<ThemeOption> = this.loadAsFlow(THEME_OPTION).map { ThemeOption.fromString(it) }

    var themeDynamicColorsEnabled: Boolean
        get() = this.load(THEME_DYNAMIC_COLORS_ENABLED)?.toBooleanStrictOrNull()?: false
        set(value) = this.save(THEME_DYNAMIC_COLORS_ENABLED, value.toString())
    fun getThemeDynamicColorsEnabledAsFlow(): Flow<Boolean> = this.loadAsFlow(THEME_DYNAMIC_COLORS_ENABLED).map { it?.toBooleanStrictOrNull() ?: false }

    var themePaletteStlye: PaletteStyle
        get() = this.load(THEME_PALETTE_STYLE)?.let { PaletteStyle.entries.find { paletteStyle -> paletteStyle.name == it } } ?: PaletteStyle.Expressive
        set(value) = this.save(THEME_PALETTE_STYLE, value.name)
    fun getThemePaletteStlyeAsFlow(): Flow<PaletteStyle> = this.loadAsFlow(THEME_PALETTE_STYLE).map { name ->
        PaletteStyle.entries.find { it.name == name } ?: PaletteStyle.Expressive
    }

    var themeAmoled: Boolean
        get() = this.load(THEME_AMOLED)?.toBooleanStrictOrNull()?: false
        set(value) = this.save(THEME_AMOLED, value.toString())
    fun getThemeAmoledAsFlow(): Flow<Boolean> = this.loadAsFlow(THEME_AMOLED).map { it?.toBooleanStrictOrNull() ?: false }

    var themeFont: ThemeFont
        get() = this.load(THEME_FONT)?.let { ThemeFont.entries.find { themeFont -> themeFont.name == it } } ?: variant.defaultThemeFont
        set(value) = this.save(THEME_FONT, value.name)
    fun getThemeFontAsFlow(): Flow<ThemeFont> = this.loadAsFlow(THEME_FONT).map { name ->
        ThemeFont.entries.find { it.name == name } ?: variant.defaultThemeFont
    }

    var claudeUserApiKey: String?
        get() = this.load(CLAUDE_USER_API_KEY)?.ifEmpty { null }
        set(value) = if(value.isNullOrBlank()) this.remove(CLAUDE_USER_API_KEY) else this.saveEncrypted(CLAUDE_USER_API_KEY, value)
    fun getClaudeUserApiKeyAsFlow(): Flow<String?> = this.loadAsFlow(CLAUDE_USER_API_KEY)

    /** Anthropic model id sent on Claude requests. Defaults to [ClaudeModel.DEFAULT]. */
    var claudeModel: String
        get() = this.load(CLAUDE_MODEL) ?: ClaudeModel.DEFAULT.id
        set(value) = this.save(CLAUDE_MODEL, value)
    fun getClaudeModelAsFlow(): Flow<String> = this.loadAsFlow(CLAUDE_MODEL).map { it ?: ClaudeModel.DEFAULT.id }

    var userProxyServer: String?
        get() = this.load(USER_PROXY_SERVER)?.ifEmpty { null }
        set(value) = if(value == null) this.remove(USER_PROXY_SERVER) else this.save(USER_PROXY_SERVER, value)
    fun getUserProxyServerAsFlow(): Flow<String?> = this.loadAsFlow(USER_PROXY_SERVER)

    /**
     * The hosted proxy URL the user explicitly agreed to send their credentials through, or `null` if they
     * never did. Stored as the URL (not a boolean) so that consent given for one instance doesn't silently
     * carry over to another one if [HttpClientFactory.HOSTED_FLYIO_PROXY_URL] ever changes.
     */
    var hostedProxyConsentUrl: String?
        get() = this.load(HOSTED_PROXY_CONSENT_URL)?.ifEmpty { null }
        set(value) = if(value.isNullOrBlank()) this.remove(HOSTED_PROXY_CONSENT_URL) else this.save(HOSTED_PROXY_CONSENT_URL, value)
    fun getHostedProxyConsentUrlAsFlow(): Flow<String?> = this.loadAsFlow(HOSTED_PROXY_CONSENT_URL)

    /** Which backend fulfils the "derive entries from text" AI feature. Defaults to [AiProvider.CLAUDE]. */
    var aiProvider: AiProvider
        get() = AiProvider.fromString(this.load(AI_PROVIDER))
        set(value) = this.save(AI_PROVIDER, value.name)
    fun getAiProviderAsFlow(): Flow<AiProvider> = this.loadAsFlow(AI_PROVIDER).map { AiProvider.fromString(it) }

    /** Root URL of a self-hosted OpenAI-compatible server (e.g. Ollama at http://localhost:11434). */
    var openAiBaseUrl: String?
        get() = this.load(OPENAI_BASE_URL)?.ifEmpty { null }
        set(value) = if(value.isNullOrBlank()) this.remove(OPENAI_BASE_URL) else this.save(OPENAI_BASE_URL, value)
    fun getOpenAiBaseUrlAsFlow(): Flow<String?> = this.loadAsFlow(OPENAI_BASE_URL)

    /** Served model name for the OpenAI-compatible endpoint (e.g. "llama3.2"). */
    var openAiModel: String?
        get() = this.load(OPENAI_MODEL)?.ifEmpty { null }
        set(value) = if(value.isNullOrBlank()) this.remove(OPENAI_MODEL) else this.save(OPENAI_MODEL, value)
    fun getOpenAiModelAsFlow(): Flow<String?> = this.loadAsFlow(OPENAI_MODEL)

    /** Optional bearer token for the OpenAI-compatible endpoint (Ollama needs none). Stored encrypted. */
    var openAiApiKey: String?
        get() = this.load(OPENAI_API_KEY)?.ifEmpty { null }
        set(value) = if(value.isNullOrBlank()) this.remove(OPENAI_API_KEY) else this.saveEncrypted(OPENAI_API_KEY, value)
    fun getOpenAiApiKeyAsFlow(): Flow<String?> = this.loadAsFlow(OPENAI_API_KEY)

    /**
     * Model for the hosted OpenAI API (ChatGPT). Kept separate from [openAiModel] so switching between
     * ChatGPT and a self-hosted endpoint doesn't clobber either. `null` means [OPENAI_HOSTED_DEFAULT_MODEL].
     */
    var chatGptModel: String?
        get() = this.load(CHATGPT_MODEL)?.ifEmpty { null }
        set(value) = if(value.isNullOrBlank()) this.remove(CHATGPT_MODEL) else this.save(CHATGPT_MODEL, value)
    fun getChatGptModelAsFlow(): Flow<String?> = this.loadAsFlow(CHATGPT_MODEL)

    /** The user's own OpenAI API key for ChatGPT. Stored encrypted. */
    var chatGptApiKey: String?
        get() = this.load(CHATGPT_API_KEY)?.ifEmpty { null }
        set(value) = if(value.isNullOrBlank()) this.remove(CHATGPT_API_KEY) else this.saveEncrypted(CHATGPT_API_KEY, value)
    fun getChatGptApiKeyAsFlow(): Flow<String?> = this.loadAsFlow(CHATGPT_API_KEY)


    companion object {
        fun getEmptyPreferenceStoreForPreview(variant: SpectacledVariant = SpectacledVariant.NOTES) = object: UserAppPreferencesStore {
            override val variant: SpectacledVariant = variant
            override fun save(key: String, value: String) {}
            override fun saveEncrypted(key: String, value: String) {}
            override fun load(key: String): String? {return null }
            override fun loadAsFlow(key: String): Flow<String?> { return flowOf(null) }
            override fun remove(key: String) {}
        }
    }
}

expect class PlatformUserAppPreferencesStore: UserAppPreferencesStore {
    override val variant: SpectacledVariant
    override fun save(key: String, value: String)
    override fun saveEncrypted(key: String, value: String)
    override fun load(key: String): String?
    override fun loadAsFlow(key: String): Flow<String?>
    override fun remove(key: String)
}
