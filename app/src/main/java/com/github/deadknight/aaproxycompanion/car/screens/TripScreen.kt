package com.github.deadknight.aaproxycompanion.car.screens

import android.os.Handler
import android.os.Looper
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.CarIcon
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Tab
import androidx.car.app.model.TabContents
import androidx.car.app.model.TabTemplate
import androidx.car.app.model.Template
import androidx.car.app.model.Row
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.car.TrackingService
import com.github.deadknight.aaproxycompanion.car.data.TripAverageStore
import com.github.deadknight.aaproxycompanion.service.apis.models.SETTINGS_KEYS
import com.github.deadknight.aaproxycompanion.ui.settings.SettingsCache
import java.util.Locale
import kotlin.math.roundToInt

class TripScreen(
    carContext: CarContext,
    var refreshValue: Long = SettingsCache.getSetting(carContext, SETTINGS_KEYS.TRIP_UPDATE_SPEED)?.toLongOrNull() ?: 4000L
) : Screen(carContext) {

    private enum class TripTab(val contentId: String) {
        VALUES("trip_values"),
        ODOMETER("trip_odometer"),
        ACTIONS("trip_actions")
    }

    private var activeTab: TripTab = TripTab.VALUES
    private val store = TripAverageStore(carContext.applicationContext)

    private val handler = Handler(Looper.getMainLooper())
    private val refreshRunnable = object : Runnable {
        override fun run() {
            invalidate()
            refreshValue = SettingsCache.getSetting(carContext, SETTINGS_KEYS.TRIP_UPDATE_SPEED)?.toLongOrNull() ?: 4000L
            handler.postDelayed(this, refreshValue)
        }
    }

    private val lifecycleObserver = LifecycleEventObserver { _, event ->
        when (event) {
            Lifecycle.Event.ON_START -> handler.post(refreshRunnable)
            Lifecycle.Event.ON_STOP,
            Lifecycle.Event.ON_DESTROY -> handler.removeCallbacks(refreshRunnable)
            else -> Unit
        }
    }

    init {
        lifecycle.addObserver(lifecycleObserver)
    }

    override fun onGetTemplate(): Template {
        return TabTemplate.Builder(
            object : TabTemplate.TabCallback {
                override fun onTabSelected(tabContentId: String) {
                    activeTab = when (tabContentId) {
                        TripTab.VALUES.contentId -> TripTab.VALUES
                        TripTab.ODOMETER.contentId -> TripTab.ODOMETER
                        TripTab.ACTIONS.contentId -> TripTab.ACTIONS
                        else -> TripTab.VALUES
                    }
                    invalidate()
                }
            }
        )
        .addTab(
            Tab.Builder()
                .setTitle(carContext.getString(R.string.aa_values))
                .setIcon(
                    CarIcon.Builder(
                        IconCompat.createWithResource(carContext, R.drawable.ic_speed)
                    ).build()
                )
                .setContentId(TripTab.VALUES.contentId)
                .build()
        )
        .addTab(
                Tab.Builder()
                    .setTitle(carContext.getString(R.string.aa_odometer))
                    .setIcon(
                        CarIcon.Builder(
                            IconCompat.createWithResource(carContext, R.drawable.ic_car)
                        ).build()
                    )
                    .setContentId(TripTab.ODOMETER.contentId)
                    .build()
            )
        .addTab(
            Tab.Builder()
                .setTitle(carContext.getString(R.string.aa_actions))
                .setIcon(
                    CarIcon.Builder(
                        IconCompat.createWithResource(carContext, R.drawable.ic_settings)
                    ).build()
                )
                .setContentId(TripTab.ACTIONS.contentId)
                .build()
        )
        .setActiveTabContentId(activeTab.contentId)
        .setTabContents(
            TabContents.Builder(
                when (activeTab) {
                    TripTab.VALUES -> buildValuesTemplate()
                    TripTab.ODOMETER -> buildOdometerTemplate()
                    TripTab.ACTIONS -> buildActionsTemplate()
                }
            ).build()
        )
        .setHeaderAction(Action.APP_ICON)
        .build()
    }

    private fun buildValuesTemplate(): Template {
        val snapshot = store.snapshot()
        val useMph = SettingsCache.getSetting(carContext, SETTINGS_KEYS.USE_MPH).toBoolean()

        val items = ItemList.Builder()
            .addItem(
                Row.Builder()
                    .setTitle(carContext.getString(R.string.aa_tracking))
                    .addText(buildString {
                        append(
                            if (snapshot.isTracking) {
                                carContext.getString(R.string.aa_started)
                            } else {
                                carContext.getString(R.string.aa_stopped)
                            }
                        )
                        append(carContext.getString(R.string.aa_dot_back))
                    })
                    .setOnClickListener {
                        screenManager.pop()
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle(carContext.getString(R.string.aa_current_speed))
                    .addText(
                        snapshot.currentSpeedKmh?.let {
                            if(useMph)
                                String.format(Locale.US, "%d miles/h", kmhToMph(it).roundToInt())
                            else
                                String.format(Locale.US, "%d km/h", it)
                            String.format(Locale.US, "%d km/h", it)
                        } ?: carContext.getString(R.string.aa_unavailable)
                    )
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle(carContext.getString(R.string.aa_trip_average))
                    .addText(
                        snapshot.averageSpeedKmh?.let {
                            if(useMph)
                                String.format(Locale.US, "%.1f miles/h", kmhToMphD(it))
                            else
                                String.format(Locale.US, "%.1f km/h", it)
                        } ?: carContext.getString(R.string.aa_not_started)
                    )
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle(carContext.getString(R.string.aa_distance))
                    .addText(
                        if(useMph)
                            String.format(Locale.US, "%.2f miles", kmhToMphD(snapshot.totalDistanceKm))
                        else
                            String.format(Locale.US, "%.2f km", snapshot.totalDistanceKm)
                    )
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle(carContext.getString(R.string.aa_elapsed_time))
                    .addText(formatElapsed(snapshot.elapsedMs))
                    .build()
            )

        return ListTemplate.Builder()
            .setSingleList(items.build())
            .setHeader(
                Header.Builder()
                    .setTitle(carContext.getString(R.string.aa_trip_info))
                    .build()
            )
            .build()
    }

    private fun buildOdometerTemplate(): Template {
        val snapshot = store.snapshot()
        val useMph = SettingsCache.getSetting(carContext, SETTINGS_KEYS.USE_MPH).toBoolean()

        val items = ItemList.Builder()
            .addItem(
                Row.Builder()
                    .setTitle(carContext.getString(R.string.aa_tracking))
                    .addText(buildString {
                        append(
                            if (snapshot.isTracking) {
                                carContext.getString(R.string.aa_started)
                            } else {
                                carContext.getString(R.string.aa_stopped)
                            }
                        )
                        append(carContext.getString(R.string.aa_dot_back))
                    })
                    .setOnClickListener {
                        screenManager.pop()
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle(carContext.getString(R.string.aa_odometer))
                    .addText(
                        snapshot.odometerKm?.let {
                            if(useMph)
                                String.format(Locale.US, "%.1f miles", (kmhToMph(it) / 10.0f))
                            else
                                String.format(Locale.US, "%.1f km", (it / 10.0f))
                        } ?: carContext.getString(R.string.aa_unavailable)
                    )
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle(carContext.getString(R.string.aa_trip_odometer))
                    .addText(
                        snapshot.tripOdometerKm?.let {
                            if(useMph)
                                String.format(Locale.US, "%.1f miles", (kmhToMph(it) / 10.0f))
                            else
                                String.format(Locale.US, "%.1f km", (it / 10.0f))
                        } ?: carContext.getString(R.string.aa_unavailable)
                    )
                    .build()
            )

        return ListTemplate.Builder()
            .setSingleList(items.build())
            .setHeader(
                Header.Builder()
                    .setTitle(carContext.getString(R.string.aa_odometer))
                    .build()
            )
            .build()
    }

    private fun buildActionsTemplate(): Template {
        val startIcon = CarIcon.Builder(
            IconCompat.createWithResource(carContext, R.drawable.ic_play)
        ).build()

        val stopIcon = CarIcon.Builder(
            IconCompat.createWithResource(carContext, R.drawable.ic_stop)
        ).build()

        val resetIcon = CarIcon.Builder(
            IconCompat.createWithResource(carContext, R.drawable.ic_clear)
        ).build()

        val backIcon = CarIcon.Builder(
            IconCompat.createWithResource(carContext, R.drawable.ic_back)
        ).build()

        val grid = ItemList.Builder()
            .addItem(
                GridItem.Builder()
                    .setTitle(carContext.getString(R.string.aa_start))
                    .setText(carContext.getString(R.string.aa_start_tracking))
                    .setImage(startIcon, GridItem.IMAGE_TYPE_ICON)
                    .setOnClickListener {
                        TrackingService.startTracking(carContext.applicationContext)
                        activeTab = TripTab.VALUES
                        invalidate()
                    }
                    .build()
            )
            .addItem(
                GridItem.Builder()
                    .setTitle(carContext.getString(R.string.aa_stop))
                    .setText(carContext.getString(R.string.aa_stop_tracking))
                    .setImage(stopIcon, GridItem.IMAGE_TYPE_ICON)
                    .setOnClickListener {
                        TrackingService.stopTracking(carContext.applicationContext)
                        activeTab = TripTab.VALUES
                        invalidate()
                    }
                    .build()
            )
            .addItem(
                GridItem.Builder()
                    .setTitle(carContext.getString(R.string.aa_reset))
                    .setText(carContext.getString(R.string.aa_reset_average))
                    .setImage(resetIcon, GridItem.IMAGE_TYPE_ICON)
                    .setOnClickListener {
                        TrackingService.resetTracking(carContext.applicationContext)
                        activeTab = TripTab.VALUES
                        invalidate()
                    }
                    .build()
            )
            .addItem(
                GridItem.Builder()
                    .setTitle(carContext.getString(R.string.aa_back))
                    .setText(carContext.getString(R.string.aa_return_to_main_screen))
                    .setImage(backIcon, GridItem.IMAGE_TYPE_ICON)
                    .setOnClickListener {
                        screenManager.popToRoot()
                    }
                    .build()
            )

        return GridTemplate.Builder()
            .setSingleList(grid.build())
            .setHeader(
                Header.Builder()
                    .setTitle(carContext.getString(R.string.aa_actions))
                    .build()
            )
            .build()
    }

    private fun formatElapsed(ms: Long): String {
        val totalSec = ms / 1000
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60

        return if (h > 0) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%02d:%02d", m, s)
        }
    }

    private fun kmhToMph(kmh: Int): Double {
        return kmh * 0.621371
    }

    private fun kmhToMphD(kmh: Double): Double {
        return kmh * 0.621371f
    }
}