package com.github.deadknight.aaproxycompanion.ui.settings

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.service.SerializerMoshi
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.models.SETTINGS_KEYS
import com.github.deadknight.aaproxycompanion.service.apis.models.ServiceDiscoveryResponseDto
import com.github.deadknight.aaproxycompanion.service.apis.models.SettingsData
import com.github.deadknight.aaproxycompanion.ui.shared.ComposableLifecycleHandler
import com.github.deadknight.aaproxycompanion.ui.shared.fromJson
import com.github.deadknight.aaproxycompanion.ui.shared.toJson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object SettingsCache {
    private val lock = Any()
    private var settingsData: SettingsData? = null

    // Only called while holding lock. Never expose the mutable cached map.
    private fun loadLocked(context: Context): SettingsData {
        settingsData?.let { return it }
        val stored = context.applicationContext
            .getSharedPreferences(SHARED_PREF_SETTINGS_KEY, Context.MODE_PRIVATE)
            .getString("settings_data", null)
        val loaded = stored?.let {
            SerializerMoshi.moshiKotlin.fromJson(SettingsData::class.java, it)
        } ?: SettingsData(mutableMapOf())
        if (loaded.map[SETTINGS_KEYS.BT_ALIAS].isNullOrEmpty()) {
            loaded.map[SETTINGS_KEYS.BT_ALIAS] = "aa-proxy-"
        }
        settingsData = loaded
        return loaded
    }

    fun getSettings(context: Context): SettingsData = synchronized(lock) {
        SettingsData(loadLocked(context).map.toMutableMap())
    }

    fun getSetting(context: Context, key: SETTINGS_KEYS): String? = synchronized(lock) {
        loadLocked(context).map[key]
    }

    fun setSetting(context: Context, key: SETTINGS_KEYS, value: String): Unit = synchronized(lock) {
        val data = loadLocked(context)
        if (data.map[key] == value && key != SETTINGS_KEYS.COMPANION_BT_AUTH_TOKEN) return@synchronized
        val next = SettingsData(data.map.toMutableMap().apply { put(key, value) })
        val json = SerializerMoshi.moshiKotlin.toJson(SettingsData::class.java, next)
        val editor = context.applicationContext
            .getSharedPreferences(SHARED_PREF_SETTINGS_KEY, Context.MODE_PRIVATE)
            .edit().putString("settings_data", json)
        // Publish in order while holding the lock. Token provisioning runs on IO
        // and needs durable persistence before the next Bluetooth connection.
        if (key == SETTINGS_KEYS.COMPANION_BT_AUTH_TOKEN) {
            val saved = editor.commit()
            settingsData = next
            if (!saved) throw java.io.IOException("Could not persist Bluetooth authentication token")
        } else {
            editor.apply()
            settingsData = next
        }
        Unit
    }
}

class SettingsViewModel : ViewModel() {

    private val _settingsKeys = MutableStateFlow(mutableStateMapOf<SETTINGS_KEYS, String>())
    val settingsKeys = _settingsKeys.asStateFlow()

    private val _cc = MutableStateFlow(mutableIntStateOf(0))
    val cc = _cc.asStateFlow()

    private val _isLoading = MutableStateFlow(mutableStateOf(false))
    val isLoading = _isLoading.asStateFlow()

    private val _error = MutableStateFlow(mutableStateOf(false))
    val error = _error.asStateFlow()

    private val _successDialog = MutableStateFlow(mutableStateOf(false))
    val successDialog = _successDialog.asStateFlow()

    lateinit var navController: NavController

    var settingsData = SettingsData()

    @Composable
    fun Init(navController: NavController) {
        this.navController = navController
        ComposableLifecycleHandler { event ->
            if (event == Lifecycle.Event.ON_START) {
                settingsData = SettingsCache.getSettings(navController.context)
                settingsData.map.keys.forEach { key ->
                    _settingsKeys.value[key] = settingsData.map[key] ?: ""
                }
            }
            else if (event == Lifecycle.Event.ON_STOP) {

            }
        }
    }

    fun updateField(key: SETTINGS_KEYS, value: String) {
        SettingsCache.setSetting(navController.context, key, value)
    }

    private fun clearState() {
        _error.value.value = false
        _isLoading.value.value = true
    }
}