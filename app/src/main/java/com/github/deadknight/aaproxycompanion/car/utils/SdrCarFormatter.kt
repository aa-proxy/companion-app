package com.github.deadknight.aaproxycompanion.car.utils

import com.github.deadknight.aaproxycompanion.service.apis.models.ServiceDto

fun ServiceDto.displayName(): String {
    return when {
        sensorSourceService != null -> "Sensor Source"
        mediaSinkService != null -> "Media Sink"
        inputSourceService != null -> "Input Source"
        mediaSourceService != null -> "Media Source"
        bluetoothService != null -> "Bluetooth"
        radioService != null -> "Radio"
        navigationStatusService != null -> "Navigation Status"
        mediaPlaybackService != null -> "Media Playback Status"
        phoneStatusService != null -> "Phone Status"
        mediaBrowserService != null -> "Media Browser"
        vendorExtensionService != null -> "Vendor Extension"
        genericNotificationService != null -> "Generic Notification"
        wifiProjectionService != null -> "Wi-Fi Projection"
        else -> "Unknown Service"
    }
}

fun ServiceDto.shortSummary(): String {
    return when {
        sensorSourceService != null -> {
            val count = sensorSourceService?.sensors.orEmpty().size
            "$count sensor(s)"
        }

        mediaSinkService != null -> {
            val sink = mediaSinkService
            listOfNotNull(
                sink?.availableType,
                sink?.audioType,
                sink?.displayType
            ).joinToString(", ").ifBlank { "Media sink" }
        }

        inputSourceService != null -> {
            val input = inputSourceService
            listOfNotNull(
                input?.keycodesSupported?.size?.let { "$it keycodes" },
                input?.touchscreen?.size?.let { "$it touchscreen(s)" },
                input?.touchpad?.size?.let { "$it touchpad(s)" }
            ).joinToString(", ").ifBlank { "Input source" }
        }

        mediaSourceService != null -> {
            listOfNotNull(
                mediaSourceService?.availableType,
                mediaSourceService?.audioConfig?.samplingRate?.let { "$it Hz" }
            ).joinToString(", ").ifBlank { "Media source" }
        }

        bluetoothService != null -> bluetoothService?.carAddress ?: "Bluetooth"
        vendorExtensionService != null -> vendorExtensionService?.serviceName ?: "Vendor extension"
        wifiProjectionService != null -> wifiProjectionService?.carWifiBssid ?: "Wi-Fi projection"
        radioService != null -> "${radioService?.radioProperties.orEmpty().size} radio(s)"
        navigationStatusService != null -> navigationStatusService?.type ?: "Navigation status"
        else -> "Tap for details"
    }
}

fun Any?.toDisplayTextOrNull(): String? {
    return when (this) {
        null -> null
        is String -> this.takeIf { it.isNotBlank() }
        is Boolean -> if (this) "Yes" else "No"
        is Number -> this.toString()
        else -> this.toString().takeIf { it.isNotBlank() }
    }
}

fun List<*>?.joinReadable(maxItems: Int = 18): String? {
    val list = this.orEmpty()
    if (list.isEmpty()) return null

    val shown = list.take(maxItems).joinToString(", ") { it.toString() }

    return if (list.size > maxItems) {
        "$shown, +${list.size - maxItems} more"
    } else {
        shown
    }
}