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

class NavigationCarAppService : CarAppService() {
    override fun createHostValidator(): HostValidator {
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
    }

    override fun onCreateSession(): Session  {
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

        return NavigationSession()
    }
}