package com.example

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsStore
import com.example.data.remote.NuvioJsRunner
import com.example.data.remote.RemoteProviderClient
import com.example.data.remote.TmdbClient
import com.example.data.remote.TrailerResolver
import com.example.data.repository.DownloadRepository
import com.example.data.repository.StreamRepository
import com.example.data.repository.WatchTrackerRepository
import com.example.player.PlayerController
import com.example.server.LocalProviderServerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(private val app: Application) {
    val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    val database: AppDatabase by lazy { AppDatabase.build(app) }
    val settingsStore: SettingsStore by lazy { SettingsStore(app) }
    val tmdbClient: TmdbClient by lazy { TmdbClient(httpClient) }
    val trailerResolver: TrailerResolver by lazy { TrailerResolver(httpClient) }
    val nuvioJsRunner: NuvioJsRunner by lazy { NuvioJsRunner(app, httpClient) }
    val remoteProviderClient: RemoteProviderClient by lazy { RemoteProviderClient(httpClient, nuvioJsRunner) }

    val streamRepository: StreamRepository by lazy {
        StreamRepository(
            remoteClient = remoteProviderClient,
            settingsStore = settingsStore,
            ensureLocalServerBaseUrl = {
                LocalProviderServerManager.startServerInProcess(app)
                LocalProviderServerManager.activeBaseUrl
            }
        )
    }

    val watchTrackerRepository: WatchTrackerRepository by lazy {
        WatchTrackerRepository(database)
    }

    val downloadRepository: DownloadRepository by lazy {
        DownloadRepository(app, database.downloadDao(), settingsStore, httpClient)
    }

    val playerController: PlayerController by lazy {
        PlayerController(app, httpClient, tmdbClient, streamRepository, watchTrackerRepository, settingsStore)
    }
}

class GlassStreamApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            LocalProviderServerManager.ensureStarted(this@GlassStreamApp)
            container.watchTrackerRepository.ensureDefaultProfiles()
        }
    }
}
