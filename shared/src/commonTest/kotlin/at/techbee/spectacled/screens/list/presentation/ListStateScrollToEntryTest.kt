package at.techbee.spectacled.screens.list.presentation

import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.core.data.LIST_COLLAPSED_GROUP_PINNED
import at.techbee.spectacled.screens.core.data.LIST_COLLAPSED_GROUP_TRASHBIN
import at.techbee.spectacled.screens.core.domain.IcalEntry
import at.techbee.spectacled.screens.core.domain.SyncState
import at.techbee.spectacled.screens.list.presentation.datastructures.ListFilterCriteria
import at.techbee.spectacled.screens.list.presentation.datastructures.ListSortedBy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ListStateScrollToEntryTest {

    private val pinned = IcalEntry.newNote().copy(summary = "pinned", categories = listOf(IcalEntry.PINNED_CATEGORY))
    private val noteA = IcalEntry.newNote().copy(summary = "a", categories = listOf("work"))
    private val noteB = IcalEntry.newNote().copy(summary = "b")

    /** Notes sorted alphabetically: a pinned section with a header, then one header-less block. */
    private fun notesState(vararg entries: IcalEntry, collapsed: Set<String> = emptySet(), filter: ListFilterCriteria = ListFilterCriteria()) =
        ListState(
            icalEntries = entries.toList(),
            spectacledVariant = SpectacledVariant.NOTES,
            listSortedBy = ListSortedBy.ALPHABETICALLY,
            listCollapsedGroups = collapsed,
            listFilterCriteria = filter
        ).recompute()

    @Test
    fun renderedIndexCountsHeadersAndEntries() {
        val state = notesState(pinned, noteA, noteB)
        // pinned header, pinned, a, b
        assertEquals(1, state.renderedIndexOf(pinned.uid, emptyList()))
        assertEquals(2, state.renderedIndexOf(noteA.uid, emptyList()))
        assertEquals(3, state.renderedIndexOf(noteB.uid, emptyList()))
    }

    @Test
    fun renderedIndexSkipsCollapsedSections() {
        val state = notesState(pinned, noteA, noteB, collapsed = setOf(LIST_COLLAPSED_GROUP_PINNED))
        assertNull(state.renderedIndexOf(pinned.uid, emptyList()))
        // only the collapsed header is left above
        assertEquals(1, state.renderedIndexOf(noteA.uid, emptyList()))
    }

    @Test
    fun renderedIndexFollowsTheDragAndDropListThenTheTrashbin() {
        val taskX = IcalEntry.newTask().copy(summary = "x", orderNo = 1L)
        val taskY = IcalEntry.newTask().copy(summary = "y", orderNo = 2L)
        val deleted = IcalEntry.newTask().copy(summary = "z", syncState = SyncState.LOCAL_DELETED)
        val state = ListState(
            icalEntries = listOf(taskX, taskY, deleted),
            spectacledVariant = SpectacledVariant.TASKS,
            listSortedBy = ListSortedBy.DRAGANDDROP
        ).recompute()
        val dragAndDropList = listOf(taskY, taskX)   // the order the user dragged them into

        assertEquals(0, state.renderedIndexOf(taskY.uid, dragAndDropList))
        assertEquals(1, state.renderedIndexOf(taskX.uid, dragAndDropList))
        // two drag-and-drop items, then the trashbin header
        assertEquals(3, state.renderedIndexOf(deleted.uid, dragAndDropList))
        assertNull(state.copy(listCollapsedGroups = setOf(LIST_COLLAPSED_GROUP_TRASHBIN)).renderedIndexOf(deleted.uid, dragAndDropList))
    }

    /** Notes under drag-and-drop: the drag-and-drop list holds the grouped notes only; "Other"
     *  (a dated journal) and the archive follow it as sections. */
    @Test
    fun renderedIndexCountsTheSectionsBelowTheNotesDragAndDropList() {
        val note = IcalEntry.newNote().copy(summary = "note", orderNo = 1L)
        val datedJournal = IcalEntry.newJournal()
        val archived = IcalEntry.newNote().copy(summary = "archived", categories = listOf(IcalEntry.ARCHIVED_CATEGORY))
        val state = ListState(
            icalEntries = listOf(note, datedJournal, archived),
            spectacledVariant = SpectacledVariant.NOTES,
            listSortedBy = ListSortedBy.DRAGANDDROP
        ).recompute()
        val dragAndDropList = state.draggableEntries

        assertEquals(listOf(note.uid), dragAndDropList.map { it.uid })
        assertEquals(0, state.renderedIndexOf(note.uid, dragAndDropList))
        // one drag-and-drop item, then the "Other" header
        assertEquals(2, state.renderedIndexOf(datedJournal.uid, dragAndDropList))
        // ... "Other" with one entry, then the archive header
        assertEquals(4, state.renderedIndexOf(archived.uid, dragAndDropList))
    }

    @Test
    fun scrollTargetWaitsUntilAllEntriesAreInTheList() {
        assertNull(notesState(noteA).resolveScrollTarget(listOf(noteA.uid, noteB.uid)))
    }

    @Test
    fun scrollTargetIsTheFirstRenderedEntry() {
        val target = notesState(pinned, noteA, noteB).resolveScrollTarget(listOf(noteB.uid, noteA.uid))
        assertEquals(ScrollTarget(uid = noteA.uid, collapsedSectionKey = null, hiddenCount = 0), target)
    }

    @Test
    fun scrollTargetInACollapsedSectionExpandsIt() {
        val target = notesState(pinned, noteA, collapsed = setOf(LIST_COLLAPSED_GROUP_PINNED)).resolveScrollTarget(listOf(pinned.uid))
        assertEquals(ScrollTarget(uid = pinned.uid, collapsedSectionKey = LIST_COLLAPSED_GROUP_PINNED, hiddenCount = 0), target)
    }

    @Test
    fun scrollTargetCountsEntriesTheFilterHides() {
        val state = notesState(noteA, noteB, filter = ListFilterCriteria(searchCategories = listOf("work")))
        assertEquals(ScrollTarget(uid = null, collapsedSectionKey = null, hiddenCount = 1), state.resolveScrollTarget(listOf(noteB.uid)))
        assertEquals(ScrollTarget(uid = noteA.uid, collapsedSectionKey = null, hiddenCount = 1), state.resolveScrollTarget(listOf(noteA.uid, noteB.uid)))
    }
}
