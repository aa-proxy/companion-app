package com.github.deadknight.aaproxycompanion.ui.ocrcamera

import org.json.JSONObject

data class NormalizedRoi(
    val x: Float = 0f,
    val y: Float = 0f,
    val width: Float = 1f,
    val height: Float = 1f,
) {
    fun constrained(minSize: Float = 0.02f): NormalizedRoi {
        val w = width.coerceIn(minSize, 1f)
        val h = height.coerceIn(minSize, 1f)
        val safeX = x.coerceIn(0f, 1f - w)
        val safeY = y.coerceIn(0f, 1f - h)
        return copy(x = safeX, y = safeY, width = w, height = h)
    }

    fun toJson(): JSONObject = JSONObject()
        .put("x", x.toDouble())
        .put("y", y.toDouble())
        .put("width", width.toDouble())
        .put("height", height.toDouble())

    companion object {
        fun fromJson(json: JSONObject): NormalizedRoi = NormalizedRoi(
            x = json.optDouble("x", 0.0).toFloat(),
            y = json.optDouble("y", 0.0).toFloat(),
            width = json.optDouble("width", 1.0).toFloat(),
            height = json.optDouble("height", 1.0).toFloat(),
        ).constrained()
    }
}

data class CameraSettings(
    val frameSize: String = "UXGA",
    val jpegQuality: Int = 10,
    val fbCount: Int = 2,
    val captureIntervalMs: Long = 5_000,
    val mirror: Boolean = true,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("frame_size", frameSize)
        .put("jpeg_quality", jpegQuality)
        .put("fb_count", fbCount)
        .put("capture_interval_ms", captureIntervalMs)
        .put("mirror", mirror)

    companion object {
        fun fromJson(json: JSONObject) = CameraSettings(
            frameSize = json.optString("frame_size", "UXGA"),
            jpegQuality = json.optInt("jpeg_quality", 10),
            fbCount = json.optInt("fb_count", 2),
            captureIntervalMs = json.optLong("capture_interval_ms", 5_000),
            mirror = json.optBoolean("mirror", true),
        )
    }
}

data class OcrSettings(
    val rotationDegrees: Int = 0,
    val roi: NormalizedRoi = NormalizedRoi(),
    val ocrIntervalMs: Long = 1_000,
    val stabilityMs: Long = 30_000,
    val allowedChars: String = "0123456789%",
    val upscale: Float = 2f,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("rotation_degrees", rotationDegrees)
        .put("roi", roi.toJson())
        .put("ocr_interval_ms", ocrIntervalMs)
        .put("stability_ms", stabilityMs)
        .put("allowed_chars", allowedChars)
        .put("upscale", upscale.toDouble())

    companion object {
        fun fromJson(json: JSONObject) = OcrSettings(
            rotationDegrees = json.optInt("rotation_degrees", 0),
            roi = NormalizedRoi.fromJson(json.optJSONObject("roi") ?: JSONObject()),
            ocrIntervalMs = json.optLong("ocr_interval_ms", 1_000),
            stabilityMs = json.optLong("stability_ms", 30_000),
            allowedChars = json.optString("allowed_chars", "0123456789%"),
            upscale = json.optDouble("upscale", 2.0).toFloat(),
        )
    }
}

data class DebugSettings(
    val enabled: Boolean = false,
    val queueCapacity: Int = 200,
    val heartbeatIntervalMs: Long = 5_000,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("enabled", enabled)
        .put("queue_capacity", queueCapacity)
        .put("heartbeat_interval_ms", heartbeatIntervalMs)

    companion object {
        fun fromJson(json: JSONObject) = DebugSettings(
            enabled = json.optBoolean("enabled", false),
            queueCapacity = json.optInt("queue_capacity", 200).coerceIn(1, 1_000),
            heartbeatIntervalMs = json.optLong("heartbeat_interval_ms", 5_000)
                .coerceIn(1_000, 60_000),
        )
    }
}

data class CameraDebugLogEntry(
    val atMs: Long,
    val level: String,
    val event: String,
    val message: String,
)

data class OcrCameraStatus(
    val serialConnected: Boolean = false,
    val imageAvailable: Boolean = false,
    val ocrRunning: Boolean = false,
    val text: String = "",
    val batteryLevel: Float? = null,
    val cameraError: String? = null,
    val lastCameraMessage: String = "",
    val framesReceived: Long = 0,
    val lastFrameAtMs: Long? = null,
    val bytesReceived: Long = 0,
    val readTimeouts: Long = 0,
    val imageMarkersSeen: Long = 0,
    val portOpenAttempts: Long = 0,
    val portOpenSuccesses: Long = 0,
    val reconnects: Long = 0,
    val lastByteAtMs: Long? = null,
    val debugLogs: List<CameraDebugLogEntry> = emptyList(),
)

data class OcrCameraServerState(
    val status: OcrCameraStatus,
    val camera: CameraSettings,
    val ocr: OcrSettings,
    val debug: DebugSettings,
)
