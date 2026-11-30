package com.github.deadknight.aaproxycompanion.car.utils

import android.content.Context
import android.util.SparseIntArray
import androidx.annotation.DrawableRes

object BatteryIconResolver {

    private val cache = SparseIntArray()

    @DrawableRes
    fun getBatteryDrawableRes(context: Context, percent: Int): Int {
        val clamped = percent.coerceIn(0, 100)

        val cached = cache.get(clamped, -1)
        if (cached != -1) return cached

        val resName = "ic_num_%03d".format(clamped)
        val resId = context.resources.getIdentifier(
            resName,
            "drawable",
            context.packageName
        )

        require(resId != 0) {
            "Battery drawable not found for percent=$clamped, expected name=$resName"
        }

        cache.put(clamped, resId)
        return resId
    }
}