package com.github.deadknight.aaproxycompanion.car.screens

import android.graphics.Rect
import android.util.Log
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.car.NavigationSession
import com.github.deadknight.aaproxycompanion.car.render.ComposeSurfacePresenter

class NavigationSurfaceScreen(
    carContext: CarContext,
    private val session: NavigationSession
) : Screen(carContext) {

    private val presenter = ComposeSurfacePresenter(
        carContext = carContext,
        lifecycleOwner = session,
        savedStateRegistryOwner = session
    )

    private var isInPanMode = false

    private val surfaceCallback = object : SurfaceCallback {
        override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
            Log.d("AA_TOUCH", "surface available ${surfaceContainer.width}x${surfaceContainer.height} dpi=${surfaceContainer.dpi}")
            presenter.attach(
                surface = surfaceContainer.surface!!,
                width = surfaceContainer.width,
                height = surfaceContainer.height,
                densityDpi = surfaceContainer.dpi
            )
        }

        override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
            Log.d("AA_TOUCH", "surface destroyed")
            presenter.detach()
        }

        override fun onVisibleAreaChanged(visibleArea: Rect) {
            Log.d("AA_TOUCH", "visible area=$visibleArea")
            presenter.updateVisibleArea(visibleArea)
        }

        override fun onStableAreaChanged(stableArea: Rect) {
            Log.d("AA_TOUCH", "stable area=$stableArea")
            presenter.updateStableArea(stableArea)
        }

        override fun onClick(x: Float, y: Float) {
            Log.d("AA_TOUCH", "onClick x=$x y=$y")
            presenter.dispatchTap(x, y)
            invalidate()
        }

        override fun onScroll(distanceX: Float, distanceY: Float) {
            Log.d("AA_TOUCH", "onScroll dx=$distanceX dy=$distanceY")
            presenter.dispatchScroll(distanceX, distanceY)
            invalidate()
        }

        override fun onFling(velocityX: Float, velocityY: Float) {
            Log.d("AA_TOUCH", "onFling vx=$velocityX vy=$velocityY")
        }

        override fun onScale(focusX: Float, focusY: Float, scaleFactor: Float) {
            Log.d("AA_TOUCH", "onScale fx=$focusX fy=$focusY scale=$scaleFactor")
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

    override fun onGetTemplate(): Template {
        val templateActionStrip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setIcon(
                        CarIcon.Builder(
                            IconCompat.createWithResource(carContext, R.drawable.ic_car)
                        ).build()
                    )
                    .setOnClickListener { }
                    .build()
            )
            .build()

        val mapActionStrip = ActionStrip.Builder()
            .addAction(Action.PAN)
            .build()

        return NavigationTemplate.Builder()
            .setBackgroundColor(androidx.car.app.model.CarColor.BLUE)
            .setActionStrip(templateActionStrip)
            .setMapActionStrip(mapActionStrip)
            .setPanModeListener { panMode ->
                Log.d("AA_TOUCH", "pan mode=$panMode")
                isInPanMode = panMode
                invalidate()
            }
            .build()
    }
}