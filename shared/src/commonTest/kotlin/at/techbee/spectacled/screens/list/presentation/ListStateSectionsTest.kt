package at.techbee.spectacled.screens.list.presentation

import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.core.data.ics.IcsDateTime
import at.techbee.spectacled.screens.core.domain.IcalEntry
import at.techbee.spectacled.screens.core.domain.Status
import at.techbee.spectacled.screens.core.domain.SyncState
import at.techbee.spectacled.screens.list.presentation.datastructures.ListFilterCriteria
import at.techbee.spectacled.screens.list.presentation.datastructures.ListSection
import at.techbee.spectacled.screens.list.presentation.datastructures.ListSortedBy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.datetime.TimeZone
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

class ListStateSectionsTest {

    /** The notes list is built as pinned -> grouped -> no-criteria -> trashbin, and a dated journal
     *  (wrong type for the notes app) is pulled into the no-criteria section. */
    @Test
    fun notesSectionsAreOrderedAndSplitByType() {
        val pinnedNote = IcalEntry.newNote().copy(categories = listOf(IcalEntry.PINNED_CATEGORY))
        val plainNote = IcalEntry.newNote()
        val datedJournal = IcalEntry.newJournal()            // wrong type for the notes app
        val deletedNote = IcalEntry.newNote().copy(syncState = SyncState.LOCAL_DELETED)

        val state = ListState(
            icalEntries = listOf(pinnedNote, plainNote, datedJournal, deletedNote),
            spectacledVariant = SpectacledVariant.NOTES
        ).recompute()

        assertEquals(
            listOf(
                ListSection.Kind.PINNED,
                ListSection.Kind.GROUPED,
                ListSection.Kind.NO_CRITERIA,
                ListSection.Kind.TRASHBIN
            ),
            state.sections.map { it.kind }
        )

        assertEquals(listOf(pinnedNote.uid), state.sections.first { it.kind == ListSection.Kind.PINNED }.entries.map { it.uid })
        assertEquals(listOf(datedJournal.uid), state.sections.first { it.kind == ListSection.Kind.NO_CRITERIA }.entries.map { it.uid })
        assertEquals(listOf(deletedNote.uid), state.sections.first { it.kind == ListSection.Kind.TRASHBIN }.entries.map { it.uid })

        // The body feed (select-all) excludes pinned and trashbin, but keeps the no-criteria entry.
        assertEquals(setOf(plainNote.uid, datedJournal.uid), state.displayedEntries.map { it.uid }.toSet())
        assertFalse(state.isDisplayEmpty)
    }

    /** Archived entries get their own section right above the trashbin, whichever section they would
     *  be in otherwise - except for deleted ones, which stay in the trashbin. */
    @Test
    fun archivedEntriesGoToTheirOwnSectionAboveTrashbin() {
        val archived = listOf(IcalEntry.ARCHIVED_CATEGORY)
        val plainNote = IcalEntry.newNote()
        val archivedNote = IcalEntry.newNote().copy(categories = archived)
        val archivedPinnedNote = IcalEntry.newNote().copy(categories = archived + IcalEntry.PINNED_CATEGORY)
        val deletedArchivedNote = IcalEntry.newNote().copy(categories = archived, syncState = SyncState.LOCAL_DELETED)

        ListSortedBy.entries.forEach { sortedBy ->
            val state = ListState(
                icalEntries = listOf(plainNote, archivedNote, archivedPinnedNote, deletedArchivedNote),
                spectacledVariant = SpectacledVariant.NOTES,
                listSortedBy = sortedBy
            ).recompute()

            assertEquals(
                listOf(ListSection.Kind.ARCHIVED, ListSection.Kind.TRASHBIN),
                state.sections.takeLast(2).map { it.kind }
            )
            assertEquals(
                setOf(archivedNote.uid, archivedPinnedNote.uid),
                state.sections.single { it.kind == ListSection.Kind.ARCHIVED }.entries.map { it.uid }.toSet()
            )
            assertEquals(
                listOf(deletedArchivedNote.uid),
                state.sections.single { it.kind == ListSection.Kind.TRASHBIN }.entries.map { it.uid }
            )
            assertTrue(state.sections.none { it.kind == ListSection.Kind.PINNED })
            // Neither drag-and-drop nor "select all" reaches archived entries.
            assertEquals(listOf(plainNote.uid), state.displayedEntries.map { it.uid })
        }
    }

    /** Under drag-and-drop the user decides what is on top: pinned notes are ordered along with the others. */
    @Test
    fun pinnedNotesAreOrderedLikeOthersUnderDragAndDrop() {
        val first = IcalEntry.newNote().copy(orderNo = 1L)
        val pinned = IcalEntry.newNote().copy(orderNo = 2L, categories = listOf(IcalEntry.PINNED_CATEGORY))
        val last = IcalEntry.newNote().copy(orderNo = 3L)

        val state = ListState(
            icalEntries = listOf(pinned, last, first),
            spectacledVariant = SpectacledVariant.NOTES,
            listSortedBy = ListSortedBy.DRAGANDDROP
        ).recompute()

        assertTrue(state.sections.none { it.kind == ListSection.Kind.PINNED })
        assertEquals(listOf(first.uid, pinned.uid, last.uid), state.displayedEntries.map { it.uid })
    }

    /** Dated journals stay in the "Other" section under drag-and-drop too, even if they carry an orderNo
     *  from before: they can't be reordered, but "select all" still reaches them. */
    @Test
    fun journalsAreNotDraggableInNotesList() {
        val journal = IcalEntry.newJournal().copy(orderNo = 0L)
        val first = IcalEntry.newNote().copy(orderNo = 1L)
        val last = IcalEntry.newNote().copy(orderNo = 2L)

        val state = ListState(
            icalEntries = listOf(last, journal, first),
            spectacledVariant = SpectacledVariant.NOTES,
            listSortedBy = ListSortedBy.DRAGANDDROP
        ).recompute()

        assertEquals(listOf(first.uid, last.uid), state.draggableEntries.map { it.uid })
        assertEquals(
            listOf(journal.uid),
            state.sections.single { it.kind == ListSection.Kind.NO_CRITERIA }.entries.map { it.uid }
        )
        assertEquals(setOf(first.uid, last.uid, journal.uid), state.displayedEntries.map { it.uid }.toSet())
    }

    /** Sorting tasks by due date routes a task without a due date to the no-criteria section instead
     *  of bucketing it under "now" (the previous `?: IcsDateTime.now()` behaviour). */
    @Test
    fun taskWithoutDueDateGoesToNoCriteria() {
        val taskWithDue = IcalEntry.newTask().copy(due = IcsDateTime.nowFloating())
        val taskNoDue = IcalEntry.newTask().copy(due = null)

        val state = ListState(
            icalEntries = listOf(taskWithDue, taskNoDue),
            spectacledVariant = SpectacledVariant.TASKS,
            listSortedBy = ListSortedBy.DUE
        ).recompute()

        val noCriteria = state.sections.first { it.kind == ListSection.Kind.NO_CRITERIA }
        assertEquals(listOf(taskNoDue.uid), noCriteria.entries.map { it.uid })

        val grouped = state.sections.filter { it.kind == ListSection.Kind.GROUPED }
        assertTrue(grouped.isNotEmpty())
        assertTrue(grouped.none { section -> section.entries.any { it.uid == taskNoDue.uid } })
        assertTrue(grouped.any { section -> section.entries.any { it.uid == taskWithDue.uid } })
    }

    /** Sorted by drag-and-drop, the entries the list renders are the filtered ones. The view model's
     *  drag-and-drop list is fed from the same sections, so a filter that didn't reach here couldn't
     *  reach the Tasks/Notes list either. */
    @Test
    fun displayedEntriesRespectFiltersWhenSortedByDragAndDrop() {
        val openTask = IcalEntry.newTask().copy(summary = "open", categories = listOf("work"))
        val doneTask = IcalEntry.newTask().copy(summary = "done", percentComplete = 100L)
        val otherCategoryTask = IcalEntry.newTask().copy(summary = "other", categories = listOf("home"))

        val state = ListState(
            icalEntries = listOf(openTask, doneTask, otherCategoryTask),
            spectacledVariant = SpectacledVariant.TASKS,
            listSortedBy = ListSortedBy.DRAGANDDROP
        )

        assertEquals(
            setOf(openTask.uid, doneTask.uid, otherCategoryTask.uid),
            state.recompute().displayedEntries.map { it.uid }.toSet()
        )

        val hidingCompleted = state.copy(
            listFilterCriteria = ListFilterCriteria(hideCompletedTasks = true)
        ).recompute()
        assertEquals(
            setOf(openTask.uid, otherCategoryTask.uid),
            hidingCompleted.displayedEntries.map { it.uid }.toSet()
        )

        val filteredByCategory = state.copy(
            listFilterCriteria = ListFilterCriteria(searchCategories = listOf("work"))
        ).recompute()
        assertEquals(listOf(openTask.uid), filteredByCategory.displayedEntries.map { it.uid })
    }

    /** An entry is found through its subtasks' text, but having subtasks doesn't exempt it from the other filters. */
    @Test
    fun matchingSubtaskOnlyReplacesTheSearchText() {
        val openWork = IcalEntry.newTask().copy(summary = "open", categories = listOf("work"), status = Status.IN_PROCESS)
        val doneHome = IcalEntry.newTask().copy(summary = "done", categories = listOf("home"), status = Status.COMPLETED)
        val withoutSubtask = IcalEntry.newTask().copy(summary = "single", categories = listOf("work"), status = Status.IN_PROCESS)
        val subtasks = listOf(openWork, doneHome).map {
            IcalEntry.newTask().copy(summary = "Buy milk", parentUid = it.uid)
        }

        fun displayed(criteria: ListFilterCriteria) = ListState(
            icalEntries = listOf(openWork, doneHome, withoutSubtask) + subtasks,
            spectacledVariant = SpectacledVariant.TASKS,
            listFilterCriteria = criteria
        ).recompute().displayedEntries.map { it.uid }.toSet()

        // found through the subtask
        assertEquals(setOf(openWork.uid, doneHome.uid), displayed(ListFilterCriteria(searchQuery = "MILK")))

        // the other filters apply to the entry itself, with and without a search
        listOf(
            ListFilterCriteria(searchCategories = listOf("work")),
            ListFilterCriteria(filterStatus = listOf(Status.IN_PROCESS)),
            ListFilterCriteria(hideCompletedTasks = true)
        ).forEach { criteria ->
            assertEquals(setOf(openWork.uid, withoutSubtask.uid), displayed(criteria))
            assertEquals(setOf(openWork.uid, withoutSubtask.uid), displayed(criteria.copy(searchQuery = "")))
            assertEquals(setOf(openWork.uid), displayed(criteria.copy(searchQuery = "milk")))
        }
    }

    @Test
    fun entriesWithoutOrderNoSortLastUnderDragAndDrop() {
        val unordered = IcalEntry.newTask().copy(summary = "never dragged", orderNo = null)
        val ordered = IcalEntry.newTask().copy(summary = "dragged", orderNo = 1L)

        val state = ListState(
            icalEntries = listOf(unordered, ordered),
            spectacledVariant = SpectacledVariant.TASKS,
            listSortedBy = ListSortedBy.DRAGANDDROP
        ).recompute()

        assertEquals(listOf(ordered.uid, unordered.uid), state.displayedEntries.map { it.uid })
    }

    /** Due dates sort like the other date fields: "ascending" puts the latest due date first, and
     *  descending the soonest. All three are 30+ days out so they share one group and keep sort order. */
    @Test
    fun dueSortOrderFollowsAscendingFlag() {
        val now = Clock.System.now()
        fun dueIn(days: Int) = IcalEntry.newTask().copy(due = IcsDateTime(now.plus(days.days), false, TimeZone.UTC))
        val soon = dueIn(40)
        val mid = dueIn(50)
        val late = dueIn(60)

        fun order(ascending: Boolean) = ListState(
            icalEntries = listOf(mid, soon, late),
            spectacledVariant = SpectacledVariant.TASKS,
            listSortedBy = ListSortedBy.DUE,
            listSortedByAscending = ascending
        ).recompute().displayedEntries.map { it.uid }

        assertEquals(listOf(late.uid, mid.uid, soon.uid), order(ascending = true))
        assertEquals(listOf(soon.uid, mid.uid, late.uid), order(ascending = false))
    }
}
