package com.github.deadknight.aaproxycompanion.service.apis.models

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class PhoneIdentityDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "name") val name: String = "",
    @Json(name = "bt_name") val btName: String? = null,
    @Json(name = "bt_mac_masked") val btMacMasked: String? = null,
    @Json(name = "bt_mac_hash") val btMacHash: String? = null,
)

@JsonClass(generateAdapter = true)
data class SdrUiProfilesResponseDto(
    @Json(name = "profile_file") val profileFile: String = "",
    @Json(name = "profiles") val profiles: SdrUiProfilesFileDto = SdrUiProfilesFileDto(),
)

@JsonClass(generateAdapter = true)
data class SdrUiProfilesFileDto(
    @Json(name = "enabled") val enabled: Boolean = true,
    @Json(name = "autocreate_profiles") val autocreateProfiles: Boolean = true,
    @Json(name = "vehicles") val vehicles: List<SdrUiVehicleProfileDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class SdrUiVehicleProfileDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "name") val name: String = "",
    @Json(name = "enabled") val enabled: Boolean = false,
    @Json(name = "info") val info: SdrUiVehicleInfoDto = SdrUiVehicleInfoDto(),
    @Json(name = "displays") val displays: List<SdrUiDisplayProfileDto> = emptyList(),
    @Json(name = "phones") val phones: List<SdrUiPhoneProfileDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class SdrUiVehicleInfoDto(
    @Json(name = "make") val make: String? = null,
    @Json(name = "model") val model: String? = null,
    @Json(name = "year") val year: String? = null,
    @Json(name = "vehicle_id_hash") val vehicleIdHash: String? = null,
    @Json(name = "display_name") val displayName: String? = null,
    @Json(name = "driver_position") val driverPosition: String? = null,
    @Json(name = "head_unit_make") val headUnitMake: String? = null,
    @Json(name = "head_unit_model") val headUnitModel: String? = null,
    @Json(name = "head_unit_software_build") val headUnitSoftwareBuild: String? = null,
    @Json(name = "head_unit_software_version") val headUnitSoftwareVersion: String? = null,
)

@JsonClass(generateAdapter = true)
data class SdrUiPhoneProfileDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "name") val name: String = "",
    @Json(name = "enabled") val enabled: Boolean = false,
    @Json(name = "info") val info: SdrUiPhoneInfoDto = SdrUiPhoneInfoDto(),
    @Json(name = "displays") val displays: List<SdrUiDisplayProfileDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class SdrUiPhoneInfoDto(
    @Json(name = "bt_name") val btName: String? = null,
    @Json(name = "bt_mac_masked") val btMacMasked: String? = null,
    @Json(name = "bt_mac_hash") val btMacHash: String? = null,
)

@JsonClass(generateAdapter = true)
data class SdrUiDisplayProfileDto(
    @Json(name = "service_id") val serviceId: Int? = null,
    @Json(name = "display_id") val displayId: Int = 0,
    @Json(name = "display_type") val displayType: String = "",
    @Json(name = "video_configs") val videoConfigs: List<SdrUiVideoConfigProfileDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class SdrUiVideoConfigProfileDto(
    @Json(name = "codec_resolution") val codecResolution: String = "",
    @Json(name = "video_codec_type") val videoCodecType: String? = null,
    @Json(name = "density") val density: Int? = null,
    @Json(name = "real_density") val realDensity: Int? = null,
    @Json(name = "enabled") val enabled: Boolean = true,
    @Json(name = "content_insets") val contentInsets: SdrUiInsetsDto? = null,
    @Json(name = "stable_content_insets") val stableContentInsets: SdrUiInsetsDto? = null,
    @Json(name = "margins") val margins: SdrUiInsetsDto? = null,
)

@JsonClass(generateAdapter = true)
data class SdrUiInsetsDto(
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
data class SdrUiCurrentDto(
    @Json(name = "profile_file") val profileFile: String = "",
    @Json(name = "global_enabled") val globalEnabled: Boolean = false,
    @Json(name = "file_enabled") val fileEnabled: Boolean = true,
    @Json(name = "autocreate_profiles") val autocreateProfiles: Boolean = true,
    @Json(name = "vehicle_id") val vehicleId: String = "",
    @Json(name = "vehicle_name") val vehicleName: String = "",
    @Json(name = "vehicle_info") val vehicleInfo: SdrUiVehicleInfoDto = SdrUiVehicleInfoDto(),
    @Json(name = "phone") val phone: PhoneIdentityDto? = null,
    @Json(name = "profile_exists") val profileExists: Boolean = false,
    @Json(name = "vehicle_profile_enabled") val vehicleProfileEnabled: Boolean = false,
    @Json(name = "phone_profile_exists") val phoneProfileExists: Boolean = false,
    @Json(name = "phone_profile_enabled") val phoneProfileEnabled: Boolean = false,
    @Json(name = "patch_applied") val patchApplied: Boolean = false,
    @Json(name = "patch_count") val patchCount: Int = 0,
    @Json(name = "detected_at") val detectedAt: String = "",
    @Json(name = "displays") val displays: List<SdrUiDisplayProfileDto> = emptyList(),
)

fun SdrUiVideoConfigProfileDto.derivedWidthMargin(): Int =
    margins.leftOrZeroSafe() + margins.rightOrZeroSafe()

fun SdrUiVideoConfigProfileDto.derivedHeightMargin(): Int =
    margins.topOrZeroSafe() + margins.bottomOrZeroSafe()

fun SdrUiVideoConfigProfileDto.resolutionSize(): Pair<Int, Int>? {
    val match = Regex("(\\d+)x(\\d+)").find(codecResolution) ?: return null
    val width = match.groupValues.getOrNull(1)?.toIntOrNull() ?: return null
    val height = match.groupValues.getOrNull(2)?.toIntOrNull() ?: return null
    return width to height
}

fun SdrUiInsetsDto?.topOrZeroSafe(): Int = this?.top ?: 0
fun SdrUiInsetsDto?.bottomOrZeroSafe(): Int = this?.bottom ?: 0
fun SdrUiInsetsDto?.leftOrZeroSafe(): Int = this?.left ?: 0
fun SdrUiInsetsDto?.rightOrZeroSafe(): Int = this?.right ?: 0
