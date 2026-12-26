package com.example.server

import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Zero-dependency, multi-threaded HTTP/1.1 server bound strictly to loopback 127.0.0.1.
 * Serves the synced CB Providers manifest and JavaScript provider modules from internal storage.
 */
class LocalProviderServer(
    private val storageDir: File,
    private val host: String = LocalProviderServerManager.DEFAULT_HOST,
    private val defaultPort: Int = LocalProviderServerManager.DEFAULT_PORT,
    private val fallbackPortCount: Int = LocalProviderServerManager.PORT_FALLBACK_COUNT,
    private val nuvioStorageDir: File? = null,
    private val extraNamespaces: Map<String, File> = emptyMap()
) {
    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private var workerPool: ExecutorService? = null

    @Volatile
    var boundPort: Int = defaultPort
        private set

    @Volatile
    var startedAtIso: String = ""
        private set

    @Volatile
    var startedAtEpochMs: Long = 0L
        private set

    val isRunning: Boolean
        get() = running.get() && serverSocket?.isClosed == false

    val baseUrl: String
        get() = "http://$host:$boundPort"

    @Throws(IOException::class)
    fun start(): Int {
        if (isRunning) return boundPort

        val loopback = InetAddress.getByName(host)
        if (!loopback.isLoopbackAddress) {
            throw SecurityException("LocalProviderServer must bind strictly to a loopback address.")
        }

        var bound: ServerSocket? = null
        var lastError: IOException? = null
        for (offset in 0..fallbackPortCount) {
            val candidatePort = defaultPort + offset
            try {
                val socket = ServerSocket()
                socket.reuseAddress = true
                socket.bind(InetSocketAddress(loopback, candidatePort), BACKLOG)
                bound = socket
                boundPort = candidatePort
                break
            } catch (e: IOException) {
                lastError = e
            }
        }

        val activeSocket = bound ?: throw (lastError ?: IOException("No available loopback port found."))
        serverSocket = activeSocket
        startedAtEpochMs = System.currentTimeMillis()
        startedAtIso = formatIsoUtc(startedAtEpochMs)
        running.set(true)

        val threadCounter = AtomicInteger(1)
        val pool = Executors.newCachedThreadPool { runnable ->
            Thread(runnable, "cb-local-http-${threadCounter.getAndIncrement()}").apply {
                isDaemon = true
            }
        }
        workerPool = pool

        val acceptor = Thread({
            while (running.get() && !activeSocket.isClosed) {
                try {
                    val client = activeSocket.accept()
                    client.soTimeout = CLIENT_SO_TIMEOUT_MS
                    pool.execute { handleClient(client) }
                } catch (_: SocketException) {
                    if (!running.get()) break
                } catch (e: IOException) {
                    if (running.get()) {
                        Log.w(TAG, "Accept error on local provider server: ${e.message}")
                    }
                }
            }
        }, "cb-local-http-accept").apply {
            isDaemon = true
            start()
        }
        acceptThread = acceptor

        Log.i(TAG, "LocalProviderServer listening on $baseUrl (storage=${storageDir.absolutePath})")
        return boundPort
    }

    fun stop() {
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptThread?.interrupt()
        acceptThread = null
        runCatching { workerPool?.shutdownNow() }
        workerPool = null
        Log.i(TAG, "LocalProviderServer stopped")
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            try {
                val input = BufferedInputStream(client.getInputStream())
                val output = BufferedOutputStream(client.getOutputStream())

                val requestLine = readAsciiLine(input, MAX_REQUEST_LINE_BYTES) ?: return
                if (requestLine.isBlank()) return

                val parts = requestLine.split(' ')
                if (parts.size < 2) {
                    sendJsonError(output, 400, "Bad Request", "Malformed HTTP request line", null, false)
                    return
                }
                val method = parts[0].trim().uppercase(Locale.US)
                val rawTarget = parts[1].trim()

                val headers = mutableMapOf<String, String>()
                var totalHeaderBytes = 0
                var headerCount = 0
                while (true) {
                    val line = readAsciiLine(input, MAX_HEADER_LINE_BYTES) ?: break
                    if (line.isEmpty()) break
                    headerCount++
                    totalHeaderBytes += line.length
                    if (headerCount > MAX_HEADER_COUNT || totalHeaderBytes > MAX_TOTAL_HEADER_BYTES) {
                        sendJsonError(output, 431, "Request Header Fields Too Large", "Header limits exceeded", null, false)
                        return
                    }
                    val colonIdx = line.indexOf(':')
                    if (colonIdx > 0) {
                        val key = line.substring(0, colonIdx).trim().lowercase(Locale.US)
                        val value = line.substring(colonIdx + 1).trim()
                        headers[key] = value
                    }
                }

                val origin = headers["origin"]
                val isHead = method == "HEAD"

                if (method == "OPTIONS") {
                    writeHttpResponse(
                        output = output,
                        statusCode = 204,
                        statusText = "No Content",
                        contentType = "text/plain; charset=utf-8",
                        body = ByteArray(0),
                        origin = origin,
                        headOnly = false
                    )
                    return
                }

                if (method != "GET" && method != "HEAD") {
                    sendJsonError(output, 405, "Method Not Allowed", "Only GET, HEAD, and OPTIONS are supported", origin, isHead)
                    return
                }

                val pathOnly = rawTarget.substringBefore('?').substringBefore('#')
                val decodedPath = decodePathSafely(pathOnly)
                if (decodedPath == null) {
                    sendJsonError(output, 400, "Bad Request", "Invalid request path encoding", origin, isHead)
                    return
                }

                when {
                    decodedPath == "/" || decodedPath == "/health" -> {
                        val payload = buildHealthJson()
                        writeJson(output, 200, "OK", payload, origin, isHead)
                    }
                    decodedPath == "/api/status" -> {
                        val payload = buildStatusJson()
                        writeJson(output, 200, "OK", payload, origin, isHead)
                    }
                    decodedPath == "/manifest.json" -> {
                        serveManifest(output, origin, isHead)
                    }
                    decodedPath == "/api/providers" -> {
                        val payload = buildProvidersJson()
                        writeJson(output, 200, "OK", payload, origin, isHead)
                    }
                    decodedPath.startsWith("/providers/") -> {
                        val rawName = decodedPath.removePrefix("/providers/")
                        serveProviderScript(output, rawName, pathOnly, origin, isHead)
                    }
                    decodedPath == "/nuvio/manifest.json" && nuvioStorageDir != null -> {
                        serveManifest(output, origin, isHead, nuvioStorageDir)
                    }
                    decodedPath.startsWith("/nuvio/providers/") && nuvioStorageDir != null -> {
                        val rawName = decodedPath.removePrefix("/nuvio/providers/")
                        serveProviderScript(output, rawName, pathOnly, origin, isHead, nuvioStorageDir)
                    }
                    else -> {
                        val matched = tryServeExtraNamespace(decodedPath, pathOnly, output, origin, isHead)
                        if (!matched) {
                            sendJsonError(output, 404, "Not Found", "Endpoint not found: $decodedPath", origin, isHead)
                        }
                    }
                }
            } catch (_: IOException) {
                // Client disconnected or timed out cleanly
            } catch (e: Exception) {
                Log.w(TAG, "Request handling error: ${e.message}")
            }
        }
    }

    private fun tryServeExtraNamespace(
        decodedPath: String,
        rawPathOnly: String,
        output: BufferedOutputStream,
        origin: String?,
        headOnly: Boolean
    ): Boolean {
        if (extraNamespaces.isEmpty()) return false
        for ((prefix, dir) in extraNamespaces) {
            val manifestRoute = "/$prefix/manifest.json"
            val providersRoute = "/$prefix/providers/"
            when {
                decodedPath == manifestRoute -> {
                    serveManifest(output, origin, headOnly, dir)
                    return true
                }
                decodedPath.startsWith(providersRoute) -> {
                    val rawName = decodedPath.removePrefix(providersRoute)
                    serveProviderScript(output, rawName, rawPathOnly, origin, headOnly, dir)
                    return true
                }
            }
        }
        return false
    }

    private fun serveManifest(
        output: BufferedOutputStream,
        origin: String?,
        headOnly: Boolean,
        baseDir: File = storageDir
    ) {
        val manifestFile = File(baseDir, "manifest.json")
        if (!manifestFile.isFile) {
            sendJsonError(output, 404, "Not Found", "manifest.json not found in local storage", origin, headOnly)
            return
        }
        val bytes = manifestFile.readBytes()
        writeHttpResponse(
            output = output,
            statusCode = 200,
            statusText = "OK",
            contentType = "application/json; charset=utf-8",
            body = bytes,
            origin = origin,
            headOnly = headOnly
        )
    }

    private fun serveProviderScript(
        output: BufferedOutputStream,
        decodedName: String,
        rawPathOnly: String,
        origin: String?,
        headOnly: Boolean,
        baseDir: File = storageDir
    ) {
        // Reject encoded slashes, traversal tokens, or non-.js filenames before touching disk
        val lowerRaw = rawPathOnly.lowercase(Locale.US)
        if ("%2f" in lowerRaw || "%5c" in lowerRaw || "%00" in lowerRaw || ".." in lowerRaw) {
            sendJsonError(output, 403, "Forbidden", "Invalid provider script path", origin, headOnly)
            return
        }
        if (decodedName.isBlank() ||
            '/' in decodedName ||
            '\\' in decodedName ||
            '\u0000' in decodedName ||
            !SAFE_PROVIDER_FILE_REGEX.matches(decodedName)
        ) {
            sendJsonError(output, 403, "Forbidden", "Invalid provider script name", origin, headOnly)
            return
        }

        val providersDir = File(baseDir, "providers")
        val canonicalProvidersDir = try {
            providersDir.canonicalFile
        } catch (_: IOException) {
            sendJsonError(output, 500, "Internal Server Error", "Storage unavailable", origin, headOnly)
            return
        }

        val canonicalTarget = try {
            File(canonicalProvidersDir, decodedName).canonicalFile
        } catch (_: IOException) {
            sendJsonError(output, 403, "Forbidden", "Invalid provider path", origin, headOnly)
            return
        }

        val basePrefix = canonicalProvidersDir.path.trimEnd(File.separatorChar) + File.separatorChar
        if (!canonicalTarget.path.startsWith(basePrefix) || !canonicalTarget.name.endsWith(".js", ignoreCase = true)) {
            sendJsonError(output, 403, "Forbidden", "Access denied outside providers directory", origin, headOnly)
            return
        }

        if (!canonicalTarget.isFile) {
            sendJsonError(output, 404, "Not Found", "Provider not found: $decodedName", origin, headOnly)
            return
        }

        val bytes = canonicalTarget.readBytes()
        writeHttpResponse(
            output = output,
            statusCode = 200,
            statusText = "OK",
            contentType = "application/javascript; charset=utf-8",
            body = bytes,
            origin = origin,
            headOnly = headOnly
        )
    }

    private fun buildHealthJson(): JSONObject {
        val snapshot = readManifestSnapshot()
        val installedArr = JSONArray()
        snapshot.installedIds.forEach { installedArr.put(it) }

        return JSONObject().apply {
            put("ok", true)
            put("service", "GlassStream Local Server")
            put("authConfigured", false)
            put("totalSupportedProviders", snapshot.totalSupported)
            put("installedProvidersCount", snapshot.installedIds.size)
            put("installedProviders", installedArr)
            put("timestamp", formatIsoUtc(System.currentTimeMillis()))
        }
    }

    private fun buildStatusJson(): JSONObject {
        val snapshot = readManifestSnapshot()
        return JSONObject().apply {
            put("running", isRunning)
            put("host", host)
            put("port", boundPort)
            put("baseUrl", baseUrl)
            put("version", snapshot.version)
            put("providerCount", snapshot.totalSupported)
            put("enabledCount", snapshot.enabledCount)
            put("storageDir", storageDir.absolutePath)
            put("startedAt", startedAtIso)
        }
    }

    private fun buildProvidersJson(): JSONObject {
        val manifestFile = File(storageDir, "manifest.json")
        val providersDir = File(storageDir, "providers")
        val outProviders = JSONArray()

        if (manifestFile.isFile) {
            runCatching {
                val root = JSONObject(manifestFile.readText(Charsets.UTF_8))
                val arr = root.optJSONArray("providers") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val fn = obj.optString("filename").trimStart('/')
                    val baseName = fn.substringAfterLast('/')
                    val installed = baseName.endsWith(".js") && File(providersDir, baseName).isFile
                    val enriched = JSONObject(obj.toString())
                    enriched.put("installed", installed)
                    outProviders.put(enriched)
                }
            }
        }

        return JSONObject().apply {
            put("ok", true)
            put("count", outProviders.length())
            put("providers", outProviders)
        }
    }

    private fun readManifestSnapshot(): ManifestSnapshot {
        val manifestFile = File(storageDir, "manifest.json")
        val providersDir = File(storageDir, "providers")
        val diskJsFiles = providersDir.listFiles { file ->
            file.isFile && file.name.endsWith(".js", ignoreCase = true)
        }?.map { it.name.removeSuffix(".js") }?.sorted().orEmpty()

        var version = ""
        var total = diskJsFiles.size
        var enabled = diskJsFiles.size
        val installedIds = mutableListOf<String>()

        if (manifestFile.isFile) {
            runCatching {
                val root = JSONObject(manifestFile.readText(Charsets.UTF_8))
                version = root.optString("version")
                val arr = root.optJSONArray("providers")
                if (arr != null && arr.length() > 0) {
                    total = arr.length()
                    enabled = 0
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        if (obj.optBoolean("enabled", true)) enabled++
                        val id = obj.optString("id")
                        val fileName = obj.optString("filename").trimStart('/').substringAfterLast('/')
                        if (fileName.endsWith(".js") && File(providersDir, fileName).isFile && id.isNotBlank()) {
                            installedIds += id
                        }
                    }
                }
            }
        }

        val finalInstalled = if (installedIds.isNotEmpty()) installedIds else diskJsFiles
        return ManifestSnapshot(
            version = version,
            totalSupported = total,
            enabledCount = enabled,
            installedIds = finalInstalled
        )
    }

    private fun writeJson(
        output: BufferedOutputStream,
        statusCode: Int,
        statusText: String,
        payload: JSONObject,
        origin: String?,
        headOnly: Boolean
    ) {
        val bytes = payload.toString().toByteArray(Charsets.UTF_8)
        writeHttpResponse(
            output = output,
            statusCode = statusCode,
            statusText = statusText,
            contentType = "application/json; charset=utf-8",
            body = bytes,
            origin = origin,
            headOnly = headOnly
        )
    }

    private fun sendJsonError(
        output: BufferedOutputStream,
        statusCode: Int,
        statusText: String,
        message: String,
        origin: String?,
        headOnly: Boolean
    ) {
        val obj = JSONObject().apply {
            put("ok", false)
            put("error", message)
            put("status", statusCode)
        }
        writeJson(output, statusCode, statusText, obj, origin, headOnly)
    }

    private fun writeHttpResponse(
        output: BufferedOutputStream,
        statusCode: Int,
        statusText: String,
        contentType: String,
        body: ByteArray,
        origin: String?,
        headOnly: Boolean
    ) {
        val allowedOrigin = resolveAllowedLocalhostOrigin(origin)
        val headers = buildString {
            append("HTTP/1.1 ").append(statusCode).append(' ').append(statusText).append("\r\n")
            append("Content-Type: ").append(contentType).append("\r\n")
            append("Content-Length: ").append(body.size).append("\r\n")
            append("Cache-Control: no-store\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("Access-Control-Allow-Origin: ").append(allowedOrigin).append("\r\n")
            append("Access-Control-Allow-Methods: GET, HEAD, OPTIONS\r\n")
            append("Access-Control-Allow-Headers: Content-Type, Authorization, x-api-key\r\n")
            append("Vary: Origin\r\n")
            append("Connection: close\r\n")
            append("\r\n")
        }
        output.write(headers.toByteArray(Charsets.US_ASCII))
        if (!headOnly && body.isNotEmpty()) {
            output.write(body)
        }
        output.flush()
    }

    private fun resolveAllowedLocalhostOrigin(origin: String?): String {
        val trimmed = origin?.trim().orEmpty()
        return if (trimmed.isNotEmpty() && LOCALHOST_ORIGIN_REGEX.matches(trimmed)) {
            trimmed
        } else {
            "http://127.0.0.1"
        }
    }

    private fun decodePathSafely(rawPath: String): String? {
        return try {
            val decoded = URLDecoder.decode(rawPath.replace("+", "%2B"), Charsets.UTF_8.name())
            if ('\u0000' in decoded) null else decoded
        } catch (_: Exception) {
            null
        }
    }

    private fun readAsciiLine(input: BufferedInputStream, maxBytes: Int): String? {
        val buffer = ByteArrayOutputStream()
        var seenAny = false
        while (true) {
            val b = input.read()
            if (b == -1) {
                return if (!seenAny) null else buffer.toString(Charsets.ISO_8859_1.name())
            }
            seenAny = true
            if (b == '\n'.code) {
                break
            }
            if (b != '\r'.code) {
                buffer.write(b)
                if (buffer.size() > maxBytes) {
                    throw IOException("HTTP line exceeded maximum allowed length")
                }
            }
        }
        return buffer.toString(Charsets.ISO_8859_1.name())
    }

    private data class ManifestSnapshot(
        val version: String,
        val totalSupported: Int,
        val enabledCount: Int,
        val installedIds: List<String>
    )

    companion object {
        private const val TAG = "LocalProviderServer"
        private const val BACKLOG = 50
        private const val CLIENT_SO_TIMEOUT_MS = 10_000
        private const val MAX_REQUEST_LINE_BYTES = 4096
        private const val MAX_HEADER_LINE_BYTES = 8192
        private const val MAX_HEADER_COUNT = 100
        private const val MAX_TOTAL_HEADER_BYTES = 65_536

        private val SAFE_PROVIDER_FILE_REGEX = Regex("^[A-Za-z0-9._-]+\\.js$")
        private val LOCALHOST_ORIGIN_REGEX =
            Regex("^https?://(127\\.0\\.0\\.1|localhost)(:\\d{1,5})?$", RegexOption.IGNORE_CASE)

        fun formatIsoUtc(epochMs: Long): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
            fmt.timeZone = TimeZone.getTimeZone("UTC")
            return fmt.format(Date(epochMs))
        }
    }
}
