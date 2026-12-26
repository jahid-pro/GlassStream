package com.example.data.repository

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.DownloadDao
import com.example.data.local.DownloadEntity
import com.example.data.local.SettingsStore
import com.example.data.model.StreamItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

object DownloadStatus {
    const val QUEUED = "QUEUED"
    const val DOWNLOADING = "DOWNLOADING"
    const val PAUSED = "PAUSED"
    const val COMPLETED = "COMPLETED"
    const val FAILED = "FAILED"
}

class DownloadRepository(
    private val context: Context,
    private val downloadDao: DownloadDao,
    private val settingsStore: SettingsStore,
    private val httpClient: OkHttpClient
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        const val CHANNEL_ID = "glassstream_downloads"
    }

    init {
        ensureNotificationChannel()
    }

    fun observeDownloads(profileId: String): Flow<List<DownloadEntity>> =
        downloadDao.observeDownloads(profileId)

    fun isOnWifi(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    fun enqueueDownload(
        profileId: String,
        tmdbId: Int,
        mediaType: String,
        title: String,
        subtitle: String,
        posterPath: String?,
        stream: StreamItem,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null
    ): Boolean {
        val id = if (mediaType == "tv" && seasonNumber != null && episodeNumber != null) {
            "${profileId}_tv_${tmdbId}_S${seasonNumber}_E${episodeNumber}"
        } else {
            "${profileId}_${mediaType}_${tmdbId}"
        }

        val dir = File(context.filesDir, "downloads").apply { mkdirs() }
        val targetFile = File(dir, "$id.mp4")

        val entity = DownloadEntity(
            id = id,
            profileId = profileId,
            tmdbId = tmdbId,
            mediaType = mediaType,
            title = title,
            subtitle = subtitle,
            posterPath = posterPath,
            streamUrl = stream.url,
            headersJson = json.encodeToString(stream.resolvedHeaders),
            localFilePath = targetFile.absolutePath,
            quality = stream.quality,
            status = DownloadStatus.QUEUED,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber
        )

        scope.launch {
            val settings = settingsStore.settingsFlow.first()
            if (settings.wifiOnlyDownloads && !isOnWifi()) {
                downloadDao.upsert(entity.copy(status = DownloadStatus.PAUSED))
                return@launch
            }
            downloadDao.upsert(entity)
            startDownloadJob(entity)
        }
        return true
    }

    fun pauseDownload(id: String) {
        activeJobs[id]?.cancel()
        activeJobs.remove(id)
        scope.launch {
            downloadDao.getById(id)?.let {
                downloadDao.upsert(it.copy(status = DownloadStatus.PAUSED))
            }
        }
    }

    fun resumeDownload(id: String) {
        scope.launch {
            val entity = downloadDao.getById(id) ?: return@launch
            val settings = settingsStore.settingsFlow.first()
            if (settings.wifiOnlyDownloads && !isOnWifi()) return@launch
            startDownloadJob(entity)
        }
    }

    fun deleteDownload(id: String) {
        activeJobs[id]?.cancel()
        activeJobs.remove(id)
        scope.launch {
            val entity = downloadDao.getById(id)
            if (entity != null) {
                runCatching { File(entity.localFilePath).delete() }
                downloadDao.deleteById(id)
            }
        }
    }

    private fun startDownloadJob(entity: DownloadEntity) {
        if (activeJobs[entity.id]?.isActive == true) return
        val job = scope.launch {
            try {
                val outFile = File(entity.localFilePath)
                val headersMap: Map<String, String> = buildMap {
                    put(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                    )
                    runCatching {
                        json.decodeFromString<Map<String, String>>(entity.headersJson)
                    }.getOrDefault(emptyMap()).let { putAll(it) }
                }

                if (entity.streamUrl.contains(".m3u8", ignoreCase = true)) {
                    downloadHlsStream(entity, outFile, headersMap)
                    return@launch
                }

                val existingBytes = if (outFile.exists()) outFile.length() else 0L
                val reqBuilder = Request.Builder().url(entity.streamUrl)
                headersMap.forEach { (k, v) -> reqBuilder.header(k, v) }
                if (existingBytes > 0L) {
                    reqBuilder.header("Range", "bytes=$existingBytes-")
                }

                downloadDao.upsert(entity.copy(status = DownloadStatus.DOWNLOADING, downloadedBytes = existingBytes))

                httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful && resp.code != 206) {
                        downloadDao.upsert(entity.copy(status = DownloadStatus.FAILED))
                        return@launch
                    }
                    val contentType = resp.header("Content-Type").orEmpty()
                    val body = resp.body ?: run {
                        downloadDao.upsert(entity.copy(status = DownloadStatus.FAILED))
                        return@launch
                    }
                    if (contentType.contains("mpegurl", ignoreCase = true)) {
                        val playlistText = body.string()
                        if (playlistText.contains("#EXTM3U")) {
                            downloadHlsFromText(entity, outFile, entity.streamUrl, playlistText, headersMap)
                            return@launch
                        }
                    }

                    val append = resp.code == 206 && existingBytes > 0L
                    val contentLength = body.contentLength()
                    val totalBytes = if (contentLength > 0) {
                        if (append) existingBytes + contentLength else contentLength
                    } else entity.totalBytes

                    var downloaded = if (append) existingBytes else 0L
                    var lastReportMs = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(outFile, append).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastReportMs > 400L) {
                                    lastReportMs = now
                                    downloadDao.upsert(
                                        entity.copy(
                                            status = DownloadStatus.DOWNLOADING,
                                            downloadedBytes = downloaded,
                                            totalBytes = totalBytes
                                        )
                                    )
                                }
                            }
                            output.flush()
                        }
                    }

                    downloadDao.upsert(
                        entity.copy(
                            status = DownloadStatus.COMPLETED,
                            downloadedBytes = outFile.length(),
                            totalBytes = outFile.length()
                        )
                    )
                    notifyCompleted(entity.title, entity.subtitle)
                }
            } catch (_: kotlinx.coroutines.CancellationException) {
                // Paused or cancelled cleanly
            } catch (_: Exception) {
                downloadDao.upsert(entity.copy(status = DownloadStatus.FAILED))
            } finally {
                activeJobs.remove(entity.id)
            }
        }
        activeJobs[entity.id] = job
    }

    private suspend fun downloadHlsStream(
        entity: DownloadEntity,
        outFile: File,
        headersMap: Map<String, String>
    ) {
        downloadDao.upsert(entity.copy(status = DownloadStatus.DOWNLOADING, downloadedBytes = 0L))
        val text = fetchTextWithHeaders(entity.streamUrl, headersMap) ?: run {
            downloadDao.upsert(entity.copy(status = DownloadStatus.FAILED))
            return
        }
        downloadHlsFromText(entity, outFile, entity.streamUrl, text, headersMap)
    }

    private suspend fun downloadHlsFromText(
        entity: DownloadEntity,
        outFile: File,
        playlistUrl: String,
        initialText: String,
        headersMap: Map<String, String>
    ) {
        var mediaUrl = playlistUrl
        var mediaText = initialText

        // If master playlist, pick highest bandwidth variant
        if (mediaText.contains("#EXT-X-STREAM-INF")) {
            val lines = mediaText.lines()
            var bestBw = -1L
            var bestUri: String? = null
            for (i in lines.indices) {
                val line = lines[i].trim()
                if (line.startsWith("#EXT-X-STREAM-INF")) {
                    val bw = Regex("BANDWIDTH=(\\d+)").find(line)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
                    val nextUri = lines.drop(i + 1).firstOrNull { it.trim().isNotEmpty() && !it.trim().startsWith("#") }?.trim()
                    if (nextUri != null && bw >= bestBw) {
                        bestBw = bw
                        bestUri = resolveRelativeUrl(mediaUrl, nextUri)
                    }
                }
            }
            if (bestUri != null) {
                mediaUrl = bestUri
                mediaText = fetchTextWithHeaders(mediaUrl, headersMap) ?: run {
                    downloadDao.upsert(entity.copy(status = DownloadStatus.FAILED))
                    return
                }
            }
        }

        val segmentUrls = mutableListOf<String>()
        for (rawLine in mediaText.lines()) {
            val line = rawLine.trim()
            if (line.startsWith("#EXT-X-MAP:")) {
                val mapUri = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.getOrNull(1)
                if (!mapUri.isNullOrBlank()) {
                    segmentUrls += resolveRelativeUrl(mediaUrl, mapUri)
                }
            } else if (line.isNotEmpty() && !line.startsWith("#")) {
                segmentUrls += resolveRelativeUrl(mediaUrl, line)
            }
        }

        if (segmentUrls.isEmpty()) {
            downloadDao.upsert(entity.copy(status = DownloadStatus.FAILED))
            return
        }

        var writtenBytes = 0L
        var lastReportMs = 0L
        FileOutputStream(outFile, false).use { output ->
            segmentUrls.forEachIndexed { idx, segUrl ->
                val reqBuilder = Request.Builder().url(segUrl)
                headersMap.forEach { (k, v) -> reqBuilder.header(k, v) }
                httpClient.newCall(reqBuilder.build()).execute().use { segResp ->
                    if (!segResp.isSuccessful) {
                        throw IllegalStateException("Segment HTTP ${segResp.code}")
                    }
                    val bytes = segResp.body?.bytes() ?: ByteArray(0)
                    output.write(bytes)
                    writtenBytes += bytes.size
                }
                val now = System.currentTimeMillis()
                if (now - lastReportMs > 400L || idx == segmentUrls.lastIndex) {
                    lastReportMs = now
                    val avgPerSeg = (writtenBytes / (idx + 1).coerceAtLeast(1)).coerceAtLeast(1L)
                    val estTotal = avgPerSeg * segmentUrls.size
                    downloadDao.upsert(
                        entity.copy(
                            status = DownloadStatus.DOWNLOADING,
                            downloadedBytes = writtenBytes,
                            totalBytes = estTotal.coerceAtLeast(writtenBytes)
                        )
                    )
                }
            }
            output.flush()
        }

        downloadDao.upsert(
            entity.copy(
                status = DownloadStatus.COMPLETED,
                downloadedBytes = outFile.length(),
                totalBytes = outFile.length()
            )
        )
        notifyCompleted(entity.title, entity.subtitle)
    }

    private fun fetchTextWithHeaders(url: String, headersMap: Map<String, String>): String? {
        val reqBuilder = Request.Builder().url(url).get()
        headersMap.forEach { (k, v) -> reqBuilder.header(k, v) }
        return runCatching {
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) null else resp.body?.string()
            }
        }.getOrNull()
    }

    private fun resolveRelativeUrl(baseUrl: String, relative: String): String {
        if (relative.startsWith("http://", ignoreCase = true) ||
            relative.startsWith("https://", ignoreCase = true)
        ) {
            return relative
        }
        return baseUrl.toHttpUrlOrNull()?.resolve(relative)?.toString()
            ?: run {
                val parsed = java.net.URI(baseUrl)
                parsed.resolve(relative).toString()
            }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Offline Downloads",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.createNotificationChannel(channel)
        }
    }

    private fun notifyCompleted(title: String, subtitle: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Downloaded: $title")
            .setContentText(subtitle.ifBlank { "Ready for offline playback" })
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(title.hashCode(), notification)
    }
}
