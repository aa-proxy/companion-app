package com.github.deadknight.aaproxycompanion.ui.ev

import com.github.deadknight.aaproxycompanion.service.BtBridge
import com.github.deadknight.aaproxycompanion.security.CompanionSecureApi
import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.plugin.PluginJson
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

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

    private val _linearPosition = MutableStateFlow(mutableFloatStateOf(20.0f))
    val linearPosition = _linearPosition.asStateFlow()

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

    fun getMakers(context: Context) {
        _progressVisible.value.value = true
        _selectedMaker.value.value = Pair(0, "")
        _selectedMakerModel.value.value = Pair(0, "")
        _selectedMakerModelVariant.value.value = Pair(0, "")
        viewModelScope.launch(Dispatchers.IO) {
            val result = WService.call {
                WService.instance().vemApi.getMakers()
            }
            when(result) {
                is ServiceResult.Success -> {
                    _progressVisible.value.value = false
                    _errorVisible.value.value = false
                    _makers.value.clear()
                    _makers.value.add(Maker(""))
                    _makers.value.addAll(result.value.list)
                    val variantInfo = getPersistedData(context)
                    setVariantInfo(variantInfo)
                }
                else -> {
                    _errorVisible.value.value = true
                    _progressVisible.value.value = false
                }
            }
        }
    }

    fun getModels(maker: String) {
        _progressVisible.value.value = true
        _selectedMakerModel.value.value = Pair(0, "")
        _selectedMakerModelVariant.value.value = Pair(0, "")
        viewModelScope.launch(Dispatchers.IO) {
            val result = WService.call {
                WService.instance().vemApi.getModels(maker)
            }
            when(result) {
                is ServiceResult.Success -> {
                    _progressVisible.value.value = false
                    _makerModels.value.clear()
                    _makerModels.value.add(MakerModel(""))
                    _makerModels.value.addAll(result.value.list)
                }
                else -> {
                    _progressVisible.value.value = false
                }
            }
        }
    }

    fun getVariants(maker: String, model: String) {
        _progressVisible.value.value = true
        _selectedMakerModelVariant.value.value = Pair(0, "")
        viewModelScope.launch(Dispatchers.IO) {
            val result = WService.call {
                WService.instance().vemApi.getVariants(maker, model)
            }
            when(result) {
                is ServiceResult.Success -> {
                    _progressVisible.value.value = false
                    _makerModelVariants.value.clear()
                    _makerModelVariants.value.add(MakerModelVariant(""))
                    _makerModelVariants.value.addAll(result.value.list)
                }
                else -> {
                    _progressVisible.value.value = false
                }
            }
        }
    }

    fun getVariantData(variant: String) {
        _progressVisible.value.value = true
        viewModelScope.launch(Dispatchers.IO) {
            val result = WService.call {
                WService.instance().vemApi.getVariantData(variant)
            }
            when(result) {
                is ServiceResult.Success -> {
                    _progressVisible.value.value = false
                    _maximumRegenWh.value.value = result.value.maxRegenWh to result.value.maxRegenWh.toString()
                    _dragCoefficient.value.value = result.value.cd to result.value.cd.toString()
                }
                else -> {
                    _progressVisible.value.value = false
                }
            }
        }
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

    private fun getVariantInfo(context: Context) =
        VariantInfo(
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ANDROID_ID),
            selectedMaker.value.value.first,
            selectedMaker.value.value.second,
            selectedMakerModel.value.value.first,
            selectedMakerModel.value.value.second,
            selectedMakerModelVariant.value.value.first,
            selectedMakerModelVariant.value.value.second,
            _maximumRegenWh.value.value.first,
            _dragCoefficient.value.value.first,
            (_linearPosition.value.floatValue / 10f),
            _auxilaryHeating.value.map {
                it.key to it.value.first
            }.toMap()
        )

    private fun setVariantInfo(variantInfo: VariantInfo?) {
        variantInfo?.let {
            _progressVisible.value.value = true
            selectedMaker.value.value = Pair(variantInfo.makerId, variantInfo.maker)
            viewModelScope.launch(Dispatchers.IO) {
                val resultM = WService.call {
                    WService.instance().vemApi.getModels(variantInfo.maker)
                }
                when (resultM) {
                    is ServiceResult.Success -> {
                        _makerModels.value.clear()
                        _makerModels.value.add(MakerModel(""))
                        _makerModels.value.addAll(resultM.value.list)
                        val resultV = WService.call {
                            WService.instance().vemApi.getVariants(variantInfo.maker, variantInfo.model)
                        }
                        when(resultV) {
                            is ServiceResult.Success -> {
                                _makerModelVariants.value.clear()
                                _makerModelVariants.value.add(MakerModelVariant(""))
                                _makerModelVariants.value.addAll(resultV.value.list)

                                selectedMakerModel.value.value = Pair(variantInfo.modelId, variantInfo.model)
                                selectedMakerModelVariant.value.value = Pair(variantInfo.nameId, variantInfo.name)
                                _maximumRegenWh.value.value = variantInfo.mrwh to variantInfo.mrwh.toString()
                                _dragCoefficient.value.value = variantInfo.cd to variantInfo.cd.toString()
                                _linearPosition.value.floatValue = variantInfo.l * 10f
                                _auxilaryHeating.value.clear()
                                _auxilaryHeating.value.putAll(variantInfo.aH.map {
                                    it.key to Pair(it.value, it.value.toString())
                                }.toMap())
                                _progressVisible.value.value = false
                            }
                            else -> {}
                        }
                    }
                    else -> {}
                }
            }
        }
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

    fun persistData(context: Context) {
        _progressVisible.value.value = true
        viewModelScope.launch(Dispatchers.IO) {
            val pref = context.getSharedPreferences(sharedPrefName, Context.MODE_PRIVATE)
            pref.edit().putString(MODEL_DATA, SerializerMoshi.moshiKotlin.toJson(VariantInfo::class.java, getVariantInfo(context))).apply()
            viewModelScope.launch(Dispatchers.Main) {
                _progressVisible.value.value = true
            }
        }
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
        _progressVisible.value.value = true
        viewModelScope.launch(Dispatchers.IO) {
            val result = WService.call {
                WService.instance().vemApi.getProto(getVariantInfo(context))
            }
            when(result) {
                is ServiceResult.Success -> {
                    lastHex = result.value
                    persistData(context)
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
        _progressVisible.value.value = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                CompanionSecureApi.share(context, getVariantInfo(context))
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