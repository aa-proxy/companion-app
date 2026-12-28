package com.github.deadknight.aaproxycompanion.ui.aa

import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.deadknight.aaproxycompanion.service.apis.models.batteryRuntimeFields
import com.github.deadknight.aaproxycompanion.service.apis.models.isRuntimeFresh
import kotlinx.coroutines.delay

@Composable
internal fun BatteryRuntimePanel(vm: AAViewModel) {
    HorizontalDivider()
    Text("Live vehicle telemetry", style = MaterialTheme.typography.titleMedium)
    Text(vm.runtimeMessage.value, style = MaterialTheme.typography.bodySmall)
    Button(onClick = { if (vm.runtimeRunning.value) vm.stopRuntime() else vm.startRuntime() }, modifier = Modifier.fillMaxWidth()) {
        Text(if (vm.runtimeRunning.value) "Stop live telemetry" else "Start live telemetry")
    }
    val legacy = vm.lastBatteryData.value.value
    if (legacy != null) {
        Text("Last legacy battery packet (not freshness-checked)", style = MaterialTheme.typography.labelMedium)
        Text("Energy: ${legacy.batteryLevelWh?.let { "$it Wh" } ?: "—"} · Capacity: ${legacy.batteryCapacityWh?.let { "$it Wh" } ?: "—"}", style = MaterialTheme.typography.bodySmall)
        Text("Ambient: ${legacy.externalTempCelsius?.let { "$it °C" } ?: "—"} · Air density: ${legacy.referenceAirDensity?.let { "$it kg/m³" } ?: "—"}", style = MaterialTheme.typography.bodySmall)
    }
    val snapshot = vm.runtimeStatus.value
    if (snapshot != null) {
        val received = vm.runtimeReadStartedMs.value
        var elapsed by remember(snapshot, received) { mutableStateOf((SystemClock.elapsedRealtime() - received).coerceAtLeast(0L)) }
        LaunchedEffect(snapshot, received) {
            while (true) { delay(500); elapsed = SystemClock.elapsedRealtime() - received }
        }
        val observations = snapshot.runtime.observations()
        for ((key, field) in batteryRuntimeFields) {
            val age = snapshot.runtimeAgeMs[key]
            val reading = observations[key]?.takeIf { isRuntimeFresh(age, elapsed, field.ttlMs) }
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(key, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                Text(if (reading == null) "—" else "$reading ${if (field.unit == "boolean" || field.unit == "enum") "" else field.unit.substringBefore(" (")}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    Text("Read-only proxy runtime. Missing or expired fields are not zero; no measurements are inferred or uploaded to the model server.", style = MaterialTheme.typography.bodySmall)
    HorizontalDivider()
}
