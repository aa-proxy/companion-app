package com.github.deadknight.aaproxycompanion.ui.sdruiprofiles

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.RootScreenValues
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.models.SdrUiCurrentDto
import com.github.deadknight.aaproxycompanion.service.apis.models.SdrUiProfilesFileDto
import com.github.deadknight.aaproxycompanion.service.apis.models.SdrUiProfilesResponseDto
import com.github.deadknight.aaproxycompanion.service.apis.models.SdrUiVehicleProfileDto
import com.github.deadknight.aaproxycompanion.ui.shared.ComposableLifecycleHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SdrUiProfilesViewModel : ViewModel() {
    private val _isLoading = MutableStateFlow(mutableStateOf(false))
    val isLoading = _isLoading.asStateFlow()

    private val _error = MutableStateFlow(mutableStateOf<String?>(null))
    val error = _error.asStateFlow()

    private val _profiles = MutableStateFlow(mutableStateOf<SdrUiProfilesFileDto?>(null))
    val profiles = _profiles.asStateFlow()

    private val _current = MutableStateFlow(mutableStateOf<SdrUiCurrentDto?>(null))
    val current = _current.asStateFlow()

    private val _selectedVehicleId = MutableStateFlow(mutableStateOf<String?>(null))
    val selectedVehicleId = _selectedVehicleId.asStateFlow()

    lateinit var navController: NavController

    @Composable
    fun Init(navController: NavController) {
        this.navController = navController

        ComposableLifecycleHandler { event ->
            if (event == Lifecycle.Event.ON_START) {
                getSDRInfo()
            }
            else if (event == Lifecycle.Event.ON_STOP) {
                RootScreenValues.rootActions.value = null
            }
        }
    }

    fun clearState() {
        _error.value.value = null
        _isLoading.value.value = true
    }

    fun getSDRInfo() {
        clearState()
        viewModelScope.launch(Dispatchers.IO)
        {
            val result = WService.call {
                WService.instance().webApi.getSDRUiProfiles()
            }
            when(result) {
                is ServiceResult.Success -> {
                    _profiles.value.value = result.value.profiles
                    val resultCurrent = WService.call {
                        WService.instance().webApi.getSDRUiCurrent()
                    }
                    when(resultCurrent) {
                        is ServiceResult.Success -> {
                            _current.value.value = resultCurrent.value
                            _isLoading.value.value = false
                        }
                        else -> {
                            _isLoading.value.value = false
                            error.value.value = navController.context.getString(R.string.cannot_fetch_current_profile)
                        }
                    }
                }
                else -> {
                    _isLoading.value.value = false
                    error.value.value = navController.context.getString(R.string.cannot_fetch_sdr_profiles)
                }
            }
        }
    }

    fun updateProfile(updated: SdrUiVehicleProfileDto) {
        clearState()
        viewModelScope.launch(Dispatchers.IO)
        {
            val result = WService.call {
                WService.instance().webApi.putSDRUiProfile(updated.id, updated)
            }
            when(result) {
                is ServiceResult.Success -> {
                    _profiles.value.value = _profiles.value.value?.copy(
                        vehicles = _profiles.value.value?.vehicles.orEmpty().map {
                            if (it.id == updated.id) updated else it
                        },
                    )
                    _isLoading.value.value = false
                }
                else -> {
                    _isLoading.value.value = false
                    error.value.value = navController.context.getString(R.string.cannot_update_profile)
                }
            }
        }
    }

    fun deleteProfile() {
        clearState()
        viewModelScope.launch(Dispatchers.IO)
        {
            val result = WService.call {
                WService.instance().webApi.deleteSDRUiProfile(_selectedVehicleId.value.value.toString())
            }
            when(result) {
                is ServiceResult.Success -> {
                    _isLoading.value.value = false
                    getSDRInfo()
                }
                else -> {
                    _isLoading.value.value = false
                    error.value.value = navController.context.getString(R.string.cannot_delete_profile)
                }
            }
        }
    }
}