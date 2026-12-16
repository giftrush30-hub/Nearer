package com.nearer.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Collections
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * Temporary, local-only hotspot sharing. The file is streamed from ContentResolver;
 * it is never loaded into memory, so large videos do not require a second full copy.
 */
class FastShareController(private val context: Context) {
    /** Called on the main thread when a browser uploads a file into this phone. */
    var onFileReceived: (fileName: String, file: java.io.File) -> Unit = { _, _ -> }
    @Volatile private var uploadsEnabledFlag = false
    var allowUploads by androidx.compose.runtime.mutableStateOf(false)
        private set
    fun setUploadsAllowed(enabled: Boolean) { uploadsEnabledFlag = enabled; allowUploads = enabled }
    var status by androidx.compose.runtime.mutableStateOf("Choose a video or file to start Fast Share")
        private set
    var details by androidx.compose.runtime.mutableStateOf<FastShareDetails?>(null)
        private set
    // Fast Share is optional; do not read its persisted history while the user is
    // opening Messaging. The Share screen explicitly requests history on first entry.
    var history by androidx.compose.runtime.mutableStateOf<List<FastShareHistoryEntry>>(emptyList())
        private set
    private var historyLoaded = false

    fun loadHistoryIfNeeded() {
        if (historyLoaded) return
        history = loadHistory()
        historyLoaded = true
    }
    var activeTransfers by androidx.compose.runtime.mutableStateOf<List<FastShareActiveTransfer>>(emptyList())
        private set
    private val transferLedger = FastShareTransferLedger()

    private var reservation: WifiManager.LocalOnlyHotspotReservation? = null
    private var callback: WifiManager.LocalOnlyHotspotCallback? = null
    private var server: FastShareHttpServer? = null
    private var pendingUris: List<Uri> = emptyList()

    fun start(uri: Uri) = start(listOf(uri))

    fun start(uris: List<Uri>) {
        val selectedUris = uris.distinct()
        if (selectedUris.isEmpty()) {
            status = "Choose at least one file to start Fast Share."
            return
        }
        if (selectedUris.size > FastShareDownloadCatalog.MAX_FILES) {
            status = "Choose up to ${FastShareDownloadCatalog.MAX_FILES} files per Fast Share session."
            return
        }
        stop(updateStatus = false)
        pendingUris = selectedUris
        status = "Preparing a private Wi-Fi connection…"
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        if (wifi == null) {
            pendingUris = emptyList()
            status = "This phone does not provide Android Wi-Fi hotspot sharing."
            return
        }
        val hotspotCallback = object : WifiManager.LocalOnlyHotspotCallback() {
            override fun onStarted(value: WifiManager.LocalOnlyHotspotReservation) {
                // Android may deliver this callback after the user has stopped or
                // replaced the session. Never resurrect a server for an old request.
                if (callback !== this) {
                    runCatching { value.close() }
                    return
                }
                reservation = value
                val config = value.wifiConfiguration
                val ssid = config?.SSID?.trim('"').orEmpty()
                val password = config?.preSharedKey.orEmpty()
                val selectedUris = pendingUris
                if (selectedUris.isEmpty() || ssid.isBlank() || password.isBlank()) {
                    // Do not leave a hotspot reservation alive when Android cannot
                    // provide the credentials needed by the receiving device.
                    stop(updateStatus = false)
                    status = "Android started Wi-Fi, but did not provide share details. Try Fast Share again."
                    return
                }
                try {
                    val items = selectedUris.mapIndexed { index, selectedUri ->
                        val name = queryDisplayName(selectedUri)
                        val mime = context.contentResolver.getType(selectedUri) ?: "application/octet-stream"
                        val descriptorLength = context.contentResolver.openFileDescriptor(selectedUri, "r")?.use { it.statSize } ?: -1L
                        val length = if (descriptorLength >= 0L) descriptorLength else {
                            context.contentResolver.query(
                                selectedUri,
                                arrayOf(android.provider.OpenableColumns.SIZE),
                                null,
                                null,
                                null
                            )?.use { cursor ->
                                if (cursor.moveToFirst()) {
                                    val sizeIndex = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else -1L
                                } else -1L
                            } ?: -1L
                        }
                        FastShareDownloadItem(index, name, mime, length, queryLastModified(selectedUri))
                    }
                    val catalog = FastShareDownloadCatalog(items)
                    val accessKey = FastShareAccessKey.create()
                    // Each HTTP worker owns its own progress clock. Two concurrent
                    // receivers must never overwrite one another's speed/timing state.
                    val progressByThread = ThreadLocal.withInitial { LongArray(4) }
                    val httpServer = FastShareHttpServer(context, selectedUris, catalog, accessKey, uploadsEnabled = { uploadsEnabledFlag }, onTransferQueued = { transferId, fileName ->
                        Handler(Looper.getMainLooper()).post {
                            transferLedger.update(FastShareActiveTransfer(transferId, fileName, 0L, -1L, 0L, android.os.SystemClock.elapsedRealtime(), isQueued = true))
                            activeTransfers = transferLedger.snapshot()
                        }
                    }, onUploadQueued = { transferId, fileName, totalBytes ->
                        Handler(Looper.getMainLooper()).post {
                            transferLedger.update(FastShareActiveTransfer(transferId, fileName, 0L, totalBytes, 0L, android.os.SystemClock.elapsedRealtime(), isQueued = true, isReceiving = true))
                            activeTransfers = transferLedger.snapshot()
                            status = "Waiting to receive " + fileName + "…"
                        }
                    }, onUploadProgress = { transferId, fileName, received, total, complete, interrupted ->
                        val progress = progressByThread.get()
                        val now = android.os.SystemClock.elapsedRealtime()
                        var startedAt = progress[0]
                        var lastAt = progress[1]
                        var lastBytes = progress[2]
                        var speed = progress[3].toDouble()
                        if ((received == 0L && !complete && !interrupted) || startedAt == 0L || received < lastBytes) {
                            startedAt = now
                            lastAt = now
                            lastBytes = 0L
                            speed = 0.0
                        }
                        val elapsed = now - lastAt
                        if (elapsed > 0L && received >= lastBytes) speed = (received - lastBytes) * 1000.0 / elapsed
                        lastAt = now
                        lastBytes = received
                        progress[0] = startedAt
                        progress[1] = lastAt
                        progress[2] = lastBytes
                        progress[3] = speed.toLong()
                        Handler(Looper.getMainLooper()).post {
                            if (complete || interrupted) {
                                transferLedger.finish(transferId)
                                activeTransfers = transferLedger.snapshot()
                            } else {
                                transferLedger.update(FastShareActiveTransfer(transferId, fileName, received, total, speed.toLong(), startedAt, isReceiving = true))
                                activeTransfers = transferLedger.snapshot()
                            }
                            status = when {
                                interrupted -> "Upload interrupted at " + formatProgressSize(received) + ". The partial file was discarded; retry from the other device."
                                complete -> "Received " + fileName + " · " + formatProgressSize(received)
                                total > 0L -> "Receiving " + formatProgressSize(received) + " of " + formatProgressSize(total) + " · " + formatProgressSize(speed.toLong()) + "/s…"
                                else -> "Receiving " + formatProgressSize(received) + " · " + formatProgressSize(speed.toLong()) + "/s…"
                            }
                            if (complete || interrupted) recordHistory(fileName, received, if (complete) "Received" else "Interrupted", "Received")
                        }
                        if (complete || interrupted) progressByThread.remove()
                    }, onFileReceived = { fileName, file ->
                        Handler(Looper.getMainLooper()).post { onFileReceived(fileName, file) }
                    }, onTransferDiscarded = { transferId ->
                        Handler(Looper.getMainLooper()).post {
                            transferLedger.finish(transferId)
                            activeTransfers = transferLedger.snapshot()
                        }
                    }) { transferId, fileName, sent, total, complete, interrupted, partialResponse ->
                        val progress = progressByThread.get()
                        val now = android.os.SystemClock.elapsedRealtime()
                        var transferStartedAt = progress[0]
                        var lastProgressAt = progress[1]
                        var lastProgressBytes = progress[2]
                        var bytesPerSecond = progress[3].toDouble()
                        if ((sent == 0L && !complete && !interrupted) || transferStartedAt == 0L || sent < lastProgressBytes) {
                            transferStartedAt = now
                            lastProgressAt = now
                            lastProgressBytes = 0L
                            bytesPerSecond = 0.0
                        }
                        val elapsed = now - lastProgressAt
                        if (elapsed > 0L && sent >= lastProgressBytes) {
                            bytesPerSecond = (sent - lastProgressBytes) * 1000.0 / elapsed
                        }
                        lastProgressAt = now
                        lastProgressBytes = sent
                        progress[0] = transferStartedAt
                        progress[1] = lastProgressAt
                        progress[2] = lastProgressBytes
                        progress[3] = bytesPerSecond.toLong()
                        val speedLabel = if (bytesPerSecond > 0.0) " · ${formatProgressSize(bytesPerSecond.toLong())}/s" else ""
                        val averageSpeed = formatProgressSize(((sent * 1000.0) / (now - transferStartedAt).coerceAtLeast(1L)).toLong())
                        Handler(Looper.getMainLooper()).post {
                            if (complete || interrupted) {
                                transferLedger.finish(transferId)
                                activeTransfers = transferLedger.snapshot()
                            } else {
                                val transfer = FastShareActiveTransfer(transferId, fileName, sent, total, bytesPerSecond.toLong(), transferStartedAt)
                                transferLedger.update(transfer)
                                activeTransfers = transferLedger.snapshot()
                            }
                            status = when {
                                interrupted -> "Download stream interrupted at ${formatProgressSize(sent)}. Check the receiving device before retrying."
                                complete && partialResponse -> "Download section sent to browser · ${formatProgressSize(sent)}"
                                complete -> "All file bytes sent to browser · average $averageSpeed/s. Receiver save is not confirmed."
                                total >= 0L -> "Sending ${formatProgressSize(sent)} of ${formatProgressSize(total)}$speedLabel…"
                                else -> "Sending ${formatProgressSize(sent)}$speedLabel…"
                            }
                            if (complete || interrupted) {
                                val result = when {
                                    interrupted -> "Interrupted · receiver state unknown"
                                    partialResponse -> "Range sent to browser"
                                    else -> "Sent to browser · save unconfirmed"
                                }
                                recordHistory(fileName, sent, result)
                            }
                        }
                        if (complete || interrupted) {
                            progressByThread.remove()
                        }
                    }
                    val address = httpServer.start()
                    server = httpServer
                    details = FastShareDetails(ssid, password, "http://$address:8765/?key=$accessKey")
                    status = "Fast Share is ready · ${selectedUris.size} file(s). Downloads are ready; incoming uploads are off until you enable them."
                } catch (error: Exception) {
                    status = "Could not start the download page: ${error.message ?: "please try again"}"
                    stop(updateStatus = false)
                }
            }

            override fun onStopped() {
                if (callback !== this) return
                server?.stop()
                server = null
                reservation = null
                pendingUris = emptyList()
                details = null
                transferLedger.clear()
                activeTransfers = emptyList()
                setUploadsAllowed(false)
                callback = null
                status = "The temporary Wi-Fi connection stopped."
            }

            override fun onFailed(reason: Int) {
                if (callback !== this) return
                stop(updateStatus = false)
                status = when (reason) {
                    ERROR_NO_CHANNEL -> "Wi-Fi is busy. Close other hotspot sharing and try again."
                    ERROR_INCOMPATIBLE_MODE -> "Turn off your phone's personal hotspot, then try Fast Share again."
                    ERROR_TETHERING_DISALLOWED -> "Android or your phone provider has disabled local hotspot sharing."
                    else -> "Android could not start Fast Share (code $reason). Check Wi-Fi and try again."
                }
                details = null
            }
        }
        callback = hotspotCallback
        try {
            wifi.startLocalOnlyHotspot(hotspotCallback, Handler(Looper.getMainLooper()))
        } catch (error: SecurityException) {
            // Clear the pending session as well as the callback so a failed
            // permission attempt cannot leave stale state for the next start.
            stop(updateStatus = false)
            status = "Allow NeaRer nearby Wi-Fi permission, then try again."
        } catch (error: Exception) {
            stop(updateStatus = false)
            status = "Could not start Fast Share: ${error.message ?: "please try again"}"
        }
    }

    fun stop(updateStatus: Boolean = true) {
        server?.stop()
        server = null
        details = null
        setUploadsAllowed(false)
        transferLedger.clear()
        activeTransfers = emptyList()
        pendingUris = emptyList()
        try { reservation?.close() } catch (_: Exception) {}
        reservation = null
        callback = null
        if (updateStatus) status = "Fast Share stopped."
    }

    fun clearHistory() {
        history = emptyList()
        historyLoaded = true
        context.getSharedPreferences("nearer_fast_share_history", Context.MODE_PRIVATE)
            .edit().remove("entries").apply()
    }

    private fun recordHistory(fileName: String, bytes: Long, result: String, direction: String = "Sent") {
        val entry = FastShareHistoryEntry(fileName, bytes, result, System.currentTimeMillis(), direction)
        history = (listOf(entry) + history).take(50)
        val array = org.json.JSONArray()
        history.forEach { item ->
            array.put(org.json.JSONObject().apply {
                put("name", item.fileName)
                put("bytes", item.bytesTransferred)
                put("result", item.result)
                put("time", item.timestampMillis)
                put("direction", item.direction)
            })
        }
        context.getSharedPreferences("nearer_fast_share_history", Context.MODE_PRIVATE)
            .edit().putString("entries", array.toString()).apply()
    }

    private fun loadHistory(): List<FastShareHistoryEntry> {
        val raw = context.getSharedPreferences("nearer_fast_share_history", Context.MODE_PRIVATE)
            .getString("entries", null) ?: return emptyList()
        return try {
            val array = org.json.JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                FastShareHistoryEntry(
                    item.optString("name", "Shared file"),
                    item.optLong("bytes", 0L),
                    item.optString("result", "Unknown"),
                    item.optLong("time", 0L),
                    item.optString("direction", "Sent")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun formatProgressSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unit = -1
        do {
            value /= 1024.0
            unit++
        } while (value >= 1024.0 && unit < units.lastIndex)
        return String.format(java.util.Locale.US, "%.1f %s", value, units[unit])
    }

    private fun queryLastModified(uri: Uri): Long? {
        val resolver = context.contentResolver
        val documentMillis = runCatching {
            resolver.query(
                uri,
                arrayOf(android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED),
                null,
                null,
                null
            )?.use { cursor ->
                val column = cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                if (cursor.moveToFirst() && column >= 0 && !cursor.isNull(column)) cursor.getLong(column) else null
            }
        }.getOrNull()?.takeIf { it >= 0L }
        if (documentMillis != null) return documentMillis

        // MediaStore timestamps are seconds, unlike DocumentsContract's milliseconds.
        return runCatching {
            resolver.query(
                uri,
                arrayOf(android.provider.MediaStore.MediaColumns.DATE_MODIFIED),
                null,
                null,
                null
            )?.use { cursor ->
                val column = cursor.getColumnIndex(android.provider.MediaStore.MediaColumns.DATE_MODIFIED)
                if (cursor.moveToFirst() && column >= 0 && !cursor.isNull(column)) {
                    cursor.getLong(column).takeIf { it >= 0L }?.times(1000L)
                } else null
            }
        }.getOrNull()
    }

    private fun queryDisplayName(uri: Uri): String {
        val providerName = context.contentResolver.query(
            uri,
            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index) else null
            } else null
        }
        return FastShareDisplayName.resolve(providerName, uri.lastPathSegment)
    }
}

data class FastShareDetails(val ssid: String, val password: String, val url: String)
data class FastShareActiveTransfer(val id: String, val fileName: String, val bytesSent: Long, val totalBytes: Long, val bytesPerSecond: Long, val startedAtMillis: Long, val isQueued: Boolean = false, val isReceiving: Boolean = false)

data class FastShareHistoryEntry(val fileName: String, val bytesTransferred: Long, val result: String, val timestampMillis: Long, val direction: String = "Sent")

/** Local HTTP server for authenticated downloads, ZIP bundles and browser uploads. */
private class FastShareHttpServer(
    private val context: Context,
    private val uris: List<Uri>,
    private val catalog: FastShareDownloadCatalog,
    private val accessKey: String,
    private val uploadsEnabled: () -> Boolean,
    private val onTransferQueued: (transferId: String, fileName: String) -> Unit,
    private val onUploadQueued: (transferId: String, fileName: String, totalBytes: Long) -> Unit,
    private val onUploadProgress: (transferId: String, fileName: String, receivedBytes: Long, totalBytes: Long, complete: Boolean, interrupted: Boolean) -> Unit,
    private val onFileReceived: (fileName: String, file: java.io.File) -> Unit,
    private val onTransferDiscarded: (transferId: String) -> Unit,
    private val onTransferUpdate: (transferId: String, fileName: String, sentBytes: Long, totalBytes: Long, complete: Boolean, interrupted: Boolean, partialResponse: Boolean) -> Unit
) {
    // Bound client work so a busy or hostile local-network peer cannot
    // create an unbounded number of server threads.
    // Five transfers run at once. Up to seven additional request workers are
    // allowed to reach the fair gate and appear in the visible waiting list.
    // A SynchronousQueue prevents those requests hiding in an executor queue.
    // The accept loop has its own daemon thread, so it never steals a slot.
    private val executor = ThreadPoolExecutor(
        FastShareDownloadGate.MAX_CONCURRENT_DOWNLOADS,
        FastShareDownloadGate.MAX_HANDLED_DOWNLOAD_REQUESTS,
        60L,
        TimeUnit.SECONDS,
        SynchronousQueue()
    )
    @Volatile private var running = true
    private val downloadGate = FastShareDownloadGate()
    private val uploadGate = FastShareUploadGate()
    private val clients = FastShareSocketRegistry()
    private val writeWatchdog = Executors.newSingleThreadScheduledExecutor { task ->
        Thread(task, "NeaRer-FastShare-WriteWatchdog").apply { isDaemon = true }
    }
    private var socket: ServerSocket? = null
    private var acceptThread: Thread? = null

    fun start(): String {
        val receiveFolder = java.io.File(context.filesDir, "received")
        if (!receiveFolder.exists() && !receiveFolder.mkdirs()) throw java.io.IOException("Could not prepare received-files storage.")
        FastShareTempFileCleanup.removeAbandoned(receiveFolder)
        val listener = ServerSocket(8765, 8, java.net.InetAddress.getByName("0.0.0.0"))
        socket = listener
        // Keep accepting on its own daemon thread. If the accept loop occupied
        // a worker-pool slot, it would reduce the five-worker download capacity.
        acceptThread = Thread({
            while (running) {
                try {
                    val client = listener.accept()
                    // Register before dispatch so stop() can close both active and
                    // queued clients. track() also closes sockets accepted during
                    // the shutdown race.
                    if (!running) {
                        runCatching { client.close() }
                        continue
                    }
                    if (!clients.track(client)) continue
                    try {
                        executor.execute { handle(client) }
                    } catch (_: RejectedExecutionException) {
                        // The five active plus seven waiting request workers are full.
                        // Return an explicit retryable response instead of a silent reset.
                        runCatching {
                            client.getOutputStream().apply {
                                write(FastShareHttpErrors.tooManyRequests())
                                flush()
                            }
                        }
                        clients.release(client)
                        runCatching { client.close() }
                    }
                } catch (_: Exception) {
                    // A closed listener is the normal stop path. Other accept
                    // failures should terminate this loop rather than spin hot.
                    if (running) running = false
                    break
                }
            }
        }, "NeaRer-FastShare-Accept").apply {
            isDaemon = true
            start()
        }
        return findHotspotAddress()
    }

    fun stop() {
        running = false
        try { socket?.close() } catch (_: Exception) {}
        acceptThread?.interrupt()
        acceptThread = null
        // shutdownNow interrupts workers but does not close sockets already
        // accepted or waiting in the executor queue.
        clients.closeAll()
        executor.shutdownNow()
        writeWatchdog.shutdownNow()
    }

    private fun findHotspotAddress(): String {
        // A phone can have several 192.168.x.x interfaces at once (for example,
        // Wi-Fi, VPN, or a virtual adapter). Prefer an active Wi-Fi/AP interface
        // instead of whichever private address the OS happens to enumerate first.
        val interfaces = runCatching { Collections.list(NetworkInterface.getNetworkInterfaces()) }
            .getOrDefault(emptyList())
            .filter { network ->
                runCatching { network.isUp && !network.isLoopback }.getOrDefault(false)
            }
        val candidates = interfaces.flatMap { network ->
            val wifiLike = network.name.lowercase(java.util.Locale.ROOT).let { name ->
                name.contains("wlan") || name.contains("wifi") ||
                    name.startsWith("ap") || name.contains("softap")
            }
            Collections.list(network.inetAddresses).filterIsInstance<Inet4Address>()
                .filter { address ->
                    !address.isLoopbackAddress &&
                        address.hostAddress?.startsWith("192.168.") == true
                }
                .mapNotNull { address ->
                    address.hostAddress?.let { addressText ->
                        Triple(addressText, wifiLike, network.name)
                    }
                }
        }
        // These are common Android local-hotspot gateway addresses. Keep the
        // interface-name preference as a fallback for OEM-specific subnets.
        return candidates.firstOrNull { it.first == "192.168.43.1" }?.first
            ?: candidates.firstOrNull { it.first == "192.168.49.1" }?.first
            ?: candidates.firstOrNull { it.second && it.first.endsWith(".1") }?.first
            ?: candidates.firstOrNull { it.first.endsWith(".1") }?.first
            ?: candidates.firstOrNull { it.second }?.first
            ?: candidates.firstOrNull()?.first
            ?: "192.168.43.1"
    }

    private fun handle(client: Socket) {
        try {
            handleConnection(client)
        } finally {
            clients.release(client)
        }
    }

    private fun handleConnection(client: Socket) {
        client.use { connection ->
            connection.soTimeout = 15000
            val writeGuard = SocketWriteStallGuard(connection, writeWatchdog, 30_000L)
            try {
            val input = BufferedInputStream(connection.getInputStream())
            val output = BufferedOutputStream(writeGuard.wrap(connection.getOutputStream()))
            // SO_TIMEOUT limits each individual read. A peer could otherwise
            // trickle one header byte before every timeout and pin a worker.
            // Bound the complete request-header phase as well.
            val readDeadline = SocketReadDeadline(connection, writeWatchdog, 30_000L)
            val exchange = try {
                FastShareHttpSession.readRequest(input, output)
            } finally {
                readDeadline.close()
            } ?: return
            val request = exchange.request
            val headOnly = request.isHeadOnly
            val rangeHeader = exchange.rangeHeader
            if (!request.hasAccessKey(accessKey)) {
                output.write(FastShareHttpErrors.forbidden())
                output.flush()
                return
            }
            when (request.route) {
                FastShareHttpRequest.Route.RECEIVER_PAGE -> {
                    val scriptNonce = FastShareAccessKey.create()
                    val bytes = catalog.receiverPage(accessKey, scriptNonce).toByteArray(Charsets.UTF_8)
                    output.write(FastShareHttpWire.responseHead("HTTP/1.1 200 OK", FileHttpHeaders.receiverPageHeaders(bytes.size.toLong(), scriptNonce)))
                    if (!headOnly) output.write(bytes)
                }
                FastShareHttpRequest.Route.DOWNLOAD -> {
                    val index = request.downloadIndex
                    val item = index?.let { catalog.itemAt(it) }
                    val uri = index?.let { uris.getOrNull(it) }
                    if (item == null || uri == null) {
                        output.write(FastShareHttpErrors.notFound())
                    } else if (headOnly) {
                        streamFile(output, uri, item, rangeHeader, exchange.ifRangeHeader, true, java.util.UUID.randomUUID().toString())
                    } else {
                        val transferId = java.util.UUID.randomUUID().toString()
                        onTransferQueued(transferId, item.fileName)
                        // Allow five file streams for small-group sharing while keeping memory
                        // bounded. Additional receivers wait fairly instead of being
                        // rejected immediately; the wait is bounded.
                        val acquired = try {
                            downloadGate.tryAcquire(120, TimeUnit.SECONDS)
                        } catch (_: InterruptedException) {
                            Thread.currentThread().interrupt()
                            false
                        }
                        if (!acquired) {
                            onTransferUpdate(transferId, item.fileName, 0L, item.fileLength, false, true, false)
                            output.write(FastShareHttpErrors.tooManyRequests())
                        } else {
                            try {
                                if (running) {
                                    writeGuard.arm()
                                    try {
                                        streamFile(output, uri, item, rangeHeader, exchange.ifRangeHeader, false, transferId)
                                    } catch (error: Exception) {
                                        // A socket can fail while writing response headers, before
                                        // StreamCopy has a chance to report interruption. Always
                                        // retire this receiver's ledger entry on that path too.
                                        onTransferDiscarded(transferId)
                                        throw error
                                    }
                                } else {
                                    onTransferDiscarded(transferId)
                                }
                            } finally {
                                writeGuard.disarm()
                                downloadGate.release()
                            }
                        }
                    }
                }
                FastShareHttpRequest.Route.DOWNLOAD_ALL -> {
                    val archiveName = "NeaRer-Files.zip"
                    if (headOnly) {
                        streamAllFiles(output, true, java.util.UUID.randomUUID().toString())
                    } else {
                        val transferId = java.util.UUID.randomUUID().toString()
                        onTransferQueued(transferId, archiveName)
                        val totalBytes = knownArchiveSize()
                        val acquired = try {
                            downloadGate.tryAcquire(120, TimeUnit.SECONDS)
                        } catch (_: InterruptedException) {
                            Thread.currentThread().interrupt()
                            false
                        }
                        if (!acquired) {
                            onTransferUpdate(transferId, archiveName, 0L, totalBytes, false, true, false)
                            output.write(FastShareHttpErrors.tooManyRequests())
                        } else {
                            try {
                                if (running) {
                                    writeGuard.arm()
                                    try {
                                        streamAllFiles(output, false, transferId)
                                    } catch (error: Exception) {
                                        onTransferDiscarded(transferId)
                                        throw error
                                    }
                                } else {
                                    onTransferDiscarded(transferId)
                                }
                            } finally {
                                writeGuard.disarm()
                                downloadGate.release()
                            }
                        }
                    }
                }
                FastShareHttpRequest.Route.UPLOAD -> {
                    val bodyDeadline = SocketReadDeadline(connection, writeWatchdog, FastShareUploadDeadline.timeoutMillis(exchange.contentLength))
                    try { receiveUpload(input, output, exchange, writeGuard) } finally { bodyDeadline.close() }
                }
                FastShareHttpRequest.Route.NOT_FOUND -> output.write(FastShareHttpErrors.notFound())
            }
            output.flush()
            } finally {
                writeGuard.close()
            }
        }
    }

    /** Receives a browser PUT body directly into private storage using a fixed buffer. */
    private fun receiveUpload(
        input: BufferedInputStream,
        output: BufferedOutputStream,
        exchange: FastShareHttpExchange,
        writeGuard: SocketWriteStallGuard
    ) {
        if (!uploadsEnabled()) {
            output.write(FastShareHttpErrors.uploadsDisabled())
            return
        }
        val rawName = exchange.request.queryParameter("name")
        if (rawName.isNullOrBlank()) {
            output.write(FastShareHttpErrors.badRequest())
            return
        }
        val fileName = TransferFileNamePolicy.safeName(rawName)
        val totalBytes = exchange.contentLength
        val folder = java.io.File(context.filesDir, "received")
        if (!folder.exists() && !folder.mkdirs()) {
            output.write(FastShareHttpErrors.insufficientStorage())
            return
        }
        when (uploadGate.tryAcquire(totalBytes, folder.usableSpace)) {
            FastShareUploadGate.Admission.INVALID_SIZE -> {
                output.write(FastShareHttpErrors.badRequest())
                return
            }
            FastShareUploadGate.Admission.BUSY -> {
                output.write(FastShareHttpErrors.tooManyRequests())
                return
            }
            FastShareUploadGate.Admission.INSUFFICIENT_STORAGE -> {
                output.write(FastShareHttpErrors.insufficientStorage())
                return
            }
            FastShareUploadGate.Admission.ACCEPTED -> Unit
        }
        val transferId = java.util.UUID.randomUUID().toString()
        var temporaryFile: java.io.File? = null
        var savedFile: java.io.File? = null
        var receivedBytes = 0L
        var lastReportedBytes = 0L
        try {
            onUploadQueued(transferId, fileName, totalBytes)
            if (!running || !uploadsEnabled()) throw java.io.InterruptedIOException("Incoming uploads were stopped.")
            val uploadTempFile = java.io.File.createTempFile(".nearer-upload-", ".part", folder)
            temporaryFile = uploadTempFile
            onUploadProgress(transferId, fileName, 0L, totalBytes, false, false)
            java.io.FileOutputStream(uploadTempFile).use { destination ->
                receivedBytes = FastShareUploadReceiver.copy(
                    input = input,
                    output = destination,
                    expectedBytes = totalBytes,
                    shouldContinue = { running && uploadsEnabled() && !Thread.currentThread().isInterrupted },
                    onBytesCopied = { copied ->
                        receivedBytes = copied
                        if (copied - lastReportedBytes >= 1024L * 1024L || copied == totalBytes) {
                            lastReportedBytes = copied
                            onUploadProgress(transferId, fileName, copied, totalBytes, false, false)
                        }
                    }
                )
                destination.fd.sync()
            }
            if (uploadTempFile.length() != totalBytes) throw java.io.IOException("The received file length did not match its HTTP request.")
            val baseName = System.currentTimeMillis().toString() + "-" + fileName
            val finalFile = FastShareUploadDestination.nextAvailable(folder, baseName)
            if (!uploadTempFile.renameTo(finalFile)) throw java.io.IOException("Could not move the completed upload into received files.")
            temporaryFile = null
            savedFile = finalFile
            runCatching { onFileReceived(fileName, finalFile) }
            onUploadProgress(transferId, fileName, receivedBytes, totalBytes, true, false)
            val body = ("Received " + fileName + "\n").toByteArray(Charsets.UTF_8)
            writeGuard.arm()
            output.write(FastShareHttpWire.responseHead("HTTP/1.1 201 Created", FileHttpHeaders.uploadCreatedHeaders(body.size.toLong())))
            output.write(body)
        } catch (error: Exception) {
            temporaryFile?.let { runCatching { it.delete() } }
            if (savedFile == null) {
                onUploadProgress(transferId, fileName, receivedBytes, totalBytes, false, true)
                if (running) runCatching {
                    writeGuard.arm()
                    output.write(FastShareHttpErrors.uploadFailed())
                    output.flush()
                }
            }
        } finally {
            writeGuard.disarm()
            uploadGate.release(totalBytes)
        }
    }
    private fun knownArchiveSize(): Long {
        var total = 0L
        for (item in catalog.items) {
            if (item.fileLength < 0L || total > Long.MAX_VALUE - item.fileLength) return -1L
            total += item.fileLength
        }
        return total
    }

    /** Stream every selected source into a single ZIP without a temporary archive. */
    private fun streamAllFiles(output: BufferedOutputStream, headOnly: Boolean, transferId: String) {
        val archiveName = "NeaRer-Files.zip"
        val totalBytes = knownArchiveSize()
        output.write("HTTP/1.1 200 OK\r\n".toByteArray())
        output.write(FileHttpHeaders.archiveHeaders(archiveName).toByteArray())
        if (headOnly) return

        var copiedBytes = 0L
        var lastReportedBytes = 0L
        onTransferUpdate(transferId, archiveName, 0L, totalBytes, false, false, false)
        try {
            val archiveItems = catalog.items.map { item ->
                FastShareArchiveItem(item.index, item.fileName, item.fileLength)
            }
            val copied = FastShareArchiveWriter.write(
                items = archiveItems,
                openInput = { item ->
                    val uri = uris.getOrNull(item.sourceIndex)
                        ?: throw IllegalStateException("A selected file is no longer available.")
                    context.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("Could not open ${item.fileName} for sharing.")
                },
                output = output,
                shouldContinue = { running },
                onBytesCopied = { bytes ->
                    copiedBytes = bytes
                    if (bytes - lastReportedBytes >= 1024L * 1024L) {
                        lastReportedBytes = bytes
                        onTransferUpdate(transferId, archiveName, bytes, totalBytes, false, false, false)
                    }
                }
            )
            onTransferUpdate(transferId, archiveName, copied, totalBytes, true, false, false)
        } catch (error: Exception) {
            onTransferUpdate(transferId, archiveName, copiedBytes, totalBytes, false, true, false)
            throw error
        }
    }
    private fun streamFile(output: BufferedOutputStream, uri: Uri, item: FastShareDownloadItem, rangeHeader: String?, ifRangeHeader: String?, headOnly: Boolean, transferId: String) {
        if (item.fileLength < 0L) {
            streamUnknownLength(output, uri, item, headOnly, transferId)
            return
        }
        val safeRangeHeader = if (FastShareResumePolicy.shouldHonorRange(rangeHeader, ifRangeHeader, item.lastModifiedMillis)) rangeHeader else null
        val response = FileHttpResponses.resolve(safeRangeHeader, item.fileLength)
        val resolvedRange = response.range
        if (resolvedRange == null) {
            onTransferDiscarded(transferId)
            output.write("HTTP/1.1 ${response.statusCode} ${response.statusText}\r\n".toByteArray())
            output.write(FileHttpHeaders.unsatisfiedRangeHeaders(item.fileLength).toByteArray())
            return
        }
        val start = resolvedRange.start
        val end = resolvedRange.endInclusive
        val partial = resolvedRange.partial
        val count = response.contentLength
        val stream = if (headOnly) null else try {
            context.contentResolver.openInputStream(uri)
        } catch (_: Exception) {
            null
        }
        if (!headOnly && stream == null) {
            writeFileUnavailable(output, item, transferId)
            return
        }
        if (stream != null) {
            try {
                StreamRangeCopy.skipFully(stream, start)
            } catch (_: Exception) {
                stream.close()
                writeFileUnavailable(output, item, transferId)
                return
            }
        }
        // Start the throughput clock before sending the HTTP response or first byte.
        val partialTransfer = ByteRange.isPartialTransfer(resolvedRange, item.fileLength)
        if (!headOnly) onTransferUpdate(transferId, item.fileName, 0L, count, false, false, partialTransfer)
        output.write("HTTP/1.1 ${response.statusCode} ${response.statusText}\r\n".toByteArray())
        output.write(FileHttpHeaders.fileHeaders(item.mimeType, item.fileName, item.lastModifiedMillis).toByteArray())
        output.write("Content-Length: $count\r\nAccept-Ranges: bytes\r\n".toByteArray())
        response.contentRange?.let { output.write("Content-Range: $it\r\n".toByteArray()) }
        output.write("Connection: close\r\n\r\n".toByteArray())
        if (headOnly) return
        stream?.use { source ->
            var sent = 0L
            try {
                val result = StreamCopy.copy(
                    input = source,
                    output = output,
                    expectedBytes = count,
                    shouldContinue = { running },
                    onBytesCopied = { copied -> sent = copied },
                    onProgress = { copied ->
                        onTransferUpdate(transferId, item.fileName, copied, count, false, false, partialTransfer)
                    }
                )
                sent = result.bytesCopied
                onTransferUpdate(transferId, item.fileName, sent, count, result.complete, !result.complete, partialTransfer)
            } catch (error: Exception) {
                onTransferUpdate(transferId, item.fileName, sent, count, false, true, partialTransfer)
                throw error
            }
        }
    }

    /**
     * Some Android providers cannot report a file size. Chunked HTTP keeps
     * these files shareable without buffering the entire file in memory.
     * Resume/range requests are not available when the length is unknown.
     */
    private fun streamUnknownLength(output: BufferedOutputStream, uri: Uri, item: FastShareDownloadItem, headOnly: Boolean, transferId: String) {
        val stream = if (headOnly) null else try {
            context.contentResolver.openInputStream(uri)
        } catch (_: Exception) {
            null
        }
        if (!headOnly && stream == null) {
            writeFileUnavailable(output, item, transferId)
            return
        }
        // Start the throughput clock before the first chunk is read or written.
        if (!headOnly) onTransferUpdate(transferId, item.fileName, 0L, -1L, false, false, false)
        output.write("HTTP/1.1 200 OK\r\n".toByteArray())
        output.write(FileHttpHeaders.fileHeaders(item.mimeType, item.fileName, item.lastModifiedMillis).toByteArray())
        output.write("Transfer-Encoding: chunked\r\nConnection: close\r\n\r\n".toByteArray())
        if (headOnly) return
        stream?.use { source ->
            var sent = 0L
            try {
                val result = ChunkedStreamCopy.copy(
                    input = source,
                    output = output,
                    shouldContinue = { running },
                    onBytesCopied = { copied -> sent = copied },
                    onProgress = { copied ->
                        onTransferUpdate(transferId, item.fileName, copied, -1L, false, false, false)
                    }
                )
                sent = result.bytesCopied
                onTransferUpdate(transferId, item.fileName, sent, -1L, result.complete, !result.complete, false)
            } catch (error: Exception) {
                onTransferUpdate(transferId, item.fileName, sent, -1L, false, true, false)
                throw error
            }
        }
    }

    private fun writeFileUnavailable(output: BufferedOutputStream, item: FastShareDownloadItem, transferId: String) {
        onTransferUpdate(transferId, item.fileName, 0L, item.fileLength, false, true, false)
        val message = "The selected file is no longer available. Choose it again in NeaRer."
        val body = message.toByteArray(Charsets.UTF_8)
        output.write(FastShareHttpWire.responseHead(
            "HTTP/1.1 503 Service Unavailable",
            FileHttpHeaders.unavailableFileHeaders(body.size.toLong())
        ))
        output.write(body)
        output.flush()
    }

    private fun escapeHtml(value: String): String = value
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;").replace("'", "&#39;")
}
