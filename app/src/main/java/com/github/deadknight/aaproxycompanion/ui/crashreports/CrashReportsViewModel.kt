package com.github.deadknight.aaproxycompanion.ui.crashreports

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.models.CrashListResponseDto
import com.github.deadknight.aaproxycompanion.ui.shared.ComposableLifecycleHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class CrashReportsViewModel: ViewModel() {

    private val _crashes = MutableStateFlow(mutableStateOf<CrashListResponseDto?>(null))
    val crashes = _crashes.asStateFlow()

    private val _selectedFilename = MutableStateFlow(mutableStateOf<String?>(null))
    val selectedFilename = _selectedFilename.asStateFlow()

    private val _selectedCrashText = MutableStateFlow(mutableStateOf<String?>(null))
    val selectedCrashText = _selectedCrashText.asStateFlow()

    private val _isDetailLoading = MutableStateFlow(mutableStateOf(false))
    val isDetailLoading = _isDetailLoading.asStateFlow()

    private val _isLoading = MutableStateFlow(mutableStateOf(false))
    val isLoading = _isLoading.asStateFlow()

    private val _error = MutableStateFlow(mutableStateOf<String?>(null))
    val error = _error.asStateFlow()

    @Composable
    fun Init(navController: NavController) {
        ComposableLifecycleHandler { event ->
            if (event == Lifecycle.Event.ON_START) {
                loadCrashes(navController.context)
            }
            else if (event == Lifecycle.Event.ON_STOP) {
            }
        }
    }

    fun loadCrashes(context: Context) {
        clearState()
        viewModelScope.launch(Dispatchers.IO) {
            val result = WService.call {
                WService.instance().webApi.getCrashes()
            }
            when(result) {
                is ServiceResult.Success -> {
                    _isLoading.value.value = false
                    _crashes.value.value = result.value
                }
                else -> {
                    _isLoading.value.value = false
                    _error.value.value = context.getString(R.string.cannot_get_crashes)
                }
            }
        }
    }

    fun openCrash(context: Context, filename: String) {
        clearState()
        _selectedFilename.value.value = filename
        _selectedCrashText.value.value = null
        _isDetailLoading.value.value = true
        viewModelScope.launch(Dispatchers.IO) {
            val result = WService.call {
                WService.instance().webApi.readCrash(filename)
            }
            when(result) {
                is ServiceResult.Success -> {
                    _isLoading.value.value = false
                    _selectedCrashText.value.value = result.value
                    _isDetailLoading.value.value = false
                }
                else -> {
                    _isLoading.value.value = false
                    _isDetailLoading.value.value = false
                    _error.value.value = context.getString(R.string.cannot_get_crash_file)
                }
            }
        }
    }

    fun closeCrash() {
        _selectedFilename.value.value = null
        _selectedCrashText.value.value = null
        _isDetailLoading.value.value = false
    }

    fun deleteCrash(context: Context, filename: String) {
        clearState()
        viewModelScope.launch(Dispatchers.IO) {
            val result = WService.call {
                WService.instance().webApi.deleteCrash(filename)
            }
            when(result) {
                is ServiceResult.Success -> {
                    _isLoading.value.value = false
                    if (_selectedFilename.value.value == filename) {
                        closeCrash()
                    }
                    loadCrashes(context)
                }
                else -> {
                    _isLoading.value.value = false
                    _error.value.value = context.getString(R.string.failed_to_delete_crash_file)
                }
            }
        }
    }

    fun clearCrashes(context: Context) {
        clearState()
        viewModelScope.launch(Dispatchers.IO) {
            val result = WService.call {
                WService.instance().webApi.deleteAllCrashes()
            }
            when(result) {
                is ServiceResult.Success -> {
                    _isLoading.value.value = false
                    closeCrash()
                    loadCrashes(context)
                }
                else -> {
                    _isLoading.value.value = false
                    _error.value.value = context.getString(R.string.failed_to_clear_crashes)
                }
            }
        }
    }

    fun clearState() {
        _error.value.value = null
        _isLoading.value.value = true
    }
}