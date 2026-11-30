package com.github.deadknight.aaproxycompanion.car.model

import android.os.Parcelable
import com.squareup.moshi.JsonClass
import kotlinx.parcelize.Parcelize

@JsonClass(generateAdapter = true)
@Parcelize
data class WsOdometer(
    val kms: Int,
    val trip_kms: Int?
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class WsTyrePressures(
    val tire_pressures: List<Float>
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class WsVehicleEnergyForecast(
    val energy_at_next_stop: WsVehicleEnergyPoint? = null,
    val distance_to_empty: WsVehicleEnergyPoint? = null,
) : Parcelable

@JsonClass(generateAdapter = true)
@Parcelize
data class WsVehicleEnergyPoint(
    val distance_meters: Long? = null,
    val arrival_battery_energy_wh: Long? = null,
) : Parcelable