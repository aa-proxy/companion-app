package com.github.deadknight.aaproxycompanion.ui.sdr

import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.RootScreenValues
import com.github.deadknight.aaproxycompanion.service.SerializerMoshi
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.models.ServiceDiscoveryResponseDto
import com.github.deadknight.aaproxycompanion.ui.shared.ComposableLifecycleHandler
import com.github.deadknight.aaproxycompanion.ui.shared.toJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SdrViewModel : ViewModel() {
    private val _isLoading = MutableStateFlow(mutableStateOf(false))
    val isLoading = _isLoading.asStateFlow()

    private val _error = MutableStateFlow(mutableStateOf(false))
    val error = _error.asStateFlow()

    private val _sdr = MutableStateFlow(mutableStateOf<ServiceDiscoveryResponseDto?>(null))
    val sdr = _sdr.asStateFlow()

    lateinit var navController: NavController

    @Composable
    fun Init(navController: NavController) {
        this.navController = navController

        ComposableLifecycleHandler { event ->
            if (event == Lifecycle.Event.ON_START) {
                RootScreenValues.rootActions.value = {
                    IconButton(onClick = {
                        _sdr.value.value?.let {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "SDR")
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    SerializerMoshi.moshiKotlin.toJson(
                                        ServiceDiscoveryResponseDto::class.java,
                                        it
                                    )
                                )
                            }

                            val chooser = Intent.createChooser(sendIntent, "SDR")

                            if (navController.context !is android.app.Activity) {
                                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }

                            navController.context.startActivity(chooser)
                        }
                    }) {
                        Icon(Icons.Default.Share, null)
                    }
                }
                getSDRInfo()
            }
            else if (event == Lifecycle.Event.ON_STOP) {
                RootScreenValues.rootActions.value = null
            }
        }
    }

    fun clearState() {
        _error.value.value = false
        _isLoading.value.value = true
    }

    fun getSDRInfo() {
        clearState()
        viewModelScope.launch(Dispatchers.IO)
        {
            val result = WService.call {
                WService.instance().webApi.getSDR()
            }
            when(result) {
                is ServiceResult.Success -> {
                    _sdr.value.value = result.value
                    _isLoading.value.value = false
                }
                else -> {
                    _isLoading.value.value = false
                    error.value.value = true
                }
            }
        }
    }
}