package com.github.deadknight.aaproxycompanion.car.render

import android.app.Presentation
import android.content.Context
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.SystemClock
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.Display
import android.view.InputDevice
import android.view.MotionEvent
import android.view.Surface
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.car.app.CarContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.remote.player.core.RemoteDocument
import androidx.compose.remote.player.view.RemoteComposePlayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.github.deadknight.aaproxycompanion.car.PluginSlot
import com.github.deadknight.aaproxycompanion.car.PluginSlotManager
import com.github.deadknight.aaproxycompanion.car.model.WsOdometer
import com.github.deadknight.aaproxycompanion.car.model.WsTyrePressures
import com.github.deadknight.aaproxycompanion.car.model.WsVehicleEnergyForecast
import com.github.deadknight.aaproxycompanion.plugin.EventSubscribeTopicResultdata
import com.github.deadknight.aaproxycompanion.plugin.EventTopicData
import com.github.deadknight.aaproxycompanion.plugin.EventUnsubscribeTopicResultdata
import com.github.deadknight.aaproxycompanion.plugin.JsonEnvelope
import com.github.deadknight.aaproxycompanion.plugin.NavigationEntry
import com.github.deadknight.aaproxycompanion.plugin.NavigationState
import com.github.deadknight.aaproxycompanion.plugin.PluginAction
import com.github.deadknight.aaproxycompanion.plugin.PluginActions
import com.github.deadknight.aaproxycompanion.plugin.PluginContract
import com.github.deadknight.aaproxycompanion.plugin.PluginDataKeys
import com.github.deadknight.aaproxycompanion.plugin.PluginJson
import com.github.deadknight.aaproxycompanion.plugin.PluginRenderRequest
import com.github.deadknight.aaproxycompanion.plugin.SystemThemeData
import com.github.deadknight.aaproxycompanion.plugin.TpmsWheelData
import com.github.deadknight.aaproxycompanion.plugin.VehicleEnergyForecast
import com.github.deadknight.aaproxycompanion.plugin.VehicleEnergyPoint
import com.github.deadknight.aaproxycompanion.plugin.VehicleOdometerData
import com.github.deadknight.aaproxycompanion.plugin.VehicleSpeedData
import com.github.deadknight.aaproxycompanion.plugin.VehicleTpmsData
import com.github.deadknight.aaproxycompanion.plugin.host.PluginConnectionManager
import com.github.deadknight.aaproxycompanion.service.Topic
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.models.SETTINGS_KEYS
import com.github.deadknight.aaproxycompanion.ui.settings.SettingsCache
import com.github.deadknight.aaproxycompanion.ui.settings.convertStringDensityToFloat
import com.squareup.moshi.JsonClass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

@JsonClass(generateAdapter = false)
data class TopicExtended(
    val uuid: String,
    val topic: Topic
)

class ComposeSurfacePresenter(
    private val carContext: CarContext,
    private val lifecycleOwner: LifecycleOwner,
    private val savedStateRegistryOwner: SavedStateRegistryOwner,
    private val pluginMode: Boolean = false,
    private val pluginSlot: PluginSlot? = null
) {

    private var virtualDisplay: VirtualDisplay? = null
    private var presentation: ComposePresentation? = null
    private var composeView: ComposeView? = null

    private val visibleAreaState = mutableStateOf(Rect())
    private val stableAreaState = mutableStateOf(Rect())
    private val surfaceWidthState = mutableIntStateOf(0)
    private val surfaceHeightState = mutableIntStateOf(0)
    private val backRequestState = mutableIntStateOf(0)
    private val pluginDataState = mutableStateOf<Map<String, String>>(emptyMap())
    private val pluginDataVersionState = mutableIntStateOf(0)
    val topicList = CopyOnWriteArrayList<TopicExtended>()

    var pluginConnectionManager: PluginConnectionManager? = null
        private set

    private var pluginPackage = ""
    private var pluginServiceName = ""

    fun attach(surface: Surface, width: Int, height: Int, densityDpi: Int) {
        if (width <= 0 || height <= 0) return

        val shouldRecreate =
            virtualDisplay == null ||
                    surfaceWidthState.intValue != width ||
                    surfaceHeightState.intValue != height

        if (!shouldRecreate) return

        detach()

        surfaceWidthState.intValue = width
        surfaceHeightState.intValue = height

        val displayManager = carContext.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager

        virtualDisplay = displayManager.createVirtualDisplay(
            "AANavigationComposeSurface",
            width,
            height,
            densityDpi,
            surface,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY
        )

        val display = virtualDisplay?.display ?: return

        val wrapperContext = ContextThemeWrapper(
            carContext,
            com.github.deadknight.aaproxycompanion.R.style.Theme_AAProxyCompanion
        )

        if (pluginMode) {
            pluginDataState.value += (
                    PluginDataKeys.SYSTEM_THEME.value to PluginJson.encode(
                        JsonEnvelope(
                            version = 1,
                            timestamp = System.currentTimeMillis(),
                            dataJson = PluginJson.encode(
                                SystemThemeData(theme = "dark")
                            )
                        )
                    )
                    )

            pluginConnectionManager = PluginConnectionManager(carContext)
            val binding = pluginSlot?.let { PluginSlotManager.getBinding(carContext, it) }
            pluginPackage = binding?.packageName ?: ""
            pluginServiceName = binding?.serviceName ?: ""
        }

        presentation = ComposePresentation(wrapperContext, display).also { pres ->
            pres.show()

            val root = FrameLayout(wrapperContext).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }

            root.setViewTreeLifecycleOwner(lifecycleOwner)
            root.setViewTreeSavedStateRegistryOwner(savedStateRegistryOwner)

            val cv = ComposeView(wrapperContext).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                setViewTreeLifecycleOwner(lifecycleOwner)
                setViewTreeSavedStateRegistryOwner(savedStateRegistryOwner)
            }

            root.addView(
                cv,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )

            pres.setContentView(root)

            cv.setContent {
                val densityValue = forcedComposeDensity(surfaceWidthState.intValue.coerceAtLeast(1))

                CompositionLocalProvider(
                    LocalDensity provides Density(
                        density = densityValue,
                        fontScale = 1f
                    )
                ) {
                    MaterialTheme {
                        SurfaceComposeUi(
                            composeSurfacePresenter = this,
                            visibleArea = visibleAreaState.value,
                            stableArea = stableAreaState.value,
                            surfaceWidth = surfaceWidthState.intValue,
                            surfaceHeight = surfaceHeightState.intValue,
                            pluginMode = pluginMode,
                            pluginConnectionManager = pluginConnectionManager,
                            pluginPackage = pluginPackage,
                            pluginServiceName = pluginServiceName,
                            backRequestCounter = backRequestState.intValue,
                            pluginData = pluginDataState.value,
                            pluginDataVersion = pluginDataVersionState.intValue
                        )
                    }
                }
            }

            composeView = cv
        }
    }

    fun detach() {
        composeView = null

        presentation?.dismiss()
        presentation = null

        virtualDisplay?.release()
        virtualDisplay = null

        visibleAreaState.value = Rect()
        stableAreaState.value = Rect()
        surfaceWidthState.intValue = 0
        surfaceHeightState.intValue = 0
        backRequestState.intValue = 0

        if (pluginMode) {
            pluginConnectionManager?.disconnect()
            pluginConnectionManager = null
            pluginPackage = ""
            pluginServiceName = ""
        }
    }

    fun updateVisibleArea(rect: Rect) {
        Log.d("AA_SURFACE_AREA", "visibleArea=$rect old=${visibleAreaState.value}")
        visibleAreaState.value = Rect(rect)
    }

    fun updateStableArea(rect: Rect) {
        Log.d("AA_SURFACE_AREA", "stableArea=$rect old=${stableAreaState.value}")
        stableAreaState.value = Rect(rect)
    }

    fun dispatchTap(x: Float, y: Float) {
        val view = composeView ?: return
        val surfaceW = surfaceWidthState.intValue
        val surfaceH = surfaceHeightState.intValue

        if (surfaceW <= 0 || surfaceH <= 0 || view.width <= 0 || view.height <= 0) return

        val mappedX = x * view.width / surfaceW.toFloat()
        val mappedY = y * view.height / surfaceH.toFloat()
        val downTime = SystemClock.uptimeMillis()

        Log.d(
            "AA_TOUCH",
            "raw=($x,$y) mapped=($mappedX,$mappedY) view=${view.width}x${view.height} surface=${surfaceW}x${surfaceH}"
        )

        val down = MotionEvent.obtain(
            downTime,
            downTime,
            MotionEvent.ACTION_DOWN,
            mappedX,
            mappedY,
            0
        ).apply {
            source = InputDevice.SOURCE_TOUCHSCREEN
        }

        view.post {
            view.dispatchTouchEvent(down)
            down.recycle()

            view.postDelayed({
                val upTime = SystemClock.uptimeMillis()

                val up = MotionEvent.obtain(
                    downTime,
                    upTime,
                    MotionEvent.ACTION_UP,
                    mappedX,
                    mappedY,
                    0
                ).apply {
                    source = InputDevice.SOURCE_TOUCHSCREEN
                }

                view.dispatchTouchEvent(up)
                up.recycle()
            }, 90L)
        }
    }

    fun dispatchScroll(distanceX: Float, distanceY: Float) {
        val view = composeView ?: return
        val surfaceW = surfaceWidthState.intValue
        val surfaceH = surfaceHeightState.intValue

        if (surfaceW <= 0 || surfaceH <= 0 || view.width <= 0 || view.height <= 0) return

        val scaleX = view.width / surfaceW.toFloat()
        val scaleY = view.height / surfaceH.toFloat()

        val startX = view.width / 2f
        val startY = view.height / 2f
        val endX = startX - distanceX * scaleX
        val endY = startY - distanceY * scaleY

        val downTime = SystemClock.uptimeMillis()

        view.post {
            val down = MotionEvent.obtain(
                downTime,
                downTime,
                MotionEvent.ACTION_DOWN,
                startX,
                startY,
                0
            ).apply {
                source = InputDevice.SOURCE_TOUCHSCREEN
            }

            view.dispatchTouchEvent(down)
            down.recycle()

            repeat(8) { index ->
                val t = (index + 1).toFloat() / 8f
                val mx = startX + (endX - startX) * t
                val my = startY + (endY - startY) * t

                val move = MotionEvent.obtain(
                    downTime,
                    downTime + ((index + 1) * 16L),
                    MotionEvent.ACTION_MOVE,
                    mx,
                    my,
                    0
                ).apply {
                    source = InputDevice.SOURCE_TOUCHSCREEN
                }

                view.dispatchTouchEvent(move)
                move.recycle()
            }

            val up = MotionEvent.obtain(
                downTime,
                downTime + 180L,
                MotionEvent.ACTION_UP,
                endX,
                endY,
                0
            ).apply {
                source = InputDevice.SOURCE_TOUCHSCREEN
            }

            view.dispatchTouchEvent(up)
            up.recycle()
        }
    }

    private fun forcedComposeDensity(widthPx: Int): Float {
        val desiredWidthDp = 1200f
        return (widthPx / desiredWidthDp).coerceIn(1.0f, 1.8f)
    }

    fun sendBackRequest() {
        if (pluginMode) {
            backRequestState.intValue++
        } else {
            Log.d("AA_TOUCH", "back request ignored in local compose mode")
        }
    }

    fun updatePluginData(key: String, json: String) {
        pluginDataState.value = pluginDataState.value + (key to json)
        pluginDataVersionState.intValue++
    }

    fun consumePluginData(key: String) {
        pluginDataState.value = pluginDataState.value - key
        pluginDataVersionState.intValue--
    }

    fun getCarContext(): CarContext = carContext

    private class ComposePresentation(
        context: Context,
        display: Display
    ) : Presentation(context, display)
}

@Composable
private fun SurfaceComposeUi(
    composeSurfacePresenter: ComposeSurfacePresenter,
    visibleArea: Rect,
    stableArea: Rect,
    surfaceWidth: Int,
    surfaceHeight: Int,
    pluginMode: Boolean,
    pluginConnectionManager: PluginConnectionManager?,
    pluginPackage: String,
    pluginServiceName: String,
    backRequestCounter: Int,
    pluginData: Map<String, String>,
    pluginDataVersion: Int,
) {
    val density = LocalDensity.current
    val context = androidx.compose.ui.platform.LocalContext.current

    val contentPadding = remember(visibleArea, stableArea, surfaceWidth, surfaceHeight, density) {
        computeSurfaceContentPadding(
            visibleArea = visibleArea,
            stableArea = stableArea,
            surfaceWidth = surfaceWidth,
            surfaceHeight = surfaceHeight,
            density = density
        )
    }

    /*val stableContentPadding = remember(stableArea, surfaceWidth, surfaceHeight, density) {
        computeStableContentPadding(
            stableArea = stableArea,
            surfaceWidth = surfaceWidth,
            surfaceHeight = surfaceHeight,
            density = density
        )
    }*/

    if (pluginMode) {
        PluginRemoteSurface(
            composeSurfacePresenter = composeSurfacePresenter,
            context = context,
            visibleArea = visibleArea,
            stableArea = stableArea,
            surfaceWidth = surfaceWidth,
            surfaceHeight = surfaceHeight,
            pluginConnectionManager = pluginConnectionManager,
            pluginPackage = pluginPackage,
            pluginServiceName = pluginServiceName,
            backRequestCounter = backRequestCounter,
            pluginData = pluginData,
            pluginDataVersion = pluginDataVersion
        )
    } else {
        buildComposeDocument(context, contentPadding, visibleArea, stableArea)
    }
}

@Composable
private fun PluginRemoteSurface(
    composeSurfacePresenter: ComposeSurfacePresenter,
    context: Context,
    visibleArea: Rect,
    stableArea: Rect,
    surfaceWidth: Int,
    surfaceHeight: Int,
    pluginConnectionManager: PluginConnectionManager?,
    pluginPackage: String,
    pluginServiceName: String,
    backRequestCounter: Int,
    pluginData: Map<String, String>,
    pluginDataVersion: Int
) {
    if (pluginConnectionManager == null || pluginPackage.isBlank() || pluginServiceName.isBlank()) {
        PluginStatusMessage("No plugin selected")
        return
    }

    if (surfaceWidth <= 0 || surfaceHeight <= 0) {
        PluginStatusMessage("Waiting for surface...")
        return
    }

    val connectedPlugin by pluginConnectionManager.connectedPlugin.collectAsState()
    val manifest by pluginConnectionManager.connectedManifest.collectAsState()

   /* val renderWidthPx = remember(stableArea) {
        stableArea.width().coerceAtLeast(1)
    }

    val renderHeightPx = remember(stableArea) {
        stableArea.height().coerceAtLeast(1)
    }*/
    val renderWidthPx = remember(visibleArea, stableArea, surfaceWidth) {
        when {
            surfaceWidth <= 0 -> 1

            !visibleArea.isEmpty -> {
                (visibleArea.right + visibleArea.left)
                    .coerceIn(1, surfaceWidth)
            }

            !stableArea.isEmpty -> {
                (stableArea.right + stableArea.left)
                    .coerceIn(1, surfaceWidth)
            }

            else -> surfaceWidth
        }
    }

    val renderHeightPx = remember(visibleArea, stableArea, surfaceHeight) {
        when {
            surfaceHeight <= 0 -> 1

            !visibleArea.isEmpty -> {
                (visibleArea.bottom + visibleArea.top)
                    .coerceIn(1, surfaceHeight)
            }

            !stableArea.isEmpty -> {
                (stableArea.bottom + stableArea.top)
                    .coerceIn(1, surfaceHeight)
            }

            else -> surfaceHeight
        }
    }

    var error = remember {
        mutableStateOf<Throwable?>(null)
    }

    Log.d(
        "PLUGIN_SURFACE",
        "connected=${connectedPlugin != null} manifest=$manifest package=$pluginPackage service=$pluginServiceName " +
                "render=${renderWidthPx}x$renderHeightPx surface=${surfaceWidth}x$surfaceHeight " +
                "visible=$visibleArea stable=$stableArea"
    )

    val densityMultiplier = remember {
        convertStringDensityToFloat(SettingsCache.getSetting(context, SETTINGS_KEYS.AA_DPI))
    }

    LaunchedEffect(pluginPackage, pluginServiceName) {
        Log.d("PLUGIN_SURFACE", "connect launched package=$pluginPackage service=$pluginServiceName")

        withContext(Dispatchers.IO) {
            runCatching {
                pluginConnectionManager.connect(pluginPackage, pluginServiceName)
                val manifestInternal = pluginConnectionManager.getConnectedManifest()
                manifestInternal?.requestedPluginDataKeys?.forEach {
                    when(it.name) {
                        PluginDataKeys.VEHICLE_SPEED.value -> {
                            WService.instance().subscribeTopic("speed") { topic, speed ->
                                val intSpeed = speed.toIntOrNull()
                                intSpeed?.let {
                                    composeSurfacePresenter.updatePluginData(
                                        PluginDataKeys.VEHICLE_SPEED.value,
                                        PluginJson.encode(VehicleSpeedData(intSpeed / 1000f))
                                    )
                                }
                            }
                        }
                        PluginDataKeys.VEHICLE_ODOMETER.value -> {
                            WService.instance().subscribeTopic("odometer") { topic, odometer ->
                                val wsOdo = PluginJson.decode<WsOdometer>(odometer)
                                wsOdo?.let {
                                    composeSurfacePresenter.updatePluginData(PluginDataKeys.VEHICLE_ODOMETER.value,
                                        PluginJson.encode(VehicleOdometerData(
                                            totalKm = wsOdo.kms.toFloat(),
                                            tripKm = wsOdo.trip_kms?.toFloat() ?: 0f
                                        ))
                                    )
                                }
                            }
                        }
                        PluginDataKeys.VEHICLE_TPMS.value -> {
                            WService.instance().subscribeTopic("tpms") { topic, tpms ->
                                val wsTpms = PluginJson.decode<WsTyrePressures>(tpms)
                                wsTpms?.let {
                                    val mapped = wsTpms.tire_pressures.map { pressure ->
                                        TpmsWheelData(
                                            pressureKpa = pressure,
                                            tempC = null
                                        )
                                    }
                                    if(mapped.size < 4)
                                        return@subscribeTopic
                                    composeSurfacePresenter.updatePluginData(PluginDataKeys.VEHICLE_TPMS.value,
                                        PluginJson.encode(VehicleTpmsData(
                                            mapped
                                        ))
                                    )
                                }
                            }
                        }
                        PluginDataKeys.VEHICLE_ENERGY_FORECAST.value -> {
                            WService.instance().subscribeTopic("vehicle_energy_forecast") { topic, vef ->
                                val wsVef = PluginJson.decode<WsVehicleEnergyForecast>(vef)
                                wsVef?.let {
                                    composeSurfacePresenter.updatePluginData(PluginDataKeys.VEHICLE_ENERGY_FORECAST.value,
                                        PluginJson.encode(VehicleEnergyForecast(
                                            energyAtNextStop = VehicleEnergyPoint(
                                                wsVef.energy_at_next_stop?.distance_meters,
                                                wsVef.energy_at_next_stop?.arrival_battery_energy_wh
                                            ),
                                            distanceToEmpty = VehicleEnergyPoint(
                                                wsVef.distance_to_empty?.distance_meters,
                                                wsVef.distance_to_empty?.arrival_battery_energy_wh
                                            )
                                        ))
                                    )
                                }
                            }
                        }
                        else -> {}
                    }
                }
                manifestInternal?.customDataKeys?.forEach { key ->
                    WService.instance().subscribeTopic(key) { topic, data ->
                        composeSurfacePresenter.updatePluginData(topic, data)
                    }
                }
            }.onFailure {
                Log.e("PLUGIN_SURFACE", "connect failed package=$pluginPackage service=$pluginServiceName", it)
            }
        }
    }

    if (manifest == null || connectedPlugin == null) {
        PluginStatusMessage("Connecting $pluginPackage")
        return
    }

    if (error.value != null) {
        PluginStatusMessage(error.value.toString())
        return
    }

    var navigationState by remember(manifest!!.pluginId, manifest!!.initialScreen, pluginPackage) {
        mutableStateOf(
            NavigationState(
                pluginId = manifest!!.pluginId,
                stack = listOf(
                    NavigationEntry(screen = manifest!!.initialScreen)
                )
            )
        )
    }

    LaunchedEffect(backRequestCounter) {
        if (backRequestCounter > 0) {
            val popped = handlePluginAction(
                presenter = composeSurfacePresenter,
                current = navigationState,
                action = PluginAction(action = PluginActions.POP)
            )

            if (popped != navigationState) {
                navigationState = popped
            }
        }
    }

    val remoteBytes by produceState<ByteArray?>(
        initialValue = null,
        context,
        renderWidthPx,
        renderHeightPx,
        pluginPackage,
        pluginServiceName,
        navigationState,
        pluginDataVersion,
        connectedPlugin
    ) {
        value = null

        if (renderWidthPx > 0 && renderHeightPx > 0 && pluginPackage.isNotBlank()) {
            Log.d(
                "PLUGIN_SURFACE",
                "build document render=${renderWidthPx}x$renderHeightPx " +
                        "surface=${surfaceWidth}x$surfaceHeight stable=$stableArea"
            )

            value = buildRemoteComposeDocument(
                context = context,
                widthPx = renderWidthPx,
                heightPx = renderHeightPx,
                densityMultiplier = densityMultiplier,
                pluginConnectionManager = pluginConnectionManager,
                pluginPackage = pluginPackage,
                pluginServiceName = pluginServiceName,
                navigationState = navigationState,
                pluginData = pluginData,
                onError = {
                    error.value = it
                    it?.printStackTrace()
                }
            )
        }
    }

    val density = LocalDensity.current

    val renderWidthDp = remember(renderWidthPx, density) {
        with(density) { renderWidthPx.toDp() }
    }

    val renderHeightDp = remember(renderHeightPx, density) {
        with(density) { renderHeightPx.toDp() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Box(
            modifier = Modifier
                .width(renderWidthDp)
                .height(renderHeightDp)
                .background(Color(0xFF081C34))
        ) {
            when {
                remoteBytes != null -> {
                    val documentHash = remoteBytes.contentHashCodeOrZero()

                    AndroidView(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xDD263241), RoundedCornerShape(18.dp)),
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )

                                val playerView = RemoteComposePlayer(ctx)

                                addView(
                                    playerView,
                                    FrameLayout.LayoutParams(
                                        FrameLayout.LayoutParams.MATCH_PARENT,
                                        FrameLayout.LayoutParams.MATCH_PARENT
                                    )
                                )
                            }
                        },
                        update = { container ->
                            remoteBytes?.let {
                                val playerView = container.getChildAt(0) as RemoteComposePlayer

                                container.setTag(TAG_DOCUMENT_HASH, documentHash)

                                playerView.setDocument(RemoteDocument(it))

                                playerView.addIdActionListener { id, metadata ->
                                    Log.d("RC_ACTION", "id=$id metadata=$metadata")

                                    val newNavigationState = handlePluginHostAction(
                                        presenter = composeSurfacePresenter,
                                        current = navigationState,
                                        id = id,
                                        metadata = metadata
                                    )

                                    if (newNavigationState != navigationState) {
                                        navigationState = newNavigationState
                                    }
                                }

                                playerView.setDebug(0)
                            }
                        }
                    )
                }

                else -> {
                    if(error.value != null)
                        PluginStatusMessage(error.value.toString())
                    else
                        PluginStatusMessage("Building plugin document...")
                }
            }
        }
    }
}

@Composable
private fun PluginStatusMessage(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xDD263241), RoundedCornerShape(18.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            color = Color.White,
            fontSize = 16.sp
        )
    }
}

fun getRenderRequest(
    context: Context,
    widthPx: Int,
    heightPx: Int,
    densityMultiplier: Float,
    navigationState: NavigationState,
    pluginData: Map<String, String>
): PluginRenderRequest {
    return PluginRenderRequest(
        pluginId = navigationState.pluginId,
        navigationState = navigationState,
        data = pluginData,
        widthPx = widthPx,
        heightPx = heightPx,
        densityDpi = (context.resources.configuration.densityDpi * densityMultiplier)
            .toInt()
            .coerceAtLeast(120)
    )
}

private suspend fun buildRemoteComposeDocument(
    context: Context,
    pluginConnectionManager: PluginConnectionManager?,
    pluginPackage: String,
    pluginServiceName: String,
    widthPx: Int,
    heightPx: Int,
    densityMultiplier: Float,
    navigationState: NavigationState,
    pluginData: Map<String, String>,
    onError: (ex: Throwable?) -> Unit,
): ByteArray? {
    val renderRequest = getRenderRequest(
        context = context,
        widthPx = widthPx,
        heightPx = heightPx,
        densityMultiplier = densityMultiplier,
        navigationState = navigationState,
        pluginData = pluginData
    )

    return renderWithPlugin(
        pluginConnectionManager = pluginConnectionManager,
        packageName = pluginPackage,
        serviceName = pluginServiceName,
        renderRequestJson = PluginJson.encode(renderRequest),
        onError = onError
    )
}

private fun handlePluginHostAction(
    presenter: ComposeSurfacePresenter,
    current: NavigationState,
    id: Int,
    metadata: String?
): NavigationState {
    if (id != PluginContract.HostActionIds.PLUGIN_ACTION || metadata.isNullOrBlank()) {
        return current
    }

    val action = runCatching {
        PluginJson.decode<PluginAction>(metadata)
    }.getOrNull() ?: return current

    return handlePluginAction(
        presenter = presenter,
        current = current,
        action = action
    )
}

private fun handlePluginAction(
    presenter: ComposeSurfacePresenter,
    current: NavigationState,
    action: PluginAction
): NavigationState {
    return when (action.action) {
        PluginActions.PUSH -> {
            val screen = action.screen ?: return current

            current.copy(
                stack = current.stack + NavigationEntry(
                    screen = screen,
                    paramsJson = action.paramsJson
                )
            )
        }

        PluginActions.REPLACE -> {
            val screen = action.screen ?: return current

            val entry = NavigationEntry(
                screen = screen,
                paramsJson = action.paramsJson
            )

            current.copy(
                stack = if (current.stack.isEmpty()) {
                    listOf(entry)
                } else {
                    current.stack.dropLast(1) + entry
                }
            )
        }

        PluginActions.POP -> {
            if (current.stack.size <= 1) {
                current
            } else {
                current.copy(stack = current.stack.dropLast(1))
            }
        }

        PluginActions.SUBSCRIBE_WS_TOPIC -> {
            Log.d(
                "SUBSCRIBE_WS_TOPIC",
                "name=${action.name} payload=${action.payloadJson} params=${action.paramsJson}"
            )
            val uuid = UUID.randomUUID().toString()
            val onEvent: (String, String) -> Unit = { topic, payload ->
                presenter.updatePluginData(
                    PluginDataKeys.EVENT_TOPIC_DATA.value,
                    PluginJson.encode(EventTopicData(
                        uuid,
                        topic,
                        payload
                    ))
                )
            }
            val topic = WService.instance().subscribeTopic(action.name ?: "", onEvent)
            val topicExt = TopicExtended(
                uuid = uuid,
                topic = topic
            )
            presenter.topicList.add(topicExt)
            presenter.updatePluginData(
                PluginDataKeys.EVENT_SUBSCRIBE_TOPIC_RESULT.value,
                PluginJson.encode(EventSubscribeTopicResultdata(
                    uuid = topicExt.uuid,
                    topic = topic.topic
                ))
            )
            current
        }

        PluginActions.UNSUBSCRIBE_WS_TOPIC -> {
            Log.d(
                "UNSUBSCRIBE_WS_TOPIC",
                "name=${action.name} payload=${action.payloadJson} params=${action.paramsJson}"
            )
            val te = presenter.topicList.firstOrNull {
                it.uuid == action.name
            }
            te?.let {
                WService.instance().unsubscribeTopic(te.topic)
                presenter.topicList.remove(te)
                presenter.updatePluginData(
                    PluginDataKeys.EVENT_UNSUBSCRIBE_TOPIC_RESULT.value,
                    PluginJson.encode(
                        EventUnsubscribeTopicResultdata(
                        uuid = te.uuid,
                        topic = te.topic.topic
                    ))
                )
            } ?: {
                presenter.updatePluginData(
                    PluginDataKeys.EVENT_UNSUBSCRIBE_TOPIC_RESULT.value,
                    PluginJson.encode(
                        EventUnsubscribeTopicResultdata(
                            uuid = action.name ?: "",
                            topic = ""
                        ))
                )
            }

            current
        }

        PluginActions.SCRIPT_EVENT -> {
            Log.d(
                "SCRIPT_EVENT",
                "name=${action.name} payload=${action.payloadJson} params=${action.paramsJson}"
            )
            WService.instance().wsApi.scriptEvent(action.name ?: "", action.payloadJson ?: "")
            current
        }

        PluginActions.CONSUME_DATA -> {
            Log.d(
                "CONSUME_DATA",
                "name=${action.name} payload=${action.payloadJson} params=${action.paramsJson}"
            )
            presenter.consumePluginData(action.name ?: "")
            current
        }

        else -> current
    }
}

private suspend fun renderWithPlugin(
    pluginConnectionManager: PluginConnectionManager?,
    packageName: String,
    serviceName: String,
    renderRequestJson: String,
    onError: (ex: Throwable?) -> Unit,
): ByteArray? {
    if (packageName.isBlank() || serviceName.isBlank()) return null

    Log.d("PLUGIN_RENDER", "renderWithPlugin package=$packageName service=$serviceName")

    val plugin = pluginConnectionManager?.ensureConnected(packageName, serviceName)

    Log.d("PLUGIN_RENDER", "ensureConnected result=${plugin != null}")

    if (plugin == null) return null

    Log.d("PLUGIN_RENDER", "calling plugin.render requestSize=${renderRequestJson.length}")

    val bytes: ByteArray? = runCatching {
        plugin.render(renderRequestJson)
    }.onFailure {
        onError.invoke(it)
    }.onSuccess {
        onError.invoke(null)
    }.getOrNull()

    Log.d("PLUGIN_RENDER", "plugin.render returned size=${bytes?.size}")

    return bytes
}

@Composable
private fun buildComposeDocument(
    context: Context,
    contentPadding: PaddingValues,
    visibleArea: Rect,
    stableArea: Rect
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF081C34))
            .padding(contentPadding)
            .clickable {
                Log.d("AA_TOUCH", "compose clickable fired")
            }
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Live Compose Surface",
                color = Color.White,
                fontSize = 20.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(Color(0xDD263241), RoundedCornerShape(18.dp))
                        .padding(14.dp)
                ) {
                    Column {
                        Text(
                            text = "Counter",
                            color = Color.LightGray,
                            fontSize = 12.sp
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(Color(0xDD263241), RoundedCornerShape(18.dp))
                        .padding(14.dp)
                ) {
                    Column {
                        Text(
                            text = "Touch",
                            color = Color.LightGray,
                            fontSize = 12.sp
                        )

                        Text(
                            text = "Tap below",
                            color = Color.White,
                            fontSize = 20.sp
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xDD263241), RoundedCornerShape(18.dp))
                    .clickable { }
                    .padding(14.dp)
            ) {
                Text(
                    text = "Clickable area: tap should increment counter",
                    color = Color.White,
                    fontSize = 14.sp
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0x332EA8FF), RoundedCornerShape(18.dp))
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Rendered directly on car surface",
                    color = Color.White,
                    fontSize = 14.sp
                )
            }

            if (!visibleArea.isEmpty) {
                Text(
                    text = "visible=$visibleArea stable=$stableArea",
                    color = Color.LightGray,
                    fontSize = 10.sp
                )
            }
        }
    }
}

private fun computeSurfaceContentPadding(
    visibleArea: Rect,
    stableArea: Rect,
    surfaceWidth: Int,
    surfaceHeight: Int,
    density: Density,
    padding: Dp = 0.dp,
): PaddingValues {
    if (surfaceWidth <= 0 || surfaceHeight <= 0) {
        return PaddingValues(18.dp)
    }

    val leftPx = if (!visibleArea.isEmpty) {
        visibleArea.left.coerceAtLeast(0)
    } else {
        0
    }

    val rightPx = if (!visibleArea.isEmpty) {
        (surfaceWidth - visibleArea.right).coerceAtLeast(0)
    } else {
        0
    }

    val topPx = if (!stableArea.isEmpty) {
        stableArea.top.coerceAtLeast(0)
    } else if (!visibleArea.isEmpty) {
        visibleArea.top.coerceAtLeast(0)
    } else {
        0
    }

    val bottomPx = if (!stableArea.isEmpty) {
        (surfaceHeight - stableArea.bottom).coerceAtLeast(0)
    } else if (!visibleArea.isEmpty) {
        (surfaceHeight - visibleArea.bottom).coerceAtLeast(0)
    } else {
        0
    }

    return with(density) {
        PaddingValues(
            start = leftPx.toDp() + padding,
            top = topPx.toDp() + padding,
            end = rightPx.toDp() + padding,
            bottom = bottomPx.toDp() + padding
        )
    }
}

private fun computeStableContentPaddingSafe(
    stableArea: Rect,
    surfaceWidth: Int,
    surfaceHeight: Int,
    density: Density,
    padding: Dp = 0.dp,
): PaddingValues {
    if (surfaceWidth <= 0 || surfaceHeight <= 0 || stableArea.isEmpty) {
        return PaddingValues(0.dp)
    }

    val leftPx = stableArea.left.coerceAtLeast(0)
    val topPx = stableArea.top.coerceAtLeast(0)
    val rightPx = (surfaceWidth - stableArea.right).coerceAtLeast(0)
    val bottomPx = (surfaceHeight - stableArea.bottom).coerceAtLeast(0)

    return with(density) {
        PaddingValues(
            start = leftPx.toDp() + padding,
            top = topPx.toDp() + padding,
            end = rightPx.toDp() + padding,
            bottom = bottomPx.toDp() + padding
        )
    }
}

private fun ByteArray?.contentHashCodeOrZero(): Int {
    return this?.contentHashCode() ?: 0
}

private const val TAG_DOCUMENT_HASH = 0xAABBCC01.toInt()