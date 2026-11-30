package com.github.deadknight.aaproxycompanion

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.view.View
import androidx.core.content.ContextCompat
import com.facebook.flipper.android.AndroidFlipperClient
import com.facebook.flipper.android.utils.FlipperUtils
import com.facebook.flipper.core.FlipperClient
import com.facebook.flipper.plugins.network.NetworkFlipperPlugin
import com.facebook.soloader.SoLoader
import com.github.deadknight.aaproxycompanion.car.PluginSlotManager
import com.github.deadknight.aaproxycompanion.service.INTENT_CONFIG_CONNECTED
import com.github.deadknight.aaproxycompanion.service.INTENT_WIFI_CONNECTED
import com.github.deadknight.aaproxycompanion.service.OcrTunnelService
import com.github.deadknight.aaproxycompanion.ui.shared.checkC
import com.github.deadknight.aaproxycompanion.ui.shared.setTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.SupervisorJob
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicBoolean

private var lastWifiConnectedHandledAt = 0L
val wifiConnectedReceiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val now = System.currentTimeMillis()

        if (now - lastWifiConnectedHandledAt < 5_000L) {
            return
        }

        lastWifiConnectedHandledAt = now

        checkC(GlobalScope, context)
        setTime(GlobalScope, context)
        context.applicationContext.sendBroadcast(Intent(INTENT_CONFIG_CONNECTED))
    }
}

private val receiverRegistered = AtomicBoolean(false)

fun registerWifiReceiverOnce(context: Context) {
    if (!receiverRegistered.compareAndSet(false, true)) {
        return
    }

    ContextCompat.registerReceiver(
        context.applicationContext,
        wifiConnectedReceiver,
        IntentFilter(INTENT_WIFI_CONNECTED),
        ContextCompat.RECEIVER_EXPORTED
    )
}

class AAProxyCompanionApplication : Application() {
    private var client: FlipperClient? = null

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        var networkFlipperPlugin: NetworkFlipperPlugin? = null

        @Volatile
        lateinit var appContext: Context

        @Volatile
        private var anchorViewRef: WeakReference<View>? = null

        fun getComposeAnchorView(): View? = anchorViewRef?.get()

        private const val TAG = "AAProxyAppLifecycle"
    }

    override fun onCreate() {
        appContext = applicationContext
        networkFlipperPlugin = NetworkFlipperPlugin()
        val isDebug = resources.getBoolean(R.bool.debug)
        if (isDebug) {
            if (FlipperUtils.shouldEnableFlipper(this)) {
                SoLoader.init(this, false)
                client = AndroidFlipperClient.getInstance(this)
                client?.addPlugin(networkFlipperPlugin)
                client?.start()
            }
        }

        PluginSlotManager.syncAllSlots(applicationContext)

        super.onCreate()
        OcrTunnelService.start(this)
    }
}
