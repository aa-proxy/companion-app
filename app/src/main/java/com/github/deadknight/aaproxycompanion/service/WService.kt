package com.github.deadknight.aaproxycompanion.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.facebook.flipper.plugins.network.FlipperOkhttpInterceptor
import com.github.deadknight.aaproxycompanion.car.TrackingService
import com.github.deadknight.aaproxycompanion.car.data.TripAverageStore
import com.github.deadknight.aaproxycompanion.car.vec.Constants
import com.github.deadknight.aaproxycompanion.car.vec.VecBridge
import com.github.deadknight.aaproxycompanion.car.vec.VecService
import com.github.deadknight.aaproxycompanion.process.SimpleForwardProxyWithQueue
import com.github.deadknight.aaproxycompanion.service.apis.SWUpdateApi
import com.github.deadknight.aaproxycompanion.service.apis.VemApi
import com.github.deadknight.aaproxycompanion.service.apis.WebApi
import com.github.deadknight.aaproxycompanion.service.apis.models.SETTINGS_KEYS
import com.github.deadknight.aaproxycompanion.service.apis.ws.WsEventClient
import com.github.deadknight.aaproxycompanion.ui.settings.SettingsCache
import com.github.deadknight.aaproxycompanion.ui.shared.isAndroidAutoProjectionActive
import com.squareup.moshi.JsonClass
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.IOException
import retrofit2.HttpException
import retrofit2.Response
import java.net.ConnectException
import java.net.ProtocolException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.cancellation.CancellationException

const val SERVER_PORT = 9999
const val SERVER_PORT_WS = 9998
const val SERVER_PORT_SWUPDATE = 9997
const val PROXY_PORT = 2402
const val PROXY_PORT_WS = 2401
const val PROXY_PORT_SWUPDATE = 2400
const val INTENT_WIFI_CONNECTED = "com.github.deadknight.aaproxycompanion.WIFI_CONNECTED"
const val INTENT_CONFIG_CONNECTED = "com.github.deadknight.aaproxycompanion.CONFIG_CONNECTED"
const val LOCALHOST = "127.0.0.1"
const val LOCALHOST_URL = "http://127.0.0.1"
const val LOCALHOST_SWUPDATE_URL = "http://127.0.0.1:8080"

sealed class ServiceResult<out T> {
    data class Success<out T>(val value: T): ServiceResult<T>()

    data class GenericError(val code: Int? = null, val error: Throwable? = null): ServiceResult<Nothing>() {
        override fun toString(): String {
            var msg = "Exception $code, ${error?.message}\n\n"
            if (error is HttpException) {
                msg += "TRACE-ID = ${error.response()?.raw()?.headers("TRACE-ID").toString()}\n\n"
                msg += error.response()?.errorBody()?.string().toString()
            }
            return msg
        }
    }

    data object NetworkError: ServiceResult<Nothing>()
}

@JsonClass(generateAdapter = false)
data class Topic(
    val topic: String,
    val event: (String, String) -> Unit
)

private enum class TopicTransport {
    VEC,
    WS,
    NONE
}

private enum class ReverseTunnelUpdate {
    INITIAL,
    HEALTHY_REPLACEMENT,
    DEAD_REPLACEMENT
}

class WService {
    private lateinit var scope: CoroutineScope

    private lateinit var serviceCreator: ServiceCreator
    private lateinit var wifiOnlyServiceCreator: ServiceCreator
    private lateinit var swUpdateServiceCreator: ServiceCreator

    lateinit var vemApi: VemApi
    lateinit var webApi: WebApi
    lateinit var swUpdateApi: SWUpdateApi
    lateinit var wsApi: WsEventClient

    private var tcpRunning = true
    private var tcpRunningWs = true
    private var tcpRunningSwUpdate = true

    private var server: ServerSocket? = null
    private var serverWs: ServerSocket? = null
    private var serverSwUpdate: ServerSocket? = null

    private var proxy: SimpleForwardProxyWithQueue? = null
    private var proxyWs: SimpleForwardProxyWithQueue? = null
    private var proxySwUpdate: SimpleForwardProxyWithQueue? = null

    private val replaySubscriptionsRunning = AtomicBoolean(false)
    private val forceWsReconnectRunning = AtomicBoolean(false)
    private var lastReplaySubscriptionsAt = 0L
    private val wsSubscribedTopicNames = mutableSetOf<String>()

    private var activeTopicTransport = TopicTransport.NONE
    private val vecSubscribedTopicNames = mutableSetOf<String>()

    /*
     * Reverse tunnel model:
     *
     * Rust/device side connects to Android:
     *   HTTP     -> SERVER_PORT = 9999
     *   WS       -> SERVER_PORT_WS = 9998
     *   SWUPDATE -> SERVER_PORT_SWUPDATE = 9997
     *
     * Android Retrofit/OkHttp connects to the local proxy:
     *   HTTP     -> 127.0.0.1:2402
     *   WS       -> 127.0.0.1:2401
     *   SWUPDATE -> 127.0.0.1:2400
     *
     * The proxy forwards local traffic through the current reverse tunnel socket.
     */
    private val currentBackendSocket = AtomicReference<Socket?>(null)
    private val currentBackendSocketWs = AtomicReference<Socket?>(null)
    private val currentBackendSocketSwUpdate = AtomicReference<Socket?>(null)

    /*
     * Do not immediately close duplicate reverse tunnel sockets.
     * Closing duplicates can make Rust tcp_bridge reconnect immediately and create a loop.
     *
     * Keep a tiny parked list. If current dies, promote one parked socket.
     */
    private val parkedBackendSockets = ConcurrentLinkedQueue<Socket>()
    private val parkedBackendSocketsWs = ConcurrentLinkedQueue<Socket>()
    private val parkedBackendSocketsSwUpdate = ConcurrentLinkedQueue<Socket>()

    private val reconnectWsRunning = AtomicBoolean(false)

    private var wsConnected = false
    private val topics = CopyOnWriteArrayList<Topic>()
    private val topicsQueue = CopyOnWriteArrayList<Topic>()
    val topicsLock = Any()

    companion object {
        var mutableErrorState = kotlinx.coroutines.flow.MutableStateFlow("")

        @SuppressLint("StaticFieldLeak")
        private var INSTANCE: WService = WService()

        @Volatile
        private var isInit = false
        var interceptor: FlipperOkhttpInterceptor? = null
        private var testDebug = false
        private var testDebugIp = "192.168.1.166"
        @Volatile
        private var activeBootstrapUrl: String? = null
        private val initMutex = Mutex()
        private val initLock = Any()

        private val bootstrapProbeClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(2, TimeUnit.SECONDS)
                .readTimeout(2, TimeUnit.SECONDS)
                .callTimeout(3, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()
        }

        fun instance(): WService {
            return INSTANCE
        }

        fun getActiveBootstrapUrl(): String? {
            return activeBootstrapUrl
        }

        private fun normalizeBaseUrl(url: String): String {
            val trimmed = url.trim()
            return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
        }

        private fun makeProbeUrl(baseUrl: String, probePath: String): String {
            val normalized = normalizeBaseUrl(baseUrl)
            val cleanPath = probePath.trimStart('/')
            return if (cleanPath.isBlank()) normalized else normalized + cleanPath
        }

        private suspend fun isBootstrapUrlReachable(
            baseUrl: String,
            probePath: String = ""
        ): Boolean {
            return withContext(Dispatchers.IO) {
                try {
                    val request = Request.Builder()
                        .url(makeProbeUrl(baseUrl, probePath))
                        .get()
                        .build()

                    bootstrapProbeClient.newCall(request).execute().use { response ->
                        /*
                         * We only need to know whether the host is reachable.
                         * 401/403/404/405 still prove that the server answered.
                         * 5xx means the backend is unhealthy, so try the next URL.
                         */
                        response.isSuccessful ||
                                response.code in listOf(301, 302, 307, 308, 401, 403, 404, 405)
                    }
                } catch (t: Throwable) {
                    false
                }
            }
        }

        private suspend fun selectReachableBootstrapUrl(
            urls: List<String>,
            probePath: String = ""
        ): String {
            val normalizedUrls = urls
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .map { normalizeBaseUrl(it) }
                .distinct()

            require(normalizedUrls.isNotEmpty()) {
                "At least one bootstrap url is required"
            }

            normalizedUrls.forEach { candidate ->
                if (isBootstrapUrlReachable(candidate, probePath)) {
                    Log.i("WService", "Selected bootstrap url: $candidate")
                    return candidate
                }

                Log.w("WService", "Bootstrap url is not reachable: $candidate")
            }

            val fallback = normalizedUrls.first()
            Log.e("WService", "No reachable bootstrap url found, falling back to first url: $fallback")
            mutableErrorState.value = "No reachable bootstrap url found, falling back to first url: $fallback"
            return fallback
        }

        @SuppressLint("HardwareIds")
        suspend fun init(
            context: Context,
            coroutineScope: CoroutineScope,
            urls: List<String>,
            deviceUrl: String,
            debug: Boolean,
            interceptor: FlipperOkhttpInterceptor? = null,
            force: Boolean = true,
            probePath: String = ""
        ) {
            initMutex.withLock {
                if (!force && isInit) {
                    INSTANCE.scope = coroutineScope
                    INSTANCE.ensureWsAfterClientAttached(coroutineScope)
                    INSTANCE.syncTransports(context, "init")
                    return@withLock
                }

                val selectedUrl = selectReachableBootstrapUrl(
                    urls = urls,
                    probePath = probePath
                )

                init(
                    context = context,
                    coroutineScope = coroutineScope,
                    url = selectedUrl,
                    deviceUrl = deviceUrl,
                    debug = debug,
                    interceptor = interceptor,
                    force = force
                )
            }
        }

        @SuppressLint("HardwareIds")
        fun init(
            context: Context,
            coroutineScope: CoroutineScope,
            url: String,
            deviceUrl: String,
            debug: Boolean,
            interceptor: FlipperOkhttpInterceptor? = null,
            force: Boolean = true
        ) {
            synchronized(initLock) {
                if (!force && isInit) {
                    INSTANCE.scope = coroutineScope
                    INSTANCE.ensureWsAfterClientAttached(coroutineScope)
                    INSTANCE.syncTransports(context, "init")
                    return
                }

                if (force && isInit) {
                    try {
                        INSTANCE.stopServer()
                    } catch (_: Exception) {
                    }
                }
                isInit = true
                INSTANCE.scope = coroutineScope

                testDebug = SettingsCache.getSetting(context, SETTINGS_KEYS.DIRECT_CONNECTION).toBoolean()
                testDebugIp = if (testDebug) {
                    SettingsCache.getSetting(context, SETTINGS_KEYS.DIRECT_CONNECTION_IP) ?: "192.168.1.166"
                } else {
                    "127.0.0.1"
                }

                this.interceptor = interceptor
                activeBootstrapUrl = normalizeBaseUrl(url)

                // Keep Classic BT available as an explicit/on-demand REST fallback only.
                // Do not let it participate in WS/VEC topic transport selection.
                BtBridge.init(coroutineScope)
                BtBridge.setAvailabilityHandler { btReady ->
                    if (btReady) {
                        Log.i("WService", "Classic BT bridge is ready; notifying config/UI retry without switching topic transport")
                        context.applicationContext.sendBroadcast(Intent(INTENT_CONFIG_CONNECTED))
                    } else {
                        Log.i("WService", "Classic BT bridge is not ready")
                    }
                }

                INSTANCE.serviceCreator = ServiceCreator(
                    context,
                    activeBootstrapUrl!!,
                    debug,
                    interceptor,
                    null
                )

                if (testDebug) {
                    /*
                     * Direct mode:
                     * No local reverse tunnel/proxy. Talk to device directly.
                     */
                    INSTANCE.wifiOnlyServiceCreator = ServiceCreator(
                        context,
                        "http://$testDebugIp",
                        debug,
                        interceptor,
                        null
                    )

                    INSTANCE.swUpdateServiceCreator = ServiceCreator(
                        context,
                        "http://$testDebugIp:8080",
                        debug,
                        interceptor,
                        null
                    )

                    context.applicationContext.sendBroadcast(Intent(INTENT_WIFI_CONNECTED))
                } else {
                    /*
                     * Reverse tunnel/proxy mode:
                     * Retrofit base URL must be localhost because requests go to the local proxy.
                     * The proxy then forwards bytes through the reverse tunnel socket to Rust/device side.
                     */
                    val vecInterceptor = VecRoutingInterceptor()
                    INSTANCE.wifiOnlyServiceCreator = ServiceCreator(
                        context,
                        LOCALHOST_URL,
                        debug,
                        interceptor,
                        vecInterceptor,
                        Proxy(
                            Proxy.Type.HTTP,
                            InetSocketAddress(LOCALHOST, PROXY_PORT)
                        )
                    )

                    INSTANCE.swUpdateServiceCreator = ServiceCreator(
                        context,
                        LOCALHOST_SWUPDATE_URL,
                        debug,
                        interceptor,
                        vecInterceptor,
                        Proxy(
                            Proxy.Type.HTTP,
                            InetSocketAddress(LOCALHOST, PROXY_PORT_SWUPDATE)
                        )
                    )
                }

                INSTANCE.vemApi = INSTANCE.serviceCreator.createService(VemApi::class.java)
                INSTANCE.webApi = INSTANCE.wifiOnlyServiceCreator.createService(WebApi::class.java)
                INSTANCE.swUpdateApi = INSTANCE.swUpdateServiceCreator.createService(SWUpdateApi::class.java)

                INSTANCE.wsApi = WsEventClient(
                    context = context,
                    baseUrl = if (testDebug) {
                        SettingsCache.getSetting(context, SETTINGS_KEYS.DIRECT_CONNECTION_IP) ?: "192.168.1.166"
                    } else {
                        "127.0.0.1"
                    },
                    debug = debug,
                    testDebug = testDebug,
                    onEvent = { msg ->
                        if (msg.type == "event") {
                            INSTANCE.dispatchTopicEvent(
                                source = TopicTransport.WS,
                                topic = msg.topic.toString(),
                                payload = msg.payload.toString()
                            )
                        }
                    },
                    onRawMessage = { rawMsg ->
                        Log.d("WSMSG", rawMsg)
                    },
                    onConnected = {
                        synchronized(INSTANCE.topicsLock) {
                            INSTANCE.wsConnected = true
                            INSTANCE.wsSubscribedTopicNames.clear()

                            INSTANCE.topicsQueue.forEach { queued ->
                                val exists = INSTANCE.topics.any {
                                    it.topic == queued.topic && it.event == queued.event
                                }

                                if (!exists) {
                                    INSTANCE.topics.add(queued)
                                }
                            }

                            INSTANCE.topicsQueue.clear()

                            INSTANCE.replayDesiredSubscriptionsLocked("ws_connected")

                            if (TripAverageStore(context).isTrackingEnabled()) {
                                TrackingService.startTracking(context)
                            }
                        }
                    },
                    onDisconnecting = {
                        synchronized(INSTANCE.topicsLock) {
                            INSTANCE.wsConnected = false
                            INSTANCE.wsSubscribedTopicNames.clear()

                            /*INSTANCE.topics.forEach {
                                unsubscribe(it.topic)
                            }

                            INSTANCE.topics.clear()*/
                        }
                    },
                    onDisconnected = {
                        /*
                         * Do not restart all servers/proxies here.
                         *
                         * Direct mode: reconnect wsApi directly.
                         * Proxy mode: wait for the WS reverse tunnel and reconnect wsApi through localhost proxy.
                         */
                        INSTANCE.reconnectWsWhenReady(coroutineScope)
                    },
                    onError = { e ->
                        Log.e("WSMSG", e.toString())
                    }
                )

                VecBridge.setTopicEventHandler { topic, payload ->
                    INSTANCE.dispatchTopicEvent(
                        source = TopicTransport.VEC,
                        topic = topic,
                        payload = payload
                    )
                }

                VecBridge.setAvailabilityHandler { ready ->
                    if (ready) {
                        INSTANCE.scope.launch(Dispatchers.IO) {
                            INSTANCE.switchTopicsToVec("vec_ready")
                        }
                    } else {
                        INSTANCE.scope.launch(Dispatchers.IO) {
                            INSTANCE.switchTopicsToWs("vec_detached")
                        }
                    }
                }

                if (VecBridge.isReady()) {
                    INSTANCE.scope.launch(Dispatchers.IO) {
                        INSTANCE.switchTopicsToVec("vec_already_ready_after_init")
                    }
                }

                INSTANCE.tcpRunning = true
                INSTANCE.tcpRunningWs = true
                INSTANCE.tcpRunningSwUpdate = true
                INSTANCE.reconnectWsRunning.set(false)
                INSTANCE.forceWsReconnectRunning.set(false)

                if (testDebug) {
                    INSTANCE.wsApi.connect()
                    return
                }

                /*
                 * Requires SimpleForwardProxyWithQueue constructor to include:
                 *
                 * private val onBackendSocketFailed: (Socket) -> Unit = {}
                 *
                 * and to call onBackendSocketFailed(backend) when backend read/write fails.
                 */
                INSTANCE.proxy = SimpleForwardProxyWithQueue(
                    listenPort = PROXY_PORT,
                    queueCapacity = 20,
                    onBackendSocketFailed = { socket ->
                        INSTANCE.clearTunnelIfSame(
                            socket = socket,
                            current = INSTANCE.currentBackendSocket,
                            parked = INSTANCE.parkedBackendSockets,
                            name = "HTTP"
                        )
                    }
                )

                INSTANCE.proxyWs = SimpleForwardProxyWithQueue(
                    listenPort = PROXY_PORT_WS,
                    queueCapacity = 20,
                    onBackendSocketFailed = { socket ->
                        val wasCurrent = INSTANCE.clearTunnelIfSame(
                            socket = socket,
                            current = INSTANCE.currentBackendSocketWs,
                            parked = INSTANCE.parkedBackendSocketsWs,
                            name = "WS"
                        )

                        if (wasCurrent) {
                            INSTANCE.forceReconnectWs("ws_backend_socket_failed")
                        } else {
                            Log.d("WService", "WS backend failure was for a non-current tunnel; keeping current WS connection")
                        }
                    }
                )

                INSTANCE.proxySwUpdate = SimpleForwardProxyWithQueue(
                    listenPort = PROXY_PORT_SWUPDATE,
                    queueCapacity = 5,
                    onBackendSocketFailed = { socket ->
                        INSTANCE.clearTunnelIfSame(
                            socket = socket,
                            current = INSTANCE.currentBackendSocketSwUpdate,
                            parked = INSTANCE.parkedBackendSocketsSwUpdate,
                            name = "SWUPDATE"
                        )
                    }
                )

                INSTANCE.runTcpForwarder(context, coroutineScope)
                INSTANCE.runTcpForwarderWs(coroutineScope)
                INSTANCE.runTcpForwarderSwUpdate(coroutineScope)
            }
        }

        suspend fun <T> callRestPreferVec(
            method: String,
            path: String,
            body: String = "",
            parseVec: (VecBridge.VecHttpResult) -> T,
            httpFallback: suspend () -> Response<T>,
        ): ServiceResult<T> {
            return if (VecBridge.isReady()) {
                try {
                    val result = VecBridge.restCall(method, path, body)

                    if (result.ok && result.status in 200..299) {
                        ServiceResult.Success(parseVec(result))
                    } else {
                        ServiceResult.GenericError(result.status, Throwable(result.error ?: "VEC REST failed status=${result.status}"))
                    }
                } catch (t: Throwable) {
                    ServiceResult.GenericError(500, t)
                }
            } else {
                call {
                    httpFallback()
                }
            }
        }

        suspend fun <T> call(
            errorHandled: Boolean = false,
            apiCall: suspend () -> Response<T>
        ): ServiceResult<T> {
            return call(Dispatchers.IO, errorHandled, apiCall)
        }

        suspend fun <T> call(
            dispatcher: CoroutineDispatcher,
            errorHandled: Boolean = false,
            apiCall: suspend () -> Response<T>
        ): ServiceResult<T> {
            return withContext(dispatcher) {
                try {
                    val res = apiCall.invoke()

                    if (!res.isSuccessful) {
                        throw HttpException(res)
                    }

                    withContext(Dispatchers.Main) {
                        @Suppress("UNCHECKED_CAST")
                        ServiceResult.Success(res.body() as T)
                    }
                } catch (throwable: Throwable) {
                    if (throwable is CancellationException) {
                        ServiceResult.GenericError(null, null)
                    } else if (isMalformedNoContentResponse(throwable)) {
                        Log.w(
                            "WService",
                            "HTTP returned malformed no-content response; treating it as successful empty response instead of network failure: ${throwable.message}"
                        )
                        withContext(Dispatchers.Main) {
                            @Suppress("UNCHECKED_CAST")
                            ServiceResult.Success(null as T)
                        }
                    } else {
                        val ret = when (throwable) {
                            is ConnectException, is IOException -> {
                                withContext(Dispatchers.Main) {
                                    ServiceResult.NetworkError
                                }
                            }

                            is HttpException -> {
                                val code = throwable.code()
                                withContext(Dispatchers.Main) {
                                    ServiceResult.GenericError(code, throwable)
                                }
                            }

                            else -> {
                                withContext(Dispatchers.Main) {
                                    ServiceResult.GenericError(null, throwable)
                                }
                            }
                        }

                        if (!errorHandled) {
                            handleError(throwable)
                        }

                        ret
                    }
                }
            }
        }

        private fun isMalformedNoContentResponse(throwable: Throwable): Boolean {
            if (throwable !is ProtocolException) {
                return false
            }

            val message = throwable.message.orEmpty()
            return message.contains("HTTP 204 had non-zero Content-Length", ignoreCase = true) ||
                    message.contains("HTTP 205 had non-zero Content-Length", ignoreCase = true)
        }

        private fun generateAndSendError(throwable: Throwable) {
            if (throwable is HttpException) {
                try {
                    var msg = "Exception ${throwable.code()}, ${throwable.message}\n\n"
                    msg += throwable.response()?.errorBody()?.string().toString()
                    msg += "\n"
                    msg += throwable.stackTraceToString()
                    mutableErrorState.value = msg
                } catch (_: Exception) {
                    var msg = throwable.toString()
                    msg += "\n"
                    msg += throwable.stackTraceToString()
                    mutableErrorState.value = msg
                }
            } else {
                var msg = throwable.toString()
                msg += "\n"
                msg += throwable.stackTraceToString()
                mutableErrorState.value = msg
            }
        }

        private fun handleError(throwable: Throwable?) {
            throwable?.let {
                generateAndSendError(it)
            }
        }
    }

    private fun replayDesiredSubscriptions(reason: String) {
        synchronized(topicsLock) {
            replayDesiredSubscriptionsLocked(reason)
        }
    }

    private fun replayDesiredSubscriptionsLocked(reason: String) {
        val distinctTopics = desiredTopicNamesLocked()

        Log.d(
            "WService",
            "Replaying ${distinctTopics.size} subscriptions. reason=$reason topics=$distinctTopics vec=${VecBridge.isReady()} wsConnected=$wsConnected"
        )

        distinctTopics.forEach { topic ->
            ensureTopicSubscribedLocked(topic)
        }
    }

    private fun ensureWsAfterClientAttached(scope: CoroutineScope) {
        this.scope = scope

        if (testDebug) {
            if (!wsConnected) {
                Log.d("WService", "Already initialized, direct mode: reconnecting wsApi")
                wsApi.connect()
            } else {
                replayDesiredSubscriptions("client_attached_direct")
            }
            return
        }

        Log.d("WService", "Already initialized, proxy mode: ensuring WS connection")

        if (wsConnected) {
            replayDesiredSubscriptions("client_attached_proxy")
        } else {
            reconnectWsWhenReady(scope)
        }
    }

    fun syncTransports(context: Context,
                       reason: String) {
        if (!this::scope.isInitialized) return

        scope.launch(Dispatchers.IO) {
            val aaActive = context.isAndroidAutoProjectionActive()

            Log.d("WService", "syncTransports reason=$reason aaActive=$aaActive")

            if (!aaActive) {
                return@launch
            }

            val serviceIntent = Intent(context, VecService::class.java).apply {
                action = Constants.ACTION_START
                putExtra(Constants.EXTRA_SERVICE_NAME, Constants.DEFAULT_SERVICE_NAME)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }

            if (VecBridge.isReady()) {
                switchTopicsToVec("aa_active_$reason")
            } else {
                switchTopicsToWs("aa_active_$reason")
            }

            if (!wsConnected) {
                reconnectWsWhenReady(scope)
            }

            replayDesiredSubscriptions("aa_active_$reason")
        }
    }

    private fun runTcpForwarder(
        context: Context,
        coroutineScope: CoroutineScope
    ): Boolean {
        proxy?.start { currentBackendSocket.get() }

        try {
            server = ServerSocket(SERVER_PORT)
        } catch (ex: Exception) {
            Log.e("WService", "Failed to start HTTP reverse tunnel server: ${ex.message}")
            return false
        }

        coroutineScope.launch(Dispatchers.IO) {
            while (tcpRunning) {
                val client = try {
                    server?.accept()
                } catch (ex: Exception) {
                    return@launch
                }

                //Log.d("WService", "Client connected: ${client?.inetAddress?.hostAddress}")

                client?.let {
                    val tunnelUpdate = configureReplaceableReverseTunnelSocket(
                        socket = it,
                        current = currentBackendSocket,
                        parked = parkedBackendSockets,
                        name = "HTTP"
                    )

                    if (tunnelUpdate != ReverseTunnelUpdate.HEALTHY_REPLACEMENT) {
                        context.applicationContext.sendBroadcast(Intent(INTENT_WIFI_CONNECTED))
                    }
                }
            }
        }

        return true
    }

    private fun runTcpForwarderWs(coroutineScope: CoroutineScope): Boolean {
        proxyWs?.start { currentBackendSocketWs.get() }

        try {
            serverWs = ServerSocket(SERVER_PORT_WS)
        } catch (ex: Exception) {
            Log.e("WService", "Failed to start WS reverse tunnel server: ${ex.message}")
            return false
        }

        coroutineScope.launch(Dispatchers.IO) {
            while (tcpRunningWs) {
                val client = try {
                    serverWs?.accept()
                } catch (ex: Exception) {
                    return@launch
                }

                //Log.d("WService", "WS Client connected: ${client?.inetAddress?.hostAddress}")

                client?.let {
                    val tunnelUpdate = configureWsReverseTunnelSocket(it)

                    if (
                        tunnelUpdate == ReverseTunnelUpdate.DEAD_REPLACEMENT ||
                        (tunnelUpdate == ReverseTunnelUpdate.INITIAL && wsConnected)
                    ) {
                        forceReconnectWs("replaced_failed_ws_tunnel")
                    } else if (!wsConnected) {
                        reconnectWsWhenReady(coroutineScope)
                    }
                }
            }
        }

        return true
    }

    private fun runTcpForwarderSwUpdate(coroutineScope: CoroutineScope): Boolean {
        proxySwUpdate?.start { currentBackendSocketSwUpdate.get() }

        try {
            serverSwUpdate = ServerSocket(SERVER_PORT_SWUPDATE)
        } catch (ex: Exception) {
            Log.e("WService", "Failed to start SWUPDATE reverse tunnel server: ${ex.message}")
            return false
        }

        coroutineScope.launch(Dispatchers.IO) {
            while (tcpRunningSwUpdate) {
                val client = try {
                    serverSwUpdate?.accept()
                } catch (ex: Exception) {
                    return@launch
                }

                //Log.d("WService", "SWUpdate Client connected: ${client?.inetAddress?.hostAddress}")

                client?.let {
                    configureReplaceableReverseTunnelSocket(
                        socket = it,
                        current = currentBackendSocketSwUpdate,
                        parked = parkedBackendSocketsSwUpdate,
                        name = "SWUPDATE"
                    )
                }
            }
        }

        return true
    }

    private suspend fun waitIfParkedFull(
        parked: ConcurrentLinkedQueue<Socket>,
        name: String,
        maxParked: Int = 2,
        shouldRun: () -> Boolean
    ) {
        while (shouldRun() && activeSocketCount(parked) >= maxParked) {
            //Log.w("WService", "$name parked tunnel list full; delaying accept to avoid reconnect storm")
            delay(1000)
        }
    }

    private fun configureReverseTunnelSocket(
        socket: Socket,
        current: AtomicReference<Socket?>,
        parked: ConcurrentLinkedQueue<Socket>,
        name: String,
        maxParked: Int = 2
    ): Boolean {
        try {
            socket.tcpNoDelay = true
            socket.keepAlive = true
            socket.soTimeout = 0
        } catch (e: Exception) {
            Log.d("WService", "Failed to set $name socket options: ${e.message}")
        }

        if (current.compareAndSet(null, socket)) {
            Log.d("WService", "$name tunnel connected current=${socket.remoteSocketAddress}")
            return true
        }

        val existing = current.get()
        if (existing === socket) {
            return false
        }

        if (activeSocketCount(parked) < maxParked) {
            parked.offer(socket)
            Log.d(
                "WService",
                "$name tunnel duplicate parked socket=${socket.remoteSocketAddress}, parked=${activeSocketCount(parked)}"
            )
        } else {
            Log.w("WService", "$name duplicate overflow; closing newest duplicate ${socket.remoteSocketAddress}")
            try { socket.close() } catch (_: Exception) {}
        }

        return false
    }

    private fun configureReplaceableReverseTunnelSocket(
        socket: Socket,
        current: AtomicReference<Socket?>,
        parked: ConcurrentLinkedQueue<Socket>,
        name: String,
        maxParked: Int = 2
    ): ReverseTunnelUpdate {
        try {
            socket.tcpNoDelay = true
            socket.keepAlive = true
            socket.soTimeout = 0
        } catch (e: Exception) {
            Log.d("WService", "Failed to set $name socket options: ${e.message}")
        }

        val previous = current.getAndSet(socket)

        if (previous == null) {
            Log.d("WService", "$name tunnel connected current=${socket.remoteSocketAddress}")
            return ReverseTunnelUpdate.INITIAL
        }

        if (previous === socket) {
            return ReverseTunnelUpdate.HEALTHY_REPLACEMENT
        }

        val previousWasDead = isSocketDead(previous)

        /*
         * HTTP/SWUPDATE are also reverse tunnels.
         * If aa-proxy-rs restarts, the new tunnel must become current immediately.
         *
         * Do not close previous immediately unless the parked list is full, because aggressive
         * close caused Rust tcp_bridge reconnect loops before.
         */
        if (!previousWasDead && activeSocketCount(parked) < maxParked) {
            parked.offer(previous)
        } else {
            try {
                previous.close()
            } catch (_: Exception) {
            }
        }

        /*Log.w(
            "WService",
            "$name tunnel replaced old=${previous.remoteSocketAddress} new=${socket.remoteSocketAddress}"
        )*/

        return if (previousWasDead) {
            ReverseTunnelUpdate.DEAD_REPLACEMENT
        } else {
            ReverseTunnelUpdate.HEALTHY_REPLACEMENT
        }
    }

    private fun configureWsReverseTunnelSocket(socket: Socket): ReverseTunnelUpdate {
        try {
            socket.tcpNoDelay = true
            socket.keepAlive = true
            socket.soTimeout = 0
        } catch (e: Exception) {
            Log.d("WService", "Failed to set WS socket options: ${e.message}")
        }

        val previous = currentBackendSocketWs.getAndSet(socket)

        if (previous == null) {
            Log.d("WService", "WS tunnel connected current=${socket.remoteSocketAddress}")
            return ReverseTunnelUpdate.INITIAL
        }

        if (previous === socket) {
            return ReverseTunnelUpdate.HEALTHY_REPLACEMENT
        }

        val previousWasDead = isSocketDead(previous)

        /*
         * WS is special:
         * A new WS reverse tunnel usually means aa-proxy-rs restarted/reconnected.
         * Make the newest tunnel current immediately. Reconnect only if the old tunnel was dead.
         */
        if (!previousWasDead && activeSocketCount(parkedBackendSocketsWs) < 2) {
            parkedBackendSocketsWs.offer(previous)
        } else {
            try {
                previous.close()
            } catch (_: Exception) {
            }
        }

        Log.w(
            "WService",
            "WS tunnel replaced old=${previous.remoteSocketAddress} new=${socket.remoteSocketAddress}"
        )

        return if (previousWasDead) {
            ReverseTunnelUpdate.DEAD_REPLACEMENT
        } else {
            ReverseTunnelUpdate.HEALTHY_REPLACEMENT
        }
    }

    private fun isSocketDead(socket: Socket): Boolean {
        return socket.isClosed || socket.isInputShutdown || socket.isOutputShutdown
    }

    private fun forceReconnectWs(reason: String) {
        if (!forceWsReconnectRunning.compareAndSet(false, true)) {
            Log.d("WService", "WS force reconnect already running. reason=$reason")
            return
        }

        scope.launch(Dispatchers.IO) {
            try {
                Log.w("WService", "Forcing WS reconnect. reason=$reason")

                synchronized(topicsLock) {
                    wsConnected = false
                    wsSubscribedTopicNames.clear()
                }

                try {
                    wsApi.disconnect()
                } catch (_: Exception) {
                }

                delay(250)

                reconnectWsWhenReady(scope)
            } finally {
                forceWsReconnectRunning.set(false)
            }
        }
    }

    private fun clearTunnelIfSame(
        socket: Socket,
        current: AtomicReference<Socket?>,
        parked: ConcurrentLinkedQueue<Socket>,
        name: String
    ): Boolean {
        val wasCurrent = current.compareAndSet(socket, null)

        if (wasCurrent) {
            Log.w("WService", "$name tunnel cleared current=${socket.remoteSocketAddress}")
        } else {
            parked.remove(socket)
            Log.w("WService", "$name parked tunnel failed/removed socket=${socket.remoteSocketAddress}")
        }

        try {
            socket.close()
        } catch (_: Exception) {
        }

        promoteParkedTunnel(
            current = current,
            parked = parked,
            name = name
        )

        return wasCurrent
    }

    private fun promoteParkedTunnel(
        current: AtomicReference<Socket?>,
        parked: ConcurrentLinkedQueue<Socket>,
        name: String
    ) {
        while (true) {
            val candidate = parked.poll() ?: return

            if (candidate.isClosed) {
                continue
            }

            if (current.compareAndSet(null, candidate)) {
                Log.d("WService", "$name parked tunnel promoted current=${candidate.remoteSocketAddress}")
                return
            }

            parked.offer(candidate)
            return
        }
    }

    private fun activeSocketCount(queue: ConcurrentLinkedQueue<Socket>): Int {
        queue.removeIf { it.isClosed }

        var count = 0
        queue.forEach {
            if (!it.isClosed) {
                count++
            }
        }

        return count
    }

    private fun reconnectWsWhenReady(coroutineScope: CoroutineScope) {
        if (!reconnectWsRunning.compareAndSet(false, true)) {
            return
        }

        coroutineScope.launch(Dispatchers.IO) {
            try {
                while (true) {
                    if (testDebug) {
                        Log.d("WService", "Direct mode: connecting wsApi")
                        if (!wsConnected) {
                            Log.d("WService", "WS tunnel exists; connecting wsApi")
                            wsApi.connect()
                        }
                        return@launch
                    }

                    if (!tcpRunningWs) {
                        return@launch
                    }

                    val socket = currentBackendSocketWs.get()

                    if (socket != null && !socket.isClosed) {
                        if (!wsConnected) {
                            Log.d("WService", "WS tunnel exists; connecting wsApi")
                            wsApi.connect()
                        }

                        return@launch
                    }

                    Log.d("WService", "Waiting for WS tunnel before connecting wsApi")
                    delay(1000)
                }
            } finally {
                reconnectWsRunning.set(false)
            }
        }
    }

    private fun closeSocketRef(ref: AtomicReference<Socket?>) {
        val socket = ref.getAndSet(null)

        try {
            socket?.close()
        } catch (_: Exception) {
        }
    }

    private fun closeSocketQueue(queue: ConcurrentLinkedQueue<Socket>) {
        while (true) {
            val socket = queue.poll() ?: break

            try {
                socket.close()
            } catch (_: Exception) {
            }
        }
    }

    fun stopServer() {
        tcpRunning = false
        tcpRunningWs = false
        tcpRunningSwUpdate = false

        reconnectWsRunning.set(false)
        forceWsReconnectRunning.set(false)
        replaySubscriptionsRunning.set(false)

        try {
            server?.close()
        } catch (_: Exception) {
        }

        try {
            serverWs?.close()
        } catch (_: Exception) {
        }

        try {
            serverSwUpdate?.close()
        } catch (_: Exception) {
        }

        try {
            proxy?.stop()
        } catch (_: Exception) {
        }

        try {
            proxyWs?.stop()
        } catch (_: Exception) {
        }

        try {
            proxySwUpdate?.stop()
        } catch (_: Exception) {
        }

        try {
            wsApi.disconnect()
        } catch (_: Exception) {
        }

        closeSocketRef(currentBackendSocket)
        closeSocketRef(currentBackendSocketWs)
        closeSocketRef(currentBackendSocketSwUpdate)

        closeSocketQueue(parkedBackendSockets)
        closeSocketQueue(parkedBackendSocketsWs)
        closeSocketQueue(parkedBackendSocketsSwUpdate)
    }

    fun hasConnection(): Boolean {
        if (testDebug) {
            return true
        }

        if (VecBridge.isReady()) {
            return true
        }

        // Classic BT is not a topic/event transport, but it is a valid REST fallback.
        // Allow config/status screens to issue the normal HTTP request so
        // VecRoutingInterceptor can route it through BtBridge when WS/HTTP tunnel is absent.
        if (BtBridge.isReady()) {
            return true
        }

        val socket = currentBackendSocket.get()
        return socket != null && !socket.isClosed
    }

    private fun dispatchTopicEvent(
        source: TopicTransport,
        topic: String,
        payload: String
    ) {
        synchronized(topicsLock) {
            if (VecBridge.isReady() && source == TopicTransport.WS) {
                Log.d("WService", "Ignoring WS topic event because VEC is active topic=$topic")
                return
            }

            topics
                .filter { it.topic == topic }
                .forEach { topicEntry ->
                    try {
                        topicEntry.event.invoke(topic, payload)
                    } catch (t: Throwable) {
                        Log.e("WService", "Topic callback failed topic=$topic", t)
                    }
                }
        }
    }

    private fun ensureTopicSubscribedLocked(topic: String) {
        if (VecBridge.isReady()) {
            activeTopicTransport = TopicTransport.VEC

            // VEC aktifken bu topic WS tarafında açıksa kapat.
            // Böylece duplicate event veya gereksiz WS traffic kalmaz.
            if (wsSubscribedTopicNames.remove(topic) && wsConnected) {
                runCatching {
                    wsApi.unsubscribe(topic)
                }.onFailure {
                    Log.i("WService", "WS unsubscribe failed while preferring VEC topic=$topic", it)
                }
            }

            if (vecSubscribedTopicNames.add(topic)) {
                runCatching {
                    VecBridge.subscribeTopic(topic)
                }.onFailure {
                    Log.e("WService", "VEC subscribe failed topic=$topic", it)
                }
            }

            return
        }

        activeTopicTransport = TopicTransport.WS

        // VEC hazır değilken local state temiz olsun.
        vecSubscribedTopicNames.remove(topic)

        if (wsConnected) {
            if (wsSubscribedTopicNames.add(topic)) {
                wsApi.subscribe(topic)
            }
        } else {
            reconnectWsWhenReady(scope)
        }
    }

    fun subscribeTopic(topic: String, onEvent: (String, String) -> Unit): Topic {
        synchronized(topicsLock) {
            val existing = topics.firstOrNull {
                it.topic == topic && it.event == onEvent
            }

            val topicEntry = existing ?: Topic(topic, onEvent).also {
                topics.add(it)
            }

            ensureTopicSubscribedLocked(topic)

            return topicEntry
        }
    }

    fun unsubscribeTopic(topic: Topic) {
        synchronized(INSTANCE.topicsLock) {
            topics.remove(topic)
            topicsQueue.remove(topic)

            val stillNeeded = topics.any { it.topic == topic.topic }

            if (stillNeeded) {
                return
            }

            if (vecSubscribedTopicNames.remove(topic.topic)) {
                if (VecBridge.isReady()) {
                    runCatching {
                        VecBridge.unsubscribeTopic(topic.topic)
                    }.onFailure {
                        Log.e("WService", "VEC unsubscribe failed topic=${topic.topic}", it)
                    }
                }
            }

            if (wsSubscribedTopicNames.remove(topic.topic)) {
                if (wsConnected) {
                    runCatching {
                        wsApi.unsubscribe(topic.topic)
                    }.onFailure {
                        Log.e("WService", "WS unsubscribe failed topic=${topic.topic}", it)
                    }
                }
            }
        }
    }

    private fun desiredTopicNamesLocked(): List<String> {
        return topics
            .map { it.topic }
            .distinct()
    }

    private fun switchTopicsToVec(reason: String) {
        synchronized(topicsLock) {
            val desired = desiredTopicNamesLocked()

            Log.d("WService", "Switching topics to VEC. reason=$reason topics=$desired")

            activeTopicTransport = TopicTransport.VEC

            // WS tarafındaki server subscription'ları kapat.
            if (wsConnected) {
                wsSubscribedTopicNames.toList().forEach { topic ->
                    runCatching {
                        wsApi.unsubscribe(topic)
                    }.onFailure {
                        Log.i("WService", "WS unsubscribe failed while switching to VEC topic=$topic", it)
                    }
                }
            }
            wsSubscribedTopicNames.clear()

            // VEC tarafına subscribe et.
            desired.forEach { topic ->
                if (vecSubscribedTopicNames.add(topic)) {
                    runCatching {
                        VecBridge.subscribeTopic(topic)
                    }.onFailure {
                        Log.i("WService", "VEC subscribe failed topic=$topic", it)
                    }
                }
            }
        }
    }

    private fun switchTopicsToWs(reason: String) {
        synchronized(topicsLock) {
            val desired = desiredTopicNamesLocked()

            Log.d("WService", "Switching topics to WS. reason=$reason topics=$desired")

            activeTopicTransport = TopicTransport.WS
            vecSubscribedTopicNames.clear()

            if (!wsConnected) {
                reconnectWsWhenReady(scope)
                return
            }

            desired.forEach { topic ->
                if (wsSubscribedTopicNames.add(topic)) {
                    wsApi.subscribe(topic)
                }
            }
        }
    }
}