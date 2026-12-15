package com.github.deadknight.aaproxycompanion.car.screens

import android.content.Context
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.CarIcon
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.github.deadknight.aaproxycompanion.car.wasmui.*
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.car.data.LogsRepository
import com.github.deadknight.aaproxycompanion.car.data.SpeedRepository
import com.github.deadknight.aaproxycompanion.car.data.TripAverageSpeedStore
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.sharedPrefName

class MainMenuScreen(
    carContext: CarContext
) : Screen(carContext) {

    private var wasmUiModules = emptyList<UiModule>()
    private var menuOffset = 0
    private var discoveryJob: Job? = null
    private var pairingJob: Job? = null

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                restartDiscovery()
                pairingJob?.cancel()
                pairingJob = lifecycleScope.launch {
                    UiKeys.pairingChanges.collect { restartDiscovery() }
                }
            }

            override fun onStop(owner: LifecycleOwner) {
                pairingJob?.cancel()
                discoveryJob?.cancel()
            }
        })
    }

    private fun publishModules(modules: List<UiModule>) {
        val signature: (UiModule) -> Pair<String, String> = {
            it.registration.identity to it.descriptor.toString()
        }
        if (modules.map(signature) != wasmUiModules.map(signature)) {
            wasmUiModules = modules
            // Preserve the current grid page; onGetTemplate clamps it if the list shrinks.
            invalidate()
        }
    }

    private fun restartDiscovery() {
        discoveryJob?.cancel()
        discoveryJob = lifecycleScope.launch {
            var retryDelay = 2_000L
            while (isActive) {
                val previous = wasmUiModules
                // Forget pairing immediately, even if AAP cannot answer discovery.
                val paired = withContext(Dispatchers.IO) {
                    val keys = UiKeys(carContext)
                    previous.filter { keys.hasPairing(it.registration) }
                }
                ensureActive()
                publishModules(paired)
                val result = try {
                    discoverUi(carContext, paired)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // A failed registration request is not an empty registration list.
                    UiDiscoveryResult(paired, needsRetry = true)
                }
                ensureActive()
                // A phone-side unpair may have happened during a network request.
                val current = withContext(Dispatchers.IO) {
                    val keys = UiKeys(carContext)
                    result.modules.filter { keys.hasPairing(it.registration) }
                }
                ensureActive()
                publishModules(current)
                if (result.needsRetry) {
                    delay(retryDelay)
                    retryDelay = (retryDelay * 2).coerceAtMost(15_000L)
                } else {
                    retryDelay = 2_000L
                    delay(30_000L)
                }
            }
        }
    }

    override fun onGetTemplate(): androidx.car.app.model.Template {
        val builtins = mutableListOf<GridItem>()

        val batteryIcon = CarIcon.Builder(
            IconCompat.createWithResource(carContext, R.drawable.ic_battery)
        ).build()

        builtins.add(
            GridItem.Builder()
                .setTitle(carContext.getString(R.string.aa_battery))
                .setImage(batteryIcon, GridItem.IMAGE_TYPE_ICON)
                .setOnClickListener {
                    screenManager.push(BatteryMenuScreen(carContext))
                }
                .build()
        )

        // Optional future items
        val placeholderIcon = CarIcon.Builder(
            IconCompat.createWithResource(carContext, R.drawable.ic_placeholder)
        ).build()

        val sdrIcon = CarIcon.Builder(
            IconCompat.createWithResource(carContext, R.drawable.ic_sdr)
        ).build()

        builtins.add(
            GridItem.Builder()
                .setTitle(carContext.getString(R.string.sdr_info))
                .setImage(sdrIcon, GridItem.IMAGE_TYPE_ICON)
                .setOnClickListener {
                    screenManager.push(SdrInfoScreen(carContext))
                }
                .build()
        )

        builtins.add(
            GridItem.Builder()
                .setTitle(carContext.getString(R.string.aa_logs))
                .setImage(placeholderIcon, GridItem.IMAGE_TYPE_ICON)
                .setOnClickListener {
                    screenManager.push(LogsMenuScreen(carContext, LogsRepository(
                        lifecycleScope, {
                            when (val result = WService.call { WService.instance().webApi.downloadMessages() }) {
                                is ServiceResult.Success -> {
                                    result.value
                                }
                                else -> {
                                    null
                                }
                            }
                        }
                    )))
                }
                .build()
        )

        val speedIcon = CarIcon.Builder(
            IconCompat.createWithResource(carContext, R.drawable.ic_speed)
        ).build()

        builtins.add(
            GridItem.Builder()
                .setTitle(carContext.getString(R.string.aa_mitm_trip_info))
                .setImage(speedIcon, GridItem.IMAGE_TYPE_ICON)
                .setOnClickListener {
                    screenManager.push(
                        TripScreen(
                            carContext
                        )
                    )
                }
                .build()
        )

        builtins.add(
            GridItem.Builder()
                .setTitle(carContext.getString(R.string.aa_trip_info))
                .setImage(speedIcon, GridItem.IMAGE_TYPE_ICON)
                .setOnClickListener {
                    screenManager.push(
                        SpeedScreen(
                            carContext,
                            SpeedRepository(
                                carContext,
                                TripAverageSpeedStore(
                                    carContext.getSharedPreferences(sharedPrefName, Context.MODE_PRIVATE)
                                )
                            )
                        )
                    )
                }
                .build()
        )

        // Dynamic module tiles are siblings of Battery, SDR, Logs and Trip, not a separate app launcher.
        val modules = wasmUiModules.map { module ->
            GridItem.Builder().setTitle(UiProtocol.text(module.descriptor.getString("title")))
                .setImage(icon(carContext, module.descriptor.optString("icon")), GridItem.IMAGE_TYPE_ICON)
                .setOnClickListener {
                    screenManager.push(WasmUiScreen(carContext, UiConnection(carContext, module), module.descriptor.getString("root")))
                }.build()
        }
        val all = builtins + modules
        val listBuilder = ItemList.Builder()
        val cap = limit(carContext, true)
        if (all.size <= cap || cap < 3) all.take(cap).forEach { listBuilder.addItem(it) }
        else {
            val count = cap - 2
            menuOffset = menuOffset.coerceIn(0, ((all.size - 1) / count) * count)
            all.drop(menuOffset).take(count).forEach { listBuilder.addItem(it) }
            if (menuOffset > 0) listBuilder.addItem(GridItem.Builder().setTitle("Previous")
                .setImage(icon(carContext,"back"),GridItem.IMAGE_TYPE_ICON)
                .setOnClickListener { menuOffset -= count; invalidate() }.build())
            if (menuOffset + count < all.size) listBuilder.addItem(GridItem.Builder().setTitle("More")
                .setImage(icon(carContext,"list"),GridItem.IMAGE_TYPE_ICON)
                .setOnClickListener { menuOffset += count; invalidate() }.build())
        }

        return GridTemplate.Builder()
            .setSingleList(listBuilder.build())
            .setHeader(
                Header.Builder()
                    .setTitle(carContext.getString(R.string.aa_main_menu))
                    .setStartHeaderAction(Action.APP_ICON)
                    .build()
            )
            .build()
    }
}