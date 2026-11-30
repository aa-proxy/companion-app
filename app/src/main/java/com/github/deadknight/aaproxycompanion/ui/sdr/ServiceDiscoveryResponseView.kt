package com.github.deadknight.aaproxycompanion.ui.sdr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.github.deadknight.aaproxycompanion.service.apis.models.AudioConfigurationDto
import com.github.deadknight.aaproxycompanion.service.apis.models.BluetoothServiceDto
import com.github.deadknight.aaproxycompanion.service.apis.models.ConnectionConfigurationDto
import com.github.deadknight.aaproxycompanion.service.apis.models.HeadUnitInfoDto
import com.github.deadknight.aaproxycompanion.service.apis.models.InputSourceServiceDto
import com.github.deadknight.aaproxycompanion.service.apis.models.MediaSinkServiceDto
import com.github.deadknight.aaproxycompanion.service.apis.models.MediaSourceServiceDto
import com.github.deadknight.aaproxycompanion.service.apis.models.NavigationStatusServiceDto
import com.github.deadknight.aaproxycompanion.service.apis.models.RadioServiceDto
import com.github.deadknight.aaproxycompanion.service.apis.models.SensorSourceServiceDto
import com.github.deadknight.aaproxycompanion.service.apis.models.ServiceDiscoveryResponseDto
import com.github.deadknight.aaproxycompanion.service.apis.models.ServiceDto
import com.github.deadknight.aaproxycompanion.service.apis.models.VendorExtensionServiceDto
import com.github.deadknight.aaproxycompanion.service.apis.models.VideoConfigurationDto
import com.github.deadknight.aaproxycompanion.service.apis.models.WifiProjectionServiceDto

@Composable
fun ServiceDiscoveryView(
    serviceDiscoveryResponseDto: ServiceDiscoveryResponseDto,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SdrOverview(serviceDiscoveryResponseDto)

        serviceDiscoveryResponseDto.connectionConfiguration?.let {
            ConnectionConfigurationSection(it)
        }

        serviceDiscoveryResponseDto.headunitInfo?.let {
            HeadUnitInfoSection(it)
        }

        SectionCard(
            title = "Services",
            subtitle = "${serviceDiscoveryResponseDto.services.size} service(s)"
        ) {
            if (serviceDiscoveryResponseDto.services.isEmpty()) {
                EmptyText("No service found.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    serviceDiscoveryResponseDto.services.forEachIndexed { index, service ->
                        ServiceItem(index = index + 1, service = service)
                    }
                }
            }
        }
    }
}

@Composable
private fun SdrOverview(dto: ServiceDiscoveryResponseDto) {
    SectionCard(title = "Vehicle / Head Unit") {
        InfoField("Display name", dto.displayName)
        InfoField("Vehicle make", dto.make)
        InfoField("Vehicle model", dto.model)
        InfoField("Vehicle year", dto.year)
        InfoField("Vehicle id", dto.vehicleId)
        InfoField("Driver position", dto.driverPosition)

        InfoField("Head unit make", dto.headUnitMake)
        InfoField("Head unit model", dto.headUnitModel)
        InfoField("HU software build", dto.headUnitSoftwareBuild)
        InfoField("HU software version", dto.headUnitSoftwareVersion)

        InfoField("Session configuration", dto.sessionConfiguration)
        InfoField("Probe for support", dto.probeForSupport)
        InfoField("Native media during VR", dto.canPlayNativeMediaDuringVr)
    }
}

@Composable
private fun HeadUnitInfoSection(info: HeadUnitInfoDto) {
    SectionCard(title = "HeadUnitInfo") {
        InfoField("Make", info.make)
        InfoField("Model", info.model)
        InfoField("Year", info.year)
        InfoField("Vehicle id", info.vehicleId)
        InfoField("Head unit make", info.headUnitMake)
        InfoField("Head unit model", info.headUnitModel)
        InfoField("HU software build", info.headUnitSoftwareBuild)
        InfoField("HU software version", info.headUnitSoftwareVersion)
    }
}

@Composable
private fun ConnectionConfigurationSection(config: ConnectionConfigurationDto) {
    SectionCard(title = "Connection Configuration") {
        config.pingConfiguration?.let {
            SubTitle("Ping")
            InfoField("Timeout", it.timeoutMs?.let { v -> "${v} ms" })
            InfoField("Interval", it.intervalMs?.let { v -> "${v} ms" })
            InfoField("High latency threshold", it.highLatencyThresholdMs?.let { v -> "${v} ms" })
            InfoField("Tracked ping count", it.trackedPingCount)
        }

        config.wirelessTcpConfiguration?.let {
            SubTitle("Wireless TCP")
            InfoField("Receive buffer", it.socketReceiveBufferSizeKb?.let { v -> "${v} KB" })
            InfoField("Send buffer", it.socketSendBufferSizeKb?.let { v -> "${v} KB" })
            InfoField("Read timeout", it.socketReadTimeoutMs?.let { v -> "${v} ms" })
        }
    }
}

@Composable
private fun ServiceItem(index: Int, service: ServiceDto) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "#$index  ${service.displayName()}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )

            InfoField("Service id", service.id)

            service.sensorSourceService?.let { SensorSourceSection(it) }
            service.mediaSinkService?.let { MediaSinkSection(it) }
            service.inputSourceService?.let { InputSourceSection(it) }
            service.mediaSourceService?.let { MediaSourceSection(it) }
            service.bluetoothService?.let { BluetoothSection(it) }
            service.radioService?.let { RadioSection(it) }
            service.navigationStatusService?.let { NavigationStatusSection(it) }
            service.vendorExtensionService?.let { VendorExtensionSection(it) }
            service.wifiProjectionService?.let { WifiProjectionSection(it) }

            service.mediaPlaybackService?.let {
                SimplePresenceSection("Media Playback Status Service")
            }

            service.phoneStatusService?.let {
                SimplePresenceSection("Phone Status Service")
            }

            service.mediaBrowserService?.let {
                SimplePresenceSection("Media Browser Service")
            }

            service.genericNotificationService?.let {
                SimplePresenceSection("Generic Notification Service")
            }
        }
    }
}

@Composable
private fun SensorSourceSection(service: SensorSourceServiceDto) {
    SubSection("Sensor Source") {
        InfoField("Location characterization", service.locationCharacterization)
        InfoField("Supported fuel types", service.supportedFuelTypes.toDisplayText())
        InfoField("Supported EV connector types", service.supportedEvConnectorTypes.toDisplayText())
        InfoField(
            "Sensors",
            service.sensors
                .mapNotNull { it.sensorType }
                .toDisplayText()
        )
    }
}

@Composable
private fun MediaSinkSection(service: MediaSinkServiceDto) {
    SubSection("Media Sink") {
        InfoField("Available type", service.availableType)
        InfoField("Audio type", service.audioType)
        InfoField("Available while in call", service.availableWhileInCall)
        InfoField("Display id", service.displayId)
        InfoField("Display type", service.displayType)
        InfoField("Initial content keycode", service.initialContentKeycode)

        if (service.audioConfigs.isNotEmpty()) {
            SubTitle("Audio configs")
            service.audioConfigs.forEachIndexed { index, config ->
                InfoField("Audio #${index + 1}", config.toSummary())
            }
        }

        if (service.videoConfigs.isNotEmpty()) {
            SubTitle("Video configs")
            service.videoConfigs.forEachIndexed { index, config ->
                VideoConfigBlock(index + 1, config)
            }
        }
    }
}

@Composable
private fun MediaSourceSection(service: MediaSourceServiceDto) {
    SubSection("Media Source") {
        InfoField("Available type", service.availableType)
        InfoField("Available while in call", service.availableWhileInCall)
        InfoField("Audio config", service.audioConfig?.toSummary())
    }
}

@Composable
private fun InputSourceSection(service: InputSourceServiceDto) {
    SubSection("Input Source") {
        InfoField("Display id", service.displayId)
        InfoField("Keycodes supported", service.keycodesSupported.toDisplayText(maxItems = 40))
        InfoField("Feedback events supported", service.feedbackEventsSupported.toDisplayText())

        if (service.touchscreen.isNotEmpty()) {
            SubTitle("Touchscreens")
            service.touchscreen.forEachIndexed { index, touch ->
                InfoField(
                    "Touchscreen #${index + 1}",
                    listOfNotNull(
                        touch.width?.let { "width=$it" },
                        touch.height?.let { "height=$it" },
                        touch.type?.let { "type=$it" },
                        touch.isSecondary?.let { "secondary=$it" },
                    ).joinToStringOrNull()
                )
            }
        }

        if (service.touchpad.isNotEmpty()) {
            SubTitle("Touchpads")
            service.touchpad.forEachIndexed { index, touch ->
                InfoField(
                    "Touchpad #${index + 1}",
                    listOfNotNull(
                        touch.width?.let { "width=$it" },
                        touch.height?.let { "height=$it" },
                        touch.physicalWidth?.let { "physicalWidth=$it" },
                        touch.physicalHeight?.let { "physicalHeight=$it" },
                        touch.uiNavigation?.let { "uiNavigation=$it" },
                        touch.uiAbsolute?.let { "uiAbsolute=$it" },
                        touch.tapAsSelect?.let { "tapAsSelect=$it" },
                        touch.sensitivity?.let { "sensitivity=$it" },
                    ).joinToStringOrNull()
                )
            }
        }
    }
}

@Composable
private fun BluetoothSection(service: BluetoothServiceDto) {
    SubSection("Bluetooth") {
        InfoField("Car address", service.carAddress)
        InfoField("Supported pairing methods", service.supportedPairingMethods.toDisplayText())
    }
}

@Composable
private fun RadioSection(service: RadioServiceDto) {
    SubSection("Radio") {
        if (service.radioProperties.isEmpty()) {
            EmptyText("No radio properties.")
        } else {
            service.radioProperties.forEachIndexed { index, radio ->
                SubTitle("Radio #${index + 1}")
                InfoField("Radio id", radio.radioId)
                InfoField("Type", radio.type)
                InfoField(
                    "Channel range",
                    radio.channelRange.mapNotNull { range ->
                        val min = range.min
                        val max = range.max
                        when {
                            min != null && max != null -> "$min-$max"
                            min != null -> "min=$min"
                            max != null -> "max=$max"
                            else -> null
                        }
                    }.toDisplayText()
                )
                InfoField("Channel spacings", radio.channelSpacings.toDisplayText())
                InfoField("Channel spacing", radio.channelSpacing)
                InfoField("Background tuner", radio.backgroundTuner)
                InfoField("Region", radio.region)
                InfoField("RDS", radio.rds)
                InfoField("AF switch", radio.afSwitch)
                InfoField("TA", radio.ta)
                InfoField("Traffic service", radio.trafficService)
                InfoField("Audio loopback", radio.audioLoopback)
                InfoField("Mute capability", radio.muteCapability)
                InfoField("Station presets access", radio.stationPresetsAccess)
            }
        }
    }
}

@Composable
private fun NavigationStatusSection(service: NavigationStatusServiceDto) {
    SubSection("Navigation Status") {
        InfoField("Minimum interval", service.minimumIntervalMs?.let { "${it} ms" })
        InfoField("Type", service.type)

        service.imageOptions?.let {
            InfoField(
                "Image options",
                listOfNotNull(
                    it.width?.let { v -> "width=$v" },
                    it.height?.let { v -> "height=$v" },
                    it.colourDepthBits?.let { v -> "colourDepthBits=$v" },
                ).joinToStringOrNull()
            )
        }
    }
}

@Composable
private fun VendorExtensionSection(service: VendorExtensionServiceDto) {
    SubSection("Vendor Extension") {
        InfoField("Service name", service.serviceName)
        InfoField("Package whitelist", service.packageWhiteList.toDisplayText())
        InfoField("Data", service.data?.let { "base64, ${it.length} chars" })
    }
}

@Composable
private fun WifiProjectionSection(service: WifiProjectionServiceDto) {
    SubSection("Wi-Fi Projection") {
        InfoField("Car Wi-Fi BSSID", service.carWifiBssid)
    }
}

@Composable
private fun SimplePresenceSection(title: String) {
    SubSection(title) {
        InfoField("Available", true)
    }
}

@Composable
private fun VideoConfigBlock(index: Int, config: VideoConfigurationDto) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = "Video #$index",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )

        InfoField("Codec resolution", config.codecResolution)
        InfoField("Frame rate", config.frameRate)
        InfoField("Video codec type", config.videoCodecType)
        InfoField("Width margin", config.widthMargin)
        InfoField("Height margin", config.heightMargin)
        InfoField("Density", config.density)
        InfoField("Real density", config.realDensity)
        InfoField("Decoder additional depth", config.decoderAdditionalDepth)
        InfoField("Viewing distance", config.viewingDistance)
        InfoField("Pixel aspect ratio E4", config.pixelAspectRatioE4)

        config.uiConfig?.let { ui ->
            SubTitle("UI config")
            InfoField("Theme", ui.uiTheme)
            InfoField("Margins", ui.margins?.toSummary())
            InfoField("Content insets", ui.contentInsets?.toSummary())
            InfoField("Stable content insets", ui.stableContentInsets?.toSummary())
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            subtitle?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            content()
        }
    }
}

@Composable
private fun SubSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SubTitle(title)
        content()
    }
}

@Composable
private fun SubTitle(text: String) {
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun InfoField(
    label: String,
    value: Any?
) {
    val text = value.toDisplayTextOrNull() ?: return

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            modifier = Modifier.weight(0.42f),
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            modifier = Modifier.weight(0.58f),
            text = text,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = if (text.length > 42 || text.contains("_")) {
                FontFamily.Monospace
            } else {
                FontFamily.Default
            }
        )
    }
}

@Composable
private fun EmptyText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

private fun ServiceDto.displayName(): String {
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

private fun AudioConfigurationDto.toSummary(): String? {
    return listOfNotNull(
        samplingRate?.let { "samplingRate=$it" },
        numberOfBits?.let { "bits=$it" },
        numberOfChannels?.let { "channels=$it" },
    ).joinToStringOrNull()
}

private fun com.github.deadknight.aaproxycompanion.service.apis.models.InsetsDto.toSummary(): String? {
    return listOfNotNull(
        top?.let { "top=$it" },
        bottom?.let { "bottom=$it" },
        left?.let { "left=$it" },
        right?.let { "right=$it" },
    ).joinToStringOrNull()
}

private fun Any?.toDisplayTextOrNull(): String? {
    return when (this) {
        null -> null
        is String -> takeIf { it.isNotBlank() }
        is Boolean -> if (this) "Yes" else "No"
        is Number -> toString()
        else -> toString().takeIf { it.isNotBlank() }
    }
}

private fun List<*>.toDisplayText(maxItems: Int = 24): String? {
    if (isEmpty()) return null

    val shown = take(maxItems).joinToString(", ") { it.toString() }
    return if (size > maxItems) {
        "$shown, +${size - maxItems} more"
    } else {
        shown
    }
}

private fun List<String>.joinToStringOrNull(): String? {
    return takeIf { it.isNotEmpty() }
        ?.joinToString(", ")
        ?.takeIf { it.isNotBlank() }
}