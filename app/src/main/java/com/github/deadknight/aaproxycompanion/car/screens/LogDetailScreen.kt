package com.github.deadknight.aaproxycompanion.car.screens

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.LongMessageTemplate
import androidx.car.app.model.Template

class LogDetailScreen(
    carContext: CarContext,
    private val title: String,
    private val body: String
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        return LongMessageTemplate.Builder(body)
            .setTitle(title)
            .setHeaderAction(Action.BACK)
            .build()
    }
}