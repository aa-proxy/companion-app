package com.github.deadknight.aaproxycompanion.car.screens

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.car.data.LogsRepository

class LogsMenuScreen(
    carContext: CarContext,
    private val repository: LogsRepository
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val items = ItemList.Builder()

        items.addItem(
            Row.Builder()
                .setTitle("AA Proxy")
                .setOnClickListener {
                    screenManager.push(
                        LogsListScreen(
                            carContext,
                            repository,
                            LogsRepository.LogTab.AA_PROXY
                        )
                    )
                }
                .build()
        )

        items.addItem(
            Row.Builder()
                .setTitle("Messages")
                .setOnClickListener {
                    screenManager.push(
                        LogsListScreen(
                            carContext,
                            repository,
                            LogsRepository.LogTab.MESSAGES
                        )
                    )
                }
                .build()
        )

        return ListTemplate.Builder()
            .setSingleList(items.build())
            .setHeader(
                Header.Builder()
                    .setTitle(carContext.getString(R.string.aa_logs))
                    .setStartHeaderAction(Action.BACK)
                    .build()
            )
            .build()
    }
}