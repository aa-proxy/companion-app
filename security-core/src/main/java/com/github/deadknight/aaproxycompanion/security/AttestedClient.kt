package com.github.deadknight.aaproxycompanion.security

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.Proxy
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.Signature
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import java.util.concurrent.TimeUnit


/** Shared attestation/signing implementation. Credentials stay scoped to their enrollment role. */
class AttestedClient(private val keyAlias: String, private val pref: String) {
    companion object {
        const val SERVER = "https://aap.opencharge.top/"
        private const val KEYSTORE = "AndroidKeyStore"
        private const val deviceIdKey = "registered-device-id"
    }
    private val lock = Any()
    private var registrationRetryAfterMs = 0L
    private class ServerHttpException(val status: Int, message: String) : IOException(message)
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private fun b64(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun from64(str: String) = Base64.decode(str, Base64.DEFAULT)
    fun sha256(bytes: ByteArray) = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }

    fun client(context: Context): OkHttpClient {
        val b = OkHttpClient.Builder()
            .proxy(Proxy.NO_PROXY)
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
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
        } ?: networks.firstOrNull { n ->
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

    fun request(context: Context, path: String, body: ByteArray, headers: Map<String, String> = emptyMap()): String {
        require(path in setOf("auth/v1/challenge", "auth/v1/register", "c.php", "share_values.php")) { "Invalid secure POST path" }
        val url = SERVER + path
        val builder = Request.Builder().url(url).post(body.toRequestBody(jsonType))
        headers.forEach { (key,value) -> builder.header(key,value) }
        client(context).newCall(builder.build()).execute().use { response ->
            val text = response.body?.string() ?: ""
            if (response.code == 426) throw AuthUpdateRequiredException("Companion update required: $text")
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
            keyAlias, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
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
        val prefs = context.getSharedPreferences(pref, Context.MODE_PRIVATE)
        val old = prefs.getString(deviceIdKey, null)
        if (old != null && keyStore().containsAlias(keyAlias)) return@synchronized old
        if (SystemClock.elapsedRealtime() < registrationRetryAfterMs) {
            throw IOException("Companion registration temporarily paused after a failed attempt; retry later")
        }
        try {
            // Only generate new keys with a fresh server attestation challenge.
            val ch = challenge(context,"register")
            val store = keyStore()
            if (store.containsAlias(keyAlias)) store.deleteEntry(keyAlias)
            createKey(ch.nonce)
            val certs = keyStore().getCertificateChain(keyAlias)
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
            if (!prefs.edit().putString(deviceIdKey,id).commit()) {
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


    fun versionCode(context: Context): Long {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        @Suppress("DEPRECATION")
        return if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
    }

    fun signedHeaders(context: Context, method: String, target: String, body: ByteArray): Map<String, String> {
        val id = registeredId(context)
        val challenge = challenge(context, "api")
        val version = versionCode(context)
        val payload = "AAPR-COMPANION-V2\napi\n${challenge.id}\n${sha256(body)}\n$method\n$target\n$version\n"
            .toByteArray(Charsets.UTF_8)
        val key = keyStore().getKey(keyAlias, null) as? java.security.PrivateKey
            ?: throw IOException("Companion Keystore key unavailable")
        val signature = Signature.getInstance("SHA256withECDSA").apply { initSign(key); update(payload) }.sign()
        return mapOf(
            "X-Companion-ID" to id,
            "X-Companion-Challenge" to challenge.id,
            "X-Companion-Signature" to b64(signature),
            "X-Companion-Version-Code" to version.toString()
        )
    }

}

class AuthUpdateRequiredException(message: String) : IOException(message)
