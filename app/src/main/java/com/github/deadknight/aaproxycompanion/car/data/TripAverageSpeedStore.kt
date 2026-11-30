package com.github.deadknight.aaproxycompanion.car.data

import android.content.SharedPreferences
import android.os.SystemClock

class TripAverageSpeedStore(
    private val prefs: SharedPreferences
) {
    companion object {
        private const val KEY_START_MS = "trip_avg_start_ms"
        private const val KEY_LAST_SAMPLE_MS = "trip_avg_last_sample_ms"
        private const val KEY_TOTAL_DISTANCE_M_BITS = "trip_avg_total_distance_m_bits"
        private const val KEY_CURRENT_SPEED_MPS_BITS = "trip_avg_current_speed_mps_bits"
    }

    private fun now() = SystemClock.elapsedRealtime()

    fun onSpeedSample(speedMps: Float) {
        val now = now()
        val last = prefs.getLong(KEY_LAST_SAMPLE_MS, -1L)
        val start = prefs.getLong(KEY_START_MS, -1L)

        if (start < 0L) {
            prefs.edit()
                .putLong(KEY_START_MS, now)
                .putLong(KEY_LAST_SAMPLE_MS, now)
                .putLong(KEY_CURRENT_SPEED_MPS_BITS, speedMps.toRawBits().toLong())
                .apply()
            return
        }

        var totalDistanceM = java.lang.Double.longBitsToDouble(
            prefs.getLong(KEY_TOTAL_DISTANCE_M_BITS, java.lang.Double.doubleToRawLongBits(0.0))
        )

        if (last > 0L && now > last) {
            val deltaSeconds = (now - last) / 1000.0
            totalDistanceM += speedMps * deltaSeconds
        }

        prefs.edit()
            .putLong(KEY_LAST_SAMPLE_MS, now)
            .putLong(KEY_TOTAL_DISTANCE_M_BITS, java.lang.Double.doubleToRawLongBits(totalDistanceM))
            .putLong(KEY_CURRENT_SPEED_MPS_BITS, speedMps.toRawBits().toLong())
            .apply()
    }

    fun reset() {
        prefs.edit()
            .remove(KEY_START_MS)
            .remove(KEY_LAST_SAMPLE_MS)
            .remove(KEY_TOTAL_DISTANCE_M_BITS)
            .remove(KEY_CURRENT_SPEED_MPS_BITS)
            .apply()
    }

    fun currentSpeedMps(): Float? {
        if (!prefs.contains(KEY_CURRENT_SPEED_MPS_BITS)) return null
        return Float.fromBits(prefs.getLong(KEY_CURRENT_SPEED_MPS_BITS, 0L).toInt())
    }

    fun totalDistanceM(): Double {
        return java.lang.Double.longBitsToDouble(
            prefs.getLong(KEY_TOTAL_DISTANCE_M_BITS, java.lang.Double.doubleToRawLongBits(0.0))
        )
    }

    fun elapsedMs(): Long {
        val start = prefs.getLong(KEY_START_MS, -1L)
        return if (start < 0L) 0L else now() - start
    }

    fun averageSpeedMps(): Double? {
        val elapsedSeconds = elapsedMs() / 1000.0
        if (elapsedSeconds <= 0.0) return null
        return totalDistanceM() / elapsedSeconds
    }
}