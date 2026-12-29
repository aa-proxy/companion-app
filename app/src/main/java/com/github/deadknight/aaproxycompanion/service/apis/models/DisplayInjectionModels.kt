package com.github.deadknight.aaproxycompanion.service.apis.models

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

const val DISPLAY_TYPE_CLUSTER = "DISPLAY_TYPE_CLUSTER"
const val DISPLAY_TYPE_AUXILIARY = "DISPLAY_TYPE_AUXILIARY"

const val VIDEO_800x480 = "VIDEO_800x480"
const val VIDEO_1280x720 = "VIDEO_1280x720"
const val VIDEO_1920x1080 = "VIDEO_1920x1080"
const val VIDEO_2560x1440 = "VIDEO_2560x1440"
const val VIDEO_3840x2160 = "VIDEO_3840x2160"
const val VIDEO_720x1280 = "VIDEO_720x1280"
const val VIDEO_1080x1920 = "VIDEO_1080x1920"
const val VIDEO_1440x2560 = "VIDEO_1440x2560"
const val VIDEO_2160x3840 = "VIDEO_2160x3840"

const val VIDEO_FPS_30 = "VIDEO_FPS_30"
const val VIDEO_FPS_60 = "VIDEO_FPS_60"

const val KEYCODE_NAVIGATION = "KEYCODE_NAVIGATION"
const val KEYCODE_TURN_CARD = "KEYCODE_TURN_CARD"

val DisplayInjectionResolutions = listOf(
    VIDEO_800x480,
    VIDEO_1280x720,
    VIDEO_1920x1080,
    VIDEO_2560x1440,
    VIDEO_3840x2160,
    VIDEO_720x1280,
    VIDEO_1080x1920,
    VIDEO_1440x2560,
    VIDEO_2160x3840,
)

val DisplayInjectionFrameRates = listOf(
    VIDEO_FPS_30,
    VIDEO_FPS_60,
)

val AuxInitialContentKeycodes = listOf(
    KEYCODE_NAVIGATION,
    KEYCODE_TURN_CARD,
)

@JsonClass(generateAdapter = true)
data class DisplayInjectionResponse(
    val enabled: Boolean = true,
    @Json(name = "requires_reconnect") val requiresReconnect: Boolean = true,
    @Json(name = "display_id_mode") val displayIdMode: String = "auto_max_plus_one",
    val file: String = "",
    val displays: List<InjectDisplayProfile> = emptyList(),
    val outputs: List<DrmOutputProfile> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class DisplayInjectionInsets(
    @Json(name = "top") val top: Int? = null,
    @Json(name = "bottom") val bottom: Int? = null,
    @Json(name = "left") val left: Int? = null,
    @Json(name = "right") val right: Int? = null,
) {
    fun topOrZero(): Int = top ?: 0
    fun bottomOrZero(): Int = bottom ?: 0
    fun leftOrZero(): Int = left ?: 0
    fun rightOrZero(): Int = right ?: 0
}

@JsonClass(generateAdapter = true)
data class InjectDisplayProfile(
    val id: String = "",
    val name: String = "",
    val enabled: Boolean = true,
    @Json(name = "display_type") val displayType: String = DISPLAY_TYPE_AUXILIARY,
    @Json(name = "codec_resolution") val codecResolution: String = VIDEO_1280x720,
    @Json(name = "frame_rate") val frameRate: String = VIDEO_FPS_30,
    @Json(name = "initial_content_keycode") val initialContentKeycode: String? = null,
    @Json(name = "width_margin") val widthMargin: Int = 0,
    @Json(name = "height_margin") val heightMargin: Int = 0,
    @Json(name = "content_insets") val contentInsets: DisplayInjectionInsets? = null,
    @Json(name = "stable_content_insets") val stableContentInsets: DisplayInjectionInsets? = null,
    val density: Int = 160,
    @Json(name = "viewing_distance") val viewingDistance: Int = 300,
    @Json(name = "touch_width") val touchWidth: Int = 1280,
    @Json(name = "touch_height") val touchHeight: Int = 720,
    @Json(name = "input_touchscreen") val inputTouchscreen: Boolean = true,
    @Json(name = "input_source") val inputSource: Boolean = true,
    var mediaId: String? = null
)

@JsonClass(generateAdapter = true)
data class DisplayInjectionSettingsUpdate(
    val enabled: Boolean? = null,
    val outputs: List<DrmOutputProfile>? = null,
)

@JsonClass(generateAdapter = true)
data class DrmOutputProfile(
    val id: String = "",
    val enabled: Boolean = false,
    val device: String = "/dev/dri/card0",
    val connector: String = "",
    val display: String = "main",
    val rotation: Int = 0,
    val scaling: Boolean = true,
    @Json(name = "crop_enabled") val cropEnabled: Boolean = false,
    @Json(name = "crop_mode") val cropMode: String = "percent",
    @Json(name = "crop_x") val cropX: Int = 0,
    @Json(name = "crop_y") val cropY: Int = 0,
    @Json(name = "crop_w") val cropW: Int = 0,
    @Json(name = "crop_h") val cropH: Int = 0,
    @Json(name = "touch_enabled") val touchEnabled: Boolean = false,
    @Json(name = "touch_device") val touchDevice: String = "",
    @Json(name = "touch_width") val touchWidth: Int = 1280,
    @Json(name = "touch_height") val touchHeight: Int = 720,
    @Json(name = "touch_rotation") val touchRotation: Int = 0,
)

fun defaultDrmOutputProfile(index: Int): DrmOutputProfile = DrmOutputProfile(
    id = "output-$index",
)

val InjectDisplayProfile.isCluster: Boolean
    get() = displayType == DISPLAY_TYPE_CLUSTER

val InjectDisplayProfile.isAuxiliary: Boolean
    get() = displayType == DISPLAY_TYPE_AUXILIARY

fun defaultClusterProfile(existing: InjectDisplayProfile? = null): InjectDisplayProfile {
    return existing ?: InjectDisplayProfile(
        id = "",
        name = "Cluster 1",
        displayType = DISPLAY_TYPE_CLUSTER,
        codecResolution = VIDEO_1920x1080,
        frameRate = VIDEO_FPS_60,
        initialContentKeycode = null,
        widthMargin = 270,
        heightMargin = 344,
        density = 180,
        viewingDistance = 100,
        touchWidth = 1280,
        touchHeight = 720,
        inputTouchscreen = false,
        inputSource = true,
    )
}

fun defaultAuxProfile(index: Int): InjectDisplayProfile {
    return InjectDisplayProfile(
        id = "",
        name = "Auxiliary $index",
        displayType = DISPLAY_TYPE_AUXILIARY,
        codecResolution = VIDEO_1280x720,
        frameRate = VIDEO_FPS_30,
        initialContentKeycode = KEYCODE_NAVIGATION,
        widthMargin = 0,
        heightMargin = 0,
        density = 160,
        viewingDistance = 300,
        touchWidth = 1280,
        touchHeight = 720,
        inputTouchscreen = false,
        inputSource = true,
    )
}
