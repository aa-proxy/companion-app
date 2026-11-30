package com.github.deadknight.aaproxycompanion.car.data

import androidx.car.app.CarContext
import androidx.car.app.hardware.CarHardwareManager
import androidx.car.app.hardware.common.CarValue
import androidx.car.app.hardware.common.OnCarDataAvailableListener
import androidx.car.app.hardware.info.Speed
import androidx.core.content.ContextCompat
import java.util.concurrent.CopyOnWriteArraySet

class SpeedRepository(
    private val carContext: CarContext,
    private val store: TripAverageSpeedStore
) {
    data class Snapshot(
        val currentSpeedKmh: Float?,
        val averageSpeedKmh: Double?,
        val elapsedMs: Long
    )

    private val listeners = CopyOnWriteArraySet<() -> Unit>()
    private var started = false

    private val speedListener = OnCarDataAvailableListener<Speed> { data ->
        val raw = when {
            data.rawSpeedMetersPerSecond.status == CarValue.STATUS_SUCCESS ->
                data.rawSpeedMetersPerSecond.value
            data.displaySpeedMetersPerSecond.status == CarValue.STATUS_SUCCESS ->
                data.displaySpeedMetersPerSecond.value
            else -> null
        }

        if (raw != null) {
            store.onSpeedSample(raw)
            listeners.forEach { it.invoke() }
        }
    }

    fun start() {
        if (started) return
        started = true
        val carInfo = carContext.getCarService(CarHardwareManager::class.java).carInfo
        carInfo.addSpeedListener(ContextCompat.getMainExecutor(carContext), speedListener)
    }

    fun stop() {
        if (!started) return
        started = false
        val carInfo = carContext.getCarService(CarHardwareManager::class.java).carInfo
        carInfo.removeSpeedListener(speedListener)
    }

    fun addListener(listener: () -> Unit) {
        listeners += listener
    }

    fun removeListener(listener: () -> Unit) {
        listeners -= listener
    }

    fun reset() {
        store.reset()
        listeners.forEach { it.invoke() }
    }

    fun snapshot(): Snapshot {
        val current = store.currentSpeedMps()?.times(3.6f)
        val avg = store.averageSpeedMps()?.times(3.6)
        return Snapshot(
            currentSpeedKmh = current,
            averageSpeedKmh = avg,
            elapsedMs = store.elapsedMs()
        )
    }
}