package at.techbee.spectacled.screens.list.presentation

import androidx.compose.ui.graphics.Color
import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.core.IcsDateTimeFormat
import at.techbee.spectacled.screens.core.data.Credentials
import at.techbee.spectacled.screens.core.data.LIST_COLLAPSED_GROUP_ARCHIVED
import at.techbee.spectacled.screens.core.data.LIST_COLLAPSED_GROUP_NO_CRITERIA
import at.techbee.spectacled.screens.core.data.LIST_COLLAPSED_GROUP_PINNED
import at.techbee.spectacled.screens.core.data.LIST_COLLAPSED_GROUP_TRASHBIN
import at.techbee.spectacled.screens.core.data.ai.AiDeriveEntriesResult
import at.techbee.spectacled.screens.core.data.ai.AiProvider
import at.techbee.spectacled.screens.core.data.ics.IcsDateTime
import at.techbee.spectacled.screens.core.domain.Calendar
import at.techbee.spectacled.screens.core.domain.HomeCollection
import at.techbee.spectacled.screens.core.domain.IcalEntry
import at.techbee.spectacled.screens.core.domain.Principal
import at.techbee.spectacled.screens.core.formatLocalized
import at.techbee.spectacled.screens.core.presentation.components.MoveOrCopyMode
import at.techbee.spectacled.screens.list.presentation.datastructures.ListFilterCriteria
import at.techbee.spectacled.screens.list.presentation.datastructures.ListGrouping
import at.techbee.spectacled.screens.list.presentation.datastructures.ListLayout
import at.techbee.spectacled.screens.list.presentation.datastructures.ListSection
import at.techbee.spectacled.screens.list.presentation.datastructures.ListSectionHeader
import at.techbee.spectacled.screens.list.presentation.datastructures.ListSortedBy
import io.ktor.http.Url
import kotlinx.datetime.number
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.archived
import spectacled.shared.generated.resources.grouping_no_date
import spectacled.shared.generated.resources.grouping_other
import spectacled.shared.generated.resources.ic_archive
import spectacled.shared.generated.resources.ic_pin_rotated
import spectacled.shared.generated.resources.ic_trashbin
import spectacled.shared.generated.resources.pinned
import spectacled.shared.generated.resources.trashbin_x

data class ListState(
    val icalEntries: List<IcalEntry> = emptyList(),
    val calendar: Calendar = Calendar(
        id = 0L,
        homeCollectionId = 0L,
        displayName = null,
        calendarDescription = null,
        url = Url(""),
        color = Color.Unspecified,
        ctag = null,
        supportedComponents = emptyList(),
        calDavPrivileges = emptyList(),
        calendarSyncStatus = null,
        syncToken = null
    ),
    val principal: Principal = Principal(
        id = 0L,
        principalUrl = Url(""),
        displayName = null,
        calendarUserAddressSet = emptyList()
    ),
    val credentials: Credentials? = null,
    val isRefreshing: Boolean = false,
    val isInitialized: Boolean = false,
    val errorMessage: String? = null,

    val allColors: List<Color> = emptyList(),
    val allCategories: List<String> = emptyList(),

    // Loaded once for the move-to-calendar target selector.
    val allPrincipals: List<Principal> = emptyList(),
    val allHomeCollections: List<HomeCollection> = emptyList(),
    val allCalendars: List<Calendar> = emptyList(),

    val listFilterCriteria: ListFilterCriteria = ListFilterCriteria(),
    val listSortedBy: ListSortedBy = ListSortedBy.CREATED,
    val listSortedByAscending: Boolean = true,
    val listLayout: ListLayout = ListLayout.STAGGERED_GRID,

    val snackbarText: String? = null,
    val showDeletedItems: Boolean = false,
    val navigateUp: Boolean = false,
    val navigateToIcalEntryId: Long? = null,
    val multiselectItems: List<Long>? = null,
    val showListFilterRow: Boolean = false,

    val showDeleteSelectedItemsDialog: Boolean = false,
    val showSwipeToDeleteDialog: Long? = null,
    val showMoveOrCopySelectedItemsDialog: MoveOrCopyMode? = null,
    val showEmptyTrashbinDialog: Boolean = false,
    val showUpdateColorOfSelectedBottomSheet: Boolean = false,
    val showUpdateCategoryOfSelectedBottomSheet: Boolean = false,
    val showDateSelectorBottomSheet: Boolean = false,

    val aiProvider: AiProvider = AiProvider.DISABLED,
    /** Whether [aiProvider]'s own settings are complete, see [AiProvider.isConfigured]. */
    val isAiProviderConfigured: Boolean = false,
    val showDeriveEntriesBottomSheet: Boolean = false,
    val aiDerivedEntriesResult: AiDeriveEntriesResult? = null,

    val draggingIcalEntryId: Long? = null,
    val scrollToDate: IcsDateTime? = null,
    val scrollToTop: Boolean = false,
    /** Entry the list should scroll to, see [resolveScrollTarget]. Reset by the screen once handled. */
    val scrollToUid: String? = null,

    val listCollapsedGroups: Set<String> = emptySet(),
    val spectacledVariant: SpectacledVariant = SpectacledVariant.NOTES,  // must be overwritten immediately on load

    // Single ordered structure every list screen renders from:
    // pinned -> grouped-by-selection -> no-criteria -> archived -> trashbin. Built in [recompute].
    val sections: List<ListSection> = emptyList(),
    val subtasks: Map<String, List<IcalEntry>> = emptyMap()
) {

    val showSearchBar: Boolean
        get() = listFilterCriteria.searchQuery != null

    val showMultiselectBar: Boolean
        get() = multiselectItems != null

    /**
     * All entries currently shown in the grouped/no-criteria body (everything except pinned,
     * archived and the trashbin). Backs "select all".
     */
    val displayedEntries: List<IcalEntry>
        get() = sections
            .filter { it.kind == ListSection.Kind.GROUPED || it.kind == ListSection.Kind.NO_CRITERIA }
            .flatMap { it.entries }

    /**
     * The entries the user can reorder by drag-and-drop. Leaves out the no-criteria section (e.g. dated
     * journals in the notes list), which is shown on its own below, like under any other sorting.
     */
    val draggableEntries: List<IcalEntry>
        get() = sections
            .filter { it.kind == ListSection.Kind.GROUPED }
            .flatMap { it.entries }

    /** True when there is nothing to show outside the trashbin (drives the empty-state overlay). */
    val isDisplayEmpty: Boolean
        get() = sections.none { it.kind != ListSection.Kind.TRASHBIN && it.entries.isNotEmpty() }

    /**
     * Where to scroll for the top-level entries [uids] the user just created: the first of them the
     * list shows. Null while the list does not hold all of them yet (they are inserted one by one).
     */
    fun resolveScrollTarget(uids: List<String>): ScrollTarget? {
        val loadedUids = icalEntries.map { it.uid }.toSet()
        if (!loadedUids.containsAll(uids))
            return null

        val shownSections = sections.filter { it.kind != ListSection.Kind.TRASHBIN }
        val shownUids = uids.filter { uid -> shownSections.any { section -> section.entries.any { it.uid == uid } } }
        val targetSection = shownSections.firstOrNull { section -> section.entries.any { it.uid in shownUids } }

        return ScrollTarget(
            uid = targetSection?.entries?.first { it.uid in shownUids }?.uid,
            collapsedSectionKey = targetSection?.key?.takeIf { targetSection.header != null && it in listCollapsedGroups },
            hiddenCount = uids.size - shownUids.size
        )
    }

    /** Whether the list renders the body from the drag-and-drop list (Notes and Tasks) instead of [sections]. */
    val rendersDragAndDropList: Boolean
        get() = spectacledVariant != SpectacledVariant.JOURNALS
                && listSortedBy == ListSortedBy.DRAGANDDROP
                && !showSearchBar

    /**
     * The index of the entry with [uid] among the items of the lazy list or grid, headers included,
     * or null if it is not rendered (collapsed or not in the list). Mirrors how the list screens
     * build their items: either all [sections], or the [dragAndDropList] (the grouped entries, see
     * [draggableEntries]) followed by the other sections.
     */
    fun renderedIndexOf(uid: String, dragAndDropList: List<IcalEntry>): Int? {
        var index = 0
        if (rendersDragAndDropList) {
            val dragAndDropIndex = dragAndDropList.indexOfFirst { it.uid == uid }
            if (dragAndDropIndex >= 0) return dragAndDropIndex
            index = dragAndDropList.size
        }
        for (section in sections) {
            if (rendersDragAndDropList && section.kind == ListSection.Kind.GROUPED) continue
            if (section.entries.isEmpty()) continue
            if (section.header != null) index++
            if (section.header != null && section.key in listCollapsedGroups) continue
            val entryIndex = section.entries.indexOfFirst { it.uid == uid }
            if (entryIndex >= 0) return index + entryIndex
            index += section.entries.size
        }
        return null
    }

    fun recompute(): ListState {
        val baseList = getBaseList(icalEntries)
        val subtasks = getSubtasksLogic(icalEntries)
        val filteredList = getFilteredList(baseList, subtasks.keys)
        val sortedList = getSortedList(filteredList)

        return this.copy(
            sections = buildSections(sortedList),
            subtasks = subtasks
        )
    }


    private fun getBaseList(icalEntries: List<IcalEntry>) =
        icalEntries
            .filter { when(spectacledVariant) {
                SpectacledVariant.JOURNALS, SpectacledVariant.NOTES -> (it.isJournal() || it.isNote())
                SpectacledVariant.TASKS -> it.isTask() && it.parentUid == null
        } }

    private fun getSubtasksLogic(icalEntries: List<IcalEntry>) =
        icalEntries
                    .filter {
                        if(it.syncState.isDeletedState() || it.parentUid == null)
                            return@filter false

                        if(listFilterCriteria.hideCompletedTasks && it.isDoneOrCancelled())
                            return@filter false

                        val matchesQuery = listFilterCriteria.searchQuery.isNullOrBlank()
                                || it.summary?.contains(listFilterCriteria.searchQuery, ignoreCase = true) == true
                                || it.description?.contains(listFilterCriteria.searchQuery, ignoreCase = true) == true

                        return@filter matchesQuery
                    }
                    .sortedBy { it.orderNo ?: it.created.instant.toEpochMilliseconds() }
                    .groupBy { it.parentUid!! }

    private fun getFilteredList(icalEntries: List<IcalEntry>, matchingSubtaskUIDs: Set<String>): List<IcalEntry> {
        // Early exit if no filter is active
        if (!listFilterCriteria.anyFilterActive()) return icalEntries

        // A matching subtask only stands in for the search text: the entry itself must still pass all other filters.
        val criteriaWithoutSearch = listFilterCriteria.copy(searchQuery = null)
        return icalEntries.filter {
            it.matches(listFilterCriteria)
                    || (it.uid in matchingSubtaskUIDs && it.matches(criteriaWithoutSearch))
        }
    }


    private fun getSortedList(icalEntries: List<IcalEntry>): List<IcalEntry> {
        val ascending = listSortedByAscending
        return when (listSortedBy) {
            ListSortedBy.CREATED -> {
                // switching ascending and descending for date fields as this is more intuitive for users
                if (ascending) icalEntries.sortedByDescending { it.created.instant }
                else icalEntries.sortedBy { it.created.instant }
            }
            ListSortedBy.LAST_MODIFIED -> {
                // switching ascending and descending for date fields as this is more intuitive for users
                if (ascending) icalEntries.sortedByDescending { it.lastModified?.instant ?: it.created.instant }
                else icalEntries.sortedBy { it.lastModified?.instant ?: it.created.instant }
            }
            ListSortedBy.DATE, ListSortedBy.START -> {
                val comparator = compareBy<IcalEntry> { it.dtStart?.toLocalDateTime() }
                // switching ascending and descending for date fields as this is more intuitive for users
                val order = if (ascending) comparator.reversed() else comparator
                icalEntries.sortedWith(compareBy<IcalEntry> { it.dtStart == null }.then(order))
            }
            ListSortedBy.DUE -> {
                val comparator = compareBy<IcalEntry> { it.due?.toLocalDateTime() }
                // switching ascending and descending for date fields as this is more intuitive for users
                val order = if (ascending) comparator.reversed() else comparator
                icalEntries.sortedWith(compareBy<IcalEntry> { it.due == null }.then(order))
            }
            ListSortedBy.ALPHABETICALLY -> {
                val selector: (IcalEntry) -> String = { it.summary?.uppercase() ?: it.description?.uppercase() ?: "" }
                if (ascending) icalEntries.sortedBy(selector)
                else icalEntries.sortedByDescending(selector)
            }
            ListSortedBy.DRAGANDDROP -> { icalEntries.sortedBy { it.orderNo ?: Long.MAX_VALUE } }
        }
    }


    /**
     * Assembles the ordered section list every list screen renders from:
     * pinned -> grouped-by-selection -> no-criteria -> archived -> trashbin.
     * @param entries  the already filtered + sorted
     */
    private fun buildSections(entries: List<IcalEntry>): List<ListSection> {
        val [trashbin, notTrashbin] = entries.partition { it.syncState.isDeletedState() }
        // archived wins over pinned: the pin is kept and takes effect again once the entry is restored
        val [archived, active] = notTrashbin.partition { it.isArchived() }
        // Only the notes variant shows pinned entries separately, and not under drag-and-drop: there the
        // user decides what is on top, so pinned entries are ordered along with all others.
        val showPinned = spectacledVariant == SpectacledVariant.NOTES && listSortedBy != ListSortedBy.DRAGANDDROP
        val [pinned, rest] = active.partition { showPinned && it.isPinned() }
        val [noCriteria, grouped] = rest.partition { it.isNoCriteria() }

        return buildList {
            if (pinned.isNotEmpty()) add(
                ListSection(
                    key = LIST_COLLAPSED_GROUP_PINNED,
                    header = ListSectionHeader.Res(Res.string.pinned, iconDrawableRes = Res.drawable.ic_pin_rotated),
                    entries = pinned,
                    kind = ListSection.Kind.PINNED
                )
            )

            addAll(groupedSections(grouped))

            if (noCriteria.isNotEmpty()) add(
                ListSection(
                    key = LIST_COLLAPSED_GROUP_NO_CRITERIA,
                    header = ListSectionHeader.Res(noCriteriaHeaderRes()),
                    entries = noCriteria,
                    kind = ListSection.Kind.NO_CRITERIA,
                    dimmed = true
                )
            )

            if (archived.isNotEmpty()) add(
                ListSection(
                    key = LIST_COLLAPSED_GROUP_ARCHIVED,
                    header = ListSectionHeader.Res(Res.string.archived, iconDrawableRes = Res.drawable.ic_archive),
                    entries = archived,
                    kind = ListSection.Kind.ARCHIVED
                )
            )

            if (trashbin.isNotEmpty()) add(
                ListSection(
                    key = LIST_COLLAPSED_GROUP_TRASHBIN,
                    header = ListSectionHeader.Res(Res.string.trashbin_x, param = trashbin.size, iconDrawableRes = Res.drawable.ic_trashbin),
                    entries = trashbin,
                    kind = ListSection.Kind.TRASHBIN,
                    dimmed = true
                )
            )
        }
    }

    /** Builds the grouped ("grouped by the given selection") sections for [entries]. */
    private fun groupedSections(entries: List<IcalEntry>): List<ListSection> {
        if (entries.isEmpty()) return emptyList()

        // Journals always groups chronologically by month with sticky headers, regardless of sort.
        if (spectacledVariant == SpectacledVariant.JOURNALS)
            return monthSections(entries)

        return when (listSortedBy) {
            ListSortedBy.CREATED -> datetimeBucketSections(entries, ListGrouping.createdGroups) { it.created }
            ListSortedBy.LAST_MODIFIED -> datetimeBucketSections(entries, ListGrouping.lastModifiedGroups) { it.lastModified ?: it.created }
            ListSortedBy.START -> datetimeBucketSections(entries, ListGrouping.startGroups) { it.dtStart }
            ListSortedBy.DUE -> datetimeBucketSections(entries, ListGrouping.dueGroups) { it.due }
            ListSortedBy.DATE -> daySections(entries)
            // No grouping criterion: a single header-less block.
            ListSortedBy.ALPHABETICALLY, ListSortedBy.DRAGANDDROP -> listOf(
                ListSection(key = "grouped_all", header = null, entries = entries, kind = ListSection.Kind.GROUPED)
            )
        }
    }

    /** Groups [entries] into [ListGrouping] date buckets, preserving the sorted encounter order. */
    private fun datetimeBucketSections(
        entries: List<IcalEntry>,
        groups: Set<ListGrouping>,
        dateSelector: (IcalEntry) -> IcsDateTime?
    ): List<ListSection> =
        entries
            .groupBy { ListGrouping.getGrouping(groups, dateSelector(it)) }
            .mapNotNull { [grouping, groupEntries] ->
                // null grouping is routed to the no-criteria section, so it never reaches here.
                if (grouping == null)
                    return@mapNotNull null

                ListSection(
                    key = grouping.name,
                    header = grouping.stringRes?.let { ListSectionHeader.Res(it, grouping.stringResParam) },
                    entries = groupEntries,
                    kind = ListSection.Kind.GROUPED
                )
            }

    /** Groups [entries] by calendar day (dtStart is guaranteed non-null: undated entries are no-criteria). */
    private fun daySections(entries: List<IcalEntry>): List<ListSection> =
        entries
            .groupBy { it.dtStart!!.formatLocalized(IcsDateTimeFormat.DATE) }
            .map { [day, dayEntries] ->
                ListSection(key = day, header = ListSectionHeader.Raw(day), entries = dayEntries, kind = ListSection.Kind.GROUPED)
            }

    /** Groups [entries] by month for the journals list (dtStart guaranteed non-null: undated notes are no-criteria). */
    private fun monthSections(entries: List<IcalEntry>): List<ListSection> =
        entries
            .groupBy {
                val dt = it.dtStart!!.toLocalDateTime()
                "${dt.year}-${dt.month.number}"
            }
            .map { [monthKey, monthEntries] ->
                ListSection(
                    key = monthKey,
                    header = ListSectionHeader.Month(monthEntries.firstOrNull()?.dtStart),
                    entries = monthEntries,
                    kind = ListSection.Kind.GROUPED
                )
            }

    /**
     * Whether [this] belongs in the "no criteria" section: it is the wrong entry type for this app
     * (a dated journal in the notes list, an undated note in the journals list), or it lacks the
     * value the list is currently grouped by (e.g. no start/due date).
     */
    private fun IcalEntry.isNoCriteria(): Boolean {
        if (isWrongTypeForVariant()) return true
        if (spectacledVariant == SpectacledVariant.JOURNALS) return false  // undated already caught above
        return when (listSortedBy) {
            ListSortedBy.CREATED -> ListGrouping.getGrouping(ListGrouping.createdGroups, created) == null
            ListSortedBy.LAST_MODIFIED -> ListGrouping.getGrouping(ListGrouping.lastModifiedGroups, lastModified ?: created) == null
            ListSortedBy.START -> ListGrouping.getGrouping(ListGrouping.startGroups, dtStart) == null
            ListSortedBy.DUE -> ListGrouping.getGrouping(ListGrouping.dueGroups, due) == null
            ListSortedBy.DATE -> dtStart == null
            ListSortedBy.ALPHABETICALLY, ListSortedBy.DRAGANDDROP -> false
        }
    }

    /** An entry whose type doesn't match this app: dated "journals" in the notes list and vice versa. */
    private fun IcalEntry.isWrongTypeForVariant(): Boolean = when (spectacledVariant) {
        SpectacledVariant.NOTES -> isJournal()
        SpectacledVariant.JOURNALS -> isNote()
        SpectacledVariant.TASKS -> false
    }

    private fun noCriteriaHeaderRes() = when (spectacledVariant) {
        SpectacledVariant.NOTES -> Res.string.grouping_other      // dated "journals" shown in the notes list
        SpectacledVariant.JOURNALS -> Res.string.grouping_no_date // undated "notes" shown in the journals list
        SpectacledVariant.TASKS -> Res.string.grouping_no_date    // tasks without the sorted date
    }
}

data class ScrollTarget(
    /** The entry to scroll to, null if the filter hides all of them. */
    val uid: String?,
    /** The collapsed section that holds [uid] and has to be expanded first. */
    val collapsedSectionKey: String?,
    /** How many of the requested entries the current filter hides. */
    val hiddenCount: Int
)
