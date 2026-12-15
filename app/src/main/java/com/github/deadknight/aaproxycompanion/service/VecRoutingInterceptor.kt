package com.github.deadknight.aaproxycompanion.service

import android.util.Log
import com.github.deadknight.aaproxycompanion.AAProxyCompanionApplication
import com.github.deadknight.aaproxycompanion.car.vec.VecBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.Headers.Companion.toHeaders
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import java.io.IOException
import java.net.ProtocolException

class VecRoutingInterceptor(
    private val shouldRoute: (String) -> Boolean = { true },
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()

        if (request.header("X-AAProxy-No-VEC") == "true") {
            return proceedWsThenBt(chain, null)
        }

        val vecPath = request.url.encodedPath
        val transportPath = buildPathWithQuery(request.url.encodedPath, request.url.encodedQuery)
        if (!shouldRoute(vecPath)) {
            return proceedWsThenBt(chain, null)
        }

        val method = request.method.uppercase()
        val bodyBytes = request.body?.let { requestBody ->
            val buffer = Buffer()
            requestBody.writeTo(buffer)
            buffer.readByteArray()
        } ?: ByteArray(0)
        val wasmUpload = method == "PUT" && vecPath.startsWith("/wasm-hooks/")
        val wasmMutation = wasmUpload || (method == "DELETE" && vecPath.startsWith("/wasm-hooks/"))
        // Never decode a WASM binary as UTF-8. Other oversized/non-text requests
        // continue via the existing HTTP/BT route rather than fragmenting inbound AA frames.
        val body = if (wasmUpload) "" else bodyBytes.toString(Charsets.UTF_8)
        val textual = bodyBytes.size <= 8 * 1024 && bodyBytes.contentEquals(body.toByteArray(Charsets.UTF_8)) &&
            request.body?.contentType()?.toString()?.startsWith("application/octet-stream") != true
        val canVec = VecBridge.isReady() && (wasmUpload || textual) &&
            (!wasmMutation || supportsWasmVecMutation())

        if (canVec) {
            try {
                Log.d("VecRoutingInterceptor", "Routing via VEC: $method $vecPath bodyLen=${body.length}")

                val vecResult = runBlocking(Dispatchers.IO) {
                    if (wasmUpload) uploadWasmViaVec(vecPath.substringAfterLast('/'), bodyBytes)
                    else VecBridge.restCall(method = method, path = transportPath, body = body)
                }

                val responseCode = if (vecResult.status > 0) vecResult.status else {
                    if (vecResult.ok) 200 else 500
                }

                val responseBodyBytes = if (vecResult.ok) {
                    vecResult.bodyBytes
                } else {
                    JSONObject()
                        .put("ok", false)
                        .put("error", vecResult.error ?: "VEC request failed")
                        .toString()
                        .toByteArray(Charsets.UTF_8)
                }

                val contentType = if (vecResult.bodyEncoding == "base64") {
                    "application/octet-stream".toMediaTypeOrNull()
                } else {
                    "application/json; charset=utf-8".toMediaTypeOrNull()
                }

                return Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(responseCode)
                    .message(if (vecResult.ok) "OK" else "VEC Error")
                    .body(responseBodyBytes.toResponseBody(contentType))
                    .build()
            } catch (t: Throwable) {
                // A lost mutation response is not proof that the operation failed.
                // Do not automatically repeat a write through another transport.
                if (method != "GET") throw IOException("VEC mutation outcome unknown; refresh before retrying", t)
                Log.e("VecRoutingInterceptor", "VEC route failed, falling back to WS/HTTP then BT: ${t.message}", t)
            }
        }

        return proceedWsThenBt(chain) {
            routeViaBt(
                chain = chain,
                method = method,
                path = transportPath,
                requestHeaders = buildBtRequestHeaders(request),
                bodyBytes = bodyBytes,
            )
        }
    }


    private fun supportsWasmVecMutation(): Boolean = runCatching {
        runBlocking(Dispatchers.IO) {
            val result = VecBridge.restCall("GET", "/wasm-runtime-info")
            if (!result.ok) return@runBlocking false
            val features = JSONObject(result.body ?: "{}").optJSONArray("features") ?: return@runBlocking false
            val names = (0 until features.length()).map { features.optString(it) }.toSet()
            "vec-rest-v2" in names && "chunked-wasm-upload" in names
        }
    }.getOrDefault(false)

    private suspend fun uploadWasmViaVec(name: String, bytes: ByteArray): VecBridge.VecHttpResult {
        require(name.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,122}\\.wasm"))) { "Invalid WASM filename" }
        require(bytes.size in 8..(16 * 1024 * 1024)) { "Invalid WASM size" }
        val sha = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        suspend fun call(body: JSONObject): VecBridge.VecHttpResult =
            VecBridge.restCall("POST", "/wasm-hooks-upload", body.toString())
        fun checked(result: VecBridge.VecHttpResult): JSONObject {
            if (!result.ok) throw IOException(result.error ?: "WASM upload rejected (${result.status})")
            return JSONObject(result.body ?: throw IOException("Empty upload response"))
        }
        val begin = checked(call(JSONObject().put("op", "begin").put("name", name)
            .put("size", bytes.size).put("sha256", sha)))
        val id = begin.getString("id")
        try {
            require(id.matches(Regex("[0-9a-f]{32}"))) { "Invalid upload ID" }
            val chunk = begin.getInt("chunk_bytes").coerceAtMost(8 * 1024)
            require(chunk > 0 && begin.getInt("received") == 0) { "Invalid upload negotiation" }
            var offset = 0
            while (offset < bytes.size) {
                val end = minOf(offset + chunk, bytes.size)
                val data = android.util.Base64.encodeToString(bytes, offset, end - offset, android.util.Base64.NO_WRAP)
                val reply = checked(call(JSONObject().put("op", "chunk").put("id", id)
                    .put("offset", offset).put("data", data)))
                if (reply.getInt("received") != end) throw IOException("Unexpected WASM upload offset")
                offset = end
            }
            val finish = call(JSONObject().put("op", "finish").put("id", id))
            val result = checked(finish)
            if (result.getString("sha256") != sha || result.getInt("size") != bytes.size) {
                throw IOException("WASM upload verification failed")
            }
            return finish
        } catch (t: Throwable) {
            runCatching { call(JSONObject().put("op", "abort").put("id", id)) }
            throw t
        }
    }

    private fun buildBtRequestHeaders(request: okhttp3.Request): Map<String, String> {
        val headers = request.headers.toMultimap()
            .mapValues { it.value.firstOrNull().orEmpty() }
            .toMutableMap()

        val hasContentType = headers.keys.any { it.equals("content-type", ignoreCase = true) }
        val requestBodyContentType = request.body?.contentType()?.toString()
        if (!hasContentType && !requestBodyContentType.isNullOrBlank()) {
            headers["Content-Type"] = requestBodyContentType
        }

        return headers
    }

    private fun proceedWsThenBt(
        chain: Interceptor.Chain,
        btFallback: (() -> Response)?
    ): Response {
        return try {
            // This is the normal existing path: local proxy / reverse tunnel / WS stack.
            val response = chain.proceed(chain.request())

            if (btFallback != null && shouldFallbackToBt(response)) {
                if (BtBridge.isReady()) {
                    Log.w(
                        "VecRoutingInterceptor",
                        "WS/HTTP returned local tunnel unavailable (${response.code}); falling back to BT"
                    )
                    response.close()
                    return btFallback.invoke()
                }

                if (BtBridge.hasConfiguredDevice(AAProxyCompanionApplication.appContext)) {
                    Log.w(
                        "VecRoutingInterceptor",
                        "WS/HTTP returned local tunnel unavailable (${response.code}); BT device is configured but not ready"
                    )
                    BtBridge.ensureConnected(AAProxyCompanionApplication.appContext)
                } else {
                    BtBridge.requestDeviceSelection(AAProxyCompanionApplication.appContext)
                }
            }

            response
        } catch (e: IOException) {
            if (isMalformedNoContentResponse(e)) {
                Log.w(
                    "VecRoutingInterceptor",
                    "WS/HTTP returned malformed ${malformedNoContentCode(e)} no-content response; normalizing and not falling back to BT: ${e.message}"
                )
                return buildNoContentResponse(chain.request(), e)
            }

            if (btFallback != null && BtBridge.isReady()) {
                Log.w("VecRoutingInterceptor", "WS/HTTP route failed, falling back to BT: ${e.message}")
                btFallback.invoke()
            } else {
                if (btFallback != null) {
                    if (BtBridge.hasConfiguredDevice(AAProxyCompanionApplication.appContext)) {
                        BtBridge.ensureConnected(AAProxyCompanionApplication.appContext)
                    } else {
                        BtBridge.requestDeviceSelection(AAProxyCompanionApplication.appContext)
                    }
                }
                throw e
            }
        }
    }


    private fun isMalformedNoContentResponse(e: IOException): Boolean {
        if (e !is ProtocolException) {
            return false
        }

        val message = e.message.orEmpty()
        return message.contains("HTTP 204 had non-zero Content-Length", ignoreCase = true) ||
            message.contains("HTTP 205 had non-zero Content-Length", ignoreCase = true)
    }

    private fun malformedNoContentCode(e: IOException): Int {
        val message = e.message.orEmpty()
        return if (message.contains("HTTP 205", ignoreCase = true)) 205 else 204
    }

    private fun buildNoContentResponse(request: Request, e: IOException): Response {
        val code = malformedNoContentCode(e)
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code == 205) "Reset Content" else "No Content")
            .body(ByteArray(0).toResponseBody(null))
            .build()
    }

    private fun shouldFallbackToBt(response: Response): Boolean {
        if (response.code != 503) {
            return false
        }

        val host = response.request.url.host
        val isLocalTunnel = host == LOCALHOST || host == "localhost"
        if (!isLocalTunnel) {
            return false
        }

        val bodySnippet = runCatching { response.peekBody(256).string() }.getOrDefault("")
        return bodySnippet.contains("Service Unavailable", ignoreCase = true) ||
            bodySnippet.contains("No backend available", ignoreCase = true)
    }

    private fun routeViaBt(
        chain: Interceptor.Chain,
        method: String,
        path: String,
        requestHeaders: Map<String, String>,
        bodyBytes: ByteArray,
    ): Response {
        val request = chain.request()
        val btResult = runBlocking(Dispatchers.IO) {
            BtBridge.restCall(
                method = method,
                path = path,
                headers = requestHeaders,
                bodyBytes = bodyBytes,
            )
        }

        val headers = btResult.headers
            .filterKeys { !it.equals("content-length", ignoreCase = true) }
            .toHeaders()

        val contentType = btResult.headers.entries
            .firstOrNull { it.key.equals("content-type", ignoreCase = true) }
            ?.value
            ?.toMediaTypeOrNull()
            ?: "application/octet-stream".toMediaTypeOrNull()

        val body = if (btResult.ok) {
            btResult.bodyBytes
        } else {
            JSONObject()
                .put("ok", false)
                .put("error", btResult.error ?: "BT request failed")
                .toString()
                .toByteArray(Charsets.UTF_8)
        }

        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(if (btResult.status > 0) btResult.status else 500)
            .message(if (btResult.ok) "OK" else "BT Error")
            .headers(headers)
            .body(body.toResponseBody(contentType))
            .build()
    }

    private fun buildPathWithQuery(path: String, query: String?): String {
        return if (query.isNullOrBlank()) path else "$path?$query"
    }
}
