package com.github.deadknight.aaproxycompanion.service.apis.models

import android.content.Context
import android.os.Parcelable
import com.github.deadknight.aaproxycompanion.service.SerializerMoshi
import com.github.deadknight.aaproxycompanion.service.fromJson
import com.github.deadknight.aaproxycompanion.service.toJson
import com.squareup.moshi.JsonClass
import kotlinx.parcelize.Parcelize

@DoNotStrip
enum class SETTINGS_KEYS {
    REMOVE_BT,
    REMOVE_BT_NAME,
    BT_ALIAS,
    BLE_PASSWORD,
    COMPANION_BT_AUTH_TOKEN,
    COMPANION_BT_SETUP_SKIPPED,
    AA_PROXY_RS_BT_MAC,
    LAST_BACKUP,
    ACU,
    ACU_LC,
    USE_MPH,
    TRIP_UPDATE_SPEED,
    AA_DPI,
    SELECTED_PLUGIN,
    PLUGIN_NAVIGATION_1_PACKAGE,
    PLUGIN_NAVIGATION_1_SERVICE,
    PLUGIN_NAVIGATION_2_PACKAGE,
    PLUGIN_NAVIGATION_2_SERVICE,
    PLUGIN_NAVIGATION_3_PACKAGE,
    PLUGIN_NAVIGATION_3_SERVICE,
    PLUGIN_NAVIGATION_4_PACKAGE,
    PLUGIN_NAVIGATION_4_SERVICE,
    PLUGIN_WEATHER_1_PACKAGE,
    PLUGIN_WEATHER_1_SERVICE,
    PLUGIN_WEATHER_2_PACKAGE,
    PLUGIN_WEATHER_2_SERVICE,
    CHECK_BINARY_UPDATE,
    CHECK_APP_UPDATE,
    APP_BETA_CHANNEL,
    DIRECT_CONNECTION,
    DIRECT_CONNECTION_IP,
    CUSTOM_AA_VIEW,
}

@JsonClass(generateAdapter = true)
@Parcelize
data class AppVersionInfo(
    val version: String,
    val url: String,
    val betaVersion: String,
    val betaUrl: String
) : Parcelable

@DoNotStrip
data class SettingsData(
    val map: MutableMap<SETTINGS_KEYS, String> = mutableMapOf()
)

const val SHARED_PREF_SETTINGS_KEY = "settings"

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