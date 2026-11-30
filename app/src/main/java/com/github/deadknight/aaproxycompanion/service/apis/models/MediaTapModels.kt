package com.github.deadknight.aaproxycompanion.service.apis.models

import android.os.Parcelable
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import kotlinx.parcelize.Parcelize

@JsonClass(generateAdapter = true)
data class MediaTapsResponse(
    val available: Boolean,
    val reason: String? = null,
    val endpoints: List<MediaTapEndpoint> = emptyList()
)

@JsonClass(generateAdapter = true)
@Parcelize
data class MediaTapEndpoint(
    @Json(name = "endpoint_id")
    val endpointId: String,

    @Json(name = "inject_display_id")
    val injectDisplayId: String? = null,

    val label: String,
    val kind: String,

    @Json(name = "display_type")
    val displayType: String? = null,

    @Json(name = "audio_stream_type")
    val audioStreamType: String? = null,

    /**
     * Android-side reverse port. aa-proxy-rs connects to this port after POST /media-taps/{endpoint_id}/open.
     */
    val port: Int,
    @Json(name = "direct_port")
    val directPort: Int
) : Parcelable {
    val isVideo: Boolean
        get() = kind.equals("video", ignoreCase = true)

    val isAudio: Boolean
        get() = kind.equals("audio", ignoreCase = true)

    val displayTitle: String
        get() = when {
            !injectDisplayId.isNullOrBlank() -> "$label ($injectDisplayId)"
            !audioStreamType.isNullOrBlank() -> "$label ($audioStreamType)"
            else -> label
        }
}

@JsonClass(generateAdapter = true)
data class OpenMediaTapResponse(
    val status: String? = null,

    @Json(name = "endpoint_id")
    val endpointId: String? = null,

    val label: String? = null,
    val kind: String? = null,
    val port: Int? = null,
    val message: String? = null
)
