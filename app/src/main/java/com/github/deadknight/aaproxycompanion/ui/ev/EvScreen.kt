package com.github.deadknight.aaproxycompanion.ui.ev

import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ThumbUpOffAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.ui.shared.findActivity

@Composable
fun EvScreen(modifier: Modifier, navController: NavController, evViewModel: EvViewModel = viewModel()) {
    evViewModel.Init(navController)
    val progressVisible = evViewModel.progressVisible.collectAsStateWithLifecycle().value
    val errorVisible = evViewModel.errorVisible.collectAsStateWithLifecycle().value
    val error = evViewModel.error.collectAsStateWithLifecycle().value
    val successDialog = evViewModel.successDialog.collectAsStateWithLifecycle().value
    val savedVisible = evViewModel.savedVisible.collectAsStateWithLifecycle().value
    val linearPosition = evViewModel.linearPosition.collectAsStateWithLifecycle().value
    val calculatedLinear = evViewModel.calculatedLinear.collectAsStateWithLifecycle().value
    val linearManual = evViewModel.linearManual.collectAsStateWithLifecycle().value
    val variantLoaded = evViewModel.variantLoaded.collectAsStateWithLifecycle().value
    val maximumRegenWh = evViewModel.maximumRegenWh.collectAsStateWithLifecycle().value
    val dragCoefficient = evViewModel.dragCoefficient.collectAsStateWithLifecycle().value
    val validCd = dragCoefficient.value.first.let { it.isFinite() && it > 0f && it <= 2f }
    val canShare = variantLoaded && linearPosition != null && validCd && !progressVisible.value && evViewModel.canShareSelectedVariant()
    val canGenerate = variantLoaded && validCd && !progressVisible.value &&
        (linearPosition != null || (!linearManual && evViewModel.canResolveAutoMass())) && evViewModel.missingStaticInputs().isEmpty()
    val auxilaryHeating = evViewModel.auxilaryHeating.collectAsStateWithLifecycle().value

    val window = navController.context.findActivity().window
    if(progressVisible.value) {
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } else {
        window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    Box(modifier = modifier.then(Modifier.fillMaxSize())) {
        Column(modifier = Modifier.fillMaxSize().padding(8.dp, 0.dp).verticalScroll(
            rememberScrollState()
        )) {
            if(errorVisible.value) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        modifier = Modifier.fillMaxWidth(),
                        text = stringResource(R.string.no_connection_cannot_fetch_data),
                        textAlign = TextAlign.Center
                    )
                    Button(
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        onClick = {
                            evViewModel.getMakers(navController.context)
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.refresh)
                        )
                    }
                }
            }
            if(savedVisible.value) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        modifier = Modifier.fillMaxWidth(),
                        text = stringResource(R.string.your_data_is_saved_but_cannot_send_to_aa_proxy),
                        textAlign = TextAlign.Center
                    )
                    Button(
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        enabled = !progressVisible.value,
                        onClick = {
                            evViewModel.sendSavedData(navController.context)
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.try_again)
                        )
                    }
                }
            }
            Text(text = stringResource(R.string.maker), style = MaterialTheme.typography.titleMedium)
            MakerDropdown(Modifier.fillMaxWidth().padding(0.dp, 4.dp), evViewModel)
            HorizontalDivider()
            Text(text = stringResource(R.string.model), style = MaterialTheme.typography.titleMedium)
            ModelDropdown(Modifier.fillMaxWidth().padding(0.dp, 4.dp), evViewModel)
            HorizontalDivider()
            Text(text = stringResource(R.string.variant), style = MaterialTheme.typography.titleMedium)
            VariantDropdown(Modifier.fillMaxWidth().padding(0.dp, 4.dp), evViewModel)
            HorizontalDivider()
            Text(
                modifier = Modifier.padding(0.dp, 4.dp),
                text = stringResource(R.string.road_load_linear_title),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = if (calculatedLinear != null)
                    stringResource(R.string.road_load_calculated, "%.3f".format(calculatedLinear))
                else if (variantLoaded) stringResource(R.string.road_load_unavailable)
                else stringResource(R.string.road_load_select_vehicle)
            )
            Text(text = stringResource(if (linearManual) R.string.road_load_manual_mode else R.string.road_load_auto_mode),
                style = MaterialTheme.typography.labelMedium)
            Row(modifier = Modifier.padding(0.dp, 4.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Slider(
                    modifier = Modifier.weight(1f),
                    value = linearPosition ?: 0f,
                    onValueChange = evViewModel::updateLinear,
                    enabled = variantLoaded && !progressVisible.value,
                    valueRange = minOf(-10f, linearPosition ?: 0f, calculatedLinear ?: 0f)..
                        maxOf(12f, linearPosition ?: 0f, calculatedLinear ?: 0f)
                )
                Text(text = linearPosition?.let { "%.3f".format(it) } ?: "—")
            }
            Button(
                onClick = evViewModel::useCalculatedLinear,
                enabled = (calculatedLinear != null || evViewModel.canResolveAutoMass()) && linearManual && !progressVisible.value
            ) { Text(stringResource(R.string.road_load_use_calculated)) }
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth().padding(0.dp, 4.dp).onFocusChanged { focusState ->
                    if (!focusState.isFocused) {
                        if (maximumRegenWh.value.second.isBlank()) {
                            maximumRegenWh.value = Pair(0f, "0.0")
                        }
                        else {
                            maximumRegenWh.value = Pair(maximumRegenWh.value.first, maximumRegenWh.value.first.toString())
                        }
                    }
                },
                value = maximumRegenWh.value.second,
                onValueChange = {
                    if (it.isEmpty()) {
                        maximumRegenWh.value = Pair(0f, "")
                    } else {
                        it.toFloatOrNull()?.let { number ->
                            maximumRegenWh.value = Pair(number, it)
                        }
                    }
                },
                label = {
                    Text(stringResource(R.string.maximum_regen_watt_hour))
                }
            )
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth().padding(0.dp, 4.dp).onFocusChanged { focusState ->
                    if (!focusState.isFocused) {
                        if (dragCoefficient.value.second.isBlank()) {
                            dragCoefficient.value = Pair(0f, "0.0")
                        }
                        else {
                            dragCoefficient.value = Pair(dragCoefficient.value.first, dragCoefficient.value.first.toString())
                        }
                    }
                },
                value = dragCoefficient.value.second,
                onValueChange = {
                    if (it.isEmpty()) {
                        dragCoefficient.value = Pair(0f, "")
                    } else {
                        it.toFloatOrNull()?.let { number ->
                            dragCoefficient.value = Pair(number, it)
                        }
                    }
                },
                label = {
                    Text(stringResource(R.string.drag_coefficient))
                }
            )
            Text(
                modifier = Modifier.padding(0.dp, 4.dp),
                text = stringResource(R.string.this_values_cannot_be_generated)
            )
            if (variantLoaded && !validCd) {
                Text("Enter a positive drag coefficient (Cd) before generating.", color = MaterialTheme.colorScheme.error)
            }
            if (variantLoaded && !linearManual && evViewModel.canResolveAutoMass()) {
                Text("V3 auto road load will be recalculated using supplied or selected catalogue mass.")
            }
            if (!validCd) evViewModel.variantDetail.value?.let { EnrichmentPanel(it) }
            val missingInputs = evViewModel.missingStaticInputs()
            if (variantLoaded && missingInputs.isNotEmpty()) {
                val labels = missingInputs.map { if (it == "currentVehicleMassKg") "Vehicle weight (kg)" else "Usable battery capacity (kWh)" }
                Text("Required: ${labels.joinToString(", ")}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                if (!evViewModel.protoInputs.enabled.value) {
                    TextButton(onClick = { evViewModel.protoInputs.enabled.value = true }, enabled = !progressVisible.value) { Text("Enter missing values") }
                }
            }
            ProtoInputPanel(evViewModel.protoInputs, variantLoaded && !progressVisible.value)
            evViewModel.generationReport.value?.let { GenerationReport(it) }
            val selectedRoadLoadVariant = evViewModel.selectedMakerModelVariant.collectAsStateWithLifecycle().value.value.second
            if (variantLoaded) {
                RoadLoadPanel(selectedRoadLoadVariant, evViewModel.selectedVariantId, dragCoefficient.value.second.toDoubleOrNull(), linearManual,
                    if (linearManual) linearPosition?.toDouble() else null,
                    if (evViewModel.protoInputs.enabled.value) evViewModel.protoInputs.values["currentVehicleMassKg"].orEmpty().ifBlank { evViewModel.catalogueMassCandidate()?.toString().orEmpty() } else "",
                    if (evViewModel.protoInputs.enabled.value) evViewModel.protoInputs.values["frontalAreaM2"].orEmpty().ifBlank { evViewModel.catalogueAreaCandidate()?.toString().orEmpty() } else "", evViewModel, !progressVisible.value)
            }
            for(key in auxilaryHeating.keys) {
                val value = auxilaryHeating[key]?.second ?: ""
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth().padding(0.dp, 4.dp).onFocusChanged { focusState ->
                        if (!focusState.isFocused) {
                            if (auxilaryHeating[key]?.second?.isBlank() == true) {
                                try {
                                    evViewModel.updateAuxilaryHeatingValue(key, 0, "0")
                                } catch (_: Exception) {}
                            }
                        }
                    },
                    value = value,
                    onValueChange = {
                        var v = 0
                        var vS = ""
                        if(it.isEmpty()) {
                            v = 0
                            vS = ""
                        }
                        else {
                            it.toIntOrNull()?.let { number ->
                                v = number
                                vS = number.toString()
                            }
                        }
                        try {
                            evViewModel.updateAuxilaryHeatingValue(key, v, vS)
                        } catch (_: Exception) {}
                    },
                    label = {
                        Text(stringResource(R.string.auxiliary_drain_at_x, "${"%.2f".format(key)} C"))
                    }
                )
            }
            if (variantLoaded && !evViewModel.canShareSelectedVariant()) Text("Shared Values remains name-based. Sharing this duplicate name is disabled.", style = MaterialTheme.typography.bodySmall)
            Row(modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Button(
                    modifier = Modifier.padding(4.dp, 4.dp),
                    enabled = canGenerate,
                    onClick = {
                        evViewModel.downloadAndSave(navController.context)
                    }
                ) {
                    Text(text = stringResource(R.string.save_car))
                }
                Button(
                    modifier = Modifier.padding(0.dp, 4.dp),
                    enabled = canShare,
                    onClick = {
                        evViewModel.shareValues(navController.context)
                    }
                ) {
                    Text(text = stringResource(R.string.share_values_to_db))
                }
            }
        }
        if(progressVisible.value) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center).scale(1.5f)
            )
        }
        if(successDialog.value) {
            AlertDialog(
                icon = {
                    Image(Icons.Default.ThumbUpOffAlt, contentDescription = stringResource(R.string.success))
                },
                title = {
                    Text(text = stringResource(R.string.success))
                },
                text = {
                    Text(text = stringResource(R.string.hex_value_updated_successfully))
                },
                dismissButton = {
                },
                onDismissRequest = {
                    successDialog.value = false
                },
                confirmButton = {
                    Button(onClick = {
                        successDialog.value = false
                    }) {
                        Text(stringResource(R.string.ok))
                    }
                },
            )
        }
        if(error.value.isNotEmpty()) {
            AlertDialog(
                icon = {
                    Image(Icons.Default.ErrorOutline, contentDescription = stringResource(R.string.error))
                },
                title = {
                    Text(text = stringResource(R.string.error))
                },
                text = {
                    Text(text = error.value)
                },
                dismissButton = {
                },
                onDismissRequest = {
                    error.value = ""
                },
                confirmButton = {
                    Button(onClick = {
                        error.value = ""
                    }) {
                        Text(stringResource(R.string.ok))
                    }
                },
            )
        }
    }
}

@Composable
fun MakerDropdown(modifier: Modifier, evViewModel: EvViewModel) {
    val makers = evViewModel.makers.collectAsStateWithLifecycle().value
    val selectedMaker = evViewModel.selectedMaker.collectAsStateWithLifecycle().value

    val busy = evViewModel.progressVisible.collectAsStateWithLifecycle().value.value
    val isDropDownExpanded = remember {
        mutableStateOf(false)
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Box(modifier) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = modifier.then(Modifier.clickable(enabled = !busy) {
                    isDropDownExpanded.value = true
                })
            ) {
                Text(modifier = Modifier.weight(1.0f),
                    text = makers.getOrNull(selectedMaker.value.first)?.name.orEmpty())
                Image(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "DropDown Icon"
                )
            }
            DropdownMenu(
                modifier = modifier,
                expanded = isDropDownExpanded.value && !busy,
                onDismissRequest = {
                    isDropDownExpanded.value = false
                }) {
                makers.forEachIndexed { index, maker ->
                    DropdownMenuItem(text = {
                        Text(text = maker.name)
                    },
                        onClick = {
                            isDropDownExpanded.value = false
                            selectedMaker.value = Pair(index, maker.name)
                            evViewModel.getModels(maker.name)
                        })
                }
            }
        }

    }
}

@Composable
fun ModelDropdown(modifier: Modifier, evViewModel: EvViewModel) {
    val models = evViewModel.makerModels.collectAsStateWithLifecycle().value
    val selectedMaker = evViewModel.selectedMaker.collectAsStateWithLifecycle().value
    val selectedMakerModel = evViewModel.selectedMakerModel.collectAsStateWithLifecycle().value

    val busy = evViewModel.progressVisible.collectAsStateWithLifecycle().value.value
    val isDropDownExpanded = remember {
        mutableStateOf(false)
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Box(modifier) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = modifier.then(Modifier.clickable(enabled = !busy) {
                    isDropDownExpanded.value = true
                })
            ) {
                Text(modifier = Modifier.weight(1.0f),
                    text = models.getOrNull(selectedMakerModel.value.first)?.name.orEmpty())
                Image(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "DropDown Icon"
                )
            }
            DropdownMenu(
                modifier = modifier,
                expanded = isDropDownExpanded.value && !busy,
                onDismissRequest = {
                    isDropDownExpanded.value = false
                }) {
                models.forEachIndexed { index, model ->
                    DropdownMenuItem(text = {
                        Text(text = model.name)
                    },
                        onClick = {
                            isDropDownExpanded.value = false
                            selectedMakerModel.value = Pair(index, model.name)
                            evViewModel.getVariants(selectedMaker.value.second, model.name)
                        })
                }
            }
        }

    }
}

@Composable
fun VariantDropdown(modifier: Modifier, evViewModel: EvViewModel) {
    val variants = evViewModel.makerModelVariants.collectAsStateWithLifecycle().value
    val selectedMakerModelVariant = evViewModel.selectedMakerModelVariant.collectAsStateWithLifecycle().value

    val busy = evViewModel.progressVisible.collectAsStateWithLifecycle().value.value
    val isDropDownExpanded = remember {
        mutableStateOf(false)
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Box(modifier) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = modifier.then(Modifier.clickable(enabled = !busy) {
                    isDropDownExpanded.value = true
                })
            ) {
                Text(modifier = Modifier.weight(1.0f),
                    text = variants.getOrNull(selectedMakerModelVariant.value.first)?.let { variantLabel(it, variants.count { row -> row.name == it.name } > 1) }.orEmpty())
                Image(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "DropDown Icon"
                )
            }
            DropdownMenu(
                modifier = modifier,
                expanded = isDropDownExpanded.value && !busy,
                onDismissRequest = {
                    isDropDownExpanded.value = false
                }) {
                variants.forEachIndexed { index, variant ->
                    DropdownMenuItem(text = {
                        Text(text = variantLabel(variant, variants.count { it.name == variant.name } > 1))
                    },
                        onClick = {
                            isDropDownExpanded.value = false
                            selectedMakerModelVariant.value = Pair(index, variant.name)
                            evViewModel.getVariantData(variant.name)
                        })
                }
            }
        }

    }
}

@Composable
private fun ProtoInputPanel(state: ProtoInputState, editable: Boolean) {
    val advanced = remember { mutableStateOf(false) }
    HorizontalDivider()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = state.enabled.value, onCheckedChange = { state.enabled.value = it }, enabled = editable)
        Text("V3 manual inputs and advanced overrides")
    }
    if (!state.enabled.value) return
    Text("Static catalogue enhancement (experimental)", style = MaterialTheme.typography.titleSmall)
    for ((key, label) in listOf("default" to "Off — original V3", "automatic" to "Automatic (Best Available)", "all" to "All eligible enhancements (experimental)", "catalogue" to "Fill missing catalogue fields", "drivetrain" to "Drivetrain", "auxiliary" to "HVAC map (replaces stock auxiliary table only)", "regen" to "Regen SOC", "battery" to "Pack resistance ECM", "charging" to "AC rating / missing DC curve fallback", "thermal" to "Thermal readiness report only")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = state.staticProfile.value == key, onCheckedChange = { state.staticProfile.value = if (it) key else "default" }, enabled = editable)
            Text(label)
        }
    }
    Text("Optional. Missing data keeps the existing model.", style = MaterialTheme.typography.bodySmall)
    Text("Manual overrides", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp))
    for (key in protoManualNumberKeys) {
        val field = protoNumbers.first { it.key == key }
        OutlinedTextField(
            value = state.values[field.key].orEmpty(),
            onValueChange = { state.values[field.key] = it },
            label = { Text(field.label) },
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
            enabled = editable,
            singleLine = true
        )
    }
    for (key in protoManualBooleanKeys) {
        val label = protoBooleans.first { it.first == key }.second
        Text(label)
        Row {
            for ((value, title) in listOf("" to "Unknown / auto", "true" to "Yes", "false" to "No")) {
                Button(
                    onClick = { state.values[key] = value },
                    enabled = editable && state.values[key].orEmpty() != value,
                    modifier = Modifier.padding(2.dp)
                ) { Text(title) }
            }
        }
    }
    Button(onClick = { advanced.value = !advanced.value }, enabled = editable) {
        Text(if (advanced.value) "Hide advanced JSON overrides" else "Show advanced JSON overrides")
    }
    if (advanced.value) {
        Text("Only use these with trusted external evidence. Leaving them blank still allows the server to use reviewed catalogue data.", style = MaterialTheme.typography.bodySmall)
        for (key in protoAdvancedArrayKeys) {
            val label = protoArrays.first { it.first == key }.second
            OutlinedTextField(
                value = state.values[key].orEmpty(),
                onValueChange = { state.values[key] = it },
                label = { Text(label) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                enabled = editable,
                minLines = 2
            )
        }
        for ((key, label) in protoObjects) {
            OutlinedTextField(
                value = state.values[key].orEmpty(),
                onValueChange = { state.values[key] = it },
                label = { Text(label) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                enabled = editable,
                minLines = 2
            )
        }
    }
    Button(onClick = { state.values.clear() }, enabled = editable) { Text("Clear optional inputs") }
    HorizontalDivider()
}
