package com.github.deadknight.aaproxycompanion.ui.pluginselector

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.car.PluginBinding
import com.github.deadknight.aaproxycompanion.car.PluginSlot
import com.github.deadknight.aaproxycompanion.car.PluginSlotManager
import com.github.deadknight.aaproxycompanion.plugin.host.DiscoveredPlugin
import com.github.deadknight.aaproxycompanion.plugin.host.PluginConnectionManager
import com.github.deadknight.aaproxycompanion.plugin.host.PluginDiscovery
import com.github.deadknight.aaproxycompanion.service.apis.models.SETTINGS_KEYS
import com.github.deadknight.aaproxycompanion.ui.settings.SettingsCache
import com.github.deadknight.aaproxycompanion.ui.shared.ComposableLifecycleHandler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class PluginSelectorViewModel : ViewModel() {
    private val _isLoading = MutableStateFlow(mutableStateOf(false))
    val isLoading = _isLoading.asStateFlow()

    private val _error = MutableStateFlow(mutableStateOf(false))
    val error = _error.asStateFlow()

    private val _information = MutableStateFlow(mutableStateOf(true))
    val information = _information.asStateFlow()

    private val _pluginList = MutableStateFlow(mutableStateListOf<DiscoveredPlugin>())
    val pluginList = _pluginList.asStateFlow()

    private val _slotBindings = MutableStateFlow(mutableStateMapOf<PluginSlot, PluginBinding?>())
    val slotBindings = _slotBindings.asStateFlow()

    lateinit var navController: NavController

    @Composable
    fun Init(navController: NavController) {
        this.navController = navController

        ComposableLifecycleHandler { event ->
            if (event == Lifecycle.Event.ON_START) {
                getPlugins(navController.context)
            }
            else if (event == Lifecycle.Event.ON_STOP) {
            }
        }
    }

    fun clearState() {
        _error.value.value = false
        _isLoading.value.value = true
    }

    fun getPlugins(context: Context) {
        clearState()

        _pluginList.value.clear()
        val discovery = PluginDiscovery(context)
        _pluginList.value.addAll(discovery.discover(PluginConnectionManager.ACTION_AAPROXY_PLUGIN))

        migrateLegacySelectedPluginIfNeeded(context)
        refreshSlotBindings(context)

        if(_pluginList.value.isEmpty()) {
            _error.value.value = true
        }

        _isLoading.value.value = false
    }

    fun selectPlugin(context: Context, slot: PluginSlot, plugin: DiscoveredPlugin, checked: Boolean) {
        if (checked) {
            PluginSlotManager.setBinding(context, slot, plugin)
        } else if (PluginSlotManager.matches(PluginSlotManager.getBinding(context, slot), plugin)) {
            PluginSlotManager.clearBinding(context, slot)
        }

        refreshSlotBindings(context)
    }

    fun clearSlot(context: Context, slot: PluginSlot) {
        PluginSlotManager.clearBinding(context, slot)
        refreshSlotBindings(context)
    }

    private fun refreshSlotBindings(context: Context) {
        PluginSlot.values().forEach { slot ->
            val binding = PluginSlotManager.getBinding(context, slot)
            if (binding == null) {
                _slotBindings.value[slot] = null
                PluginSlotManager.syncSlotEnabled(context, slot)
                return@forEach
            }

            val stillInstalled = _pluginList.value.any { plugin ->
                plugin.packageName == binding.packageName && plugin.serviceName == binding.serviceName
            }

            if (stillInstalled) {
                _slotBindings.value[slot] = binding
                PluginSlotManager.syncSlotEnabled(context, slot)
            } else {
                PluginSlotManager.clearBinding(context, slot)
                _slotBindings.value[slot] = null
            }
        }
    }

    private fun migrateLegacySelectedPluginIfNeeded(context: Context) {
        val slotAlreadyConfigured = PluginSlot.values().any { slot ->
            PluginSlotManager.getBinding(context, slot)?.isValid == true
        }

        if (slotAlreadyConfigured) {
            return
        }

        val selectedPackage = SettingsCache.getSetting(context, SETTINGS_KEYS.SELECTED_PLUGIN).orEmpty()
        if (selectedPackage.isBlank()) {
            return
        }

        val firstMatch = _pluginList.value.firstOrNull { plugin ->
            plugin.packageName == selectedPackage
        }

        if (firstMatch != null) {
            PluginSlotManager.setBinding(context, PluginSlot.NAVIGATION_1, firstMatch)
        }

        SettingsCache.setSetting(context, SETTINGS_KEYS.SELECTED_PLUGIN, "")
    }
}
