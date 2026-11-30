package com.github.deadknight.aaproxycompanion.car

import android.content.Intent
import android.os.Bundle
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import com.github.deadknight.aaproxycompanion.car.screens.NavigationSurfaceScreen

class NavigationSession : Session(), SavedStateRegistryOwner {

    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    init {
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(Bundle())
    }

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    override fun onCreateScreen(intent: Intent): Screen {
        return NavigationSurfaceScreen(carContext, this)
    }
}