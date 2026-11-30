package com.github.deadknight.aaproxycompanion.ui.sdruiprofiles

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.service.apis.models.SdrUiCurrentDto
import com.github.deadknight.aaproxycompanion.service.apis.models.SdrUiDisplayProfileDto
import com.github.deadknight.aaproxycompanion.service.apis.models.SdrUiInsetsDto
import com.github.deadknight.aaproxycompanion.service.apis.models.SdrUiPhoneProfileDto
import com.github.deadknight.aaproxycompanion.service.apis.models.SdrUiProfilesFileDto
import com.github.deadknight.aaproxycompanion.service.apis.models.SdrUiVehicleInfoDto
import com.github.deadknight.aaproxycompanion.service.apis.models.SdrUiVehicleProfileDto
import com.github.deadknight.aaproxycompanion.service.apis.models.SdrUiVideoConfigProfileDto
import com.github.deadknight.aaproxycompanion.service.apis.models.bottomOrZeroSafe
import com.github.deadknight.aaproxycompanion.service.apis.models.derivedHeightMargin
import com.github.deadknight.aaproxycompanion.service.apis.models.derivedWidthMargin
import com.github.deadknight.aaproxycompanion.service.apis.models.leftOrZeroSafe
import com.github.deadknight.aaproxycompanion.service.apis.models.resolutionSize
import com.github.deadknight.aaproxycompanion.service.apis.models.rightOrZeroSafe
import com.github.deadknight.aaproxycompanion.service.apis.models.topOrZeroSafe

private data class EditTarget(
    val phoneId: String?,
    val displayIndex: Int,
    val videoIndex: Int,
)

@Composable
fun SdrUiProfilesScreen(modifier: Modifier, navController: NavController, sdrProfilesUiViewModel: SdrUiProfilesViewModel = viewModel()) {
    sdrProfilesUiViewModel.Init(navController)

    val profiles by sdrProfilesUiViewModel.profiles.collectAsStateWithLifecycle().value
    val current by sdrProfilesUiViewModel.current.collectAsStateWithLifecycle().value
    var selectedVehicleId by sdrProfilesUiViewModel.selectedVehicleId.collectAsStateWithLifecycle().value
    val isLoading by sdrProfilesUiViewModel.isLoading.collectAsStateWithLifecycle().value
    val error by sdrProfilesUiViewModel.error.collectAsStateWithLifecycle().value

    val selectedVehicle = profiles?.vehicles?.firstOrNull { it.id == selectedVehicleId }


    Box(
        modifier = Modifier
            .fillMaxSize(),
    ) {
        when {
            selectedVehicle != null -> SdrUiVehicleDetailScreen(
                vehicle = selectedVehicle,
                current = current?.takeIf { it.vehicleId == selectedVehicle.id },
                onSaveVehicle = { updated ->
                    sdrProfilesUiViewModel.updateProfile(updated)
                },
                onDeleteVehicle = {
                    sdrProfilesUiViewModel.deleteProfile()
                },
            )

            else -> SdrUiVehicleListScreen(
                profiles = profiles,
                current = current,
                loading = isLoading,
                error = error,
                onOpenVehicle = { selectedVehicleId = it },
            )
        }
    }
}

@Composable
private fun SdrUiVehicleListScreen(
    profiles: SdrUiProfilesFileDto?,
    current: SdrUiCurrentDto?,
    loading: Boolean,
    error: String?,
    onOpenVehicle: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SdrUiCurrentCard(current = current, profiles = profiles)
        }
        if (error != null) {
            item { ErrorCard(error) }
        }
        if (loading && profiles == null) {
            item { Text(stringResource(R.string.loading_sdr_ui_profiles)) }
        }
        val vehicles = profiles?.vehicles.orEmpty()
        if (!loading && vehicles.isEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.no_vehicle_profiles_yet), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.connect_to_headunit_once),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
        items(vehicles, key = { it.id }) { vehicle ->
            SdrUiVehicleCard(
                vehicle = vehicle,
                isCurrent = current?.vehicleId == vehicle.id,
                onOpen = { onOpenVehicle(vehicle.id) },
            )
        }
    }
}

@Composable
private fun SdrUiCurrentCard(
    current: SdrUiCurrentDto?,
    profiles: SdrUiProfilesFileDto?,
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.currently_connected), style = MaterialTheme.typography.titleMedium)
            if (current == null) {
                Text(stringResource(R.string.no_sdr_ui_has_been_captured))
            } else {
                Text(current.vehicleName.ifBlank { current.vehicleId }, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.phone_semicolon, current.phone?.name ?: stringResource(R.string.unknown)))
                Text(stringResource(R.string.detected_at_semicolon, current.detectedAt))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusChip(stringResource(R.string.global), current.globalEnabled)
                    StatusChip(stringResource(R.string.file), current.fileEnabled)
                    StatusChip(stringResource(R.string.vehicle), current.vehicleProfileEnabled)
                    StatusChip(stringResource(R.string.phone), current.phoneProfileEnabled)
                    StatusChip(stringResource(R.string.patch_applied), current.patchApplied)
                }
                Text(
                    stringResource(R.string.profile_file_semicolon, current.profileFile.ifBlank { profiles?.vehicles?.size?.let { stringResource(R.string.x_vehicles, it) } ?: stringResource(R.string.unknown) }),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun SdrUiVehicleCard(
    vehicle: SdrUiVehicleProfileDto,
    isCurrent: Boolean,
    onOpen: () -> Unit,
) {
    ElevatedCard(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(text = vehicle.name.ifBlank { vehicle.id }, style = MaterialTheme.typography.titleMedium)
                    Text(vehicle.subtitle(), style = MaterialTheme.typography.bodyMedium)
                }
                StatusChip(if (vehicle.enabled) stringResource(R.string.enabled) else stringResource(R.string.disabled), vehicle.enabled)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AssistChip(
                    onClick = onOpen,
                    label = { Text(stringResource(R.string.displays_semicolon, vehicle.displays.size)) },
                )

                AssistChip(
                    onClick = onOpen,
                    label = {
                        Text(
                            stringResource(
                                R.string.video_configs_semicolon,
                                vehicle.displays.sumOf { it.videoConfigs.size },
                            ),
                        )
                    },
                )

                if (vehicle.phones.isNotEmpty()) {
                    AssistChip(
                        onClick = onOpen,
                        label = { Text(stringResource(R.string.phones_semicolon, vehicle.phones.size)) },
                    )
                }

                if (isCurrent) {
                    AssistChip(
                        onClick = onOpen,
                        label = { Text(stringResource(R.string.current)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SdrUiVehicleDetailScreen(
    vehicle: SdrUiVehicleProfileDto,
    current: SdrUiCurrentDto?,
    onSaveVehicle: (SdrUiVehicleProfileDto) -> Unit,
    onDeleteVehicle: () -> Unit,
) {
    var selectedPhoneId by remember(vehicle.id) { mutableStateOf<String?>(null) }
    var editTarget by remember { mutableStateOf<EditTarget?>(null) }
    var helpConfig by remember { mutableStateOf<SdrUiVideoConfigProfileDto?>(null) }

    val selectedPhone = vehicle.phones.firstOrNull { it.id == selectedPhoneId }
    val targetDisplays = selectedPhone?.displays ?: vehicle.displays

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.vehicle_profile), style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (vehicle.enabled) {
                                    stringResource(R.string.applied_to_all_phones)

                                } else {
                                    stringResource(R.string.saved_but_not_applied)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Switch(
                            checked = vehicle.enabled,
                            onCheckedChange = { onSaveVehicle(vehicle.copy(enabled = it)) },
                        )
                    }
                    current?.let {
                        HorizontalDivider()
                        Text(stringResource(R.string.patch_applied_semicolon,
                            if (it.patchApplied) stringResource(R.string.yes_patch_count, it.patchCount) else stringResource(R.string.no)))
                    }
                    VehicleInfoGrid(vehicle.info)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onDeleteVehicle) {
                            Icon(Icons.Filled.Delete, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.delete_profile))
                        }
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.edit_target), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.edit_target_description))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedPhoneId == null,
                            onClick = { selectedPhoneId = null },
                            label = { Text(stringResource(R.string.vehicle_default)) },
                        )
                        vehicle.phones.forEach { phone ->
                            FilterChip(
                                selected = selectedPhoneId == phone.id,
                                onClick = { selectedPhoneId = phone.id },
                                label = { Text(phone.name.ifBlank { phone.id }) },
                            )
                        }
                    }
                    selectedPhone?.let { phone ->
                        HorizontalDivider()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(phone.name.ifBlank { phone.id }, fontWeight = FontWeight.SemiBold)
                                Text(phone.info.btMacMasked ?: stringResource(R.string.bluetooth_mac_hidden))
                            }
                            Switch(
                                checked = phone.enabled,
                                onCheckedChange = { enabled ->
                                    onSaveVehicle(vehicle.withUpdatedPhone(phone.copy(enabled = enabled)))
                                },
                            )
                        }
                        if (phone.displays.isEmpty()) {
                            Text(stringResource(R.string.empty_phone_override_description))
                            Button(
                                onClick = {
                                    onSaveVehicle(
                                        vehicle.withUpdatedPhone(
                                            phone.copy(enabled = true, displays = vehicle.displays),
                                        ),
                                    )
                                },
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.copy_vehicle_values))
                            }
                        }
                    }
                }
            }
        }

        if (targetDisplays.isEmpty()) {
            item { Text(stringResource(R.string.no_display_video_config_values)) }
        }

        targetDisplays.forEachIndexed { displayIndex, display ->
            item(key = "display-${selectedPhoneId ?: "vehicle"}-$displayIndex") {
                SdrUiDisplayCard(
                    display = display,
                    onEditVideo = { videoIndex -> editTarget = EditTarget(selectedPhoneId, displayIndex, videoIndex) },
                    onShowHelp = { config -> helpConfig = config },
                )
            }
        }
    }

    val target = editTarget
    if (target != null) {
        val display = targetDisplays.getOrNull(target.displayIndex)
        val config = display?.videoConfigs?.getOrNull(target.videoIndex)
        if (config != null) {
            SdrUiVideoConfigEditSheet(
                config = config,
                onDismiss = { editTarget = null },
                onSave = { updatedConfig ->
                    val updatedVehicle = vehicle.withUpdatedVideoConfig(target, updatedConfig)
                    onSaveVehicle(updatedVehicle)
                    editTarget = null
                },
                onShowHelp = { helpConfig = config },
            )
        }
    }

    helpConfig?.let { config ->
        SdrUiInsetsHelpSheet(
            config = config,
            onDismiss = { helpConfig = null },
        )
    }
}

@Composable
private fun SdrUiDisplayCard(
    display: SdrUiDisplayProfileDto,
    onEditVideo: (Int) -> Unit,
    onShowHelp: (SdrUiVideoConfigProfileDto) -> Unit,
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val displayTitle = if (display.displayType.isBlank()) stringResource(R.string.display) else display.displayType
            Text(displayTitle, style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(
                    R.string.service_display_id,
                    display.serviceId?.toString() ?: stringResource(R.string.unknown),
                    display.displayId,
                ),
            )
            display.videoConfigs.forEachIndexed { index, config ->
                HorizontalDivider()
                SdrUiVideoConfigSummary(
                    config = config,
                    onEdit = { onEditVideo(index) },
                    onShowHelp = { onShowHelp(config) },
                )
            }
        }
    }
}

@Composable
private fun SdrUiVideoConfigSummary(
    config: SdrUiVideoConfigProfileDto,
    onEdit: () -> Unit,
    onShowHelp: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(config.codecResolution, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(
                        R.string.video_codec_density,
                        config.videoCodecType ?: stringResource(R.string.codec_unknown),
                        config.density?.toString() ?: stringResource(R.string.missing_value),
                        config.realDensity?.toString() ?: stringResource(R.string.missing_value),
                    ),
                )
            }
            StatusChip(if (config.enabled) stringResource(R.string.enabled) else stringResource(R.string.disabled), config.enabled)
        }
        InsetsSummaryRow(stringResource(R.string.margins), config.margins)
        InsetsSummaryRow(stringResource(R.string.content), config.contentInsets)
        InsetsSummaryRow(stringResource(R.string.stable), config.stableContentInsets)
        Text(
            stringResource(R.string.derived_margins, config.derivedWidthMargin(), config.derivedHeightMargin()),
            style = MaterialTheme.typography.bodySmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onEdit) {
                Icon(Icons.Filled.Edit, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.edit))
            }
            TextButton(onClick = onShowHelp) {
                Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.what_do_these_mean))
            }
        }
    }
}

@Composable
private fun InsetsSummaryRow(
    title: String,
    value: SdrUiInsetsDto?,
) {
    Text(
        stringResource(
            R.string.insets_summary,
            title,
            value.leftOrZeroSafe(),
            value.rightOrZeroSafe(),
            value.topOrZeroSafe(),
            value.bottomOrZeroSafe(),
        ),
        style = MaterialTheme.typography.bodyMedium,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SdrUiVideoConfigEditSheet(
    config: SdrUiVideoConfigProfileDto,
    onDismiss: () -> Unit,
    onSave: (SdrUiVideoConfigProfileDto) -> Unit,
    onShowHelp: () -> Unit,
) {
    var enabled by remember(config) { mutableStateOf(config.enabled) }
    var density by remember(config) { mutableStateOf(config.density?.toString().orEmpty()) }
    var realDensity by remember(config) { mutableStateOf(config.realDensity?.toString().orEmpty()) }
    val margins = rememberInsetsDraft(config.margins)
    val content = rememberInsetsDraft(config.contentInsets)
    val stable = rememberInsetsDraft(config.stableContentInsets)
    var stableSameAsContent by remember(config) {
        mutableStateOf(config.stableContentInsets.normalized() == config.contentInsets.normalized())
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(config.codecResolution, style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.change_only_values_description))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.apply_this_video_config), fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.disabled_configs_ignored))
                }
                Switch(checked = enabled, onCheckedChange = { enabled = it })
            }

            SdrUiLayoutDiagram(config = config)

            InsetsEditor(
                title = stringResource(R.string.margins),
                description = stringResource(R.string.margins_description),
                state = margins,
            )
            InsetsEditor(
                title = stringResource(R.string.content_insets),
                description = stringResource(R.string.content_insets_description),
                state = content,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = stableSameAsContent, onCheckedChange = { stableSameAsContent = it })
                Text(stringResource(R.string.keep_stable_same_as_content))
            }
            if (!stableSameAsContent) {
                InsetsEditor(
                    title = stringResource(R.string.stable_content_insets),
                    description = stringResource(R.string.stable_content_insets_description),
                    state = stable,
                )
            }

            ElevatedCard(colors = CardDefaults.elevatedCardColors()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.advanced_scaling), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.density_description))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        NumberField(stringResource(R.string.density), density, { density = it }, Modifier.weight(1f))
                        NumberField(stringResource(R.string.real_density), realDensity, { realDensity = it }, Modifier.weight(1f))
                    }
                }
            }

            ReadOnlyVideoInfo(config)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(onClick = onShowHelp) {
                    Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.help))
                }
                OutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                Button(
                    onClick = {
                        val contentInsets = content.toDto()
                        onSave(
                            config.copy(
                                enabled = enabled,
                                density = density.toIntOrNull(),
                                realDensity = realDensity.toIntOrNull(),
                                margins = margins.toDto(),
                                contentInsets = contentInsets,
                                stableContentInsets = if (stableSameAsContent) contentInsets else stable.toDto(),
                            ),
                        )
                    },
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.save))
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SdrUiInsetsHelpSheet(
    config: SdrUiVideoConfigProfileDto,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.understanding_layout_values), style = MaterialTheme.typography.titleLarge)
            SdrUiLayoutDiagram(config = config)
            ExplanationCard(
                title = stringResource(R.string.margins),
                body = stringResource(R.string.help_margins_body),
                practical = stringResource(R.string.help_margins_practical),
            )
            ExplanationCard(
                title = stringResource(R.string.content_insets),
                body = stringResource(R.string.help_content_body),
                practical = stringResource(R.string.help_content_practical),
            )
            ExplanationCard(
                title = stringResource(R.string.stable_content_insets),
                body = stringResource(R.string.help_stable_body),
                practical = stringResource(R.string.help_stable_practical),
            )
            ExplanationCard(
                title = stringResource(R.string.warning),
                body = stringResource(R.string.help_warning_body),
                practical = stringResource(R.string.help_warning_practical),
            )
            Button(modifier = Modifier.fillMaxWidth(), onClick = onDismiss) { Text(stringResource(R.string.got_it)) }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
fun SdrLayoutPreviewCard(
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.layout_preview),
            style = MaterialTheme.typography.titleMedium,
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            tonalElevation = 1.dp,
            shape = RoundedCornerShape(20.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .padding(16.dp),
            ) {
                PreviewLayer(
                    modifier = Modifier.fillMaxSize(),
                    label = stringResource(R.string.full_video_frame),
                    borderColor = MaterialTheme.colorScheme.outline,
                    fillColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                    labelColor = MaterialTheme.colorScheme.surfaceVariant,
                    labelContentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    PreviewLayer(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 26.dp, vertical = 18.dp),
                        label = stringResource(R.string.after_margins),
                        borderColor = MaterialTheme.colorScheme.primary,
                        fillColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                        labelColor = MaterialTheme.colorScheme.primaryContainer,
                        labelContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        PreviewLayer(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            label = stringResource(R.string.safe_app_content),
                            borderColor = MaterialTheme.colorScheme.tertiary,
                            fillColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.08f),
                            labelColor = MaterialTheme.colorScheme.tertiaryContainer,
                            labelContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            centerText = stringResource(R.string.app_content_area),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewLayer(
    modifier: Modifier = Modifier,
    label: String,
    borderColor: Color,
    fillColor: Color,
    labelColor: Color,
    labelContentColor: Color,
    centerText: String? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(18.dp))
                .background(fillColor)
                .border(
                    border = BorderStroke(1.dp, borderColor),
                    shape = RoundedCornerShape(18.dp),
                ),
        )

        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 2.dp, top = 0.dp),
            shape = RoundedCornerShape(999.dp),
            color = labelColor,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Text(
                text = label,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                fontSize = 10.sp,
                style = MaterialTheme.typography.labelSmall,
                color = labelContentColor,
            )
        }

        if (centerText != null) {
            Text(
                text = centerText,
                modifier = Modifier.align(Alignment.Center),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(6.dp),
            content = content,
        )
    }
}

@Composable
private fun SdrUiLayoutDiagram(config: SdrUiVideoConfigProfileDto) {
    val margins = config.margins
    val content = config.contentInsets
    val size = config.resolutionSize()
    val derivedWidth = config.derivedWidthMargin()
    val derivedHeight = config.derivedHeightMargin()
    val effectiveWidth = size?.first?.minus(derivedWidth)?.coerceAtLeast(0)
    val effectiveHeight = size?.second?.minus(derivedHeight)?.coerceAtLeast(0)

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SdrLayoutPreviewCard()
            Text(
                if (size != null) {
                    stringResource(R.string.video_with_size, config.codecResolution, size.first, size.second)
                } else {
                    stringResource(R.string.video_without_size, config.codecResolution)
                },
            )
            Text(
                stringResource(
                    R.string.margins_values,
                    margins.leftOrZeroSafe(),
                    margins.rightOrZeroSafe(),
                    margins.topOrZeroSafe(),
                    margins.bottomOrZeroSafe(),
                ),
            )
            Text(
                stringResource(
                    R.string.content_insets_values,
                    content.leftOrZeroSafe(),
                    content.rightOrZeroSafe(),
                    content.topOrZeroSafe(),
                    content.bottomOrZeroSafe(),
                ),
            )
            Text(stringResource(R.string.derived_width_height_margin, derivedWidth, derivedHeight))
            if (effectiveWidth != null && effectiveHeight != null) {
                Text(stringResource(R.string.effective_area_after_margins, effectiveWidth, effectiveHeight))
            }
        }
    }
}

@Composable
private fun InsetsEditor(
    title: String,
    description: String,
    state: InsetsDraftState,
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumberField(stringResource(R.string.left), state.left, { state.left = it }, Modifier.weight(1f))
                NumberField(stringResource(R.string.right), state.right, { state.right = it }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumberField(stringResource(R.string.top), state.top, { state.top = it }, Modifier.weight(1f))
                NumberField(stringResource(R.string.bottom), state.bottom, { state.bottom = it }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NumberField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input -> onChange(input.filter { it.isDigit() }) },
        modifier = modifier,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

@Composable
private fun ReadOnlyVideoInfo(config: SdrUiVideoConfigProfileDto) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.read_only_video_info), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.resolution_value, config.codecResolution))
            Text(stringResource(R.string.codec_value, config.videoCodecType ?: stringResource(R.string.unknown)))
            Text(stringResource(R.string.derived_width_margin_value, config.derivedWidthMargin()))
            Text(stringResource(R.string.derived_height_margin_value, config.derivedHeightMargin()))
        }
    }
}

@Composable
private fun ExplanationCard(
    title: String,
    body: String,
    practical: String,
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body)
            Text(practical, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun VehicleInfoGrid(info: SdrUiVehicleInfoDto) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        InfoLine(stringResource(R.string.make), info.make)
        InfoLine(stringResource(R.string.model), info.model)
        InfoLine(stringResource(R.string.year), info.year)
        InfoLine(stringResource(R.string.display), info.displayName)
        InfoLine(stringResource(R.string.driver_position), info.driverPosition)
        InfoLine(stringResource(R.string.head_unit), listOfNotNull(info.headUnitMake, info.headUnitModel).joinToString(" ").ifBlank { null })
        InfoLine(stringResource(R.string.software), listOfNotNull(info.headUnitSoftwareVersion, info.headUnitSoftwareBuild).joinToString(" / ").ifBlank { null })
    }
}

@Composable
private fun InfoLine(label: String, value: String?) {
    if (!value.isNullOrBlank()) {
        Text(stringResource(R.string.label_value, label, value), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun StatusChip(label: String, active: Boolean) {
    AssistChip(
        onClick = {},
        label = { Text(label) },
        border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
    )
}

@Composable
private fun ErrorCard(error: String) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.error), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(error)
        }
    }
}

private class InsetsDraftState(value: SdrUiInsetsDto?) {
    var top by mutableStateOf(value?.top?.toString().orEmpty())
    var bottom by mutableStateOf(value?.bottom?.toString().orEmpty())
    var left by mutableStateOf(value?.left?.toString().orEmpty())
    var right by mutableStateOf(value?.right?.toString().orEmpty())

    fun toDto(): SdrUiInsetsDto = SdrUiInsetsDto(
        top = top.toIntOrNull(),
        bottom = bottom.toIntOrNull(),
        left = left.toIntOrNull(),
        right = right.toIntOrNull(),
    )
}

@Composable
private fun rememberInsetsDraft(value: SdrUiInsetsDto?): InsetsDraftState = remember(value) {
    InsetsDraftState(value)
}

private fun SdrUiInsetsDto?.normalized(): SdrUiInsetsDto = SdrUiInsetsDto(
    top = this?.top ?: 0,
    bottom = this?.bottom ?: 0,
    left = this?.left ?: 0,
    right = this?.right ?: 0,
)

private fun SdrUiVehicleProfileDto.subtitle(): String = listOfNotNull(
    info.make,
    info.model,
    info.year,
    info.displayName,
    info.headUnitMake,
    info.headUnitModel,
).joinToString(" · ").ifBlank { id }

private fun SdrUiVehicleProfileDto.withUpdatedPhone(phone: SdrUiPhoneProfileDto): SdrUiVehicleProfileDto = copy(
    phones = phones.map { if (it.id == phone.id) phone else it },
)

private fun SdrUiVehicleProfileDto.withUpdatedVideoConfig(
    target: EditTarget,
    updatedConfig: SdrUiVideoConfigProfileDto,
): SdrUiVehicleProfileDto {
    return if (target.phoneId == null) {
        copy(displays = displays.withUpdatedVideo(target.displayIndex, target.videoIndex, updatedConfig))
    } else {
        copy(
            phones = phones.map { phone ->
                if (phone.id == target.phoneId) {
                    phone.copy(displays = phone.displays.withUpdatedVideo(target.displayIndex, target.videoIndex, updatedConfig))
                } else {
                    phone
                }
            },
        )
    }
}

private fun List<SdrUiDisplayProfileDto>.withUpdatedVideo(
    displayIndex: Int,
    videoIndex: Int,
    updatedConfig: SdrUiVideoConfigProfileDto,
): List<SdrUiDisplayProfileDto> = mapIndexed { dIndex, display ->
    if (dIndex != displayIndex) {
        display
    } else {
        display.copy(
            videoConfigs = display.videoConfigs.mapIndexed { vIndex, config ->
                if (vIndex == videoIndex) updatedConfig else config
            },
        )
    }
}
