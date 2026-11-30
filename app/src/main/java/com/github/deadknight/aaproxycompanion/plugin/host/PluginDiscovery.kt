package com.github.deadknight.aaproxycompanion.plugin.host

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

data class DiscoveredPlugin(
    val packageName: String,
    val serviceName: String,
    val label: String,
    val action: String
)

class PluginDiscovery(
    private val context: Context
) {

    fun discover(
        action: String = PluginConnectionManager.ACTION_AAPROXY_PLUGIN
    ): List<DiscoveredPlugin> {
        val pm = context.packageManager
        val intent = Intent(action)

        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentServices(
                intent,
                PackageManager.ResolveInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentServices(intent, 0)
        }

        return resolveInfos.mapNotNull { resolveInfo ->
            val serviceInfo = resolveInfo.serviceInfo ?: return@mapNotNull null
            val label = try {
                resolveInfo.loadLabel(pm)?.toString().orEmpty()
            } catch (_: Throwable) {
                ""
            }.ifBlank {
                serviceInfo.packageName
            }

            DiscoveredPlugin(
                packageName = serviceInfo.packageName,
                serviceName = serviceInfo.name,
                label = label,
                action = action
            )
        }.distinctBy { it.packageName to it.serviceName }
    }
}