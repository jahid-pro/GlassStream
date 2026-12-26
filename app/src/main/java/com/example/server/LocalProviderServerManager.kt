package com.example.server

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit

data class LocalServerStatus(
    val running: Boolean = false,
    val baseUrl: String = LocalProviderServerManager.DEFAULT_BASE_URL,
    val port: Int = LocalProviderServerManager.DEFAULT_PORT,
    val providerCount: Int = 0,
    val enabledCount: Int = 0,
    val repoVersion: String = "",
    val lastStartedAt: Long = 0L,
    val lastError: String? = null,
    val isSyncing: Boolean = false
)

object LocalProviderServerManager {
    private const val TAG = "LocalProviderServerMgr"
    const val DEFAULT_HOST = "127.0.0.1"
    const val DEFAULT_PORT = 17890
    const val PORT_FALLBACK_COUNT = 12
    const val DEFAULT_BASE_URL = "http://$DEFAULT_HOST:$DEFAULT_PORT"
    private const val ASSETS_ROOT = "cb-providers"
    private const val ASSETS_PROVIDERS_DIR = "$ASSETS_ROOT/providers"
    private const val STORAGE_DIR_NAME = "cb-providers"
    private const val NUVIO_ASSETS_ROOT = "nuvio-providers"
    private const val NUVIO_ASSETS_PROVIDERS_DIR = "$NUVIO_ASSETS_ROOT/providers"
    private const val NUVIO_STORAGE_DIR_NAME = "nuvio-providers"
    private val EXTRA_NAMESPACES = listOf(
        ProviderNamespaceSpec(
            routePrefix = "aio",
            assetsRoot = "all-in-one-nuvio",
            storageDirName = "all-in-one-nuvio"
        ),
        ProviderNamespaceSpec(
            routePrefix = "michat",
            assetsRoot = "michat88-nuvio",
            storageDirName = "michat88-nuvio"
        ),
        ProviderNamespaceSpec(
            routePrefix = "streamline",
            assetsRoot = "streamline-providers",
            storageDirName = "streamline-providers"
        ),
        ProviderNamespaceSpec(
            routePrefix = "valora",
            assetsRoot = "valorafilm-providers",
            storageDirName = "valorafilm-providers"
        ),
        ProviderNamespaceSpec(
            routePrefix = "dflix",
            assetsRoot = "dflix-nuvio",
            storageDirName = "dflix-nuvio"
        )
    )
    private const val BUNDLE_VERSION_FILE = ".bundle_version"
    private const val BOOTSTRAP_BASE_URL = "https://raw.githubusercontent.com/SA7ANI/cb-providers/main/"
    private const val BOOTSTRAP_MANIFEST_URL = "${BOOTSTRAP_BASE_URL}manifest.json"
    private val safeJsFileNameRegex = Regex("^[A-Za-z0-9._-]+\\.js$")

    private val lock = Any()
    private var server: LocalProviderServer? = null

    private val _status = MutableStateFlow(LocalServerStatus())
    val status: StateFlow<LocalServerStatus> = _status.asStateFlow()

    val activeBaseUrl: String
        get() = _status.value.baseUrl.ifBlank { DEFAULT_BASE_URL }

    fun getStorageDir(context: Context): File {
        return File(context.applicationContext.filesDir, STORAGE_DIR_NAME)
    }

    fun getNuvioStorageDir(context: Context): File {
        return File(context.applicationContext.filesDir, NUVIO_STORAGE_DIR_NAME)
    }

    /**
     * Additive sync for secondary yoruix/nuvio-providers assets into an isolated directory
     * (filesDir/nuvio-providers/) so cb-providers remains completely untouched.
     */
    fun syncBundledNuvioProviders(context: Context): Int = synchronized(lock) {
        val appContext = context.applicationContext
        val assetManager = appContext.assets
        val storageDir = getNuvioStorageDir(appContext)
        val providersOutDir = File(storageDir, "providers")
        val manifestOutFile = File(storageDir, "manifest.json")
        val markerFile = File(storageDir, BUNDLE_VERSION_FILE)

        val manifestBytes = runCatching {
            assetManager.open("$NUVIO_ASSETS_ROOT/manifest.json").use { it.readBytes() }
        }.getOrElse {
            return@synchronized countInstalledJs(providersOutDir)
        }

        val assetJsFiles = runCatching {
            assetManager.list(NUVIO_ASSETS_PROVIDERS_DIR)
                ?.filter { it.endsWith(".js", ignoreCase = true) }
                ?.sorted()
                .orEmpty()
        }.getOrDefault(emptyList())

        val bundleMarker = computeBundleMarker(manifestBytes, assetJsFiles)
        val currentMarker = runCatching {
            if (markerFile.isFile) markerFile.readText(Charsets.UTF_8).trim() else ""
        }.getOrDefault("")

        val allPresentOnDisk = manifestOutFile.isFile &&
            providersOutDir.isDirectory &&
            assetJsFiles.all { File(providersOutDir, it).isFile }

        if (currentMarker == bundleMarker && allPresentOnDisk) {
            return@synchronized countInstalledJs(providersOutDir)
        }

        if (!providersOutDir.exists()) {
            providersOutDir.mkdirs()
        }

        writeFileAtomically(manifestOutFile, manifestBytes)

        var copiedCount = 0
        for (fileName in assetJsFiles) {
            runCatching {
                val bytes = assetManager.open("$NUVIO_ASSETS_PROVIDERS_DIR/$fileName").use { it.readBytes() }
                writeFileAtomically(File(providersOutDir, fileName), bytes)
                copiedCount++
            }.onFailure { err ->
                Log.w(TAG, "Failed to sync nuvio provider $fileName: ${err.message}")
            }
        }

        runCatching {
            writeFileAtomically(markerFile, bundleMarker.toByteArray(Charsets.UTF_8))
        }

        Log.i(TAG, "Synced $copiedCount bundled Nuvio providers (marker=$bundleMarker)")
        countInstalledJs(providersOutDir)
    }

    /**
     * Additive sync for isolated supplemental provider repositories (e.g. aio, michat, streamline,
     * valora, dflix) into separate filesDir/<storageDirName>/ folders with independent markers.
     */
    private fun syncBundledNamespace(context: Context, spec: ProviderNamespaceSpec): Int = synchronized(lock) {
        val appContext = context.applicationContext
        val assetManager = appContext.assets
        val storageDir = File(appContext.filesDir, spec.storageDirName)
        val providersOutDir = File(storageDir, "providers")
        val manifestOutFile = File(storageDir, "manifest.json")
        val markerFile = File(storageDir, BUNDLE_VERSION_FILE)
        val assetsProvidersDir = "${spec.assetsRoot}/providers"

        val manifestBytes = runCatching {
            assetManager.open("${spec.assetsRoot}/manifest.json").use { it.readBytes() }
        }.getOrElse {
            return@synchronized countInstalledJs(providersOutDir)
        }

        val assetJsFiles = runCatching {
            assetManager.list(assetsProvidersDir)
                ?.filter { it.endsWith(".js", ignoreCase = true) }
                ?.sorted()
                .orEmpty()
        }.getOrDefault(emptyList())

        val bundleMarker = computeBundleMarker(manifestBytes, assetJsFiles)
        val currentMarker = runCatching {
            if (markerFile.isFile) markerFile.readText(Charsets.UTF_8).trim() else ""
        }.getOrDefault("")

        val allPresentOnDisk = manifestOutFile.isFile &&
            (assetJsFiles.isEmpty() || (providersOutDir.isDirectory && assetJsFiles.all { File(providersOutDir, it).isFile }))

        if (currentMarker == bundleMarker && allPresentOnDisk) {
            return@synchronized countInstalledJs(providersOutDir)
        }

        if (!providersOutDir.exists()) {
            providersOutDir.mkdirs()
        }

        writeFileAtomically(manifestOutFile, manifestBytes)

        var copiedCount = 0
        for (fileName in assetJsFiles) {
            runCatching {
                val bytes = assetManager.open("$assetsProvidersDir/$fileName").use { it.readBytes() }
                writeFileAtomically(File(providersOutDir, fileName), bytes)
                copiedCount++
            }.onFailure { err ->
                Log.w(TAG, "Failed to sync ${spec.routePrefix} provider $fileName: ${err.message}")
            }
        }

        runCatching {
            writeFileAtomically(markerFile, bundleMarker.toByteArray(Charsets.UTF_8))
        }

        Log.i(TAG, "Synced $copiedCount bundled ${spec.routePrefix} providers (marker=$bundleMarker)")
        countInstalledJs(providersOutDir)
    }

    /**
     * Copies assets/cb-providers/manifest.json and all bundled provider JS files
     * into persistent internal storage (filesDir/cb-providers/) on first launch, when missing,
     * or when the bundle version marker differs.
     */
    fun syncBundledProviders(context: Context): Int = synchronized(lock) {
        val appContext = context.applicationContext
        val assetManager = appContext.assets
        val storageDir = getStorageDir(appContext)
        val providersOutDir = File(storageDir, "providers")
        val manifestOutFile = File(storageDir, "manifest.json")
        val markerFile = File(storageDir, BUNDLE_VERSION_FILE)

        val manifestBytes = runCatching {
            assetManager.open("$ASSETS_ROOT/manifest.json").use { it.readBytes() }
        }.getOrElse { err ->
            Log.e(TAG, "Failed to read bundled manifest.json: ${err.message}")
            return@synchronized countInstalledJs(providersOutDir)
        }

        val assetJsFiles = runCatching {
            assetManager.list(ASSETS_PROVIDERS_DIR)
                ?.filter { it.endsWith(".js", ignoreCase = true) }
                ?.sorted()
                .orEmpty()
        }.getOrDefault(emptyList())

        val bundleMarker = computeBundleMarker(manifestBytes, assetJsFiles)
        val currentMarker = runCatching {
            if (markerFile.isFile) markerFile.readText(Charsets.UTF_8).trim() else ""
        }.getOrDefault("")

        val allPresentOnDisk = manifestOutFile.isFile &&
            providersOutDir.isDirectory &&
            assetJsFiles.all { File(providersOutDir, it).isFile }

        if (currentMarker == bundleMarker && allPresentOnDisk) {
            return@synchronized countInstalledJs(providersOutDir)
        }

        if (!providersOutDir.exists()) {
            providersOutDir.mkdirs()
        }

        writeFileAtomically(manifestOutFile, manifestBytes)

        var copiedCount = 0
        for (fileName in assetJsFiles) {
            runCatching {
                val bytes = assetManager.open("$ASSETS_PROVIDERS_DIR/$fileName").use { it.readBytes() }
                writeFileAtomically(File(providersOutDir, fileName), bytes)
                copiedCount++
            }.onFailure { err ->
                Log.w(TAG, "Failed to sync provider $fileName: ${err.message}")
            }
        }

        runCatching {
            writeFileAtomically(markerFile, bundleMarker.toByteArray(Charsets.UTF_8))
        }

        Log.i(TAG, "Synced $copiedCount bundled CB providers (marker=$bundleMarker)")
        countInstalledJs(providersOutDir)
    }

    fun syncProviders(context: Context, forceRefresh: Boolean = false): Int {
        return syncProvidersFromDeviceOrBootstrap(context, forceRefresh)
    }

    /**
     * Ensures providers exist on internal storage: copies bundled assets first when available,
     * and downloads from the CB Providers GitHub repository in parallel when assets are missing
     * or when forceRefresh is requested by the user.
     */
    fun syncProvidersFromDeviceOrBootstrap(context: Context, forceRefresh: Boolean = false): Int {
        val appContext = context.applicationContext
        val storageDir = getStorageDir(appContext)
        val providersOutDir = File(storageDir, "providers")
        val manifestOutFile = File(storageDir, "manifest.json")
        val markerFile = File(storageDir, BUNDLE_VERSION_FILE)

        val bundledCount = if (!forceRefresh) syncBundledProviders(appContext) else countInstalledJs(providersOutDir)
        if (!forceRefresh && bundledCount > 0 && manifestOutFile.isFile) {
            return bundledCount
        }

        _status.value = _status.value.copy(isSyncing = true, lastError = null)
        return try {
            val manifestBytes = downloadBytes(BOOTSTRAP_MANIFEST_URL, timeoutMs = 10_000)
                ?: throw IllegalStateException("Failed to download manifest.json")
            val manifestJson = JSONObject(String(manifestBytes, Charsets.UTF_8))
            val arr = manifestJson.optJSONArray("providers")
                ?: throw IllegalStateException("Invalid manifest format: missing providers array")

            val fileTargets = mutableListOf<Pair<String, String>>()
            for (i in 0 until arr.length()) {
                val entry = arr.optJSONObject(i) ?: continue
                val rawPath = entry.optString("filename").trim().trimStart('/')
                if (rawPath.isBlank()) continue
                val baseName = rawPath.substringAfterLast('/')
                if (!safeJsFileNameRegex.matches(baseName)) continue
                val remoteRel = if (rawPath.contains('/')) rawPath else "providers/$baseName"
                fileTargets += baseName to "$BOOTSTRAP_BASE_URL$remoteRel"
            }

            if (fileTargets.isEmpty()) {
                throw IllegalStateException("Manifest returned no valid provider scripts")
            }

            if (!providersOutDir.exists()) {
                providersOutDir.mkdirs()
            }

            val executor = Executors.newFixedThreadPool(6)
            val downloaded = mutableListOf<Pair<String, ByteArray>>()
            try {
                val futures: List<Future<Pair<String, ByteArray>?>> = fileTargets.map { (fileName, url) ->
                    executor.submit<Pair<String, ByteArray>?> {
                        val bytes = downloadBytes(url, timeoutMs = 12_000)
                        if (bytes != null && bytes.isNotEmpty()) fileName to bytes else null
                    }
                }
                for (future in futures) {
                    runCatching { future.get(15, TimeUnit.SECONDS) }.getOrNull()?.let { downloaded += it }
                }
            } finally {
                executor.shutdownNow()
            }

            if (downloaded.isEmpty()) {
                throw IllegalStateException("Could not download any provider scripts")
            }

            synchronized(lock) {
                writeFileAtomically(manifestOutFile, manifestBytes)
                for ((fileName, bytes) in downloaded) {
                    writeFileAtomically(File(providersOutDir, fileName), bytes)
                }
                val marker = computeBundleMarker(manifestBytes, downloaded.map { it.first }.sorted())
                writeFileAtomically(markerFile, marker.toByteArray(Charsets.UTF_8))
            }

            val installedCount = countInstalledJs(providersOutDir)
            val meta = readRepoMeta(storageDir, installedCount)
            _status.value = _status.value.copy(
                providerCount = meta.providerCount,
                enabledCount = meta.enabledCount,
                repoVersion = meta.version,
                isSyncing = false,
                lastError = null
            )
            Log.i(TAG, "Bootstrap synced ${downloaded.size}/${fileTargets.size} CB providers (v${meta.version})")
            installedCount
        } catch (e: Exception) {
            Log.w(TAG, "Provider sync failed: ${e.message}")
            val fallbackCount = if (countInstalledJs(providersOutDir) == 0) {
                syncBundledProviders(appContext)
            } else {
                countInstalledJs(providersOutDir)
            }
            val meta = readRepoMeta(storageDir, fallbackCount)
            _status.value = _status.value.copy(
                providerCount = meta.providerCount,
                enabledCount = meta.enabledCount,
                repoVersion = meta.version,
                isSyncing = false,
                lastError = e.message ?: "Provider sync failed"
            )
            fallbackCount
        }
    }

    private fun downloadBytes(urlStr: String, timeoutMs: Int): ByteArray? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                useCaches = false
                setRequestProperty("User-Agent", "GlassStream-Android/1.0")
            }
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.use { it.readBytes() }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    fun startServerInProcess(context: Context): Boolean = synchronized(lock) {
        val appContext = context.applicationContext
        val syncedCount = syncProvidersFromDeviceOrBootstrap(appContext, forceRefresh = false)
        runCatching { syncBundledNuvioProviders(appContext) }
        val extraNamespaceDirs = linkedMapOf<String, File>()
        for (spec in EXTRA_NAMESPACES) {
            runCatching { syncBundledNamespace(appContext, spec) }
            extraNamespaceDirs[spec.routePrefix] = File(appContext.filesDir, spec.storageDirName)
        }
        val storageDir = getStorageDir(appContext)
        val nuvioStorageDir = getNuvioStorageDir(appContext)
        val meta = readRepoMeta(storageDir, syncedCount)

        val current = server
        if (current != null && current.isRunning) {
            _status.value = LocalServerStatus(
                running = true,
                baseUrl = current.baseUrl,
                port = current.boundPort,
                providerCount = meta.providerCount,
                enabledCount = meta.enabledCount,
                repoVersion = meta.version,
                lastStartedAt = current.startedAtEpochMs,
                lastError = null
            )
            return@synchronized true
        }

        runCatching { current?.stop() }
        server = null

        return@synchronized try {
            val newServer = LocalProviderServer(
                storageDir = storageDir,
                host = DEFAULT_HOST,
                defaultPort = DEFAULT_PORT,
                fallbackPortCount = PORT_FALLBACK_COUNT,
                nuvioStorageDir = nuvioStorageDir,
                extraNamespaces = extraNamespaceDirs
            )
            val boundPort = newServer.start()
            server = newServer
            _status.value = LocalServerStatus(
                running = true,
                baseUrl = "http://$DEFAULT_HOST:$boundPort",
                port = boundPort,
                providerCount = meta.providerCount,
                enabledCount = meta.enabledCount,
                repoVersion = meta.version,
                lastStartedAt = newServer.startedAtEpochMs,
                lastError = null
            )
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start local provider server: ${e.message}")
            _status.value = _status.value.copy(
                running = false,
                providerCount = meta.providerCount,
                enabledCount = meta.enabledCount,
                repoVersion = meta.version,
                lastError = e.message ?: "Failed to start local server"
            )
            false
        }
    }

    fun stopServerInProcess() = synchronized(lock) {
        runCatching { server?.stop() }
        server = null
        _status.value = _status.value.copy(running = false)
    }

    fun ensureStarted(context: Context) {
        val appContext = context.applicationContext
        // Start in-process immediately so loopback requests work right away
        startServerInProcess(appContext)

        // Promote to persistent foreground service when allowed by Android OS
        val intent = Intent(appContext, LocalProviderServerService::class.java).apply {
            action = LocalProviderServerService.ACTION_START
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(appContext, intent)
            } else {
                appContext.startService(intent)
            }
        } catch (e: Exception) {
            // Android 12+ may disallow foreground service starts from certain background contexts
            Log.w(TAG, "Foreground service start deferred safely: ${e.message}")
        }
    }

    fun restart(context: Context) {
        val appContext = context.applicationContext
        stopServerInProcess()
        startServerInProcess(appContext)

        val intent = Intent(appContext, LocalProviderServerService::class.java).apply {
            action = LocalProviderServerService.ACTION_RESTART
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(appContext, intent)
            } else {
                appContext.startService(intent)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Foreground service restart deferred safely: ${e.message}")
        }
    }

    fun isHealthy(timeoutMs: Int = 1500): Boolean {
        val urlStr = "${activeBaseUrl.trimEnd('/')}/health"
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                useCaches = false
            }
            val code = conn.responseCode
            if (code !in 200..299) return false
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            body.contains("\"ok\":true") || body.contains("\"ok\": true")
        } catch (_: Exception) {
            false
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    private fun countInstalledJs(providersDir: File): Int {
        return providersDir.listFiles { file ->
            file.isFile && file.name.endsWith(".js", ignoreCase = true)
        }?.size ?: 0
    }

    private fun computeBundleMarker(manifestBytes: ByteArray, jsFileNames: List<String>): String {
        val version = runCatching {
            JSONObject(String(manifestBytes, Charsets.UTF_8)).optString("version")
        }.getOrDefault("unknown")
        val md = MessageDigest.getInstance("SHA-256")
        md.update(manifestBytes)
        jsFileNames.forEach { md.update(it.toByteArray(Charsets.UTF_8)) }
        val hashShort = md.digest().take(6).joinToString("") { "%02x".format(it) }
        return "${version}_${jsFileNames.size}_$hashShort"
    }

    private fun readRepoMeta(storageDir: File, fallbackCount: Int): RepoMeta {
        val manifestFile = File(storageDir, "manifest.json")
        if (!manifestFile.isFile) {
            return RepoMeta(version = "", providerCount = fallbackCount, enabledCount = fallbackCount)
        }
        return runCatching {
            val root = JSONObject(manifestFile.readText(Charsets.UTF_8))
            val version = root.optString("version")
            val arr = root.optJSONArray("providers")
            val total = arr?.length() ?: fallbackCount
            var enabled = 0
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    if (arr.optJSONObject(i)?.optBoolean("enabled", true) == true) enabled++
                }
            } else {
                enabled = fallbackCount
            }
            RepoMeta(version = version, providerCount = total, enabledCount = enabled)
        }.getOrDefault(RepoMeta(version = "", providerCount = fallbackCount, enabledCount = fallbackCount))
    }

    private fun writeFileAtomically(target: File, data: ByteArray) {
        val parent = target.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tmp = File(parent, "${target.name}.tmp")
        tmp.writeBytes(data)
        if (!tmp.renameTo(target)) {
            target.writeBytes(data)
            tmp.delete()
        }
    }

    private data class RepoMeta(
        val version: String,
        val providerCount: Int,
        val enabledCount: Int
    )

    private data class ProviderNamespaceSpec(
        val routePrefix: String,
        val assetsRoot: String,
        val storageDirName: String
    )
}
