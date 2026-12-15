package com.github.deadknight.aaproxycompanion.ui.wasm

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Fixed, trusted public registry; no GitHub REST API or proxy changes. */
internal const val WASM_REGISTRY_URL =
    "https://raw.githubusercontent.com/aa-proxy/wasm-catalog-registry/main/catalog.json"

@JsonClass(generateAdapter = true)
internal data class WasmCatalogDocument(
    @Json(name = "schema_version") val schemaVersion: Int,
    val scripts: List<WasmCatalogEntry>,
)

/** The catalog holds enough metadata to browse, verify and install with a single GET. */
@JsonClass(generateAdapter = true)
internal data class WasmCatalogEntry(
    val id: String,
    val name: String,
    val filename: String,
    val version: String,
    val description: String = "",
    val author: String = "",
    val category: String = "Other",
    @Json(name = "download_url") val downloadUrl: String = "",
    val sha256: String,
    @Json(name = "size_bytes") val sizeBytes: Long? = null,
    @Json(name = "min_proxy_version") val minProxyVersion: String? = null,
    @Json(name = "wasm_format") val wasmFormat: String? = null,
    @Json(name = "wit_package") val witPackage: String? = null,
    @Json(name = "wit_world") val witWorld: String? = null,
    @Json(name = "wit_api_version") val witApiVersion: String? = null,
    @Json(name = "wit_sha256") val witSha256: String? = null,
    @Json(name = "required_features") val requiredFeatures: List<String>? = null,
)

/** Large description/changelog is fetched only after user taps Details. */
@JsonClass(generateAdapter = true)
internal data class WasmModuleInfo(
    val id: String,
    val name: String = "",
    val description: String = "",
    val author: String = "",
    @Json(name = "source_url") val sourceUrl: String? = null,
    val capabilities: List<String> = emptyList(),
    val releases: List<WasmModuleRelease> = emptyList(),
)

@JsonClass(generateAdapter = true)
internal data class WasmModuleRelease(
    val version: String,
    val changelog: String = "",
)

internal fun WasmCatalogEntry.needsCompatibility(): Boolean =
    listOf(wasmFormat, minProxyVersion, witPackage, witWorld, witApiVersion, witSha256, requiredFeatures).any { it != null }

internal fun WasmCatalogEntry.checkCompatibility(
    runtime: com.github.deadknight.aaproxycompanion.service.apis.models.WasmRuntimeInfoDto,
) {
    if (wasmFormat != null && (wasmFormat !in setOf("core", "component") || wasmFormat !in runtime.wasmFormats))
        throw IOException("Unsupported WASM format")
    if (minProxyVersion != null && !WasmCatalogRules.versionAtLeast(runtime.proxyVersion, minProxyVersion))
        throw IOException("Requires aa-proxy-rs $minProxyVersion or newer (device reports ${runtime.proxyVersion})")
    if (listOf(witPackage, witWorld, witApiVersion, witSha256).any { it != null }) {
        if (witPackage.isNullOrBlank() || witWorld.isNullOrBlank() || witApiVersion.isNullOrBlank() ||
            witSha256 == null || !WasmCatalogRules.validHash(witSha256) ||
            witPackage != runtime.witPackage || witWorld != runtime.witWorld || witApiVersion != runtime.witApiVersion ||
            !witSha256.equals(runtime.witSha256, ignoreCase = true))
            throw IOException("WIT compatibility mismatch")
    }
    if (requiredFeatures != null && (requiredFeatures.size > 32 || !runtime.features.containsAll(requiredFeatures)))
        throw IOException("Required host features unavailable")
}

internal object WasmCatalogClient {
    private const val MAX_CATALOG_BYTES = 1024 * 1024
    private const val MAX_INFO_BYTES = 128 * 1024
    private const val MAX_ENTRIES = 200
    private const val CACHE_TTL_MS = 30 * 60 * 1000L
    private val client = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .build()
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(WasmCatalogDocument::class.java)
    private val infoAdapter = moshi.adapter(WasmModuleInfo::class.java)
    private var catalogCache: Pair<Long, List<WasmCatalogEntry>>? = null
    private val infoCache = mutableMapOf<String, WasmModuleInfo>()

    private fun verifiedUrl(raw: String): HttpUrl? {
        val parsed = raw.toHttpUrlOrNull() ?: return null
        return parsed.takeIf {
            it.isHttps && it.username.isEmpty() && it.password.isEmpty() && it.host.isNotEmpty()
        }
    }

    private fun fetchLimited(rawUrl: String, maxBytes: Int): ByteArray {
        var url = verifiedUrl(rawUrl)
            ?: throw IOException("Only HTTPS URLs without embedded credentials are accepted")
        repeat(5) {
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { response ->
                if (response.code in setOf(301, 302, 303, 307, 308)) {
                    val location = response.header("Location") ?: throw IOException("Redirect without Location")
                    val resolved = url.resolve(location)
                        ?: throw IOException("Bad redirect address")
                    url = verifiedUrl(resolved.toString())
                        ?: throw IOException("Insecure redirect blocked")
                } else {
                    if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                    val body = response.body ?: throw IOException("No response body")
                    if (body.contentLength() > maxBytes) throw IOException("Download exceeds size limit")
                    val output = ByteArrayOutputStream()
                    body.byteStream().use { input ->
                        val buffer = ByteArray(8192)
                        var size = 0
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            if (count == 0) continue
                            if (count > maxBytes - size) throw IOException("Download exceeds size limit")
                            size += count
                            output.write(buffer, 0, count)
                        }
                    }
                    return output.toByteArray()
                }
            }
        }
        throw IOException("Too many HTTPS redirects")
    }

    /** v2 derives the artifact URL from a constrained id and version. No per-item info GET. */
    private fun moduleUrl(item: WasmCatalogEntry): String {
        val base = WASM_REGISTRY_URL.removeSuffix("catalog.json")
        return "${base}modules/${item.id}/${item.id}-${item.version}.wasm"
    }

    suspend fun fetchCatalog(force: Boolean = false): List<WasmCatalogEntry> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cached = synchronized(this@WasmCatalogClient) { catalogCache }
        if (!force && cached != null && now - cached.first in 0..CACHE_TTL_MS) {
            return@withContext cached.second
        }
        val bytes = fetchLimited(WASM_REGISTRY_URL, MAX_CATALOG_BYTES)
        val data = adapter.fromJson(bytes.toString(Charsets.UTF_8)) ?: throw IOException("Empty catalog")
        if (data.schemaVersion != 2) throw IOException("Unsupported catalog schema_version: ${data.schemaVersion}; expected 2")
        if (data.scripts.size > MAX_ENTRIES) throw IOException("Catalog exceeds $MAX_ENTRIES scripts")
        val ids = mutableSetOf<String>()
        val filenames = mutableSetOf<String>()
        val validated = data.scripts.map { item ->
            if (!WasmCatalogRules.validId(item.id)) throw IOException("Invalid ID: ${item.id.take(60)}")
            if (!WasmCatalogRules.validFilename(item.filename)) throw IOException("Invalid filename for ${item.id}")
            if (item.name.isBlank() || item.name.length > 100) throw IOException("Invalid title for ${item.id}")
            if (item.version.isBlank() || item.version.length > 60 ||
                !item.version.all { it.isLetterOrDigit() || it == '-' || it == '_' || it == '.' })
                throw IOException("Invalid version for ${item.id}")
            if (item.description.length > 300 || item.author.length > 100 || item.category.length > 60)
                throw IOException("Summary metadata too long for ${item.id}")
            if (!WasmCatalogRules.validHash(item.sha256)) throw IOException("Invalid SHA-256 for ${item.id}")
            if (item.sizeBytes != null && item.sizeBytes !in 8..WasmImport.MAX_BYTES.toLong())
                throw IOException("Invalid WASM size for ${item.id}")
            if (!ids.add(item.id) || !filenames.add(item.filename))
                throw IOException("Duplicate ID or installed filename: ${item.id}")
            item.copy(downloadUrl = moduleUrl(item))
        }
        synchronized(this@WasmCatalogClient) { catalogCache = System.currentTimeMillis() to validated }
        validated
    }

    suspend fun fetchInfo(id: String): WasmModuleInfo = withContext(Dispatchers.IO) {
        if (!WasmCatalogRules.validId(id)) throw IOException("Invalid module ID")
        synchronized(this@WasmCatalogClient) { infoCache[id] }?.let { return@withContext it }
        val url = WASM_REGISTRY_URL.removeSuffix("catalog.json") + "modules/$id/info.json"
        val info = infoAdapter.fromJson(fetchLimited(url, MAX_INFO_BYTES).toString(Charsets.UTF_8))
            ?: throw IOException("Empty info.json")
        if (info.id != id) throw IOException("Module ID mismatch in info.json")
        if (info.description.length > 24000 || info.releases.size > 80 ||
            info.capabilities.size > 40 || info.capabilities.any { it.length > 200 } ||
            info.releases.any { it.version.length > 60 || it.changelog.length > 5000 })
            throw IOException("Module details exceed limits")
        synchronized(this@WasmCatalogClient) { infoCache[id] = info }
        info
    }

    suspend fun downloadVerified(item: WasmCatalogEntry): ByteArray = withContext(Dispatchers.IO) {
        val bytes = fetchLimited(moduleUrl(item), WasmImport.MAX_BYTES)
        val format = WasmCatalogRules.wasmFormat(bytes)
        if (format == null || (item.wasmFormat != null && item.wasmFormat != format))
            throw IOException("Invalid WASM magic/version or catalog format mismatch")
        if (item.sizeBytes != null && bytes.size.toLong() != item.sizeBytes)
            throw IOException("Size mismatch: catalog ${item.sizeBytes}, downloaded ${bytes.size}")
        val actual = WasmCatalogRules.sha256(bytes)
        if (!actual.equals(item.sha256, ignoreCase = true))
            throw IOException("SHA-256 mismatch: module was not installed")
        bytes
    }
}
