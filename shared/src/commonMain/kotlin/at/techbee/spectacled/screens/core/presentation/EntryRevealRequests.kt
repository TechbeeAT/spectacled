package at.techbee.spectacled.screens.core.presentation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Entries the user just created (in the details screen or through the AI) that the list should
 * scroll to and highlight.
 *
 * The list cannot tell such entries apart from ones a sync wrote, as both reach it through the same
 * database flow. So the code that creates an entry on the user's behalf asks for it here explicitly,
 * and sync never does: entries added or changed by a sync never move the list.
 */
data class EntryRevealRequest(
    val calendarId: Long,
    /** The created entries, subtasks included. The list resolves them to the entries it renders. */
    val uids: List<String>
)

/** App-wide holder for the latest [EntryRevealRequest], shared by the details and the list screen. */
class EntryRevealRequests {

    private val _pending = MutableStateFlow<EntryRevealRequest?>(null)
    val pending: StateFlow<EntryRevealRequest?> = _pending.asStateFlow()

    /** Replaces any older request: only the entries created last are worth showing. */
    fun request(calendarId: Long, uids: List<String>) {
        if (uids.isNotEmpty())
            _pending.value = EntryRevealRequest(calendarId, uids)
    }

    /**
     * Clears [request] unless a newer one replaced it in the meantime.
     * @return true for the one caller that actually cleared it
     */
    fun consume(request: EntryRevealRequest): Boolean =
        _pending.compareAndSet(request, null)
}
