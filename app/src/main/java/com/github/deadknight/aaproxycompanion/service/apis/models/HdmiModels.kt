package com.github.deadknight.aaproxycompanion.service.apis.models

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/** Flat aa-proxy-rs /hdmi settings payload. */
@JsonClass(generateAdapter = true)
data class HdmiSettings(
    val enabled: Boolean = false,
    val device: String = "",
    val display: String = "",
    val rotation: Int = 0,
    val scaling: Boolean = false,
    @Json(name = "crop_enabled") val cropEnabled: Boolean = false,
    @Json(name = "crop_mode") val cropMode: String = "",
    @Json(name = "crop_x") val cropX: Int = 0,
    @Json(name = "crop_y") val cropY: Int = 0,
    @Json(name = "crop_w") val cropW: Int = 0,
    @Json(name = "crop_h") val cropH: Int = 0,
    @Json(name = "reconnect_required") val reconnectRequired: Boolean = false,
)
