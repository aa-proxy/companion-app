package com.github.deadknight.aaproxycompanion.security

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.github.deadknight.aaproxycompanion.service.Serializer
import com.github.deadknight.aaproxycompanion.service.apis.models.C
import com.github.deadknight.aaproxycompanion.service.apis.models.VariantInfo
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Interceptor
import okhttp3.Response
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import okio.Buffer
import java.io.IOException
import java.net.Proxy
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.Signature
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import java.util.concurrent.TimeUnit

/**
 * NO embedded API secret, NO release.jks private key, NO reliance on Android ID.
 * Hardware attestation verifies the official APK certificate in the EV Rust server.
 * Signatures are bound to method, URL target, body, APK versionCode and one-use challenge.
 */
object CompanionSecureApi {
    private const val SERVER = "https://aap.opencharge.top/"
    private const val KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "companion-v3-hardware-auth"
    private const val PREF = "companion-secure-auth-v3"
    private const val KEY_DEVICE_ID = "registered-device-id"
    private val PROTECTED_PATHS = setOf(
        "/c.php", "/share_values.php", "/get_proto.php",
        "/swupdate.php", "/makers.php", "/maker_models.php",
        "/maker_model_variants.php", "/variant_data.php"
    )
    private val lock = Any()
    private var registrationRetryAfterMs = 0L // guarded by lock; monotonic clock
    private class ServerHttpException(val status: Int, message: String) : IOException(message)
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    @Volatile private var installedContext: Context? = null

    fun initialize(context: Context) {
        installedContext = context.applicationContext
    }

    fun networkInterceptor(): Interceptor = networkInterceptor(
        installedContext ?: error("Companion security provider not initialized")
    )

    private fun b64(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun from64(str: String) = Base64.decode(str, Base64.DEFAULT)
    private fun sha256(bytes: ByteArray) = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }

    private fun client(context: Context): OkHttpClient {
        val b = OkHttpClient.Builder()
            .proxy(Proxy.NO_PROXY)
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS)
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val networks = cm.allNetworks.toList()
        // Prefer cellular data when the AA Wi-Fi link has no internet.
        val selected = networks.firstOrNull { n ->
            cm.getNetworkCapabilities(n)?.let {
                it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
                it.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
            } == true
        } ?: cm.activeNetwork?.takeIf { n ->
            cm.getNetworkCapabilities(n)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        }
        if (selected != null) {
            b.socketFactory(selected.socketFactory)
            b.dns(object : Dns {
                override fun lookup(hostname: String): List<java.net.InetAddress> {
                    return selected.getAllByName(hostname).toList()
                }
            })
        }
        return b.build()
    }

    private fun request(context: Context, path: String, body: ByteArray, headers: Map<String, String> = emptyMap()): String {
        val url = SERVER + path
        val builder = Request.Builder().url(url).post(body.toRequestBody(jsonType))
        headers.forEach { (key,value) -> builder.header(key,value) }
        client(context).newCall(builder.build()).execute().use { response ->
            val text = response.body?.string() ?: ""
            if (response.code == 426) throw UpdateRequiredException("Companion update required: $text")
            if (!response.isSuccessful) throw ServerHttpException(response.code, "Companion server ${response.code} at /${path.substringBefore('?')}: ${text.take(200)}")
            return text
        }
    }

    private data class Challenge(val id: String, val nonce: ByteArray)

    private fun challenge(context: Context, purpose: String): Challenge {
        val body = JSONObject().put("purpose", purpose).toString().toByteArray(Charsets.UTF_8)
        val value = JSONObject(request(context, "auth/v1/challenge", body))
        val id = value.getString("challenge_id")
        val nonce = from64(value.getString("challenge_b64"))
        require(id.length == 64 && nonce.size == 32) { "Invalid server challenge" }
        return Challenge(id, nonce)
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }

    private fun createKey(challenge: ByteArray) {
        val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
        )
            .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
            .setDigests(KeyProperties.DIGEST_SHA256)
            .setAttestationChallenge(challenge)
            .setUserAuthenticationRequired(false)
            .build()
        generator.initialize(spec)
        generator.generateKeyPair()
    }

    private fun registeredId(context: Context): String = synchronized(lock) {
        val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val old = prefs.getString(KEY_DEVICE_ID, null)
        if (old != null && keyStore().containsAlias(KEY_ALIAS)) return@synchronized old
        if (SystemClock.elapsedRealtime() < registrationRetryAfterMs) {
            throw IOException("Companion registration temporarily paused after a failed attempt; retry later")
        }
        try {
            // Only generate new keys with a fresh server attestation challenge.
            val ch = challenge(context,"register")
            val store = keyStore()
            if (store.containsAlias(KEY_ALIAS)) store.deleteEntry(KEY_ALIAS)
            createKey(ch.nonce)
            val certs = keyStore().getCertificateChain(KEY_ALIAS)
                ?: throw IOException("No hardware attestation certificate chain")
            require(certs.size >= 2) { "Hardware attestation chain unavailable" }
            val serialized = org.json.JSONArray()
            certs.forEach { cert ->
                require(cert is X509Certificate) { "Unexpected certificate type" }
                serialized.put(b64(cert.encoded))
            }
            val registration = JSONObject()
                .put("challenge_id",ch.id)
                .put("cert_chain",serialized)
            val result = JSONObject(request(context,"auth/v1/register",registration.toString().toByteArray(Charsets.UTF_8)))
            val id = result.getString("device_id")
            require(id.matches(Regex("[0-9a-f]{64}"))) { "Invalid registration response" }
            if (!prefs.edit().putString(KEY_DEVICE_ID,id).commit()) {
                throw IOException("Could not persist Companion registration")
            }
            registrationRetryAfterMs = 0L
            return@synchronized id
        } catch (e: Exception) {
            // Never clear an existing registration or re-enroll on an API 401.
            // The server intentionally does not distinguish revoked vs missing IDs.
            val delayMs = if (e is ServerHttpException && e.status == 403) 300_000L else 30_000L
            registrationRetryAfterMs = SystemClock.elapsedRealtime() + delayMs
            throw e
        }
    }

    class UpdateRequiredException(message: String) : IOException(message)

    /** Public bootstrap/version endpoint. Call from the Activity at startup to show a blocking dialog. */
    fun requiredUpdate(context: Context): Pair<String, String>? {
        val request = Request.Builder().url(SERVER + "app_version.php").get().build()
        client(context).newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Version service unavailable: ${response.code}")
            val body = JSONObject(response.body?.string() ?: "{}")
            val minimum = body.optLong("minVersionCode", 0L)
            if (minimum <= 0L || versionCode(context) >= minimum) return null
            val latest = body.optString("version")
            val url = body.optString("url")
            require(url.startsWith("https://")) { "Invalid update URL" }
            return Pair(latest, url)
        }
    }

    private fun versionCode(context: Context): Long {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        @Suppress("DEPRECATION")
        return if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
    }

    private fun signedHeaders(context: Context, method: String, target: String, body: ByteArray): Map<String, String> {
        val id = registeredId(context)
        val challenge = challenge(context, "api")
        val version = versionCode(context)
        val payload = "AAPR-COMPANION-V2\napi\n${challenge.id}\n${sha256(body)}\n$method\n$target\n$version\n"
            .toByteArray(Charsets.UTF_8)
        val key = keyStore().getKey(KEY_ALIAS, null) as? java.security.PrivateKey
            ?: throw IOException("Companion Keystore key unavailable")
        val signature = Signature.getInstance("SHA256withECDSA").apply { initSign(key); update(payload) }.sign()
        return mapOf(
            "X-Companion-ID" to id,
            "X-Companion-Challenge" to challenge.id,
            "X-Companion-Signature" to b64(signature),
            "X-Companion-Version-Code" to version.toString()
        )
    }

    /** Authenticate the SAME host/paths in the existing Retrofit OkHttp client. */
    fun networkInterceptor(context: Context): Interceptor = Interceptor { chain ->
        val original = chain.request()
        val url = original.url
        // Strip identity headers before any other destination, including redirects.
        if (url.host != "aap.opencharge.top" || url.scheme != "https" || url.port != 443 ||
            url.encodedPath !in PROTECTED_PATHS) {
            val cleaned = original.newBuilder()
                .removeHeader("X-Companion-ID")
                .removeHeader("X-Companion-Challenge")
                .removeHeader("X-Companion-Signature")
                .removeHeader("X-Companion-Version-Code")
                .build()
            chain.proceed(cleaned)
        } else {
            // Signed, non-replayable requests may not be redirected to another host.
            val body = original.body
            val buffer = Buffer()
            body?.writeTo(buffer)
            require(buffer.size <= 128 * 1024) { "Companion API request too large" }
            val bytes = buffer.readByteArray()
            val query = url.encodedQuery?.let { "?$it" } ?: ""
            val target = url.encodedPath + query
            val signed = signedHeaders(context, original.method, target, bytes)
            val builder = original.newBuilder()
            // Recreate the exact bytes that were signed to avoid body transformation.
            if (body != null) builder.method(original.method, bytes.toRequestBody(body.contentType()))
            signed.forEach { (key, value) -> builder.header(key, value) }
            val response = chain.proceed(builder.build())
            if (response.code == 426) {
                val msg = response.peekBody(2048).string()
                response.close()
                throw UpdateRequiredException("Companion update required: $msg")
            }
            response
        }
    }

    private fun authorizedPost(context: Context, path: String, body: ByteArray): String =
        request(context, path, body, signedHeaders(context, "POST", "/$path", body))

    fun mitm(context: Context): C {
        val body = "{}".toByteArray(Charsets.UTF_8)
        val result = JSONObject(authorizedPost(context, "c.php", body))
        return C(result.optString("sha"), result.optString("url").takeIf { it.isNotBlank() })
    }

    /** Public artifact; URL and SHA arrive through the authenticated c.php call.
     * Never attach Companion identity/signature headers to the download host.
     */
    fun downloadMitm(context: Context, address: String?, expectedSha256: String): ByteArray {
        require(expectedSha256.matches(Regex("[0-9a-fA-F]{64}"))) { "Invalid MITM digest" }
        val url = address?.toHttpUrlOrNull() ?: throw IOException("Missing or invalid MITM URL")
        require(url.isHttps && url.username.isEmpty() && url.password.isEmpty()) { "MITM URL must use HTTPS without credentials" }
        val builder = Request.Builder().url(url).get()
        client(context).newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Public MITM download failed: ${response.code}")
            val length = response.body?.contentLength() ?: -1L
            if (length > 64L * 1024 * 1024) throw IOException("MITM bundle too large")
            val bytes = response.body?.byteStream()?.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val part = ByteArray(32 * 1024)
                while (true) {
                    val n = input.read(part)
                    if (n < 0) break
                    if (output.size() + n > 64 * 1024 * 1024) throw IOException("MITM bundle size exceeded")
                    output.write(part, 0, n)
                }
                output.toByteArray()
            } ?: throw IOException("MITM bundle empty")
            if (!sha256(bytes).equals(expectedSha256, ignoreCase=true))
                throw IOException("MITM download SHA-256 mismatch")
            return bytes
        }
    }

    /** Reuses the exact preexisting VariantInfo Moshi JSON schema. */
    fun share(context: Context, value: VariantInfo) {
        val json = Serializer.moshi.adapter(VariantInfo::class.java).toJson(value)
        val body = json.toByteArray(Charsets.UTF_8)
        authorizedPost(context, "share_values.php", body)
    }
}
