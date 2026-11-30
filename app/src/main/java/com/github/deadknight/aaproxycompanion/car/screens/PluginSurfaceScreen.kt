package com.github.deadknight.aaproxycompanion.car.screens

import android.graphics.Rect
import android.util.Log
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.annotations.ExperimentalCarApi
import androidx.car.app.annotations.RequiresCarApi
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Header
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.MapController
import androidx.car.app.navigation.model.MapWithContentTemplate
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.car.PluginSession
import com.github.deadknight.aaproxycompanion.car.PluginSlot
import com.github.deadknight.aaproxycompanion.car.PluginSlotCategory
import com.github.deadknight.aaproxycompanion.car.render.ComposeSurfacePresenter
import com.github.deadknight.aaproxycompanion.plugin.JsonEnvelope
import com.github.deadknight.aaproxycompanion.plugin.PluginDataKeys
import com.github.deadknight.aaproxycompanion.plugin.PluginJson
import com.github.deadknight.aaproxycompanion.plugin.SystemThemeData

class PluginSurfaceScreen(
    carContext: CarContext,
    private val session: PluginSession,
    private val slot: PluginSlot
) : Screen(carContext) {

    private val presenter = ComposeSurfacePresenter(
        carContext = carContext,
        lifecycleOwner = session,
        savedStateRegistryOwner = session,
        pluginMode = true,
        pluginSlot = slot
    )

    private var isInPanMode = false
    private var lastTheme = "dark"

    private val surfaceCallback = object : SurfaceCallback {
        override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
            if(surfaceContainer.surface == null)
                return
            Log.d("AA_TOUCH", "surface available ${surfaceContainer.width}x${surfaceContainer.height} dpi=${surfaceContainer.dpi} slot=${slot.id}")
            presenter.attach(
                surface = surfaceContainer.surface!!,
                width = surfaceContainer.width,
                height = surfaceContainer.height,
                densityDpi = surfaceContainer.dpi
            )
        }

        override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
            Log.d("AA_TOUCH", "surface destroyed slot=${slot.id}")
            presenter.detach()
        }

        override fun onVisibleAreaChanged(visibleArea: Rect) {
            Log.d("AA_TOUCH", "visible area=$visibleArea slot=${slot.id}")
            presenter.updateVisibleArea(visibleArea)
        }

        override fun onStableAreaChanged(stableArea: Rect) {
            Log.d("AA_TOUCH", "stable area=$stableArea slot=${slot.id}")
            presenter.updateStableArea(stableArea)
        }

        override fun onClick(x: Float, y: Float) {
            Log.d("AA_TOUCH", "onClick x=$x y=$y slot=${slot.id}")
            presenter.dispatchTap(x, y)
            invalidate()
        }

        override fun onScroll(distanceX: Float, distanceY: Float) {
            Log.d("AA_TOUCH", "onScroll dx=$distanceX dy=$distanceY slot=${slot.id}")
            presenter.dispatchScroll(distanceX, distanceY)
            invalidate()
        }

        override fun onFling(velocityX: Float, velocityY: Float) {
            Log.d("AA_TOUCH", "onFling vx=$velocityX vy=$velocityY slot=${slot.id}")
        }

        override fun onScale(focusX: Float, focusY: Float, scaleFactor: Float) {
            Log.d("AA_TOUCH", "onScale fx=$focusX fy=$focusY scale=$scaleFactor slot=${slot.id}")
        }
    }

    private val lifecycleObserver = LifecycleEventObserver { _, event ->
        when (event) {
            Lifecycle.Event.ON_START -> {
                carContext.getCarService(AppManager::class.java)
                    .setSurfaceCallback(surfaceCallback)
            }
            Lifecycle.Event.ON_STOP,
            Lifecycle.Event.ON_DESTROY -> {
                presenter.detach()
            }
            else -> Unit
        }
    }

    init {
        lifecycle.addObserver(lifecycleObserver)
    }

    @ExperimentalCarApi
    override fun onGetTemplate(): Template {
        updateThemeIfNeeded()

        val templateActionStrip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setIcon(
                        CarIcon.Builder(
                            IconCompat.createWithResource(carContext, R.drawable.ic_back)
                        ).build()
                    )
                    .setOnClickListener {
                        presenter.sendBackRequest()
                    }
                    .build()
            )
            .build()

        val mapActionStrip = ActionStrip.Builder()
            .addAction(Action.PAN)
            .build()

        return when (slot.category) {
            PluginSlotCategory.NAVIGATION -> buildNavigationTemplate(templateActionStrip, mapActionStrip)
            PluginSlotCategory.WEATHER -> buildWeatherTemplate(templateActionStrip, mapActionStrip)
        }
    }

    private fun updateThemeIfNeeded() {
        val currentTheme = if(carContext.isDarkMode) "dark" else "light"
        if(currentTheme != lastTheme) {
            lastTheme = currentTheme
            presenter.updatePluginData(
                PluginDataKeys.SYSTEM_THEME.value,
                PluginJson.encode(
                    JsonEnvelope(
                        version = 1,
                        timestamp = System.currentTimeMillis(),
                        dataJson = PluginJson.encode(
                            SystemThemeData(
                                theme = currentTheme
                            )
                        )
                    )
                )
            )
        }
    }

    private fun buildNavigationTemplate(
        templateActionStrip: ActionStrip,
        mapActionStrip: ActionStrip
    ): Template {
        return NavigationTemplate.Builder()
            .setBackgroundColor(androidx.car.app.model.CarColor.BLUE)
            .setActionStrip(templateActionStrip)
            .setMapActionStrip(mapActionStrip)
            .setPanModeListener { panMode ->
                Log.d("AA_TOUCH", "pan mode=$panMode slot=${slot.id}")
                isInPanMode = panMode
                invalidate()
            }
            .build()
    }

    @ExperimentalCarApi
    @RequiresCarApi(7)
    private fun buildWeatherTemplate(
        templateActionStrip: ActionStrip,
        mapActionStrip: ActionStrip
    ): Template {
        val contentTemplate = MessageTemplate.Builder(slot.title)
            .setHeader(
                Header.Builder()
                    .setTitle(slot.title)
                    .build()
            )
            .build()

        val mapController = MapController.Builder()
            .setMapActionStrip(mapActionStrip)
            .setPanModeListener { panMode ->
                Log.d("AA_TOUCH", "pan mode=$panMode slot=${slot.id}")
                isInPanMode = panMode
                invalidate()
            }
            .build()

        return MapWithContentTemplate.Builder()
            .setContentTemplate(contentTemplate)
            .setMapController(mapController)
            .setActionStrip(templateActionStrip)
            .build()
    }
}
