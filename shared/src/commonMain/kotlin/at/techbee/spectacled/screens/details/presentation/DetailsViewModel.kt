package at.techbee.spectacled.screens.details.presentation

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.core.MoveIcalEntriesUseCase
import at.techbee.spectacled.screens.core.PlatformFileLauncher
import at.techbee.spectacled.screens.core.PlatformFileManager
import at.techbee.spectacled.screens.core.PlatformShareManager
import at.techbee.spectacled.screens.core.PlatformSyncTrigger
import at.techbee.spectacled.screens.core.Platforms
import at.techbee.spectacled.screens.core.ShareContent
import at.techbee.spectacled.screens.core.SyncCoordinator
import at.techbee.spectacled.screens.core.alarm.AlarmCoordinator
import at.techbee.spectacled.screens.core.data.PlatformCredentialStore
import at.techbee.spectacled.screens.core.data.PlatformUserAppPreferencesStore
import at.techbee.spectacled.screens.core.data.ics.IcsDateTime
import at.techbee.spectacled.screens.core.data.webdav.WebDavRemoteIcalEntryDataSource
import at.techbee.spectacled.screens.core.domain.Alarm
import at.techbee.spectacled.screens.core.domain.Attachment
import at.techbee.spectacled.screens.core.domain.AttachmentSyncState
import at.techbee.spectacled.screens.core.domain.EditedTaskDate
import at.techbee.spectacled.screens.core.domain.IcalEntry
import at.techbee.spectacled.screens.core.domain.MAX_INLINE_ATTACHMENT_BYTES
import at.techbee.spectacled.screens.core.domain.MIMETYPE_SVG
import at.techbee.spectacled.screens.core.domain.Status
import at.techbee.spectacled.screens.core.domain.SyncState
import at.techbee.spectacled.screens.core.domain.keepStartBeforeDue
import at.techbee.spectacled.screens.core.domain.repository.CalendarRepository
import at.techbee.spectacled.screens.core.domain.repository.IcalEntryRepository
import at.techbee.spectacled.screens.core.getPlatform
import at.techbee.spectacled.screens.core.ioDispatcher
import at.techbee.spectacled.screens.core.presentation.ScrollToEntryRequest
import at.techbee.spectacled.screens.core.presentation.ScrollToEntryRequests
import at.techbee.spectacled.screens.core.presentation.components.PathData
import at.techbee.spectacled.screens.core.presentation.components.PathDataSvgConverter
import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.http.Url
import io.ktor.utils.io.core.toByteArray
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZoneContext
import org.jetbrains.compose.resources.getString
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.attachment_too_large
import spectacled.shared.generated.resources.category
import spectacled.shared.generated.resources.credentials_not_found
import spectacled.shared.generated.resources.entry_copy
import spectacled.shared.generated.resources.entry_deleted
import spectacled.shared.generated.resources.entry_restored
import spectacled.shared.generated.resources.entry_successfully_saved
import spectacled.shared.generated.resources.sync_conflict_detected
import spectacled.shared.generated.resources.unexpected_error_occurred
import kotlin.time.Duration.Companion.milliseconds
import kotlin.uuid.Uuid

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class DetailsViewModel(
    private val calendarRepository: CalendarRepository,
    private val icalEntryRepository: IcalEntryRepository,
    private val credentialStore: PlatformCredentialStore,
    private val fileManager: PlatformFileManager,
    private val fileLauncher: PlatformFileLauncher,
    private val client: HttpClient,
    private val webDavIcalEntryDataSource: WebDavRemoteIcalEntryDataSource,
    private val platformSyncTrigger: PlatformSyncTrigger,
    private val shareManager: PlatformShareManager,
    private val userAppPreferencesStore: PlatformUserAppPreferencesStore,
    private val moveIcalEntriesUseCase: MoveIcalEntriesUseCase,
    private val alarmCoordinator: AlarmCoordinator,
    private val scrollToEntryRequests: ScrollToEntryRequests,
    private val spectacledVariant: SpectacledVariant
): ViewModel() {

    private val _state = MutableStateFlow(DetailsState())
    val state = _state.asStateFlow()

    private var entryObservationJob: Job? = null

    /** The entry [loadNew] created, until its first save asks the list to scroll to it (see [ScrollToEntryRequests]). */
    private var newEntryUidToScrollTo: String? = null

    /**
     * The text of the summary and description editors. It flows one way, from here into
     * `state.icalEntry`, and is never copied back while the user types: doing that raced with
     * keyboards that replace a word as a burst of edits (third-party keyboards on iOS delete
     * backwards and then insert), resetting the field mid-burst so that characters in front of the
     * word got deleted. Whenever this ViewModel replaces the entry's summary or description by
     * other content, it has to call [replaceEditorTexts] as well.
     */
    val summaryState = TextFieldState()
    val descriptionState = TextFieldState()

    init {
        viewModelScope.launch { snapshotFlow { summaryState.text.toString() }.collect(::onUpdateSummary) }
        viewModelScope.launch { snapshotFlow { descriptionState.text.toString() }.collect(::onUpdateDescription) }

        viewModelScope.launch {
            _state.map { it.icalEntry }
                .debounce(500L.milliseconds) // Wait for 500ms pause in typing
                .distinctUntilChanged { old, new -> old.lastModified == new.lastModified } // Only save if last modified changed
                .collect { entry ->
                    val current = _state.value
                    if(!current.isLoading
                        && entry.calendarId != 0L
                        && entry.syncState != SyncState.SYNCED
                        && entry.syncState != SyncState.LOCAL_NEW) {   // untouched new entry: don't create a row for it at all
                        // onUndo()/onRedo() bump lastModified to restore a prior checkpoint even though its
                        // content already matches that checkpoint - that save must still go through
                        // so the restore is actually persisted (saveIcalEntry() itself already skips
                        // re-recording it on the backstack, via undoRestoreMarker).
                        val isUndoRestore = current.undoRestoreMarker != null && current.undoRestoreMarker == entry.lastModified
                        val lastCheckpoint = current.changeBackstack.lastOrNull() ?: current.originalIcalEntry
                        if(isUndoRestore || !entry.hasSameContentAs(lastCheckpoint))
                            saveIcalEntry(entry.syncState)
                    }
                }
        }

        viewModelScope.launch { observeColors() }
        viewModelScope.launch { observeCategories() }
        viewModelScope.launch { observeTimezones() }
        viewModelScope.launch { observeSubtasks() }

        viewModelScope.launch {
            userAppPreferencesStore.getClaudeUserApiKeyAsFlow().collect { apiKey ->
                _state.update { it.copy(claudeUserApiKey = apiKey) }
            }
        }

        viewModelScope.launch {
            val allPrincipals = calendarRepository.getAllPrincipals()
            val allHomeCollections = calendarRepository.getAllHomeCollections()
            val allCalendars = calendarRepository.getAllCalendars()

            _state.update { it.copy(
                allPrincipals = allPrincipals,
                allHomeCollections = allHomeCollections,
                allCalendars = allCalendars,
                claudeUserApiKey = userAppPreferencesStore.claudeUserApiKey
            ) }
        }
    }

    fun load(icalEntryId: Long) {

        newEntryUidToScrollTo = null
        viewModelScope.launch {
            val icalEntry = icalEntryRepository.getIcalEntryById(icalEntryId) ?: return@launch
            val calendar = calendarRepository.getCalendarById(icalEntry.calendarId) ?: return@launch

            _state.update { it.copy(
                icalEntry = icalEntry,
                originalIcalEntry = icalEntry,
                changeBackstack = listOf(icalEntry),
                undoRestoreMarker = null,
                redoStack = emptyList(),
                redoAnchor = null,
                calendar = calendar,
                isLoading = false,
                isInitialized = true,
                navigateUp = false
            ) }
            replaceEditorTexts(icalEntry)

            observeIcalEntry(icalEntry.calendarId, icalEntry.uid)
        }
    }

    fun loadNew(
        calendarId: Long? = null,
        initialDescription: String? = null,
        detailsInitialAction: String? = null    // name of enum value of [DetailsInitialAction]
        ) {

        viewModelScope.launch {

            val calendar = if(calendarId == null || calendarId == 0L) null else calendarRepository.getCalendarById(calendarId)

            val newIcalEntry = IcalEntry(
                calendarId = calendar?.id ?: 0L,   // if 0L user is forced to select a calendar
                description = initialDescription,
                dtStart = if (spectacledVariant == SpectacledVariant.JOURNALS) IcsDateTime.nowInZone() else null,
                calendarComponent = spectacledVariant.mainCalendarComponent,
                // An entry that is already pre-filled (shared text, AI derived text) carries content
                // the user wants to keep, everything else is only saved once the user edits it.
                syncState = if (initialDescription.isNullOrBlank()) SyncState.LOCAL_NEW else SyncState.LOCAL_MODIFIED
            )

            newEntryUidToScrollTo = newIcalEntry.uid
            _state.update { it.copy(
                icalEntry = newIcalEntry,
                originalIcalEntry = newIcalEntry,
                changeBackstack = listOf(newIcalEntry),
                undoRestoreMarker = null,
                redoStack = emptyList(),
                redoAnchor = null,
                calendar = calendar,
                isLoading = false,
                isInitialized = true,
                showDrawingCanvasBottomSheet = if(detailsInitialAction == DetailsInitialAction.ADD_DRAWING.name) DetailsAction.OnShowDrawingCanvasBottomSheet(true, null, null) else DetailsAction.OnShowDrawingCanvasBottomSheet(false, null, null),
                launchPickerAction = when (detailsInitialAction) {
                    DetailsInitialAction.ADD_ATTACHMENT.name -> AttachmentPickerAction.FILE
                    DetailsInitialAction.ADD_PHOTO.name -> AttachmentPickerAction.PHOTO
                    DetailsInitialAction.ADD_FROM_GALLERY.name -> AttachmentPickerAction.GALLERY
                    else -> null
                },
                showSheetOrDialog = if(detailsInitialAction == DetailsInitialAction.ADD_ATTACHMENT_URL.name) DetailsSheetOrDialog.ADD_ATTACHMENT_URL else null,
                navigateUp = false
            ) }
            replaceEditorTexts(newIcalEntry)

            observeIcalEntry(newIcalEntry.calendarId, newIcalEntry.uid)
        }
    }


    fun loadCopy(icalEntryIdToCopy: Long, isRestoredCopy: Boolean = false) {
        newEntryUidToScrollTo = null
        viewModelScope.launch {
            //saveIcalEntry(false)
            val originalIcalEntry = icalEntryRepository.getIcalEntryById(icalEntryIdToCopy)
            if(originalIcalEntry == null) {
                _state.update { it.copy(
                    snackbarText = getString(Res.string.unexpected_error_occurred),
                    isLoading = false,
                    navigateUp = true
                ) }
                return@launch
            }
            val copiedIcalEntry = IcalEntry(
                calendarId = originalIcalEntry.calendarId,
                summary = (originalIcalEntry.summary?:"") + if (isRestoredCopy) " (${getString(Res.string.entry_restored)})" else " (${
                    getString(
                        Res.string.entry_copy
                    )
                })",
                description = originalIcalEntry.description,
                dtStart = originalIcalEntry.dtStart,
                categories = originalIcalEntry.categories,
                color = originalIcalEntry.color,
                extraProperties = originalIcalEntry.extraProperties,
                calendarComponent = originalIcalEntry.calendarComponent
            )
            _state.update { it.copy(
                icalEntry = copiedIcalEntry,
                originalIcalEntry = copiedIcalEntry,
                changeBackstack = listOf(copiedIcalEntry),
                undoRestoreMarker = null,
                redoStack = emptyList(),
                redoAnchor = null,
                isLoading = false,
                isInitialized = true,
                navigateUp = false
            ) }
            replaceEditorTexts(copiedIcalEntry)

            observeIcalEntry(copiedIcalEntry.calendarId, copiedIcalEntry.uid)
        }
    }

    private suspend fun observeColors() {
        icalEntryRepository.getAllColors()
            .collect { emittedColors ->
                _state.update { it.copy(
                    allColors = emittedColors
                ) }
            }
    }

    private suspend fun observeCategories() {
        icalEntryRepository.getAllCategories()
            .collect { allCategories ->
                _state.update { it.copy(
                    allCategories = allCategories
                ) }
            }
    }

    private suspend fun observeTimezones() {
        icalEntryRepository.getLastUsedTimezones()
            .collect { timezones ->
                _state.update { state ->
                    state.copy(latestUsedTimezones = timezones.map { tz -> TimeZoneContext.System.get(tz) })
                }
            }
    }

    private suspend fun observeSubtasks() {
        _state.map { it.icalEntry.calendarId to it.icalEntry.uid }
            .distinctUntilChanged()
            .flatMapLatest { [calendarId, uid] ->
                icalEntryRepository.getSubtasksByParentUid(calendarId, uid)
            }
            .collect { subtasks ->
                _state.update { it.copy(subtasks = subtasks) }
            }
    }

    private fun observeIcalEntry(calendarId: Long, uid: String) {
        entryObservationJob?.cancel()
        entryObservationJob = viewModelScope.launch {
            icalEntryRepository.getIcalEntryByUidFlow(calendarId, uid)
                .collect { dbEntry ->
                    if (dbEntry == null) return@collect
                    _state.update { currentState ->
                        if (currentState.icalEntry.uid == uid) {
                            currentState.copy(
                                icalEntry = currentState.icalEntry.copy(
                                    id = dbEntry.id,
                                    syncState = dbEntry.syncState,
                                    etag = dbEntry.etag,
                                    href = dbEntry.href,
                                    attachments = currentState.icalEntry.attachments.map { currentAtt ->
                                        dbEntry.attachments.find { it.uid == currentAtt.uid }?.let { dbAtt ->
                                            currentAtt.copy(
                                                id = dbAtt.id,
                                                syncState = dbAtt.syncState,
                                                remoteUrl = dbAtt.remoteUrl
                                            )
                                        } ?: currentAtt
                                    }
                                )
                            )
                        } else currentState
                    }
                }
        }
    }


    fun onAction(action: DetailsAction) {
        when(action) {
            is DetailsAction.OnUpdateSnackbar -> { _state.update { it.copy(snackbarText = action.message) } }
            is DetailsAction.OnUpdateCategories -> onUpdateCategories(action.addCategory, action.removeCategory)
            is DetailsAction.OnUpdateColor -> onUpdateColor(action.color)
            is DetailsAction.OnUpdateUrl -> onUpdateUrl(action.url)
            is DetailsAction.OnUpdateLocation -> onUpdateLocation(action.location)
            DetailsAction.OnDelete -> {
                // An untouched new entry was never written, so there is nothing to delete - saving it
                // as LOCAL_DELETED would only create a row and make sync issue a pointless DELETE.
                if(_state.value.icalEntry.syncState == SyncState.LOCAL_NEW)
                    _state.update { it.copy(showSheetOrDialog = null, navigateUp = true) }
                else
                    saveIcalEntry(syncState = SyncState.LOCAL_DELETED, navigateUp = true)
            }
            is DetailsAction.OnMove -> { onMove(action.newCalendarId) }
            is DetailsAction.OnNavigateUp -> onNavigateUp(action.navigateUp)
            is DetailsAction.OnShowSheetOrDialog -> { _state.update { it.copy(showSheetOrDialog = action.sheetOrDialog) }}
            is DetailsAction.OnShowDrawingCanvasBottomSheet -> { _state.update { it.copy(showDrawingCanvasBottomSheet = action) } }
            is DetailsAction.OnLaunchPicker -> { _state.update { it.copy(launchPickerAction = action.pickerAction) } }
            is DetailsAction.OnCreateCopy -> { onCreateCopy(action.targetCalendarId) }
            is DetailsAction.OnSyncConflictUpdateUserDecision -> {
                when(action.syncState) {
                    SyncState.USER_DECIDED_SERVER_WINS -> saveAndAwaitSync(action.syncState)
                    SyncState.USER_DECIDED_CLIENT_WINS ->
                        if (_state.value.icalEntry.syncState == SyncState.CONFLICT_LOCAL_MODIFIED_SERVER_DELETED) { // treat like a new entry
                            saveIcalEntry(SyncState.REMOTE_DELETED_LOCAL_TRASHBIN)
                            loadCopy(_state.value.icalEntry.id, true)
                        } else {
                            saveIcalEntry(action.syncState)
                        }
                    SyncState.REMOTE_DELETED_LOCAL_TRASHBIN -> saveIcalEntry(action.syncState, navigateUp = true)
                    else -> {}  // not allowed
                }
            }
            DetailsAction.OnDispose -> onDispose()
            DetailsAction.OnRestoreEntry -> onRestoreEntry()
            is DetailsAction.OnUpdateDtStart -> { onUpdateDtStart(action.icsDateTime) }
            is DetailsAction.OnUpdateDue -> { onUpdateDue(action.icsDateTime) }
            DetailsAction.OnShare -> onShare()
            is DetailsAction.OnPin -> { onPinIcalEntry(action.pin) }
            is DetailsAction.OnArchive -> { onArchiveIcalEntry(action.archive) }
            is DetailsAction.OnUpdateStatus -> { onUpdateStatus(action.status) }
            is DetailsAction.OnUpdateProgress -> { onUpdateTaskProgress(action.percent) }
            is DetailsAction.OnUpdatePriority -> { onUpdatePriority(action.priority) }
            is DetailsAction.OnUpdateSubtaskProgress -> { onUpdateSubtaskProgress(action.percent, action.subtaskIcalEntryId) }
            is DetailsAction.OnAddSubtask -> { insertSubtask(action.summary) }
            is DetailsAction.OnShowDeleteSubtaskDialog -> { _state.update { it.copy(deleteSubtaskId = action.subtaskIcalEntryId) } }
            is DetailsAction.OnDeleteSubtask -> { deleteSubtask(action.subtaskIcalEntryId) }
            is DetailsAction.OnNavigateToIcalEntryId -> { _state.update { it.copy(navigateToIcalEntryId = action.id) } }
            is DetailsAction.OnPersistOrderNo -> { onPersistOrderNo(action.list)}
            is DetailsAction.OnNewCalendarIdSelected -> { onNewCalendarIdSelected(action.calendarId) }
            is DetailsAction.OnAddAttachment -> { onAddAttachment(action.fileName, action.bytes, action.mimeType) }
            is DetailsAction.OnAddUrlAttachment -> { onAddUrlAttachment(action.url) }
            is DetailsAction.OnAddAlarm -> { onAddAlarm(action.alarm) }
            is DetailsAction.OnDeleteAlarm -> { onDeleteAlarm(action.alarm) }
            is DetailsAction.OnOpenAttachment -> { onOpenAttachment(action.attachmentUid) }
            is DetailsAction.OnShowDeleteAttachmentDialog -> { _state.update { it.copy(deleteAttachmentUid = action.attachmentUid) } }
            is DetailsAction.OnDeleteAttachment -> {
                _state.update { it.copy(deleteAttachmentUid = null) }
                onDeleteAttachment(action.attachmentUid)
            }
            is DetailsAction.OnUpdateDrawing -> { onUpdateDrawing(action.replaceAttachmentUid, action.paths, action.width, action.height) }
            is DetailsAction.OnUndo -> { onUndo() }
            is DetailsAction.OnRedo -> { onRedo() }
        }
    }

    private fun onShare() {
        _state.update { it.copy(showSheetOrDialog = null) }
        viewModelScope.launch {
            val categoryLabel = getString(Res.string.category)
            shareManager.share(
                ShareContent(
                    subject = _state.value.icalEntry.summary ?: "",
                    body = _state.value.icalEntry.getPlainTextForShare(categoryLabel)
                )
            )
        }
    }


    private fun onUpdateSummary(newSummary: String) {

        if(!state.value.allowEditing())
            return
        // The editors also report text that this ViewModel put there itself (load, undo, ...) - that is
        // not an edit, and bumping lastModified for it would break the undo/redo bookkeeping.
        if(newSummary == state.value.icalEntry.summary.orEmpty())
            return

        _state.update {
            it.copy(
                icalEntry = it.icalEntry.copy(
                    summary = newSummary,
                    lastModified = IcsDateTime.nowUtc(),
                    syncState = it.icalEntry.syncState.afterLocalEdit()
                )
            )
        }
    }

    private fun onUpdateDescription(newDescription: String) {

        if(!state.value.allowEditing())
            return
        // The editors also report text that this ViewModel put there itself (load, undo, ...) - that is
        // not an edit, and bumping lastModified for it would break the undo/redo bookkeeping.
        if(newDescription == state.value.icalEntry.description.orEmpty())
            return

        _state.update {
            it.copy(
                icalEntry = it.icalEntry.copy(
                    description = newDescription,
                    lastModified = IcsDateTime.nowUtc(),
                    syncState = it.icalEntry.syncState.afterLocalEdit()
                )
            )
        }
    }

    private fun onPinIcalEntry(pin: Boolean) {
        if(!state.value.allowEditing())
            return

        if(pin)
            onUpdateCategories(IcalEntry.PINNED_CATEGORY, null)
        else
            onUpdateCategories(null, IcalEntry.PINNED_CATEGORY)
    }

    private fun onArchiveIcalEntry(archive: Boolean) {
        if(!state.value.allowEditing())
            return

        if(archive)
            onUpdateCategories(IcalEntry.ARCHIVED_CATEGORY, null)
        else
            onUpdateCategories(null, IcalEntry.ARCHIVED_CATEGORY)
    }

    private fun onUpdateCategories(addCategory: String?, removeCategory: String?) {

        if(!state.value.allowEditing())
            return

        _state.update {
            it.copy(
                icalEntry = it.icalEntry.copy(
                    categories = it.icalEntry.categories.let { categories ->
                        if(addCategory != null)
                            categories.plus(addCategory)
                        else if (removeCategory != null)
                            categories.minus(removeCategory)
                        else
                            categories
                    },
                    lastModified = IcsDateTime.nowUtc(),
                    syncState = it.icalEntry.syncState.afterLocalEdit()
                )
            )
        }
    }

    private fun onUpdateStatus(status: Status?) {

        if(!state.value.allowEditing())
            return

        _state.update {
            it.copy(
                icalEntry = it.icalEntry.copy(
                    status = status,
                    percentComplete = if(it.icalEntry.isTask()) {
                        when(status) {
                            Status.COMPLETED -> 100L
                            Status.IN_PROCESS -> when(it.icalEntry.percentComplete) {
                                0L -> 1L
                                in 1L .. 99L -> it.icalEntry.percentComplete
                                100L -> 99L
                                else -> it.icalEntry.percentComplete
                            }
                            Status.NEEDS_ACTION -> 0L
                            else -> it.icalEntry.percentComplete
                        }
                    } else 0,
                    lastModified = IcsDateTime.nowUtc(),
                    syncState = it.icalEntry.syncState.afterLocalEdit()
                )
            )
        }
    }

    private fun onUpdatePriority(newPriority: Long?) {

        if(!state.value.allowEditing())
            return

        _state.update {
            it.copy(
                icalEntry = it.icalEntry.copy(
                    priority = newPriority,
                    lastModified = IcsDateTime.nowUtc(),
                    syncState = it.icalEntry.syncState.afterLocalEdit()
                )
            )
        }
    }


    private fun onUpdateColor(newColor: Color?) {

        if(!state.value.allowEditing())
            return

        _state.update {
            it.copy(
                icalEntry = it.icalEntry.copy(
                    color = newColor,
                    lastModified = IcsDateTime.nowUtc(),
                    syncState = it.icalEntry.syncState.afterLocalEdit()
                )
            )
        }
    }

    private fun onUpdateUrl(newUrl: Url?) {

        if(!state.value.allowEditing())
            return

        _state.update {
            it.copy(
                icalEntry = it.icalEntry.copy(
                    url = newUrl,
                    lastModified = IcsDateTime.nowUtc(),
                    syncState = it.icalEntry.syncState.afterLocalEdit()
                )
            )
        }
    }

    private fun onAddAlarm(alarm: Alarm) {

        if(!state.value.allowEditing())
            return

        _state.update {
            it.copy(
                icalEntry = it.icalEntry.copy(
                    alarms = it.icalEntry.alarms + alarm,
                    lastModified = IcsDateTime.nowUtc(),
                    syncState = it.icalEntry.syncState.afterLocalEdit()
                )
            )
        }
    }

    private fun onDeleteAlarm(alarm: Alarm) {

        if(!state.value.allowEditing())
            return

        _state.update {
            it.copy(
                icalEntry = it.icalEntry.copy(
                    alarms = it.icalEntry.alarms - alarm,
                    lastModified = IcsDateTime.nowUtc(),
                    syncState = it.icalEntry.syncState.afterLocalEdit()
                )
            )
        }
    }

    private fun onUpdateLocation(newLocation: String?) {

        if(!state.value.allowEditing())
            return

        _state.update {
            it.copy(
                icalEntry = it.icalEntry.copy(
                    location = newLocation,
                    lastModified = IcsDateTime.nowUtc(),
                    syncState = it.icalEntry.syncState.afterLocalEdit()
                )
            )
        }
    }

    private fun onUpdateDtStart(newDtStart: IcsDateTime?) {

        if(!state.value.allowEditing())
            return

        if(_state.value.icalEntry.isJournal() && newDtStart == null)   // for safety only, setting date to null for journals would convert it to a note, not allowed.
            return

        _state.update {
            // make sure dtstart and due have the same format (all day or both with time)
            val newDue = it.icalEntry.due?.let { due ->
                if(newDtStart?.isDateOnly == true && !due.isDateOnly)
                    due.asDateOnly()
                else if(newDtStart?.isDateOnly == false && due.isDateOnly)
                    due.asDateTime()
                else
                    due
            }

            // keep the start before the due: the start was just set, so the due follows it
            val [dtStart, due] = keepStartBeforeDue(
                dtStart = newDtStart,
                due = newDue,
                edited = EditedTaskDate.START,
                previousDtStart = it.icalEntry.dtStart,
                previousDue = it.icalEntry.due
            )

            it.copy(
                icalEntry = it.icalEntry.copy(
                    dtStart = dtStart,
                    due = due,
                    lastModified = IcsDateTime.nowUtc(),
                    syncState = it.icalEntry.syncState.afterLocalEdit()
                )
            )
        }
    }

    private fun onUpdateDue(newDue: IcsDateTime?) {

        if(!state.value.allowEditing())
            return

        _state.update {
            // make sure dtstart and due have the same format (all day or both with time)
            val newDtStart = it.icalEntry.dtStart?.let { dtStart ->
                if(newDue?.isDateOnly == true && !dtStart.isDateOnly)
                    dtStart.asDateOnly()
                else if(newDue?.isDateOnly == false && dtStart.isDateOnly)
                    dtStart.asDateTime()
                else
                    dtStart
            }

            // keep the start before the due: the due was just set, so the start follows it
            val [dtStart, due] = keepStartBeforeDue(
                dtStart = newDtStart,
                due = newDue,
                edited = EditedTaskDate.DUE,
                previousDtStart = it.icalEntry.dtStart,
                previousDue = it.icalEntry.due
            )

            it.copy(
                icalEntry = it.icalEntry.copy(
                    dtStart = dtStart,
                    due = due,
                    lastModified = IcsDateTime.nowUtc(),
                    syncState = it.icalEntry.syncState.afterLocalEdit()
                )
            )
        }
    }

    private fun onNavigateUp(navigateUp: Boolean) {
        _state.update { it.copy(navigateUp = navigateUp) }
    }

    private fun onDispose() {

        val currentState = _state.value

        if(currentState.icalEntry.syncState == SyncState.LOCAL_NEW) {
            // Safety net: every editing action bumps lastModified and clears LOCAL_NEW. Should an
            // action ever bump the one without clearing the other, the edit must not get lost.
            if(currentState.icalEntry.lastModified != currentState.originalIcalEntry.lastModified)
                saveIcalEntry(SyncState.LOCAL_MODIFIED)
            return   // nothing was persisted, so there is nothing to sync either
        }

        if(getPlatform().platform == Platforms.WASM)
            syncAndAwaitResult()
        else
            platformSyncTrigger.requestImmediate(listOf(currentState.icalEntry.calendarId))
    }

    private fun onRestoreEntry() {

        // Restore acts on a deleted entry, so gate on write access only (not allowEditing,
        // which excludes deleted entries).
        if(state.value.calendar?.canWriteContent() != true)
            return

        if(_state.value.icalEntry.syncState == SyncState.LOCAL_DELETED)
            saveIcalEntry(SyncState.LOCAL_MODIFIED)
        else
            loadCopy(_state.value.icalEntry.id, true)
    }

    private fun saveIcalEntry(syncState: SyncState, navigateUp: Boolean = false) {

        // Persists delete/restore/conflict-resolution transitions too, so gate on write access
        // only (not allowEditing, which would block saving a deleted entry).
        if(state.value.calendar?.canWriteContent() != true)
            return

        val entryToSave = _state.value.icalEntry.copy(syncState = syncState)

        _state.update {
            // A save caused by onUndo()/onRedo() restoring a checkpoint must not be recorded as a
            // new one - both already brought the backstack into the right shape themselves.
            val isUndoRestoreSave = it.undoRestoreMarker != null && it.undoRestoreMarker == entryToSave.lastModified
            it.copy(
                icalEntry = entryToSave,
                changeBackstack = if(isUndoRestoreSave) it.changeBackstack else it.changeBackstack.plus(entryToSave),
                undoRestoreMarker = if(isUndoRestoreSave) null else it.undoRestoreMarker,
                // A genuinely new change branches off the undo history, so what was undone is gone for good.
                redoStack = if(isUndoRestoreSave) it.redoStack else emptyList(),
                redoAnchor = if(isUndoRestoreSave) it.redoAnchor else null,
                showSheetOrDialog = if(navigateUp) null else _state.value.showSheetOrDialog,
                navigateUp = navigateUp
            )
        }

        viewModelScope.launch {
            icalEntryRepository.insertOrUpdateIcalEntry(entryToSave)
            requestScrollIfNew(entryToSave)
            platformSyncTrigger.triggerWidgetUpdate()
            if (entryToSave.isDoneOrCancelled() || entryToSave.syncState.isDeletedState())
                alarmCoordinator.onEntriesDoneOrDeleted(listOf(entryToSave.id))
            else
                alarmCoordinator.reconcile()
        }
        Napier.d("Entry saved")
    }


    /** Asks the list to scroll to [savedEntry] on the first save of the entry [loadNew] created; later saves are plain edits. */
    private fun requestScrollIfNew(savedEntry: IcalEntry) {
        if(savedEntry.uid != newEntryUidToScrollTo)
            return
        newEntryUidToScrollTo = null
        // Deleted before its first save: it goes straight to the trashbin, nothing to show.
        if(savedEntry.syncState.isDeletedState())
            return
        scrollToEntryRequests.pending.value = ScrollToEntryRequest(savedEntry.calendarId, listOf(savedEntry.uid))
    }

    private fun saveAndAwaitSync(syncState: SyncState) {
        saveIcalEntry(syncState)
        syncAndAwaitResult()
    }

    /**
     * Syncs the calendar of [icalEntry] and reports the outcome for it. The synced version replaces
     * the entry in the state and in the editors only if the screen still shows that entry when the
     * sync is done: [icalEntry] can be another one (a just-added subtask), and as this ViewModel is
     * shared by every details screen, the user can have moved on to another entry meanwhile (the
     * sync started by onDispose() runs while the next entry loads).
     */
    private fun syncAndAwaitResult(icalEntry: IcalEntry = _state.value.icalEntry) {

        _state.update { it.copy(isLoading = true) }

        // Full CalDAV sync (network + iCal parsing) — keep it off the Main dispatcher.
        viewModelScope.launch(ioDispatcher) {
            try {

                val principalUrl = calendarRepository.getPrincipalUrlForCalendarId(icalEntry.calendarId)
                    ?.let { Url(it) }
                    ?: throw Exception(
                        getString(Res.string.unexpected_error_occurred)
                    )

                // Not _state.value.calendar: that can be the calendar of the entry shown by now, and
                // its syncToken is the one from when the screen was loaded.
                val calendar = calendarRepository.getCalendarById(icalEntry.calendarId) ?: throw Exception(
                    getString(Res.string.unexpected_error_occurred)
                )

                val credentials = credentialStore.load(principalUrl) ?: throw Exception(getString(Res.string.credentials_not_found))

                SyncCoordinator(calendarRepository, icalEntryRepository, fileManager, client, credentials).syncCalendarWithSyncLock(calendar)
                alarmCoordinator.reconcile()
                val processedIcalEntry = icalEntryRepository.getIcalEntryByUid(icalEntry.calendarId, icalEntry.uid) ?: throw Exception(
                    getString(Res.string.unexpected_error_occurred)
                )

                val snackbarText = when(processedIcalEntry.syncState) {
                    // LOCAL_NEW never reaches the database, so it cannot come back from it either.
                    SyncState.LOCAL_NEW, SyncState.LOCAL_MODIFIED, SyncState.SYNCED -> getString(Res.string.entry_successfully_saved)
                    SyncState.LOCAL_DELETED, SyncState.REMOTE_DELETED_LOCAL_TRASHBIN -> getString(Res.string.entry_deleted)
                    SyncState.CONFLICT_LOCAL_MODIFIED_SERVER_MODIFIED, SyncState.CONFLICT_LOCAL_DELETED_SERVER_MODIFIED, SyncState.CONFLICT_LOCAL_MODIFIED_SERVER_DELETED -> getString(Res.string.sync_conflict_detected)
                    SyncState.USER_DECIDED_CLIENT_WINS, SyncState.USER_DECIDED_SERVER_WINS -> null
                }

                // On Main, like every other change of the shown entry, so it cannot change between the check and the update.
                withContext(Dispatchers.Main) {
                    // Another entry must neither replace nor close the entry shown here.
                    val isShownEntry = _state.value.icalEntry.uid == processedIcalEntry.uid
                    _state.update { it.copy(
                        snackbarText = snackbarText ?: it.snackbarText,
                        isLoading = false,
                        icalEntry = if(isShownEntry) processedIcalEntry else it.icalEntry,
                        navigateUp = if(isShownEntry) processedIcalEntry.syncState.isDeletedState() else it.navigateUp
                    ) }
                    // e.g. "server wins" brings back the server's text
                    if(isShownEntry)
                        replaceEditorTexts(processedIcalEntry)
                }
            } catch (e: Exception) {
                _state.update { it.copy(
                    snackbarText = e.message,
                    isLoading = false
                ) }
            }
        }
    }

    private fun insertSubtask(summary: String) {

        if(!state.value.allowEditing())
            return

        val subtask = IcalEntry.newTask().copy(
            summary = summary,
            parentUid = _state.value.icalEntry.uid,
            relType = "PARENT",
            calendarId = _state.value.icalEntry.calendarId)

        // The subtask references its parent by uid, so an untouched new parent has to be persisted
        // first - adding a subtask is an edit of the parent and clears its LOCAL_NEW state.
        val parentToSave = if(_state.value.icalEntry.syncState == SyncState.LOCAL_NEW)
            _state.updateAndGet { it.copy(icalEntry = it.icalEntry.copy(syncState = it.icalEntry.syncState.afterLocalEdit())) }.icalEntry
        else
            null

        viewModelScope.launch {
            parentToSave?.let {
                icalEntryRepository.insertOrUpdateIcalEntry(it)
                requestScrollIfNew(it)
            }
            val savedSubtask = icalEntryRepository.insertOrUpdateIcalEntry(subtask)
            if(getPlatform().platform == Platforms.WASM)
                syncAndAwaitResult(savedSubtask)
            platformSyncTrigger.triggerWidgetUpdate()
            alarmCoordinator.reconcile()
        }
        Napier.d("Entry saved")
    }

    private fun deleteSubtask(subtaskIcalEntryId: Long) {

        // always close the dialog, otherwise it (and the swiped subtask) would stay open forever
        _state.update { it.copy(deleteSubtaskId = null) }

        if(!state.value.allowEditing())
            return

        viewModelScope.launch {
            icalEntryRepository.markAsDeleted(listOf(subtaskIcalEntryId))
            alarmCoordinator.onEntriesDoneOrDeleted(listOf(subtaskIcalEntryId))
        }
    }

    private fun onUpdateTaskProgress(percent: Long) {

        if(!state.value.allowEditing())
            return
        // A cancelled task's progress only changes once its status is changed back.
        if(state.value.icalEntry.isProgressLocked())
            return

        _state.update {
            it.copy(icalEntry = it.icalEntry.withProgressUpdated(percent))
        }
    }

    private fun onUpdateSubtaskProgress(percent: Long, subtaskIcalEntryId: Long) {

        if(!state.value.allowEditing())
            return

        val subtask = _state.value.subtasks.find { it.id == subtaskIcalEntryId } ?: return
        // A recurring subtask is read-only even if its parent isn't (no recurrence support).
        if(subtask.isRecurring())
            return
        if(subtask.isProgressLocked())
            return

        val updatedSubtask = subtask.withProgressUpdated(percent)
        viewModelScope.launch {
            icalEntryRepository.updateProgress(
                id = updatedSubtask.id,
                percentComplete = updatedSubtask.percentComplete,
                status = updatedSubtask.status,
                lastModified = updatedSubtask.lastModified,
                syncState = updatedSubtask.syncState
            )
            if (updatedSubtask.isDoneOrCancelled())
                alarmCoordinator.onEntriesDoneOrDeleted(listOf(updatedSubtask.id))
            else
                alarmCoordinator.reconcile()
        }
    }

    private fun onPersistOrderNo(sortedList: List<Long>) {

        if(!state.value.allowEditing())
            return

        viewModelScope.launch {
            icalEntryRepository.updateOrderNo(sortedList)
        }
    }

    private fun onNewCalendarIdSelected(calendarId: Long) {
        loadNew(calendarId, state.value.icalEntry.description)
    }

    // Attachments default to inline: the bytes are embedded (BASE64) in the iCalendar object, so
    // they sync to any CalDAV server without needing server-side attachment support. Because the
    // whole object is re-uploaded on every edit — and servers cap object size — oversized files are
    // guarded against (see MAX_INLINE_ATTACHMENT_BYTES / INLINE_ATTACHMENT_WARN_BYTES).
    private fun onAddAttachment(fileName: String, bytes: ByteArray, mimeType: String?, isInline: Boolean = true) {

        if(!state.value.allowEditing())
            return

        // Reject files too large to safely embed inline, before touching the disk.
        if (isInline && bytes.size > MAX_INLINE_ATTACHMENT_BYTES) {
            viewModelScope.launch {
                _state.update {
                    it.copy(snackbarText = getString(
                        Res.string.attachment_too_large,
                        (MAX_INLINE_ATTACHMENT_BYTES / (1024 * 1024)).toInt()
                    ))
                }
            }
            return
        }

        // Writes the attachment bytes to disk — keep the file I/O off the Main dispatcher.
        viewModelScope.launch(ioDispatcher) {
            val attachmentUid = Uuid.random().toString()
            val localPath = fileManager.saveAttachment("$fileName-${attachmentUid.take(8)}", bytes)
            val newAttachment = Attachment(
                uid = attachmentUid,
                icalEntryId = _state.value.icalEntry.id,
                fileName = fileName,
                localPath = localPath,
                mimeType = mimeType,
                size = bytes.size.toLong(),
                isInline = isInline,
                syncState = AttachmentSyncState.LOCAL_MODIFIED
            )

            _state.update {
                it.copy(
                    icalEntry = it.icalEntry.copy(
                        attachments = it.icalEntry.attachments + newAttachment,
                        lastModified = IcsDateTime.nowUtc(),
                        syncState = it.icalEntry.syncState.afterLocalEdit()
                    )
                )
            }
        }
    }

    // Adds a linked (remote-URL) attachment: only the pointer is stored, the bytes stay on their
    // server. Serialized as ATTACH:<url>, it works on any CalDAV server. The URL is not fetched here
    // — download happens lazily in onOpenAttachment — so there is no size guard and no disk I/O.
    private fun onAddUrlAttachment(url: Url) {

        if(!state.value.allowEditing())
            return

        val fileName = deriveFileNameFromUrl(url)
        val newAttachment = Attachment(
            icalEntryId = _state.value.icalEntry.id,
            remoteUrl = url.toString(),
            fileName = fileName,
            mimeType = guessMimeTypeFromFileName(fileName),
            size = null,
            isInline = false,
            syncState = AttachmentSyncState.PENDING_DOWNLOAD
        )

        _state.update {
            it.copy(
                icalEntry = it.icalEntry.copy(
                    attachments = it.icalEntry.attachments + newAttachment,
                    lastModified = IcsDateTime.nowUtc(),
                    syncState = it.icalEntry.syncState.afterLocalEdit()
                )
            )
        }
    }

    // Last non-blank path segment of the URL, e.g. ".../docs/report.pdf" -> "report.pdf".
    // Falls back to the host when the path carries no usable file name.
    private fun deriveFileNameFromUrl(url: Url): String {
        val path = url.encodedPath.substringBefore('?').substringBefore('#')
        return path.trimEnd('/').substringAfterLast('/').ifBlank { url.host }
    }

    private fun guessMimeTypeFromFileName(fileName: String): String? =
        when (fileName.substringAfterLast('.', "").lowercase()) {
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "bmp" -> "image/bmp"
            "svg" -> MIMETYPE_SVG
            "pdf" -> "application/pdf"
            "txt" -> "text/plain"
            else -> null
        }

    private fun onOpenAttachment(attachmentUid: String) {
        val attachment = _state.value.icalEntry.attachments.find { it.uid == attachmentUid } ?: return
        
        if (attachment.localPath != null && fileManager.exists(attachment.localPath)) {
            fileLauncher.openFile(attachment.localPath, attachment.mimeType)
        } else if (attachment.remoteUrl != null) {
            // WebDAV download + saving the file to disk — keep it off the Main dispatcher.
            viewModelScope.launch(ioDispatcher) {
                try {
                    _state.update { it.copy(downloadingAttachmentUids = it.downloadingAttachmentUids + attachmentUid) }
                    
                    val principalUrl = calendarRepository.getPrincipalUrlForCalendarId(_state.value.icalEntry.calendarId)
                        ?.let { Url(it) } ?: throw Exception("Principal not found")
                    val credentials = credentialStore.load(principalUrl) ?: throw Exception("Credentials not found")
                    
                    val bytes = webDavIcalEntryDataSource.downloadFile(Url(attachment.remoteUrl), credentials)
                    if (bytes != null) {
                        // On Web, we open directly from bytes. On Native, we save then open.
                        if (getPlatform().platform == Platforms.WASM) {
                            withContext(Dispatchers.Main) { fileLauncher.openFile(bytes, attachment.fileName ?: "file", attachment.mimeType) }
                        } else {
                            val localPath = fileManager.saveAttachment("${attachment.uid}_${attachment.fileName ?: "file"}", bytes)
                            val updatedAttachment = attachment.copy(localPath = localPath, syncState = AttachmentSyncState.SYNCED)
                            icalEntryRepository.insertOrUpdateAttachment(updatedAttachment)
                            withContext(Dispatchers.Main) { fileLauncher.openFile(localPath, attachment.mimeType) }
                        }
                    } else {
                        throw Exception("Download failed")
                    }
                } catch (e: Exception) {
                    _state.update { it.copy(snackbarText = "Error: ${e.message}") }
                } finally {
                    _state.update { it.copy(downloadingAttachmentUids = it.downloadingAttachmentUids - attachmentUid) }
                }
            }
        }
    }

    private fun onDeleteAttachment(attachmentUid: String) {

        if(!state.value.allowEditing())
            return

        // Deletes the attachment file from disk — keep the file I/O off the Main dispatcher.
        viewModelScope.launch(ioDispatcher) {
            val attachment = _state.value.icalEntry.attachments.find { it.uid == attachmentUid }
            if (attachment != null) {
                attachment.localPath?.let { fileManager.deleteAttachment(it) }
                
                _state.update {
                    it.copy(
                        icalEntry = it.icalEntry.copy(
                            attachments = it.icalEntry.attachments.filter { a -> a.uid != attachmentUid },
                            lastModified = IcsDateTime.nowUtc(),
                            syncState = it.icalEntry.syncState.afterLocalEdit()
                        )
                    )
                }
            }
        }
    }

    private fun onUpdateDrawing(replaceAttachmentUid: String?, paths: List<PathData>, width: Float, height: Float) {

        if(!state.value.allowEditing())
            return

        val svg = PathDataSvgConverter.toSvg(paths, width, height)
        onAddAttachment(
            fileName = "drawing_" + Uuid.random().toString().take(8) + ".svg",
            bytes = svg.toByteArray(),
            mimeType = MIMETYPE_SVG,
            isInline = true
        )

        replaceAttachmentUid?.let { onDeleteAttachment(it) }
    }

    private fun onMove(newCalendarId: Long) {

        // Moving deletes the entry from the source collection, so it needs write access there.
        if(state.value.calendar?.canWriteContent() != true)
            return

        // An untouched new entry has no row yet, so there is nothing to move - it is dropped
        // together with the details screen anyway.
        if(_state.value.icalEntry.syncState == SyncState.LOCAL_NEW) {
            _state.update { it.copy(showSheetOrDialog = null, navigateUp = true) }
            return
        }

        val entryId = _state.value.icalEntry.id

        _state.update { it.copy(isLoading = true) }

        // Attachment download + DB work + sync trigger - keep it off the Main dispatcher.
        // We navigate up only once the move is persisted, so popping the screen (which cancels
        // viewModelScope) can't interrupt it mid-way.
        viewModelScope.launch(ioDispatcher) {
            moveIcalEntriesUseCase.move(listOf(entryId), newCalendarId)
            _state.update { it.copy(showSheetOrDialog = null, isLoading = false, navigateUp = true) }
        }
    }

    // Same as copying from the list: the copy (with its attachments, alarms and subtasks) is
    // persisted right away and then opened in place of the original.
    private fun onCreateCopy(targetCalendarId: Long) {

        val currentState = _state.value

        // A brand-new entry has no row yet, so there is nothing to copy (the menu item is disabled
        // for it). Recurring entries are excluded like in the list.
        if(currentState.icalEntry.id == 0L || currentState.icalEntry.isRecurring()) {
            _state.update { it.copy(showSheetOrDialog = null) }
            return
        }

        _state.update { it.copy(showSheetOrDialog = null, isLoading = true) }

        // Attachment download + DB work + sync trigger - keep it off the Main dispatcher.
        viewModelScope.launch(ioDispatcher) {
            // The copy is made from the database, so flush edits the debounced auto-save may not
            // have written yet - only if there are any. Compared against the stored row rather
            // than the undo checkpoint, which is recorded before its save completes.
            val storedEntry = icalEntryRepository.getIcalEntryById(currentState.icalEntry.id)
            if(currentState.allowEditing() && (storedEntry == null || !currentState.icalEntry.hasSameContentAs(storedEntry))) {
                icalEntryRepository.insertOrUpdateIcalEntry(currentState.icalEntry)
                platformSyncTrigger.requestImmediate(listOf(currentState.icalEntry.calendarId))
            }

            val copyId = moveIcalEntriesUseCase.copy(listOf(currentState.icalEntry.id), targetCalendarId)[currentState.icalEntry.id]
            if(copyId == null) {
                _state.update { it.copy(isLoading = false, snackbarText = getString(Res.string.unexpected_error_occurred)) }
                return@launch
            }
            load(copyId)
        }
    }

    private fun onUndo() {

        if(!state.value.allowEditing())
            return
        if(state.value.changeBackstack.size <= 1)   // already at the oldest tracked checkpoint
            return

        val restoreTimestamp = IcsDateTime.nowUtc()

        _state.update {
            val newBackstack = it.changeBackstack.dropLast(1)   // drop the entry duplicating current state
            val target = newBackstack.last()                    // the real previous checkpoint
            it.copy(
                icalEntry = target.copy(
                    lastModified = restoreTimestamp,
                    syncState = it.icalEntry.syncState.afterLocalEdit()
                ),
                changeBackstack = newBackstack,
                undoRestoreMarker = restoreTimestamp,
                redoStack = it.redoStack.plus(it.icalEntry),     // the current state (incl. not yet saved edits) can be redone
                redoAnchor = restoreTimestamp
            )
        }
        replaceEditorTexts(_state.value.icalEntry)
    }

    private fun onRedo() {

        if(!state.value.allowRedo())
            return

        val restoreTimestamp = IcsDateTime.nowUtc()

        _state.update {
            val target = it.redoStack.last().copy(
                lastModified = restoreTimestamp,
                syncState = it.icalEntry.syncState.afterLocalEdit()
            )
            it.copy(
                icalEntry = target,
                changeBackstack = it.changeBackstack.plus(target),   // becomes the newest checkpoint again, so it can be undone once more
                undoRestoreMarker = restoreTimestamp,
                redoStack = it.redoStack.dropLast(1),
                redoAnchor = restoreTimestamp
            )
        }
        replaceEditorTexts(_state.value.icalEntry)
    }

    /**
     * Puts [entry]'s summary and description into the editors. An editor that already shows the
     * text keeps its cursor. Must run on the main thread.
     */
    private fun replaceEditorTexts(entry: IcalEntry) {
        val summary = entry.summary.orEmpty()
        if(summaryState.text.toString() != summary)
            summaryState.setTextAndPlaceCursorAtEnd(summary)
        val description = entry.description.orEmpty()
        if(descriptionState.text.toString() != description)
            descriptionState.setTextAndPlaceCursorAtEnd(description)
    }
}
