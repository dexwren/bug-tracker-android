package com.example.bugtracker.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class Priority { LOW, MEDIUM, HIGH, CRITICAL }

enum class IssueStatus { OPEN, IN_PROGRESS, RESOLVED, CLOSED }

/** Where a row stands relative to the server. */
enum class SyncState { SYNCED, PENDING_CREATE, PENDING_UPDATE, PENDING_DELETE }

/**
 * One issue ticket. The primary key is a client-generated UUID so a ticket can be
 * created offline; remoteId is filled in once the server has accepted it.
 */
@Entity(
    tableName = "issues",
    indices = [Index(value = ["remote_id"], unique = true), Index(value = ["sync_state"])]
)
data class IssueEntity(
    @PrimaryKey @ColumnInfo(name = "local_id") val localId: String,
    @ColumnInfo(name = "remote_id") val remoteId: Long? = null,
    val title: String,
    val description: String,
    val priority: Priority,
    val status: IssueStatus,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "sync_state") val syncState: SyncState,
    @ColumnInfo(name = "sync_attempts") val syncAttempts: Int = 0,
    @ColumnInfo(name = "last_sync_error") val lastSyncError: String? = null
)
