package com.github.deadknight.aaproxycompanion.ui.ev

import com.github.deadknight.aaproxycompanion.service.BtBridge
import com.github.deadknight.aaproxycompanion.security.CompanionSecureApi
import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.service.SerializerMoshi
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.models.BatteryData
import com.github.deadknight.aaproxycompanion.service.apis.models.Maker
import com.github.deadknight.aaproxycompanion.service.apis.models.MakerModel
import com.github.deadknight.aaproxycompanion.service.apis.models.MakerModelVariant
import com.github.deadknight.aaproxycompanion.service.apis.models.VariantInfo
import com.github.deadknight.aaproxycompanion.sharedPrefName
import com.github.deadknight.aaproxycompanion.ui.shared.ComposableLifecycleHandler
import com.github.deadknight.aaproxycompanion.ui.shared.fromJson
import com.github.deadknight.aaproxycompanion.ui.shared.toJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class EvViewModel : ViewModel() {

    private val MODEL_DATA: String = "model_data"
    private val MODEL_HEX: String = "model_hex"

    private val _makers = MutableStateFlow(mutableStateListOf(Maker("")))
    val makers = _makers.asStateFlow()

    private val _selectedMaker = MutableStateFlow(mutableStateOf(Pair(0, "")))
    val selectedMaker = _selectedMaker.asStateFlow()

    private val _makerModels = MutableStateFlow(mutableStateListOf(MakerModel("")))
    val makerModels = _makerModels.asStateFlow()

    private val _selectedMakerModel = MutableStateFlow(mutableStateOf(Pair(0, "")))
    val selectedMakerModel = _selectedMakerModel.asStateFlow()

    private val _makerModelVariants = MutableStateFlow(mutableStateListOf(MakerModelVariant("")))
    val makerModelVariants = _makerModelVariants.asStateFlow()

    private val _selectedMakerModelVariant = MutableStateFlow(mutableStateOf(Pair(0, "")))
    val selectedMakerModelVariant = _selectedMakerModelVariant.asStateFlow()

    private val _progressVisible = MutableStateFlow(mutableStateOf(false))
    val progressVisible = _progressVisible.asStateFlow()

    private val _errorVisible = MutableStateFlow(mutableStateOf(false))
    val errorVisible = _errorVisible.asStateFlow()

    private val _error = MutableStateFlow(mutableStateOf(""))
    val error = _error.asStateFlow()

    private val _successDialog = MutableStateFlow(mutableStateOf(false))
    val successDialog = _successDialog.asStateFlow()

    private val _savedVisible = MutableStateFlow(mutableStateOf(false))
    val savedVisible = _savedVisible.asStateFlow()

    // All values use the actual coefficient in N·s/m, exactly as sent by Rust.
    private val _linearPosition = MutableStateFlow<Float?>(null)
    val linearPosition = _linearPosition.asStateFlow()
    private val _calculatedLinear = MutableStateFlow<Float?>(null)
    val calculatedLinear = _calculatedLinear.asStateFlow()
    private val _linearManual = MutableStateFlow(false)
    val linearManual = _linearManual.asStateFlow()
    private val _variantLoaded = MutableStateFlow(false)
    val variantLoaded = _variantLoaded.asStateFlow()
    private var catalogJob: Job? = null

    private fun resetVariantData() {
        _variantLoaded.value = false
        _linearPosition.value = null
        _calculatedLinear.value = null
        _linearManual.value = false
        _maximumRegenWh.value.value = 0f to "0"
        _dragCoefficient.value.value = 0f to "0"
    }

    fun updateLinear(value: Float) {
        if (!_variantLoaded.value || _progressVisible.value.value || !value.isFinite() || value !in -100f..100f) return
        _linearPosition.value = value
        _linearManual.value = true
    }

    fun useCalculatedLinear() {
        if (!_variantLoaded.value || _progressVisible.value.value) return
        val value = _calculatedLinear.value ?: return
        _linearPosition.value = value
        _linearManual.value = false
    }

    private val _maximumRegenWh = MutableStateFlow(mutableStateOf(0f to "0"))
    val maximumRegenWh = _maximumRegenWh.asStateFlow()

    private val _dragCoefficient = MutableStateFlow(mutableStateOf(0f to "0"))
    val dragCoefficient = _dragCoefficient.asStateFlow()

    private val _auxilaryHeating = MutableStateFlow(mutableStateMapOf(
        -22.5f to Pair(4851, "4851"),
        -17.5f to Pair(5421, "5421"),
        -12.5f to Pair(5460, "5460"),
        -7.5f to Pair(5065, "5065"),
        -2.5f to Pair(4403, "4403"),
        2.5f to Pair(3877, "3877"),
        7.5f to Pair(3187, "3187"),
        12.5f to Pair(2427, "2427"),
        17.5f to Pair(1880, "1880"),
        22.5f to Pair(1731, "1731"),
        27.5f to Pair(1730, "1730"),
        32.5f to Pair(1981, "1981"),
        37.5f to Pair(2339, "2339"),
        42.5f to Pair(2920, "2920"),
        47.5f to Pair(3682, "3682")
    ))
    val auxilaryHeating = _auxilaryHeating.asStateFlow()

    private val _lastBatteryData = MutableStateFlow(mutableStateOf<BatteryData?>(null))
    val lastBatteryData = _lastBatteryData.asStateFlow()

    private val _percentToSet = MutableStateFlow(mutableStateOf("" ))
    val percentToSet = _percentToSet.asStateFlow()

    var lastHex = ""

    @Composable
    fun Init(navController: NavController) {
        ComposableLifecycleHandler { event ->
            if (event == Lifecycle.Event.ON_START) {
                val arguments = navController.currentBackStackEntry?.arguments
                initSavedData(navController.context)
                getMakers(navController.context)
            }
            else if (event == Lifecycle.Event.ON_STOP) {
            }
        }
    }

    private fun initSavedData(context: Context) {
        val savedVem = getPersistedHex(context)
        if(savedVem?.isNotEmpty() == true) {
            _savedVisible.value.value = true
        }
    }

    // Catalogue work runs in a single cancellable main-scope job. WService.call
    // switches to IO itself. Never apply a late response to a different vehicle.
    private fun loadCatalogue(block: suspend () -> Unit) {
        catalogJob?.cancel()
        _progressVisible.value.value = true
        _errorVisible.value.value = false
        catalogJob = viewModelScope.launch {
            try {
                block()
            } finally {
                if (isActive) _progressVisible.value.value = false
            }
        }
    }

    fun getMakers(context: Context) {
        resetVariantData()
        _selectedMaker.value.value = Pair(0, "")
        _selectedMakerModel.value.value = Pair(0, "")
        _selectedMakerModelVariant.value.value = Pair(0, "")
        _makerModels.value.clear()
        _makerModels.value.add(MakerModel(""))
        _makerModelVariants.value.clear()
        _makerModelVariants.value.add(MakerModelVariant(""))
        loadCatalogue {
            val result = WService.call { WService.instance().vemApi.getMakers() }
            currentCoroutineContext().ensureActive()
            if (result is ServiceResult.Success) {
                _makers.value.clear()
                _makers.value.add(Maker(""))
                _makers.value.addAll(result.value.list)
                getPersistedData(context)?.let { restoreVariant(it) }
            } else {
                _errorVisible.value.value = true
            }
        }
    }

    fun getModels(maker: String) {
        resetVariantData()
        _selectedMakerModel.value.value = Pair(0, "")
        _selectedMakerModelVariant.value.value = Pair(0, "")
        _makerModels.value.clear()
        _makerModels.value.add(MakerModel(""))
        _makerModelVariants.value.clear()
        _makerModelVariants.value.add(MakerModelVariant(""))
        loadCatalogue { if (maker.isNotBlank()) loadModels(maker) }
    }

    private suspend fun loadModels(maker: String): Boolean {
        val result = WService.call { WService.instance().vemApi.getModels(maker) }
        currentCoroutineContext().ensureActive()
        if (result !is ServiceResult.Success) { _errorVisible.value.value = true; return false }
        _makerModels.value.clear()
        _makerModels.value.add(MakerModel(""))
        _makerModels.value.addAll(result.value.list)
        return true
    }

    fun getVariants(maker: String, model: String) {
        resetVariantData()
        _selectedMakerModelVariant.value.value = Pair(0, "")
        _makerModelVariants.value.clear()
        _makerModelVariants.value.add(MakerModelVariant(""))
        loadCatalogue { if (maker.isNotBlank() && model.isNotBlank()) loadVariants(maker, model) }
    }

    private suspend fun loadVariants(maker: String, model: String): Boolean {
        val result = WService.call { WService.instance().vemApi.getVariants(maker, model) }
        currentCoroutineContext().ensureActive()
        if (result !is ServiceResult.Success) { _errorVisible.value.value = true; return false }
        _makerModelVariants.value.clear()
        _makerModelVariants.value.add(MakerModelVariant(""))
        _makerModelVariants.value.addAll(result.value.list)
        return true
    }

    fun getVariantData(variant: String) {
        resetVariantData()
        loadCatalogue { if (variant.isNotBlank()) loadVariantData(variant) }
    }

    private suspend fun loadVariantData(variant: String, saved: VariantInfo? = null) {
        val result = WService.call { WService.instance().vemApi.getVariantData(variant) }
        currentCoroutineContext().ensureActive()
        if (selectedMakerModelVariant.value.value.second != variant) return
        if (result !is ServiceResult.Success || result.value.name != variant) {
            _errorVisible.value.value = true
            return
        }
        val data = result.value
        _maximumRegenWh.value.value = (saved?.mrwh ?: data.maxRegenWh).let { it to it.toString() }
        _dragCoefficient.value.value = (saved?.cd ?: data.cd).let { it to it.toString() }
        _calculatedLinear.value = data.calculatedLinear?.takeIf { it.isFinite() && it in -100f..100f }
        _linearPosition.value = _calculatedLinear.value
        _linearManual.value = false
        if (saved != null) {
            // Old profiles have no mode: preserve their previously chosen SI value.
            if (saved.linearMode != "auto" && saved.l.isFinite() && saved.l in -100f..100f) {
                _linearPosition.value = saved.l
                _linearManual.value = true
            }
            _auxilaryHeating.value.clear()
            _auxilaryHeating.value.putAll(saved.aH.mapValues { (_, v) -> v to v.toString() })
        }
        _variantLoaded.value = true
    }

    private suspend fun restoreVariant(saved: VariantInfo) {
        val makerId = _makers.value.indexOfFirst { it.name == saved.maker }
        if (makerId <= 0) return
        selectedMaker.value.value = makerId to saved.maker
        if (!loadModels(saved.maker)) return
        val modelId = _makerModels.value.indexOfFirst { it.name == saved.model }
        if (modelId <= 0) return
        selectedMakerModel.value.value = modelId to saved.model
        if (!loadVariants(saved.maker, saved.model)) return
        val variantId = _makerModelVariants.value.indexOfFirst { it.name == saved.name }
        if (variantId <= 0) return
        selectedMakerModelVariant.value.value = variantId to saved.name
        loadVariantData(saved.name, saved)
    }

    private fun sendVemData(context: Context, hex: String) {
        if(WService.instance().hasConnection()) {
            viewModelScope.launch(Dispatchers.IO) {
                val result = WService.call {
                    WService.instance().webApi.sendVemModel(hex)
                }
                when(result) {
                    is ServiceResult.Success -> {
                        _progressVisible.value.value = false
                        _successDialog.value.value = true
                    }
                    else -> {
                        _progressVisible.value.value = false
                        persistHex(context)
                        _errorVisible.value.value = true
                    }
                }
            }
        } else {
            BtBridge.requestDeviceSelection(context)
            _progressVisible.value.value = false
            persistHex(context)
            _errorVisible.value.value = true
        }
    }

    fun sendSavedData(context: Context) {
        _progressVisible.value.value = true
        viewModelScope.launch(Dispatchers.IO) {
            val hex = getPersistedHex(context)
            hex?.let {
                sendVemData(context, hex)
            }
        }
    }

    private fun getVariantInfo(context: Context): VariantInfo? {
        if (!_variantLoaded.value || selectedMakerModelVariant.value.value.second.isBlank()) return null
        val linear = _linearPosition.value ?: return null
        return VariantInfo(
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID),
            selectedMaker.value.value.first,
            selectedMaker.value.value.second,
            selectedMakerModel.value.value.first,
            selectedMakerModel.value.value.second,
            selectedMakerModelVariant.value.value.first,
            selectedMakerModelVariant.value.value.second,
            _maximumRegenWh.value.value.first,
            _dragCoefficient.value.value.first,
            linear,
            _auxilaryHeating.value.mapValues { (_, value) -> value.first },
            if (_linearManual.value) "manual" else "auto"
        )
    }

    fun getPersistedData(context: Context): VariantInfo?
    {
        val pref = context.getSharedPreferences(sharedPrefName, Context.MODE_PRIVATE)
        val json = pref.getString(MODEL_DATA, "")
        if(json?.isNotEmpty() == true) {
            try {
                return SerializerMoshi.moshiKotlin.fromJson(VariantInfo::class.java, json)
            } catch (ex: Exception) {
                return null
            }
        }
        return null
    }

    private fun persistData(context: Context, info: VariantInfo) {
        val pref = context.getSharedPreferences(sharedPrefName, Context.MODE_PRIVATE)
        pref.edit().putString(MODEL_DATA, SerializerMoshi.moshiKotlin.toJson(VariantInfo::class.java, info)).apply()
    }

    fun getPersistedHex(context: Context) : String? {
        val sharedPreferences = context.getSharedPreferences(sharedPrefName, Context.MODE_PRIVATE)
        return sharedPreferences.getString(MODEL_HEX, "")
    }

    fun persistHex(context: Context) {
        val sharedPreferences = context.getSharedPreferences(sharedPrefName, Context.MODE_PRIVATE)
        sharedPreferences.edit().putString(MODEL_HEX, lastHex).commit()
    }

    fun downloadAndSave(context: Context) {
        if (_progressVisible.value.value) return
        val info = getVariantInfo(context) ?: return
        _progressVisible.value.value = true
        viewModelScope.launch {
            val result = WService.call {
                WService.instance().vemApi.getProto(info)
            }
            when(result) {
                is ServiceResult.Success -> {
                    lastHex = result.value
                    persistData(context, info)
                    sendVemData(context, result.value)
                }
                else -> {
                    _progressVisible.value.value = false
                    _error.value.value = context.getString(R.string.error_downloading_hex)
                }
            }
        }
    }

    fun shareValues(context: Context) {
        if (_progressVisible.value.value) return
        val info = getVariantInfo(context) ?: return
        _progressVisible.value.value = true
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { CompanionSecureApi.share(context, info) }
            } catch (ex: Exception) {
                _error.value.value = "Share failed: ${ex.message ?: "secure authentication unavailable"}"
                _errorVisible.value.value = true
            } finally {
                _progressVisible.value.value = false
            }
        }
    }

    fun updateAuxilaryHeatingValue(degree: Float, watt: Int, wattStr: String) {
        _auxilaryHeating.value[degree] = Pair(watt, wattStr)
    }
}