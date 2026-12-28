package com.github.deadknight.aaproxycompanion.ui.aa

import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.models.HdmiSettings
import com.github.deadknight.aaproxycompanion.ui.shared.ComposableLifecycleHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class HdmiViewModel : ViewModel() {
    private val _settings = MutableStateFlow<HdmiSettings?>(null)
    val settings = _settings.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading = _loading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    private val _saved = MutableStateFlow(false)
    val saved = _saved.asStateFlow()

    @Composable
    fun Init(navController: NavController) {
        ComposableLifecycleHandler { event ->
            if (event == Lifecycle.Event.ON_START) {
                load()
            }
        }
    }

    fun load() {
        if (_loading.value) return
        if (!WService.instance().hasConnection()) {
            _error.value = "No connection; cannot read HDMI settings."
            return
        }

        _loading.value = true
        _error.value = null
        _saved.value = false
        viewModelScope.launch(Dispatchers.IO) {
            when (val result = WService.call { WService.instance().webApi.getHdmiSettings() }) {
                is ServiceResult.Success -> _settings.value = result.value
                else -> _error.value = result.toString()
            }
            _loading.value = false
        }
    }

    fun save(settings: HdmiSettings) {
        if (_loading.value) return
        if (!WService.instance().hasConnection()) {
            _error.value = "No connection; cannot save HDMI settings."
            return
        }

        _loading.value = true
        _error.value = null
        _saved.value = false
        viewModelScope.launch(Dispatchers.IO) {
            when (val result = WService.call { WService.instance().webApi.putHdmiSettings(settings) }) {
                is ServiceResult.Success -> {
                    _settings.value = result.value ?: settings
                    _saved.value = true
                }
                else -> _error.value = result.toString()
            }
            _loading.value = false
        }
    }

    fun clearError() {
        _error.value = null
    }
}
