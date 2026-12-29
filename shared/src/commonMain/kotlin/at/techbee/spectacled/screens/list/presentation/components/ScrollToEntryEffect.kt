package at.techbee.spectacled.screens.list.presentation.components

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

/** Scrolls a list screen to [ListState.scrollToUid], see [ListState.resolveReveal]. */
@Composable
fun ScrollToEntryEffect(
    state: ListState,
    dragAndDropList: List<IcalEntry>,
    lazyListState: LazyListState,
    onAction: (ListAction) -> Unit
) = ScrollToEntryEffect(
    state = state,
    dragAndDropList = dragAndDropList,
    isFullyVisible = { uid ->
        val layoutInfo = lazyListState.layoutInfo
        layoutInfo.visibleItemsInfo.any {
            it.key == uid
                    && it.offset >= layoutInfo.viewportStartOffset
                    && it.offset + it.size <= layoutInfo.viewportEndOffset
        }
    },
    scrollToIndex = { index, contextPx ->
        lazyListState.animateScrollToItem(index)
        if (index > 0) lazyListState.animateScrollBy(-contextPx)
    },
    onAction = onAction
)

/** Scrolls a list screen to [ListState.scrollToUid], see [ListState.resolveReveal]. */
@Composable
fun ScrollToEntryEffect(
    state: ListState,
    dragAndDropList: List<IcalEntry>,
    lazyStaggeredGridState: LazyStaggeredGridState,
    onAction: (ListAction) -> Unit
) = ScrollToEntryEffect(
    state = state,
    dragAndDropList = dragAndDropList,
    isFullyVisible = { uid ->
        val layoutInfo = lazyStaggeredGridState.layoutInfo
        layoutInfo.visibleItemsInfo.any {
            it.key == uid
                    && it.offset.y >= layoutInfo.viewportStartOffset
                    && it.offset.y + it.size.height <= layoutInfo.viewportEndOffset
        }
    },
    scrollToIndex = { index, contextPx ->
        lazyStaggeredGridState.animateScrollToItem(index)
        if (index > 0) lazyStaggeredGridState.animateScrollBy(-contextPx)
    },
    onAction = onAction
)

@Composable
private fun ScrollToEntryEffect(
    state: ListState,
    dragAndDropList: List<IcalEntry>,
    isFullyVisible: (uid: String) -> Boolean,
    scrollToIndex: suspend (index: Int, contextPx: Float) -> Unit,
    onAction: (ListAction) -> Unit
) {
    // The effect only restarts for a new uid, but has to see the list as it is when it runs.
    val currentState by rememberUpdatedState(state)
    val currentDragAndDropList by rememberUpdatedState(dragAndDropList)
    // Scrolled back after reaching the entry, so a sticky month header doesn't cover it and a bit
    // of what is above stays in view as context.
    val contextPx = with(LocalDensity.current) { 64.dp.toPx() }

    LaunchedEffect(state.scrollToUid) {
        val uid = state.scrollToUid ?: return@LaunchedEffect
        // Reset in finally: a user gesture cancels the animation, and a uid left set would keep the
        // next request for the same entry from restarting this effect.
        try {
            // The request comes with the new entries: let the list lay them out first, so the check
            // below sees where they actually are and doesn't scroll to an entry already in view.
            withFrameNanos { }
            withFrameNanos { }

            if (!isFullyVisible(uid)) {
                currentState.renderedIndexOf(uid, currentDragAndDropList)?.let { index ->
                    scrollToIndex(index, contextPx)
                }
            }
        } finally {
            onAction(ListAction.OnScrolledToEntry)
        }
    }
}
