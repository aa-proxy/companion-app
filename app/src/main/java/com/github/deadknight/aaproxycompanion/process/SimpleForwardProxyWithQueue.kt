package com.github.deadknight.aaproxycompanion.process

import android.util.Log
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class SimpleForwardProxyWithQueue(
    private val listenPort: Int = 8888,
    private val backlog: Int = 50,
    private val queueCapacity: Int = 20,
    private val enqueueTimeoutMs: Long = 200,
    private val workerIdleKeepAliveMs: Long = 1000L,
    private val onBackendSocketFailed: (Socket) -> Unit = {}
) {
    private val TAG = "SimpleForwardProxyQueue"
    private val running = AtomicBoolean(false)
    private val executor = Executors.newCachedThreadPool()
    private var serverSocket: ServerSocket? = null

    private val queue = LinkedBlockingQueue<Socket>(queueCapacity)

    fun start(getBackendSocket: () -> Socket?) {
        if (running.getAndSet(true)) return

        executor.execute {
            try {
                serverSocket = ServerSocket().apply {
                    reuseAddress = true
                    bind(
                        InetSocketAddress(InetAddress.getByName("127.0.0.1"), listenPort),
                        backlog
                    )
                }

                Log.d(TAG, "Proxy listening on 127.0.0.1:$listenPort")

                while (running.get()) {
                    val clientSocket = try {
                        serverSocket!!.accept()
                    } catch (ex: Exception) {
                        if (running.get()) Log.w(TAG, "Accept failed: ${ex.message}")
                        break
                    }

                    val offered = try {
                        queue.offer(clientSocket, enqueueTimeoutMs, TimeUnit.MILLISECONDS)
                    } catch (_: InterruptedException) {
                        false
                    }

                    if (!offered) {
                        Log.w(TAG, "Queue full: rejecting connection from ${clientSocket.inetAddress.hostAddress}")
                        try {
                            sendSimple503(clientSocket.getOutputStream())
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed sending 503: ${e.message}")
                        } finally {
                            try { clientSocket.close() } catch (_: Exception) {}
                        }
                    } else {
                        Log.d(
                            TAG,
                            "Connection enqueued from ${clientSocket.inetAddress.hostAddress}:${clientSocket.port} (queue=${queue.size})"
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Proxy acceptor exception: ${e.message}", e)
            } finally {
                stop()
            }
        }

        executor.execute {
            try {
                while (running.get()) {
                    val localSocket = try {
                        queue.poll(workerIdleKeepAliveMs, TimeUnit.MILLISECONDS)
                    } catch (_: Exception) {
                        null
                    } ?: continue

                    try {
                        val backend = getBackendSocket()

                        if (backend == null || backend.isClosed) {
                            Log.w(TAG, "No backend available for queued connection -> returning 503")
                            try {
                                sendSimple503(localSocket.getOutputStream())
                            } catch (e: Exception) {
                                Log.w(TAG, "Failed to send 503: ${e.message}")
                            } finally {
                                try { localSocket.close() } catch (_: Exception) {}
                            }
                            continue
                        }

                        handleConnection(localSocket, backend)
                    } catch (e: Exception) {
                        Log.w(TAG, "Worker connection handling error: ${e.message}")
                        try { localSocket.close() } catch (_: Exception) {}
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Worker thread crashed: ${e.message}", e)
            }
        }
    }

    private fun handleConnection(local: Socket, backend: Socket) {
        Log.d(TAG, "Servicing queued connection from ${local.inetAddress.hostAddress}:${local.port}")

        var backendFailed = false

        try {
            val localIn = local.getInputStream()
            val localOut = local.getOutputStream()
            val backendIn = backend.getInputStream()
            val backendOut = backend.getOutputStream()

            val t1 = Thread {
                try {
                    /*
                     * A local client closing its request is expected and must not invalidate the
                     * reusable reverse tunnel. Only failures writing to the backend indicate that
                     * the backend socket may be dead.
                     */
                    pump(
                        src = localIn,
                        dst = backendOut,
                        onDestinationFailure = { backendFailed = true }
                    )
                } catch (e: Exception) {
                    Log.d(TAG, "local->backend failed: ${e.message}")
                } finally {
                    // Close only the local request side.
                    // Do NOT call backend.shutdownOutput(); backend is the reusable reverse tunnel.
                    try { local.shutdownInput() } catch (_: Exception) {}
                }
            }.apply { start() }

            val t2 = Thread {
                try {
                    /*
                     * EOF/read failures from the backend indicate a failed reverse tunnel.
                     * A local output failure is expected when wsApi disconnects locally.
                     */
                    pump(
                        src = backendIn,
                        dst = localOut,
                        onSourceFailure = { backendFailed = true },
                        onSourceEof = { backendFailed = true }
                    )
                } catch (e: Exception) {
                    Log.d(TAG, "backend->local failed: ${e.message}")
                } finally {
                    try { local.shutdownOutput() } catch (_: Exception) {}
                }
            }.apply { start() }

            t1.join()
            t2.join()
        } catch (e: Exception) {
            Log.w(TAG, "Connection handler error: ${e.message}")
        } finally {
            try { local.close() } catch (_: Exception) {}

            if (backendFailed || backend.isClosed) {
                Log.w(TAG, "Backend tunnel failed, notifying owner")
                onBackendSocketFailed(backend)
            }

            Log.d(TAG, "Finished servicing queued connection")
        }
    }

    private fun pump(
        src: InputStream,
        dst: OutputStream,
        onSourceFailure: () -> Unit = {},
        onSourceEof: () -> Unit = {},
        onDestinationFailure: () -> Unit = {}
    ) {
        val buf = ByteArray(8192)

        while (true) {
            val r = try {
                src.read(buf)
            } catch (e: Exception) {
                onSourceFailure()
                throw e
            }

            if (r < 0) {
                onSourceEof()
                return
            }

            try {
                dst.write(buf, 0, r)
                dst.flush()
            } catch (e: Exception) {
                onDestinationFailure()
                throw e
            }
        }
    }

    private fun sendSimple503(out: OutputStream) {
        val body = "Service Unavailable"
        val resp = StringBuilder()
            .append("HTTP/1.1 503 Service Unavailable\r\n")
            .append("Content-Type: text/plain; charset=utf-8\r\n")
            .append("Content-Length: ${body.toByteArray().size}\r\n")
            .append("Connection: close\r\n")
            .append("\r\n")
            .append(body)
            .toString()

        try {
            out.write(resp.toByteArray())
            out.flush()
        } catch (_: Exception) {
        }
    }

    fun stop() {
        if (!running.getAndSet(false)) return

        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }

        while (true) {
            val s = queue.poll() ?: break
            try { s.close() } catch (_: Exception) {}
        }

        executor.shutdownNow()
        Log.d(TAG, "Proxy stopped")
    }
}