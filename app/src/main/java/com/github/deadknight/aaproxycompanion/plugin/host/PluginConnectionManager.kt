package com.github.deadknight.aaproxycompanion.plugin.host

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.util.Log
import com.github.deadknight.aaproxycompanion.plugin.PluginManifest
import com.github.deadknight.aaproxycompanion.plugin.aidl.IAAProxyPlugin
import com.github.deadknight.aaproxycompanion.service.SerializerMoshi
import com.github.deadknight.aaproxycompanion.ui.shared.fromJson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class PluginConnectionManager(
    private val context: Context
) {

    private var currentPackageName: String? = null
    private var currentServiceName: String? = null
    private var currentPlugin: IAAProxyPlugin? = null
    private var currentManifest: PluginManifest? = null
    private var currentConnection: ServiceConnection? = null

    private val _connectedPlugin = MutableStateFlow<IAAProxyPlugin?>(null)
    val connectedPlugin: StateFlow<IAAProxyPlugin?> = _connectedPlugin.asStateFlow()

    private val _connectedManifest = MutableStateFlow<PluginManifest?>(null)
    val connectedManifest: StateFlow<PluginManifest?> = _connectedManifest.asStateFlow()

    private val _connectedPackageName = MutableStateFlow<String?>(null)
    val connectedPackageName: StateFlow<String?> = _connectedPackageName.asStateFlow()

    private val _connectedServiceName = MutableStateFlow<String?>(null)
    val connectedServiceName: StateFlow<String?> = _connectedServiceName.asStateFlow()

    suspend fun connect(packageName: String, serviceName: String = ""): IAAProxyPlugin? {
        Log.d(
            "PLUGIN_CONN",
            "connect called package=$packageName service=$serviceName current=$currentPackageName/$currentServiceName alive=${isAlive(currentPlugin)}"
        )

        if (
            packageName == currentPackageName &&
            serviceName == currentServiceName &&
            isAlive(currentPlugin)
        ) {
            Log.d("PLUGIN_CONN", "already connected package=$packageName service=$serviceName")
            return currentPlugin
        }

        disconnect()

        return suspendCancellableCoroutine { cont ->
            val intent = Intent(ACTION_AAPROXY_PLUGIN).apply {
                if (serviceName.isNotBlank()) {
                    component = ComponentName(packageName, serviceName)
                } else {
                    `package` = packageName
                }
            }

            val connection = object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                    Log.d("PLUGIN_CONN", "onServiceConnected name=$name service=$service")

                    if (service == null) {
                        clearCurrent()
                        if (cont.isActive) cont.resume(null)
                        return
                    }

                    val plugin = IAAProxyPlugin.Stub.asInterface(service)

                    val manifest = runCatching {
                        val json = plugin.manifestJson
                        Log.d("PLUGIN_CONN", "manifestJson=$json")
                        SerializerMoshi.moshiKotlin.fromJson(
                            PluginManifest::class.java,
                            json
                        )
                    }.onFailure {
                        Log.e("PLUGIN_CONN", "manifest parse failed", it)
                    }.getOrNull()

                    if (manifest == null) {
                        clearCurrent()
                        runCatching { context.unbindService(this) }
                        if (cont.isActive) cont.resume(null)
                        return
                    }

                    currentPackageName = packageName
                    currentServiceName = serviceName.ifBlank { name?.className.orEmpty() }
                    currentPlugin = plugin
                    currentManifest = manifest
                    currentConnection = this

                    _connectedPackageName.value = currentPackageName
                    _connectedServiceName.value = currentServiceName
                    _connectedPlugin.value = plugin
                    _connectedManifest.value = manifest

                    Log.d(
                        "PLUGIN_CONN",
                        "connected package=$currentPackageName service=$currentServiceName manifest=$manifest"
                    )

                    if (cont.isActive) cont.resume(plugin)
                }

                override fun onServiceDisconnected(name: ComponentName?) {
                    Log.w("PLUGIN_CONN", "onServiceDisconnected name=$name")
                    clearCurrent()
                }

                override fun onBindingDied(name: ComponentName?) {
                    Log.w("PLUGIN_CONN", "onBindingDied name=$name")
                    clearCurrent()
                }

                override fun onNullBinding(name: ComponentName?) {
                    Log.w("PLUGIN_CONN", "onNullBinding name=$name")
                    clearCurrent()
                    if (cont.isActive) cont.resume(null)
                }
            }

            currentConnection = connection

            val bound = runCatching {
                context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
            }.onFailure {
                Log.e(
                    "PLUGIN_CONN",
                    "bindService failed package=$packageName service=$serviceName",
                    it
                )
            }.getOrDefault(false)

            Log.d(
                "PLUGIN_CONN",
                "bindService result=$bound package=$packageName service=$serviceName action=$ACTION_AAPROXY_PLUGIN"
            )

            if (!bound) {
                clearCurrent()
                if (cont.isActive) cont.resume(null)
                return@suspendCancellableCoroutine
            }

            cont.invokeOnCancellation {
                runCatching { context.unbindService(connection) }
                if (currentConnection === connection) {
                    clearCurrent()
                }
            }
        }
    }

    fun getConnectedPlugin(): IAAProxyPlugin? {
        return if (isAlive(currentPlugin)) currentPlugin else null
    }

    fun getConnectedPackageName(): String? {
        return if (isAlive(currentPlugin)) currentPackageName else null
    }

    fun getConnectedServiceName(): String? {
        return if (isAlive(currentPlugin)) currentServiceName else null
    }

    fun getConnectedManifest(): PluginManifest? {
        return if (isAlive(currentPlugin)) currentManifest else null
    }

    fun disconnect() {
        val connection = currentConnection
        if (connection != null) {
            runCatching { context.unbindService(connection) }
        }
        clearCurrent()
    }

    suspend fun ensureConnected(packageName: String, serviceName: String = ""): IAAProxyPlugin? {
        return connect(packageName, serviceName)
    }

    private fun isAlive(plugin: IAAProxyPlugin?): Boolean {
        if (plugin == null) return false
        return try {
            plugin.asBinder().isBinderAlive
        } catch (_: Throwable) {
            false
        }
    }

    private fun clearCurrent() {
        currentPackageName = null
        currentServiceName = null
        currentPlugin = null
        currentConnection = null
        currentManifest = null

        _connectedPackageName.value = null
        _connectedServiceName.value = null
        _connectedPlugin.value = null
        _connectedManifest.value = null
    }

    companion object {
        const val ACTION_AAPROXY_PLUGIN =
            "com.github.deadknight.aaproxycompanion.PLUGIN_AA"
    }
}
