package com.github.deadknight.aaproxycompanion.car

import android.content.Intent
import androidx.car.app.Screen
import androidx.car.app.Session
import com.github.deadknight.aaproxycompanion.car.screens.MainMenuScreen

class AAProxyRSSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen {
        return MainMenuScreen(carContext)
    }
}