package com.github.deadknight.aaproxycompanion.car.vec

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.ui.shared.currentTimeForProxy

class VecService : Service() {
    private var client: VecClient? = null
    private var activeServiceName: String? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(
            Constants.NOTIFICATION_ID,
            buildNotification(getString(R.string.vec_active))
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d("VECService",
            "VecService onStartCommand action=${intent?.action} " +
                    "extras=${intent?.extras?.keySet()?.joinToString()}"
        )

        val action = intent?.action

        when {
            action == Constants.ACTION_SEND -> {
                val payload = intent.getByteArrayExtra(Constants.EXTRA_PAYLOAD)
                if (payload != null) {
                    sendRaw(payload)
                } else {
                    Log.d("VECService","ACTION_SEND ignored: payload is null")
                }
            }

            action == Constants.ACTION_STOP -> {
                Log.d("VECService","VecService stop requested")
                stopSelf()
            }

            action == Constants.ACTION_START ||
                    action == null || intent.hasExtra(Constants.EXTRA_SERVICE_NAME) -> {

                val serviceName = intent?.getStringExtra(Constants.EXTRA_SERVICE_NAME)

                if (serviceName.isNullOrBlank()) {
                    Log.d(
                        "VECService",
                        "VecService start ignored: missing ${Constants.EXTRA_SERVICE_NAME}; " +
                                "waiting for HUConnectionReceiver / VENDOR_CHANNEL_READY"
                    )
                    stopSelf(startId)
                    return START_NOT_STICKY
                }

                Log.d("VECService","VecService start requested serviceName=$serviceName action=$action")
                startVec(serviceName)
            }

            else -> {
                Log.d("VECService","VecService unknown action=$action")
            }
        }

        return START_STICKY
    }

    private fun startVec(serviceName: String) {
        Log.d("VECService","VecService starting with serviceName=$serviceName")

        if (activeServiceName == serviceName && client?.isReady == true) {
            Log.d("VECService","VecService already ready for serviceName=$serviceName")
            return
        }

        VecProtocol.connected = false
        VecBridge.detach()
        client?.disconnect()
        activeServiceName = serviceName

        client = VecClient(
            context = applicationContext,
            serviceName = serviceName,
            onReady = {
                Log.d("VECService","VEC ready for serviceName=$serviceName, sending initial ping")
                VecProtocol.connected = true
                VecBridge.attach { payload ->
                    sendRaw(payload)
                }
                sendPing("hello from android")
                // Boards without an RTC run with a 1970 clock until the time is set. Over
                // Wi-Fi/HTTP that comes ~10 s after Android Auto started, too late e.g. for
                // the proxy's day/night map theme (night_mode = "auto"), so set it here.
                sendRestCall("POST", "/set-time", currentTimeForProxy())
            },
            onBytes = { bytes ->
                handleIncoming(bytes)
            },
            onLog = { message ->
                Log.d("VECService", message)
            },
            onDisconnect = {
                VecProtocol.connected = false
                stopSelf()
            }
        )

        runCatching {
            client?.connect()
        }.onFailure {
            Log.d("VECService", "Connect failed: ${it.javaClass.simpleName}: ${it.message}")
        }
    }

    private fun sendRaw(payload: ByteArray) {
        runCatching {
            client?.send(payload) ?: error("VEC client is null")
        }.onFailure {
            Log.d("VECService", "Send failed: ${it.javaClass.simpleName}: ${it.message}")
        }
    }

    private fun handleIncoming(bytes: ByteArray) {
        if (bytes.size <= 256) {
            Log.d("VECService", "VEC RX raw ${bytes.size} bytes: ${bytes.toHex()}")
        } else {
            Log.d("VECService", "VEC RX raw ${bytes.size} bytes")
        }

        val frame = VecProtocol.decode(bytes)
        if (frame == null) {
            Log.e("VECService", "RX invalid frame len=${bytes.size}")
            return
        }

        VecBridge.onFrame(frame)

        when (frame.opcode) {
            VecProtocol.OP_PONG -> {
                Log.d("VECService", "RX PONG: ${VecProtocol.payloadText(frame)}")
            }

            VecProtocol.OP_STATUS -> {
                Log.d("VECService", "RX STATUS: ${VecProtocol.payloadText(frame)}")
            }

            VecProtocol.OP_ECHO_REPLY -> {
                Log.d("VECService", "RX ECHO_REPLY: ${VecProtocol.payloadText(frame)}")
            }

            VecProtocol.OP_REST_CALL_REPLY -> {
                val status = VecProtocol.parseRestCallStatus(frame)
                if (status != null) {
                    Log.d(
                        "VECService",
                        "RX REST_CALL_REPLY requestId=${status.requestId} status=${status.status}"
                    )
                } else {
                    Log.d("VECService", "RX REST_CALL_REPLY raw: ${VecProtocol.payloadText(frame)}")
                }
            }

            VecProtocol.OP_REST_CALL_RESULT -> {
                val result = VecProtocol.parseRestCallResult(frame)
                if (result != null) {
                    Log.d(
                        "VECService",
                        "RX REST_CALL_RESULT requestId=${result.requestId} payloadLen=${result.payload.length}"
                    )
                } else {
                    Log.d("VECService", "RX REST_CALL_RESULT raw: ${VecProtocol.payloadText(frame)}")
                }
            }

            VecProtocol.OP_ON_TOPIC_EVENT -> {
                val event = VecProtocol.parseTopicEvent(frame)
                if (event != null) {
                    Log.d("VECService", "RX TOPIC_EVENT topic=${event.topic} payload=${event.payload}")
                } else {
                    Log.d("VECService", "RX TOPIC_EVENT raw: ${VecProtocol.payloadText(frame)}")
                }
            }

            VecProtocol.OP_ERROR -> {
                Log.i("VECService", "RX ERROR: ${VecProtocol.payloadText(frame)}")
            }

            else -> {
                Log.i(
                    "VECService",
                    "RX unknown opcode=${VecProtocol.opcodeName(frame.opcode)} payload=${VecProtocol.payloadText(frame)}"
                )
            }
        }
    }

    fun sendPing(text: String = "ping") {
        val packet = VecProtocol.encodeText(VecProtocol.OP_PING, text)
        sendRaw(packet)
    }

    fun sendGetStatus() {
        val packet = VecProtocol.encode(VecProtocol.OP_GET_STATUS)
        sendRaw(packet)
    }

    fun sendEcho(text: String) {
        val packet = VecProtocol.encodeText(VecProtocol.OP_ECHO, text)
        sendRaw(packet)
    }

    fun sendRestCall(method: String, path: String, body: String = "") {
        sendRaw(VecProtocol.encodeRestCall(method, path, body))
    }

    fun subscribeTopic(topic: String) {
        sendRaw(VecProtocol.encodeSubscribeTopic(topic))
    }

    fun unsubscribeTopic(topic: String) {
        sendRaw(VecProtocol.encodeUnsubscribeTopic(topic))
    }

    fun sendScriptEvent(topic: String, payload: String) {
        sendRaw(VecProtocol.encodeScriptEvent(topic, payload))
    }

    override fun onDestroy() {
        Log.d("VECService", "VecService destroyed")
        client?.disconnect()
        VecProtocol.connected = false
        VecBridge.detach()
        client = null
        activeServiceName = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                Constants.NOTIFICATION_CHANNEL_ID,
                getString(R.string.vec_notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            )

            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        return NotificationCompat.Builder(this, Constants.NOTIFICATION_CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setSmallIcon(R.mipmap.ic_launcher_foreground)
            .setOngoing(true)
            .build()
    }
}