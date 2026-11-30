@file:Suppress("unused")

package com.github.deadknight.aaproxycompanion.service.apis.models

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * DTOs for GET /service-discovery-response.
 *
 * These names follow protobuf JSON mapping produced by protobuf-json-mapping:
 * - snake_case proto fields become lowerCamelCase JSON keys
 * - enum values are emitted as strings
 * - bytes fields are emitted as base64 strings
 */
@JsonClass(generateAdapter = true)
data class ServiceDiscoveryResponseDto(
    @Json(name = "services") val services: List<ServiceDto> = emptyList(),
    @Json(name = "make") val make: String? = null,
    @Json(name = "model") val model: String? = null,
    @Json(name = "year") val year: String? = null,
    @Json(name = "vehicleId") val vehicleId: String? = null,
    @Json(name = "driverPosition") val driverPosition: String? = null,
    @Json(name = "headUnitMake") val headUnitMake: String? = null,
    @Json(name = "headUnitModel") val headUnitModel: String? = null,
    @Json(name = "headUnitSoftwareBuild") val headUnitSoftwareBuild: String? = null,
    @Json(name = "headUnitSoftwareVersion") val headUnitSoftwareVersion: String? = null,
    @Json(name = "canPlayNativeMediaDuringVr") val canPlayNativeMediaDuringVr: Boolean? = null,
    @Json(name = "sessionConfiguration") val sessionConfiguration: Int? = null,
    @Json(name = "displayName") val displayName: String? = null,
    @Json(name = "probeForSupport") val probeForSupport: Boolean? = null,
    @Json(name = "connectionConfiguration") val connectionConfiguration: ConnectionConfigurationDto? = null,
    @Json(name = "headunitInfo") val headunitInfo: HeadUnitInfoDto? = null,
)

@JsonClass(generateAdapter = true)
data class HeadUnitInfoDto(
    @Json(name = "make") val make: String? = null,
    @Json(name = "model") val model: String? = null,
    @Json(name = "year") val year: String? = null,
    @Json(name = "vehicleId") val vehicleId: String? = null,
    @Json(name = "headUnitMake") val headUnitMake: String? = null,
    @Json(name = "headUnitModel") val headUnitModel: String? = null,
    @Json(name = "headUnitSoftwareBuild") val headUnitSoftwareBuild: String? = null,
    @Json(name = "headUnitSoftwareVersion") val headUnitSoftwareVersion: String? = null,
)

@JsonClass(generateAdapter = true)
data class ServiceDto(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "sensorSourceService") val sensorSourceService: SensorSourceServiceDto? = null,
    @Json(name = "mediaSinkService") val mediaSinkService: MediaSinkServiceDto? = null,
    @Json(name = "inputSourceService") val inputSourceService: InputSourceServiceDto? = null,
    @Json(name = "mediaSourceService") val mediaSourceService: MediaSourceServiceDto? = null,
    @Json(name = "bluetoothService") val bluetoothService: BluetoothServiceDto? = null,
    @Json(name = "radioService") val radioService: RadioServiceDto? = null,
    @Json(name = "navigationStatusService") val navigationStatusService: NavigationStatusServiceDto? = null,
    @Json(name = "mediaPlaybackService") val mediaPlaybackService: MediaPlaybackStatusServiceDto? = null,
    @Json(name = "phoneStatusService") val phoneStatusService: PhoneStatusServiceDto? = null,
    @Json(name = "mediaBrowserService") val mediaBrowserService: MediaBrowserServiceDto? = null,
    @Json(name = "vendorExtensionService") val vendorExtensionService: VendorExtensionServiceDto? = null,
    @Json(name = "genericNotificationService") val genericNotificationService: GenericNotificationServiceDto? = null,
    @Json(name = "wifiProjectionService") val wifiProjectionService: WifiProjectionServiceDto? = null,
)

@JsonClass(generateAdapter = true)
data class ConnectionConfigurationDto(
    @Json(name = "pingConfiguration") val pingConfiguration: PingConfigurationDto? = null,
    @Json(name = "wirelessTcpConfiguration") val wirelessTcpConfiguration: WirelessTcpConfigurationDto? = null,
)

@JsonClass(generateAdapter = true)
data class PingConfigurationDto(
    @Json(name = "timeoutMs") val timeoutMs: Long? = null,
    @Json(name = "intervalMs") val intervalMs: Long? = null,
    @Json(name = "highLatencyThresholdMs") val highLatencyThresholdMs: Long? = null,
    @Json(name = "trackedPingCount") val trackedPingCount: Long? = null,
)

@JsonClass(generateAdapter = true)
data class WirelessTcpConfigurationDto(
    @Json(name = "socketReceiveBufferSizeKb") val socketReceiveBufferSizeKb: Long? = null,
    @Json(name = "socketSendBufferSizeKb") val socketSendBufferSizeKb: Long? = null,
    @Json(name = "socketReadTimeoutMs") val socketReadTimeoutMs: Long? = null,
)

@JsonClass(generateAdapter = true)
data class SensorSourceServiceDto(
    @Json(name = "sensors") val sensors: List<SensorDto> = emptyList(),
    @Json(name = "locationCharacterization") val locationCharacterization: Long? = null,
    @Json(name = "supportedFuelTypes") val supportedFuelTypes: List<String> = emptyList(),
    @Json(name = "supportedEvConnectorTypes") val supportedEvConnectorTypes: List<String> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class SensorDto(
    @Json(name = "sensorType") val sensorType: String? = null,
)

@JsonClass(generateAdapter = true)
data class MediaSinkServiceDto(
    @Json(name = "availableType") val availableType: String? = null,
    @Json(name = "audioType") val audioType: String? = null,
    @Json(name = "audioConfigs") val audioConfigs: List<AudioConfigurationDto> = emptyList(),
    @Json(name = "videoConfigs") val videoConfigs: List<VideoConfigurationDto> = emptyList(),
    @Json(name = "availableWhileInCall") val availableWhileInCall: Boolean? = null,
    @Json(name = "displayId") val displayId: Long? = null,
    @Json(name = "displayType") val displayType: String? = null,
    @Json(name = "initialContentKeycode") val initialContentKeycode: String? = null,
)

@JsonClass(generateAdapter = true)
data class MediaSourceServiceDto(
    @Json(name = "availableType") val availableType: String? = null,
    @Json(name = "audioConfig") val audioConfig: AudioConfigurationDto? = null,
    @Json(name = "availableWhileInCall") val availableWhileInCall: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class AudioConfigurationDto(
    @Json(name = "samplingRate") val samplingRate: Long? = null,
    @Json(name = "numberOfBits") val numberOfBits: Long? = null,
    @Json(name = "numberOfChannels") val numberOfChannels: Long? = null,
)

@JsonClass(generateAdapter = true)
data class VideoConfigurationDto(
    @Json(name = "codecResolution") val codecResolution: String? = null,
    @Json(name = "frameRate") val frameRate: String? = null,
    @Json(name = "widthMargin") val widthMargin: Long? = null,
    @Json(name = "heightMargin") val heightMargin: Long? = null,
    @Json(name = "density") val density: Long? = null,
    @Json(name = "decoderAdditionalDepth") val decoderAdditionalDepth: Long? = null,
    @Json(name = "viewingDistance") val viewingDistance: Long? = null,
    @Json(name = "pixelAspectRatioE4") val pixelAspectRatioE4: Long? = null,
    @Json(name = "realDensity") val realDensity: Long? = null,
    @Json(name = "videoCodecType") val videoCodecType: String? = null,
    @Json(name = "uiConfig") val uiConfig: UiConfigDto? = null,
)

@JsonClass(generateAdapter = true)
data class UiConfigDto(
    @Json(name = "margins") val margins: InsetsDto? = null,
    @Json(name = "contentInsets") val contentInsets: InsetsDto? = null,
    @Json(name = "stableContentInsets") val stableContentInsets: InsetsDto? = null,
    @Json(name = "uiTheme") val uiTheme: String? = null,
)

@JsonClass(generateAdapter = true)
data class InsetsDto(
    @Json(name = "top") val top: Long? = null,
    @Json(name = "bottom") val bottom: Long? = null,
    @Json(name = "left") val left: Long? = null,
    @Json(name = "right") val right: Long? = null,
)

@JsonClass(generateAdapter = true)
data class InputSourceServiceDto(
    @Json(name = "keycodesSupported") val keycodesSupported: List<Int> = emptyList(),
    @Json(name = "touchscreen") val touchscreen: List<TouchScreenDto> = emptyList(),
    @Json(name = "touchpad") val touchpad: List<TouchPadDto> = emptyList(),
    @Json(name = "feedbackEventsSupported") val feedbackEventsSupported: List<String> = emptyList(),
    @Json(name = "displayId") val displayId: Long? = null,
)

@JsonClass(generateAdapter = true)
data class TouchScreenDto(
    @Json(name = "width") val width: Int? = null,
    @Json(name = "height") val height: Int? = null,
    @Json(name = "type") val type: String? = null,
    @Json(name = "isSecondary") val isSecondary: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class TouchPadDto(
    @Json(name = "width") val width: Int? = null,
    @Json(name = "height") val height: Int? = null,
    @Json(name = "uiNavigation") val uiNavigation: Boolean? = null,
    @Json(name = "physicalWidth") val physicalWidth: Int? = null,
    @Json(name = "physicalHeight") val physicalHeight: Int? = null,
    @Json(name = "uiAbsolute") val uiAbsolute: Boolean? = null,
    @Json(name = "tapAsSelect") val tapAsSelect: Boolean? = null,
    @Json(name = "sensitivity") val sensitivity: Int? = null,
)

@JsonClass(generateAdapter = true)
data class BluetoothServiceDto(
    @Json(name = "carAddress") val carAddress: String? = null,
    @Json(name = "supportedPairingMethods") val supportedPairingMethods: List<String> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class RadioServiceDto(
    @Json(name = "radioProperties") val radioProperties: List<RadioPropertiesDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class RadioPropertiesDto(
    @Json(name = "radioId") val radioId: Int? = null,
    @Json(name = "type") val type: String? = null,
    @Json(name = "channelRange") val channelRange: List<RangeDto> = emptyList(),
    @Json(name = "channelSpacings") val channelSpacings: List<Int> = emptyList(),
    @Json(name = "channelSpacing") val channelSpacing: Int? = null,
    @Json(name = "backgroundTuner") val backgroundTuner: Boolean? = null,
    @Json(name = "region") val region: String? = null,
    @Json(name = "rds") val rds: String? = null,
    @Json(name = "afSwitch") val afSwitch: Boolean? = null,
    @Json(name = "ta") val ta: Boolean? = null,
    @Json(name = "trafficService") val trafficService: String? = null,
    @Json(name = "audioLoopback") val audioLoopback: Boolean? = null,
    @Json(name = "muteCapability") val muteCapability: Boolean? = null,
    @Json(name = "stationPresetsAccess") val stationPresetsAccess: Int? = null,
)

@JsonClass(generateAdapter = true)
data class RangeDto(
    @Json(name = "min") val min: Int? = null,
    @Json(name = "max") val max: Int? = null,
)

@JsonClass(generateAdapter = true)
data class NavigationStatusServiceDto(
    @Json(name = "minimumIntervalMs") val minimumIntervalMs: Int? = null,
    @Json(name = "type") val type: String? = null,
    @Json(name = "imageOptions") val imageOptions: NavigationImageOptionsDto? = null,
)

@JsonClass(generateAdapter = true)
data class NavigationImageOptionsDto(
    @Json(name = "height") val height: Int? = null,
    @Json(name = "width") val width: Int? = null,
    @Json(name = "colourDepthBits") val colourDepthBits: Int? = null,
)

@JsonClass(generateAdapter = true)
data class VendorExtensionServiceDto(
    @Json(name = "serviceName") val serviceName: String? = null,
    @Json(name = "packageWhiteList") val packageWhiteList: List<String> = emptyList(),
    /** Base64 encoded protobuf bytes field. */
    @Json(name = "data") val data: String? = null,
)

@JsonClass(generateAdapter = true)
data class WifiProjectionServiceDto(
    @Json(name = "carWifiBssid") val carWifiBssid: String? = null,
)

@JsonClass(generateAdapter = true)
data class MediaPlaybackStatusServiceDto(
    @Json(name = "_") val unused: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class PhoneStatusServiceDto(
    @Json(name = "_") val unused: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class MediaBrowserServiceDto(
    @Json(name = "_") val unused: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class GenericNotificationServiceDto(
    @Json(name = "_") val unused: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class ServiceDiscoveryErrorDto(
    @Json(name = "error") val error: String? = null,
    @Json(name = "message") val message: String? = null,
)
