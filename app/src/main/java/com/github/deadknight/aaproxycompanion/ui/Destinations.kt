package com.github.deadknight.aaproxycompanion.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.core.net.toUri
import androidx.navigation.NavController
import androidx.navigation.NavDeepLinkRequest
import androidx.navigation.NavDestination
import androidx.navigation.NavOptions
import androidx.navigation.NavOptionsBuilder
import androidx.navigation.Navigator
import androidx.navigation.navOptions
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.TabDestination
import com.github.deadknight.aaproxycompanion.ui.console.ConsoleTabDestination
import java.io.Serializable

interface Destination {
    val route: String
    var title: Int
    var subTitle: Int
}

object Destinations {
    object Main : Destination {
        enum class Parameters
        override val route = "main"
        override var title = R.string.app_name
        override var subTitle: Int = R.string.empty
    }


    object CameraOcr : Destination {
        enum class Parameters
        override val route = "ocr"
        override var title = R.string.camera_ocr
        override var subTitle: Int = R.string.empty
    }

    object Console : Destination {
        enum class Parameters
        override val route = "console"
        override var title = R.string.log_messages
        override var subTitle: Int = R.string.empty
    }

    object PluginSelector : Destination {
        enum class Parameters
        override val route = "pluginselector"
        override var title = R.string.plugin_selector
        override var subTitle: Int = R.string.empty
    }

    object PairedBluetoothDevices : Destination {
        enum class Parameters
        override val route = "pairedbluetoohdevices"
        override var title = R.string.paired_bluetooth_devices
        override var subTitle: Int = R.string.empty
    }

    object Version : Destination {
        enum class Parameters
        override val route = "version"
        override var title = R.string.version_info
        override var subTitle: Int = R.string.empty
    }

    object SDR : Destination {
        enum class Parameters
        override val route = "sdr"
        override var title = R.string.service_discovery_response
        override var subTitle: Int = R.string.empty
    }

    object SDRUIProfiles : Destination {
        enum class Parameters
        override val route = "sdruiprofiles"
        override var title = R.string.sdr_ui_profiles
        override var subTitle: Int = R.string.empty
    }

    object CrashReporter: Destination {
        enum class Parameters
        override val route = "crashreporter"
        override var title = R.string.crash_reporter
        override var subTitle: Int = R.string.empty
    }

    object WasmApps : Destination {
        override val route = "wasmapps"
        override var title = R.string.wasm_apps
        override var subTitle = R.string.empty
    }

    object WasmStore : Destination {
        override val route = "wasmstore"
        override var title = R.string.wasm_store
        override var subTitle = R.string.empty
    }

    object Overlay: Destination {
        override val route = "overlay"
        override var title = R.string.overlay_editor
        override var subTitle = R.string.empty
    }

    object DisplayInjection: Destination {
        enum class Parameters
        override val route = "displayinjection"
        override var title = R.string.display_injection
        override var subTitle: Int = R.string.empty
    }

    object Hdmi: Destination {
        enum class Parameters
        override val route = "hdmi"
        override var title = R.string.hdmi
        override var subTitle: Int = R.string.empty
    }

    object MediaTap: Destination {
        enum class Parameters {
            MEDIA_TAP
        }
        override val route = "mediatap"
        override var title = R.string.media_tap
        override var subTitle: Int = R.string.empty
    }

    object BluetoothDevices: Destination {
        enum class Parameters {
            MODE,
            CONFIG_KEY,
            TITLE,
            DESCRIPTION,
        }

        enum class Mode {
            AA_PROXY_RS_BT_MAC,
            CONFIG_ENTRY,
        }

        override val route = "bluetoothdevices"
        override var title = R.string.bluetooth_devices
        override var subTitle: Int = R.string.empty
    }

    private var _routeMap: MutableMap<String, Destination> = mutableMapOf()
    val routeMap: MutableMap<String, Destination>
        get() {
            if(_routeMap.isEmpty()) {
                _routeMap = mutableMapOf(
                    Main.route to Main,
                    Console.route to Console,
                    TabDestination.CONFIG.route to Main,
                    TabDestination.EV.route to Main,
                    //TabDestination.OCR.route to CameraOcr,
                    TabDestination.AA.route to Main,
                    TabDestination.SETTINGS.route to Main,
                    ConsoleTabDestination.AA_PROXY.route to Console,
                    ConsoleTabDestination.MESSAGES.route to Console,
                    PluginSelector.route to PluginSelector,
                    PairedBluetoothDevices.route to PairedBluetoothDevices,
                    Version.route to Version,
                    SDR.route to SDR,
                    SDRUIProfiles.route to SDRUIProfiles,
                    CrashReporter.route to CrashReporter,
                    DisplayInjection.route to DisplayInjection,
                    Hdmi.route to Hdmi,
                    Overlay.route to Overlay,
                    WasmStore.route to WasmStore,
                    WasmApps.route to WasmApps,
                    MediaTap.route to MediaTap,
                    BluetoothDevices.route to BluetoothDevices,
                )
            }
            return _routeMap
        }
}

inline fun <reified T : Serializable> Bundle.serializable(key: String): T? = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> getSerializable(key, T::class.java)
    else -> @Suppress("DEPRECATION") getSerializable(key) as? T
}

inline fun <reified T : Serializable> Intent.serializable(key: String): T? = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> getSerializableExtra(key, T::class.java)
    else -> @Suppress("DEPRECATION") getSerializableExtra(key) as? T
}

fun NavController.navigate(
    route: String,
    args: Bundle,
    builder: NavOptionsBuilder.() -> Unit)
{
    navigate(route, args, navOptions(builder))
}

@SuppressLint("RestrictedApi")
fun NavController.navigate(
    route: String,
    args: Bundle,
    navOptions: NavOptions? = null,
    navigatorExtras: Navigator.Extras? = null
) {
    val routeLink = NavDeepLinkRequest
        .Builder
        .fromUri(NavDestination.createRoute(route).toUri())
        .build()

    val deepLinkMatch = graph.matchDeepLink(routeLink)
    if (deepLinkMatch != null) {
        val destination = deepLinkMatch.destination
        val id = destination.id
        navigate(id, args, navOptions, navigatorExtras)
    } else {
        navigate(route, navOptions, navigatorExtras)
    }
}
