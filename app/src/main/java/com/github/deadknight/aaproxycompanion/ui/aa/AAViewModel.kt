package com.github.deadknight.aaproxycompanion.ui.aa

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.plugin.PluginJson
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.models.BatteryData
import com.github.deadknight.aaproxycompanion.ui.shared.ComposableLifecycleHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

class AAViewModel : ViewModel() {

    private val _progressVisible = MutableStateFlow(mutableStateOf(false))
    val progressVisible = _progressVisible.asStateFlow()

    private val _error = MutableStateFlow(mutableStateOf(""))
    val error = _error.asStateFlow()

    private val _successDialog = MutableStateFlow(mutableStateOf(false))
    val successDialog = _successDialog.asStateFlow()

    private val _lastBatteryData = MutableStateFlow(mutableStateOf<BatteryData?>(null))
    val lastBatteryData = _lastBatteryData.asStateFlow()

    private val _percentToSet = MutableStateFlow(mutableStateOf("" ))
    val percentToSet = _percentToSet.asStateFlow()

    @Composable
    fun Init(navController: NavController) {
        ComposableLifecycleHandler { event ->
            if (event == Lifecycle.Event.ON_START) {
                getLastBatteryData()
            }
            else if (event == Lifecycle.Event.ON_STOP) {
            }
        }
    }

    fun setBatteryData(context: Context) {
        if(WService.instance().hasConnection()) {
            _progressVisible.value.value = true
            viewModelScope.launch(Dispatchers.IO) {
                val result = WService.call {
                    WService.instance().webApi.postBatteryData(
                        PluginJson.encode(
                            BatteryData(
                                batteryLevelPercentage = _percentToSet.value.value.toFloatOrNull() ?: 0f
                            )
                        ).toRequestBody("application/json".toMediaType())
                    )
                }
                when (result) {
                    is ServiceResult.Success -> {
                        _percentToSet.value.value = ""
                        _progressVisible.value.value = false
                        getLastBatteryData()
                    }
                    else -> {
                        _progressVisible.value.value = false
                        _error.value.value = context.getString(R.string.error_downloading_hex)
                    }
                }
            }
        }
    }

    fun getLastBatteryData() {
        if(WService.instance().hasConnection()) {
            _progressVisible.value.value = true
            viewModelScope.launch(Dispatchers.IO) {
                val result = WService.call {
                    WService.instance().webApi.getLastBatteryData()
                }
                when (result) {
                    is ServiceResult.Success -> {
                        _progressVisible.value.value = false
                        _lastBatteryData.value.value = result.value
                    }
                    else -> {
                        _progressVisible.value.value = false
                        _lastBatteryData.value.value = BatteryData(
                            batteryLevelPercentage = -1f
                        )
                    }
                }
            }
        }
    }
}