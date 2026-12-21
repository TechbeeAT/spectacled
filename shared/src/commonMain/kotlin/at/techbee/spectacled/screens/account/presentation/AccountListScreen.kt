package at.techbee.spectacled.screens.account.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.account.presentation.components.CalendarCard
import at.techbee.spectacled.screens.account.presentation.components.PrincipalListItem
import at.techbee.spectacled.screens.core.domain.CalDavPrivilege
import at.techbee.spectacled.screens.core.domain.Calendar
import at.techbee.spectacled.screens.core.domain.CalendarSyncStatusType
import at.techbee.spectacled.screens.core.domain.HomeCollection
import at.techbee.spectacled.screens.core.domain.Principal
import at.techbee.spectacled.screens.core.getPlatform
import at.techbee.spectacled.screens.core.presentation.components.SplashScreen
import at.techbee.spectacled.theme.AppTheme
import io.ktor.http.Url
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.add_folder
import spectacled.shared.generated.resources.insufficient_access_rights_create_folder
import spectacled.shared.generated.resources.no_account_connected_yet
import spectacled.shared.generated.resources.no_compatible_folders_found


@Composable
fun AccountListScreen(
    state: AccountListState,
    onAction: (AccountListAction) -> Unit,
    modifier: Modifier = Modifier,
    spectacledVariant: SpectacledVariant = koinInject()
) {

    PullToRefreshBox(
        isRefreshing = state.processingState == ProcessingState.Processing,
        onRefresh = { onAction(AccountListAction.OnRerunAccountDiscovery(state.principals))  },
        enabled = getPlatform().platform.isMobile,
        modifier = modifier
    ) {

        if (state.principals.isEmpty()) {
            SplashScreen(
                spectacledVariant = spectacledVariant,
                showProgressIndicator = false,
                text = stringResource(Res.string.no_account_connected_yet),
                reducedAlpha = true,
                modifier = Modifier.fillMaxSize()
            )
        } else {

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(1.dp),
                modifier = Modifier.fillMaxSize()
            ) {

                state.principals.forEachIndexed { indexPrincipal, principal ->

                    val principalHomeCollections = state.homeCollections.filter { it.principalId == principal.id }
                    val principalInEditMode = state.editFoldersOfPrincipal?.id == principal.id

                    item {
                        PrincipalListItem(
                            principal = principal,
                            homeCollections = principalHomeCollections,
                            calendars = state.calendars.filter { calendar -> principalHomeCollections.any { homeCollection -> homeCollection.id == calendar.homeCollectionId } },
                            folderEditEnabled = state.editFoldersOfPrincipal?.id == principal.id,
                            onAction = onAction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    bottom = 8.dp,
                                    top = if (indexPrincipal != 0) 24.dp else 0.dp
                                )
                                .animateItem()
                        )
                    }

                    principalHomeCollections.forEach { homeCollection ->
                        val calendars = state.calendars.filter { it.homeCollectionId == homeCollection.id }
                        if (calendars.isEmpty()) {
                            item {
                                Text(
                                    text = stringResource(Res.string.no_compatible_folders_found),
                                    fontStyle = FontStyle.Italic
                                )

                                if (homeCollection.canBind()) {
                                    Button(
                                        onClick = {
                                            onAction(
                                                AccountListAction.OnShowCreateOrUpdateCalendarBottomSheet(
                                                    principal,
                                                    homeCollection,
                                                    Calendar.getNewCalendar(homeCollection)
                                                )
                                            )
                                        },
                                        modifier = Modifier.padding(8.dp)
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Outlined.CreateNewFolder, null)
                                            Text(stringResource(Res.string.add_folder))
                                        }

                                    }
                                } else {
                                    Text(
                                        text = stringResource(Res.string.insufficient_access_rights_create_folder),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        itemsIndexed(calendars, key = { _, calendar -> calendar.id }) { indexCalendar, calendar ->

                            if(!principalInEditMode && calendar.calendarSyncStatus?.type == CalendarSyncStatusType.DISABLED)
                                return@itemsIndexed  // skip calendar if disabled unless it's edit mode

                            CalendarCard(
                                principal = principal,
                                homeCollection = homeCollection,
                                calendar = calendar,
                                editEditFoldersModeEnabled = principalInEditMode,
                                isFirst = indexCalendar == 0,
                                isLast = indexCalendar == calendars.lastIndex,
                                onAction = onAction,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem(),
                            )
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(112.dp))
                }
            }
        }
    }
}



@Preview
@Composable
private fun FolderListScreen_edit_off_Preview() {

    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        Scaffold(modifier = Modifier.fillMaxSize()) {
            AccountListScreen(
                state = AccountListState().copy(
                    principals = listOf(
                        Principal.getPrincipalForPreview().copy(
                            id = 0,
                            principalUrl = Url("https://example.com"),
                            displayName = "My Account"
                        ),
                        Principal.getPrincipalForPreview().copy(
                            id = 1,
                            principalUrl = Url("https://example2.com"),
                            displayName = "My Account2"
                        ),
                    ),
                    homeCollections = listOf(HomeCollection.getHomeCollectionForPreview()),
                    calendars = listOf(Calendar.getCalendarForPreview())
                ),
                onAction = { },
                spectacledVariant = SpectacledVariant.JOURNALS
            )
        }
    }
}

@Preview
@Composable
private fun FolderListScreen_edit_on_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        Scaffold(modifier = Modifier.fillMaxSize()) {
            AccountListScreen(
                state = AccountListState().copy(
                    principals = listOf(
                        Principal.getPrincipalForPreview().copy(
                            principalUrl = Url("https://example.com"),
                            displayName = "My Account"
                        ),
                    ),
                    homeCollections = listOf(HomeCollection.getHomeCollectionForPreview()),
                    calendars = listOf(Calendar.getCalendarForPreview()),
                    editFoldersOfPrincipal = Principal.getPrincipalForPreview()
                ),
                onAction = { },
                spectacledVariant = SpectacledVariant.JOURNALS
            )
        }
    }
}

@Preview
@Composable
private fun FolderListScreen_edit_off_empty_without_rights_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        Scaffold(modifier = Modifier.fillMaxSize()) {
            AccountListScreen(
                state = AccountListState().copy(
                    principals = listOf(
                        Principal.getPrincipalForPreview().copy(
                            principalUrl = Url("https://example.com"),
                            displayName = "My Account"
                        ),
                    ),
                    homeCollections = listOf(HomeCollection.getHomeCollectionForPreview())
                ),
                onAction = { },
                spectacledVariant = SpectacledVariant.JOURNALS
            )
        }
    }
}

@Preview
@Composable
private fun FolderListScreen_edit_off_empty_with_rights_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        Scaffold(modifier = Modifier.fillMaxSize()) {
            AccountListScreen(
                state = AccountListState().copy(
                    principals = listOf(
                        Principal.getPrincipalForPreview().copy(
                            principalUrl = Url("https://example.com"),
                            displayName = "My Account"
                        ),
                    ),
                    homeCollections = listOf(
                        HomeCollection.getHomeCollectionForPreview().copy(
                            calDavPrivileges = listOf(CalDavPrivilege.WRITE)
                        )
                    ),
                ),
                onAction = { },
                spectacledVariant = SpectacledVariant.JOURNALS
            )
        }
    }
}

@Preview
@Composable
private fun FolderListScreen_no_accounts_Preview() {
    AppTheme(spectacledVariant = SpectacledVariant.JOURNALS) {
        Scaffold(modifier = Modifier.fillMaxSize()) {
            AccountListScreen(
                state = AccountListState(),
                onAction = { },
                spectacledVariant = SpectacledVariant.NOTES
            )
        }
    }
}
