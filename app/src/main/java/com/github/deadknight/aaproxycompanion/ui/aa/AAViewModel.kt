package com.github.deadknight.aaproxycompanion.ui.aa

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.service.BatteryRuntimeTransport
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.models.BatteryData
import com.github.deadknight.aaproxycompanion.ui.shared.ComposableLifecycleHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import com.github.deadknight.aaproxycompanion.service.apis.models.BatteryRuntimeStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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

    val runtimeStatus = mutableStateOf<BatteryRuntimeStatus?>(null)
    val runtimeMessage = mutableStateOf("Live telemetry stopped")
    val runtimeRunning = mutableStateOf(false)
    val runtimeReadStartedMs = mutableStateOf(0L)
    private var runtimeJob: Job? = null

    fun startRuntime() {
        if (runtimeJob?.isActive == true) return
        runtimeStatus.value = null
        runtimeRunning.value = true
        runtimeJob = viewModelScope.launch {
            try {
                while (isActive) {
                    runtimeStatus.value = null
                    runtimeMessage.value = "Reading AA Proxy…"
                    if (!WService.instance().hasConnection()) {
                        runtimeStatus.value = null
                        runtimeMessage.value = "AA Proxy not connected"
                        break
                    }
                    runtimeReadStartedMs.value = SystemClock.elapsedRealtime()
                    val result = WService.call(errorHandled = true) { WService.instance().webApi.getBatteryRuntimeStatus() }
                    currentCoroutineContext().ensureActive()
                    val data = if (result is ServiceResult.Success) result.value else null
                    if (data == null) {
                        runtimeStatus.value = null
                        runtimeMessage.value = "Runtime status unavailable. Check AA Proxy version or connection."
                        break
                    }
                    runtimeStatus.value = data.takeIf { it.sessionActive }
                    runtimeMessage.value = if (data.sessionActive) "Live session · refresh every 5 s" else "No active AA session"
                    delay(5000)
                }
            } finally {
                if (isActive) runtimeRunning.value = false
            }
        }
    }

    fun stopRuntime() {
        runtimeJob?.cancel()
        runtimeJob = null
        runtimeStatus.value = null
        runtimeRunning.value = false
        runtimeMessage.value = "Live telemetry stopped"
    }

    @Composable
    fun Init(navController: NavController) {
        ComposableLifecycleHandler { event ->
            if (event == Lifecycle.Event.ON_START) {
                getLastBatteryData()
            }
            else if (event == Lifecycle.Event.ON_STOP || event == Lifecycle.Event.ON_DESTROY) {
                stopRuntime()
            }
        }
    }

    fun setBatteryData(context: Context) {
        val percent = _percentToSet.value.value.toFloatOrNull()
        if (percent == null || !percent.isFinite() || percent !in 0f..100f) {
            _error.value.value = "Enter a valid battery percentage (0–100)."
            return
        }
        if(WService.instance().hasConnection()) {
            _progressVisible.value.value = true
            viewModelScope.launch(Dispatchers.IO) {
                val result = BatteryRuntimeTransport.post(BatteryData(batteryLevelPercentage = percent))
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