package com.github.deadknight.aaproxycompanion.ui.ev

import org.json.JSONObject
import org.json.JSONArray
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf

internal data class ProtoNumber(val key:String,val label:String,val min:Double,val max:Double)
internal val protoNumbers=listOf(
    ProtoNumber("airDensityKgM3","Air density (kg/m³; optional)",0.5,1.8),
    ProtoNumber("ambientPressureHpa","Ambient pressure (hPa; dry-air estimate)",300.0,1100.0),
    ProtoNumber("maximumDcChargingKw","DC charging rating (kW)",1.0,1500.0),
    ProtoNumber("maximumAcChargingKw","AC charging rating (kW)",1.0,100.0),

    ProtoNumber("currentVehicleMassKg","Current total vehicle mass (kg)",300.0,10000.0),
    ProtoNumber("frontMotorPowerShare","Front motor power fraction (0.05–0.95; experimental)",0.05,0.95),
    ProtoNumber("packResistanceOhm","Pack DC resistance (Ω; reference condition)",0.00001,2.0),
    ProtoNumber("packNominalVoltageV","Pack nominal voltage (V; reference condition)",48.0,1500.0),
    ProtoNumber("batteryCapacityKwh","Usable battery capacity (kWh)",1.0,500.0),
    ProtoNumber("peakMotorPowerKw","Peak motor power (kW)",1.0,2000.0),
    ProtoNumber("frontalAreaM2","Frontal area (m²)",0.8,8.0),
    ProtoNumber("maximumBatteryChargingW","Maximum battery-side charging (W)",1.0,2000000.0),
    ProtoNumber("socPercent","Current SOC (%)",0.0,100.0),
    ProtoNumber("batteryLevelWh","Current usable energy (Wh)",0.0,500000.0),
    ProtoNumber("ambientC","Ambient temperature (°C)",-60.0,100.0),
    ProtoNumber("batteryTempC","Battery temperature (°C)",-60.0,100.0),
    ProtoNumber("chargingTargetWh","Charging target (Wh)",0.0,500000.0),
    ProtoNumber("chargingRemainingSec","Remaining charging time (s)",0.0,864000.0),
    ProtoNumber("massStdKg","Mass standard deviation (kg)",0.0,10000.0),
    ProtoNumber("batteryLevelStdWh","Energy standard deviation (Wh)",0.0,500000.0),
    ProtoNumber("batteryCapacityStdWh","Capacity standard deviation (Wh)",0.0,500000.0),
    ProtoNumber("roadLoadAStdN","Road A standard deviation (N)",0.0,10000.0),
    ProtoNumber("roadLoadBStdNsPerM","Road B standard deviation (N·s/m)",0.0,1000.0),
    ProtoNumber("roadLoadCStdNs2PerM2","Road C standard deviation (N·s²/m²)",0.0,100.0),
    ProtoNumber("chargingRemainingStdSec","Charging time standard deviation (s)",0.0,864000.0))
internal val protoManualNumberKeys=listOf("maximumDcChargingKw","maximumAcChargingKw","currentVehicleMassKg","peakMotorPowerKw","maximumBatteryChargingW","batteryCapacityKwh","frontalAreaM2","frontMotorPowerShare","packResistanceOhm","packNominalVoltageV")
internal val protoBooleans=listOf("hvacOn" to "HVAC running","heatPumpEquipped" to "Heat pump equipped","pluggedIn" to "Plugged in")
internal val protoManualBooleanKeys=listOf("heatPumpEquipped")
internal val protoArrays=listOf("drivetrainLossRows" to "Drivetrain loss rows (JSON; speedMps, points [signed W, loss W])","batteryLossPoints" to "Battery loss points (JSON; signed terminal W, loss W)","regenSocPoints" to "Regen capability points (JSON; SOC %, W)","dcChargingCurve" to "DC charge curve (JSON; socPercent, powerKW)","temperatureChargingRows" to "Temperature-dependent charging rows (JSON array; see README)","auxiliaryTimePoints" to "Auxiliary forecast: [[seconds, W], ...]","regenTimePoints" to "Regen forecast: [[seconds, W], ...]","auxiliaryTemperatureComponents" to "Temperature components: [{\"tempC\":0,\"hvacW\":1500,\"conditioningW\":500,\"totalW\":2400}, ...]")
internal val protoAdvancedArrayKeys=listOf("drivetrainLossRows","batteryLossPoints","regenSocPoints","temperatureChargingRows","auxiliaryTimePoints","regenTimePoints","auxiliaryTemperatureComponents")
internal val protoObjects=listOf("preconditioningModel" to "Preconditioning model (JSON object; see README)")

class ProtoInputState {
    val enabled=mutableStateOf(false)
    val staticProfile=mutableStateOf("default")
    val values=mutableStateMapOf<String,String>()
    fun reset(){ values.clear(); enabled.value = false; staticProfile.value = "default" }
    fun canSupplyMass(): Boolean = enabled.value &&
        values["currentVehicleMassKg"]?.trim()?.toDoubleOrNull()?.let { it.isFinite() && it in 300.0..10000.0 } == true
    fun encode():String? {
        if(!enabled.value)return null
        val obj=JSONObject()
        for(f in protoNumbers){val text=values[f.key].orEmpty().trim();if(text.isEmpty())continue
            val n=text.toDoubleOrNull();require(n!=null && n.isFinite() && n in f.min..f.max){"Invalid ${f.label}"};obj.put(f.key,n)}
        for((k,_) in protoBooleans){val text=values[k].orEmpty();if(text.isNotEmpty()){require(text=="true"||text=="false");obj.put(k,text=="true")}}
        for((k,_) in protoArrays){val text=values[k].orEmpty().trim();if(text.isNotEmpty()){require(text.length<=32768){"Table too long"};obj.put(k,JSONArray(text))}}
        for((k,_) in protoObjects){val text=values[k].orEmpty().trim();if(text.isNotEmpty()){require(text.length<=32768){"Model too long"};obj.put(k,JSONObject(text))}}
        if (obj.has("ambientPressureHpa") && !obj.has("ambientC") && !obj.has("airDensityKgM3")) {
            throw IllegalArgumentException("Ambient pressure requires ambient temperature or air density")
        }
        if (listOf("chargingTargetWh", "chargingRemainingSec", "chargingRemainingStdSec").any { obj.has(it) }) {
            require(values["pluggedIn"] == "true" && obj.has("chargingTargetWh") && obj.has("chargingRemainingSec") &&
                (obj.has("socPercent") || obj.has("batteryLevelWh"))) { "Charging state requires plugged in, SOC/energy, target and remaining time" }
        }
        val result=obj.toString();require(result.toByteArray(Charsets.UTF_8).size<=32768){"Proto inputs exceed 32 KiB"};return result
    }
}
