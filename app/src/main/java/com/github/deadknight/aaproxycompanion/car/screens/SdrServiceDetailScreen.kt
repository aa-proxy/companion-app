package com.github.deadknight.aaproxycompanion.car.screens

import com.github.deadknight.aaproxycompanion.car.utils.displayName
import com.github.deadknight.aaproxycompanion.car.utils.joinReadable
import com.github.deadknight.aaproxycompanion.car.utils.toDisplayTextOrNull
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import com.github.deadknight.aaproxycompanion.service.apis.models.ServiceDto

class SdrServiceDetailScreen(
    carContext: CarContext,
    private val serviceIndex: Int,
    private val service: ServiceDto
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val listBuilder = ItemList.Builder()

        addField(listBuilder, "Service type", service.displayName())
        addField(listBuilder, "Service id", service.id)

        service.sensorSourceService?.let { sensor ->
            addField(listBuilder, "Location characterization", sensor.locationCharacterization)
            addField(listBuilder, "Supported fuel types", sensor.supportedFuelTypes.joinReadable())
            addField(listBuilder, "Supported EV connectors", sensor.supportedEvConnectorTypes.joinReadable())
            addField(
                listBuilder,
                "Sensors",
                sensor.sensors
                    .mapNotNull { it.sensorType }
                    .joinReadable(maxItems = 20)
            )
        }

        service.mediaSinkService?.let { sink ->
            addField(listBuilder, "Available type", sink.availableType)
            addField(listBuilder, "Audio type", sink.audioType)
            addField(listBuilder, "Available while in call", sink.availableWhileInCall)
            addField(listBuilder, "Display id", sink.displayId)
            addField(listBuilder, "Display type", sink.displayType)

            sink.audioConfigs.forEachIndexed { index, config ->
                addField(
                    listBuilder,
                    "Audio config #${index + 1}",
                    listOfNotNull(
                        config.samplingRate?.let { "rate=$it" },
                        config.numberOfChannels?.let { "channels=$it" },
                        config.numberOfBits?.let { "bits=$it" }
                    ).joinToString(", ")
                )
            }

            sink.videoConfigs.forEachIndexed { index, config ->
                addField(
                    listBuilder,
                    "Video config #${index + 1}",
                    listOfNotNull(
                        config.codecResolution?.let { "resolution=$it" },
                        config.frameRate?.let { "fps=$it" },
                        config.videoCodecType?.let { "codec=$it" },
                        config.density?.let { "density=$it" },
                        config.realDensity?.let { "realDensity=$it" },
                        config.widthMargin?.let { "widthMargin=$it" },
                        config.heightMargin?.let { "heightMargin=$it" }
                    ).joinToString(", ")
                )
            }
        }

        service.mediaSourceService?.let { source ->
            addField(listBuilder, "Available type", source.availableType)
            addField(listBuilder, "Available while in call", source.availableWhileInCall)

            source.audioConfig?.let { config ->
                addField(
                    listBuilder,
                    "Audio config",
                    listOfNotNull(
                        config.samplingRate?.let { "rate=$it" },
                        config.numberOfChannels?.let { "channels=$it" },
                        config.numberOfBits?.let { "bits=$it" }
                    ).joinToString(", ")
                )
            }
        }

        service.inputSourceService?.let { input ->
            addField(listBuilder, "Display id", input.displayId)
            addField(listBuilder, "Keycodes", input.keycodesSupported.joinReadable(maxItems = 25))
            addField(listBuilder, "Feedback events", input.feedbackEventsSupported.joinReadable())
            addField(listBuilder, "Touchscreens", input.touchscreen.size)
            addField(listBuilder, "Touchpads", input.touchpad.size)
        }

        service.bluetoothService?.let { bt ->
            addField(listBuilder, "Car address", bt.carAddress)
            addField(listBuilder, "Pairing methods", bt.supportedPairingMethods.joinReadable())
        }

        service.radioService?.let { radio ->
            addField(listBuilder, "Radio count", radio.radioProperties.size)
            radio.radioProperties.forEachIndexed { index, prop ->
                addField(listBuilder, "Radio #${index + 1}", prop.type)
                addField(listBuilder, "Region #${index + 1}", prop.region)
                addField(listBuilder, "RDS #${index + 1}", prop.rds)
            }
        }

        service.navigationStatusService?.let { nav ->
            addField(listBuilder, "Navigation type", nav.type)
            addField(listBuilder, "Minimum interval", nav.minimumIntervalMs?.let { "$it ms" })
        }

        service.vendorExtensionService?.let { vec ->
            addField(listBuilder, "Service name", vec.serviceName)
            addField(listBuilder, "Package whitelist", vec.packageWhiteList.joinReadable())
            addField(listBuilder, "Data", vec.data?.let { "base64, ${it.length} chars" })
        }

        service.wifiProjectionService?.let { wifi ->
            addField(listBuilder, "Car Wi-Fi BSSID", wifi.carWifiBssid)
        }

        return ListTemplate.Builder()
            .setHeader(
                Header.Builder()
                    .setTitle("#$serviceIndex ${service.displayName()}")
                    .setStartHeaderAction(Action.BACK)
                    .build()
            )
            .setSingleList(listBuilder.build())
            .build()
    }

    private fun addField(
        listBuilder: ItemList.Builder,
        title: String,
        value: Any?
    ) {
        val text = value.toDisplayTextOrNull() ?: return

        listBuilder.addItem(
            Row.Builder()
                .setTitle(title)
                .addText(text)
                .build()
        )
    }
}