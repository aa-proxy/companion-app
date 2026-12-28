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
import org.json.JSONObject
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
    val protoInputs = ProtoInputState()
    val variantDetail = mutableStateOf<com.github.deadknight.aaproxycompanion.service.apis.models.VariantData?>(null)
    val generationReport = mutableStateOf<String?>(null)
    val selectedVariantId: String? get() = _makerModelVariants.value.getOrNull(_selectedMakerModelVariant.value.value.first)?.variantId
    val roadLoadModel = mutableStateOf("default")
    val tyreMode = mutableStateOf("default")
    val tyreGrade = mutableStateOf("C")
    val tyreFront = mutableStateOf("C")
    val tyreRear = mutableStateOf("C")
    val tyreFrontShare = mutableStateOf("")
    val tyreCrr = mutableStateOf("0.008")

    private fun resetVariantData() {
        variantDetail.value = null
        generationReport.value = null
        protoInputs.reset()
        roadLoadModel.value = "default"
        tyreMode.value = "default"
        tyreGrade.value = "C"; tyreFront.value = "C"; tyreRear.value = "C"
        tyreFrontShare.value = ""; tyreCrr.value = "0.008"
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
        val value = _calculatedLinear.value
        if (value == null && !canResolveAutoMass()) return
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
        val id = selectedVariantId
        if (id == null && (_makerModelVariants.value.count { it.name == variant } != 1 || variant in knownDuplicateVehicleNames)) {
            _error.value.value = "Ambiguous vehicle name. Upgrade the catalogue server for variant IDs."
            return
        }
        val result = WService.call { WService.instance().vemApi.getVariantData(variant, id, if (id != null) "1" else null) }
        currentCoroutineContext().ensureActive()
        if (selectedMakerModelVariant.value.value.second != variant || selectedVariantId != id) return
        val data = if (result is ServiceResult.Success) result.value else null
        if (data == null || data.name != variant || (id != null && data.variantId != id)) {
            _error.value.value = "Vehicle details unavailable or variant identity mismatch. Reselect the vehicle."
            return
        }
        variantDetail.value = data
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
        val variantId = restoredVariantIndex(_makerModelVariants.value, saved.name, saved.variantId)
        if (variantId <= 0) {
            _error.value.value = "Saved vehicle identity is missing or ambiguous. Select the vehicle again."
            return
        }
        selectedMakerModelVariant.value.value = variantId to saved.name
        loadVariantData(saved.name, saved)
    }

    private fun sendVemData(context: Context, hex: String, liveSnapshot: Boolean = false, experimentalRoadLoad: Boolean = false) {
        fun failed() {
            _progressVisible.value.value = false
            if (liveSnapshot || experimentalRoadLoad) {
                _error.value.value = if (experimentalRoadLoad) "Custom VEM could not be sent. Reconnect and generate again with the selected road load." else "V3 snapshot could not be sent. Reconnect and generate again with current vehicle inputs."
            } else {
                lastHex = hex
                persistHex(context)
                _savedVisible.value.value = true
                _errorVisible.value.value = true
            }
        }
        if(WService.instance().hasConnection()) {
            viewModelScope.launch {
                val result = WService.call {
                    WService.instance().webApi.sendVemModel(hex)
                }
                when(result) {
                    is ServiceResult.Success -> {
                        context.getSharedPreferences(sharedPrefName, Context.MODE_PRIVATE).edit().remove(MODEL_HEX).apply()
                        _savedVisible.value.value = false
                        _progressVisible.value.value = false
                        _successDialog.value.value = true
                    }
                    else -> {
                        failed()
                    }
                }
            }
        } else {
            BtBridge.requestDeviceSelection(context)
            failed()
        }
    }

    fun sendSavedData(context: Context) {
        if (_progressVisible.value.value) return
        val hex = getPersistedHex(context)?.takeIf { it.isNotBlank() } ?: return
        _progressVisible.value.value = true
        sendVemData(context, hex)
    }

    fun catalogueMassCandidate(): Double? = variantDetail.value?.enrichment?.missingSpecCandidates?.get("Curb weight")
        ?.takeIf { it.isFinite() && it in 300.0..10000.0 && protoInputs.enabled.value && protoInputs.staticProfile.value in listOf("catalogue", "all", "automatic") }

    fun catalogueAreaCandidate(): Double? = variantDetail.value?.enrichment?.missingSpecCandidates?.get("Frontal area")
        ?.takeIf { it.isFinite() && it in 0.8..8.0 && protoInputs.enabled.value && protoInputs.staticProfile.value in listOf("catalogue", "all", "automatic") }

    fun canResolveAutoMass(): Boolean = protoInputs.canSupplyMass() || catalogueMassCandidate() != null

    fun missingStaticInputs(): List<String> {
        val detail = variantDetail.value ?: return emptyList()
        val enabled = protoInputs.enabled.value
        val usesCatalogue = enabled && protoInputs.staticProfile.value in listOf("catalogue", "all", "automatic")
        val required = (if (usesCatalogue) detail.automaticRequiredInputs ?: detail.baseRequiredInputs else detail.baseRequiredInputs).orEmpty()
        return required.filter { key ->
            val bounds = when (key) {
                "currentVehicleMassKg" -> 300.0..10000.0
                "batteryCapacityKwh" -> 1.0..500.0
                else -> null
            }
            bounds != null && (!enabled || protoInputs.values[key]?.trim()?.toDoubleOrNull()?.let { it.isFinite() && it in bounds } != true)
        }
    }

    private fun getVariantInfo(context: Context, includeProto: Boolean = false): VariantInfo? {
        if (!_variantLoaded.value || selectedMakerModelVariant.value.value.second.isBlank()) return null
        val useV3 = includeProto && protoInputs.enabled.value
        if (includeProto) require(missingStaticInputs().isEmpty()) { "Enter the missing vehicle weight or usable battery capacity in V3 manual inputs." }
        // A supplied current mass allows server-side auto linear calculation even if the catalogue has no weight.
        // Zero is only a transport placeholder in auto mode, never a manual coefficient.
        val linear = _linearPosition.value ?: (if (useV3 && !_linearManual.value && canResolveAutoMass()) 0f else return null)
        require(_dragCoefficient.value.value.first.isFinite() && _dragCoefficient.value.value.first > 0f && _dragCoefficient.value.value.first <= 2f) {
            "Enter a positive drag coefficient (Cd)."
        }
        val choice = roadLoadModel.value.takeIf { includeProto && it != "default" }
        val automatic = useV3 && protoInputs.staticProfile.value == "automatic"
        val tm = tyreMode.value.takeIf { choice == "tyre" || (automatic && it != "default") }
        val w = tyreFrontShare.value.trim().toDoubleOrNull()
        val t = tyreCrr.value.trim().toDoubleOrNull()
        require(tm == null || tm in listOf("default", "label", "axles", "manual")) { "Invalid tyre inputs." }
        require(tm != "axles" || tyreFrontShare.value.isBlank() || (w != null && w.isFinite() && w in 0.01..0.99)) { "Front load fraction must be 0.01–0.99." }
        require(tm != "manual" || (t != null && t.isFinite() && t in 0.001..0.05)) { "Crr must be 0.001–0.05." }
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
            linearMode = if (_linearManual.value) "manual" else "auto",
            modelVersion = if (useV3) "v3" else null,
            protoInputsJson = if (useV3) protoInputs.encode() else null,
            roadLoadModel = choice, tyreMode = tm,
            tyreGrade = tyreGrade.value.takeIf { tm == "label" },
            tyreFront = tyreFront.value.takeIf { tm == "axles" },
            tyreRear = tyreRear.value.takeIf { tm == "axles" },
            tyreFrontShare = w.takeIf { tm == "axles" }, tyreCrr = t.takeIf { tm == "manual" },
            staticProfile = protoInputs.staticProfile.value.takeIf { useV3 && it != "default" },
            variantId = selectedVariantId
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
        val info = try {
            getVariantInfo(context, includeProto = true) ?: return
        } catch (e: Exception) {
            _error.value.value = e.message ?: "Invalid proto inputs"
            return
        }
        generationReport.value = null
        _progressVisible.value.value = true
        viewModelScope.launch {
            var unconfirmedV3 = false
            var unconfirmedStatic = false
            var staticDetails: String? = null
            var unconfirmedRoadLoad = false
            var roadLoadDetails: String? = null
            val result = WService.call(errorHandled = true) {
                val response = WService.instance().vemApi.getProto(info)
                if (info.modelVersion == "v3" && response.isSuccessful && response.headers()["X-EV-Model-Version"] != "v3") {
                    unconfirmedV3 = true
                    throw java.io.IOException("Server did not confirm V3")
                }
                if (info.staticProfile != null && response.isSuccessful) {
                    staticDetails = response.headers()["X-EV-Static-Details"]
                    if (response.headers()["X-EV-Static-Profile"] != info.staticProfile ||
                        runCatching { JSONObject(staticDetails.orEmpty()).optString("profile") }.getOrNull() != info.staticProfile) {
                        unconfirmedStatic = true
                        throw java.io.IOException("Server did not confirm static profile")
                    }
                }
                if ((info.roadLoadModel != null || info.staticProfile == "automatic") && response.isSuccessful) {
                    roadLoadDetails = response.headers()["X-EV-Road-Load-Details"]
                    val applied = response.headers()["X-EV-Road-Load-Model"]
                    val meta = runCatching { JSONObject(roadLoadDetails.orEmpty()) }.getOrNull()
                    val confirmed = meta != null && applied in listOf("default", "standard", "v3", "v4", "tyre", "epa-measured") && meta.optString("model") == applied &&
                        listOf("a", "b", "c").all { meta.optDouble(it).isFinite() }
                    val requested = info.roadLoadModel
                    val fallback = meta?.optBoolean("fallback") == true && applied == "default" && meta?.optString("requestedModel") == requested && !meta?.optString("fallbackReason").isNullOrBlank()
                    val selectionOk = if (info.staticProfile == "automatic") {
                        meta?.optBoolean("automatic") == true && (requested == null || applied == requested || fallback)
                    } else applied == requested || fallback
                    if (!confirmed || !selectionOk) {
                        unconfirmedRoadLoad = true
                        throw java.io.IOException("Server did not confirm road load selection")
                    }
                }
                response
            }
            when(result) {
                is ServiceResult.Success -> {
                    val hex: String? = result.value
                    if (hex.isNullOrBlank() || hex.length % 2 != 0 || !hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                        _progressVisible.value.value = false
                        _error.value.value = "Invalid model response; nothing sent to AAProxy."
                        return@launch
                    }
                    generationReport.value = listOfNotNull(staticDetails, roadLoadDetails).joinToString("\n").takeIf { it.isNotBlank() }
                    lastHex = hex
                    // Persist the legacy/static profile only, never caller state or experimental tables.
                    // Keep static profile separate; never restore experimental/live settings implicitly.
                    persistData(context, info.copy(modelVersion = null, protoInputsJson = null, roadLoadModel = null, tyreMode = null, tyreGrade = null, tyreFront = null, tyreRear = null, tyreFrontShare = null, tyreCrr = null, staticProfile = null))
                    context.getSharedPreferences(sharedPrefName, Context.MODE_PRIVATE).edit().apply {
                        if (staticDetails != null) putString("LAST_VEM_STATIC_DETAILS", staticDetails) else remove("LAST_VEM_STATIC_DETAILS")
                        if (roadLoadDetails != null) putString("LAST_VEM_ROAD_LOAD_DETAILS", roadLoadDetails) else remove("LAST_VEM_ROAD_LOAD_DETAILS")
                    }.apply()
                    sendVemData(context, hex, liveSnapshot = info.modelVersion == "v3", experimentalRoadLoad = info.roadLoadModel != null || info.staticProfile == "automatic")
                }
                else -> {
                    _progressVisible.value.value = false
                    _error.value.value = when {
                        unconfirmedStatic -> "Server did not confirm static enhancement. Upgrade server before generating."
                        unconfirmedRoadLoad -> "Server did not confirm selected road load. Upgrade server before generating."
                        unconfirmedV3 -> "Server did not confirm V3. Upgrade and enable explicit V3 before generating."
                        result is ServiceResult.GenericError -> "Generation failed (HTTP ${result.code ?: "unknown"}). Check inputs and server V3 availability."
                        else -> context.getString(R.string.error_downloading_hex)
                    }
                }
            }
        }
    }

    fun canShareSelectedVariant(): Boolean {
        val name = selectedMakerModelVariant.value.value.second
        return shareSafeName(_makerModelVariants.value, name)
    }

    fun shareValues(context: Context) {
        if (_progressVisible.value.value) return
        if (!canShareSelectedVariant()) {
            _error.value.value = "Shared Values is name-based; duplicate vehicle names cannot be shared safely."
            return
        }
        val info = try {
            getVariantInfo(context, includeProto = false)?.copy(variantId = null) ?: return
        } catch (e: Exception) {
            _error.value.value = e.message ?: "Invalid vehicle inputs"
            return
        }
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