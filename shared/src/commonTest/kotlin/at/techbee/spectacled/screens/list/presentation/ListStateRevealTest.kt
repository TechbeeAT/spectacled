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
import kotlin.test.assertIs
import kotlin.test.assertNull

class ListStateRevealTest {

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

    @Test
    fun revealWaitsUntilAllEntriesAreInTheList() {
        val state = notesState(noteA)
        assertEquals(RevealResolution.Pending, state.resolveReveal(listOf(noteA.uid, noteB.uid)))
    }

    @Test
    fun revealTargetsTheFirstRenderedEntry() {
        val state = notesState(pinned, noteA, noteB)
        val resolution = assertIs<RevealResolution.Reveal>(state.resolveReveal(listOf(noteB.uid, noteA.uid)))
        assertEquals(noteA.uid, resolution.targetUid)
        assertEquals(setOf(noteA.uid, noteB.uid), resolution.highlightUids)
        assertEquals(0, resolution.hiddenCount)
        assertNull(resolution.collapsedSectionKey)
    }

    @Test
    fun revealOfASubtaskTargetsItsParent() {
        val subtask = IcalEntry.newTask().copy(summary = "sub", parentUid = noteB.uid)
        val state = notesState(noteA, noteB, subtask)
        val resolution = assertIs<RevealResolution.Reveal>(state.resolveReveal(listOf(noteB.uid, subtask.uid)))
        assertEquals(noteB.uid, resolution.targetUid)
        assertEquals(setOf(noteB.uid, subtask.uid), resolution.highlightUids)
    }

    @Test
    fun revealExpandsACollapsedSection() {
        val state = notesState(pinned, noteA, collapsed = setOf(LIST_COLLAPSED_GROUP_PINNED))
        val resolution = assertIs<RevealResolution.Reveal>(state.resolveReveal(listOf(pinned.uid)))
        assertEquals(pinned.uid, resolution.targetUid)
        assertEquals(LIST_COLLAPSED_GROUP_PINNED, resolution.collapsedSectionKey)
    }

    @Test
    fun revealCountsEntriesTheFilterHides() {
        val state = notesState(noteA, noteB, filter = ListFilterCriteria(searchCategories = listOf("work")))

        val allHidden = assertIs<RevealResolution.Reveal>(state.resolveReveal(listOf(noteB.uid)))
        assertNull(allHidden.targetUid)
        assertEquals(emptySet(), allHidden.highlightUids)
        assertEquals(1, allHidden.hiddenCount)

        val partlyHidden = assertIs<RevealResolution.Reveal>(state.resolveReveal(listOf(noteA.uid, noteB.uid)))
        assertEquals(noteA.uid, partlyHidden.targetUid)
        assertEquals(1, partlyHidden.hiddenCount)
    }

    @Test
    fun revealOfDeletedEntriesIsIgnored() {
        val deleted = IcalEntry.newNote().copy(syncState = SyncState.LOCAL_DELETED)
        assertEquals(RevealResolution.Ignore, notesState(noteA, deleted).resolveReveal(listOf(deleted.uid)))
    }
}
