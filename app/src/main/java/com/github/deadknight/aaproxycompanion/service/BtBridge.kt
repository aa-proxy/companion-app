package com.github.deadknight.aaproxycompanion.service

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Base64
import android.util.Log
import com.github.deadknight.aaproxycompanion.MainActivity
import com.github.deadknight.aaproxycompanion.service.apis.models.SETTINGS_KEYS
import com.github.deadknight.aaproxycompanion.ui.settings.SettingsCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.io.IOException
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

object BtBridge {
    private const val TAG = "BtBridge"
    private const val VERSION: Byte = 0x01

    private const val OP_PING: Byte = 0x02
    private const val OP_GET_STATUS: Byte = 0x03
    private const val OP_REST_CALL_SYNC: Byte = 0x06
    private const val OP_SUBSCRIBE_TOPIC_EVENT: Byte = 0x07
    private const val OP_UNSUBSCRIBE_TOPIC_EVENT: Byte = 0x08
    private const val OP_AUTH_STATUS: Byte = 0x0A
    private const val OP_AUTH_RESPONSE: Byte = 0x0B
    private const val OP_AUTH_SET_TOKEN: Byte = 0x0C

    private const val OP_PONG: Byte = 0x81.toByte()
    private const val OP_STATUS: Byte = 0x82.toByte()
    private const val OP_REST_CALL_RESULT: Byte = 0x86.toByte()
    private const val OP_ON_TOPIC_EVENT: Byte = 0x87.toByte()
    private const val OP_AUTH_STATUS_REPLY: Byte = 0x8A.toByte()
    private const val OP_AUTH_OK: Byte = 0x8B.toByte()
    private const val OP_ERROR: Byte = 0xFF.toByte()

    private val COMPANION_UUID: UUID = UUID.fromString("3f0d2c8e-7e7e-4f38-8c98-6a7a4d94c001")
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb")

    private const val COMPANION_RFCOMM_CHANNEL = 23
    private const val COMPANION_SPP_RFCOMM_CHANNEL = 24
    private const val AUTH_CONTEXT = "aa-proxy-companion-bt-auth-v1"
    private const val AUTH_TOKEN_BYTES = 32
    private const val MAX_FRAME_LEN = 8 * 1024 * 1024

    sealed class BtAuthUiState {
        object Idle : BtAuthUiState()
        object Provisioning : BtAuthUiState()
        object Authenticated : BtAuthUiState()
        data class SetupRequired(val deviceName: String?, val deviceAddress: String) : BtAuthUiState()
        data class Failed(val message: String) : BtAuthUiState()
    }

    private class AuthProvisionedReconnectException : IOException(
        "BT auth token was provisioned; reconnect required before continuing"
    )

    data class BtHttpResult(
        val ok: Boolean,
        val status: Int,
        val headers: Map<String, String> = emptyMap(),
        val body: String? = null,
        val bodyBytes: ByteArray = ByteArray(0),
        val error: String? = null,
    )

    private data class Frame(
        val op: Byte,
        val requestId: Long,
        val payload: ByteArray,
    )

    private val ready = AtomicBoolean(false)
    private val connecting = AtomicBoolean(false)
    private val requestIds = AtomicLong(1)
    private val pending = ConcurrentHashMap<Long, kotlinx.coroutines.CompletableDeferred<Frame>>()
    private val writerQueue = Channel<Frame>(Channel.UNLIMITED)
    private val subscribedTopics = ConcurrentHashMap.newKeySet<String>()
    private val connectionGeneration = AtomicLong(0L)

    @Volatile private var socket: BluetoothSocket? = null
    @Volatile private var output: BufferedOutputStream? = null
    @Volatile private var availabilityHandler: ((Boolean) -> Unit)? = null
    @Volatile private var topicHandler: ((String, String) -> Unit)? = null
    @Volatile private var scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var readerJob: Job? = null
    @Volatile private var writerJob: Job? = null
    @Volatile private var lastDeviceSelectionRequestAt: Long = 0L
    private val deviceSelectionVisible = AtomicBoolean(false)
    private val _authUiState = MutableStateFlow<BtAuthUiState>(BtAuthUiState.Idle)
    val authUiState = _authUiState.asStateFlow()

    fun init(coroutineScope: CoroutineScope) {
        scope = coroutineScope
    }

    fun isReady(): Boolean = ready.get()

    fun hasConfiguredDevice(context: Context): Boolean {
        return !SettingsCache.getSetting(context.applicationContext, SETTINGS_KEYS.AA_PROXY_RS_BT_MAC)
            ?.trim()
            .isNullOrEmpty()
    }

    fun setDeviceSelectionScreenVisible(visible: Boolean) {
        deviceSelectionVisible.set(visible)
    }

    fun isBtSetupSkipped(context: Context): Boolean {
        return SettingsCache.getSetting(context.applicationContext, SETTINGS_KEYS.COMPANION_BT_SETUP_SKIPPED)
            ?.equals("true", ignoreCase = true) == true
    }

    fun resetAuthUiState() {
        _authUiState.value = BtAuthUiState.Idle
    }

    fun setBtSetupSkipped(context: Context, skipped: Boolean) {
        SettingsCache.setSetting(context.applicationContext, SETTINGS_KEYS.COMPANION_BT_SETUP_SKIPPED, skipped.toString())
        if (skipped) resetAuthUiState()
    }

    fun clearBtSetupSkipped(context: Context) {
        setBtSetupSkipped(context, false)
    }

    fun requestDeviceSelection(context: Context) {
        val appContext = context.applicationContext
        if (hasConfiguredDevice(appContext)) {
            Log.d(TAG, "Classic BT device is already configured; not opening selector")
            return
        }
        if (isBtSetupSkipped(appContext)) {
            Log.d(TAG, "Classic BT setup was skipped by user; not opening selector")
            return
        }
        if (!deviceSelectionVisible.compareAndSet(false, true)) {
            Log.d(TAG, "Bluetooth device selector is already visible; not opening again")
            return
        }
        /*runCatching {
            val intent = Intent(appContext, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(MainActivity.EXTRA_OPEN_DESTINATION, MainActivity.DESTINATION_BLUETOOTH_DEVICES)
            }
            appContext.startActivity(intent)
        }.onFailure {
            deviceSelectionVisible.set(false)
            Log.w(TAG, "Could not open Bluetooth device selector: ${it.message}")
        }*/
    }


    fun requestBluetoothPermissions(context: Context) {
        val now = System.currentTimeMillis()
        if (now - lastDeviceSelectionRequestAt < 10_000L) {
            return
        }
        lastDeviceSelectionRequestAt = now
        runCatching {
            val intent = Intent(context.applicationContext, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(MainActivity.EXTRA_REQUEST_BT_PERMISSIONS, true)
            }
            context.applicationContext.startActivity(intent)
        }.onFailure {
            Log.w(TAG, "Could not request Bluetooth permissions: ${it.message}")
        }
    }

    fun setAvailabilityHandler(handler: (Boolean) -> Unit) {
        availabilityHandler = handler
    }

    fun setTopicEventHandler(handler: (String, String) -> Unit) {
        topicHandler = handler
    }

    fun ensureConnected(context: Context) {
        val appContext = context.applicationContext
        if (!hasConfiguredDevice(appContext) && isBtSetupSkipped(appContext)) {
            Log.d(TAG, "Classic BT setup was skipped by user; not connecting by alias fallback")
            return
        }
        if (ready.get() || !connecting.compareAndSet(false, true)) {
            return
        }

        scope.launch(Dispatchers.IO) {
            try {
                connectLocked(context, allowProvisioning = false)
            } catch (t: Throwable) {
                Log.d(TAG, "Classic BT connect failed: ${t.message}")
                if (_authUiState.value !is BtAuthUiState.SetupRequired) {
                    _authUiState.value = BtAuthUiState.Failed(t.message ?: "Classic BT connect failed")
                }
                markDisconnected()
            } finally {
                connecting.set(false)
            }
        }
    }

    fun provisionAuth(context: Context) {
        if (ready.get()) {
            Log.i(TAG, "Classic BT auth provisioning requested but BT is already ready; skipping")
            return
        }
        if (!connecting.compareAndSet(false, true)) {
            Log.i(TAG, "Classic BT auth provisioning requested while another BT connect is active; skipping duplicate request")
            return
        }
        val appContext = context.applicationContext
        _authUiState.value = BtAuthUiState.Provisioning
        Log.i(TAG, "Classic BT auth provisioning started")
        scope.launch(Dispatchers.IO) {
            try {
                try {
                    connectLocked(appContext, allowProvisioning = true)
                } catch (_: AuthProvisionedReconnectException) {
                    Log.i(TAG, "Classic BT auth token provisioned; closing provisioning socket and reconnecting to verify HMAC auth")
                    markDisconnected()
                    delay(400L)
                    Log.i(TAG, "Classic BT auth verification reconnect starting")
                    connectLocked(appContext, allowProvisioning = false)
                }
                if (!ready.get() && _authUiState.value is BtAuthUiState.Provisioning) {
                    throw IOException("Classic BT auth provisioning did not complete")
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Classic BT auth provisioning failed: ${t.message}")
                _authUiState.value = BtAuthUiState.Failed(t.message ?: "Classic BT auth provisioning failed")
                markDisconnected()
            } finally {
                connecting.set(false)
            }
        }
    }

    suspend fun restCall(
        method: String,
        path: String,
        headers: Map<String, String> = emptyMap(),
        bodyBytes: ByteArray = ByteArray(0),
    ): BtHttpResult = try {
        restCallUnchecked(method, path, headers, bodyBytes)
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        throw e
    } catch (e: Exception) {
        throw IOException("BT REST call failed: ${e.javaClass.simpleName}", e)
    }

    private suspend fun restCallUnchecked(
        method: String,
        path: String,
        headers: Map<String, String>,
        bodyBytes: ByteArray,
    ): BtHttpResult {
        if (!isReady()) {
            throw IOException("Classic BT is not connected")
        }

        val payload = JSONObject()
            .put("method", method)
            .put("path", path)
            .put("headers", JSONObject(headers))
            .put("body_base64", Base64.encodeToString(bodyBytes, Base64.NO_WRAP))
            .toString()
            .toByteArray(Charsets.UTF_8)

        val response = sendRequest(OP_REST_CALL_SYNC, payload)
        if (response.op == OP_ERROR) {
            val error = response.payload.toString(Charsets.UTF_8)
            return BtHttpResult(ok = false, status = 500, error = error)
        }
        if (response.op != OP_REST_CALL_RESULT) {
            return BtHttpResult(ok = false, status = 500, error = "Unexpected BT op ${response.op}")
        }

        val json = JSONObject(response.payload.toString(Charsets.UTF_8))
        val responseBodyBytes = json.optString("body_base64")
            .takeIf { it.isNotEmpty() }
            ?.let { Base64.decode(it, Base64.NO_WRAP) }
            ?: ByteArray(0)

        val responseHeaders = mutableMapOf<String, String>()
        val headersJson = json.optJSONObject("headers")
        headersJson?.keys()?.forEach { key ->
            responseHeaders[key] = headersJson.optString(key)
        }

        return BtHttpResult(
            ok = json.optBoolean("ok", json.optInt("status", 500) in 200..299),
            status = json.optInt("status", 500),
            headers = responseHeaders,
            body = responseBodyBytes.toString(Charsets.UTF_8),
            bodyBytes = responseBodyBytes,
            error = json.optString("error").takeIf { it.isNotBlank() },
        )
    }

    suspend fun reconnectForDeviceSelection(context: Context) {
        val appContext = context.applicationContext
        withContext(Dispatchers.IO) {
            while (connecting.get()) {
                delay(50L)
            }
            markDisconnected()
        }
        ensureConnected(appContext)
    }

    fun subscribeTopic(topic: String) {
        if (!subscribedTopics.add(topic)) {
            return
        }
        scope.launch(Dispatchers.IO) {
            runCatching {
                sendRequest(
                    OP_SUBSCRIBE_TOPIC_EVENT,
                    JSONObject().put("topic", topic).toString().toByteArray(Charsets.UTF_8)
                )
            }.onFailure {
                subscribedTopics.remove(topic)
                Log.e(TAG, "BT subscribe failed topic=$topic", it)
            }
        }
    }

    fun unsubscribeTopic(topic: String) {
        subscribedTopics.remove(topic)
        scope.launch(Dispatchers.IO) {
            runCatching {
                sendRequest(
                    OP_UNSUBSCRIBE_TOPIC_EVENT,
                    JSONObject().put("topic", topic).toString().toByteArray(Charsets.UTF_8)
                )
            }.onFailure {
                Log.e(TAG, "BT unsubscribe failed topic=$topic", it)
            }
        }
    }

    private suspend fun sendRequest(
        op: Byte,
        payload: ByteArray,
        timeoutMillis: Long = 30_000L,
    ): Frame {
        val frameLen = 1 + 1 + 8 + payload.size
        if (frameLen > MAX_FRAME_LEN) {
            throw IOException("BT request frame exceeds $MAX_FRAME_LEN bytes")
        }
        val id = requestIds.getAndIncrement()
        val deferred = kotlinx.coroutines.CompletableDeferred<Frame>()
        pending[id] = deferred
        writerQueue.send(Frame(op, id, payload))
        return try {
            withTimeout(timeoutMillis) { deferred.await() }
        } catch (e: Throwable) {
            pending.remove(id)
            throw e
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun connectLocked(context: Context, allowProvisioning: Boolean = false) = withContext(Dispatchers.IO) {
        if (!hasBluetoothConnectPermission(context)) {
            Log.w(TAG, "Classic BT permission missing; requesting Bluetooth permissions")
            requestBluetoothPermissions(context)
            return@withContext
        }

        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter = manager.adapter ?: BluetoothAdapter.getDefaultAdapter() ?: return@withContext
        if (!adapter.isEnabled) {
            Log.w(TAG, "Bluetooth adapter is disabled")
            return@withContext
        }

        val device = findCompanionDevice(context, adapter) ?: run {
            Log.d(TAG, "No paired companion BT device found")
            return@withContext
        }

        Log.d(TAG, "Connecting Classic BT companion ${device.name} ${device.address}")
        adapter.cancelDiscovery()
        connectRfcommSocketWithHandshake(context.applicationContext, device, allowProvisioning)

        subscribedTopics.toList().forEach { topic ->
            runCatching {
                sendRequest(
                    OP_SUBSCRIBE_TOPIC_EVENT,
                    JSONObject().put("topic", topic).toString().toByteArray(Charsets.UTF_8)
                )
            }.onFailure {
                Log.e(TAG, "BT resubscribe failed topic=$topic", it)
            }
        }
    }


    @SuppressLint("MissingPermission")
    private suspend fun connectRfcommSocketWithHandshake(context: Context, device: BluetoothDevice, allowProvisioning: Boolean) {
        val errors = mutableListOf<String>()
        val candidates = listOf<Pair<String, () -> BluetoothSocket>>(
            "secure custom UUID $COMPANION_UUID" to { device.createRfcommSocketToServiceRecord(COMPANION_UUID) },
            "insecure custom UUID $COMPANION_UUID" to { device.createInsecureRfcommSocketToServiceRecord(COMPANION_UUID) },
            "secure SPP UUID $SPP_UUID" to { device.createRfcommSocketToServiceRecord(SPP_UUID) },
            "insecure SPP UUID $SPP_UUID" to { device.createInsecureRfcommSocketToServiceRecord(SPP_UUID) },
            "explicit RFCOMM channel $COMPANION_RFCOMM_CHANNEL" to { device.createRfcommSocketByChannel(COMPANION_RFCOMM_CHANNEL) },
            "explicit RFCOMM channel $COMPANION_SPP_RFCOMM_CHANNEL" to { device.createRfcommSocketByChannel(COMPANION_SPP_RFCOMM_CHANNEL) },
        )

        for ((label, createSocket) in candidates) {
            markDisconnected()
            val candidateSocket = try {
                createSocket()
            } catch (t: Throwable) {
                val message = "$label create failed: ${t.message}"
                Log.w(TAG, message)
                errors += message
                continue
            }

            try {
                Log.d(TAG, "Trying Classic BT companion socket via $label")
                candidateSocket.connect()
                Log.d(TAG, "Classic BT companion socket connected via $label; verifying protocol handshake")

                val generation = connectionGeneration.incrementAndGet()
                socket = candidateSocket
                output = BufferedOutputStream(candidateSocket.outputStream)
                startWriter(generation)
                startReader(BufferedInputStream(candidateSocket.inputStream), generation)

                performAuthIfNeeded(context, device, allowProvisioning)

                val pingResponse = sendRequest(OP_PING, ByteArray(0), timeoutMillis = 5_000L)
                if (pingResponse.op != OP_PONG && pingResponse.op != OP_STATUS) {
                    throw IOException("Unexpected ping response op=${pingResponse.op}")
                }

                Log.d(TAG, "Classic BT companion handshake succeeded via $label")
                _authUiState.value = BtAuthUiState.Authenticated
                markReady()
                return
            } catch (t: Throwable) {
                if (t is AuthProvisionedReconnectException) {
                    Log.i(TAG, "Classic BT auth provisioned via $label; closing socket before verified reconnect")
                    runCatching { candidateSocket.close() }
                    markDisconnected()
                    throw t
                }
                val message = "$label failed: ${t.message}"
                Log.w(TAG, message)
                runCatching { candidateSocket.close() }
                markDisconnected()
                if (!allowProvisioning && _authUiState.value is BtAuthUiState.SetupRequired) {
                    throw t
                }
                errors += message
            }
        }

        throw IOException("All Classic BT companion socket candidates failed: ${errors.joinToString(" | ")}")
    }


    private suspend fun performAuthIfNeeded(context: Context, device: BluetoothDevice, allowProvisioning: Boolean) {
        val statusFrame = try {
            sendRequest(OP_AUTH_STATUS, ByteArray(0), timeoutMillis = 5_000L)
        } catch (t: Throwable) {
            throw IOException("Classic BT auth status request failed: ${t.message}", t)
        }

        if (statusFrame.op == OP_ERROR) {
            val error = statusFrame.payload.toString(Charsets.UTF_8)
            if (error.contains("unknown op", ignoreCase = true)) {
                Log.w(TAG, "Classic BT auth is not supported by this aa-proxy build; continuing legacy handshake")
                return
            }
            throw IOException("BT auth status failed: $error")
        }
        if (statusFrame.op != OP_AUTH_STATUS_REPLY) {
            throw IOException("Unexpected BT auth status op=${statusFrame.op}")
        }

        val status = JSONObject(statusFrame.payload.toString(Charsets.UTF_8))
        val required = status.optBoolean("required", false)
        val configured = status.optBoolean("configured", false)
        val authenticated = status.optBoolean("authenticated", false)
        Log.i(TAG, "Classic BT auth status: required=$required configured=$configured authenticated=$authenticated allowProvisioning=$allowProvisioning device=${device.address}")
        if (!required || authenticated) {
            Log.d(TAG, "Classic BT auth not required or already authenticated")
            return
        }

        if (!configured) {
            if (!allowProvisioning) {
                _authUiState.value = BtAuthUiState.SetupRequired(device.name, device.address)
                throw IOException("BT auth is required but not configured; waiting for user setup")
            }
            val token = generateAuthToken()
            val setPayload = JSONObject()
                .put("token", token)
                .toString()
                .toByteArray(Charsets.UTF_8)
            val setFrame = sendRequest(OP_AUTH_SET_TOKEN, setPayload, timeoutMillis = 5_000L)
            if (setFrame.op != OP_AUTH_OK) {
                val error = setFrame.payload.toString(Charsets.UTF_8)
                throw IOException("BT auth provisioning failed: $error")
            }
            SettingsCache.setSetting(context, SETTINGS_KEYS.COMPANION_BT_AUTH_TOKEN, token)
            clearBtSetupSkipped(context)
            Log.i(TAG, "Classic BT auth token provisioned and stored locally; current socket will close and next connection will verify HMAC auth")
            throw AuthProvisionedReconnectException()
        }

        val token = SettingsCache.getSetting(context, SETTINGS_KEYS.COMPANION_BT_AUTH_TOKEN)
            ?.trim()
            .orEmpty()
        if (token.isEmpty()) {
            _authUiState.value = BtAuthUiState.Failed("BT auth token is configured on aa-proxy but missing locally; clear/re-provision the token")
            throw IOException("BT auth token is configured on aa-proxy but missing locally; clear/re-provision the token")
        }

        val serverNonceB64 = status.optString("server_nonce")
        if (serverNonceB64.isBlank()) {
            throw IOException("BT auth challenge missing server_nonce")
        }
        val serverNonce = Base64.decode(serverNonceB64, Base64.NO_WRAP)
        val clientNonce = randomBytes(AUTH_TOKEN_BYTES)
        val response = hmacAuthResponse(token, serverNonce, clientNonce)
        val authPayload = JSONObject()
            .put("client_nonce", Base64.encodeToString(clientNonce, Base64.NO_WRAP))
            .put("response", Base64.encodeToString(response, Base64.NO_WRAP))
            .toString()
            .toByteArray(Charsets.UTF_8)

        val authFrame = sendRequest(OP_AUTH_RESPONSE, authPayload, timeoutMillis = 5_000L)
        if (authFrame.op != OP_AUTH_OK) {
            val error = authFrame.payload.toString(Charsets.UTF_8)
            throw IOException("BT auth failed: $error")
        }
        Log.d(TAG, "Classic BT auth succeeded")
    }

    private fun generateAuthToken(): String {
        return Base64.encodeToString(randomBytes(AUTH_TOKEN_BYTES), Base64.NO_WRAP)
    }

    private fun randomBytes(size: Int): ByteArray {
        val bytes = ByteArray(size)
        SecureRandom().nextBytes(bytes)
        return bytes
    }

    private fun hmacAuthResponse(token: String, serverNonce: ByteArray, clientNonce: ByteArray): ByteArray {
        val message = ByteArray(AUTH_CONTEXT.toByteArray(Charsets.UTF_8).size + serverNonce.size + clientNonce.size + 1)
        var offset = 0
        val contextBytes = AUTH_CONTEXT.toByteArray(Charsets.UTF_8)
        System.arraycopy(contextBytes, 0, message, offset, contextBytes.size)
        offset += contextBytes.size
        System.arraycopy(serverNonce, 0, message, offset, serverNonce.size)
        offset += serverNonce.size
        System.arraycopy(clientNonce, 0, message, offset, clientNonce.size)
        offset += clientNonce.size
        message[offset] = VERSION

        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(token.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return mac.doFinal(message)
    }

    @SuppressLint("MissingPermission")
    private fun BluetoothDevice.createRfcommSocketByChannel(channel: Int): BluetoothSocket {
        val method = javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
        return method.invoke(this, channel) as BluetoothSocket
    }

    @SuppressLint("MissingPermission")
    private fun findCompanionDevice(context: Context, adapter: BluetoothAdapter): BluetoothDevice? {
        val configuredAddress = SettingsCache.getSetting(context, SETTINGS_KEYS.AA_PROXY_RS_BT_MAC)
            ?.trim()
            .orEmpty()
        if (configuredAddress.isNotEmpty()) {
            adapter.bondedDevices.firstOrNull { it.address.equals(configuredAddress, ignoreCase = true) }?.let {
                return it
            }
        }

        val alias = SettingsCache.getSetting(context, SETTINGS_KEYS.BT_ALIAS)
            ?.trim()
            .orEmpty()
        return adapter.bondedDevices.firstOrNull { device ->
            alias.isNotEmpty() && (device.name?.contains(alias, ignoreCase = true) == true)
        } ?: adapter.bondedDevices.firstOrNull { device ->
            device.name?.contains("AA Proxy", ignoreCase = true) == true ||
                device.name?.contains("aa-proxy", ignoreCase = true) == true
        }
    }

    private fun startReader(input: BufferedInputStream, generation: Long) {
        readerJob?.cancel()
        readerJob = scope.launch(Dispatchers.IO) {
            try {
                while (true) {
                    val frame = readFrame(input)
                    if (frame.requestId != 0L) {
                        pending.remove(frame.requestId)?.complete(frame)
                        continue
                    }

                    if (frame.op == OP_ON_TOPIC_EVENT) {
                        val json = JSONObject(frame.payload.toString(Charsets.UTF_8))
                        topicHandler?.invoke(
                            json.optString("topic"),
                            json.optString("payload")
                        )
                    }
                }
            } catch (t: Throwable) {
                if (_authUiState.value is BtAuthUiState.Provisioning) {
                    Log.i(TAG, "BT reader ended during auth provisioning/reconnect: ${t.message}")
                } else {
                    Log.w(TAG, "BT reader ended: ${t.message}")
                }
                markDisconnectedIfCurrent(generation, "reader")
            }
        }
    }

    private fun startWriter(generation: Long) {
        writerJob?.cancel()
        writerJob = scope.launch(Dispatchers.IO) {
            try {
                for (frame in writerQueue) {
                    val out = output ?: throw IllegalStateException("BT output is closed")
                    writeFrame(out, frame)
                }
            } catch (t: Throwable) {
                if (_authUiState.value is BtAuthUiState.Provisioning) {
                    Log.i(TAG, "BT writer ended during auth provisioning/reconnect: ${t.message}")
                } else {
                    Log.w(TAG, "BT writer ended: ${t.message}")
                }
                markDisconnectedIfCurrent(generation, "writer")
            }
        }
    }

    private fun readFrame(input: BufferedInputStream): Frame {
        val lenBytes = input.readExactly(4)
        val frameLen = ByteBuffer.wrap(lenBytes).order(ByteOrder.LITTLE_ENDIAN).int
        if (frameLen !in 10..MAX_FRAME_LEN) {
            throw IOException("Invalid BT frame length $frameLen")
        }
        val frameBytes = input.readExactly(frameLen)
        val buffer = ByteBuffer.wrap(frameBytes).order(ByteOrder.LITTLE_ENDIAN)
        val version = buffer.get()
        if (version != VERSION) {
            throw IOException("Unsupported BT protocol version $version")
        }
        val op = buffer.get()
        val requestId = buffer.long
        val payload = ByteArray(buffer.remaining())
        buffer.get(payload)
        return Frame(op, requestId, payload)
    }

    private fun writeFrame(output: BufferedOutputStream, frame: Frame) {
        val frameLen = 1 + 1 + 8 + frame.payload.size
        val buffer = ByteBuffer.allocate(4 + frameLen).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(frameLen)
        buffer.put(VERSION)
        buffer.put(frame.op)
        buffer.putLong(frame.requestId)
        buffer.put(frame.payload)
        output.write(buffer.array())
        output.flush()
    }

    private fun BufferedInputStream.readExactly(size: Int): ByteArray {
        val out = ByteArray(size)
        var offset = 0
        while (offset < size) {
            val read = read(out, offset, size - offset)
            if (read < 0) {
                throw java.io.EOFException()
            }
            offset += read
        }
        return out
    }

    private fun markReady() {
        if (ready.compareAndSet(false, true)) {
            Log.i(TAG, "Classic BT bridge is ready")
            availabilityHandler?.invoke(true)
        }
    }

    private fun markDisconnectedIfCurrent(generation: Long, source: String) {
        if (connectionGeneration.get() != generation) {
            Log.d(TAG, "Ignoring stale BT $source close for generation=$generation current=${connectionGeneration.get()}")
            return
        }
        markDisconnected()
    }

    private fun markDisconnected() {
        connectionGeneration.incrementAndGet()
        if (ready.getAndSet(false)) {
            availabilityHandler?.invoke(false)
        }
        pending.values.forEach { it.completeExceptionally(IllegalStateException("BT disconnected")) }
        pending.clear()
        runCatching { socket?.close() }
        socket = null
        output = null
    }

    private fun hasBluetoothConnectPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            context.checkSelfPermission(Manifest.permission.BLUETOOTH) == PackageManager.PERMISSION_GRANTED
        }
    }
}
