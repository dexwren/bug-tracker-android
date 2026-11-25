package com.example.bugtracker.data.local

import androidx.room.TypeConverter

/** Stores enums as their names so the column stays readable and reorder-safe. */
class Converters {
    @TypeConverter fun priorityToString(value: Priority): String = value.name
    @TypeConverter fun stringToPriority(value: String): Priority = Priority.valueOf(value)

    @TypeConverter fun statusToString(value: IssueStatus): String = value.name
    @TypeConverter fun stringToStatus(value: String): IssueStatus = IssueStatus.valueOf(value)

    @TypeConverter fun syncStateToString(value: SyncState): String = value.name
    @TypeConverter fun stringToSyncState(value: String): SyncState = SyncState.valueOf(value)
}
