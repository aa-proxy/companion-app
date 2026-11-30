package com.github.deadknight.aaproxycompanion.service.apis.ws

import android.content.Context
import android.util.Log
import com.chuckerteam.chucker.api.ChuckerInterceptor
import com.chuckerteam.chucker.api.ExtendedChuckerCollector
import com.chuckerteam.chucker.api.RetentionManager
import com.chuckerteam.chucker.api.WebSocketWrapper
import com.github.deadknight.aaproxycompanion.BuildConfig
import com.github.deadknight.aaproxycompanion.service.PROXY_PORT_WS
import com.github.deadknight.aaproxycompanion.service.SerializerMoshi
import com.github.deadknight.aaproxycompanion.service.apis.models.ScriptEventMessage
import com.github.deadknight.aaproxycompanion.service.apis.models.ServerWsMessage
import com.github.deadknight.aaproxycompanion.service.apis.models.SubscribeMessage
import com.github.deadknight.aaproxycompanion.service.apis.models.UnsubscribeMessage
import com.github.deadknight.aaproxycompanion.ui.shared.fromJson
import com.github.deadknight.aaproxycompanion.ui.shared.toJson
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

class WsEventClient(
    private val context: Context,
    private val baseUrl: String,
    private val debug: Boolean,
    private val testDebug: Boolean,
    private val onEvent: WsEventClient.(ServerWsMessage) -> Unit,
    private val onRawMessage: WsEventClient.(String) -> Unit = {},
    private val onConnected: WsEventClient.() -> Unit = {},
    private val onDisconnecting: WsEventClient.() -> Unit = {},
    private val onDisconnected: WsEventClient.() -> Unit = {},
    private val onError: WsEventClient.(Throwable) -> Unit = {}
) {
    private var collector: ExtendedChuckerCollector? = null
    private var webSocket: WebSocket? = null

    fun connect() {
        val wsUrl = toWsUrl(baseUrl)
        val request = Request.Builder()
            .url(
                if (testDebug)
                    "$wsUrl/ws"
                else
                    "$wsUrl:$PROXY_PORT_WS/ws"
            )
            .build()

        val builder = OkHttpClient.Builder()
            .retryOnConnectionFailure(true)

        if (BuildConfig.DEBUG) {
            collector = ExtendedChuckerCollector(
                context = context,
                showNotification = true,
                retentionPeriod = RetentionManager.Period.ONE_HOUR
            )

            @Suppress("MagicNumber")
            val chuckerInterceptor = ChuckerInterceptor.Builder(context)
                .collector(collector!!)
                .maxContentLength(250_000L)
                .redactHeaders(
                    setOf(
                        "Authorization",
                        "Cookie",
                        "Set-Cookie",
                        "X-Companion-Id",
                        "X-Companion-Challenge",
                        "X-Companion-Signature"
                    )
                )
                .skipPaths("anything")
                .alwaysReadResponseBody(false)
                .build()

            builder
                // Add a ChuckerInterceptor instance to your OkHttp client as an application or a network interceptor.
                // Learn more about interceptor types here – https://square.github.io/okhttp/interceptors.
                // "activeForType" is needed only in this sample to control it from the UI.
                .addInterceptor(chuckerInterceptor)
                .addNetworkInterceptor(chuckerInterceptor)
            //builder.addInterceptor(ChuckerInterceptor(context))
        }

        val client = builder.build()

        val wsListener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                onConnected()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                onRawMessage(text)

                runCatching {
                    SerializerMoshi.moshiKotlin.fromJson(ServerWsMessage::class.java, text)
                }.onSuccess { msg ->
                    onEvent(msg)
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                onDisconnecting()
                webSocket.close(code, reason)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                onDisconnected()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                onError(t)
            }
        }
        webSocket = if (BuildConfig.DEBUG)
            WebSocketWrapper(client, collector!!).newWrappedWebSocket(
                request.url.toString(),
                wsListener
            )
        else
            client.newWebSocket(request, wsListener)
    }

    fun subscribe(topic: String): Boolean {
        val msg = SubscribeMessage(topic = topic)
        return send(SerializerMoshi.moshiKotlin.toJson(SubscribeMessage::class.java, msg))
    }

    fun unsubscribe(topic: String): Boolean {
        val msg = UnsubscribeMessage(topic = topic)
        return send(SerializerMoshi.moshiKotlin.toJson(UnsubscribeMessage::class.java, msg))
    }

    fun scriptEvent(topic: String, payload: String): Boolean {
        val msg = ScriptEventMessage(topic = topic, payload = payload)
        return send(SerializerMoshi.moshiKotlin.toJson(ScriptEventMessage::class.java, msg))
    }

    fun send(rawJson: String): Boolean {
        Log.d("WSMSG", rawJson)
        val result = webSocket?.send(rawJson)
        if(result == false)
        {
            onDisconnected()
        }
        return result == true
    }

    fun disconnect(code: Int = 1000, reason: String = "client disconnect") {
        webSocket?.close(code, reason)
        webSocket = null
    }

    private fun toWsUrl(base: String): String {
        return when {
            base.startsWith("https://") -> base.replaceFirst("https://", "wss://")
            base.startsWith("http://") -> base.replaceFirst("http://", "ws://")
            base.startsWith("wss://") || base.startsWith("ws://") -> base
            else -> "ws://$base"
        }.trimEnd('/')
    }
}