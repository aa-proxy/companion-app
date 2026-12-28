package com.github.deadknight.aaproxycompanion.car.utils

import com.github.deadknight.aaproxycompanion.service.BatteryRuntimeTransport
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.models.BatteryData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch

object BatterySender {
    @Volatile
    var lastSentPercent: Int? = null
        private set

    fun sendBatteryPercent(percent: Int) {
        if (percent !in 0..100) return
        if(WService.instance().hasConnection()) {
            GlobalScope.launch(Dispatchers.IO) {
                val result = BatteryRuntimeTransport.post(BatteryData(batteryLevelPercentage = percent.toFloat()))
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