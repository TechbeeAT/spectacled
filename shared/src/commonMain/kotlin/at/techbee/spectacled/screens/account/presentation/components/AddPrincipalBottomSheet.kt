package at.techbee.spectacled.screens.account.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ArrowCircleRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.account.presentation.AccountListAction
import at.techbee.spectacled.screens.account.presentation.ProcessingState
import at.techbee.spectacled.screens.account.presentation.components.datastructures.CalDavProvider
import at.techbee.spectacled.screens.account.presentation.components.datastructures.CalDavProviderCategory
import at.techbee.spectacled.screens.account.presentation.components.settings.ProxyServerSetup
import at.techbee.spectacled.screens.core.AppPermission
import at.techbee.spectacled.screens.core.PermissionChecker
import at.techbee.spectacled.screens.core.PermissionStatus
import at.techbee.spectacled.screens.core.Platforms
import at.techbee.spectacled.screens.core.data.Credentials
import at.techbee.spectacled.screens.core.data.UserAppPreferencesStore
import at.techbee.spectacled.screens.core.data.WebProxyPolicy
import at.techbee.spectacled.screens.core.getPlatform
import at.techbee.spectacled.screens.core.isPrivateNetworkHost
import at.techbee.spectacled.screens.core.presentation.components.BottomSheetWithMenu
import at.techbee.spectacled.screens.core.presentation.components.SplashScreen
import at.techbee.spectacled.screens.core.rememberPermissionRequester
import at.techbee.spectacled.theme.AppTheme
import io.ktor.http.Url
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.add_account
import spectacled.shared.generated.resources.add_account_header_info
import spectacled.shared.generated.resources.add_account_option1_headline
import spectacled.shared.generated.resources.add_account_option1_text
import spectacled.shared.generated.resources.add_account_option2_headline
import spectacled.shared.generated.resources.add_account_option2_recommendation_info
import spectacled.shared.generated.resources.add_account_option2_recommended_providers
import spectacled.shared.generated.resources.add_account_option2_text
import spectacled.shared.generated.resources.add_account_option_x
import spectacled.shared.generated.resources.add_account_provider_tasks_only_warning
import spectacled.shared.generated.resources.add_account_proxy_change
import spectacled.shared.generated.resources.add_account_proxy_direct
import spectacled.shared.generated.resources.add_account_proxy_ready
import spectacled.shared.generated.resources.add_account_proxy_required_info
import spectacled.shared.generated.resources.add_account_proxy_required_title
import spectacled.shared.generated.resources.add_account_spectacled_is_provider_independent
import spectacled.shared.generated.resources.back
import spectacled.shared.generated.resources.cancel
import spectacled.shared.generated.resources.direct_connection_cors_hint
import spectacled.shared.generated.resources.insecure_connection_warning
import spectacled.shared.generated.resources.local_network_permission_granted
import spectacled.shared.generated.resources.local_network_permission_manage
import spectacled.shared.generated.resources.local_network_permission_not_granted
import spectacled.shared.generated.resources.local_network_permission_unknown
import spectacled.shared.generated.resources.open_in_browser
import spectacled.shared.generated.resources.password
import spectacled.shared.generated.resources.server_inferred
import spectacled.shared.generated.resources.server_optional
import spectacled.shared.generated.resources.show_hide_password
import spectacled.shared.generated.resources.username
import spectacled.shared.generated.resources.welcome_first_account_info
import spectacled.shared.generated.resources.welcome_to_app

enum class AddPrincipalBottomSheetPage { SELECTION, USE_EXISTING, SELECT_FROM_LIST }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPrincipalBottomSheet(
    processingState: ProcessingState,
    isFirstAccount: Boolean,
    userAppPreferencesStore: UserAppPreferencesStore,
    onAction: (AccountListAction.OnAddPrincipal) -> Unit,
    onDismiss: () -> Unit,
    spectacledVariant: SpectacledVariant = koinInject()
) {

    var selectedPage by rememberSaveable { mutableStateOf(AddPrincipalBottomSheetPage.SELECTION) }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val scope = rememberCoroutineScope()
    var showInsecureConnectionAlert by rememberSaveable { mutableStateOf(false) }
    // Credentials should be remember (not saveable) as KTOR Url cannot be stored saveable and the saving would crash in the background
    var credentials by remember { mutableStateOf<Credentials?>(null) }
    val userProxyServer by userAppPreferencesStore.getUserProxyServerAsFlow().collectAsState(userAppPreferencesStore.userProxyServer)
    // A failed login without a proxy on the web is most likely the browser blocking it for CORS.
    val showCorsHint = getPlatform().platform == Platforms.WASM &&
            WebProxyPolicy.isDirectConnection(getPlatform().webOrigin, userProxyServer)

    LaunchedEffect(selectedPage) {
        if (selectedPage == AddPrincipalBottomSheetPage.SELECTION)
            scope.launch { pagerState.animateScrollToPage(0) }
        else
            scope.launch { pagerState.animateScrollToPage(1) }
    }

    if(showInsecureConnectionAlert) {
        InsecureConnectionWarningDialog(
            server = credentials?.server?.toString()?:"",
            onDismiss = { showInsecureConnectionAlert = false },
            onConfirm = {
                credentials?.let { onAction(AccountListAction.OnAddPrincipal(it)) }
                showInsecureConnectionAlert = false
            }
        )
    }

    BottomSheetWithMenu(
        onDismiss = { onDismiss() },
        showLoadingIndicator = processingState is ProcessingState.Processing,
        gesturesEnabled = false,
        menuActionLeft = {
            TextButton(
                onClick = {
                    if (pagerState.currentPage == 0) {
                        onDismiss()
                    } else {
                        scope.launch { pagerState.animateScrollToPage(0) }
                        selectedPage = AddPrincipalBottomSheetPage.SELECTION
                    }
                },
            ) {

                AnimatedVisibility(pagerState.currentPage == 0) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.Start),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Spacer(modifier = Modifier.height(32.dp))
                            Text(stringResource(Res.string.cancel))
                        }
                    }

                AnimatedVisibility(pagerState.currentPage != 0){
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.Start),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ChevronLeft,
                                contentDescription = stringResource(Res.string.back)
                            )
                            Text(text = stringResource(Res.string.back))
                        }

                    }

            }
        },
        menuActionRight = {
            AnimatedVisibility(selectedPage == AddPrincipalBottomSheetPage.USE_EXISTING) {
                TextButton(
                    onClick = {
                        if(credentials?.server?.toString()?.startsWith("http://") == true)
                            showInsecureConnectionAlert = true
                        else
                            credentials?.let { onAction(AccountListAction.OnAddPrincipal(it)) }
                    },
                    enabled = credentials != null && processingState !is ProcessingState.Processing
                ) {
                    Text(stringResource(Res.string.add_account))
                }
            }
        }
    ) {

        HorizontalPager(
            state = pagerState,
            userScrollEnabled = false,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            if (page == 0) {
                SelectAccountOptionScreen(
                    isFirstAccount = isFirstAccount,
                    userAppPreferencesStore = userAppPreferencesStore,
                    onPageChanged = { selectedPage = it },
                    spectacledVariant = spectacledVariant,
                    modifier = Modifier.padding(8.dp).fillMaxSize().verticalScroll(rememberScrollState())
                )
            } else {
                if (selectedPage == AddPrincipalBottomSheetPage.USE_EXISTING) {
                    AddAccountScreen(
                        processingState = processingState,
                        showCorsHint = showCorsHint,
                        onKeyboardDone = {
                            if(credentials?.server?.toString()?.startsWith("http://") == true)
                                showInsecureConnectionAlert = true
                            else
                                credentials?.let { onAction(AccountListAction.OnAddPrincipal(it)) }
                        },
                        //onAction = onAction,
                        onCredentialsUpdated = { credentials = it },
                        modifier = Modifier.padding(8.dp).fillMaxSize().verticalScroll(rememberScrollState())
                    )
                } else if (selectedPage == AddPrincipalBottomSheetPage.SELECT_FROM_LIST) {    // SELECT FROM LIST
                    ChooseProviderScreen(
                        spectacledVariant = spectacledVariant,
                        modifier = Modifier.padding(8.dp).fillMaxSize().verticalScroll(rememberScrollState())
                    )
                }
            }
        }
    }
}


@Composable
fun SelectAccountOptionScreen(
    isFirstAccount: Boolean,
    userAppPreferencesStore: UserAppPreferencesStore,
    onPageChanged: (AddPrincipalBottomSheetPage) -> Unit,
    modifier: Modifier = Modifier,
    spectacledVariant: SpectacledVariant = koinInject()
) {

    // Only the web build talks to CalDAV through a proxy, and until that is set up it can reach no
    // server at all - so on the web the options stay closed until that choice is made. Off the
    // official origin an empty setting is a valid choice (direct connection), see WebProxyPolicy.
    val proxyRequired = getPlatform().platform == Platforms.WASM || LocalInspectionMode.current
    val webOrigin = getPlatform().webOrigin
    val userProxyServer by userAppPreferencesStore.getUserProxyServerAsFlow().collectAsState(userAppPreferencesStore.userProxyServer)
    val proxyConfigured = WebProxyPolicy.isConfigured(webOrigin, userProxyServer)
    val directConnection = WebProxyPolicy.isDirectConnection(webOrigin, userProxyServer)
    var proxySetupExpanded by rememberSaveable { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Top),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {

        // On the very first run this sheet is the first thing the user sees, so it greets them
        // and explains why an account is needed before offering the two options.
        if (isFirstAccount) {

            SplashScreen(
                spectacledVariant = spectacledVariant,
                showProgressIndicator = false,
                size = 150.dp,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = stringResource(
                    Res.string.welcome_to_app,
                    stringResource(spectacledVariant.appNameStringRes)
                ),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.headlineLarge
            )

            Text(
                text = stringResource(Res.string.welcome_first_account_info),
                textAlign = TextAlign.Center
            )

        } else {

            Text(
                text = stringResource(Res.string.add_account),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.headlineLarge
            )

            Text(
                text = stringResource(Res.string.add_account_header_info),
                textAlign = TextAlign.Center
            )
        }

        if (proxyRequired) {
            // Configured already: a one-line confirmation, expandable if they want to change it.
            // Not configured: the full picker, since nothing below it can work until it is answered.
            if (proxyConfigured && !proxySetupExpanded) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text =
                            if (directConnection) stringResource(Res.string.add_account_proxy_direct)
                            else stringResource(Res.string.add_account_proxy_ready, userProxyServer.orEmpty()),
                        style = MaterialTheme.typography.bodySmall,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 1,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    TextButton(onClick = { proxySetupExpanded = true }) {
                        Text(stringResource(Res.string.add_account_proxy_change))
                    }
                }
            } else {
                ElevatedCard {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.add_account_proxy_required_title),
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(Res.string.add_account_proxy_required_info),
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )

                        ProxyServerSetup(userAppPreferencesStore)
                    }
                }
            }
        }

        ElevatedCard(
            enabled = !proxyRequired || proxyConfigured,
            onClick = { onPageChanged(AddPrincipalBottomSheetPage.USE_EXISTING) }
        ) {

            Box(
                contentAlignment = Alignment.CenterEnd
            ) {
                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 36.dp)
                ) {


                    Text(
                        text = stringResource(Res.string.add_account_option_x, 1),
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = stringResource(Res.string.add_account_option1_headline),
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )

                    Text(
                        text = stringResource(Res.string.add_account_option1_text),
                        textAlign = TextAlign.Center
                    )
                }

                Icon(Icons.Outlined.ChevronRight, null, modifier = Modifier.padding(8.dp))
            }
        }


        ElevatedCard(
            enabled = !proxyRequired || proxyConfigured,
            onClick = { onPageChanged(AddPrincipalBottomSheetPage.SELECT_FROM_LIST) }
        ) {

            Box(
                contentAlignment = Alignment.CenterEnd
            ) {
                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 36.dp)
                ) {


                    Text(
                        text = stringResource(Res.string.add_account_option_x, 2),
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = stringResource(Res.string.add_account_option2_headline),
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )

                    Text(
                        text = stringResource(Res.string.add_account_option2_text),
                        textAlign = TextAlign.Center
                    )
                }

                Icon(Icons.Outlined.ChevronRight, null, modifier = Modifier.padding(8.dp))
            }
        }
    }
}

@Composable
fun AddAccountScreen(
    processingState: ProcessingState,
    //onAction: (AccountListAction.OnAddPrincipal) -> Unit,
    onCredentialsUpdated: (Credentials?) -> Unit,
    onKeyboardDone: () -> Unit,
    modifier: Modifier = Modifier,
    showCorsHint: Boolean = false,
    permissionChecker: PermissionChecker = koinInject()
) {

    var server by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    val passwordState = rememberTextFieldState()
    var isPasswordVisible by rememberSaveable { mutableStateOf(false) }
    var serverDropdownMenuExpanded by remember { mutableStateOf(false) }
    var isServerTextFieldFocused by remember { mutableStateOf(false) }
    var isUsernameTextFieldFocused by remember { mutableStateOf(false) }

    val credentials by remember {
        derivedStateOf {
            val trimmedServer = server.trim()
            val trimmedUsername = username.trim()
            val effectiveServer = when {
                trimmedServer.isNotBlank() -> trimmedServer
                trimmedUsername.contains("@") -> trimmedUsername.substringAfter("@")
                else -> null
            }

            if (!effectiveServer.isNullOrBlank()) {
                val urlString = if (!effectiveServer.startsWith("http://") && !effectiveServer.startsWith("https://")) {
                    "https://$effectiveServer"
                } else {
                    effectiveServer
                }

                try {
                    Credentials(Url(urlString), trimmedUsername, passwordState.text.toString())
                } catch (_: Exception) {
                    null
                }
            } else null
        }
    }

    LaunchedEffect(credentials) {
        onCredentialsUpdated(credentials)
    }

    var localNetworkPermissionStatus by remember { mutableStateOf(PermissionStatus.NOT_APPLICABLE) }
    // This fires once on first composition, and again whenever the user comes back from the settings.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        localNetworkPermissionStatus = permissionChecker.status(AppPermission.LOCAL_NETWORK)
    }

    val permissionRequester = rememberPermissionRequester { permission, status ->
        if (permission == AppPermission.LOCAL_NETWORK)
            localNetworkPermissionStatus = status
    }
    
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {

        Text(
            text = stringResource(Res.string.add_account_spectacled_is_provider_independent),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 8.dp)
        )

        Text(
            text = stringResource(Res.string.add_account_option1_text),
            textAlign = TextAlign.Center
        )

        val error = processingState as? ProcessingState.Error
        AnimatedVisibility(error != null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = error?.message ?: "",
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
                error?.detail?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center
                    )
                }
                // Only where no answer came back: a server that answered (wrong password, not
                // found) was clearly reachable, so CORS cannot be the cause.
                if (showCorsHint && error?.requestFailed == true) {
                    Text(
                        text = stringResource(Res.string.direct_connection_cors_hint),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            OutlinedTextField(
                value = server,
                onValueChange = { server = it },
                placeholder = { Text("https://") },
                supportingText = {
                    val trimmedServer = server.trim()
                    val isInsecure = trimmedServer.startsWith("http://")
                    val inferred = if (server.isBlank() && username.contains("@")) {
                        val domain = username.substringAfter("@").trim()
                        if (domain.isNotEmpty()) "https://$domain" else null
                    } else null
                    val isPrivateNetwork = credentials?.server?.host?.let { isPrivateNetworkHost(it) } ?: false

                    Column {
                        AnimatedVisibility(inferred?.isNotBlank() == true) {
                            Text(stringResource(Res.string.server_inferred, inferred?:""))
                        }

                        AnimatedVisibility(isInsecure) {
                            Text(
                                text = stringResource(Res.string.insecure_connection_warning),
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        AnimatedVisibility(!isServerTextFieldFocused
                                && !(isUsernameTextFieldFocused && trimmedServer.isEmpty())  // prevent message while user is typing and server is inferred
                                && isPrivateNetwork
                                && localNetworkPermissionStatus != PermissionStatus.NOT_APPLICABLE
                        ) {

                            Column {

                                val (tint, message) = when (localNetworkPermissionStatus) {
                                    PermissionStatus.GRANTED -> Pair(
                                        MaterialTheme.colorScheme.primary,
                                        stringResource(Res.string.local_network_permission_granted)
                                    )
                                    PermissionStatus.DENIED -> Pair(
                                        MaterialTheme.colorScheme.error,
                                        stringResource(Res.string.local_network_permission_not_granted)
                                    )
                                    // iOS cannot be asked, and raises its own prompt on the first connection.
                                    else -> Pair(
                                        MaterialTheme.colorScheme.onSurfaceVariant,
                                        stringResource(Res.string.local_network_permission_unknown)
                                    )
                                }

                                Text(
                                    text = message,
                                    color = tint,
                                    style = MaterialTheme.typography.labelSmall
                                )

                                TextButton(onClick = {
                                    // DENIED is the one state the OS may still be willing to prompt for, so ask
                                    // there and send everyone else to settings: GRANTED can only be revoked there,
                                    // and UNKNOWN is iOS, which has nothing to ask through.
                                    if (localNetworkPermissionStatus == PermissionStatus.DENIED)
                                        permissionRequester.request(AppPermission.LOCAL_NETWORK)
                                    else
                                        permissionChecker.openAppSettings()
                                }) {
                                    Text(stringResource(Res.string.local_network_permission_manage))
                                }
                            }
                        }
                    }
                },
                label = { Text(stringResource(Res.string.server_optional)) },
                trailingIcon = {
                    TextButton(
                        onClick = { serverDropdownMenuExpanded = !serverDropdownMenuExpanded },
                    ) {
                        Icon(Icons.Outlined.MoreVert, null)

                        DropdownMenu(
                            expanded = serverDropdownMenuExpanded,
                            onDismissRequest = { serverDropdownMenuExpanded = false }
                        ) {

                            CalDavProvider.entries.filter { it.calDavUrl != null }.forEach { provider ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = provider.providerName,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = provider.calDavUrl?:"",
                                                overflow = TextOverflow.Ellipsis,
                                                maxLines = 1,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    },
                                    onClick = {
                                        server = provider.calDavUrl?:""
                                        serverDropdownMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    keyboardType = KeyboardType.Uri,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier
                    .width(400.dp)
                    .onFocusChanged { isServerTextFieldFocused = it.isFocused}
            )

            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                placeholder = { Text(stringResource(Res.string.username)) },
                label = { Text(stringResource(Res.string.username)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    keyboardType = KeyboardType.Email,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier.width(400.dp).onFocusChanged { isUsernameTextFieldFocused = it.isFocused}
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {

                OutlinedSecureTextField(
                    state = passwordState,
                    label = { Text(stringResource(Res.string.password)) },
                    textObfuscationMode = if (isPasswordVisible) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
                    trailingIcon = {
                        IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                            Crossfade(isPasswordVisible) { visible ->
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
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        keyboardType = KeyboardType.Password,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Done
                    ),
                    onKeyboardAction = { onKeyboardDone() },
                    modifier = Modifier.width(340.dp)
                )

                IconButton(
                    onClick = { onKeyboardDone() },
                    colors = IconButtonDefaults.iconButtonColors(
                        contentColor = ButtonDefaults.textButtonColors().contentColor, 
                        disabledContentColor = ButtonDefaults.textButtonColors().disabledContentColor
                    ),
                    enabled = credentials != null && processingState !is ProcessingState.Processing,
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Crossfade(processingState is ProcessingState.Processing) { isProcessing ->
                        if(isProcessing)
                            CircularProgressIndicator(modifier = Modifier.size(40.dp))
                        else
                            Icon(
                                imageVector = Icons.Outlined.ArrowCircleRight,
                                contentDescription = stringResource(Res.string.add_account),
                                modifier = Modifier.size(40.dp)
                            )
                    }
                }
            }
        }
    }
}


@Composable
fun ChooseProviderScreen(
    modifier: Modifier = Modifier,
    spectacledVariant: SpectacledVariant = koinInject()
) {

    val requiredComponent = spectacledVariant.mainCalendarComponent
    val providers = CalDavProvider.entries.filter {
        it.supportedCalendarComponents.contains(requiredComponent)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {

        Text(
            text = stringResource(Res.string.add_account_spectacled_is_provider_independent),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 8.dp)
        )

        Text(
            text = stringResource(Res.string.add_account_option2_text),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(Res.string.add_account_option2_recommendation_info),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelSmall
        )

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = stringResource(Res.string.add_account_option2_recommended_providers),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleLarge
        )

        Column {

            CalDavProviderCategory.entries.forEach { category ->

                val providersInCategory = providers.filter { it.category == category }
                if (providersInCategory.isEmpty()) return@forEach

                Text(
                    text = stringResource(category.headline),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp)
                )

                providersInCategory.forEach { calDavProvider ->
                    CalDavProviderChip(calDavProvider = calDavProvider)
                }
            }
        }

    }
}


@Composable
private fun CalDavProviderChip(
    calDavProvider: CalDavProvider,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current

    AssistChip(
        onClick = { uriHandler.openUri(calDavProvider.url) },
        label = {
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(8.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    calDavProvider.tags.forEach { tag ->
                        Badge { Text(stringResource(tag)) }
                    }
                }
                Text(
                    text = calDavProvider.providerName,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(stringResource(calDavProvider.description))

                if (calDavProvider.hasTodo && !calDavProvider.hasJournal) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(Res.string.add_account_provider_tasks_only_warning),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        },
        trailingIcon = {
            IconButton(
                onClick = { uriHandler.openUri(calDavProvider.url) }
            ) {
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, stringResource(Res.string.open_in_browser))
            }
        },
        modifier = modifier.padding(vertical = 2.dp)
    )
}

@Preview
@Composable
private fun AddAccountScreen_Preview_Idle() {
    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        Scaffold {
            AddPrincipalBottomSheet(
                processingState = ProcessingState.Idle,
                isFirstAccount = true,
                userAppPreferencesStore = UserAppPreferencesStore.getEmptyPreferenceStoreForPreview(SpectacledVariant.JOURNALS),
                onAction = {},
                onDismiss = {},
                spectacledVariant = SpectacledVariant.JOURNALS
            )
        }
    }
}

@Preview
@Composable
private fun AddAccountScreen_Preview_Processing() {
    AppTheme(spectacledVariant = SpectacledVariant.NOTES) {
        Scaffold {
            AddPrincipalBottomSheet(
                processingState = ProcessingState.Processing,
                isFirstAccount = false,
                userAppPreferencesStore = UserAppPreferencesStore.getEmptyPreferenceStoreForPreview(SpectacledVariant.NOTES),
                onAction = {},
                onDismiss = {},
                spectacledVariant = SpectacledVariant.NOTES
            )
        }
    }
}


@Preview
@Composable
private fun ChooseProviderScreen_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.TASKS) {
        Scaffold {
            ChooseProviderScreen(spectacledVariant = SpectacledVariant.TASKS)
        }

    }
}

@Preview
@Composable
private fun AddAccountScreen_Preview_Error() {
    AppTheme(spectacledVariant = SpectacledVariant.TASKS) {
        Scaffold {
            AddAccountScreen(
                processingState = ProcessingState.Error("This is an error"),
                onCredentialsUpdated = {},
                //onAction = {}
                onKeyboardDone = {},
                permissionChecker = object : PermissionChecker {
                    override fun status(permission: AppPermission) = PermissionStatus.NOT_APPLICABLE
                    override fun openAppSettings() {}
                }
            )
        }

    }
}


@Preview
@Composable
private fun AddAccountScreen_Preview_CORS_hint() {
    AppTheme(spectacledVariant = SpectacledVariant.TASKS) {
        Scaffold {
            AddAccountScreen(
                processingState = ProcessingState.Error("This is an error", requestFailed = true),
                showCorsHint = true,
                onCredentialsUpdated = {},
                //onAction = {}
                onKeyboardDone = {},
                permissionChecker = object : PermissionChecker {
                    override fun status(permission: AppPermission) = PermissionStatus.NOT_APPLICABLE
                    override fun openAppSettings() {}
                }
            )
        }

    }
}

@Preview
@Composable
private fun CalDavProviderChip_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        Scaffold {
            CalDavProviderChip(CalDavProvider.FASTMAIL)
        }

    }
}