package com.github.deadknight.aaproxycompanion.car.screens

import android.content.Context
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.CarIcon
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.lifecycleScope
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.car.data.LogsRepository
import com.github.deadknight.aaproxycompanion.car.data.SpeedRepository
import com.github.deadknight.aaproxycompanion.car.data.TripAverageSpeedStore
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.sharedPrefName

class MainMenuScreen(
    carContext: CarContext
) : Screen(carContext) {

    override fun onGetTemplate(): androidx.car.app.model.Template {
        val listBuilder = ItemList.Builder()

        val batteryIcon = CarIcon.Builder(
            IconCompat.createWithResource(carContext, R.drawable.ic_battery)
        ).build()

        listBuilder.addItem(
            GridItem.Builder()
                .setTitle(carContext.getString(R.string.aa_battery))
                .setImage(batteryIcon, GridItem.IMAGE_TYPE_ICON)
                .setOnClickListener {
                    screenManager.push(BatteryMenuScreen(carContext))
                }
                .build()
        )

        // Optional future items
        val placeholderIcon = CarIcon.Builder(
            IconCompat.createWithResource(carContext, R.drawable.ic_placeholder)
        ).build()

        val sdrIcon = CarIcon.Builder(
            IconCompat.createWithResource(carContext, R.drawable.ic_sdr)
        ).build()

        listBuilder.addItem(
            GridItem.Builder()
                .setTitle(carContext.getString(R.string.sdr_info))
                .setImage(sdrIcon, GridItem.IMAGE_TYPE_ICON)
                .setOnClickListener {
                    screenManager.push(SdrInfoScreen(carContext))
                }
                .build()
        )

        listBuilder.addItem(
            GridItem.Builder()
                .setTitle(carContext.getString(R.string.aa_logs))
                .setImage(placeholderIcon, GridItem.IMAGE_TYPE_ICON)
                .setOnClickListener {
                    screenManager.push(LogsMenuScreen(carContext, LogsRepository(
                        lifecycleScope, {
                            when (val result = WService.call { WService.instance().webApi.downloadMessages() }) {
                                is ServiceResult.Success -> {
                                    result.value
                                }
                                else -> {
                                    null
                                }
                            }
                        }
                    )))
                }
                .build()
        )

        val speedIcon = CarIcon.Builder(
            IconCompat.createWithResource(carContext, R.drawable.ic_speed)
        ).build()

        listBuilder.addItem(
            GridItem.Builder()
                .setTitle(carContext.getString(R.string.aa_mitm_trip_info))
                .setImage(speedIcon, GridItem.IMAGE_TYPE_ICON)
                .setOnClickListener {
                    screenManager.push(
                        TripScreen(
                            carContext
                        )
                    )
                }
                .build()
        )

        listBuilder.addItem(
            GridItem.Builder()
                .setTitle(carContext.getString(R.string.aa_trip_info))
                .setImage(speedIcon, GridItem.IMAGE_TYPE_ICON)
                .setOnClickListener {
                    screenManager.push(
                        SpeedScreen(
                            carContext,
                            SpeedRepository(
                                carContext,
                                TripAverageSpeedStore(
                                    carContext.getSharedPreferences(sharedPrefName, Context.MODE_PRIVATE)
                                )
                            )
                        )
                    )
                }
                .build()
        )

        return GridTemplate.Builder()
            .setSingleList(listBuilder.build())
            .setHeader(
                Header.Builder()
                    .setTitle(carContext.getString(R.string.aa_main_menu))
                    .setStartHeaderAction(Action.APP_ICON)
                    .build()
            )
            .build()
    }
}