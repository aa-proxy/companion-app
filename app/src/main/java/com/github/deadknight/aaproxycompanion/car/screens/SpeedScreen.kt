package com.github.deadknight.aaproxycompanion.car.screens

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.github.deadknight.aaproxycompanion.car.data.SpeedRepository
import java.util.Locale

class SpeedScreen(
    carContext: CarContext,
    private val repository: SpeedRepository
) : Screen(carContext) {

    private val refreshListener: () -> Unit = { invalidate() }

    private var hasRequestedPermission = false
    private var speedPermissionGranted = false

    private val lifecycleObserver = LifecycleEventObserver { _, event ->
        when (event) {
            Lifecycle.Event.ON_START -> {
                repository.addListener(refreshListener)

                if (speedPermissionGranted) {
                    repository.start()
                } else if (!hasRequestedPermission) {
                    hasRequestedPermission = true
                    requestCarSpeedPermission(
                        carContext = carContext,
                        onGranted = {
                            speedPermissionGranted = true
                            repository.start()
                            invalidate()
                        },
                        onDenied = {
                            speedPermissionGranted = false
                            invalidate()
                        }
                    )
                }
            }
            Lifecycle.Event.ON_STOP -> {
                repository.removeListener(refreshListener)
                repository.stop()
            }
            Lifecycle.Event.ON_DESTROY -> {
                repository.removeListener(refreshListener)
                repository.stop()
            }
            else -> Unit
        }
    }

    init {
        lifecycle.addObserver(lifecycleObserver)
    }

    private fun requestCarSpeedPermission(
        carContext: CarContext,
        onGranted: () -> Unit,
        onDenied: () -> Unit
    ) {
        carContext.requestPermissions(
            listOf("com.google.android.gms.permission.CAR_SPEED"),
            ContextCompat.getMainExecutor(carContext)
        ) { approved, rejected ->
            if (approved.contains("com.google.android.gms.permission.CAR_SPEED")) {
                onGranted()
            } else {
                onDenied()
            }
        }
    }

    override fun onGetTemplate(): Template {
        if (!speedPermissionGranted) {
            val items = ItemList.Builder()
                .addItem(
                    Row.Builder()
                        .setTitle("Speed permission required")
                        .addText("Approve the permission prompt on your phone")
                        .build()
                )

            return ListTemplate.Builder()
                .setSingleList(items.build())
                .setHeader(
                    Header.Builder()
                        .setTitle("Speed")
                        .setStartHeaderAction(Action.BACK)
                        .build()
                )
                .build()
        }

        val snap = repository.snapshot()

        val items = ItemList.Builder()
            .addItem(
                Row.Builder()
                    .setTitle("Current speed")
                    .addText(formatSpeed(snap.currentSpeedKmh))
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle("Trip average")
                    .addText(formatAverage(snap.averageSpeedKmh))
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle("Elapsed")
                    .addText(formatElapsed(snap.elapsedMs))
                    .build()
            )

        return ListTemplate.Builder()
            .setSingleList(items.build())
            .setHeader(
                Header.Builder()
                    .setTitle("Speed")
                    .setStartHeaderAction(Action.BACK)
                    .addEndHeaderAction(
                        Action.Builder()
                            .setTitle("Reset")
                            .setOnClickListener {
                                repository.reset()
                                invalidate()
                            }
                            .build()
                    )
                    .build()
            )
            .build()
    }

    private fun formatSpeed(speedKmh: Float?): String =
        speedKmh?.let { String.format(Locale.US, "%.0f km/h", it) } ?: "Unavailable"

    private fun formatAverage(avgKmh: Double?): String =
        avgKmh?.let { String.format(Locale.US, "%.1f km/h", it) } ?: "Not started"

    private fun formatElapsed(ms: Long): String {
        val totalSec = ms / 1000
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }
}