package at.techbee.spectacled.screens.core.presentation

import kotlinx.coroutines.flow.MutableStateFlow

/** Entries the user just created, that the list of [calendarId] should scroll to. */
data class ScrollToEntryRequest(val calendarId: Long, val uids: List<String>)

/**
 * Holds the latest [ScrollToEntryRequest], shared by the details and the list screen.
 *
 * The list cannot tell entries the user created from ones a sync wrote, as both reach it through the
 * same database flow. So the code that creates entries for the user (details screen, AI) asks for the
 * scroll here, and sync never does: entries a sync adds or changes never move the list.
 */
class ScrollToEntryRequests {
    val pending = MutableStateFlow<ScrollToEntryRequest?>(null)

    /** Clears [request] unless a newer one replaced it; true for the one caller that cleared it. */
    fun consume(request: ScrollToEntryRequest): Boolean = pending.compareAndSet(request, null)
}
