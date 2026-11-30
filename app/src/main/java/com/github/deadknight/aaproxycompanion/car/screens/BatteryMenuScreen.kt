package com.github.deadknight.aaproxycompanion.car.screens

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.CarIcon
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.core.graphics.drawable.IconCompat
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.car.utils.BatterySender
import com.github.deadknight.aaproxycompanion.car.utils.BatteryCarIconFactory

class BatteryMenuScreen(
    carContext: CarContext
) : Screen(carContext) {

    private var selectedCoarse: Int? = null
    private var statusText: String? = null

    override fun onGetTemplate(): androidx.car.app.model.Template {
        val listBuilder = ItemList.Builder()

        if (selectedCoarse == null) {
            addCoarseGrid(listBuilder)
        } else {
            addFineGrid(listBuilder, selectedCoarse!!)
        }

        val title = buildTitle()

        return GridTemplate.Builder()
            .setSingleList(listBuilder.build())
            .setHeader(
                Header.Builder()
                    .setTitle(title)
                    .setStartHeaderAction(Action.BACK)
                    .build()
            )
            .build()
    }

    private fun buildTitle(): String {
        val last = BatterySender.lastSentPercent
        return when {
            statusText != null && last != null -> carContext.getString(R.string.aa_battery_x_last_x, statusText, last)
            statusText != null -> carContext.getString(R.string.aa_battery_x, statusText)
            last != null -> carContext.getString(R.string.aa_battery_last_x)
            else -> carContext.getString(R.string.aa_battery)
        }
    }

    private fun addCoarseGrid(
        listBuilder: ItemList.Builder
    ) {
        for (value in 0..100 step 10) {
            val icon = BatteryCarIconFactory.create(carContext, value)
            listBuilder.addItem(
                GridItem.Builder()
                    .setTitle("$value%")
                    .setText(carContext.getString(R.string.aa_choose_range))
                    .setImage(icon, GridItem.IMAGE_TYPE_ICON)
                    .setOnClickListener {
                        selectedCoarse = value
                        statusText = carContext.getString(R.string.aa_fine_select_around_x, value)
                        invalidate()
                    }
                    .build()
            )
        }
    }

    private fun addFineGrid(
        listBuilder: ItemList.Builder,
        coarse: Int
    ) {
        val min = maxOf(0, coarse - 5)
        val max = minOf(100, coarse + 5)

        val batteryIcon = CarIcon.Builder(
            IconCompat.createWithResource(carContext, R.drawable.ic_back)
        ).build()

        listBuilder.addItem(
            GridItem.Builder()
                .setTitle(carContext.getString(R.string.aa_back))
                .setText(carContext.getString(R.string.aa_coarse_values))
                .setImage(batteryIcon, GridItem.IMAGE_TYPE_ICON)
                .setOnClickListener {
                    selectedCoarse = null
                    statusText = null
                    invalidate()
                }
                .build()
        )

        for (value in min..max) {
            val icon = BatteryCarIconFactory.create(carContext, value)
            listBuilder.addItem(
                GridItem.Builder()
                    .setTitle("$value%")
                    .setText(carContext.getString(R.string.aa_send_now))
                    .setImage(icon, GridItem.IMAGE_TYPE_ICON)
                    .setOnClickListener {
                        BatterySender.sendBatteryPercent(value)
                        selectedCoarse = null
                        statusText = carContext.getString(R.string.sent_x, value)
                        invalidate()
                    }
                    .build()
            )
        }
    }
}