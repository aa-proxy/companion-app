package com.github.deadknight.aaproxycompanion.car.utils

import androidx.car.app.CarContext
import androidx.car.app.model.CarIcon
import androidx.core.graphics.drawable.IconCompat

object BatteryCarIconFactory {

    fun create(carContext: CarContext, percent: Int): CarIcon {
        val resId = BatteryIconResolver.getBatteryDrawableRes(carContext, percent)
        return CarIcon.Builder(
            IconCompat.createWithResource(carContext, resId)
        ).build()
    }
}