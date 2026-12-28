package com.github.deadknight.aaproxycompanion.ui.ev

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import com.github.deadknight.aaproxycompanion.service.apis.models.VariantData
import org.json.JSONObject

@Composable
internal fun EnrichmentPanel(detail: VariantData) {
    val suggestion = detail.enrichment?.manualCdSuggestion
        ?.takeIf { it.isFinite() && it > 0 }
    if (suggestion != null) {
        Text("Suggested Cd: $suggestion (verify before entering)", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun GenerationReport(report: String) {
    // Never display raw headers, IDs, URLs, provenance or unknown fields.
    val parsed = report.lineSequence().mapNotNull { runCatching { JSONObject(it) }.getOrNull() }.toList()
    val road = parsed.firstOrNull { it.has("model") }
    if (road?.optBoolean("fallback") == true) Text("Original road load used (fallback).", style = MaterialTheme.typography.bodySmall)
    val static = parsed.firstOrNull { it.has("profile") } ?: return
    if (static.optString("profile") == "automatic") {
        val label = when (road?.optString("model")) {
            "epa-measured" -> "Measured"; "tyre" -> "Tyre-adjusted"; "standard" -> "Standard"
            "v3" -> "V3 physics"; "v4" -> "V4 candidate"; "default" -> "Original"; else -> null
        }
        Text(if (label != null) "Automatic model generated · Road load: $label" else "Automatic model generated.", style = MaterialTheme.typography.bodySmall)
        return
    }
    val models = listOf(
        "drivetrain" to "Drivetrain", "auxiliary" to "HVAC",
        "regen" to "Regeneration", "battery" to "Battery",
        "charging" to "DC charging"
    )
    val unchanged = models.filter { (key, _) ->
        static.optString(key).startsWith("unchanged:")
    }.map { it.second }
    if (unchanged.isNotEmpty()) {
        Text("Unchanged: ${unchanged.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
    }
    if (static.has("thermal")) {
        Text("Thermal model requires live data.", style = MaterialTheme.typography.bodySmall)
    }
}
