package com.github.deadknight.aaproxycompanion.car

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.car.app.CarAppService
import com.github.deadknight.aaproxycompanion.plugin.host.DiscoveredPlugin
import com.github.deadknight.aaproxycompanion.service.apis.models.SETTINGS_KEYS
import com.github.deadknight.aaproxycompanion.ui.settings.SettingsCache

enum class PluginSlotCategory {
    NAVIGATION,
    WEATHER
}

enum class PluginSlot(
    val id: String,
    val title: String,
    val category: PluginSlotCategory,
    val packageKey: SETTINGS_KEYS,
    val serviceKey: SETTINGS_KEYS
) {
    NAVIGATION_1(
        id = "navigation_1",
        title = "AAPPN1",
        category = PluginSlotCategory.NAVIGATION,
        packageKey = SETTINGS_KEYS.PLUGIN_NAVIGATION_1_PACKAGE,
        serviceKey = SETTINGS_KEYS.PLUGIN_NAVIGATION_1_SERVICE
    ),
    NAVIGATION_2(
        id = "navigation_2",
        title = "AAPPN2",
        category = PluginSlotCategory.NAVIGATION,
        packageKey = SETTINGS_KEYS.PLUGIN_NAVIGATION_2_PACKAGE,
        serviceKey = SETTINGS_KEYS.PLUGIN_NAVIGATION_2_SERVICE
    ),
    NAVIGATION_3(
        id = "navigation_3",
        title = "AAPPN3",
        category = PluginSlotCategory.NAVIGATION,
        packageKey = SETTINGS_KEYS.PLUGIN_NAVIGATION_3_PACKAGE,
        serviceKey = SETTINGS_KEYS.PLUGIN_NAVIGATION_3_SERVICE
    ),
    NAVIGATION_4(
        id = "navigation_4",
        title = "AAPPN4",
        category = PluginSlotCategory.NAVIGATION,
        packageKey = SETTINGS_KEYS.PLUGIN_NAVIGATION_4_PACKAGE,
        serviceKey = SETTINGS_KEYS.PLUGIN_NAVIGATION_4_SERVICE
    );
    /*WEATHER_1(
        id = "weather_1",
        title = "AAPPW1",
        category = PluginSlotCategory.WEATHER,
        packageKey = SETTINGS_KEYS.PLUGIN_WEATHER_1_PACKAGE,
        serviceKey = SETTINGS_KEYS.PLUGIN_WEATHER_1_SERVICE
    ),
    WEATHER_2(
        id = "weather_2",
        title = "AAPPW2",
        category = PluginSlotCategory.WEATHER,
        packageKey = SETTINGS_KEYS.PLUGIN_WEATHER_2_PACKAGE,
        serviceKey = SETTINGS_KEYS.PLUGIN_WEATHER_2_SERVICE
    );*/

    val serviceClass: Class<out CarAppService>
        get() = when (this) {
            NAVIGATION_1 -> PluginNavigation1CarAppService::class.java
            NAVIGATION_2 -> PluginNavigation2CarAppService::class.java
            NAVIGATION_3 -> PluginNavigation3CarAppService::class.java
            NAVIGATION_4 -> PluginNavigation4CarAppService::class.java
           /* WEATHER_1 -> PluginWeather1CarAppService::class.java
            WEATHER_2 -> PluginWeather2CarAppService::class.java*/
        }
}

data class PluginBinding(
    val packageName: String,
    val serviceName: String
) {
    val isValid: Boolean
        get() = packageName.isNotBlank() && serviceName.isNotBlank()
}

object PluginSlotManager {
    fun getBinding(context: Context, slot: PluginSlot): PluginBinding? {
        val packageName = SettingsCache.getSetting(context, slot.packageKey).orEmpty()
        val serviceName = SettingsCache.getSetting(context, slot.serviceKey).orEmpty()

        if (packageName.isBlank() || serviceName.isBlank()) {
            return null
        }

        return PluginBinding(packageName = packageName, serviceName = serviceName)
    }

    fun setBinding(context: Context, slot: PluginSlot, plugin: DiscoveredPlugin?) {
        if (plugin == null) {
            clearBinding(context, slot)
            return
        }

        PluginSlot.values()
            .filter { otherSlot -> otherSlot != slot }
            .forEach { otherSlot ->
                val otherBinding = getBinding(context, otherSlot)
                if (otherBinding?.packageName == plugin.packageName) {
                    clearBinding(context, otherSlot)
                }
            }

        SettingsCache.setSetting(context, slot.packageKey, plugin.packageName)
        SettingsCache.setSetting(context, slot.serviceKey, plugin.serviceName)
        setSlotEnabled(context, slot, true)
    }

    fun clearBinding(context: Context, slot: PluginSlot) {
        SettingsCache.setSetting(context, slot.packageKey, "")
        SettingsCache.setSetting(context, slot.serviceKey, "")
        setSlotEnabled(context, slot, false)
    }

    fun syncSlotEnabled(context: Context, slot: PluginSlot) {
        setSlotEnabled(context, slot, getBinding(context, slot)?.isValid == true)
    }

    fun syncAllSlots(context: Context) {
        PluginSlot.values().forEach { slot ->
            syncSlotEnabled(context, slot)
        }
    }

    fun matches(binding: PluginBinding?, plugin: DiscoveredPlugin): Boolean {
        return binding?.packageName == plugin.packageName && binding.serviceName == plugin.serviceName
    }

    private fun setSlotEnabled(context: Context, slot: PluginSlot, enabled: Boolean) {
        val componentName = ComponentName(context, slot.serviceClass)
        val newState = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }

        context.packageManager.setComponentEnabledSetting(
            componentName,
            newState,
            PackageManager.DONT_KILL_APP
        )
    }
}
