package com.github.deadknight.aaproxycompanion.ui.mediatap

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.models.MediaTapEndpoint
import com.github.deadknight.aaproxycompanion.ui.Destinations
import com.github.deadknight.aaproxycompanion.ui.serializable
import com.github.deadknight.aaproxycompanion.ui.shared.ComposableLifecycleHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface MediaTapPlayerUiState {
    data object Idle : MediaTapPlayerUiState
    data class Starting(val message: String) : MediaTapPlayerUiState
    data class Ready(val streamUrl: String) : MediaTapPlayerUiState
    data class Error(val message: String) : MediaTapPlayerUiState
}

class MediaTapPlayerViewModel : ViewModel() {
    private val _state = MutableStateFlow<MediaTapPlayerUiState>(MediaTapPlayerUiState.Idle)
    val state: StateFlow<MediaTapPlayerUiState> = _state.asStateFlow()

    var endpoint: MediaTapEndpoint? = null

    private var bridge: MediaTapHttpBridge? = null
    private var activeEndpointId: String? = null

    @Composable
    fun Init(navController: NavController) {
        ComposableLifecycleHandler { event ->
            if (event == Lifecycle.Event.ON_START) {
                val arguments = navController.currentBackStackEntry?.arguments
                endpoint = arguments?.getParcelable(Destinations.MediaTap.Parameters.MEDIA_TAP.name)
                endpoint?.let {
                    start(navController.context, it)
                }
            }
            else if (event == Lifecycle.Event.ON_STOP) {
            }
        }
    }

    fun start(context: Context, endpoint: MediaTapEndpoint) {
        if (activeEndpointId == endpoint.endpointId && _state.value is MediaTapPlayerUiState.Ready) {
            return
        }

        stop()
        activeEndpointId = endpoint.endpointId

        viewModelScope.launch {
            _state.value = MediaTapPlayerUiState.Starting("Preparing local media bridge…")

            val newBridge = MediaTapHttpBridge(
                endpoint = endpoint,
                scope = viewModelScope
            )

            try {
                val streamUrl = newBridge.start()
                bridge = newBridge

                _state.value = MediaTapPlayerUiState.Starting("Opening media tap on aa-proxy-rs…")

                val result = WService.call(errorHandled = true) {
                    WService.instance().webApi.openMediaTap(endpoint.endpointId)
                }

                when (result) {
                    is ServiceResult.Success -> {
                        _state.value = MediaTapPlayerUiState.Ready(streamUrl)
                    }

                    is ServiceResult.NetworkError -> {
                        newBridge.stop()
                        bridge = null
                        _state.value = MediaTapPlayerUiState.Error("Network error while opening media tap")
                    }

                    is ServiceResult.GenericError -> {
                        newBridge.stop()
                        bridge = null
                        _state.value = MediaTapPlayerUiState.Error(result.toString())
                    }
                }
            } catch (t: Throwable) {
                withContext(Dispatchers.IO) {
                    newBridge.stop()
                }
                bridge = null
                _state.value = MediaTapPlayerUiState.Error(t.message ?: t.toString())
            }
        }
    }

    fun stop() {
        activeEndpointId = null
        bridge?.stop()
        bridge = null
        _state.value = MediaTapPlayerUiState.Idle
    }

    override fun onCleared() {
        stop()
        super.onCleared()
    }
}
