package com.github.deadknight.aaproxycompanion.ui.ocrcamera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class OcrCameraViewModel : ViewModel() {
    private val api = OcrCameraApi()
    private var pollingJob: Job? = null
    private var initializedFromServer = false

    private val _status = MutableStateFlow(OcrCameraStatus())
    val status = _status.asStateFlow()

    private val _camera = MutableStateFlow(CameraSettings())
    val camera = _camera.asStateFlow()

    private val _ocr = MutableStateFlow(OcrSettings())
    val ocr = _ocr.asStateFlow()

    private val _debug = MutableStateFlow(DebugSettings())
    val debug = _debug.asStateFlow()

    private val _bitmap = MutableStateFlow<Bitmap?>(null)
    val bitmap = _bitmap.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    fun startPolling() {
        if (pollingJob?.isActive == true) return
        pollingJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                refreshOnce()
                delay(1_000)
            }
        }
    }

    fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    private suspend fun refreshOnce() {
        try {
            val server = api.getStatus()
            val newStatus = server.status

            _status.value = newStatus

            if (!initializedFromServer) {
                _camera.value = server.camera
                _ocr.value = server.ocr
                _debug.value = server.debug
                initializedFromServer = true
            }

            if (newStatus.imageAvailable) {
                val bytes = api.getFullImage()

                BitmapFactory.decodeByteArray(
                    bytes,
                    0,
                    bytes.size
                )?.let { decodedBitmap ->
                    _bitmap.value = decodedBitmap
                }
            } else {
                _bitmap.value = null
            }

            _error.value = null
        } catch (error: Exception) {
            _error.value = error.message ?: error.javaClass.simpleName
        }
    }

    fun updateCamera(value: CameraSettings) {
        _camera.value = value
    }

    fun updateOcr(value: OcrSettings) {
        _ocr.value = value
    }

    fun updateDebug(value: DebugSettings) {
        _debug.value = value
    }

    fun updateRoi(value: NormalizedRoi) {
        _ocr.value = _ocr.value.copy(roi = value.constrained())
    }

    fun applyAll() {
        viewModelScope.launch {
            _busy.value = true
            try {
                withContext(Dispatchers.IO) {
                    api.applyCamera(_camera.value)
                    api.applyOcr(_ocr.value)
                    api.applyDebug(_debug.value)
                }
                initializedFromServer = false
                _error.value = null
            } catch (error: Exception) {
                _error.value = error.message ?: error.javaClass.simpleName
            } finally {
                _busy.value = false
            }
        }
    }

    fun focus() {
        viewModelScope.launch {
            _busy.value = true
            try {
                withContext(Dispatchers.IO) { api.focus() }
                _error.value = null
            } catch (error: Exception) {
                _error.value = error.message ?: error.javaClass.simpleName
            } finally {
                _busy.value = false
            }
        }
    }

    override fun onCleared() {
        stopPolling()
        super.onCleared()
    }
}
