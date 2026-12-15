package com.github.deadknight.aaproxycompanion.car.vec

import android.util.Base64
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

object VecBridge {
    private const val TAG = "VecBridge"
    private const val DEFAULT_TIMEOUT_MS = 15_000L

    private val ready = AtomicBoolean(false)
    private val restMutex = Mutex()

    @Volatile
    private var sender: ((ByteArray) -> Unit)? = null

    @Volatile
    private var activeRest: ActiveRest? = null

    @Volatile
    private var topicEventHandler: ((String, String) -> Unit)? = null

    @Volatile
    private var availabilityHandler: ((Boolean) -> Unit)? = null

    data class VecHttpResult(
        val ok: Boolean,
        val status: Int,
        val body: String?,
        val bodyBytes: ByteArray,
        val bodyEncoding: String?,
        val error: String?,
    )

    private data class ActiveRest(
        val ack: CompletableDeferred<VecProtocol.RestCallStatus>,
        val result: CompletableDeferred<VecProtocol.RestCallResult>,
    )

    fun attach(sender: (ByteArray) -> Unit) {
        this.sender = sender
        ready.set(true)
        Log.d(TAG, "VEC bridge attached")
        availabilityHandler?.invoke(true)
    }

    fun detach() {
        ready.set(false)
        sender = null

        activeRest?.ack?.cancel()
        activeRest?.result?.cancel()
        activeRest = null

        Log.d(TAG, "VEC bridge detached")
        availabilityHandler?.invoke(false)
    }

    fun isReady(): Boolean {
        return ready.get() && sender != null
    }

    fun onFrame(frame: VecProtocol.Frame) {
        when (frame.opcode) {
            VecProtocol.OP_REST_CALL_REPLY -> {
                val status = VecProtocol.parseRestCallStatus(frame)
                if (status == null) {
                    Log.i(TAG, "REST_CALL_REPLY parse failed: ${VecProtocol.payloadText(frame)}")
                    return
                }

                Log.d(TAG, "REST ack requestId=${status.requestId} status=${status.status}")
                activeRest?.ack?.complete(status)
            }

            VecProtocol.OP_REST_CALL_RESULT -> {
                val result = VecProtocol.parseRestCallResult(frame)
                if (result == null) {
                    Log.i(TAG, "REST_CALL_RESULT parse failed: ${VecProtocol.payloadText(frame)}")
                    return
                }

                Log.d(TAG, "REST result requestId=${result.requestId} payloadLen=${result.payload.length}")
                activeRest?.result?.complete(result)
            }

            VecProtocol.OP_ON_TOPIC_EVENT -> {
                val event = VecProtocol.parseTopicEvent(frame)
                if (event != null) {
                    Log.d(TAG, "VEC topic event topic=${event.topic} payload=${event.payload}")
                    topicEventHandler?.invoke(event.topic, event.payload)
                } else {
                    Log.i(TAG, "VEC topic event parse failed: ${VecProtocol.payloadText(frame)}")
                }
            }

            VecProtocol.OP_ERROR -> {
                val error = VecProtocol.payloadText(frame)
                Log.i(TAG, "VEC error: $error")
                activeRest?.ack?.completeExceptionally(IllegalStateException(error))
                activeRest?.result?.completeExceptionally(IllegalStateException(error))
            }
        }
    }

    suspend fun restCall(
        method: String,
        path: String,
        body: String = "",
        timeoutMs: Long = DEFAULT_TIMEOUT_MS,
    ): VecHttpResult {
        if (!isReady()) {
            error("VEC is not ready")
        }

        return restMutex.withLock {
            val send = sender ?: error("VEC sender is null")

            val active = ActiveRest(
                ack = CompletableDeferred(),
                result = CompletableDeferred(),
            )

            activeRest = active

            try {
                val packet = VecProtocol.encodeRestCall(
                    method = method,
                    path = path,
                    body = body,
                )

                Log.d(TAG, "VEC REST TX $method $path bodyLen=${body.length}")
                send(packet)

                val ack = withTimeout(timeoutMs) {
                    active.ack.await()
                }

                if (ack.status.toInt() != 1) {
                    error("VEC REST was not accepted. requestId=${ack.requestId} status=${ack.status}")
                }

                val result = withTimeout(timeoutMs) {
                    active.result.await()
                }
                if (result.requestId != ack.requestId) {
                    error("VEC REST result does not match acknowledged request")
                }
                parseHttpResult(result.payload)
            } catch (e: TimeoutCancellationException) {
                throw IllegalStateException("VEC REST timeout for $method $path", e)
            } finally {
                activeRest = null
            }
        }
    }

    private fun parseHttpResult(payload: String): VecHttpResult {
        val json = JSONObject(payload)

        val bodyText = if (json.has("body") && !json.isNull("body")) {
            json.optString("body")
        } else {
            null
        }

        val bodyEncoding = json.optString("body_encoding").takeIf { it.isNotBlank() }
        val bodyBytes = json.optString("body_base64")
            .takeIf { it.isNotBlank() }
            ?.let { Base64.decode(it, Base64.NO_WRAP) }
            ?: bodyText?.toByteArray(Charsets.UTF_8)
            ?: ByteArray(0)

        return VecHttpResult(
            ok = json.optBoolean("ok", false),
            status = json.optInt("status", 0),
            body = bodyText ?: runCatching { bodyBytes.toString(Charsets.UTF_8) }.getOrNull(),
            bodyBytes = bodyBytes,
            bodyEncoding = bodyEncoding,
            error = if (json.has("error")) json.optString("error") else null,
        )
    }

    fun subscribeTopic(topic: String) {
        val send = sender ?: error("VEC sender is null")
        Log.d(TAG, "VEC subscribe topic=$topic")
        send(VecProtocol.encodeSubscribeTopic(topic))
    }

    fun unsubscribeTopic(topic: String) {
        val send = sender ?: error("VEC sender is null")
        Log.d(TAG, "VEC unsubscribe topic=$topic")
        send(VecProtocol.encodeUnsubscribeTopic(topic))
    }

    fun setTopicEventHandler(handler: ((String, String) -> Unit)?) {
        topicEventHandler = handler
    }

    fun setAvailabilityHandler(handler: ((Boolean) -> Unit)?) {
        availabilityHandler = handler
    }
}