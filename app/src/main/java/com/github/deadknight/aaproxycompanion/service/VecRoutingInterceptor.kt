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
        val body = bodyBytes.toString(Charsets.UTF_8)

        if (VecBridge.isReady()) {
            try {
                Log.d("VecRoutingInterceptor", "Routing via VEC: $method $vecPath bodyLen=${body.length}")

                val vecResult = runBlocking(Dispatchers.IO) {
                    VecBridge.restCall(
                        method = method,
                        path = if (vecPath == "/logs") transportPath else vecPath,
                        body = body,
                    )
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
