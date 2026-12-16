package at.techbee.spectacled.screens.account.presentation.components.settings

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.core.data.UserAppPreferencesStore
import at.techbee.spectacled.screens.core.data.ai.AiProvider
import at.techbee.spectacled.theme.AppTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.ai_api_key_required
import spectacled.shared.generated.resources.ai_model
import spectacled.shared.generated.resources.ai_provider
import spectacled.shared.generated.resources.get_an_api_key
import spectacled.shared.generated.resources.ic_ai_model
import spectacled.shared.generated.resources.ic_ai_server
import spectacled.shared.generated.resources.ic_passkey
import spectacled.shared.generated.resources.openai_base_url
import spectacled.shared.generated.resources.show_hide_password


@Composable
fun SettingsAiPage(
    userAppPreferencesStore: UserAppPreferencesStore,
    modifier: Modifier = Modifier
) {
    var aiProviderDropdownExpanded by remember { mutableStateOf(false) }
    val aiProvider by userAppPreferencesStore.getAiProviderAsFlow().collectAsState(userAppPreferencesStore.aiProvider)

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {

        Text(
            text = stringResource(Res.string.ai_provider),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(vertical = 8.dp)
        )

        AssistChip(
            onClick = { aiProviderDropdownExpanded = true },
            label = {
                Column(modifier = Modifier.padding(horizontal = 2.dp, vertical = 8.dp)) {
                    Text(
                        text = stringResource(Res.string.ai_provider),
                        style = MaterialTheme.typography.labelSmall
                    )
                    Text(stringResource(aiProvider.providerNameRes))
                }

                DropdownMenu(
                    expanded = aiProviderDropdownExpanded,
                    onDismissRequest = { aiProviderDropdownExpanded = false },
                ) {
                    AiProvider.entries.forEach { provider ->
                        DropdownMenuItem(
                            text = { Text(stringResource(provider.providerNameRes)) },
                            onClick = {
                                userAppPreferencesStore.aiProvider = provider
                                aiProviderDropdownExpanded = false
                            },
                        )
                    }
                }
            },
            leadingIcon = { Icon(Icons.Outlined.AutoAwesome, null) },
            trailingIcon = { Icon(Icons.Outlined.ArrowDropDown, null) },
            modifier = Modifier.widthIn(min = 350.dp).fillMaxWidth()
        )

        // Keyed by provider so every field starts from that provider's own stored value; each
        // provider saves under its own keys, so switching never overwrites another provider's settings.
        key(aiProvider) {
            if (aiProvider.apiType != null)
                AiProviderSettings(aiProvider, userAppPreferencesStore)
        }
    }
}

/** URL, model and API key fields for [provider], shown or labelled according to its [AiProvider] properties. */
@Composable
private fun AiProviderSettings(
    provider: AiProvider,
    userAppPreferencesStore: UserAppPreferencesStore,
) {
    val uriHandler = LocalUriHandler.current

    val baseUrlState = rememberTextFieldState(userAppPreferencesStore.getAiBaseUrl(provider) ?: "")
    LaunchedEffect(baseUrlState.text) {
        userAppPreferencesStore.setAiBaseUrl(provider, baseUrlState.text.toString())
    }
    val modelState = rememberTextFieldState(userAppPreferencesStore.getAiModel(provider) ?: "")
    LaunchedEffect(modelState.text) {
        userAppPreferencesStore.setAiModel(provider, modelState.text.toString())
    }
    var isApiKeyVisible by remember { mutableStateOf(false) }
    val apiKeyState = rememberTextFieldState(userAppPreferencesStore.getAiApiKey(provider) ?: "")
    LaunchedEffect(apiKeyState.text) {
        userAppPreferencesStore.setAiApiKey(provider, apiKeyState.text.toString())
    }

    Column(modifier = Modifier.fillMaxWidth()) {

        if (provider.fixedBaseUrl == null) {
            OutlinedTextField(
                state = baseUrlState,
                label = { Text(stringResource(Res.string.openai_base_url)) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(Res.drawable.ic_ai_server),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                placeholder = { Text("http://localhost:11434") },
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.widthIn(min = 350.dp).fillMaxWidth()
            )
        }

        // Free text, so any model works - including ones newer than the known list. The known models
        // are offered as a dropdown; a blank field means the provider's default (shown as placeholder).
        var modelDropdownExpanded by remember { mutableStateOf(false) }
        ExposedDropdownMenuBox(
            expanded = modelDropdownExpanded && provider.knownModels.isNotEmpty(),
            onExpandedChange = { modelDropdownExpanded = it },
            modifier = Modifier.widthIn(min = 350.dp).fillMaxWidth()
        ) {
            OutlinedTextField(
                state = modelState,
                label = { Text(stringResource(Res.string.ai_model)) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(Res.drawable.ic_ai_model),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = if (provider.knownModels.isNotEmpty()) {
                    {
                        ExposedDropdownMenuDefaults.TrailingIcon(
                            expanded = modelDropdownExpanded,
                            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.SecondaryEditable)
                        )
                    }
                } else null,
                placeholder = (provider.defaultModel ?: provider.modelHint)?.let { { Text(it) } },
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable)
                    .fillMaxWidth()
            )

            ExposedDropdownMenu(
                expanded = modelDropdownExpanded && provider.knownModels.isNotEmpty(),
                onDismissRequest = { modelDropdownExpanded = false },
            ) {
                provider.knownModels.forEach { model ->
                    DropdownMenuItem(
                        text = { Text(model) },
                        onClick = {
                            modelState.setTextAndPlaceCursorAtEnd(model)
                            modelDropdownExpanded = false
                        },
                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                    )
                }
            }
        }

        val isApiKeyMissing = provider.apiKeyRequired && apiKeyState.text.isBlank()
        OutlinedSecureTextField(
            state = apiKeyState,
            label = { provider.apiKeyLabelRes?.let { Text(stringResource(it)) } },
            textObfuscationMode = if (isApiKeyVisible) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
            isError = isApiKeyMissing,
            leadingIcon = {
                Icon(
                    painter = painterResource(Res.drawable.ic_passkey),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            trailingIcon = {
                IconButton(onClick = { isApiKeyVisible = !isApiKeyVisible }) {
                    Crossfade(isApiKeyVisible) { visible ->
                        if (visible) Icon(
                            Icons.Outlined.Visibility,
                            contentDescription = stringResource(Res.string.show_hide_password)
                        ) else Icon(
                            Icons.Outlined.VisibilityOff,
                            contentDescription = stringResource(Res.string.show_hide_password)
                        )
                    }
                }
            },
            supportingText = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        if (isApiKeyMissing)
                            Text(stringResource(Res.string.ai_api_key_required))
                        provider.infoRes?.let { Text(stringResource(it)) }
                    }
                    provider.apiKeyUrl?.let { url ->
                        TextButton(onClick = { uriHandler.openUri(url) }) {
                            Text(stringResource(Res.string.get_an_api_key))
                        }
                    }
                }
            },
            modifier = Modifier.widthIn(min = 350.dp).fillMaxWidth()
        )
    }
}


@Preview
@Composable
private fun SettingsAiPage_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        Scaffold {
            SettingsAiPage(
                userAppPreferencesStore = UserAppPreferencesStore.getEmptyPreferenceStoreForPreview(SpectacledVariant.JOURNALS),
            )
        }
    }
}

@Preview
@Composable
private fun SettingsAiPage_Claude_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(8.dp)
            ) {
                AiProviderSettings(AiProvider.CLAUDE, UserAppPreferencesStore.getEmptyPreferenceStoreForPreview())
            }
    }
}

@Preview
@Composable
private fun SettingsAiPage_ChatGPT_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(8.dp)
        ) {
            AiProviderSettings(AiProvider.CHATGPT, UserAppPreferencesStore.getEmptyPreferenceStoreForPreview())
        }
    }
}

@Preview
@Composable
private fun SettingsAiPage_OpenAICompatible_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(8.dp)
        ) {
            AiProviderSettings(AiProvider.OPENAI_COMPATIBLE, UserAppPreferencesStore.getEmptyPreferenceStoreForPreview())
        }
    }
}


