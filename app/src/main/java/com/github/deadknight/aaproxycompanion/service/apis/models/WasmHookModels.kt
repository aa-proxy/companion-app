package com.github.deadknight.aaproxycompanion.service.apis.models

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class WasmRuntimeInfoDto(
    @Json(name = "proxy_version") val proxyVersion: String,
    @Json(name = "wasm_formats") val wasmFormats: List<String>,
    @Json(name = "wit_package") val witPackage: String,
    @Json(name = "wit_world") val witWorld: String,
    @Json(name = "wit_api_version") val witApiVersion: String,
    @Json(name = "wit_sha256") val witSha256: String,
    val features: List<String>,
)

/** GET /wasm-hooks. Extra metadata stays optional for older aa-proxy-rs builds. */
@JsonClass(generateAdapter = true)
data class WasmHookInfoDto(
    val name: String,
    val size: Long,
    val loaded: Boolean,
    val error: String? = null,
    val version: String? = null,
    val description: String? = null,
    val author: String? = null,
    val sha256: String? = null,
)

/** PUT /wasm-hooks/{name} responds before the hot-reload watcher has finished. */
@JsonClass(generateAdapter = true)
data class WasmHookUploadDto(
    val name: String,
    val size: Long,
    val status: String,
)
