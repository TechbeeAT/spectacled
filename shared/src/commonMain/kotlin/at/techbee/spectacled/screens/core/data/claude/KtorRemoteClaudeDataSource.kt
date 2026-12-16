package at.techbee.spectacled.screens.core.data.claude

import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.core.data.ai.AiDeriveEntriesDataSource
import at.techbee.spectacled.screens.core.data.ai.AiDeriveEntriesResult
import at.techbee.spectacled.screens.core.data.ai.aiErrorDetails
import at.techbee.spectacled.screens.core.data.ai.buildDeriveEntriesPrompt
import at.techbee.spectacled.screens.core.data.ai.parseDerivedEntries
import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.jetbrains.compose.resources.getString
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.ai_response_failed
import spectacled.shared.generated.resources.ai_response_no_text

/**
 * Derives entries via the Anthropic Messages API using the user's own [claudeUserApiKey] and the
 * selected [model] (an Anthropic model id - see
 * [at.techbee.spectacled.screens.core.data.ai.AiProvider.CLAUDE]). [baseUrl] is the server root
 * (`https://api.anthropic.com`); `/v1/messages` is appended. The prompt and response parsing are
 * shared with every other [AiDeriveEntriesDataSource] (see [buildDeriveEntriesPrompt] /
 * [parseDerivedEntries]); only the request transport is Claude-specific.
 */
class KtorRemoteClaudeDataSource(
    val client: HttpClient,
    val baseUrl: String,
    val model: String,
    val claudeUserApiKey: String
) : AiDeriveEntriesDataSource {

    override suspend fun deriveEntries(
        rawText: String,
        variant: SpectacledVariant,
        createSubtasks: Boolean,
        existingCategories: List<String>,
    ): AiDeriveEntriesResult {

        val prompt = buildDeriveEntriesPrompt(rawText, variant, createSubtasks, existingCategories)

        return try {
            val httpResponse = client.post(baseUrl.trimEnd('/') + "/v1/messages") {
                contentType(ContentType.Application.Json)
                header("x-api-key", claudeUserApiKey)
                header("anthropic-version", "2023-06-01")
                // Lets the web build call the API straight from the browser (CORS); ignored elsewhere.
                // The key is the user's own and stays on their device, which is the case this is for.
                header("anthropic-dangerous-direct-browser-access", "true")
                setBody(buildJsonObject {
                    put("model", model)
                    put("max_tokens", 4096)
                    putJsonArray("messages") {
                        addJsonObject {
                            put("role", "user")
                            put("content", prompt)
                        }
                    }
                })
            }
            // The shared client doesn't fail on error statuses; pass the API's reason on instead of
            // a deserialization error about the missing "content" field.
            if (!httpResponse.status.isSuccess())
                return AiDeriveEntriesResult.Failed(
                    message = getString(Res.string.ai_response_failed),
                    details = httpResponse.aiErrorDetails()
                )
            val response = httpResponse.body<ClaudeResponseDto>()

            val text = response.content.firstOrNull { it.type == "text" }?.text
                ?: return AiDeriveEntriesResult.Failed(getString(Res.string.ai_response_no_text))

            AiDeriveEntriesResult.Success(parseDerivedEntries(text))

        } catch (e: Exception) {
            Napier.e("AI derive-entries request failed", e)
            AiDeriveEntriesResult.Failed(
                message = getString(Res.string.ai_response_failed),
                details = e.message
            )
        }
    }
}
