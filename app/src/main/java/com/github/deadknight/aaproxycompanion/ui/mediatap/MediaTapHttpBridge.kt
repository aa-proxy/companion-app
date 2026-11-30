package com.github.deadknight.aaproxycompanion.ui.mediatap

import android.util.Log
import com.github.deadknight.aaproxycompanion.service.LOCALHOST
import com.github.deadknight.aaproxycompanion.service.apis.models.MediaTapEndpoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * One-shot media bridge for aa-proxy-rs media taps.
 *
 * Important flow:
 *  1. start() binds endpoint.port first.
 *  2. ExoPlayer opens http://127.0.0.1:<localHttpPort>/stream.ts.
 *  3. On HTTP GET, this bridge immediately sends HTTP 200 headers.
 *  4. Then it calls openBackend(endpoint).
 *  5. aa-proxy-rs connects to endpoint.port.
 *  6. Reverse socket bytes are copied to the HTTP response.
 *
 * Sending headers before waiting for the Rust reverse socket prevents ExoPlayer from closing
 * the request while the backend bridge is still being opened.
 */
class MediaTapHttpBridge(
    private val endpoint: MediaTapEndpoint,
    private val scope: CoroutineScope,
    private val openBackend: suspend (MediaTapEndpoint) -> Unit = {},
    private val tag: String = "MediaTapHttpBridge"
) {
    private val running = AtomicBoolean(false)
    private val backendSocket = AtomicReference<Socket?>()
    private val openInProgress = AtomicBoolean(false)

    private var reverseServer: ServerSocket? = null
    private var httpServer: ServerSocket? = null
    private var acceptReverseJob: Job? = null
    private var acceptHttpJob: Job? = null

    var localHttpPort: Int = -1
        private set

    val streamUrl: String
        get() = "http://$LOCALHOST:$localHttpPort/stream.ts"

    suspend fun start(): String = withContext(Dispatchers.IO) {
        if (running.get()) return@withContext streamUrl

        reverseServer = ServerSocket().apply {
            reuseAddress = true
            bind(InetSocketAddress("0.0.0.0", endpoint.port))
        }

        httpServer = ServerSocket(0, 8, InetAddress.getByName(LOCALHOST)).apply {
            reuseAddress = true
        }

        localHttpPort = httpServer?.localPort ?: error("HTTP server did not bind")
        running.set(true)

        acceptReverseJob = scope.launch(Dispatchers.IO) { acceptReverseLoop() }
        acceptHttpJob = scope.launch(Dispatchers.IO) { acceptHttpLoop() }

        Log.d(tag, "started endpoint=${endpoint.endpointId} reversePort=${endpoint.port} url=$streamUrl")
        streamUrl
    }

    fun stop() {
        if (!running.getAndSet(false)) return

        Log.d(tag, "stopping endpoint=${endpoint.endpointId}")

        acceptReverseJob?.cancel()
        acceptHttpJob?.cancel()
        acceptReverseJob = null
        acceptHttpJob = null

        closeQuietly(backendSocket.getAndSet(null))
        closeQuietly(reverseServer)
        closeQuietly(httpServer)
        reverseServer = null
        httpServer = null
        localHttpPort = -1
        openInProgress.set(false)
    }

    private suspend fun acceptReverseLoop() {
        while (running.get() && scope.isActive) {
            val socket = try {
                reverseServer?.accept()
            } catch (t: Throwable) {
                if (running.get()) Log.w(tag, "reverse accept failed endpoint=${endpoint.endpointId}: ${t.message}")
                null
            } ?: break

            configureMediaSocket(socket)

            val previous = backendSocket.getAndSet(socket)
            closeQuietly(previous)

            openInProgress.set(false)
            Log.d(tag, "reverse media socket connected endpoint=${endpoint.endpointId} from=${socket.remoteSocketAddress}")
        }
    }

    private suspend fun acceptHttpLoop() {
        while (running.get() && scope.isActive) {
            val client = try {
                httpServer?.accept()
            } catch (t: Throwable) {
                if (running.get()) Log.w(tag, "http accept failed endpoint=${endpoint.endpointId}: ${t.message}")
                null
            } ?: break

            scope.launch(Dispatchers.IO) {
                handleHttpClient(client)
            }
        }
    }

    private suspend fun handleHttpClient(client: Socket) {
        configureHttpSocket(client)

        try {
            Log.d(tag, "http client connected endpoint=${endpoint.endpointId} from=${client.remoteSocketAddress}")
            readHttpRequest(client)

            /*
             * Send headers before openBackend/waitForBackendSocket.
             * ExoPlayer is happier when it receives a valid HTTP response immediately.
             */
            writeHttpHeaders(client)

            ensureBackendOpen()

            Log.d(tag, "waiting for reverse media socket endpoint=${endpoint.endpointId}")
            val backend = waitForBackendSocket(timeoutMs = 15_000)
            if (backend == null) {
                Log.e(tag, "backend did not connect endpoint=${endpoint.endpointId}")
                return
            }

            Log.d(tag, "streaming backend to http endpoint=${endpoint.endpointId}")

            val input = BufferedInputStream(backend.getInputStream())
            val output = BufferedOutputStream(client.getOutputStream())
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)

            while (running.get()) {
                val read = input.read(buffer)
                if (read < 0) break
                output.write(buffer, 0, read)
                output.flush()
            }
        } catch (t: Throwable) {
            if (running.get()) {
                Log.d(tag, "http stream ended endpoint=${endpoint.endpointId}: ${t.message}")
            }
        } finally {
            val backend = backendSocket.getAndSet(null)
            closeQuietly(backend)
            closeQuietly(client)
            openInProgress.set(false)
        }
    }

    private suspend fun ensureBackendOpen() {
        val existing = backendSocket.get()
        if (existing != null && !existing.isClosed) {
            return
        }

        if (!openInProgress.compareAndSet(false, true)) {
            return
        }

        try {
            Log.d(tag, "requesting backend open endpoint=${endpoint.endpointId} reversePort=${endpoint.port}")
            openBackend(endpoint)
            Log.d(tag, "backend open request returned endpoint=${endpoint.endpointId}")
        } catch (t: Throwable) {
            openInProgress.set(false)
            Log.e(tag, "backend open failed endpoint=${endpoint.endpointId}: ${t.message}", t)
            throw t
        }
    }

    private suspend fun waitForBackendSocket(timeoutMs: Long): Socket? {
        val start = System.currentTimeMillis()
        while (running.get() && System.currentTimeMillis() - start < timeoutMs) {
            val socket = backendSocket.get()
            if (socket != null && !socket.isClosed) return socket
            delay(50)
        }
        return null
    }

    private fun readHttpRequest(client: Socket) {
        client.soTimeout = 5_000
        val input = client.getInputStream()
        var matched = 0
        val marker = byteArrayOf('\r'.code.toByte(), '\n'.code.toByte(), '\r'.code.toByte(), '\n'.code.toByte())

        while (matched < marker.size) {
            val b = input.read()
            if (b < 0) break
            matched = if (b.toByte() == marker[matched]) matched + 1 else 0
        }

        client.soTimeout = 0
    }

    private fun writeHttpHeaders(client: Socket) {
        val contentType = if (endpoint.isVideo) "video/mp2t" else "application/octet-stream"
        val headers = "HTTP/1.1 200 OK\r\n" +
                "Content-Type: $contentType\r\n" +
                "Cache-Control: no-store\r\n" +
                "Connection: close\r\n" +
                "Accept-Ranges: none\r\n" +
                "Access-Control-Allow-Origin: *\r\n" +
                "\r\n"
        client.getOutputStream().write(headers.toByteArray(Charsets.US_ASCII))
        client.getOutputStream().flush()
    }

    private fun configureMediaSocket(socket: Socket) {
        runCatching {
            socket.tcpNoDelay = true
            socket.keepAlive = true
            socket.soTimeout = 0
        }
    }

    private fun configureHttpSocket(socket: Socket) {
        runCatching {
            socket.tcpNoDelay = true
            socket.keepAlive = false
            socket.soTimeout = 0
        }
    }

    private fun closeQuietly(closeable: AutoCloseable?) {
        try {
            closeable?.close()
        } catch (_: Throwable) {
        }
    }

    private fun closeQuietly(socket: Socket?) {
        try {
            socket?.close()
        } catch (_: Throwable) {
        }
    }

    private fun closeQuietly(server: ServerSocket?) {
        try {
            server?.close()
        } catch (_: Throwable) {
        }
    }
}
