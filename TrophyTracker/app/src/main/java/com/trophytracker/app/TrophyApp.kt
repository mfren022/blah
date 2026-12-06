package com.trophytracker.app

import android.app.Application
import android.content.Context
import com.trophytracker.app.data.LocalStore
import com.trophytracker.app.data.Settings
import com.trophytracker.app.data.TrophyRepository
import com.trophytracker.app.data.auth.KeystoreTokenStorage
import com.trophytracker.app.data.auth.SessionManager
import com.trophytracker.app.data.psn.PsnApi
import com.trophytracker.app.data.psn.PsnAuth
import com.trophytracker.app.widget.TrophyWidgetProvider
import com.trophytracker.app.work.SyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/** Wires the app's long-lived objects together. */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    val settings = Settings(appContext)
    val auth = PsnAuth(http)
    val session = SessionManager(auth, KeystoreTokenStorage(appContext))
    val api = PsnApi(http, session)
    val repository = TrophyRepository(api, LocalStore(File(appContext.filesDir, "data")), pinnedGame = { settings.pinnedGame.value })
}

class TrophyApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        val repo = container.repository
        container.scope.launch {
            repo.loadCache()
            // Keep the home-screen widget in step with whatever the app last loaded.
            repo.snapshot.drop(1).distinctUntilChanged().collect { TrophyWidgetProvider.updateAll(this@TrophyApp, it) }
        }
        container.scope.launch {
            combine(container.session.signedIn, container.settings.backgroundSync) { signedIn, enabled -> signedIn && enabled }
                .distinctUntilChanged()
                .collect { enabled -> if (enabled) SyncWorker.schedule(this@TrophyApp) else SyncWorker.cancel(this@TrophyApp) }
        }
    }
}

val Context.container: AppContainer get() = (applicationContext as TrophyApp).container
