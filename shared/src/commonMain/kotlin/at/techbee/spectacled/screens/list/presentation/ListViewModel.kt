package at.techbee.spectacled.screens.list.presentation

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.core.MoveIcalEntriesUseCase
import at.techbee.spectacled.screens.core.PlatformSyncTrigger
import at.techbee.spectacled.screens.core.alarm.AlarmCoordinator
import at.techbee.spectacled.screens.core.data.PlatformCredentialStore
import at.techbee.spectacled.screens.core.data.PlatformUserAppPreferencesStore
import at.techbee.spectacled.screens.core.data.ai.AI_BATCH_CATEGORY_PREFIX
import at.techbee.spectacled.screens.core.data.ai.AiApiType
import at.techbee.spectacled.screens.core.data.ai.AiDeriveEntriesDataSource
import at.techbee.spectacled.screens.core.data.ai.AiDeriveEntriesResult
import at.techbee.spectacled.screens.core.data.ai.AiHttpClient
import at.techbee.spectacled.screens.core.data.ai.KtorRemoteClaudeDataSource
import at.techbee.spectacled.screens.core.data.ai.OpenAiCompatibleDataSource
import at.techbee.spectacled.screens.core.data.ai.newAiBatchCategory
import at.techbee.spectacled.screens.core.data.ai.toIcalEntries
import at.techbee.spectacled.screens.core.data.ics.IcsDateTime
import at.techbee.spectacled.screens.core.domain.IcalEntry
import at.techbee.spectacled.screens.core.domain.SyncState
import at.techbee.spectacled.screens.core.domain.repository.CalendarRepository
import at.techbee.spectacled.screens.core.domain.repository.IcalEntryRepository
import at.techbee.spectacled.screens.core.ioDispatcher
import at.techbee.spectacled.screens.core.presentation.ScrollToEntryRequest
import at.techbee.spectacled.screens.core.presentation.ScrollToEntryRequests
import at.techbee.spectacled.screens.list.presentation.datastructures.ListFilterCriteria
import at.techbee.spectacled.screens.list.presentation.datastructures.ListSortedBy
import io.github.aakira.napier.Napier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.ai_entries_created
import spectacled.shared.generated.resources.ai_provider_not_configured
import spectacled.shared.generated.resources.ai_response_failed
import spectacled.shared.generated.resources.recurring_entry_read_only_snackbar
import spectacled.shared.generated.resources.trashbin_emptied
import spectacled.shared.generated.resources.trashbin_emptied_x_not_yet_synced
import kotlin.coroutines.cancellation.CancellationException

class ListViewModel(
    private val calendarRepository: CalendarRepository,
    private val icalEntryRepository: IcalEntryRepository,
    private val credentialStore: PlatformCredentialStore,
    private val syncTrigger: PlatformSyncTrigger,
    private val userAppPreferencesStore: PlatformUserAppPreferencesStore,
    private val moveIcalEntriesUseCase: MoveIcalEntriesUseCase,
    private val aiHttpClient: AiHttpClient,
    private val alarmCoordinator: AlarmCoordinator,
    private val scrollToEntryRequests: ScrollToEntryRequests,
    val spectacledVariant: SpectacledVariant
): ViewModel() {

    private val _state = MutableStateFlow(ListState())
    val state = _state.asStateFlow()
    val dragAndDropList = mutableStateListOf<IcalEntry>()

    private var observationJob: Job? = null

    /** Set synchronously in [load], unlike `state.calendar`, which only follows once the calendar is read. */
    private var loadedCalendarId: Long? = null


    fun load(calendarId: Long) {
        observationJob?.cancel()
        loadedCalendarId = calendarId

        _state.update { it.copy(
            isRefreshing = true,
            isInitialized = true,
            errorMessage = null,
            navigateUp = false,
            snackbarText = null,
            multiselectItems = null,
            listSortedBy = userAppPreferencesStore.listSortedBy,
            listSortedByAscending = userAppPreferencesStore.listSortedByAscending,
            listLayout = userAppPreferencesStore.listLayout,
            listCollapsedGroups = userAppPreferencesStore.listCollapsedGroups,
            listFilterCriteria = userAppPreferencesStore.listFilterCriteria[calendarId] ?: ListFilterCriteria(),
            spectacledVariant = spectacledVariant
        ).recompute() }
        refreshDragAndDropList()   // drop whatever the previously opened calendar left behind

        userAppPreferencesStore.lastUsedCalendarId = calendarId

        // Off the Main dispatcher: reads the credential store (disk) and keeps the flow
        // collectors — including the CPU-bound recompute() — off the UI thread.
        observationJob = viewModelScope.launch(ioDispatcher) {
            val principal = calendarRepository.getPrincipalForCalendar(calendarId)
            val credentials = principal?.let { credentialStore.load(it.principalUrl) }
            val calendar = calendarRepository.getCalendarById(calendarId)

            if (principal == null || credentials == null || calendar == null) {
                // The calendar can no longer be opened (deleted, or its account/credentials
                // are gone). Clear the stored preference so we don't keep returning to it.
                userAppPreferencesStore.lastUsedCalendarId = null
                _state.update { it.copy(navigateUp = true, isRefreshing = false) }
                return@launch
            }

            _state.update { it.copy(
                principal = principal,
                credentials = credentials,
                calendar = calendar
            ) }

            launch { observeCalendar(calendarId) }
            launch { observeIcalentries(calendarId) }
            launch { scrollToEntryRequests.pending.collect { scrollToRequestedEntries() } }
            launch { observeColors() }
            launch { observeCategories() }

            launch { observeAiProvider() }

            launch { loadAllCollections() }
        }
    }

    /** Tracks the selected provider and whether its own settings are complete enough to use it. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun observeAiProvider() {
        userAppPreferencesStore.getAiProviderAsFlow()
            .flatMapLatest { provider ->
                combine(
                    userAppPreferencesStore.getAiBaseUrlAsFlow(provider),
                    userAppPreferencesStore.getAiModelAsFlow(provider),
                    userAppPreferencesStore.getAiApiKeyAsFlow(provider),
                ) { baseUrl, model, apiKey ->
                    provider to provider.isConfigured(baseUrl, model, apiKey)
                }
            }
            .collect { [provider, configured] ->
                _state.update { it.copy(aiProvider = provider, isAiProviderConfigured = configured) }
            }
    }

    // Collections available as move-to targets. Loaded once; the list stays scoped to one calendar.
    private suspend fun loadAllCollections() {
        _state.update { it.copy(
            allPrincipals = calendarRepository.getAllPrincipals(),
            allHomeCollections = calendarRepository.getAllHomeCollections(),
            allCalendars = calendarRepository.getAllCalendars()
        ) }
    }

    private suspend fun observeCalendar(calendarId: Long) {
        calendarRepository.getAllCalendarsFlow()
            .collect { calendars ->
                val emittedCalendar = calendars.find { it.id == calendarId } ?: return@collect
                _state.update { it.copy(
                    calendar = emittedCalendar
                ) }
            }
    }

    private suspend fun observeIcalentries(calendarId: Long) {
        icalEntryRepository.getIcalEntriesByCalendarFlow(calendarId)
            .collect { emittedIcalEntries ->
                _state.update { it.copy(
                    icalEntries = emittedIcalEntries,
                    isRefreshing = false,
                    errorMessage = null,
                    navigateUp = false
                ).recompute() }

                // This collector runs on ioDispatcher, but dragAndDropList is read by the
                // LazyColumn/LazyStaggeredGrid on the UI thread. Mutating it from here let the
                // UI observe it half-updated (e.g. right after clear()) and crash with an
                // IndexOutOfBoundsException while a sync was writing entries.
                withContext(Dispatchers.Main) { refreshDragAndDropList() }

                // A scroll request can arrive before the entries it names do.
                scrollToRequestedEntries()
            }
    }

    /**
     * Scrolls to the first of the entries the user just created, see [ScrollToEntryRequests]. Called
     * when a request or new entries arrive: a request waits until the list holds all of its entries.
     */
    private suspend fun scrollToRequestedEntries() {
        val request = scrollToEntryRequests.pending.value ?: return
        val state = _state.value

        // Entries of another calendar than the one shown (e.g. picked in the details screen) never arrive here.
        val isShownCalendar = request.calendarId == loadedCalendarId
        if(isShownCalendar && !state.icalEntries.map { it.uid }.containsAll(request.uids))
            return

        // Both collectors call this, only the one that consumes the request acts on it.
        if(scrollToEntryRequests.consume(request) && isShownCalendar) {
            // The first one in the order of the list; none if the filter hides them all.
            val firstShown = state.sections.flatMap { it.entries }.firstOrNull { it.uid in request.uids }
            // On Main and after refreshing the drag-and-drop list (see observeIcalentries), so the
            // screen never looks the entry up in a list that doesn't hold it yet.
            withContext(Dispatchers.Main) {
                refreshDragAndDropList()
                _state.update { it.copy(scrollToUid = firstShown?.uid) }
            }
        }
    }

    /**
     * Re-seeds [dragAndDropList] from the reorderable entries of the current state.
     * The drag-and-drop list is a snapshot list the UI mutates directly while dragging (that is what
     * keeps the reorder jitter-free), so it is not derived from the state automatically.
     *
     * Must be called on the Main thread, and swaps the content in one snapshot so readers never
     * see the empty or unsorted intermediate states.
     */
    private fun refreshDragAndDropList() {
        val entries = _state.value.draggableEntries.sortedBy { icalEntry -> icalEntry.orderNo ?: Long.MAX_VALUE }
        Snapshot.withMutableSnapshot {
            dragAndDropList.clear()
            dragAndDropList.addAll(entries)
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


    fun onAction(action: ListAction) {
        when(action) {
            is ListAction.OnListFilterCriteriaChanged -> {
                updateList(_state.value.listSortedBy, _state.value.listSortedByAscending, action.listFilterCriteria)
                loadedCalendarId?.let {
                    userAppPreferencesStore.listFilterCriteria += (it to action.listFilterCriteria)
                }

            }
            is ListAction.OnToggleFilterBar -> { _state.update { it.copy(showListFilterRow = !_state.value.showListFilterRow) } }
            is ListAction.OnTriggerSync -> syncTrigger.requestImmediate(listOf(_state.value.calendar.id))
            is ListAction.OnIcalEntryClicked -> {  _state.update { it.copy(navigateToIcalEntryId = action.id) } }
            is ListAction.OnSortedByChanged -> {
                updateList(action.listSortedBy, action.listSortedByAscending, _state.value.listFilterCriteria, true)
                userAppPreferencesStore.listSortedBy = action.listSortedBy
                userAppPreferencesStore.listSortedByAscending = action.listSortedByAscending
            }
            is ListAction.OnViewModeChanged -> {
                _state.update { it.copy(listLayout = action.listLayout) }
                userAppPreferencesStore.listLayout = action.listLayout
            }
            is ListAction.OnUpdateSearch -> {
                _state.update { it.copy(
                    listFilterCriteria = it.listFilterCriteria.copy(
                        searchQuery = action.searchString,
                    )
                ).recompute() }
                refreshDragAndDropList()
            }
            is ListAction.OnNavigateUp -> {
                if(action.navigateUp)
                    userAppPreferencesStore.lastUsedCalendarId = null // reset lastUsedCalendarId
                _state.update { it.copy(navigateUp = action.navigateUp) }
            }
            is ListAction.OnUpdateSnackbar -> { _state.update { it.copy(snackbarText = action.message) } }
            ListAction.OnToggleShowDeletedItems -> { _state.update { it.copy(showDeletedItems = !it.showDeletedItems) } }
            is ListAction.OnToggleMultiselectItem -> toggleMultiselectItem(action.icalEntryId)
            ListAction.OnClearMultiselectItems -> { _state.update { it.copy(multiselectItems = null) } }
            is ListAction.OnShowDeleteSelectedItemsDialog -> { _state.update { it.copy(showDeleteSelectedItemsDialog = action.showDialog) }}
            ListAction.OnDeleteSelectedItems -> onDeleteSelectedItems()
            is ListAction.OnShowSwipeToDeleteDialog -> { _state.update { it.copy(showSwipeToDeleteDialog = action.icalEntryId) } }
            is ListAction.OnDeleteEntry -> onDeleteEntry(action.icalEntryId)
            is ListAction.OnShowMoveOrCopySelectedItemsDialog -> { _state.update { it.copy(showMoveOrCopySelectedItemsDialog = action.mode) }}
            is ListAction.OnMoveSelectedItems -> onMoveSelectedItems(action.targetCalendarId)
            is ListAction.OnCopySelectedItems -> onCopySelectedItems(action.targetCalendarId)
            is ListAction.OnUpdateOrderNo -> onUpdateOrderNo(action.fromIndex, action.toIndex)
            ListAction.OnPersistOrderNo -> onPersistOrderNo()
            is ListAction.OnToggleListGroupExpanded -> onToggleListGroupExpanded(action.listGroup)
            is ListAction.OnShowUpdateColorOfSelectedBottomSheet -> {
                _state.update {
                    if(action.show)
                        it.copy(showUpdateColorOfSelectedBottomSheet = true)
                    else {
                        it.copy(showUpdateColorOfSelectedBottomSheet = false, multiselectItems = null)
                    }
                }
            }
            is ListAction.OnUpdateColorOfSelected -> { onUpdateColorOfSelectedItems(action.color) }
            // Recurring entries are read-only, so "select all" skips them - they can never enter a selection.
            ListAction.OnSelectAllMultiselectItems -> { _state.update { it.copy(multiselectItems = it.displayedEntries.filterNot { icalEntry -> icalEntry.isRecurring() }.map { icalEntry -> icalEntry.id }) } }
            is ListAction.OnDraggingIcalEntry -> { _state.update { it.copy(draggingIcalEntryId = action.icalEntryId) } }
            is ListAction.OnShowUpdateCategoryOfSelectedBottomSheet -> {
                _state.update {
                    if(action.show)
                        it.copy(showUpdateCategoryOfSelectedBottomSheet = true)
                    else {
                        it.copy(showUpdateCategoryOfSelectedBottomSheet = false, multiselectItems = null)
                    }
                }
            }
            is ListAction.OnShowDateSelectorBottomSheet -> { _state.update { it.copy(showDateSelectorBottomSheet = action.show) } }
            is ListAction.OnShowDeriveEntriesBottomSheet -> { _state.update { it.copy(showDeriveEntriesBottomSheet = action.show, aiDerivedEntriesResult = null) } }
            is ListAction.OnDeriveEntriesFromText -> deriveEntriesFromText(action.text, action.createSubtasks)
            is ListAction.OnUpdateCategoryOfSelected -> { onUpdateCategoryOfSelectedItems(action.addCategory, action.removeCategory) }
            is ListAction.OnTogglePinEntry -> { onUpdatePinOfSelectedItems(action.pin) }
            is ListAction.OnToggleArchiveEntry -> { onUpdateArchiveOfSelectedItems(action.archive) }
            is ListAction.OnGoToSelectedDate -> { onGoToDate(action.selectedDate) }
            is ListAction.OnToggleProgress -> { onUpdateProgress(action.icalEntryId) }
            is ListAction.OnScrollToTop -> { _state.update { it.copy(scrollToTop = action.scroll) }}
            is ListAction.OnScrolledToEntry -> { _state.update { if(it.scrollToUid == action.uid) it.copy(scrollToUid = null) else it } }
            is ListAction.OnShowEmptyTrashbinDialog -> { _state.update { it.copy(showEmptyTrashbinDialog = action.showDialog) } }
            is ListAction.OnEmptyTrashbin -> { onEmptyTrashbin() }
        }
    }


    /**
     * Sends [text] to the AI, then creates the derived entries. Each derived parent becomes a note,
     * journal or task (the DTO -> IcalEntry mapper rejects anything else), and its subtasks are
     * created as VTODO children linked via parentUid. Every created entry is tagged with a single
     * per-generation batch category so the user can filter/delete/regenerate the batch.
     */
    private fun deriveEntriesFromText(text: String, createSubtasks: Boolean) {

        if(!state.value.calendar.canWriteContent())
            return

        if(text.isBlank())
            return

        // Resolve the selected provider's settings; everything provider-specific comes from AiProvider.
        val provider = userAppPreferencesStore.aiProvider
        val baseUrl = provider.resolveBaseUrl(userAppPreferencesStore.getAiBaseUrl(provider))
        val model = provider.resolveModel(userAppPreferencesStore.getAiModel(provider))
        val apiKey = userAppPreferencesStore.getAiApiKey(provider)

        if(provider.apiType == null || baseUrl == null || model == null || (provider.apiKeyRequired && apiKey.isNullOrBlank())) {
            _state.update { it.copy(showDeriveEntriesBottomSheet = false) }
            viewModelScope.launch {
                val message = getString(Res.string.ai_provider_not_configured)
                _state.update { it.copy(snackbarText = message) }
            }
            return
        }

        val dataSource: AiDeriveEntriesDataSource = when(provider.apiType) {
            AiApiType.ANTHROPIC_MESSAGES -> KtorRemoteClaudeDataSource(aiHttpClient.client, baseUrl, model, apiKey.orEmpty())
            AiApiType.OPENAI_CHAT_COMPLETIONS -> OpenAiCompatibleDataSource(aiHttpClient.client, baseUrl, model, apiKey)
        }

        _state.update { it.copy(aiDerivedEntriesResult = AiDeriveEntriesResult.Processing) }

        val calendarId = state.value.calendar.id
        val batchCategory = newAiBatchCategory()
        // Existing topical categories, so the AI prefers reusing them over near-duplicates. Exclude
        // the system markers (pinned, archived) and per-generation AI batch tags - they aren't topics.
        val existingCategories = state.value.allCategories
            .filter { it !in IcalEntry.SYSTEM_CATEGORIES && !it.startsWith(AI_BATCH_CATEGORY_PREFIX) }

        // Claude API network call + inserts - keep off the Main dispatcher. The top-level entry kind
        // is decided by which list we're on (spectacledVariant), not by the AI.
        viewModelScope.launch(ioDispatcher) {
            try {
                when(val result = dataSource.deriveEntries(text, spectacledVariant, createSubtasks, existingCategories)) {
                    AiDeriveEntriesResult.Processing -> { } // just wait
                    is AiDeriveEntriesResult.Failed -> {
                        _state.update { it.copy(
                            aiDerivedEntriesResult = result
                        ) }
                    }
                    is AiDeriveEntriesResult.Success -> {
                        // Flatten each derived entry (top-level = this list's kind, descendants = tasks)
                        // into a parent-first list, then insert in order.
                        val toInsert = result.entries.flatMap {
                            it.toIcalEntries(calendarId, batchCategory, spectacledVariant, includeSubtasks = createSubtasks)
                        }
                        toInsert.forEach { icalEntryRepository.insertOrUpdateIcalEntry(it) }
                        // Subtasks are shown under their parent, so scroll to the top-level entries.
                        toInsert.filter { it.parentUid == null }.map { it.uid }.takeIf { it.isNotEmpty() }?.let {
                            scrollToEntryRequests.pending.value = ScrollToEntryRequest(calendarId, it)
                        }
                        alarmCoordinator.reconcile()

                        if(toInsert.isNotEmpty()) {
                            syncTrigger.requestImmediate(listOf(calendarId))
                            syncTrigger.triggerWidgetUpdate()
                        }

                        val createdMessage = if(toInsert.isNotEmpty())
                            getPluralString(Res.plurals.ai_entries_created, toInsert.size, toInsert.size)
                        else null

                        _state.update { it.copy(
                            aiDerivedEntriesResult = if(toInsert.isEmpty()) AiDeriveEntriesResult.Failed("No entries could be created from the text.") else null,
                            showDeriveEntriesBottomSheet = toInsert.isEmpty(),   // keep open if nothing was created
                            snackbarText = createdMessage ?: it.snackbarText
                        ) }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Safety net: whatever fails (request, parsing, inserts), never leave the sheet processing.
                Napier.e("AI derive-entries failed", e)
                val message = getString(Res.string.ai_response_failed)
                _state.update { it.copy(aiDerivedEntriesResult = AiDeriveEntriesResult.Failed(message, e.message)) }
            }
        }
    }

    private fun onUpdatePinOfSelectedItems(pin: Boolean) {
        if(pin)
            onUpdateCategoryOfSelectedItems(IcalEntry.PINNED_CATEGORY, null)
        else
            onUpdateCategoryOfSelectedItems(null, IcalEntry.PINNED_CATEGORY)
    }

    private fun onUpdateArchiveOfSelectedItems(archive: Boolean) {
        if(archive)
            onUpdateCategoryOfSelectedItems(IcalEntry.ARCHIVED_CATEGORY, null)
        else
            onUpdateCategoryOfSelectedItems(null, IcalEntry.ARCHIVED_CATEGORY)
    }

    private fun onUpdateCategoryOfSelectedItems(addCategory: String?, removeCategory: String?) {

        if(!state.value.calendar.canWriteContent())
            return

        viewModelScope.launch {
            _state.value.multiselectItems?.forEach { id ->
                _state.value.icalEntries.find { it.id == id }?.let { icalEntry ->
                    if(icalEntry.syncState.isDeletedState() || icalEntry.isRecurring())
                        return@forEach

                    var newCategories = icalEntry.categories
                    if (addCategory?.isNotBlank() == true && !newCategories.contains(addCategory)) {
                        newCategories = newCategories + addCategory
                    }
                    if (removeCategory?.isNotBlank() == true && newCategories.contains(removeCategory)) {
                        newCategories = newCategories - removeCategory
                    }

                    if (newCategories != icalEntry.categories) {
                        icalEntryRepository.updateCategory(
                            id = icalEntry.id,
                            categories = newCategories,
                            lastModified = IcsDateTime.nowUtc(),
                            syncState = icalEntry.syncState.afterLocalEdit()
                        )
                    }
                }
            }
            syncTrigger.requestImmediate(listOf(_state.value.calendar.id))
            syncTrigger.triggerWidgetUpdate()
        }
    }


    private fun updateList(
        listSortedBy: ListSortedBy,
        listSortedByAscending: Boolean,
        listFilterCriteria: ListFilterCriteria,
        scrollToTop: Boolean = false
    ) {

        _state.update { it.copy(
            listSortedBy = listSortedBy,
            listSortedByAscending = listSortedByAscending,
            listFilterCriteria = listFilterCriteria,
            isRefreshing = false,
            scrollToTop = scrollToTop || it.scrollToTop  // don't cancel a scroll still pending
        ).recompute() }
        refreshDragAndDropList()
    }

    private fun onDeleteSelectedItems() {

        if(!state.value.calendar.canWriteContent())
            return

        viewModelScope.launch {
            // Recurring entries are read-only, so exclude them even if a selection somehow contains one.
            _state.value.multiselectItems?.let { selected ->
                val ids = withoutRecurringEntries(selected)
                icalEntryRepository.markAsDeleted(ids)
                alarmCoordinator.onEntriesDoneOrDeleted(ids)
            }
            syncTrigger.requestImmediate(listOf(_state.value.calendar.id))
            syncTrigger.triggerWidgetUpdate()
            _state.update { it.copy(multiselectItems = null, showDeleteSelectedItemsDialog = false) }
        }
    }

    private fun onDeleteEntry(icalEntryId: Long) {
        // Close the dialog first so it can neither stay open on missing write access nor hang on a failing delete
        _state.update { it.copy(showSwipeToDeleteDialog = null) }
        if(!state.value.calendar.canWriteContent())
            return

        viewModelScope.launch {
            icalEntryRepository.markAsDeleted(listOf(icalEntryId))
            alarmCoordinator.onEntriesDoneOrDeleted(listOf(icalEntryId))
            syncTrigger.requestImmediate(listOf(_state.value.calendar.id))
            syncTrigger.triggerWidgetUpdate()
        }
    }

    private fun onMoveSelectedItems(targetCalendarId: Long) {

        // Moving deletes the entries from the current (source) collection, so it needs write access.
        if(!state.value.calendar.canWriteContent())
            return

        // Recurring entries are read-only, so exclude them even if a selection somehow contains one.
        val ids = _state.value.multiselectItems?.let { withoutRecurringEntries(it) } ?: return

        // Off the Main dispatcher: the use case may download attachments before the local move.
        viewModelScope.launch(ioDispatcher) {
            moveIcalEntriesUseCase.move(ids, targetCalendarId)
            _state.update { it.copy(multiselectItems = null, showMoveOrCopySelectedItemsDialog = null) }
        }
    }

    private fun onCopySelectedItems(targetCalendarId: Long) {

        // No write access needed on the source: copying out of a read-only collection is allowed,
        // the dialog only offers writable targets.
        // Recurring entries are read-only, so exclude them like for a move.
        val ids = _state.value.multiselectItems?.let { withoutRecurringEntries(it) } ?: return

        // Off the Main dispatcher: the use case may download attachments before the local copy.
        viewModelScope.launch(ioDispatcher) {
            moveIcalEntriesUseCase.copy(ids, targetCalendarId)
            _state.update { it.copy(multiselectItems = null, showMoveOrCopySelectedItemsDialog = null) }
        }
    }


    private fun onUpdateColorOfSelectedItems(color: Color?) {

        if(!state.value.calendar.canWriteContent())
            return

        viewModelScope.launch {
            _state.value.multiselectItems?.forEach { id ->
                _state.value.icalEntries.find { it.id == id }?.let { icalEntry ->

                    if(icalEntry.syncState.isDeletedState() || icalEntry.isRecurring())
                        return@forEach

                    icalEntryRepository.updateColor(
                        id = icalEntry.id,
                        color = if(color == Color.Unspecified) null else color,
                        lastModified = IcsDateTime.nowUtc(),
                        syncState = icalEntry.syncState.afterLocalEdit()
                    )
                }
            }
            syncTrigger.requestImmediate(listOf(_state.value.calendar.id))
        }
    }

    private fun onUpdateProgress(icalEntryId: Long) {

        if(!state.value.calendar.canWriteContent())
            return

        viewModelScope.launch {

            val icalEntry = icalEntryRepository.getIcalEntryById(icalEntryId) ?: return@launch
            if(icalEntry.syncState.isDeletedState())
                return@launch
            // Recurring entries are read-only (this app has no recurrence support).
            if(icalEntry.isRecurring())
                return@launch
            // A cancelled task's progress only changes once its status is changed back.
            if(icalEntry.isProgressLocked())
                return@launch

            val newPercent = if(icalEntry.percentComplete in 0L .. 99L) 100L else 0L
            val updatedEntry = icalEntry.withProgressUpdated(newPercent)

            icalEntryRepository.updateProgress(
                id = updatedEntry.id,
                percentComplete = updatedEntry.percentComplete,
                status = updatedEntry.status,
                lastModified = updatedEntry.lastModified,
                syncState = updatedEntry.syncState
            )
            if (updatedEntry.isDoneOrCancelled())
                alarmCoordinator.onEntriesDoneOrDeleted(listOf(updatedEntry.id))
            else
                alarmCoordinator.reconcile()
            syncTrigger.requestImmediate(listOf(_state.value.calendar.id))
            syncTrigger.triggerWidgetUpdate()
        }
    }

    /** Drops the ids of any recurring (read-only) entries from [ids]; recurrence isn't supported. */
    private fun withoutRecurringEntries(ids: List<Long>): List<Long> =
        ids.filterNot { id -> _state.value.icalEntries.find { it.id == id }?.isRecurring() == true }

    private fun toggleMultiselectItem(icalEntryId: Long?) {

        if(icalEntryId == null && _state.value.multiselectItems == null) {
            _state.update { it.copy(multiselectItems = emptyList()) }
            return
        } else if(icalEntryId == null && _state.value.multiselectItems != null) {
            _state.update { it.copy(multiselectItems = null) }
            return
        }

        val alreadySelected = _state.value.multiselectItems?.contains(icalEntryId) == true

        // Recurring entries are read-only (this app has no recurrence support), so they can't be
        // added to a selection - bulk delete/move/color/category would otherwise modify them.
        // Deselecting an already-selected entry is always allowed.
        if(!alreadySelected && _state.value.icalEntries.find { it.id == icalEntryId }?.isRecurring() == true) {
            viewModelScope.launch {
                _state.update { it.copy(snackbarText = getString(Res.string.recurring_entry_read_only_snackbar)) }
            }
            return
        }

        val newMultiselectList = _state.value.multiselectItems?.let { currentMultiselectItems ->
            if(alreadySelected)
                currentMultiselectItems.minus(icalEntryId!!)
            else
                currentMultiselectItems.plus(icalEntryId!!)
        } ?: listOf(icalEntryId!!)

        if(newMultiselectList.isEmpty())
            _state.update { it.copy(multiselectItems = null) }
        else
            _state.update { it.copy(multiselectItems = newMultiselectList) }
    }

    private fun onUpdateOrderNo(fromIndex: Int, toIndex: Int) {

        if(!state.value.calendar.canWriteContent())
            return

        if(fromIndex == toIndex)
            return

        dragAndDropList.apply {
            add(toIndex, removeAt(fromIndex))
        }
    }

    private fun onPersistOrderNo() {

        if(!state.value.calendar.canWriteContent())
            return

        viewModelScope.launch {
            icalEntryRepository.updateOrderNo(dragAndDropList.map { it.id })
        }
    }

    private fun onToggleListGroupExpanded(listGroup: String) {
        _state.update {
            it.copy(
                listCollapsedGroups = if(it.listCollapsedGroups.contains(listGroup))
                    it.listCollapsedGroups.minus(listGroup)
                else
                    it.listCollapsedGroups.plus(listGroup)
            )
        }
        userAppPreferencesStore.listCollapsedGroups = _state.value.listCollapsedGroups
    }

    private fun onGoToDate(selectedDate: IcsDateTime?) {
        selectedDate?.let { _state.update { it.copy(scrollToDate = selectedDate) } }
    }

    private fun onEmptyTrashbin() {
        val calendarId = loadedCalendarId ?: return
        viewModelScope.launch {
            icalEntryRepository.deleteTrashedByCalendar(calendarId)
            // Entries deleted on this device can only be removed for good once the deletion reached
            // the server. Until then they stay in the trashbin: after the sync they can be emptied
            // manually, otherwise the regular cleanup during sync purges them later.
            val notYetSynced = state.value.icalEntries.count { it.syncState == SyncState.LOCAL_DELETED }
            val message = if (notYetSynced > 0)
                getPluralString(Res.plurals.trashbin_emptied_x_not_yet_synced, notYetSynced, notYetSynced)
            else
                getString(Res.string.trashbin_emptied)
            _state.update {
                it.copy(
                    snackbarText = message,
                    showEmptyTrashbinDialog = false
                )
            }
        }
    }
}
