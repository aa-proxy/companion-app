package com.github.deadknight.aaproxycompanion.ui.displayinjection

import android.os.Bundle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.service.apis.models.AuxInitialContentKeycodes
import com.github.deadknight.aaproxycompanion.service.apis.models.DISPLAY_TYPE_AUXILIARY
import com.github.deadknight.aaproxycompanion.service.apis.models.DisplayInjectionFrameRates
import com.github.deadknight.aaproxycompanion.service.apis.models.DisplayInjectionInsets
import com.github.deadknight.aaproxycompanion.service.apis.models.DisplayInjectionResolutions
import com.github.deadknight.aaproxycompanion.service.apis.models.DrmOutputProfile
import com.github.deadknight.aaproxycompanion.service.apis.models.InjectDisplayProfile
import com.github.deadknight.aaproxycompanion.service.apis.models.KEYCODE_NAVIGATION
import com.github.deadknight.aaproxycompanion.service.apis.models.defaultAuxProfile
import com.github.deadknight.aaproxycompanion.service.apis.models.defaultDrmOutputProfile
import com.github.deadknight.aaproxycompanion.service.apis.models.defaultClusterProfile
import com.github.deadknight.aaproxycompanion.service.apis.models.isAuxiliary
import com.github.deadknight.aaproxycompanion.ui.Destinations
import com.github.deadknight.aaproxycompanion.ui.navigate

@Composable
fun DisplayInjectionScreen(
    modifier: Modifier = Modifier,
    navController: NavController,
    viewModel: DisplayInjectionViewModel = viewModel()
) {
    viewModel.Init(navController)

    val enabled by viewModel.enabled.collectAsState().value
    val isLoading by viewModel.isLoading.collectAsState().value
    val error by viewModel.error.collectAsState().value
    val cluster by viewModel.cluster.collectAsState().value
    val mediaMap by viewModel.mediaMap.collectAsState()
    val auxiliaryDisplays = viewModel.auxiliaryDisplays.collectAsState().value
    val outputs = viewModel.outputs.collectAsState().value
    var editor by remember { mutableStateOf<InjectDisplayProfile?>(null) }
    var deleteTarget by remember { mutableStateOf<InjectDisplayProfile?>(null) }
    var outputEditor by remember { mutableStateOf<DrmOutputProfile?>(null) }
    var outputDeleteTarget by remember { mutableStateOf<DrmOutputProfile?>(null) }

    Box(modifier = Modifier
        .fillMaxSize()
        .padding(16.dp)) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                DisplayInjectionHeader(
                    isLoading = isLoading,
                    enabled = enabled,
                    error = error,
                    onRefresh = {
                        viewModel.getDisplayInjection()
                    },
                    onEnabledChange = { e ->
                        viewModel.setEnabled(e)
                    },
                )
            }

            item {
                ClusterCard(
                    cluster = cluster,
                    hasMedia = mediaMap.containsKey(cluster?.id),
                    onView = {
                        val media = mediaMap[it.id]
                        media?.let { m ->
                            val bundle = Bundle()
                            bundle.putParcelable(Destinations.MediaTap.Parameters.MEDIA_TAP.name, m)
                            navController.navigate(Destinations.MediaTap.route, bundle)
                        }
                    },
                    onAdd = { editor = defaultClusterProfile() },
                    onEdit = { editor = it },
                    onDelete = { deleteTarget = it },
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.auxilary_displays),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Button(
                        onClick = {
                            editor = defaultAuxProfile(auxiliaryDisplays.size + 1)
                        },
                    ) {
                        Text(stringResource(R.string.add_aux))
                    }
                }
            }

            if (auxiliaryDisplays.isEmpty()) {
                item {
                    EmptyAuxCard(onAdd = {
                        editor = defaultAuxProfile(1)
                    })
                }
            } else {
                items(auxiliaryDisplays, key = { it.id }) { display ->
                    DisplayCard(
                        title = display.name.ifBlank { display.id },
                        display = display,
                        hasMedia = mediaMap.containsKey(display.id),
                        onView = {
                            val media = mediaMap[display.id]
                            media?.let { m ->
                                val bundle = Bundle()
                                bundle.putParcelable(Destinations.MediaTap.Parameters.MEDIA_TAP.name, m)
                                navController.navigate(Destinations.MediaTap.route, bundle)
                            }
                        },
                        onEdit = { editor = display },
                        onDelete = { deleteTarget = display },
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.drm_outputs),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Button(onClick = { outputEditor = defaultDrmOutputProfile(outputs.size + 1) }) {
                        Text(stringResource(R.string.add_output))
                    }
                }
            }

            if (outputs.isEmpty()) {
                item {
                    Card {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(stringResource(R.string.no_drm_outputs))
                            Text(stringResource(R.string.add_drm_outputs_description))
                        }
                    }
                }
            } else {
                items(outputs, key = { it.id }) { output ->
                    DrmOutputCard(
                        output = output,
                        onEdit = { outputEditor = output },
                        onDelete = { outputDeleteTarget = output },
                    )
                }
            }
        }
    }

    editor?.let { profile ->
        DisplayEditorSheet(
            initial = profile,
            isNew = profile.id.isBlank(),
            onDismiss = { editor = null },
            onSave = {
                editor = null
                viewModel.save(it)
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.remove_x, target.name.ifBlank { target.id })) },
            text = { Text(stringResource(R.string.this_removes_injected_display_config)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteTarget = null
                        viewModel.delete(target.id)
                    },
                ) {
                    Text(stringResource(R.string.remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    outputEditor?.let { output ->
        DrmOutputEditorSheet(
            initial = output,
            onDismiss = { outputEditor = null },
            onSave = {
                outputEditor = null
                viewModel.saveOutput(it)
            },
        )
    }

    outputDeleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { outputDeleteTarget = null },
            title = { Text(stringResource(R.string.remove_x, target.id)) },
            text = { Text(stringResource(R.string.this_removes_drm_output_config)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        outputDeleteTarget = null
                        viewModel.deleteOutput(target.id)
                    },
                ) {
                    Text(stringResource(R.string.remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { outputDeleteTarget = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun DisplayInjectionHeader(
    isLoading: Boolean,
    enabled: Boolean,
    error: Boolean,
    onRefresh: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.display_injection),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.display_ids_are_assigned_auto),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (isLoading) {
                    CircularProgressIndicator()
                } else {
                    TextButton(onClick = onRefresh) { Text(stringResource(R.string.refresh)) }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(R.string.enabled))
                Switch(
                    checked = enabled,
                    onCheckedChange = onEnabledChange,
                    enabled = !isLoading,
                )
            }

            Text(
                text = stringResource(R.string.display_injection_rules),
                style = MaterialTheme.typography.bodySmall,
            )

            if (error) {
                Text(
                    text = stringResource(R.string.error),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun ClusterCard(
    cluster: InjectDisplayProfile?,
    hasMedia: Boolean,
    onView: (InjectDisplayProfile) -> Unit,
    onAdd: () -> Unit,
    onEdit: (InjectDisplayProfile) -> Unit,
    onDelete: (InjectDisplayProfile) -> Unit,
) {
    if (cluster == null) {
        Card {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.cluster_display), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.no_cluster_display_added))
                Button(onClick = onAdd) { Text(stringResource(R.string.add_cluster)) }
            }
        }
    } else {
        DisplayCard(
            title = stringResource(R.string.cluster_display),
            display = cluster,
            hasMedia = hasMedia,
            onView = { onView(cluster) },
            onEdit = { onEdit(cluster) },
            onDelete = { onDelete(cluster) },
        )
    }
}

@Composable
private fun EmptyAuxCard(onAdd: () -> Unit) {
    Card {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.no_auxilary_display))
            Text(stringResource(R.string.add_one_or_more_auxilary_displays))
            Button(onClick = onAdd) { Text(stringResource(R.string.add_aux)) }
        }
    }
}

@Composable
private fun DisplayCard(
    title: String,
    display: InjectDisplayProfile,
    hasMedia: Boolean,
    onView: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(display.id.ifBlank { "new" }, style = MaterialTheme.typography.bodySmall)
                }
                AssistChip(onClick = {}, label = { Text(if (display.enabled) stringResource(R.string.enabled) else stringResource(R.string.disabled)) })
            }

            Text(stringResource(R.string.type_x, display.displayType))
            Text(stringResource(R.string.resolution_x, display.codecResolution, display.frameRate))
            Text(stringResource(R.string.density_x_viewing_distance_x, display.density, display.viewingDistance))
            Text(stringResource(R.string.margins_x, display.widthMargin, display.heightMargin))
            Text("${stringResource(R.string.content_insets)}: ${display.contentInsets.summary()}")
            Text("${stringResource(R.string.stable_content_insets)}: ${display.stableContentInsets.summary()}")
            Text(stringResource(R.string.touch_x, if (display.inputTouchscreen) stringResource(R.string.enabled) else stringResource(R.string.disabled)))
            Text(stringResource(R.string.touch_area_x, display.touchWidth, display.touchHeight))
            if (display.isAuxiliary) {
                Text(stringResource(R.string.initial_content_x, display.initialContentKeycode ?: KEYCODE_NAVIGATION))
                Text(stringResource(R.string.input_source_x, stringResource(R.string.required)))
            } else {
                Text(stringResource(R.string.input_source_x, if (display.inputSource) stringResource(R.string.enabled) else stringResource(R.string.disabled)))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onEdit) { Text(stringResource(R.string.edit)) }
                TextButton(onClick = onDelete) { Text(stringResource(R.string.remove)) }
                Button(onClick = onView) { Text(stringResource(R.string.view)) }
            }
        }
    }
}

@Composable
private fun DrmOutputCard(
    output: DrmOutputProfile,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(output.id, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${output.device} · ${output.connector}", style = MaterialTheme.typography.bodySmall)
                }
                AssistChip(
                    onClick = {},
                    label = { Text(if (output.enabled) stringResource(R.string.enabled) else stringResource(R.string.disabled)) },
                )
            }
            Text(stringResource(R.string.output_display_x, output.display))
            Text(stringResource(R.string.output_geometry_x, output.rotation, output.scaling))
            Text(stringResource(R.string.output_crop_x, if (output.cropEnabled) "${output.cropMode} ${output.cropX},${output.cropY} ${output.cropW}×${output.cropH}" else stringResource(R.string.disabled)))
            val touchSummary = if (!output.touchEnabled) {
                stringResource(R.string.disabled)
            } else if (output.touchDevice.isBlank()) {
                stringResource(R.string.enabled)
            } else {
                output.touchDevice
            }
            Text(stringResource(R.string.output_touch_x, touchSummary))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onEdit) { Text(stringResource(R.string.edit)) }
                TextButton(onClick = onDelete) { Text(stringResource(R.string.remove)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DrmOutputEditorSheet(
    initial: DrmOutputProfile,
    onDismiss: () -> Unit,
    onSave: (DrmOutputProfile) -> Unit,
) {
    var id by remember(initial) { mutableStateOf(initial.id) }
    var enabled by remember(initial) { mutableStateOf(initial.enabled) }
    var device by remember(initial) { mutableStateOf(initial.device) }
    var connector by remember(initial) { mutableStateOf(initial.connector) }
    var display by remember(initial) { mutableStateOf(initial.display) }
    var rotation by remember(initial) { mutableStateOf(initial.rotation.toString()) }
    var scaling by remember(initial) { mutableStateOf(initial.scaling) }
    var cropEnabled by remember(initial) { mutableStateOf(initial.cropEnabled) }
    var cropMode by remember(initial) { mutableStateOf(initial.cropMode) }
    var cropX by remember(initial) { mutableStateOf(initial.cropX.toString()) }
    var cropY by remember(initial) { mutableStateOf(initial.cropY.toString()) }
    var cropW by remember(initial) { mutableStateOf(initial.cropW.toString()) }
    var cropH by remember(initial) { mutableStateOf(initial.cropH.toString()) }
    var touchEnabled by remember(initial) { mutableStateOf(initial.touchEnabled) }
    var touchDevice by remember(initial) { mutableStateOf(initial.touchDevice) }
    var touchWidth by remember(initial) { mutableStateOf(initial.touchWidth.toString()) }
    var touchHeight by remember(initial) { mutableStateOf(initial.touchHeight.toString()) }
    var touchRotation by remember(initial) { mutableStateOf(initial.touchRotation.toString()) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
            Text(stringResource(R.string.edit_x, initial.id), style = MaterialTheme.typography.titleLarge)
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(stringResource(R.string.enabled))
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                }
                item {
                    OutputTextField(stringResource(R.string.output_id), id) { id = it }
                }
                item {
                    OutputTextField(stringResource(R.string.drm_device), device) { device = it }
                }
                item {
                    OutputTextField(stringResource(R.string.connector), connector) { connector = it }
                }
                item {
                    OutputTextField(stringResource(R.string.output_display), display) { display = it }
                }
                item {
                    Text(stringResource(R.string.output_rotation), fontWeight = FontWeight.Bold)
                    ChoiceChips(
                        options = listOf("0", "90", "180", "270"),
                        selected = rotation,
                        onSelected = { rotation = it },
                    )
                }
                item {
                    SwitchRow(
                        label = stringResource(R.string.scaling),
                        checked = scaling,
                        onCheckedChange = { scaling = it },
                    )
                }
                item {
                    SwitchRow(
                        label = stringResource(R.string.crop_enabled),
                        checked = cropEnabled,
                        onCheckedChange = { cropEnabled = it },
                    )
                }
                item {
                    OutputTextField(stringResource(R.string.crop_mode), cropMode) { cropMode = it }
                }
                item {
                    NumberRow(
                        firstLabel = stringResource(R.string.crop_x),
                        firstValue = cropX,
                        onFirstChange = { cropX = it },
                        secondLabel = stringResource(R.string.crop_y),
                        secondValue = cropY,
                        onSecondChange = { cropY = it },
                    )
                }
                item {
                    NumberRow(
                        firstLabel = stringResource(R.string.crop_width),
                        firstValue = cropW,
                        onFirstChange = { cropW = it },
                        secondLabel = stringResource(R.string.crop_height),
                        secondValue = cropH,
                        onSecondChange = { cropH = it },
                    )
                }
                item {
                    SwitchRow(
                        label = stringResource(R.string.touch_enabled),
                        checked = touchEnabled,
                        onCheckedChange = { touchEnabled = it },
                    )
                }
                item {
                    OutputTextField(stringResource(R.string.touch_device), touchDevice) { touchDevice = it }
                }
                item {
                    NumberRow(
                        firstLabel = stringResource(R.string.touch_width),
                        firstValue = touchWidth,
                        onFirstChange = { touchWidth = it },
                        secondLabel = stringResource(R.string.touch_height),
                        secondValue = touchHeight,
                        onSecondChange = { touchHeight = it },
                    )
                }
                item {
                    OutputTextField(stringResource(R.string.touch_rotation), touchRotation) {
                        touchRotation = it.filter(Char::isDigit)
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                TextButton(
                    enabled = id.isNotBlank(),
                    onClick = {
                        onSave(
                            initial.copy(
                                id = id.trim(),
                                enabled = enabled,
                                device = device.trim(),
                                connector = connector.trim(),
                                display = display.trim(),
                                rotation = rotation.toIntOrNull() ?: 0,
                                scaling = scaling,
                                cropEnabled = cropEnabled,
                                cropMode = cropMode.trim(),
                                cropX = cropX.toIntOrNull() ?: 0,
                                cropY = cropY.toIntOrNull() ?: 0,
                                cropW = cropW.toIntOrNull() ?: 0,
                                cropH = cropH.toIntOrNull() ?: 0,
                                touchEnabled = touchEnabled,
                                touchDevice = touchDevice.trim(),
                                touchWidth = touchWidth.toIntOrNull() ?: 1280,
                                touchHeight = touchHeight.toIntOrNull() ?: 720,
                                touchRotation = touchRotation.toIntOrNull() ?: 0,
                            ),
                        )
                    },
                ) {
                    Text(stringResource(R.string.save))
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun OutputTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
    )
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DisplayEditorSheet(
    initial: InjectDisplayProfile,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (InjectDisplayProfile) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial.name) }
    var enabled by remember(initial) { mutableStateOf(initial.enabled) }
    var codecResolution by remember(initial) { mutableStateOf(initial.codecResolution) }
    var frameRate by remember(initial) { mutableStateOf(initial.frameRate) }
    var initialContentKeycode by remember(initial) {
        mutableStateOf(initial.initialContentKeycode ?: KEYCODE_NAVIGATION)
    }
    var widthMargin by remember(initial) { mutableStateOf(initial.widthMargin.toString()) }
    var heightMargin by remember(initial) { mutableStateOf(initial.heightMargin.toString()) }
    val contentInsets = rememberDisplayInsetsDraft(initial.contentInsets)
    val stableContentInsets = rememberDisplayInsetsDraft(initial.stableContentInsets)
    var stableSameAsContent by remember(initial) {
        mutableStateOf(initial.stableContentInsets == null || initial.stableContentInsets == initial.contentInsets)
    }
    var density by remember(initial) { mutableStateOf(initial.density.toString()) }
    var viewingDistance by remember(initial) { mutableStateOf(initial.viewingDistance.toString()) }
    var touchWidth by remember(initial) { mutableStateOf(initial.touchWidth.toString()) }
    var touchHeight by remember(initial) { mutableStateOf(initial.touchHeight.toString()) }
    var inputTouchscreen by remember(initial) { mutableStateOf(initial.inputTouchscreen) }
    var inputSource by remember(initial) { mutableStateOf(initial.inputSource) }

    val isAux = initial.displayType == DISPLAY_TYPE_AUXILIARY
    val title = if (isNew) {
        if (isAux) stringResource(R.string.add_aux_display) else stringResource(R.string.add_cluster_display)
    } else {
        stringResource(R.string.edit_x, initial.name.ifBlank { initial.id })
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier.padding(8.dp)
        ) {
            Text(title)
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(stringResource(R.string.enabled))
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                }
                item {
                    OutlinedTextField(
                        modifier = Modifier.fillMaxWidth(),
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.name)) },
                        singleLine = true,
                    )
                }
                item {
                    Text(stringResource(R.string.resolution), fontWeight = FontWeight.Bold)
                    ChoiceChips(
                        options = DisplayInjectionResolutions,
                        selected = codecResolution,
                        onSelected = { codecResolution = it },
                    )
                }
                item {
                    Text(stringResource(R.string.frame_rate), fontWeight = FontWeight.Bold)
                    ChoiceChips(
                        options = DisplayInjectionFrameRates,
                        selected = frameRate,
                        onSelected = { frameRate = it },
                    )
                }
                if (isAux) {
                    item {
                        Text(
                            stringResource(R.string.initial_content_keycode),
                            fontWeight = FontWeight.Bold
                        )
                        ChoiceChips(
                            options = AuxInitialContentKeycodes,
                            selected = initialContentKeycode,
                            onSelected = { initialContentKeycode = it },
                        )
                    }
                }
                item {
                    NumberRow(
                        firstLabel = stringResource(R.string.width_margin),
                        firstValue = widthMargin,
                        onFirstChange = { widthMargin = it },
                        secondLabel = stringResource(R.string.height_margin),
                        secondValue = heightMargin,
                        onSecondChange = { heightMargin = it },
                    )
                }
                item {
                    InjectionInsetsEditor(
                        title = stringResource(R.string.content_insets),
                        state = contentInsets,
                    )
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = stableSameAsContent,
                            onCheckedChange = { stableSameAsContent = it == true },
                        )
                        Text(stringResource(R.string.keep_stable_same_as_content))
                    }
                }
                if (!stableSameAsContent) {
                    item {
                        InjectionInsetsEditor(
                            title = stringResource(R.string.stable_content_insets),
                            state = stableContentInsets,
                        )
                    }
                }
                item {
                    NumberRow(
                        firstLabel = stringResource(R.string.density),
                        firstValue = density,
                        onFirstChange = { density = it },
                        secondLabel = stringResource(R.string.viewing_distance),
                        secondValue = viewingDistance,
                        onSecondChange = { viewingDistance = it },
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.touch))
                        }
                        Switch(
                            checked = inputTouchscreen,
                            onCheckedChange = { inputTouchscreen = it }
                        )
                    }
                }
                item {
                    NumberRow(
                        firstLabel = stringResource(R.string.touch_width),
                        firstValue = touchWidth,
                        onFirstChange = { touchWidth = it },
                        secondLabel = stringResource(R.string.touch_height),
                        secondValue = touchHeight,
                        onSecondChange = { touchHeight = it },
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.input_source))
                            Text(
                                text = if (isAux) stringResource(R.string.required_for_aux) else stringResource(
                                    R.string.optional_for_cluster
                                ),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Switch(
                            checked = if (isAux) true else inputSource,
                            onCheckedChange = { inputSource = it },
                            enabled = !isAux,
                        )
                    }
                }
                item { Spacer(modifier = Modifier.height(4.dp)) }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                TextButton(
                    onClick = {
                        onSave(
                            initial.copy(
                                name = name.ifBlank { initial.name },
                                enabled = enabled,
                                codecResolution = codecResolution,
                                frameRate = frameRate,
                                initialContentKeycode = if (isAux) initialContentKeycode else null,
                                widthMargin = widthMargin.toIntOrNull() ?: 0,
                                heightMargin = heightMargin.toIntOrNull() ?: 0,
                                contentInsets = contentInsets.toInsetsOrNull(),
                                stableContentInsets = if (stableSameAsContent) {
                                    contentInsets.toInsetsOrNull()
                                } else {
                                    stableContentInsets.toInsetsOrNull()
                                },
                                density = density.toIntOrNull() ?: 160,
                                viewingDistance = viewingDistance.toIntOrNull() ?: 300,
                                touchWidth = touchWidth.toIntOrNull() ?: 1280,
                                touchHeight = touchHeight.toIntOrNull() ?: 720,
                                inputTouchscreen = inputTouchscreen,
                                inputSource = if (isAux) true else inputSource,
                            )
                        )
                    },
                ) {
                    Text(stringResource(R.string.save))
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}


@Composable
private fun InjectionInsetsEditor(
    title: String,
    state: DisplayInjectionInsetsDraftState,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontWeight = FontWeight.Bold)
        NumberRow(
            firstLabel = stringResource(R.string.left),
            firstValue = state.left,
            onFirstChange = { state.left = it },
            secondLabel = stringResource(R.string.right),
            secondValue = state.right,
            onSecondChange = { state.right = it },
        )
        NumberRow(
            firstLabel = stringResource(R.string.top),
            firstValue = state.top,
            onFirstChange = { state.top = it },
            secondLabel = stringResource(R.string.bottom),
            secondValue = state.bottom,
            onSecondChange = { state.bottom = it },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceChips(
    options: List<String>,
    selected: String,
    onSelected: (String) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelected(option) },
                label = { Text(option.removePrefix("VIDEO_").removePrefix("KEYCODE_")) },
            )
        }
    }
}

@Composable
private fun NumberRow(
    firstLabel: String,
    firstValue: String,
    onFirstChange: (String) -> Unit,
    secondLabel: String,
    secondValue: String,
    onSecondChange: (String) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            modifier = Modifier.weight(1f),
            value = firstValue,
            onValueChange = { onFirstChange(it.filter { ch -> ch.isDigit() || ch == '-' }) },
            label = { Text(firstLabel) },
            singleLine = true,
        )
        OutlinedTextField(
            modifier = Modifier.weight(1f),
            value = secondValue,
            onValueChange = { onSecondChange(it.filter { ch -> ch.isDigit() || ch == '-' }) },
            label = { Text(secondLabel) },
            singleLine = true,
        )
    }
}

private class DisplayInjectionInsetsDraftState(value: DisplayInjectionInsets?) {
    var top by mutableStateOf(value?.top?.toString().orEmpty())
    var bottom by mutableStateOf(value?.bottom?.toString().orEmpty())
    var left by mutableStateOf(value?.left?.toString().orEmpty())
    var right by mutableStateOf(value?.right?.toString().orEmpty())

    fun toInsetsOrNull(): DisplayInjectionInsets? {
        val topValue = top.toIntOrNull()
        val bottomValue = bottom.toIntOrNull()
        val leftValue = left.toIntOrNull()
        val rightValue = right.toIntOrNull()
        if (topValue == null && bottomValue == null && leftValue == null && rightValue == null) {
            return null
        }
        return DisplayInjectionInsets(
            top = topValue,
            bottom = bottomValue,
            left = leftValue,
            right = rightValue,
        )
    }
}

@Composable
private fun rememberDisplayInsetsDraft(value: DisplayInjectionInsets?): DisplayInjectionInsetsDraftState = remember(value) {
    DisplayInjectionInsetsDraftState(value)
}

private fun DisplayInjectionInsets?.summary(): String {
    val value = this ?: return "L0 R0 T0 B0"
    return "L${value.leftOrZero()} R${value.rightOrZero()} T${value.topOrZero()} B${value.bottomOrZero()}"
}
