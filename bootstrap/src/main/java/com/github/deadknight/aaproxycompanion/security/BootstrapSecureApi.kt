package com.github.deadknight.aaproxycompanion.security

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * NO embedded API secret, NO release.jks private key, NO reliance on Android ID.
 * Server verifies the shared APK identity and assigns a restricted bootstrap scope.
 * Signatures are bound to method, URL target, body, APK versionCode and one-use challenge.
 */
object BootstrapSecureApi {
    private const val SERVER = AttestedClient.SERVER
    private val auth = AttestedClient("bootstrap-v2-hardware-auth", "bootstrap-secure-auth-v2")
    class UpdateRequiredException(message: String) : IOException(message)
    private fun readJson(response: okhttp3.Response): String {
        val source = response.body?.source() ?: throw IOException("Empty bootstrap response")
        if (source.request(128L * 1024 + 1)) throw IOException("Bootstrap response too large")
        return source.readUtf8()
    }

    private fun signedGet(context: Context, request: Request): Request {
        val url = request.url
        require(request.method == "GET" && url.isHttps && url.host == "aap.opencharge.top" &&
            url.port == 443 && url.username.isEmpty() && url.password.isEmpty() && url.fragment == null &&
            url.encodedPath == "/bootstrap_version.php") {
            "Invalid bootstrap API destination"
        }
        val target = url.encodedPath + (url.encodedQuery?.let { "?$it" } ?: "")
        val builder = request.newBuilder()
        auth.signedHeaders(context, "GET", target, ByteArray(0)).forEach { (key, value) -> builder.header(key, value) }
        return builder.build()
    }

    fun fetchCatalog(context: Context): BootstrapCatalog {
        val request = Request.Builder().url(SERVER + "bootstrap_version.php").get().build()
        auth.client(context).newCall(signedGet(context, request)).execute().use { response ->
            if (response.code == 426) throw UpdateRequiredException("Bootstrap update required (HTTP 426)")
            if (!response.isSuccessful) throw IOException("Bootstrap version service: HTTP ${response.code}")
            val json = JSONObject(readJson(response))
            return BootstrapCatalog(
                BootstrapArtifact(json.getString("version"), json.getString("url")),
                BootstrapArtifact(json.getString("betaVersion"), json.getString("betaUrl")))
        }
    }

    // Deliberately independent of AttestedClient: no auth headers sent to GitHub/CDN.
    // Follow HTTPS redirects (GitHub release assets), never HTTPS-to-HTTP redirects.
    fun downloadClient(): OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(false)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
}
