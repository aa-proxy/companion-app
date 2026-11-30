package com.github.deadknight.aaproxycompanion.service

import android.content.Context
import android.util.Log
import com.github.deadknight.aaproxycompanion.service.apis.models.SETTINGS_KEYS
import com.github.deadknight.aaproxycompanion.ui.settings.SettingsCache
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Dedicated reverse tunnel for poor_mans_obd.
 *
 * Pi opens several outbound TCP connections to [REVERSE_TUNNEL_PORT]. Each local HTTP request
 * made by the Camera OCR UI to 127.0.0.1:[LOCAL_PROXY_PORT] consumes one tunnel connection.
 * aa-proxy-rs is deliberately not involved in this path.
 */
object OcrTunnelService {
    const val REVERSE_TUNNEL_PORT = 9996
    var LOCAL_PROXY_PORT = 2403
    var LOCAL_BASE_URL = ""

    private const val TAG = "OcrTunnelService"
    private const val MAX_TUNNELS = 8

    private val running = AtomicBoolean(false)
    private val executor = Executors.newCachedThreadPool()
    private val tunnels = LinkedBlockingQueue<Socket>(MAX_TUNNELS)

    private var reverseServer: ServerSocket? = null
    private var localServer: ServerSocket? = null

    fun start(context: Context) {
        if (SettingsCache.getSetting(context, SETTINGS_KEYS.DIRECT_CONNECTION).toBoolean())
            LOCAL_PROXY_PORT = 3131
        LOCAL_BASE_URL = "http://" + if (SettingsCache.getSetting(context, SETTINGS_KEYS.DIRECT_CONNECTION).toBoolean()) {
            SettingsCache.getSetting(context, SETTINGS_KEYS.DIRECT_CONNECTION_IP) ?: "192.168.1.166"
        } else {
            "127.0.0.1"
        } + ":$LOCAL_PROXY_PORT"
        if (!running.compareAndSet(false, true)) return
        startReverseAcceptor()
        startLocalProxy()
    }

    private fun startReverseAcceptor() {
        executor.execute {
            try {
                reverseServer = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(REVERSE_TUNNEL_PORT), MAX_TUNNELS)
                }
                Log.i(TAG, "Waiting for poor_mans_obd tunnels on 0.0.0.0:$REVERSE_TUNNEL_PORT")

                while (running.get()) {
                    val socket = reverseServer?.accept() ?: break
                    socket.tcpNoDelay = true
                    socket.keepAlive = true
                    socket.soTimeout = 30_000

                    while (!tunnels.offer(socket)) {
                        val stale = tunnels.poll()
                        try {
                            stale?.close()
                        } catch (_: Exception) {
                        }
                    }
                    Log.i(TAG, "OCR tunnel connected from ${socket.remoteSocketAddress}; ready=${tunnels.size}")
                }
            } catch (error: Exception) {
                if (running.get()) Log.e(TAG, "Reverse tunnel listener failed", error)
            }
        }
    }

    private fun startLocalProxy() {
        executor.execute {
            try {
                localServer = ServerSocket().apply {
                    reuseAddress = true
                    bind(
                        InetSocketAddress(InetAddress.getByName("127.0.0.1"), LOCAL_PROXY_PORT),
                        20
                    )
                }
                Log.i(TAG, "Camera OCR API proxy listening on 127.0.0.1:$LOCAL_PROXY_PORT")

                while (running.get()) {
                    val local = localServer?.accept() ?: break
                    executor.execute { serveLocalRequest(local) }
                }
            } catch (error: Exception) {
                if (running.get()) Log.e(TAG, "Local OCR proxy failed", error)
            }
        }
    }

    private fun serveLocalRequest(local: Socket) {
        local.tcpNoDelay = true
        local.soTimeout = 30_000

        val backend = takeUsableTunnel()
        if (backend == null) {
            send503(local)
            closeQuietly(local)
            return
        }

        val latch = CountDownLatch(2)
        try {
            executor.execute {
                try {
                    pump(local.getInputStream(), backend.getOutputStream())
                } catch (_: SocketTimeoutException) {
                } catch (error: Exception) {
                    Log.d(TAG, "local->Pi ended: ${error.message}")
                } finally {
                    try {
                        backend.shutdownOutput()
                    } catch (_: Exception) {
                    }
                    latch.countDown()
                }
            }

            executor.execute {
                try {
                    pump(backend.getInputStream(), local.getOutputStream())
                } catch (_: SocketTimeoutException) {
                } catch (error: Exception) {
                    Log.d(TAG, "Pi->local ended: ${error.message}")
                } finally {
                    try {
                        local.shutdownOutput()
                    } catch (_: Exception) {
                    }
                    latch.countDown()
                }
            }

            latch.await(35, TimeUnit.SECONDS)
        } catch (error: Exception) {
            Log.w(TAG, "OCR proxy request failed: ${error.message}")
        } finally {
            closeQuietly(local)
            closeQuietly(backend)
        }
    }

    private fun takeUsableTunnel(): Socket? {
        val deadline = System.currentTimeMillis() + 3_000L
        while (running.get() && System.currentTimeMillis() < deadline) {
            val socket = tunnels.poll(250, TimeUnit.MILLISECONDS) ?: continue
            if (!socket.isClosed && socket.isConnected && !socket.isInputShutdown && !socket.isOutputShutdown) {
                return socket
            }
            closeQuietly(socket)
        }
        return null
    }

    private fun pump(input: InputStream, output: OutputStream) {
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) return
            if (count == 0) continue
            output.write(buffer, 0, count)
            output.flush()
        }
    }

    private fun send503(socket: Socket) {
        val body = "poor_mans_obd tunnel is not connected"
        val response = buildString {
            append("HTTP/1.1 503 Service Unavailable\r\n")
            append("Content-Type: text/plain; charset=utf-8\r\n")
            append("Content-Length: ${body.toByteArray().size}\r\n")
            append("Connection: close\r\n\r\n")
            append(body)
        }
        try {
            socket.getOutputStream().write(response.toByteArray())
            socket.getOutputStream().flush()
        } catch (_: Exception) {
        }
    }

    private fun closeQuietly(socket: Socket?) {
        try {
            socket?.close()
        } catch (_: Exception) {
        }
    }
}
