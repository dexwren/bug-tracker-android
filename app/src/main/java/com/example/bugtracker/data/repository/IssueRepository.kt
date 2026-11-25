package com.example.bugtracker.data.repository

import com.example.bugtracker.data.local.IssueDao
import com.example.bugtracker.data.local.IssueEntity
import com.example.bugtracker.data.local.IssueStatus
import com.example.bugtracker.data.local.Priority
import com.example.bugtracker.data.local.SyncState
import com.example.bugtracker.data.remote.IssueApi
import com.example.bugtracker.data.remote.IssueDto
import com.example.bugtracker.data.remote.NetworkResult
import com.example.bugtracker.data.remote.safeApiCall
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/** Outcome of one sync pass, read by SyncWorker. */
enum class SyncOutcome { SUCCESS, RETRY, FAILED }

/**
 * Offline-first repository: Room is the single source of truth. Every write lands
 * in Room first (so it works offline) and is flagged for the next sync pass.
 */
class IssueRepository(
    private val dao: IssueDao,
    private val api: IssueApi,
    private val requestSync: () -> Unit,
    private val clock: () -> Long = System::currentTimeMillis
) {
    fun observeIssues(): Flow<List<IssueEntity>> = dao.observeIssues()

    fun observeUnsyncedCount(): Flow<Int> = dao.observeUnsyncedCount()

    suspend fun getIssue(localId: String): IssueEntity? = dao.getById(localId)

    // ------------------------------------------------------------- CRUD
    suspend fun createIssue(title: String, description: String, priority: Priority): String {
        val now = clock()
        val issue = IssueEntity(
            localId = UUID.randomUUID().toString(),
            title = title.trim(), description = description.trim(),
            priority = priority, status = IssueStatus.OPEN,
            createdAt = now, updatedAt = now, syncState = SyncState.PENDING_CREATE
        )
        dao.insert(issue)
        requestSync()
        return issue.localId
    }

    suspend fun updateIssue(issue: IssueEntity) {
        // A ticket the server has never seen stays PENDING_CREATE.
        val state = if (issue.remoteId == null) SyncState.PENDING_CREATE else SyncState.PENDING_UPDATE
        dao.update(issue.copy(updatedAt = clock(), syncState = state))
        requestSync()
    }

    suspend fun deleteIssue(localId: String) {
        val issue = dao.getById(localId) ?: return
        if (issue.remoteId == null) dao.hardDelete(localId)   // never reached the server
        else { dao.markDeleted(localId, clock()); requestSync() }
    }

    // ------------------------------------------------------------- Sync
    /** Push local changes first, then pull server changes. */
    suspend fun sync(): SyncOutcome {
        val push = pushPendingChanges()
        if (push == SyncOutcome.RETRY) return SyncOutcome.RETRY
        val pull = pullRemoteChanges()
        return if (push == SyncOutcome.FAILED) SyncOutcome.FAILED else pull
    }

    private suspend fun pushPendingChanges(): SyncOutcome {
        var outcome = SyncOutcome.SUCCESS
        for (issue in dao.getPendingChanges()) {
            val result = when (issue.syncState) {
                SyncState.PENDING_CREATE -> safeApiCall { api.create(issue.localId, issue.toDto()) }
                SyncState.PENDING_UPDATE -> safeApiCall { api.update(issue.remoteId!!, issue.toDto()) }
                SyncState.PENDING_DELETE -> safeApiCall { api.delete(issue.remoteId!!) }
                SyncState.SYNCED -> continue
            }
            when (result) {
                is NetworkResult.Success -> {
                    if (issue.syncState == SyncState.PENDING_DELETE) dao.hardDelete(issue.localId)
                    else {
                        val body = result.data as? IssueDto
                        val remoteId = body?.id ?: issue.remoteId
                        if (remoteId != null) {
                            dao.markSynced(issue.localId, remoteId, body?.updatedAt ?: issue.updatedAt)
                        }
                    }
                }
                is NetworkResult.Transient -> {
                    dao.recordSyncFailure(issue.localId, result.reason)
                    return SyncOutcome.RETRY        // stop; WorkManager retries with backoff
                }
                is NetworkResult.Permanent -> {
                    dao.recordSyncFailure(issue.localId, result.reason)
                    outcome = SyncOutcome.FAILED    // keep the row, surface the error, continue
                }
            }
        }
        return outcome
    }

    private suspend fun pullRemoteChanges(): SyncOutcome {
        val since = dao.lastSyncedTimestamp() ?: 0L
        return when (val result = safeApiCall { api.getChangedSince(since) }) {
            is NetworkResult.Success -> {
                result.data.orEmpty().forEach { dto -> mergeRemote(dto) }
                SyncOutcome.SUCCESS
            }
            is NetworkResult.Transient -> SyncOutcome.RETRY
            is NetworkResult.Permanent -> SyncOutcome.FAILED
        }
    }

    /** Last-write-wins on updatedAt; unsent local edits are never overwritten. */
    private suspend fun mergeRemote(dto: IssueDto) {
        val remoteId = dto.id ?: return
        val local = dao.getByRemoteId(remoteId)
        if (dto.deleted) { dao.deleteIfNotPending(remoteId); return }
        if (local != null && local.syncState != SyncState.SYNCED && local.updatedAt >= dto.updatedAt) return
        dao.upsert(dto.toEntity(localId = local?.localId ?: UUID.randomUUID().toString()))
    }
}

private fun IssueEntity.toDto() = IssueDto(
    id = remoteId, title = title, description = description, priority = priority.name,
    status = status.name, createdAt = createdAt, updatedAt = updatedAt
)

private fun IssueDto.toEntity(localId: String) = IssueEntity(
    localId = localId, remoteId = id, title = title, description = description,
    priority = Priority.valueOf(priority), status = IssueStatus.valueOf(status),
    createdAt = createdAt, updatedAt = updatedAt, syncState = SyncState.SYNCED
)
