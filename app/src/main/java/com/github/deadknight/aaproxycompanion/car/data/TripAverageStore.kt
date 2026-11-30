package com.github.deadknight.aaproxycompanion.car.data

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import com.github.deadknight.aaproxycompanion.car.model.WsOdometer
import com.github.deadknight.aaproxycompanion.car.model.WsTyrePressures
import com.github.deadknight.aaproxycompanion.plugin.PluginJson
import kotlin.math.max

data class TrackingSnapshot(
    val isTracking: Boolean,
    val currentSpeedKmh: Int?,
    val averageSpeedKmh: Double?,
    val elapsedMs: Long,
    val totalDistanceKm: Double,
    val odometerKm: Int?,
    val tripOdometerKm: Int?,
    val tyrePressures: WsTyrePressures?,
)

class TripAverageStore(context: Context) {

    companion object {
        private const val PREFS_NAME = "tracking_store"

        private const val KEY_IS_TRACKING = "is_tracking"
        private const val KEY_START_ELAPSED_MS = "start_elapsed_ms"
        private const val KEY_LAST_SAMPLE_ELAPSED_MS = "last_sample_elapsed_ms"

        private const val KEY_TOTAL_DISTANCE_M = "total_distance_m"

        private const val KEY_CURRENT_SPEED_KMH = "current_speed_kmh"
        private const val KEY_HAS_CURRENT_SPEED = "has_current_speed"

        private const val KEY_LAST_ODO_KM = "last_odo_km"
        private const val KEY_HAS_LAST_ODO = "has_last_odo"

        private const val KEY_CURRENT_ODO_KM = "current_odo_km"
        private const val KEY_HAS_CURRENT_ODO = "has_current_odo"

        private const val KEY_CURRENT_TRIP_ODO_KM = "current_trip_odo_km"
        private const val KEY_HAS_CURRENT_TRIP_ODO = "has_current_trip_odo"

        private const val KEY_TYRE_PRESSURES = "tyre_pressures"
        private const val KEY_HAS_TYRE_PRESSURES = "has_tyre_pressures"
    }

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun nowMs(): Long = SystemClock.elapsedRealtime()

    private fun doubleToLong(value: Double): Long = java.lang.Double.doubleToRawLongBits(value)
    private fun longToDouble(value: Long): Double = java.lang.Double.longBitsToDouble(value)

    fun setTrackingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_IS_TRACKING, enabled).apply()
        if (enabled && prefs.getLong(KEY_START_ELAPSED_MS, -1L) < 0L) {
            val now = nowMs()
            prefs.edit()
                .putLong(KEY_START_ELAPSED_MS, now)
                .putLong(KEY_LAST_SAMPLE_ELAPSED_MS, now)
                .apply()
        }
    }

    fun isTrackingEnabled(): Boolean {
        return prefs.getBoolean(KEY_IS_TRACKING, false)
    }

    fun reset() {
        val keepTracking = isTrackingEnabled()
        prefs.edit()
            .remove(KEY_START_ELAPSED_MS)
            .remove(KEY_LAST_SAMPLE_ELAPSED_MS)
            .remove(KEY_TOTAL_DISTANCE_M)
            .remove(KEY_CURRENT_SPEED_KMH)
            .remove(KEY_HAS_CURRENT_SPEED)
            .remove(KEY_LAST_ODO_KM)
            .remove(KEY_HAS_LAST_ODO)
            .remove(KEY_HAS_TYRE_PRESSURES)
            /*.remove(KEY_CURRENT_ODO_KM)
            .remove(KEY_HAS_CURRENT_ODO)
            .remove(KEY_CURRENT_TRIP_ODO_KM)
            .remove(KEY_HAS_CURRENT_TRIP_ODO)*/
            .apply()

        if (keepTracking) {
            val now = nowMs()
            prefs.edit()
                .putLong(KEY_START_ELAPSED_MS, now)
                .putLong(KEY_LAST_SAMPLE_ELAPSED_MS, now)
                .apply()
        }
    }

    private fun rawSpeedMpsToKmh(rawSpeed: Int?): Int? {
        return rawSpeed?.let { ((it / 1000.0) * 3.6).toInt() }
    }

    fun onSample(speedRawMps: Int?, wsOdometer: WsOdometer?, wsTyrePressures: WsTyrePressures?) {
        if (!isTrackingEnabled()) return

        val speedKmh = rawSpeedMpsToKmh(speedRawMps)

        val now = nowMs()
        var start = prefs.getLong(KEY_START_ELAPSED_MS, -1L)
        val lastSampleMs = prefs.getLong(KEY_LAST_SAMPLE_ELAPSED_MS, -1L)

        if (start < 0L) {
            start = now
            prefs.edit()
                .putLong(KEY_START_ELAPSED_MS, now)
                .putLong(KEY_LAST_SAMPLE_ELAPSED_MS, now)
                .apply()
        }

        var totalDistanceM = longToDouble(
            prefs.getLong(KEY_TOTAL_DISTANCE_M, doubleToLong(0.0))
        )

        val deltaSeconds = if (lastSampleMs > 0L && now > lastSampleMs) {
            (now - lastSampleMs) / 1000.0
        } else {
            0.0
        }

        val previousSpeedKmh = if (prefs.getBoolean(KEY_HAS_CURRENT_SPEED, false)) {
            prefs.getInt(KEY_CURRENT_SPEED_KMH, 0)
        } else {
            null
        }

        val odometerKm = wsOdometer?.kms
        val tripOdometerKm = wsOdometer?.trip_kms

        val lastOdoKm = if (prefs.getBoolean(KEY_HAS_LAST_ODO, false)) {
            prefs.getInt(KEY_LAST_ODO_KM, 0)
        } else {
            null
        }

        val distanceFromOdoM: Double? =
            if (lastOdoKm != null && odometerKm != null) {
                val deltaKm = odometerKm - lastOdoKm
                if (deltaKm >= 0 && deltaKm < 20) deltaKm * 1000.0 else null
            } else {
                null
            }

        val distanceFromPreviousSpeedM: Double? =
            if (distanceFromOdoM == null && previousSpeedKmh != null && deltaSeconds > 0.0) {
                val previousSpeedMps = previousSpeedKmh / 3.6
                max(0.0, previousSpeedMps * deltaSeconds)
            } else {
                null
            }

        totalDistanceM += distanceFromOdoM ?: distanceFromPreviousSpeedM ?: 0.0

        val editor = prefs.edit()
            .putLong(KEY_LAST_SAMPLE_ELAPSED_MS, now)
            .putLong(KEY_TOTAL_DISTANCE_M, doubleToLong(totalDistanceM))

        if (speedKmh != null) {
            editor.putBoolean(KEY_HAS_CURRENT_SPEED, true)
            editor.putInt(KEY_CURRENT_SPEED_KMH, speedKmh)
        }

        if (odometerKm != null) {
            editor.putBoolean(KEY_HAS_LAST_ODO, true)
            editor.putInt(KEY_LAST_ODO_KM, odometerKm)
            editor.putBoolean(KEY_HAS_CURRENT_ODO, true)
            editor.putInt(KEY_CURRENT_ODO_KM, odometerKm)
        }

        if (tripOdometerKm != null) {
            editor.putBoolean(KEY_HAS_CURRENT_TRIP_ODO, true)
            editor.putInt(KEY_CURRENT_TRIP_ODO_KM, tripOdometerKm)
        }

        if (wsTyrePressures != null) {
            editor.putBoolean(KEY_HAS_TYRE_PRESSURES, true)
            editor.putString(KEY_TYRE_PRESSURES, PluginJson.encode(wsTyrePressures))
        }

        editor.apply()
    }

    private fun projectedTotalDistanceM(): Double {
        val baseDistanceM = longToDouble(
            prefs.getLong(KEY_TOTAL_DISTANCE_M, doubleToLong(0.0))
        )

        val lastSampleMs = prefs.getLong(KEY_LAST_SAMPLE_ELAPSED_MS, -1L)
        if (lastSampleMs <= 0L) return baseDistanceM

        if (prefs.getBoolean(KEY_HAS_CURRENT_ODO, false)) {
            return baseDistanceM
        }

        val currentSpeedKmh = if (prefs.getBoolean(KEY_HAS_CURRENT_SPEED, false)) {
            prefs.getInt(KEY_CURRENT_SPEED_KMH, 0)
        } else {
            null
        } ?: return baseDistanceM

        val now = nowMs()
        val deltaSeconds = if (now > lastSampleMs) {
            (now - lastSampleMs) / 1000.0
        } else {
            0.0
        }

        if (deltaSeconds <= 0.0) return baseDistanceM

        val currentSpeedMps = currentSpeedKmh / 3.6
        return baseDistanceM + max(0.0, currentSpeedMps * deltaSeconds)
    }

    fun snapshot(): TrackingSnapshot {
        val isTracking = isTrackingEnabled()

        val currentSpeed = if (prefs.getBoolean(KEY_HAS_CURRENT_SPEED, false)) {
            prefs.getInt(KEY_CURRENT_SPEED_KMH, 0)
        } else {
            null
        }

        val currentOdo = if (prefs.getBoolean(KEY_HAS_CURRENT_ODO, false)) {
            prefs.getInt(KEY_CURRENT_ODO_KM, 0)
        } else {
            null
        }

        val currentTrip = if (prefs.getBoolean(KEY_HAS_CURRENT_TRIP_ODO, false)) {
            prefs.getInt(KEY_CURRENT_TRIP_ODO_KM, 0)
        } else {
            null
        }

        val start = prefs.getLong(KEY_START_ELAPSED_MS, -1L)
        val elapsedMs = if (start > 0L) nowMs() - start else 0L

        val totalDistanceM = projectedTotalDistanceM()

        val avgKmh = if (elapsedMs > 0L) {
            val hours = elapsedMs / 3600000.0
            if (hours > 0.0) (totalDistanceM / 1000.0) / hours else null
        } else {
            null
        }

        val tyrePressures = PluginJson.decode<WsTyrePressures>(prefs.getString(KEY_TYRE_PRESSURES, "").toString())

        return TrackingSnapshot(
            isTracking = isTracking,
            currentSpeedKmh = currentSpeed,
            averageSpeedKmh = avgKmh,
            elapsedMs = elapsedMs,
            totalDistanceKm = totalDistanceM / 1000.0,
            odometerKm = currentOdo,
            tripOdometerKm = currentTrip,
            tyrePressures = tyrePressures
        )
    }
}