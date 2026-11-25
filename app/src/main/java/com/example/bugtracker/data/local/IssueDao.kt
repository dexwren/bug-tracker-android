package com.example.bugtracker.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface IssueDao {

    // ---- Read (the UI only ever reads from here) ----
    @Query("SELECT * FROM issues WHERE sync_state != 'PENDING_DELETE' ORDER BY created_at DESC")
    fun observeIssues(): Flow<List<IssueEntity>>

    /** Drives the "N changes waiting to sync" banner. */
    @Query("SELECT COUNT(*) FROM issues WHERE sync_state != 'SYNCED'")
    fun observeUnsyncedCount(): Flow<Int>

    @Query("SELECT * FROM issues WHERE local_id = :localId")
    suspend fun getById(localId: String): IssueEntity?

    @Query("SELECT * FROM issues WHERE remote_id = :remoteId")
    suspend fun getByRemoteId(remoteId: Long): IssueEntity?

    @Query("SELECT * FROM issues WHERE sync_state != 'SYNCED' ORDER BY updated_at ASC")
    suspend fun getPendingChanges(): List<IssueEntity>

    @Query("SELECT MAX(updated_at) FROM issues WHERE sync_state = 'SYNCED'")
    suspend fun lastSyncedTimestamp(): Long?

    // ---- Create / Update ----
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(issue: IssueEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(issue: IssueEntity)

    @Update
    suspend fun update(issue: IssueEntity)

    // ---- Delete ----
    /** Soft delete: hide the row now, remove it after the server confirms. */
    @Query("UPDATE issues SET sync_state = 'PENDING_DELETE', updated_at = :now WHERE local_id = :localId")
    suspend fun markDeleted(localId: String, now: Long)

    @Query("DELETE FROM issues WHERE local_id = :localId")
    suspend fun hardDelete(localId: String)

    // ---- Sync bookkeeping ----
    /** serverUpdatedAt keeps the pull cursor on the server clock, not the device clock. */
    @Query("UPDATE issues SET remote_id = :remoteId, updated_at = :serverUpdatedAt, sync_state = 'SYNCED', sync_attempts = 0, last_sync_error = NULL WHERE local_id = :localId")
    suspend fun markSynced(localId: String, remoteId: Long, serverUpdatedAt: Long)

    @Query("UPDATE issues SET sync_attempts = sync_attempts + 1, last_sync_error = :error WHERE local_id = :localId")
    suspend fun recordSyncFailure(localId: String, error: String)

    @Transaction
    suspend fun deleteIfNotPending(remoteId: Long) {
        val row = getByRemoteId(remoteId) ?: return
        if (row.syncState == SyncState.SYNCED) hardDelete(row.localId)
    }
}
