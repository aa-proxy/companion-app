package com.github.deadknight.aaproxycompanion.car

import androidx.car.app.CarAppService
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator
import com.facebook.flipper.plugins.network.FlipperOkhttpInterceptor
import com.github.deadknight.aaproxycompanion.AAProxyCompanionApplication
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.registerWifiReceiverOnce
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.ui.shared.VEM_URL
import com.github.deadknight.aaproxycompanion.ui.shared.WEB_URL
import kotlinx.coroutines.launch

abstract class BasePluginCarAppService(
    private val slot: PluginSlot
) : CarAppService() {
    override fun createHostValidator(): HostValidator {
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
    }

    override fun onCreateSession(): Session {
        registerWifiReceiverOnce(applicationContext)
        val app = applicationContext as AAProxyCompanionApplication
        val appScope = app.applicationScope
        val debug = resources.getBoolean(R.bool.debug)
        val flipperInterceptor = FlipperOkhttpInterceptor(AAProxyCompanionApplication.networkFlipperPlugin)

        appScope.launch {
            WService.init(
                context = applicationContext,
                coroutineScope = appScope,
                urls = VEM_URL,
                deviceUrl = WEB_URL,
                debug = debug,
                interceptor = flipperInterceptor,
                force = false,
                probePath = "health.php"
            )
        }

        return PluginSession(slot)
    }
}

class PluginNavigation1CarAppService : BasePluginCarAppService(PluginSlot.NAVIGATION_1)

class PluginNavigation2CarAppService : BasePluginCarAppService(PluginSlot.NAVIGATION_2)

class PluginNavigation3CarAppService : BasePluginCarAppService(PluginSlot.NAVIGATION_3)

class PluginNavigation4CarAppService : BasePluginCarAppService(PluginSlot.NAVIGATION_4)

/*class PluginWeather1CarAppService : BasePluginCarAppService(PluginSlot.WEATHER_1)

class PluginWeather2CarAppService : BasePluginCarAppService(PluginSlot.WEATHER_2)*/

// Kept for source compatibility with older references. This class is no longer declared
// as an Android Auto service in the manifest; plugin slots above are used instead.
class PluginCarAppService : BasePluginCarAppService(PluginSlot.NAVIGATION_1)
