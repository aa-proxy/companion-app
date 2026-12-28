package com.github.deadknight.aaproxycompanion.service.apis.models

import android.os.Parcelable
import com.github.deadknight.aaproxycompanion.ui.shared.DoNotStrip
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import kotlinx.parcelize.Parcelize
import kotlinx.parcelize.RawValue

@JsonClass(generateAdapter = true)
@Parcelize
data class CP(
    val a: String,
    val e: String,
    val r: String
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class C(
    val sha: String,
    val url: String?
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class Maker(
    val name: String
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class Makers(
    val list: List<Maker>
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class MakerModel(
    val name: String
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class MakerModels(
    val list: List<MakerModel>
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class MakerModelVariant(
    val name: String,
    val variantId: String? = null
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class MakerModelVariants(
    val list: List<MakerModelVariant>
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class VariantData(
    val name: String,
    val maxRegenWh: Float,
    val cd: Float,
    val calculatedLinear: Float? = null,
    val variantId: String? = null,
    val frontalAreaM2: Double? = null,
    val frontalAreaSource: String? = null,
    val enrichment: Enrichment? = null,
    val baseRequiredInputs: List<String>? = null,
    val automaticRequiredInputs: List<String>? = null
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class VariantInfo(
    val deviceId: String,
    val makerId: Int,
    val maker: String,
    val modelId: Int,
    val model: String,
    val nameId: Int,
    val name: String,
    val mrwh: Float,
    val cd: Float,
    val l: Float,
    val aH: Map<Float, Int>,
    val linearMode: String? = null, // absent in older saved profiles: treat as manual
    val modelVersion: String? = null,
    val protoInputsJson: String? = null,
    val roadLoadModel: String? = null,
    val tyreMode: String? = null,
    val tyreGrade: String? = null,
    val tyreFront: String? = null,
    val tyreRear: String? = null,
    val tyreFrontShare: Double? = null,
    val tyreCrr: Double? = null,
    val staticProfile: String? = null,
    val variantId: String? = null
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class ReleaseInfo(
    val version: String?,
    val name: String?,
    val publishedAt: String?,
    val changelog: String?,
    val assets: List<ReleaseAsset>
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class ReleaseAsset(
    val board: String,
    val url: String,
    val fileName: String,
    val size: Long?,
    val digest: String?
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class AppVersionInfo(
    val version: String,
    val url: String,
    val betaVersion: String,
    val betaUrl: String
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class ConfigValue(
    val typ: String? = null,
    val description: String? = null,
    val values: List<String>? = null,
    val advanced: Boolean? = null,
    val requires: @RawValue Any? = null
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class ConfigValues(
    val title: String? = null,
    val values: Map<String, ConfigValue>? = null,
    val subsections: List<ConfigValues>? = null,
    val advanced: Boolean? = null,
    val requires: @RawValue Any? = null,
    @Json(name = "collapsed_by_default") val collapsedByDefault: Boolean? = null
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class ConfigJson(
    val titles: List<ConfigValues>? = null
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class ConfigValuesFlat(
    var titles: MutableList<ConfigValueFlat>? = null
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class ConfigValueFlat(
    val title: String? = null,
    val key: String,
    val value: ConfigValue
) : Parcelable

@DoNotStrip
data class BLERequest(
    val m: String,
    val pt: String,
    val p: String,
    val b: String? = null,
)

@DoNotStrip
data class BLEResponse(
    val s: Int,
    val pt: String,
    val b: String? = null
)

@DoNotStrip
data class BLEError(
    val status: Int,
    val msg: String? = null
)

@DoNotStrip
enum class SETTINGS_KEYS {
    REMOVE_BT,
    REMOVE_BT_NAME,
    BT_ALIAS,
    BLE_PASSWORD,
    COMPANION_BT_AUTH_TOKEN,
    COMPANION_BT_SETUP_SKIPPED,
    AA_PROXY_RS_BT_MAC,
    LAST_BACKUP,
    ACU,
    ACU_LC,
    USE_MPH,
    TRIP_UPDATE_SPEED,
    AA_DPI,
    SELECTED_PLUGIN,
    PLUGIN_NAVIGATION_1_PACKAGE,
    PLUGIN_NAVIGATION_1_SERVICE,
    PLUGIN_NAVIGATION_2_PACKAGE,
    PLUGIN_NAVIGATION_2_SERVICE,
    PLUGIN_NAVIGATION_3_PACKAGE,
    PLUGIN_NAVIGATION_3_SERVICE,
    PLUGIN_NAVIGATION_4_PACKAGE,
    PLUGIN_NAVIGATION_4_SERVICE,
    PLUGIN_WEATHER_1_PACKAGE,
    PLUGIN_WEATHER_1_SERVICE,
    PLUGIN_WEATHER_2_PACKAGE,
    PLUGIN_WEATHER_2_SERVICE,
    CHECK_BINARY_UPDATE,
    CHECK_APP_UPDATE,
    APP_BETA_CHANNEL,
    DIRECT_CONNECTION,
    DIRECT_CONNECTION_IP,
    CUSTOM_AA_VIEW,
}

@DoNotStrip
data class SettingsData(
    val map: MutableMap<SETTINGS_KEYS, String> = mutableMapOf()
)


@JsonClass(generateAdapter = true)
data class ConfigEntryUpdate(
    val key: String,
    val value: String? = null,
)

@JsonClass(generateAdapter = true)
@Parcelize
data class BatteryData(
    @Json(name="battery_level_percentage") val batteryLevelPercentage: Float? = null,
    @Json(name="battery_level_wh") val batteryLevelWh: Long? = null,
    @Json(name="battery_capacity_wh") val batteryCapacityWh: Long? = null,
    @Json(name="reference_air_density") val referenceAirDensity: Float? = null,
    @Json(name="external_temp_celsius") val externalTempCelsius: Float? = null,
    val runtime: BatteryRuntime? = null
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class BtDeviceDto(
    val mac: String,
    val name: String,
    val paired: Boolean
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class BtDevicesResponse(
    val ok: Boolean,
    val devices: List<BtDeviceDto> = emptyList(),
    val stdout: String? = null,
    val stderr: String? = null,
    val error: String? = null
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class BtRemoveDeviceResponse(
    val ok: Boolean,
    val mac: String? = null,
    val stdout: String? = null,
    val stderr: String? = null,
    val error: String? = null
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class Version(
    val version: String,
    val board: String? = null,
    val model: String? = null
) : Parcelable

@JsonClass(generateAdapter = true)
data class CrashListResponseDto(
    @Json(name = "crash_handler_enabled")
    val crashHandlerEnabled: Boolean = false,
    @Json(name = "crash_dir")
    val crashDir: String = "",
    @Json(name = "files")
    val files: List<CrashFileDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class CrashFileDto(
    @Json(name = "filename")
    val filename: String = "",
    @Json(name = "size_bytes")
    val sizeBytes: Long? = null,
    @Json(name = "modified")
    val modified: String? = null,
)

@JsonClass(generateAdapter = true)
data class CrashDeleteResponseDto(
    @Json(name = "status")
    val status: String = "",
    @Json(name = "deleted")
    val deleted: Int = 0,
    @Json(name = "filename")
    val filename: String = "",
)

@JsonClass(generateAdapter = true)
data class CrashErrorResponseDto(
    @Json(name = "status")
    val status: String = "",
    @Json(name = "message")
    val message: String = "",
)

@JsonClass(generateAdapter = true)
data class CrashClearResponseDto(
    @Json(name = "status")
    val status: String = "",

    @Json(name = "deleted")
    val deleted: Int = 0,
)

//WS Start
@JsonClass(generateAdapter = true)
@Parcelize
data class SubscribeMessage(
    val type: String = "subscribe",
    val topic: String
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class UnsubscribeMessage(
    val type: String = "unsubscribe",
    val topic: String
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class ScriptEventMessage(
    val type: String = "script_event",
    val topic: String,
    val payload: String
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class ServerWsMessage(
    val type: String,
    val topic: String? = null,
    val payload: String? = null,
    val message: String? = null
) : Parcelable
//WS End

@JsonClass(generateAdapter = true)
data class RoadLoadCoefficients(val a: Double, val b: Double, val c: Double)
@JsonClass(generateAdapter = true)
data class RoadLoadPoint(val speedKph: Int, val baselineN: Double, val candidateN: Double, val baselineKw: Double, val candidateKw: Double, val baselineKwh100: Double, val candidateKwh100: Double, val standardN: Double? = null, val standardKw: Double? = null, val standardKwh100: Double? = null, val tyreN: Double? = null, val tyreKw: Double? = null, val tyreKwh100: Double? = null)
@JsonClass(generateAdapter = true)
data class RoadLoadPreview(val schemaVersion: Int, val variant: String, val classification: String, val massKg: Double, val areaM2: Double, val areaSource: String, val group: String, val manualLinear: Boolean, val baseline: RoadLoadCoefficients, val candidate: RoadLoadCoefficients, val points: List<RoadLoadPoint>, val standard: RoadLoadCoefficients? = null, val standardCrr: Double? = null, val tyre: RoadLoadCoefficients? = null, val rollingResistance: RoadLoadTyre? = null)

@JsonClass(generateAdapter = true)
data class RoadLoadTyre(val source: String, val crr: Double, val crrMin: Double? = null, val crrMax: Double? = null, val estimated: Boolean = true)
