package at.techbee.spectacled.screens.account.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.core.PlatformSyncTrigger
import at.techbee.spectacled.screens.core.alarm.AlarmCoordinator
import at.techbee.spectacled.screens.core.data.Credentials
import at.techbee.spectacled.screens.core.data.PlatformCredentialStore
import at.techbee.spectacled.screens.core.data.PlatformUserAppPreferencesStore
import at.techbee.spectacled.screens.core.data.webdav.DeleteCalendarResult
import at.techbee.spectacled.screens.core.data.webdav.DiscoverCalendarsResult
import at.techbee.spectacled.screens.core.data.webdav.DiscoverHomeCollectionsResult
import at.techbee.spectacled.screens.core.data.webdav.DiscoverPrincipalsResult
import at.techbee.spectacled.screens.core.data.webdav.UpsertCalendarResult
import at.techbee.spectacled.screens.core.data.webdav.WebDavRemoteCalendarDataSource
import at.techbee.spectacled.screens.core.data.webdav.isNetworkError
import at.techbee.spectacled.screens.core.domain.Calendar
import at.techbee.spectacled.screens.core.domain.CalendarSyncStatus
import at.techbee.spectacled.screens.core.domain.CalendarSyncStatusType
import at.techbee.spectacled.screens.core.domain.HomeCollection
import at.techbee.spectacled.screens.core.domain.Principal
import at.techbee.spectacled.screens.core.domain.repository.CalendarRepository
import at.techbee.spectacled.screens.core.ioDispatcher
import io.github.aakira.napier.Napier
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.account_added_updated
import spectacled.shared.generated.resources.account_error_not_caldav
import spectacled.shared.generated.resources.account_error_server_unreachable
import spectacled.shared.generated.resources.account_successfully_removed
import spectacled.shared.generated.resources.credentials_not_found
import spectacled.shared.generated.resources.credentials_not_found_readd_account
import spectacled.shared.generated.resources.folder_no_connection
import spectacled.shared.generated.resources.folder_successfully_added_updated
import spectacled.shared.generated.resources.folder_successfully_deleted
import spectacled.shared.generated.resources.folders_removed_not_on_server
import spectacled.shared.generated.resources.folders_synced
import spectacled.shared.generated.resources.login_message_forbidden
import spectacled.shared.generated.resources.login_message_not_authorized
import spectacled.shared.generated.resources.server_not_found
import spectacled.shared.generated.resources.some_folders_failed_to_sync
import spectacled.shared.generated.resources.sync_status_not_authorized
import spectacled.shared.generated.resources.sync_status_not_found
import spectacled.shared.generated.resources.unknown_error
import spectacled.shared.generated.resources.unnamed_folder
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes


/** how long the accounts screen is shown before the welcome bottom sheet slides in on first run */
private val WELCOME_BOTTOM_SHEET_DELAY = 500.milliseconds
/** How long to wait for a requested sync to finish before giving up on reporting its result */
private val SYNC_RESULT_TIMEOUT = 2.minutes

class AccountListViewModel(
    private val calendarRepository: CalendarRepository,
    private val credentialStore: PlatformCredentialStore,
    private val platformSyncTrigger: PlatformSyncTrigger,
    private val webDavCalendarDataSource: WebDavRemoteCalendarDataSource,
    private val alarmCoordinator: AlarmCoordinator,
    val spectacledVariant: SpectacledVariant,
    val userAppPreferencesStore: PlatformUserAppPreferencesStore
    ): ViewModel() {

    private val _state = MutableStateFlow(AccountListState())
    val state = _state.asStateFlow()

    private var observationJob: Job? = null
    private var syncResultJob: Job? = null

    /** guards the one-time, first-run auto-opening of the add-principal bottom sheet */
    private var initialPrincipalsHandled = false

    init {
        load()
    }

    fun load() {
        observationJob?.cancel()
        observationJob = viewModelScope.launch {
            launch { observePrincipals() }
            launch { observeHomeCollections() }
            launch { observeCalendars() }
        }
    }

    private suspend fun observePrincipals() {
        Napier.d("Observing principals")
        calendarRepository.getAllPrincipalsFlow().collect { principals ->
            _state.update { state -> state.copy(principals = principals) }

            // Welcome the user with the add-principal bottom sheet if there is no principal yet.
            // Only the first emission is considered, so that dismissing the sheet sticks and so
            // that removing the last account later doesn't make it pop up again.
            if (!initialPrincipalsHandled) {
                initialPrincipalsHandled = true
                if (principals.isEmpty()) {
                    // launched separately so the delay doesn't stall the principals flow
                    viewModelScope.launch {
                        delay(WELCOME_BOTTOM_SHEET_DELAY)  // let the screen draw first, the sheet then slides in over it
                        _state.update { state -> state.copy(showAddPrincipalBottomSheet = true) }
                    }
                }
            }
        }
    }

    private suspend fun observeHomeCollections() {
        Napier.d("Observing homeCollections")
        calendarRepository.getAllHomeCollectionsFlow().collect { homeCollections ->
            _state.update { state -> state.copy(
                homeCollections = homeCollections
            ) }
        }
    }

    private suspend fun observeCalendars() {
        Napier.d("Observing calendars")
        calendarRepository.getAllCalendarsFlow().collect { calendars ->
            _state.update { state -> state.copy(
                calendars = calendars
            ) }
        }
    }

    fun onAction(action: AccountListAction) {
        when (action) {
            is AccountListAction.OnShowAboutBottomSheet -> { _state.update { it.copy(showAboutBottomSheet = action.show ?: !it.showAboutBottomSheet) } }
            is AccountListAction.OnShowAddPrincipalBottomSheet -> { _state.update { it.copy(showAddPrincipalBottomSheet = action.show ?: !it.showAddPrincipalBottomSheet, processingState = ProcessingState.Idle) } }
            is AccountListAction.OnShowDeleteCalendarDialog -> { _state.update { it.copy(showDeleteCalendarDialog = action, processingState = ProcessingState.Idle) } }
            is AccountListAction.OnShowRemovePrincipalDialog -> { _state.update { it.copy(showRemovePrincipalDialog = action) } }
            is AccountListAction.OnShowCreateOrUpdateCalendarBottomSheet -> { _state.update { it.copy(showAddOrUpdateCalendarBottomSheet = action, processingState = ProcessingState.Idle) } }
            is AccountListAction.OnEditAccountFolders -> { _state.update { it.copy(editFoldersOfPrincipal = action.principal) } }
            is AccountListAction.OnUpdateSnackbar -> { _state.update { it.copy(snackbarText = action.message) } }
            is AccountListAction.OnRemovePrincipal -> { removePrincipal(action.principal) }
            is AccountListAction.OnCalendarClicked -> {} // handled in screen
            is AccountListAction.OnDeleteCalendar -> { deleteCalendar(action.principal, action.calendar) }
            is AccountListAction.OnAddPrincipal -> { runAccountDiscovery(action.credentials) }
            is AccountListAction.OnCreateOrUpdateCalendar -> { createOrUpdateCalendar(action.principal, action.homeCollection, action.calendar) }
            is AccountListAction.OnDismissCreateOrUpdateCalendarBottomSheet -> { _state.update { it.copy(showAddOrUpdateCalendarBottomSheet = null) } }
            is AccountListAction.OnSyncCalendars -> { onSyncCalendars(action.calendars) }
            is AccountListAction.OnRerunAccountDiscovery -> { rerunAccountDiscovery(action.principals) }
            is AccountListAction.OnUpdatePrincipalPassword -> { rerunAccountDiscovery(action.principal, action.newPassword) }
            is AccountListAction.OnShowSyncInfoDialog -> { _state.update { it.copy(showSyncInfoDialog = action) } }
            is AccountListAction.OnShowUpdatePrincipalPasswordBottomSheet -> {
                _state.update { it.copy(
                    showUpdatePrincipalPasswordBottomSheet = action,
                    showSyncInfoDialog = null,
                    processingState = ProcessingState.Idle
                ) }
            }
            is AccountListAction.OnDismissSyncInfoDialog -> { _state.update { it.copy(showSyncInfoDialog = null) } }
            AccountListAction.OnDismissUpdatePrincipalPasswordBottomSheet -> { _state.update { it.copy(showUpdatePrincipalPasswordBottomSheet = null) } }
            is AccountListAction.OnShowSettingsBottomSheet -> { _state.update { it.copy(showSettingsBottomSheet = action.show) } }
            is AccountListAction.OnToggleSyncEnabled -> { onToggleSyncEnabled(action.calendarId, action.enabled)}
        }
    }


    private fun removePrincipal(principal: Principal) {

        _state.update { it.copy(processingState = ProcessingState.Processing) }
        viewModelScope.launch {
            credentialStore.clear(principal.principalUrl)
            calendarRepository.deletePrincipal(principal.id)
            alarmCoordinator.reconcile()   // its entries' alarms are gone with it
            _state.update { it.copy(
                processingState = ProcessingState.Success(message = getString(Res.string.account_successfully_removed)),
                showRemovePrincipalDialog = null,
                snackbarText = getString(Res.string.account_successfully_removed)
            ) }
        }
    }


    private fun deleteCalendar(principal: Principal, calendar: Calendar) {

        if(state.value.homeCollections.find { homeCollection -> homeCollection.id == calendar.homeCollectionId }?.canUnbind() != true)
            return

        _state.update { it.copy(processingState = ProcessingState.Processing) }
        viewModelScope.launch(ioDispatcher) {

            try {
                val credentials = credentialStore.load(principal.principalUrl) ?: throw Exception(getString(Res.string.credentials_not_found))

                webDavCalendarDataSource.deleteCalendar(calendar, credentials).let { remoteResult ->

                    when (remoteResult) {
                        is DeleteCalendarResult.SuccessfullyDeleted, is DeleteCalendarResult.AlreadyDeleted -> {
                            calendarRepository.deleteCalendar(calendar.id)
                            alarmCoordinator.reconcile()
                            _state.update { it.copy(
                                processingState = ProcessingState.Success(message = getString(Res.string.folder_successfully_deleted)),
                                editFoldersOfPrincipal = null,
                                showDeleteCalendarDialog = null,
                                snackbarText = getString(Res.string.folder_successfully_deleted),
                            ) }
                        }
                        is DeleteCalendarResult.Failed -> _state.update { it.copy(
                            processingState = ProcessingState.Error(message = remoteResult.message, detail = remoteResult.details),
                            snackbarText = remoteResult.message
                        ) }
                    }
                }
            } catch (e: Exception) {
                val message = if(e.isNetworkError()) getString(Res.string.folder_no_connection) else e.message ?: getString(Res.string.unknown_error)
                _state.update { it.copy(
                    processingState = ProcessingState.Error(message = message, detail = e.stackTraceToString())
                ) }
            }
        }
    }

    private fun rerunAccountDiscovery(principal: Principal) = rerunAccountDiscovery(principal, null)

    private fun rerunAccountDiscovery(principals: List<Principal>) {
            principals.forEach { principal -> rerunAccountDiscovery(principal) }
    }

    private fun rerunAccountDiscovery(principal: Principal, newPassword: String?) {

        viewModelScope.launch {
            val credentials = credentialStore.load(principal.principalUrl)?.let {
                if(newPassword != null)
                    Credentials(it.server, it.username, newPassword)
                else
                    it
            }

            if(credentials == null)
                _state.update { it.copy(
                    processingState = ProcessingState.Error(message = getString(Res.string.credentials_not_found)),
                    snackbarText = getString(Res.string.credentials_not_found_readd_account)
                ) }
            else
                runAccountDiscovery(credentials)
        }
    }

    private fun runAccountDiscovery(credentials: Credentials) {

        Napier.d("Adding principals")
        _state.update { it.copy(processingState = ProcessingState.Processing) }

        // Run the whole discovery pipeline off the Main dispatcher. On Compose Desktop the
        // viewModelScope's Main dispatcher does not reliably resume suspended network
        // continuations (nor the HttpTimeout timer), so leaving this on Main makes discovery
        // hang forever without ever hitting a timeout. IO resumes reliably on every platform.
        viewModelScope.launch(ioDispatcher) {
            try {

                // STEP 1: Discover principals
                val discoverPrincipalsResult = webDavCalendarDataSource.discoverPrincipals(credentials.server, credentials)
                when(discoverPrincipalsResult) {
                    is DiscoverPrincipalsResult.Failed -> {
                        // A plain hint where the status has one, else the technical message. Only here:
                        // the later steps use URLs the server returned, not the address the user typed.
                        val status = discoverPrincipalsResult.status
                        val error = when(status) {
                            HttpStatusCode.OK, HttpStatusCode.BadRequest, HttpStatusCode.NotFound,
                            HttpStatusCode.MethodNotAllowed, HttpStatusCode.NotImplemented -> Res.string.account_error_not_caldav
                            // Gateway errors come from a proxy (ours or a reverse proxy) that couldn't reach the server.
                            HttpStatusCode.BadGateway, HttpStatusCode.GatewayTimeout -> Res.string.account_error_server_unreachable
                            else -> null
                        }?.let { ProcessingState.Error(message = getString(it), detail = status.toDetail()) }
                            ?: ProcessingState.Error(message = discoverPrincipalsResult.message, detail = discoverPrincipalsResult.details)
                        _state.update { it.copy(processingState = error) }
                        return@launch
                    }
                    DiscoverPrincipalsResult.NotAuthorized -> {
                        _state.update { it.copy(processingState = ProcessingState.Error(message = getString(Res.string.login_message_forbidden))) }
                        return@launch
                    }
                    DiscoverPrincipalsResult.NotFound -> {
                        // The server answered, so it exists - there's just no CalDAV at this address.
                        _state.update { it.copy(processingState = ProcessingState.Error(
                            message = getString(Res.string.account_error_not_caldav),
                            detail = HttpStatusCode.NotFound.toDetail()
                        )) }
                        return@launch
                    }
                    is DiscoverPrincipalsResult.Success -> {
                        if(discoverPrincipalsResult.principals.isEmpty()) {
                            _state.update { it.copy(processingState = ProcessingState.Error(message = getString(Res.string.account_error_not_caldav), detail = "No principal found")) }
                            return@launch
                        }
                        discoverPrincipalsResult.principals.forEach { principal ->
                            //principals are upserted with the discovery of homesets to avoid double db operations
                            credentialStore.save(Credentials(principal.principalUrl, credentials.username, credentials.password))
                            Napier.d("Credentials saved for principal ${principal.principalUrl}")
                        }
                    }
                }

                // STEP 2: discover home collections and update principal
                // Any failure below is remembered, so that the final success state doesn't overwrite the error
                // and calendars of a principal that couldn't be fully discovered are not removed locally.
                val failedPrincipalUrls = mutableSetOf<Url>()
                val calendarsToSync = mutableListOf<Calendar>()
                val removedCalendarsNotOnServer = mutableListOf<Calendar>()
                discoverPrincipalsResult.principals.forEach { principal ->

                    val discoveredHomeCollections = mutableListOf<HomeCollection>()
                    val discoveredCalendars = mutableListOf<Calendar>()

                    when(val discoverHomeCollectionsResult = webDavCalendarDataSource.discoverHomeCollections(principal, credentials)) {
                        is DiscoverHomeCollectionsResult.Failed -> {
                            failedPrincipalUrls.add(principal.principalUrl)
                            _state.update { it.copy(
                                processingState = ProcessingState.Error(
                                    message = discoverHomeCollectionsResult.message,
                                    detail = discoverHomeCollectionsResult.details
                                )
                            ) }
                        }
                        DiscoverHomeCollectionsResult.NotAuthorized -> {
                            failedPrincipalUrls.add(principal.principalUrl)
                            _state.update { it.copy(processingState = ProcessingState.Error(message = getString(Res.string.login_message_not_authorized))) }
                        }
                        DiscoverHomeCollectionsResult.NotFound -> {
                            failedPrincipalUrls.add(principal.principalUrl)
                            _state.update { it.copy(processingState = ProcessingState.Error(
                                message = getString(Res.string.server_not_found),
                                detail = "Principal not found: ${principal.principalUrl}"
                            )) }
                        }
                        is DiscoverHomeCollectionsResult.Success -> {
                            principal.displayName = discoverHomeCollectionsResult.principalDisplayName
                            principal.calendarUserAddressSet = discoverHomeCollectionsResult.principalCalendarUserAddressSet

                            calendarRepository.upsertPrincipal(principal)
                            discoveredHomeCollections.addAll(discoverHomeCollectionsResult.homeCollections)
                        }
                    }

                    // STEP 3: Discover Calendars
                    discoveredHomeCollections.forEach { homeCollection ->
                        when(val discoverCalendarsResult = webDavCalendarDataSource.discoverCalendars(
                            homeCollection = homeCollection,
                            credentials = credentials
                        )) {
                            is DiscoverCalendarsResult.Failed -> {
                                failedPrincipalUrls.add(principal.principalUrl)
                                _state.update { it.copy(
                                    processingState = ProcessingState.Error(
                                        message = discoverCalendarsResult.message,
                                        detail = discoverCalendarsResult.details
                                    )
                                ) }
                            }
                            DiscoverCalendarsResult.NotAuthorized -> {
                                failedPrincipalUrls.add(principal.principalUrl)
                                _state.update { it.copy(processingState = ProcessingState.Error(message = getString(Res.string.login_message_not_authorized))) }
                            }
                            DiscoverCalendarsResult.NotFound -> {
                                failedPrincipalUrls.add(principal.principalUrl)
                                _state.update { it.copy(processingState = ProcessingState.Error(message = getString(Res.string.server_not_found))) }
                            }
                            is DiscoverCalendarsResult.Success -> {
                                homeCollection.calDavPrivileges = discoverCalendarsResult.calDavPrivileges
                                calendarRepository.upsertHomeCollection(homeCollection, principal.principalUrl)

                                discoverCalendarsResult.calendars.forEach { calendar ->

                                    if(calendar.supportedComponents.none { it == spectacledVariant.mainCalendarComponent })
                                        return@forEach     // skip calendars that don't support the mainCalendarComponent of the app

                                    // the sync status (incl. a disabled sync) and sync token of known calendars are kept by the upsert
                                    calendarRepository.upsertCalendar(calendar = calendar, homeCollectionUrl = homeCollection.url)
                                }
                                discoveredCalendars.addAll(discoverCalendarsResult.calendars)
                            }
                        }
                    }

                    // reload calendars from DB, remove calendars that haven't been returned
                    // (only if the discovery was complete, otherwise we would remove calendars that just weren't fetched)
                    if(principal.principalUrl in failedPrincipalUrls)
                        return@forEach

                    val localCalendars = calendarRepository.getCalendarsForPrincipalUrl(principal.principalUrl.toString())
                    val removedCalendars = localCalendars.filter { localCalendar -> discoveredCalendars.none { calendar -> calendar.url == localCalendar.url}  }
                    removedCalendars.forEach { calendarRepository.deleteCalendar(it.id) }
                    if (removedCalendars.isNotEmpty())
                        alarmCoordinator.reconcile()
                    removedCalendarsNotOnServer.addAll(removedCalendars)

                    calendarsToSync.addAll(localCalendars - removedCalendars.toSet())
                }

                // Only report success (and close the bottom sheet) if every principal was discovered completely,
                // otherwise keep the error state set above so the user can see what went wrong.
                // Folders removed because they are gone on the server are worth more than the success message
                val removedFoldersMessage = removedCalendarsNotOnServer
                    .takeIf { it.isNotEmpty() }
                    ?.let { removedFoldersMessage(it) }
                if(failedPrincipalUrls.isEmpty()) {
                    _state.update { it.copy(
                        showAddPrincipalBottomSheet = false,
                        processingState = ProcessingState.Success(getString(Res.string.account_added_updated)),
                        snackbarText = removedFoldersMessage ?: getString(Res.string.account_added_updated)
                    ) }
                    onSyncCalendars(calendarsToSync)
                } else {
                    removedFoldersMessage?.let { message -> _state.update { it.copy(snackbarText = message) } }
                    // still sync what could be discovered, but don't let the sync result overwrite the error state
                    calendarsToSync
                        .filter { it.calendarSyncStatus?.type != CalendarSyncStatusType.DISABLED }
                        .map { it.id }
                        .takeIf { it.isNotEmpty() }
                        ?.let { platformSyncTrigger.requestImmediate(it) }
                }
            } catch (e: Exception) {
                // No answer at all (unknown host, refused, timeout): most often a typo in the address.
                val message = if (e.isNetworkError()) getString(Res.string.account_error_server_unreachable)
                    else e.message ?: getString(Res.string.unknown_error)
                _state.update { it.copy(
                    processingState = ProcessingState.Error(
                        message = message,
                        detail = e.message.takeIf { e.isNetworkError() },
                        requestFailed = true
                    ),
                    snackbarText = message
                ) }
            }
        }
    }

    private fun createOrUpdateCalendar(principal: Principal, homeCollection: HomeCollection, calendar: Calendar) {

        if(!homeCollection.canBind())
            return

        Napier.d("Adding calendar")
        _state.update { it.copy(processingState = ProcessingState.Processing) }

        viewModelScope.launch(ioDispatcher) {

            try {
                val credentials = credentialStore.load(principal.principalUrl) ?: throw Exception(getString(Res.string.credentials_not_found))
                val upsertCalendarResult = if(calendar.id == 0L) {
                    webDavCalendarDataSource.createCalendar(calendar, credentials)
                } else {
                    webDavCalendarDataSource.updateCalendar(calendar, credentials)
                }

                when(upsertCalendarResult) {
                    is UpsertCalendarResult.Success -> {
                        Napier.d("Saving Calendar")
                        calendarRepository.upsertCalendar(upsertCalendarResult.calendar, homeCollection.url)
                        Napier.d("Calendar ${calendar.displayName} added")
                        _state.update { it.copy(
                            editFoldersOfPrincipal = null,
                            snackbarText = getString(Res.string.folder_successfully_added_updated),
                            showAddOrUpdateCalendarBottomSheet = null,
                            processingState = ProcessingState.Success(getString(Res.string.folder_successfully_added_updated)),
                        ) }
                    }
                    UpsertCalendarResult.NotFound -> {
                        // The folder is gone on the server, so there is nothing left to delete there - remove the local copy
                        calendarRepository.deleteCalendar(calendar.id)
                        alarmCoordinator.reconcile()
                        val message = removedFoldersMessage(listOf(calendar))
                        _state.update { it.copy(
                            editFoldersOfPrincipal = null,
                            snackbarText = message,
                            showAddOrUpdateCalendarBottomSheet = null,
                            processingState = ProcessingState.Success(message),
                        ) }
                    }
                    is UpsertCalendarResult.Failed -> _state.update { it.copy(processingState = ProcessingState.Error(message = upsertCalendarResult.message, detail = upsertCalendarResult.details)) }
                }

            } catch (e: Exception) {
                val message = if(e.isNetworkError()) getString(Res.string.folder_no_connection) else e.message ?: getString(Res.string.unknown_error)
                _state.update { it.copy(processingState = ProcessingState.Error(message = message, detail = e.stackTraceToString())) }
                Napier.e(e.stackTraceToString())
            }
        }
    }

    /** Tells the user which folders were removed from this device because they no longer exist on the server. */
    private suspend fun removedFoldersMessage(removedCalendars: List<Calendar>): String {
        val unnamedFolder = getString(Res.string.unnamed_folder)
        val names = removedCalendars.joinToString(", ") { it.displayName?.takeIf { name -> name.isNotBlank() } ?: unnamedFolder }
        return getPluralString(Res.plurals.folders_removed_not_on_server, removedCalendars.size, names, removedCalendars.size)
    }

    private fun onSyncCalendars(calendars: List<Calendar>) {

        val calendarIds = calendars
            .filter { it.calendarSyncStatus?.type != CalendarSyncStatusType.DISABLED }
            .map { it.id }
        if (calendarIds.isEmpty())
            return

        val requestedAt = Clock.System.now()
        platformSyncTrigger.requestImmediate(calendarIds)

        // requestImmediate only schedules the sync, so the calendars in the state still carry the
        // status of the previous sync at this point. Wait until every calendar has written a final
        // status after this request and report that. If it doesn't happen in time (no network,
        // the sync was cancelled, ...) nothing is reported - the folder list shows each status anyway.
        syncResultJob?.cancel()
        syncResultJob = viewModelScope.launch {
            val syncedCalendars = withTimeoutOrNull(SYNC_RESULT_TIMEOUT) {
                state
                    .map { currentState -> currentState.calendars.filter { it.id in calendarIds } }
                    .first { relevantCalendars ->
                        relevantCalendars.all { calendar ->
                            val status = calendar.calendarSyncStatus
                            status != null
                                    && status.type != CalendarSyncStatusType.IN_PROGRESS
                                    && status.icsDateTime.instant >= requestedAt
                        }
                    }
            }
            if (syncedCalendars.isNullOrEmpty())
                return@launch

            val message = when {
                syncedCalendars.all { it.calendarSyncStatus?.type == CalendarSyncStatusType.SYNCED } -> getString(Res.string.folders_synced)
                syncedCalendars.all { it.calendarSyncStatus?.type == CalendarSyncStatusType.NOT_AUTHORIZED } -> getString(Res.string.sync_status_not_authorized)
                syncedCalendars.all { it.calendarSyncStatus?.type == CalendarSyncStatusType.NOT_FOUND } -> getString(Res.string.sync_status_not_found)
                else -> getString(Res.string.some_folders_failed_to_sync)
            }
            _state.update { it.copy(snackbarText = message) }
        }
    }

    private fun onToggleSyncEnabled(calendarId: Long, enabled: Boolean) {
        viewModelScope.launch {
            calendarRepository.updateCalendarSyncStatus(
                calendarSyncStatus = if(enabled) null else CalendarSyncStatus(type = CalendarSyncStatusType.DISABLED).serialize(),
                syncToken = null,
                id = calendarId
            )
        }
    }

    /** The status in a short, readable form for the detail line under a hint. */
    internal fun HttpStatusCode.toDetail(): String = "HTTP $value $description"
}
