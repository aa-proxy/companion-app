package com.github.deadknight.aaproxycompanion.ui.ocrcamera

import com.github.deadknight.aaproxycompanion.service.OcrTunnelService
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class OcrCameraApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    fun getStatus(): OcrCameraServerState {
        val json = JSONObject(getText("/api/v1/status"))
        val config = json.getJSONObject("config")
        val result = json.optJSONObject("result") ?: JSONObject()
        val cameraStatus = json.optJSONObject("camera") ?: JSONObject()
        val battery = if (result.isNull("battery_level_percentage")) null
        else result.optDouble("battery_level_percentage").toFloat()

        val debugLogsJson = cameraStatus.optJSONArray("debug_logs")
        val debugLogs = mutableListOf<CameraDebugLogEntry>()
        if (debugLogsJson != null) {
            for (index in 0 until debugLogsJson.length()) {
                val entry = debugLogsJson.optJSONObject(index) ?: continue
                debugLogs += CameraDebugLogEntry(
                    atMs = entry.optLong("at_ms"),
                    level = entry.optString("level"),
                    event = entry.optString("event"),
                    message = entry.optString("message"),
                )
            }
        }

        return OcrCameraServerState(
            status = OcrCameraStatus(
                serialConnected = json.optBoolean("serial_connected"),
                imageAvailable = json.optBoolean("image_available"),
                ocrRunning = json.optBoolean("ocr_running"),
                text = result.optString("text", ""),
                batteryLevel = battery,
                cameraError = cameraStatus.optString("current_error", "")
                    .takeIf { it.isNotBlank() },
                lastCameraMessage = cameraStatus.optString("last_message", ""),
                framesReceived = cameraStatus.optLong("frames_received", 0),
                lastFrameAtMs = nullableLong(cameraStatus, "last_frame_at_ms"),
                bytesReceived = cameraStatus.optLong("bytes_received", 0),
                readTimeouts = cameraStatus.optLong("read_timeouts", 0),
                imageMarkersSeen = cameraStatus.optLong("image_markers_seen", 0),
                portOpenAttempts = cameraStatus.optLong("port_open_attempts", 0),
                portOpenSuccesses = cameraStatus.optLong("port_open_successes", 0),
                reconnects = cameraStatus.optLong("reconnects", 0),
                lastByteAtMs = nullableLong(cameraStatus, "last_byte_at_ms"),
                debugLogs = debugLogs,
            ),
            camera = CameraSettings.fromJson(config.getJSONObject("camera")),
            ocr = OcrSettings.fromJson(config.getJSONObject("ocr")),
            debug = DebugSettings.fromJson(config.optJSONObject("debug") ?: JSONObject()),
        )
    }

    fun getFullImage(): ByteArray = getBytes("/api/v1/image/full.jpg?ts=${System.currentTimeMillis()}")

    fun applyCamera(settings: CameraSettings) {
        putJson("/api/v1/camera/config", settings.toJson())
    }

    fun applyOcr(settings: OcrSettings) {
        putJson("/api/v1/ocr/config", settings.toJson())
    }

    fun applyDebug(settings: DebugSettings) {
        putJson("/api/v1/debug/config", settings.toJson())
    }

    fun focus() {
        execute(
            Request.Builder()
                .url(OcrTunnelService.LOCAL_BASE_URL + "/api/v1/camera/focus")
                .header("Connection", "close")
                .post(ByteArray(0).toRequestBody(null))
                .build()
        ).close()
    }

    private fun putJson(path: String, json: JSONObject) {
        val body = json.toString().toRequestBody("application/json".toMediaType())
        execute(
            Request.Builder()
                .url(OcrTunnelService.LOCAL_BASE_URL + path)
                .header("Connection", "close")
                .put(body)
                .build()
        ).use { }
    }

    private fun getText(path: String): String = execute(
        Request.Builder()
            .url(OcrTunnelService.LOCAL_BASE_URL + path)
            .header("Connection", "close")
            .get()
            .build()
    ).use { response -> response.body?.string().orEmpty() }

    private fun getBytes(path: String): ByteArray = execute(
        Request.Builder()
            .url(OcrTunnelService.LOCAL_BASE_URL + path)
            .header("Connection", "close")
            .get()
            .build()
    ).use { response -> response.body?.bytes() ?: throw IOException("Empty image response") }

    private fun execute(request: Request): okhttp3.Response {
        val response = client.newCall(request).execute()
        if (!response.isSuccessful) {
            val message = response.body?.string().orEmpty()
            response.close()
            throw IOException("HTTP ${response.code}: $message")
        }
        return response
    }
    private fun nullableLong(json: JSONObject, name: String): Long? =
        if (json.isNull(name)) null else json.optLong(name)

}
