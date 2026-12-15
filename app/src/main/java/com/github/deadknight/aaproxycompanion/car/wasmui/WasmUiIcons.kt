package com.github.deadknight.aaproxycompanion.car.wasmui

import com.github.deadknight.aaproxycompanion.R
import java.util.Locale

/** Stable semantic names for guest UI protocol v1. Unknown names use a plugin glyph. */
internal object WasmUiIcons {
    fun resource(name: String): Int = when (name.trim().lowercase(Locale.ROOT).replace('_', '-')) {
        "car" -> R.drawable.ic_car
        "gauge", "speed" -> R.drawable.ic_speed
        "battery", "battery-charging" -> R.drawable.ic_battery
        "back", "arrow-back" -> R.drawable.ic_back
        "settings" -> R.drawable.ic_settings
        "grid", "dashboard" -> R.drawable.ic_sdr
        "play" -> R.drawable.ic_play
        "stop" -> R.drawable.ic_stop
        "engine" -> R.drawable.ic_wasm_engine
        "plugin", "extension", "puzzle" -> R.drawable.ic_wasm_plugin
        "plus", "add" -> R.drawable.ic_wasm_plus
        "minus", "remove", "subtract" -> R.drawable.ic_wasm_minus
        "volume", "volume-up", "volume-down" -> R.drawable.ic_wasm_volume
        "mute", "volume-off" -> R.drawable.ic_wasm_mute
        "pause" -> R.drawable.ic_wasm_pause
        "power" -> R.drawable.ic_wasm_power
        "list" -> R.drawable.ic_wasm_list
        "check", "done" -> R.drawable.ic_wasm_check
        "close", "cancel" -> R.drawable.ic_wasm_close
        "info" -> R.drawable.ic_wasm_info
        "warning" -> R.drawable.ic_wasm_warning
        "refresh", "sync" -> R.drawable.ic_wasm_refresh
        "next", "chevron-right" -> R.drawable.ic_wasm_next
        "previous", "chevron-left" -> R.drawable.ic_wasm_previous
        "music" -> R.drawable.ic_wasm_music
        "chart", "equalizer" -> R.drawable.ic_wasm_chart
        "bolt", "electric" -> R.drawable.ic_wasm_bolt
        "gear", "transmission" -> R.drawable.ic_wasm_gear
        "eco", "leaf" -> R.drawable.ic_wasm_eco
        "lock" -> R.drawable.ic_wasm_lock
        "bluetooth" -> R.drawable.ic_wasm_bluetooth
        "wifi" -> R.drawable.ic_wasm_wifi
        "location", "map-pin" -> R.drawable.ic_wasm_location
        "timer", "clock" -> R.drawable.ic_wasm_timer
        "speaker", "audio" -> R.drawable.ic_wasm_speaker
        "home" -> R.drawable.ic_wasm_home
        "folder" -> R.drawable.ic_wasm_folder
        "save" -> R.drawable.ic_wasm_save
        "delete" -> R.drawable.ic_wasm_delete
        else -> R.drawable.ic_wasm_plugin
    }
}
