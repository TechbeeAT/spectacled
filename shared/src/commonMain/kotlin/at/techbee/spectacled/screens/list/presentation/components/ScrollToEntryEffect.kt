package at.techbee.spectacled.screens.list.presentation.components

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import at.techbee.spectacled.screens.core.domain.IcalEntry
import at.techbee.spectacled.screens.list.presentation.ListAction
import at.techbee.spectacled.screens.list.presentation.ListState

/** Scrolls the list to [ListState.scrollToUid] unless that entry is already on screen. */
@Composable
fun ScrollToEntryEffect(state: ListState, dragAndDropList: List<IcalEntry>, lazyListState: LazyListState, onAction: (ListAction) -> Unit) =
    ScrollToEntryEffect(
        state, dragAndDropList, lazyListState, onAction,
        isOnScreen = { uid -> lazyListState.layoutInfo.visibleItemsInfo.any { it.key == uid } },
        scrollToItem = { lazyListState.animateScrollToItem(it) }
    )

/** Scrolls the grid to [ListState.scrollToUid] unless that entry is already on screen. */
@Composable
fun ScrollToEntryEffect(state: ListState, dragAndDropList: List<IcalEntry>, lazyStaggeredGridState: LazyStaggeredGridState, onAction: (ListAction) -> Unit) =
    ScrollToEntryEffect(
        state, dragAndDropList, lazyStaggeredGridState, onAction,
        // The notes drag-and-drop list keys its items differently, see ListScreenNotes.
        isOnScreen = { uid -> lazyStaggeredGridState.layoutInfo.visibleItemsInfo.any { it.key == uid || it.key == "draganddrop_$uid" } },
        scrollToItem = { lazyStaggeredGridState.animateScrollToItem(it) }
    )

@Composable
private fun ScrollToEntryEffect(
    state: ListState,
    dragAndDropList: List<IcalEntry>,
    scrollableState: ScrollableState,
    onAction: (ListAction) -> Unit,
    isOnScreen: (uid: String) -> Boolean,
    scrollToItem: suspend (index: Int) -> Unit
) {
    // The effect only restarts for a new uid, but has to see the list as it is when it runs.
    val currentState by rememberUpdatedState(state)
    val currentDragAndDropList by rememberUpdatedState(dragAndDropList)
    // Scrolled back after reaching the entry, so a sticky month header doesn't cover it.
    val headerPx = with(LocalDensity.current) { 64.dp.toPx() }

    LaunchedEffect(state.scrollToUid) {
        val uid = state.scrollToUid ?: return@LaunchedEffect
        // Reset in finally: a user gesture cancels the animation, and a uid left set would keep the
        // next request for the same entry from restarting this effect.
        try {
            // The uid comes with the new entries: let the list lay them out before checking whether
            // the entry is on screen already.
            withFrameNanos { }
            withFrameNanos { }
            if (isOnScreen(uid))
                return@LaunchedEffect

            val index = currentState.renderedIndexOf(uid, currentDragAndDropList) ?: return@LaunchedEffect
            scrollToItem(index)
            if (index > 0)
                scrollableState.animateScrollBy(-headerPx)
        } finally {
            onAction(ListAction.OnScrolledToEntry)
        }
    }
}
