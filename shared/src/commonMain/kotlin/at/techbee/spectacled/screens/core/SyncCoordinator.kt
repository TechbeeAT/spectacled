package at.techbee.spectacled.screens.core

import at.techbee.spectacled.screens.core.data.CredentialStore
import at.techbee.spectacled.screens.core.data.Credentials
import at.techbee.spectacled.screens.core.alarm.AlarmCoordinator
import at.techbee.spectacled.screens.core.data.ics.IcsDateTime
import at.techbee.spectacled.screens.core.data.webdav.DefaultWebDavRemoteIcalEntryDataSource
import at.techbee.spectacled.screens.core.data.webdav.DeleteResourceResult
import at.techbee.spectacled.screens.core.data.webdav.GetResourceResult
import at.techbee.spectacled.screens.core.data.webdav.MultigetResourceHrefETagResult
import at.techbee.spectacled.screens.core.data.webdav.MultigetResourceResult
import at.techbee.spectacled.screens.core.data.webdav.MultigetSyncCollectionResult
import at.techbee.spectacled.screens.core.data.webdav.PutResourceResult
import at.techbee.spectacled.screens.core.data.webdav.WebDavRemoteIcalEntryDataSource
import at.techbee.spectacled.screens.core.domain.AttachmentSyncState
import at.techbee.spectacled.screens.core.domain.Calendar
import at.techbee.spectacled.screens.core.domain.CalendarSyncError
import at.techbee.spectacled.screens.core.domain.CalendarSyncStatus
import at.techbee.spectacled.screens.core.domain.CalendarSyncStatusType
import at.techbee.spectacled.screens.core.domain.IcalEntry
import at.techbee.spectacled.screens.core.domain.SyncState
import at.techbee.spectacled.screens.core.domain.repository.CalendarRepository
import at.techbee.spectacled.screens.core.domain.repository.IcalEntryRepository
import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.ServerResponseException
import io.ktor.http.Url
import io.ktor.http.isSuccess
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.ExperimentalTime


class SyncCoordinator(
    val calendarRepository: CalendarRepository,
    val icalEntryRepository: IcalEntryRepository,
    val fileManager: FileManager,
    private val remote: WebDavRemoteIcalEntryDataSource,
    private val credentials: Credentials?,
) {

    // Production entry point: builds the real server-backed data source from an HttpClient.
    // Every existing call site uses this 5-arg (client, credentials) form unchanged. Tests use
    // the primary constructor with a fake WebDavRemoteIcalEntryDataSource, so the sync/conflict
    // state machine can run without a server - or an HttpClient - at all.
    constructor(
        calendarRepository: CalendarRepository,
        icalEntryRepository: IcalEntryRepository,
        fileManager: FileManager,
        client: HttpClient,
        credentials: Credentials?,
    ) : this(
        calendarRepository,
        icalEntryRepository,
        fileManager,
        DefaultWebDavRemoteIcalEntryDataSource(client, fileManager),
        credentials,
    )

    companion object {

        // Guards against a background sync and a manual push/refresh racing on the same
        // calendar's syncToken and rows. One Mutex per calendarId; the outer lock only guards
        // creating that per-calendar Mutex, it isn't held during the sync itself.
        private val calendarSyncMutexesLock = Mutex()
        private val calendarSyncMutexes = mutableMapOf<Long, Mutex>()

        private suspend fun mutexFor(calendarId: Long): Mutex =
            calendarSyncMutexesLock.withLock {
                calendarSyncMutexes.getOrPut(calendarId) { Mutex() }
            }

        @OptIn(ExperimentalTime::class)
        suspend fun syncAllPrincipals(
            calendarRepository: CalendarRepository,
            icalEntryRepository: IcalEntryRepository,
            fileManager: FileManager,
            credentialStore: CredentialStore,
            client: HttpClient,
            alarmCoordinator: AlarmCoordinator
        ) = try {
            calendarRepository.getAllPrincipals().forEach { principal ->
                val credentials = credentialStore.load(principal.principalUrl)
                calendarRepository
                    .getCalendarsForPrincipalUrl(principal.principalUrl.toString())
                    .let { calendars ->
                        coroutineScope {
                            calendars.forEach { calendar ->
                                if (calendar.calendarSyncStatus?.type == CalendarSyncStatusType.DISABLED)
                                    return@forEach  // skip disabled calendars

                                launch {
                                    SyncCoordinator(
                                        calendarRepository,
                                        icalEntryRepository,
                                        fileManager,
                                        client,
                                        credentials
                                    ).syncCalendarWithSyncLock(calendar)
                                }
                            }
                        }
                    }
            }

            // empty trashbin for items older than 30 days
            val cutoffDate = IcsDateTime(Clock.System.now().minus(30.days), false, TimeZone.UTC)
            icalEntryRepository.deleteTrashed(cutoffDate)
        } finally {
            // The sync may have added, moved or removed alarms - also when it failed half way.
            alarmCoordinator.reconcile()
        }

        suspend fun syncSpecificCalendars(
            calendarIds: List<Long>,
            calendarRepository: CalendarRepository,
            icalEntryRepository: IcalEntryRepository,
            fileManager: FileManager,
            credentialStore: CredentialStore,
            client: HttpClient,
            alarmCoordinator: AlarmCoordinator
        ) = try {
            val calendars = calendarRepository.getCalendarsByIds(calendarIds)

            coroutineScope {
                calendars.forEach { calendar ->
                    launch {
                        val principal = calendarRepository.getPrincipalForCalendar(calendar.id)
                            ?: return@launch  // TODO: Maybe better enter sync-problem in DB
                        val credentials = credentialStore.load(principal.principalUrl)
                        SyncCoordinator(calendarRepository, icalEntryRepository, fileManager, client, credentials).syncCalendarWithSyncLock(calendar)
                    }
                }
            }
        } finally {
            alarmCoordinator.reconcile()
        }
    }


    suspend fun syncCalendarWithSyncLock(calendar: Calendar) {
        val mutex = mutexFor(calendar.id)
        if (!mutex.tryLock()) {
            Napier.d("Sync already in progress for calendar ${calendar.id}, skipping")
            return
        }
        try {
            sync(calendar)
        } finally {
            mutex.unlock()
        }
    }

    private suspend fun sync(calendar: Calendar) {

        try {
            calendarRepository.updateCalendarSyncStatus(
                CalendarSyncStatus(CalendarSyncStatusType.IN_PROGRESS).serialize(),
                calendar.syncToken,
                calendar.id
            )

            when (val syncCollectionResponse = remote.syncCollection(calendar, credentials)) {

                is MultigetSyncCollectionResult.Failed -> {
                    calendarRepository.updateCalendarSyncStatus(
                        CalendarSyncStatus(
                            CalendarSyncStatusType.FAILED,
                            syncCollectionResponse.error,
                            syncCollectionResponse.details
                        ).serialize(),
                        calendar.syncToken,
                        calendar.id
                    )
                    syncWithoutSyncToken(calendar)
                    return
                }

                MultigetSyncCollectionResult.NotAuthorized -> {
                    calendarRepository.updateCalendarSyncStatus(
                        CalendarSyncStatus(CalendarSyncStatusType.NOT_AUTHORIZED).serialize(),
                        calendar.syncToken,
                        calendar.id
                    )
                    return
                }

                MultigetSyncCollectionResult.NotFound -> {
                    calendarRepository.updateCalendarSyncStatus(
                        CalendarSyncStatus(CalendarSyncStatusType.NOT_FOUND).serialize(),
                        calendar.syncToken,
                        calendar.id
                    )
                    return
                }

                is MultigetSyncCollectionResult.Success -> {
                    applyServerchanges(
                        calendar,
                        syncCollectionResponse.hrefs.filter { it.value == null }.keys.toList(),
                        syncCollectionResponse.hrefs.mapNotNull { (url, eTag) -> eTag?.let { url to it } }.toMap()
                    )
                    pushLocalChanges(calendar)
                    calendarRepository.updateCalendarSyncStatus(
                        CalendarSyncStatus(CalendarSyncStatusType.SYNCED).serialize(),
                        syncCollectionResponse.syncToken,
                        calendar.id
                    )
                }
            }

        } catch (e: HttpRequestTimeoutException) { // Thrown when a request exceeds the configured timeout period.
            writeFinalSyncStatus(calendar, CalendarSyncStatus(CalendarSyncStatusType.FAILED, CalendarSyncError.CONNECTION_TIMED_OUT, e.stackTraceToString()))
        } catch (e: SocketTimeoutException) { // Standard Java/Kotlin IO exceptions often encountered during connectivity issues (e.g., airplane mode).
            writeFinalSyncStatus(calendar, CalendarSyncStatus(CalendarSyncStatusType.FAILED, CalendarSyncError.CONNECTION_TIMED_OUT, e.stackTraceToString()))
        } catch (e: ConnectTimeoutException) { // Standard Java/Kotlin IO exceptions often encountered during connectivity issues (e.g., airplane mode).
            writeFinalSyncStatus(calendar, CalendarSyncStatus(CalendarSyncStatusType.FAILED, CalendarSyncError.CONNECTION_TIMED_OUT, e.stackTraceToString()))
        } catch (e: ClientRequestException) {  // Thrown for 4xx status codes (Client errors like 404 Not Found or 401 Unauthorized).
            writeFinalSyncStatus(calendar, CalendarSyncStatus(CalendarSyncStatusType.FAILED, CalendarSyncError.REQUEST_ERROR, e.stackTraceToString()))
        } catch (e: ServerResponseException) {  // Thrown for 5xx status codes (Server errors).
            writeFinalSyncStatus(calendar, CalendarSyncStatus(CalendarSyncStatusType.FAILED, CalendarSyncError.SERVER_ERROR, e.stackTraceToString()))
        } catch (e: ResponseException) {   //The base class for all exceptions related to non-success HTTP responses.
            writeFinalSyncStatus(calendar, CalendarSyncStatus(CalendarSyncStatusType.FAILED, CalendarSyncError.CONNECTION_ERROR, e.stackTraceToString()))
        } catch (e: CancellationException) {
            if (currentCoroutineContext().isActive) {
                // Not a cancellation of this sync (e.g. a request timeout surfacing as CancellationException), treat as failure
                writeFinalSyncStatus(calendar, CalendarSyncStatus(CalendarSyncStatusType.FAILED, CalendarSyncError.UNKNOWN, e.stackTraceToString()))
            } else {
                // The sync was cancelled (WorkManager stopped the worker, the iOS background task expired, a sibling
                // calendar's sync failed, ...). Nothing went wrong with this calendar, so fall back to the status it had
                // before - but never back to IN_PROGRESS, which would keep the progress indicator spinning forever.
                // Rethrow, cancellation must not be swallowed.
                writeFinalSyncStatus(calendar, calendar.calendarSyncStatus?.takeIf { it.type != CalendarSyncStatusType.IN_PROGRESS })
                throw e
            }
        } catch (e: Exception) {
            writeFinalSyncStatus(calendar, CalendarSyncStatus(CalendarSyncStatusType.FAILED, CalendarSyncError.UNKNOWN, e.stackTraceToString()))
        } catch (e: Throwable) {    // Errors (e.g. NotImplementedError) aren't Exceptions, but must not leave the calendar IN_PROGRESS either
            writeFinalSyncStatus(calendar, CalendarSyncStatus(CalendarSyncStatusType.FAILED, CalendarSyncError.UNKNOWN, e.stackTraceToString()))
            throw e
        }
    }

    /**
     * Replaces the IN_PROGRESS status when a sync ends abnormally. Runs in [NonCancellable]: when the sync's coroutine
     * was cancelled, any further suspending call (like this DB write) would otherwise throw immediately, and the
     * calendar would stay IN_PROGRESS in the database.
     */
    private suspend fun writeFinalSyncStatus(calendar: Calendar, status: CalendarSyncStatus?) = withContext(NonCancellable) {
        calendarRepository.updateCalendarSyncStatus(status?.serialize(), calendar.syncToken, calendar.id)
    }

    private suspend fun syncWithoutSyncToken(calendar: Calendar) {
        when (val multigetResourceHrefsMultiplatformResult = remote.multigetResourceHrefs(calendar, credentials)) {

            is MultigetResourceHrefETagResult.Failed -> {
                calendarRepository.updateCalendarSyncStatus(
                    CalendarSyncStatus(
                        CalendarSyncStatusType.FAILED,
                        multigetResourceHrefsMultiplatformResult.error,
                        multigetResourceHrefsMultiplatformResult.details
                    ).serialize(),
                    calendar.syncToken,
                    calendar.id
                )
                return
            }

            MultigetResourceHrefETagResult.NotAuthorized -> {
                calendarRepository.updateCalendarSyncStatus(
                    CalendarSyncStatus(CalendarSyncStatusType.NOT_AUTHORIZED).serialize(),
                    calendar.syncToken,
                    calendar.id
                )
                return
            }

            MultigetResourceHrefETagResult.NotFound -> {
                calendarRepository.updateCalendarSyncStatus(
                    CalendarSyncStatus(CalendarSyncStatusType.NOT_FOUND).serialize(),
                    calendar.syncToken,
                    calendar.id
                )
                return
            }

            is MultigetResourceHrefETagResult.Success -> {
                applyServerchanges(calendar, multigetResourceHrefsMultiplatformResult.hrefs)
                pushLocalChanges(calendar)
                calendarRepository.updateCalendarSyncStatus(
                    CalendarSyncStatus(CalendarSyncStatusType.SYNCED).serialize(),
                    multigetResourceHrefsMultiplatformResult.syncToken,
                    calendar.id
                )
            }
        }
    }

    private suspend fun applyServerchanges(calendar: Calendar, allServerHrefs: Map<Url, String?>) {

        val deletedHrefs = icalEntryRepository.getDeletedDeltaHrefs(calendar.id, allServerHrefs.map { it.key })
        removeLocalByHrefs(deletedHrefs)

        allServerHrefs.forEach { serverHref ->
            upsertLocalByHrefs(calendar, serverHref.key, serverHref.value)
        }
    }

    private suspend fun applyServerchanges(calendar: Calendar, deleteHrefs: List<Url>, updateHrefs: Map<Url, String>) {

        removeLocalByHrefs(deleteHrefs)

        updateHrefs.forEach { serverHref ->
            upsertLocalByHrefs(calendar, serverHref.key, serverHref.value)
        }
    }

    private suspend fun upsertLocalByHrefs(calendar: Calendar, href: Url, eTag: String?) {

        var localIcalEntry = icalEntryRepository.getIcalEntryByHref(href)

        if (localIcalEntry?.href != null && localIcalEntry.etag == eTag)
            return    // no eTag change, we skip

        val serverIcalEntry = when (val fetchSingleResult = remote.fetchSingleEntry(calendar, href, credentials)) {
            is MultigetResourceResult.Failed -> return   // skip failed entries
            MultigetResourceResult.NotAuthorized -> return   // skip failed entries
            MultigetResourceResult.NotFound -> return   // skip failed entries
            is MultigetResourceResult.Success -> fetchSingleResult.icalEntries.firstOrNull() ?: return
        }

        if (localIcalEntry == null) {
            localIcalEntry = icalEntryRepository.getIcalEntryByUid(calendar.id, serverIcalEntry.uid)
        }

        if (localIcalEntry == null) {     // Local IcalEntry doesn't exist, we insert
            icalEntryRepository.insertOrUpdateIcalEntry(serverIcalEntry.copy(calendarId = calendar.id, syncState = SyncState.SYNCED))
        } else {    //Local IcalEntry exists, but eTag is different. It is unchanged locally, but was changed on the server.

            when (localIcalEntry.syncState) {
                SyncState.SYNCED, SyncState.USER_DECIDED_SERVER_WINS ->
                    icalEntryRepository.insertOrUpdateIcalEntry(
                        serverIcalEntry.copy(
                            id = localIcalEntry.id,
                            calendarId = calendar.id,
                            syncState = SyncState.SYNCED
                        )
                    )

                SyncState.LOCAL_MODIFIED ->
                    icalEntryRepository.insertOrUpdateIcalEntry(localIcalEntry.copy(syncState = SyncState.CONFLICT_LOCAL_MODIFIED_SERVER_MODIFIED))

                SyncState.LOCAL_DELETED, SyncState.REMOTE_DELETED_LOCAL_TRASHBIN ->
                    icalEntryRepository.insertOrUpdateIcalEntry(localIcalEntry.copy(syncState = SyncState.CONFLICT_LOCAL_DELETED_SERVER_MODIFIED))

                SyncState.USER_DECIDED_CLIENT_WINS ->
                    icalEntryRepository.insertOrUpdateIcalEntry(
                        localIcalEntry.copy(
                            syncState = SyncState.LOCAL_MODIFIED,
                            etag = serverIcalEntry.etag,
                            href = serverIcalEntry.href
                        )
                    )    // etag updated, push local changes after

                SyncState.CONFLICT_LOCAL_MODIFIED_SERVER_MODIFIED -> {}  // do nothing, user needs to decide
                SyncState.CONFLICT_LOCAL_DELETED_SERVER_MODIFIED -> {}  // do nothing, user needs to decide
                SyncState.CONFLICT_LOCAL_MODIFIED_SERVER_DELETED -> {}  // do nothing, user needs to decide
                SyncState.LOCAL_NEW -> {}  // unreachable, an untouched new entry is never written to the database
            }
        }
    }

    private suspend fun removeLocalByHrefs(hrefs: List<Url>) {

        val deletedIcalEntry = icalEntryRepository.getIcalEntriesByHrefs(hrefs)

        deletedIcalEntry.forEach { deletedIcalEntry ->

            when (deletedIcalEntry.syncState) {
                SyncState.LOCAL_DELETED, SyncState.SYNCED, SyncState.REMOTE_DELETED_LOCAL_TRASHBIN ->
                    icalEntryRepository.insertOrUpdateIcalEntry(
                        deletedIcalEntry.copy(
                            syncState = SyncState.REMOTE_DELETED_LOCAL_TRASHBIN,
                            lastModified = IcsDateTime.nowUtc()
                        )
                    )

                SyncState.CONFLICT_LOCAL_DELETED_SERVER_MODIFIED, SyncState.USER_DECIDED_SERVER_WINS ->
                    // conflict1, but now it's also deleted on the server, we can delete it now
                    // conflict2, user decided to keep remote changes (delete), we can delete it now
                    icalEntryRepository.insertOrUpdateIcalEntry(
                        deletedIcalEntry.copy(
                            syncState = SyncState.REMOTE_DELETED_LOCAL_TRASHBIN,
                            lastModified = IcsDateTime.nowUtc()
                        )
                    )

                SyncState.LOCAL_MODIFIED, SyncState.CONFLICT_LOCAL_MODIFIED_SERVER_DELETED, SyncState.CONFLICT_LOCAL_MODIFIED_SERVER_MODIFIED ->
                    icalEntryRepository.insertOrUpdateIcalEntry(
                        deletedIcalEntry.copy(
                            syncState = SyncState.CONFLICT_LOCAL_MODIFIED_SERVER_DELETED,
                            lastModified = IcsDateTime.nowUtc()
                        )
                    )

                SyncState.USER_DECIDED_CLIENT_WINS ->
                    icalEntryRepository.insertOrUpdateIcalEntry(
                        deletedIcalEntry.copy(
                            syncState = SyncState.LOCAL_MODIFIED,
                            href = null,
                            etag = null,
                            lastModified = IcsDateTime.nowUtc()
                        )
                    )  // treat like a new entry

                SyncState.LOCAL_NEW -> {}  // unreachable, an untouched new entry is never written to the database
            }
        }
    }

    private suspend fun pushLocalChanges(calendar: Calendar) {
        val dirtyIcalEntries = icalEntryRepository.getDirtyIcalEntriesByCalendar(calendar.id)
        dirtyIcalEntries.forEach { pushSingleLocalChange(it, calendar) }
    }

    private suspend fun pushSingleLocalChange(dirtyIcalEntry: IcalEntry, calendar: Calendar) {

        when (dirtyIcalEntry.syncState) {
            // synchronized entries shouldn't even be returned by the query, do nothing
            // the same goes for untouched new entries, which are never written to the database
            SyncState.SYNCED, SyncState.REMOTE_DELETED_LOCAL_TRASHBIN, SyncState.LOCAL_NEW -> Unit // do nothing

            SyncState.CONFLICT_LOCAL_MODIFIED_SERVER_DELETED, SyncState.CONFLICT_LOCAL_DELETED_SERVER_MODIFIED, SyncState.CONFLICT_LOCAL_MODIFIED_SERVER_MODIFIED -> Unit // do nothing, conflicts need to be resolved by user

            SyncState.LOCAL_MODIFIED -> {
                val entryToPush = pushAttachments(dirtyIcalEntry, calendar)    // TODO: store error?
                when (val insertOrUpdateIcalEntryResult = remote.putResource(calendar, entryToPush, credentials)) {
                    // Conflict was detected, we get the latest resource
                    PutResourceResult.Conflict -> {
                        val conflictingServerIcalEntryResult = remote.getResource(calendar, entryToPush, credentials)
                        when (conflictingServerIcalEntryResult) {

                            is GetResourceResult.Failed -> Unit   // failed will be kept for another retry TODO: Review if this is sufficient in future

                            // Resource wasn't found, deleted on server
                            GetResourceResult.NotFound -> icalEntryRepository.insertOrUpdateIcalEntry(entryToPush.copy(syncState = SyncState.CONFLICT_LOCAL_MODIFIED_SERVER_DELETED))

                            // A newer version exists
                            is GetResourceResult.Success -> icalEntryRepository.insertOrUpdateIcalEntry(entryToPush.copy(syncState = SyncState.CONFLICT_LOCAL_MODIFIED_SERVER_MODIFIED))
                        }
                    }

                    // Failed for some reason, retry
                    is PutResourceResult.Failed -> Unit   // leave for retry // TODO: Review in future, maybe store info why it failed

                    // The entry was deleted in the meantime, we also delete it locally
                    PutResourceResult.NotFound -> icalEntryRepository.insertOrUpdateIcalEntry(entryToPush.copy(syncState = SyncState.CONFLICT_LOCAL_MODIFIED_SERVER_DELETED))

                    // The locally modified entry was successfully pushed to the server, we just update the local entry as synced and store the new eTag
                    is PutResourceResult.Success -> icalEntryRepository.updateSyncMetadata(
                        etag = insertOrUpdateIcalEntryResult.icalEntry.etag,
                        href = insertOrUpdateIcalEntryResult.icalEntry.href,
                        syncState = SyncState.SYNCED,
                        id = dirtyIcalEntry.id
                    )
                }
            }

            // entry was locally modified, we put and see if there's a conflict
            SyncState.USER_DECIDED_CLIENT_WINS -> {
                val entryToPush = pushAttachments(dirtyIcalEntry, calendar)
                when (val insertOrUpdateIcalEntryResult = remote.putResource(calendar, entryToPush, credentials)) {
                    // Conflict was detected, we get the latest resource
                    PutResourceResult.Conflict -> {
                        when (val conflictingServerIcalEntryResult = remote.getResource(calendar, entryToPush, credentials)) {

                            // failed will be kept for another retry TODO: Review if this is sufficient in future
                            is GetResourceResult.Failed -> Unit   // Retry

                            // Resource wasn't found, deleted on server
                            GetResourceResult.NotFound -> {
                                val clientIcalEntry = entryToPush.copy(syncState = SyncState.LOCAL_MODIFIED, etag = null, href = null)
                                icalEntryRepository.insertOrUpdateIcalEntry(clientIcalEntry)
                                pushSingleLocalChange(clientIcalEntry, calendar)
                            }

                            // The new entry was fetched, we overwrite the local changes, server wins
                            is GetResourceResult.Success -> {
                                val clientIcalEntry =
                                    entryToPush.copy(
                                        syncState = SyncState.LOCAL_MODIFIED,
                                        etag = conflictingServerIcalEntryResult.icalEntry.etag
                                    )
                                icalEntryRepository.insertOrUpdateIcalEntry(clientIcalEntry)
                                pushSingleLocalChange(clientIcalEntry, calendar)
                            }
                        }
                    }

                    // Failed for some reason, retry
                    is PutResourceResult.Failed -> Unit   // leave for retry // TODO: Review in future, maybe store info why it failed

                    // The entry was deleted in the meantime, recreate it to push it again
                    PutResourceResult.NotFound -> {
                        val clientIcalEntry = entryToPush.copy(syncState = SyncState.LOCAL_MODIFIED, etag = null, href = null)
                        icalEntryRepository.insertOrUpdateIcalEntry(clientIcalEntry)
                        pushSingleLocalChange(clientIcalEntry, calendar)
                    }

                    // The locally modified entry was successfully pushed to the server, we just update the local entry as synced and store the new eTag
                    is PutResourceResult.Success ->
                        icalEntryRepository.updateSyncMetadata(
                            etag = insertOrUpdateIcalEntryResult.icalEntry.etag,
                            href = insertOrUpdateIcalEntryResult.icalEntry.href,
                            syncState = SyncState.SYNCED,
                            id = dirtyIcalEntry.id
                        )
                }
            }

            // entry was locally modified, we put and see if there's a conflict
            SyncState.USER_DECIDED_SERVER_WINS -> {
                when (val conflictingServerIcalEntryResult = remote.getResource(calendar, dirtyIcalEntry, credentials)) {

                    // failed will be kept for another retry TODO: Review if this is sufficient in future
                    is GetResourceResult.Failed -> Unit   // Retry

                    // Resource wasn't found, deleted on server, we delete as user decided to keep server version
                    GetResourceResult.NotFound -> icalEntryRepository.insertOrUpdateIcalEntry(dirtyIcalEntry.copy(syncState = SyncState.REMOTE_DELETED_LOCAL_TRASHBIN, lastModified = IcsDateTime.nowUtc()))

                    // The new entry was fetched, we overwrite the local changes, server wins
                    is GetResourceResult.Success -> {
                        icalEntryRepository.insertOrUpdateIcalEntry(
                            conflictingServerIcalEntryResult.icalEntry.copy(
                                id = dirtyIcalEntry.id,
                                calendarId = dirtyIcalEntry.calendarId,
                                syncState = SyncState.SYNCED
                            )
                        )
                    }
                }
            }

            SyncState.LOCAL_DELETED -> {
                val deleteResourceResult = remote.deleteResource(calendar, dirtyIcalEntry, credentials)
                when (deleteResourceResult) {

                    // The entry was already deleted or successfully deleted on the server. We delete it locally.
                    DeleteResourceResult.AlreadyDeleted, DeleteResourceResult.Success ->
                        icalEntryRepository.insertOrUpdateIcalEntry(dirtyIcalEntry.copy(syncState = SyncState.REMOTE_DELETED_LOCAL_TRASHBIN, lastModified = IcsDateTime.nowUtc()))

                    // There was a conflict, the resourcew as changed on the server, we discard the local delete and update the entry instead
                    // TODO: Review in future
                    DeleteResourceResult.Conflict -> {
                        val conflictingServerIcalEntryResult = remote.getResource(calendar, dirtyIcalEntry, credentials)
                        when (conflictingServerIcalEntryResult) {

                            // failed will be kept for another retry TODO: Review if this is sufficient in future
                            is GetResourceResult.Failed -> Unit   // Retry

                            // Resource wasn't found, we delete the local copy, this should have been Success though
                            GetResourceResult.NotFound -> icalEntryRepository.insertOrUpdateIcalEntry(dirtyIcalEntry.copy(syncState = SyncState.REMOTE_DELETED_LOCAL_TRASHBIN, lastModified = IcsDateTime.nowUtc()))

                            // The new entry was fetched
                            is GetResourceResult.Success -> {
                                // server returns updated entry
                                icalEntryRepository.insertOrUpdateIcalEntry(dirtyIcalEntry.copy(syncState = SyncState.CONFLICT_LOCAL_DELETED_SERVER_MODIFIED))
                            }
                        }
                    }

                    is DeleteResourceResult.Failed -> Unit   // Retry another time. TODO: Consider storing information why the delete failed
                }
            }
        }
    }

    private suspend fun pushAttachments(icalEntry: IcalEntry, calendar: Calendar): IcalEntry {
        val updatedAttachments = icalEntry.attachments.map { attachment ->
            val isRetryEligible = attachment.syncState == AttachmentSyncState.LOCAL_MODIFIED
                    || attachment.syncState == AttachmentSyncState.FAILED
            if (!attachment.isInline && isRetryEligible && attachment.localPath != null) {
                val fileName = "${attachment.uid}_${attachment.fileName ?: "file"}"
                val uploadBaseUrl = calendar.attachmentCollectionUrl ?: calendar.url
                val safeTargetUrl = Url(uploadBaseUrl.toString().trimEnd('/') + "/" + fileName)

                val bytes = fileManager.readAttachment(attachment.localPath)

                val uploadResult = remote.uploadFile(safeTargetUrl, bytes, attachment.mimeType, credentials)
                if (uploadResult.isSuccess()) {
                    val syncedAttachment = attachment.copy(
                        remoteUrl = safeTargetUrl.toString(),
                        syncState = AttachmentSyncState.SYNCED,
                        syncErrorMessage = null
                    )
                    icalEntryRepository.insertOrUpdateAttachment(syncedAttachment)
                    syncedAttachment
                } else {
                    val failedAttachment = attachment.copy(
                        syncState = AttachmentSyncState.FAILED,
                        syncErrorMessage = "Uploading attachment failed: ${uploadResult.description} (${uploadResult.value})"
                    )
                    icalEntryRepository.insertOrUpdateAttachment(failedAttachment)
                    failedAttachment
                }
            } else {
                attachment
            }
        }
        return icalEntry.copy(attachments = updatedAttachments)
    }
}
