package com.github.deadknight.aaproxycompanion.service

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.IOException
import retrofit2.HttpException
import retrofit2.Response
import java.net.ConnectException
import java.net.ProtocolException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException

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

class WService {
    private lateinit var scope: CoroutineScope

    private lateinit var serviceCreator: ServiceCreator

    lateinit var vemApi: VemApi

    val topicsLock = Any()

    companion object {
        var mutableErrorState = kotlinx.coroutines.flow.MutableStateFlow("")

        @SuppressLint("StaticFieldLeak")
        private var INSTANCE: WService = WService()

        @Volatile
        private var isInit = false
        var interceptor: Interceptor? = null
        private var testDebug = false
        private var testDebugIp = "192.168.1.166"

        @Volatile
        private var activeUrl: String? = null

        private val initLock = Any()
        private val initMutex = Mutex()

        @Volatile
        private var initCompletion = CompletableDeferred<Unit>()

        private val probeClient: OkHttpClient by lazy {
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

        fun getActiveUrl(): String? {
            return activeUrl
        }

        private fun prepareInitSignalLocked(force: Boolean) {
            if (force || initCompletion.isCompleted) {
                initCompletion = CompletableDeferred()
            }
        }

        private fun markInitCompleted() {
            if (!initCompletion.isCompleted) {
                initCompletion.complete(Unit)
            }
        }

        private fun markInitFailed(throwable: Throwable) {
            if (!initCompletion.isCompleted) {
                initCompletion.completeExceptionally(throwable)
            }
        }

        suspend fun awaitInit(timeoutMillis: Long = 10_000L): Boolean {
            if (isInit) {
                return true
            }

            return try {
                withTimeoutOrNull(timeoutMillis) {
                    initCompletion.await()
                    true
                } ?: false
            } catch (e: Exception) {
                false
            }
        }

        @SuppressLint("HardwareIds")
        fun init(
            context: Context,
            coroutineScope: CoroutineScope,
            url: String,
            deviceUrl: String,
            debug: Boolean,
            interceptor: Interceptor? = null,
            force: Boolean = true
        ) {
            synchronized(initLock) {
                if (!force && isInit) {
                    INSTANCE.scope = coroutineScope
                    markInitCompleted()
                    return
                }

                prepareInitSignalLocked(force)

                try {
                    configureService(
                        context = context,
                        coroutineScope = coroutineScope,
                        url = url,
                        debug = debug,
                        interceptor = interceptor
                    )
                } catch (t: Throwable) {
                    markInitFailed(t)
                    throw t
                }
            }
        }

        /**
         * Tries the supplied URLs in order during init and configures Retrofit with the first reachable one.
         *
         * Recommended usage:
         *
         * scope.launch {
         *     WService.init(
         *         context = context,
         *         coroutineScope = scope,
         *         urls = listOf(
         *             "https://aap.opencharge.top/"
         *         ),
         *         deviceUrl = deviceUrl,
         *         debug = debug,
         *         interceptor = interceptor,
         *         force = true,
         *         probePath = "health.php"
         *     )
         * }
         */
        @SuppressLint("HardwareIds")
        suspend fun init(
            context: Context,
            coroutineScope: CoroutineScope,
            urls: List<String>,
            deviceUrl: String,
            debug: Boolean,
            interceptor: Interceptor? = null,
            force: Boolean = true,
            probePath: String = ""
        ) {
            initMutex.withLock {
                synchronized(initLock) {
                    if (!force && isInit) {
                        INSTANCE.scope = coroutineScope
                        markInitCompleted()
                        return@withLock
                    }

                    prepareInitSignalLocked(force)
                }

                try {
                    val selectedUrl = selectReachableUrl(
                        urls = urls,
                        probePath = probePath
                    )

                    synchronized(initLock) {
                        if (!force && isInit) {
                            INSTANCE.scope = coroutineScope
                            markInitCompleted()
                            return@withLock
                        }

                        configureService(
                            context = context,
                            coroutineScope = coroutineScope,
                            url = selectedUrl,
                            debug = debug,
                            interceptor = interceptor
                        )
                    }
                } catch (t: Throwable) {
                    synchronized(initLock) {
                        markInitFailed(t)
                    }
                    throw t
                }
            }
        }

        private fun configureService(
            context: Context,
            coroutineScope: CoroutineScope,
            url: String,
            debug: Boolean,
            interceptor: Interceptor?
        ) {
            INSTANCE.scope = coroutineScope

            this.interceptor = interceptor
            activeUrl = normalizeBaseUrl(url)

            INSTANCE.serviceCreator = ServiceCreator(
                context,
                activeUrl!!,
                debug,
                interceptor,
                null
            )

            INSTANCE.vemApi = INSTANCE.serviceCreator.createService(VemApi::class.java)
            isInit = true
            markInitCompleted()
        }

        private fun normalizeBaseUrl(url: String): String {
            val trimmed = url.trim()
            return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
        }

        private fun makeProbeUrl(baseUrl: String, probePath: String): String {
            val normalized = normalizeBaseUrl(baseUrl)
            val cleanPath = probePath.trimStart('/')
            return normalized + cleanPath
        }

        private suspend fun selectReachableUrl(
            urls: List<String>,
            probePath: String = ""
        ): String {
            val normalizedUrls = urls
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .map { normalizeBaseUrl(it) }
                .distinct()

            require(normalizedUrls.isNotEmpty()) {
                "At least one service url is required"
            }

            for (candidate in normalizedUrls) {
                if (isUrlReachable(candidate, probePath)) {
                    Log.i("WService", "Selected service url: $candidate")
                    return candidate
                }

                Log.w("WService", "Service url is not reachable: $candidate")
            }

            val fallback = normalizedUrls.first()
            Log.e("WService", "No reachable service url found, falling back to first url: $fallback")
            mutableErrorState.value = "No reachable service url found, falling back to first url: $fallback"
            return fallback
        }

        private suspend fun isUrlReachable(
            baseUrl: String,
            probePath: String = ""
        ): Boolean {
            return withContext(Dispatchers.IO) {
                try {
                    val request = Request.Builder()
                        .url(makeProbeUrl(baseUrl, probePath))
                        .get()
                        .build()

                    probeClient.newCall(request).execute().use { response ->
                        // Aim: decide whether the host is reachable, not whether a specific API call is valid.
                        // 401/403/404/405 still prove that the server responded.
                        response.isSuccessful ||
                                response.code in listOf(301, 302, 307, 308, 401, 403, 404, 405)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("WService", "Probe failed for ${makeProbeUrl(baseUrl, probePath)}: ${e.message}")
                    false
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
                if (!awaitInit()) {
                    Log.w("WService", "API call skipped because service init did not complete in time")
                    return@withContext withContext(Dispatchers.Main) {
                        ServiceResult.NetworkError
                    }
                }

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
}
