package com.github.deadknight.aaproxycompanion.ui.pbd

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.models.BtDeviceDto
import com.github.deadknight.aaproxycompanion.ui.shared.ComposableLifecycleHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PairedBluetoothDevicesViewModel : ViewModel() {
    private val _isLoading = MutableStateFlow(mutableStateOf(false))
    val isLoading = _isLoading.asStateFlow()

    private val _error = MutableStateFlow(mutableStateOf(false))
    val error = _error.asStateFlow()

    private val _devicesList = MutableStateFlow(mutableStateListOf<BtDeviceDto>())
    val devicesList = _devicesList.asStateFlow()

    private val _selectedDevice = MutableStateFlow(mutableStateOf<BtDeviceDto?>(null))
    val selectedDevice = _selectedDevice.asStateFlow()

    lateinit var navController: NavController

    @Composable
    fun Init(navController: NavController) {
        this.navController = navController

        ComposableLifecycleHandler { event ->
            if (event == Lifecycle.Event.ON_START) {
                getDevices()
            }
            else if (event == Lifecycle.Event.ON_STOP) {
            }
        }
    }

    fun clearState() {
        _error.value.value = false
        _isLoading.value.value = true
    }

    fun getDevices() {
        clearState()

        _devicesList.value.clear()
        if(WService.instance().hasConnection()) {
            viewModelScope.launch(Dispatchers.IO) {
                val result = WService.call {
                    WService.instance().webApi.getDevices()
                }
                when(result) {
                    is ServiceResult.Success -> {
                        _devicesList.value.addAll(result.value.devices)
                        _isLoading.value.value = false
                    }
                    else -> {
                        _isLoading.value.value = false
                    }
                }
            }
        }
        else {
            _isLoading.value.value = false
            _error.value.value = true
        }
    }

    fun removeDevice() {
        clearState()

        if(WService.instance().hasConnection()) {
            viewModelScope.launch(Dispatchers.IO) {
                val result = WService.call {
                    WService.instance().webApi.removeDevice(_selectedDevice.value.value?.mac.toString())
                }
                when(result) {
                    is ServiceResult.Success -> {
                        _selectedDevice.value.value = null
                        getDevices()
                    }
                    else -> {
                        _isLoading.value.value = false
                        error.value.value = true
                    }
                }
            }
        }
        else {
            _isLoading.value.value = false
            _error.value.value = true
        }
    }
}
