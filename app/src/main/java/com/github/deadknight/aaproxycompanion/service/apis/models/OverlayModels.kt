package com.github.deadknight.aaproxycompanion.service.apis.models

import com.squareup.moshi.JsonClass

/** Preserve all overlay.json fields, including settings the basic editor does not expose. */
@JsonClass(generateAdapter = true)
data class OverlayStateDto(
    val enabled: Boolean,
    val text_path: String,
    val overlay: Map<String, Any?>,
    val reconnect_required_for_enable_change: Boolean = true,
    // Added in multi-display aa-proxy-rs; defaults keep older proxy responses readable.
    val display: String = "main",
    val exists: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class OverlayUpdateDto(
    val enabled: Boolean,
    val overlay: Map<String, Any?>,
)

/** GET /overlay/displays: configured injected displays and existing overlay files. */
@JsonClass(generateAdapter = true)
data class OverlayDisplayDto(
    val id: String,
    val label: String,
    val text_path: String,
    val exists: Boolean,
)
