package com.example.bugtracker

import android.app.Application
import android.content.Context
import com.example.bugtracker.data.local.AppDatabase
import com.example.bugtracker.data.remote.NetworkModule
import com.example.bugtracker.data.repository.IssueRepository
import com.example.bugtracker.sync.SyncScheduler

/** Minimal manual DI so Activities, ViewModels and the Worker share one repository. */
object ServiceLocator {
    @Volatile private var repository: IssueRepository? = null

    fun repository(context: Context): IssueRepository =
        repository ?: synchronized(this) {
            val app = context.applicationContext
            repository ?: IssueRepository(
                dao = AppDatabase.get(app).issueDao(),
                api = NetworkModule.issueApi,
                requestSync = { SyncScheduler.requestSync(app) }
            ).also { repository = it }
        }
}

class BugTrackerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SyncScheduler.schedulePeriodic(this)
        SyncScheduler.requestSync(this)   // flush anything left over from a previous session
    }
}
