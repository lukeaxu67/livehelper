package com.example

import android.app.Application
import com.example.data.AppDatabase
import com.example.playback.AudioPlaybackController
import com.example.orchestrator.LiveSessionManager
import com.example.repository.LiveAssistantRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AutoLiveApplication : Application() {

    // Global scopes for long-running operations
    val applicationScope = CoroutineScope(SupervisorJob())

    val database by lazy { AppDatabase.getDatabase(this) }
    val repository by lazy { LiveAssistantRepository(database.appDao()) }
    val playbackController by lazy { AudioPlaybackController(this, applicationScope) }
    val sessionManager by lazy { LiveSessionManager(this, repository, playbackController, applicationScope) }

    override fun onCreate() {
        super.onCreate()
        instance = this

        // Pre-populate data if DB is empty
        applicationScope.launch {
            repository.checkAndPrepulateIfNeeded()
        }
    }

    companion object {
        lateinit var instance: AutoLiveApplication
            private set
    }
}
