package com.github.deadknight.aaproxycompanion.ui.aa

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.service.apis.models.HdmiSettings

@Composable
fun HdmiScreen(
    modifier: Modifier = Modifier,
    navController: NavController,
    viewModel: HdmiViewModel = viewModel(),
) {
    viewModel.Init(navController)
    val settings = viewModel.settings.collectAsStateWithLifecycle().value
    val loading = viewModel.loading.collectAsStateWithLifecycle().value
    val error = viewModel.error.collectAsStateWithLifecycle().value
    val saved = viewModel.saved.collectAsStateWithLifecycle().value

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (settings == null && loading) {
            CircularProgressIndicator()
        } else if (settings == null) {
            Text("HDMI settings are unavailable.", style = MaterialTheme.typography.bodyLarge)
        } else {
            HdmiEditor(settings = settings, loading = loading, onSave = viewModel::save)
        }

        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }
        if (saved) {
            Text("HDMI settings saved.", color = MaterialTheme.colorScheme.primary)
        }
        if (settings?.reconnectRequired == true) {
            Text(
                "Reconnect Android Auto for the HDMI changes to take effect.",
                color = MaterialTheme.colorScheme.tertiary,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }

}

@Composable
private fun HdmiEditor(
    settings: HdmiSettings,
    loading: Boolean,
    onSave: (HdmiSettings) -> Unit,
) {
    var enabled by remember(settings) { mutableStateOf(settings.enabled) }
    var device by remember(settings) { mutableStateOf(settings.device) }
    var display by remember(settings) { mutableStateOf(settings.display) }
    var rotation by remember(settings) { mutableStateOf(settings.rotation.toString()) }
    var scaling by remember(settings) { mutableStateOf(settings.scaling) }
    var cropEnabled by remember(settings) { mutableStateOf(settings.cropEnabled) }
    var cropMode by remember(settings) { mutableStateOf(settings.cropMode) }
    var cropX by remember(settings) { mutableStateOf(settings.cropX.toString()) }
    var cropY by remember(settings) { mutableStateOf(settings.cropY.toString()) }
    var cropW by remember(settings) { mutableStateOf(settings.cropW.toString()) }
    var cropH by remember(settings) { mutableStateOf(settings.cropH.toString()) }

    fun intValue(value: String): Int? = value.trim().toIntOrNull()
    val canSave = !loading &&
        intValue(rotation) != null &&
        intValue(cropX) != null &&
        intValue(cropY) != null &&
        intValue(cropW) != null &&
        intValue(cropH) != null

    Text("HDMI", style = MaterialTheme.typography.titleLarge)
    HorizontalDivider()
    SwitchRow("Enabled", enabled) { enabled = it }
    OutlinedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = device,
        onValueChange = { device = it },
        label = { Text("Device") },
        singleLine = true,
    )
    OutlinedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = display,
        onValueChange = { display = it },
        label = { Text("Display") },
        singleLine = true,
    )
    NumberField("Rotation", rotation) { rotation = it }
    SwitchRow("Scaling", scaling) { scaling = it }
    SwitchRow("Crop enabled", cropEnabled) { cropEnabled = it }
    OutlinedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = cropMode,
        onValueChange = { cropMode = it },
        label = { Text("Crop mode") },
        singleLine = true,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        NumberField("Crop X", cropX, Modifier.weight(1f)) { cropX = it }
        NumberField("Crop Y", cropY, Modifier.weight(1f)) { cropY = it }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        NumberField("Crop width", cropW, Modifier.weight(1f)) { cropW = it }
        NumberField("Crop height", cropH, Modifier.weight(1f)) { cropH = it }
    }
    Button(
        modifier = Modifier.fillMaxWidth(),
        enabled = canSave,
        onClick = {
            onSave(
                settings.copy(
                    enabled = enabled,
                    device = device,
                    display = display,
                    rotation = intValue(rotation)!!,
                    scaling = scaling,
                    cropEnabled = cropEnabled,
                    cropMode = cropMode,
                    cropX = intValue(cropX)!!,
                    cropY = intValue(cropY)!!,
                    cropW = intValue(cropW)!!,
                    cropH = intValue(cropH)!!,
                )
            )
        },
    ) {
        Text(if (loading) "Saving…" else "Save HDMI settings")
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, modifier = Modifier.padding(top = 12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun NumberField(
    label: String,
    value: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        modifier = modifier,
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
    )
}
