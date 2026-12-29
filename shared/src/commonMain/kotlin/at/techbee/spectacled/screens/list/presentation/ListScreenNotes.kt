package at.techbee.spectacled.screens.list.presentation

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridItemScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import at.techbee.spectacled.SpectacledVariant
import at.techbee.spectacled.screens.core.domain.IcalEntry
import at.techbee.spectacled.screens.core.presentation.components.SplashScreen
import at.techbee.spectacled.screens.list.presentation.components.ListDragHandle
import at.techbee.spectacled.screens.list.presentation.components.ListItem
import at.techbee.spectacled.screens.list.presentation.components.TaskListItem
import at.techbee.spectacled.screens.list.presentation.components.listSections
import at.techbee.spectacled.screens.list.presentation.datastructures.ListLayout
import at.techbee.spectacled.screens.list.presentation.datastructures.ListSection
import at.techbee.spectacled.screens.list.presentation.datastructures.ListSortedBy
import at.techbee.spectacled.theme.AppTheme
import org.jetbrains.compose.resources.stringResource
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyStaggeredGridState
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.no_entries_found_in_this_folder
import spectacled.shared.generated.resources.no_matching_entries_found

@Composable
fun ListScreenNotes(
    state: ListState,
    dragAndDropList: List<IcalEntry>,
    onAction: (ListAction) -> Unit,
    modifier: Modifier = Modifier
) {

    val hapticFeedback = LocalHapticFeedback.current

    val lazyStaggeredGridState: LazyStaggeredGridState = rememberLazyStaggeredGridState()
    val reorderableLazyListState = rememberReorderableLazyStaggeredGridState(lazyStaggeredGridState) { from, to ->
        // Resolved by key: the pinned section above the entries shifts their index in the grid.
        val fromIndex = dragAndDropList.indexOfFirst { it.uid == from.key }
        val toIndex = dragAndDropList.indexOfFirst { it.uid == to.key }
        if (fromIndex == -1 || toIndex == -1)
            return@rememberReorderableLazyStaggeredGridState
        onAction(ListAction.OnUpdateOrderNo(fromIndex, toIndex))
        hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }

    LaunchedEffect(state.scrollToTop) {
        if(state.scrollToTop) {
            // Reset in finally: a user gesture cancels the animation, and a flag left at true
            // would keep the next scroll request from restarting this effect.
            try {
                lazyStaggeredGridState.animateScrollToItem(0)
            } finally {
                onAction(ListAction.OnScrollToTop(false))
            }
        }
    }

    @Composable
    fun LazyStaggeredGridItemScope.getNoteListItem(
        icalEntry: IcalEntry,
        subtasks: List<IcalEntry> = emptyList(),
        index: Int,
        lastIndex: Int,
        isDragging: Boolean = false,
        dragHandle: @Composable () -> Unit = {},
        interactionSource: MutableInteractionSource? = null,
        modifier: Modifier = Modifier
    ) {

        val isFirst = state.draggingIcalEntryId != null || (state.listLayout == ListLayout.LIST && index == 0) || state.listLayout == ListLayout.STAGGERED_GRID
        val isLast = subtasks.isEmpty() || state.draggingIcalEntryId != null || (state.listLayout == ListLayout.LIST && index == lastIndex) || state.listLayout == ListLayout.STAGGERED_GRID


        Column {
            ListItem(
                icalEntry = icalEntry,
                showDayBlock = true,
                isFirst = isFirst,
                isLast = isLast,
                isSelected = state.multiselectItems?.contains(icalEntry.id) == true || isDragging,
                interactionSource = interactionSource,
                onClick = {
                    if (state.multiselectItems == null)
                        onAction(ListAction.OnIcalEntryClicked(icalEntry.id))
                    else
                        onAction(ListAction.OnToggleMultiselectItem(icalEntry.id))
                },
                onLongClick = { onAction(ListAction.OnToggleMultiselectItem(icalEntry.id)) },
                onSwipeToDelete = { onAction(ListAction.OnShowSwipeToDeleteDialog(icalEntry.id)) },
                dragHandle = dragHandle,
                deletePending = state.showSwipeToDeleteDialog == icalEntry.id,
                allowEditing = state.calendar.canWriteContent() && !icalEntry.syncState.isDeletedState() && !icalEntry.isRecurring(),
                modifier = Modifier
                    .widthIn(max = 700.dp)
                    .heightIn(min = 50.dp)
                    .then(modifier)
                    .animateItem()
            )

            subtasks.forEach { subtask ->

                TaskListItem(
                    icalEntry = subtask,
                    isSelected = state.multiselectItems?.contains(subtask.id) == true || isDragging,
                    allowEditing = state.calendar.canWriteContent() && !subtask.syncState.isDeletedState() && !subtask.isRecurring(),
                    deletePending = state.showSwipeToDeleteDialog == subtask.id,
                    onClick = {
                        if (state.multiselectItems == null)
                            onAction(ListAction.OnIcalEntryClicked(subtask.id))
                        else
                            onAction(ListAction.OnToggleMultiselectItem(subtask.id))
                    },
                    onLongClick = { onAction(ListAction.OnToggleMultiselectItem(subtask.id)) },
                    onToggleProgress = { onAction(ListAction.OnToggleProgress(subtask.id)) },
                    onSwipeToDelete = { onAction(ListAction.OnShowSwipeToDeleteDialog(subtask.id)) },
                    modifier = Modifier.padding(start = 48.dp).then(modifier)
                )
            }
        }
    }


    LazyVerticalStaggeredGrid(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalItemSpacing = 2.dp,
        state = lazyStaggeredGridState,
        columns = when (state.listLayout) {
            ListLayout.LIST -> StaggeredGridCells.Fixed(1)
            ListLayout.STAGGERED_GRID -> StaggeredGridCells.Adaptive(150.dp)
        },
        modifier = modifier
    ) {

        // using mutableStateList instead of grouped list for drag and drop
        // this allows us to directly manipulate the list and avoid jitter
        if(state.listSortedBy == ListSortedBy.DRAGANDDROP && !state.showSearchBar) {

            // PINNED (not part of the drag-and-drop feed, so these can't be reordered)
            val otherSections = state.sections.filter {
                it.kind == ListSection.Kind.PINNED || it.kind == ListSection.Kind.ARCHIVED || it.kind == ListSection.Kind.TRASHBIN
            }
            listSections(
                sections = otherSections.filter { it.kind == ListSection.Kind.PINNED },
                collapsedGroups = state.listCollapsedGroups,
                onToggleGroup = { onAction(ListAction.OnToggleListGroupExpanded(it)) },
                onRequestEmptyTrashbin = { onAction(ListAction.OnShowEmptyTrashbinDialog(true)) }
            ) { icalEntry, section, index ->
                getNoteListItem(
                    icalEntry = icalEntry,
                    subtasks = state.subtasks[icalEntry.uid] ?: emptyList(),
                    index = index,
                    lastIndex = section.entries.lastIndex
                )
            }

            // dragAndDropList is refreshed slightly after the state. An entry that was just pinned,
            // archived or deleted would be in both for a moment, and duplicate keys crash the grid.
            val otherUids = otherSections.flatMap { it.entries }.mapTo(mutableSetOf()) { it.uid }
            val reorderableEntries = dragAndDropList.filter { it.uid !in otherUids }

            itemsIndexed(reorderableEntries, key = { _, note -> note.uid }) { index, icalEntry ->

                ReorderableItem(
                    state = reorderableLazyListState,
                    key = icalEntry.uid,
                    enabled = state.calendar.canWriteContent() && !icalEntry.syncState.isDeletedState(),
                ) { isDragging ->

                    LaunchedEffect(isDragging) {
                        if (isDragging) {
                            onAction(ListAction.OnDraggingIcalEntry(icalEntry.id))
                        } else if (state.draggingIcalEntryId == icalEntry.id) {
                            onAction(ListAction.OnPersistOrderNo)
                            onAction(ListAction.OnDraggingIcalEntry(null))
                        }
                    }

                    getNoteListItem(
                        icalEntry = icalEntry,
                        subtasks = state.subtasks[icalEntry.uid] ?: emptyList(),
                        index = index,
                        lastIndex = reorderableEntries.lastIndex,
                        isDragging = isDragging,
                        interactionSource = remember { MutableInteractionSource() },
                        dragHandle = {
                            if (state.listSortedBy == ListSortedBy.DRAGANDDROP)
                                ListDragHandle(this)
                        }
                    )
                }
            }
        } else {
            listSections(
                sections = state.sections.filter { it.kind != ListSection.Kind.ARCHIVED && it.kind != ListSection.Kind.TRASHBIN },
                collapsedGroups = state.listCollapsedGroups,
                onToggleGroup = { onAction(ListAction.OnToggleListGroupExpanded(it)) },
                onRequestEmptyTrashbin = { onAction(ListAction.OnShowEmptyTrashbinDialog(true)) }
            ) { icalEntry, section, index ->
                getNoteListItem(
                    icalEntry = icalEntry,
                    subtasks = state.subtasks[icalEntry.uid] ?: emptyList(),
                    index = index,
                    lastIndex = section.entries.lastIndex,
                    modifier = if (section.dimmed) Modifier.alpha(0.33f) else Modifier
                )
            }
        }

        // ARCHIVED + TRASHBIN (shown below both the drag-and-drop and the grouped body)
        listSections(
            sections = state.sections.filter { it.kind == ListSection.Kind.ARCHIVED || it.kind == ListSection.Kind.TRASHBIN },
            collapsedGroups = state.listCollapsedGroups,
            onToggleGroup = { onAction(ListAction.OnToggleListGroupExpanded(it)) },
            onRequestEmptyTrashbin = { onAction(ListAction.OnShowEmptyTrashbinDialog(true)) }
        ) { icalEntry, section, index ->
            getNoteListItem(
                icalEntry = icalEntry,
                subtasks = state.subtasks[icalEntry.uid] ?: emptyList(),
                index = index,
                lastIndex = section.entries.lastIndex,
                modifier = if (section.dimmed) Modifier.alpha(0.33f) else Modifier
            )
        }

        item(span = StaggeredGridItemSpan.FullLine) {
            Spacer(modifier = Modifier.height(112.dp))
        }
    }

        Crossfade (state.isDisplayEmpty) {
            if(it)
                SplashScreen(
                    spectacledVariant = state.spectacledVariant,
                    text = stringResource(
                        if (state.icalEntries.isEmpty())
                            Res.string.no_entries_found_in_this_folder
                        else
                            Res.string.no_matching_entries_found
                    ),
                   reducedAlpha = true,
                    modifier = Modifier.fillMaxSize()
                )
        }

}



@Preview
@Composable
private fun ListScreen_Notes_empty_Preview() {

    AppTheme(spectacledVariant = SpectacledVariant.NOTES) {
        Scaffold(modifier = Modifier.fillMaxSize()) {
            ListScreenNotes(
                state = ListState(),
                dragAndDropList = emptyList(),
                onAction = {}
            )
        }
    }
}

