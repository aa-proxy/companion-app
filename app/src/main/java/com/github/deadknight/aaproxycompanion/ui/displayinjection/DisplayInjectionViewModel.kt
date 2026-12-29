package com.github.deadknight.aaproxycompanion.ui.displayinjection

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.service.apis.models.DISPLAY_TYPE_AUXILIARY
import com.github.deadknight.aaproxycompanion.service.apis.models.DISPLAY_TYPE_CLUSTER
import com.github.deadknight.aaproxycompanion.service.apis.models.DisplayInjectionResponse
import com.github.deadknight.aaproxycompanion.service.apis.models.DisplayInjectionSettingsUpdate
import com.github.deadknight.aaproxycompanion.service.apis.models.DrmOutputProfile
import com.github.deadknight.aaproxycompanion.service.apis.models.InjectDisplayProfile
import com.github.deadknight.aaproxycompanion.service.apis.models.KEYCODE_NAVIGATION
import com.github.deadknight.aaproxycompanion.service.apis.models.isAuxiliary
import com.github.deadknight.aaproxycompanion.service.apis.models.isCluster
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.models.MediaTapEndpoint
import com.github.deadknight.aaproxycompanion.ui.shared.ComposableLifecycleHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DisplayInjectionViewModel : ViewModel() {
    private val _enabled = MutableStateFlow(mutableStateOf(false))
    val enabled = _enabled.asStateFlow()

    private val _cluster = MutableStateFlow(mutableStateOf<InjectDisplayProfile?>(null))
    val cluster = _cluster.asStateFlow()

    private val _auxiliaryDisplays = MutableStateFlow(mutableStateListOf<InjectDisplayProfile>())
    val auxiliaryDisplays = _auxiliaryDisplays.asStateFlow()

    private val _outputs = MutableStateFlow(mutableStateListOf<DrmOutputProfile>())
    val outputs = _outputs.asStateFlow()

    private val _isLoading = MutableStateFlow(mutableStateOf(false))
    val isLoading = _isLoading.asStateFlow()

    private val _error = MutableStateFlow(mutableStateOf(false))
    val error = _error.asStateFlow()

    private val _mediaMap = MutableStateFlow<Map<String?, MediaTapEndpoint>>(mutableStateMapOf())
    val mediaMap = _mediaMap.asStateFlow()

    lateinit var navController: NavController

    @Composable
    fun Init(navController: NavController) {
        this.navController = navController

        ComposableLifecycleHandler { event ->
            if (event == Lifecycle.Event.ON_START) {
                getDisplayInjection()
            }
            else if (event == Lifecycle.Event.ON_STOP) {
            }
        }
    }

    fun clearState() {
        _error.value.value = false
        _isLoading.value.value = true
    }

    fun getDisplayInjection() {
        clearState()
        viewModelScope.launch(Dispatchers.IO) {
            val result = WService.call {
                WService.instance().webApi.getDisplayInjection()
            }
            when(result) {
                is ServiceResult.Success -> {
                    val resultMediaTaps = WService.call {
                        WService.instance().webApi.getMediaTaps()
                    }
                    when(resultMediaTaps) {
                        is ServiceResult.Success -> {
                            if(resultMediaTaps.value.available) {
                                _mediaMap.value = resultMediaTaps.value.endpoints.associateBy {
                                    it.injectDisplayId
                                }
                            }
                        }
                        else -> {

                        }
                    }
                    updateDisplayInjectionResponse(result)
                }
                else -> {
                    _isLoading.value.value = false
                    _error.value.value = true
                }
            }
        }
    }

    private fun updateDisplayInjectionResponse(result: ServiceResult.Success<DisplayInjectionResponse>) {
        viewModelScope.launch(Dispatchers.Main) {
            _isLoading.value.value = false
            _enabled.value.value = result.value.enabled
            val clsList = result.value.displays.filter {
                it.isCluster
            }
            if (clsList.isNotEmpty())
                _cluster.value.value = clsList[0]

            val auxList = result.value.displays.filter {
                it.isAuxiliary
            }
            _auxiliaryDisplays.value.clear()
            _auxiliaryDisplays.value.addAll(auxList)
            _outputs.value.clear()
            _outputs.value.addAll(result.value.outputs)
        }
    }

    fun setEnabled(enabled: Boolean) {
        clearState()
        viewModelScope.launch(Dispatchers.IO) {
            val result = WService.call {
                WService.instance().webApi.updateDisplayInjectionSettings(
                    DisplayInjectionSettingsUpdate(enabled = enabled)
                )
            }
            when(result) {
                is ServiceResult.Success -> {
                    updateDisplayInjectionResponse(result)
                }
                else -> {
                    _isLoading.value.value = false
                    _error.value.value = true
                }
            }
        }
    }

    fun save(profile: InjectDisplayProfile) {
        clearState()
        viewModelScope.launch(Dispatchers.IO) {
            val result = WService.call {
                val normalized = profile.normalizedForBackend()
                if (normalized.id.isBlank()) {
                    WService.instance().webApi.addDisplay(normalized)
                } else {
                    WService.instance().webApi.updateDisplay(normalized.id, normalized)
                }
            }
            when(result) {
                is ServiceResult.Success -> {
                    updateDisplayInjectionResponse(result)
                }
                else -> {
                    _isLoading.value.value = false
                    _error.value.value = true
                }
            }
        }
    }

    fun delete(id: String) {
        clearState()
        viewModelScope.launch(Dispatchers.IO) {
            val result = WService.call {
                WService.instance().webApi.deleteDisplay(id)
            }
            when(result) {
                is ServiceResult.Success -> {
                    updateDisplayInjectionResponse(result)
                }
                else -> {
                    _isLoading.value.value = false
                    _error.value.value = true
                }
            }
        }
    }

    fun saveOutput(output: DrmOutputProfile) {
        val next = _outputs.value.toMutableList()
        val index = next.indexOfFirst { it.id == output.id }
        if (index >= 0) {
            next[index] = output
        } else {
            next += output
        }
        saveOutputs(next)
    }

    fun deleteOutput(id: String) {
        saveOutputs(_outputs.value.filterNot { it.id == id })
    }

    private fun saveOutputs(outputs: List<DrmOutputProfile>) {
        clearState()
        viewModelScope.launch(Dispatchers.IO) {
            val result = WService.call {
                WService.instance().webApi.updateDisplayInjectionSettings(
                    DisplayInjectionSettingsUpdate(outputs = outputs)
                )
            }
            when(result) {
                is ServiceResult.Success -> updateDisplayInjectionResponse(result)
                else -> {
                    _isLoading.value.value = false
                    _error.value.value = true
                }
            }
        }
    }
}

private fun InjectDisplayProfile.normalizedForBackend(): InjectDisplayProfile {
    return when (displayType) {
        DISPLAY_TYPE_CLUSTER -> copy(
            initialContentKeycode = null,
        )

        DISPLAY_TYPE_AUXILIARY -> copy(
            inputSource = true,
            initialContentKeycode = initialContentKeycode ?: KEYCODE_NAVIGATION,
        )

        else -> this
    }
}
