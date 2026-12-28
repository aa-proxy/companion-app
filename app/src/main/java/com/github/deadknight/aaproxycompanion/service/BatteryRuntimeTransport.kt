package com.github.deadknight.aaproxycompanion.service

import com.github.deadknight.aaproxycompanion.plugin.PluginJson
import com.github.deadknight.aaproxycompanion.service.apis.models.BatteryData
import com.github.deadknight.aaproxycompanion.service.apis.models.BatteryRuntime
import com.github.deadknight.aaproxycompanion.service.apis.models.batteryRuntimeFields
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/** Shared adapter for measured vehicle data. No polling, synthetic telemetry or retries of writes. */
object BatteryRuntimeTransport {
    fun payload(base: BatteryData, runtime: BatteryRuntime? = base.runtime, clearFields: Set<String> = emptySet()): String {
        val percent = base.batteryLevelPercentage
        require(if (percent != null) percent.isFinite() && percent in 0f..100f else (base.batteryLevelWh ?: -1L) >= 0L) { "A valid legacy battery level is required" }
        require(clearFields.all { it in batteryRuntimeFields }) { "Unknown runtime clear field" }
        if (runtime == null && clearFields.isEmpty()) return PluginJson.encode(base.copy(runtime = null))
        val body = JSONObject(PluginJson.encode(base.copy(runtime = null)))
        body.remove("runtime")
        if (runtime != null || clearFields.isNotEmpty()) {
            val extension = JSONObject()
            // Omit absent and non-finite observations; only explicit clears write JSON null.
            runtime?.observations()?.forEach { (key, value) ->
                if (value != null && (value !is Double || value.isFinite())) extension.put(key, value)
            }
            runtime?.sampleTimeMs?.let { extension.put("sampleTimeMs", it) }
            for (key in clearFields) extension.put(key, JSONObject.NULL)
            if (extension.length() > 0) body.put("runtime", extension)
        }
        return body.toString()
    }

    suspend fun post(base: BatteryData, runtime: BatteryRuntime? = base.runtime, clearFields: Set<String> = emptySet()): ServiceResult<Unit> {
        val json = payload(base, runtime, clearFields)
        return WService.call(errorHandled = true) {
            WService.instance().webApi.postBatteryData(json.toRequestBody("application/json".toMediaType()))
        }
    }

    /** True means queued on WS, not acknowledged. Never also POST this observation. */
    fun sendWebSocket(base: BatteryData, runtime: BatteryRuntime? = base.runtime, clearFields: Set<String> = emptySet()): Boolean {
        return WService.instance().wsApi.scriptEvent("battery", payload(base, runtime, clearFields))
    }
}
