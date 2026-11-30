package com.github.deadknight.aaproxycompanion.car.utils

import com.github.deadknight.aaproxycompanion.plugin.PluginJson
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.models.BatteryData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

object BatterySender {
    @Volatile
    var lastSentPercent: Int? = null
        private set

    fun sendBatteryPercent(percent: Int) {
        if(WService.instance().hasConnection()) {
            GlobalScope.launch(Dispatchers.IO) {
                val result = WService.call {
                    WService.instance().webApi.postBatteryData(
                        PluginJson.encode(
                            BatteryData(
                                batteryLevelPercentage = percent.toFloat()
                            )
                        ).toRequestBody("application/json".toMediaType())
                    )
                }
                when (result) {
                    is ServiceResult.Success -> {
                        lastSentPercent = percent
                    }
                    else -> {
                        lastSentPercent = -1
                    }
                }
            }
        }
    }
}