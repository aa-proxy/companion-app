package com.github.deadknight.aaproxycompanion.service.apis.models

import android.os.Parcelable
import com.squareup.moshi.JsonClass
import kotlinx.parcelize.Parcelize

@JsonClass(generateAdapter = true)
@Parcelize
data class Enrichment(
    val snapshot: String? = null,
    val classification: String? = null,
    val available: Boolean = false,
    val missingSpecCandidates: Map<String, Double> = emptyMap(),
    val manualCdSuggestion: Double? = null,
    val motorType: String? = null,
    val frontMotorType: String? = null,
    val rearMotorType: String? = null,
    val heatPumpStatus: String? = null,
    val maxRegenKw: Double? = null,
    val maxAcKw: Double? = null,
    val packResistanceAvailable: Boolean = false
) : Parcelable
