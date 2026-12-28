package com.github.deadknight.aaproxycompanion.service.apis.models

import android.os.Parcelable
import com.squareup.moshi.JsonClass
import kotlinx.parcelize.Parcelize

/** All extension fields are optional. Null means omitted in ordinary DTO serialization. */
@JsonClass(generateAdapter = true)
@Parcelize
data class BatteryRuntime(
    val batterySohPercent: Double? = null,
    val batteryTempC: Double? = null,
    val batteryMinTempC: Double? = null,
    val batteryMaxTempC: Double? = null,
    val batteryVoltageV: Double? = null,
    val batteryCurrentA: Double? = null,
    val batteryPowerW: Double? = null,
    val maxBatteryDischargePowerW: Double? = null,
    val maxBatteryChargePowerW: Double? = null,
    val maxRegenPowerW: Double? = null,
    val ambientPressureHpa: Double? = null,
    val relativeHumidityPercent: Double? = null,
    val currentVehicleMassKg: Double? = null,
    val cabinTempC: Double? = null,
    val hvacOn: Boolean? = null,
    val hvacPowerW: Double? = null,
    val auxiliaryPowerW: Double? = null,
    val batteryHeatingPowerW: Double? = null,
    val batteryCoolingPowerW: Double? = null,
    val batteryPreconditioningActive: Boolean? = null,
    val batteryPreconditioningTargetC: Double? = null,
    val chargingTargetWh: Long? = null,
    val chargingTargetSocPercent: Double? = null,
    val chargingRemainingSec: Long? = null,
    val pluggedIn: Boolean? = null,
    val chargingState: String? = null,
    val frontMotorRpm: Double? = null,
    val rearMotorRpm: Double? = null,
    val frontMotorTorqueNm: Double? = null,
    val rearMotorTorqueNm: Double? = null,
    val frontMotorPowerW: Double? = null,
    val rearMotorPowerW: Double? = null,
    val inverterInputPowerW: Double? = null,
    val roadGradeRatio: Double? = null,
    val elevationM: Double? = null,
    val windSpeedMps: Double? = null,
    val sampleTimeMs: Long? = null
) : Parcelable {
    fun observations(): Map<String, Any?> = linkedMapOf(
        "batterySohPercent" to batterySohPercent,
        "batteryTempC" to batteryTempC,
        "batteryMinTempC" to batteryMinTempC,
        "batteryMaxTempC" to batteryMaxTempC,
        "batteryVoltageV" to batteryVoltageV,
        "batteryCurrentA" to batteryCurrentA,
        "batteryPowerW" to batteryPowerW,
        "maxBatteryDischargePowerW" to maxBatteryDischargePowerW,
        "maxBatteryChargePowerW" to maxBatteryChargePowerW,
        "maxRegenPowerW" to maxRegenPowerW,
        "ambientPressureHpa" to ambientPressureHpa,
        "relativeHumidityPercent" to relativeHumidityPercent,
        "currentVehicleMassKg" to currentVehicleMassKg,
        "cabinTempC" to cabinTempC,
        "hvacOn" to hvacOn,
        "hvacPowerW" to hvacPowerW,
        "auxiliaryPowerW" to auxiliaryPowerW,
        "batteryHeatingPowerW" to batteryHeatingPowerW,
        "batteryCoolingPowerW" to batteryCoolingPowerW,
        "batteryPreconditioningActive" to batteryPreconditioningActive,
        "batteryPreconditioningTargetC" to batteryPreconditioningTargetC,
        "chargingTargetWh" to chargingTargetWh,
        "chargingTargetSocPercent" to chargingTargetSocPercent,
        "chargingRemainingSec" to chargingRemainingSec,
        "pluggedIn" to pluggedIn,
        "chargingState" to chargingState,
        "frontMotorRpm" to frontMotorRpm,
        "rearMotorRpm" to rearMotorRpm,
        "frontMotorTorqueNm" to frontMotorTorqueNm,
        "rearMotorTorqueNm" to rearMotorTorqueNm,
        "frontMotorPowerW" to frontMotorPowerW,
        "rearMotorPowerW" to rearMotorPowerW,
        "inverterInputPowerW" to inverterInputPowerW,
        "roadGradeRatio" to roadGradeRatio,
        "elevationM" to elevationM,
        "windSpeedMps" to windSpeedMps
    )
}

// Required envelope members intentionally reject the old /battery-status response.
@JsonClass(generateAdapter = true)
data class BatteryRuntimeStatus(
    val sessionActive: Boolean,
    val runtime: BatteryRuntime,
    val runtimeAgeMs: Map<String, Long>
)

internal data class BatteryRuntimeField(val unit: String, val ttlMs: Long)
internal fun isRuntimeFresh(ageMs: Long?, elapsedMs: Long, ttlMs: Long): Boolean =
    ageMs != null && ageMs >= 0 && elapsedMs >= 0 && ageMs < ttlMs && elapsedMs < ttlMs - ageMs
internal val batteryRuntimeFields = linkedMapOf(
    "batterySohPercent" to BatteryRuntimeField("%", 300000L),
    "batteryTempC" to BatteryRuntimeField("°C", 60000L),
    "batteryMinTempC" to BatteryRuntimeField("°C", 60000L),
    "batteryMaxTempC" to BatteryRuntimeField("°C", 60000L),
    "batteryVoltageV" to BatteryRuntimeField("V", 15000L),
    "batteryCurrentA" to BatteryRuntimeField("A (positive discharge, negative charge)", 15000L),
    "batteryPowerW" to BatteryRuntimeField("W (positive discharge, negative charge)", 15000L),
    "maxBatteryDischargePowerW" to BatteryRuntimeField("W", 15000L),
    "maxBatteryChargePowerW" to BatteryRuntimeField("W", 15000L),
    "maxRegenPowerW" to BatteryRuntimeField("W", 15000L),
    "ambientPressureHpa" to BatteryRuntimeField("hPa", 60000L),
    "relativeHumidityPercent" to BatteryRuntimeField("%", 60000L),
    "currentVehicleMassKg" to BatteryRuntimeField("kg", 60000L),
    "cabinTempC" to BatteryRuntimeField("°C", 60000L),
    "hvacOn" to BatteryRuntimeField("boolean", 15000L),
    "hvacPowerW" to BatteryRuntimeField("W", 15000L),
    "auxiliaryPowerW" to BatteryRuntimeField("W", 15000L),
    "batteryHeatingPowerW" to BatteryRuntimeField("W", 15000L),
    "batteryCoolingPowerW" to BatteryRuntimeField("W", 15000L),
    "batteryPreconditioningActive" to BatteryRuntimeField("boolean", 15000L),
    "batteryPreconditioningTargetC" to BatteryRuntimeField("°C", 60000L),
    "chargingTargetWh" to BatteryRuntimeField("Wh", 60000L),
    "chargingTargetSocPercent" to BatteryRuntimeField("%", 60000L),
    "chargingRemainingSec" to BatteryRuntimeField("s", 15000L),
    "pluggedIn" to BatteryRuntimeField("boolean", 15000L),
    "chargingState" to BatteryRuntimeField("enum", 15000L),
    "frontMotorRpm" to BatteryRuntimeField("rpm (signed)", 15000L),
    "rearMotorRpm" to BatteryRuntimeField("rpm (signed)", 15000L),
    "frontMotorTorqueNm" to BatteryRuntimeField("Nm (signed)", 15000L),
    "rearMotorTorqueNm" to BatteryRuntimeField("Nm (signed)", 15000L),
    "frontMotorPowerW" to BatteryRuntimeField("W (positive propulsion, negative regen)", 15000L),
    "rearMotorPowerW" to BatteryRuntimeField("W (positive propulsion, negative regen)", 15000L),
    "inverterInputPowerW" to BatteryRuntimeField("W (positive discharge, negative charge)", 15000L),
    "roadGradeRatio" to BatteryRuntimeField("fraction (0.05 = 5%)", 15000L),
    "elevationM" to BatteryRuntimeField("m", 60000L),
    "windSpeedMps" to BatteryRuntimeField("m/s", 60000L)
)
