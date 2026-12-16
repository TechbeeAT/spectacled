package at.techbee.spectacled.screens.core.data.ai

import org.jetbrains.compose.resources.StringResource
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.ai_provider_chatgpt
import spectacled.shared.generated.resources.ai_provider_claude
import spectacled.shared.generated.resources.ai_provider_disabled
import spectacled.shared.generated.resources.ai_provider_openai

/**
 * Which backend fulfils the "derive entries from text" AI feature.
 *
 * [CLAUDE] talks to the hosted Anthropic API with the user's own API key.
 * [CHATGPT] talks to the hosted OpenAI API with the user's own API key - the same
 * `/v1/chat/completions` protocol as [OPENAI_COMPATIBLE], just with a fixed server URL.
 * [OPENAI_COMPATIBLE] talks to any server exposing the OpenAI `/v1/chat/completions` endpoint -
 * an open-source model the user runs themselves (Ollama, LM Studio, llama.cpp server, LocalAI, ...).
 */
enum class AiProvider(val providerNameRes: StringResource) {
    DISABLED(Res.string.ai_provider_disabled),
    CLAUDE(Res.string.ai_provider_claude),
    CHATGPT(Res.string.ai_provider_chatgpt),
    OPENAI_COMPATIBLE(Res.string.ai_provider_openai);

    companion object {
        fun fromString(value: String?): AiProvider = entries.find { it.name == value } ?: DISABLED
    }
}
