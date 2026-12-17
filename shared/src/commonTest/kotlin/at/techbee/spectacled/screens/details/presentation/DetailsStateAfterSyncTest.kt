package at.techbee.spectacled.screens.details.presentation

import at.techbee.spectacled.screens.core.domain.IcalEntry
import at.techbee.spectacled.screens.core.domain.SyncState
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.entry_deleted
import spectacled.shared.generated.resources.entry_successfully_saved
import spectacled.shared.generated.resources.sync_conflict_detected
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DetailsStateAfterSyncTest {

    private val parent = IcalEntry.newTask().copy(id = 1L, calendarId = 7L, summary = "Parent", syncState = SyncState.LOCAL_MODIFIED)
    private val loadingState = DetailsState(icalEntry = parent, isLoading = true, snackbarText = "previous")

    @Test
    fun adoptedSync_replacesShownEntry() {
        val synced = parent.copy(syncState = SyncState.SYNCED, etag = "e1")

        val after = loadingState.afterSync(synced, adoptSyncedEntry = true, snackbarText = "saved")

        assertEquals(synced, after.icalEntry)
        assertFalse(after.isLoading)
        assertEquals("saved", after.snackbarText)
        assertFalse(after.navigateUp)
    }

    @Test
    fun adoptedSync_ofDeletedEntry_navigatesUp() {
        val synced = parent.copy(syncState = SyncState.REMOTE_DELETED_LOCAL_TRASHBIN)

        val after = loadingState.afterSync(synced, adoptSyncedEntry = true, snackbarText = "deleted")

        assertEquals(synced, after.icalEntry)
        assertTrue(after.navigateUp)
    }

    @Test
    fun subtaskSync_keepsParentAsShownEntry() {
        val subtask = IcalEntry.newTask().copy(
            id = 2L, calendarId = 7L, summary = "Subtask", parentUid = parent.uid,
            relType = "PARENT", syncState = SyncState.SYNCED
        )

        val after = loadingState.afterSync(subtask, adoptSyncedEntry = false, snackbarText = "saved")

        assertEquals(parent, after.icalEntry)
        assertFalse(after.isLoading)
        assertEquals("saved", after.snackbarText)
        assertFalse(after.navigateUp)
    }

    @Test
    fun subtaskSync_ofDeletedSubtask_doesNotCloseParent() {
        val subtask = IcalEntry.newTask().copy(id = 2L, calendarId = 7L, parentUid = parent.uid, syncState = SyncState.LOCAL_DELETED)

        val after = loadingState.afterSync(subtask, adoptSyncedEntry = false, snackbarText = "deleted")

        assertEquals(parent, after.icalEntry)
        assertFalse(after.navigateUp)
    }

    @Test
    fun noMessage_keepsCurrentSnackbar() {
        val synced = parent.copy(syncState = SyncState.USER_DECIDED_CLIENT_WINS)

        val after = loadingState.afterSync(synced, adoptSyncedEntry = true, snackbarText = null)

        assertEquals("previous", after.snackbarText)
        assertFalse(after.isLoading)
    }

    @Test
    fun syncResultMessage_perSyncState() {
        assertEquals(Res.string.entry_successfully_saved, SyncState.SYNCED.syncResultMessage())
        assertEquals(Res.string.entry_successfully_saved, SyncState.LOCAL_MODIFIED.syncResultMessage())
        assertEquals(Res.string.entry_deleted, SyncState.LOCAL_DELETED.syncResultMessage())
        assertEquals(Res.string.entry_deleted, SyncState.REMOTE_DELETED_LOCAL_TRASHBIN.syncResultMessage())
        assertEquals(Res.string.sync_conflict_detected, SyncState.CONFLICT_LOCAL_MODIFIED_SERVER_DELETED.syncResultMessage())
        assertNull(SyncState.USER_DECIDED_SERVER_WINS.syncResultMessage())
    }
}
