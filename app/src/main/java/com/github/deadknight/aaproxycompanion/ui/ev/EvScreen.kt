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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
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
    val maximumRegenWh = evViewModel.maximumRegenWh.collectAsStateWithLifecycle().value
    val dragCoefficient = evViewModel.dragCoefficient.collectAsStateWithLifecycle().value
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
                text = stringResource(R.string.this_value_must_be_tested)
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(0.75f)) {
                    Text(
                        modifier = Modifier.fillMaxWidth(),
                        text = stringResource(R.string.ev_type),
                        style = MaterialTheme.typography.labelSmall
                    )
                    HorizontalDivider()
                    Text(
                        modifier = Modifier.fillMaxWidth(),
                        text = stringResource(R.string.small_ev),
                        style = MaterialTheme.typography.labelSmall
                    )
                    HorizontalDivider()
                    Text(
                        modifier = Modifier.fillMaxWidth(),
                        text = stringResource(R.string.large_ev_suv),
                        style = MaterialTheme.typography.labelSmall
                    )
                    HorizontalDivider()
                    Text(
                        modifier = Modifier.fillMaxWidth(),
                        text = stringResource(R.string.mid_sized_ev),
                        style = MaterialTheme.typography.labelSmall
                    )
                    HorizontalDivider()
                    Text(
                        modifier = Modifier.fillMaxWidth(),
                        text = stringResource(R.string.electric_truck),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Column(modifier = Modifier.weight(0.25f)) {
                    Text(
                        modifier = Modifier.fillMaxWidth(),
                        text = stringResource(R.string.l_value),
                        style = MaterialTheme.typography.labelSmall
                    )
                    HorizontalDivider()
                    Text(
                        modifier = Modifier.fillMaxWidth(),
                        text = stringResource(R.string.small_ev_l),
                        style = MaterialTheme.typography.labelSmall
                    )
                    HorizontalDivider()
                    Text(
                        modifier = Modifier.fillMaxWidth(),
                        text = stringResource(R.string.large_ev_suv_l),
                        style = MaterialTheme.typography.labelSmall
                    )
                    HorizontalDivider()
                    Text(
                        modifier = Modifier.fillMaxWidth(),
                        text = stringResource(R.string.mid_sized_ev_l),
                        style = MaterialTheme.typography.labelSmall
                    )
                    HorizontalDivider()
                    Text(
                        modifier = Modifier.fillMaxWidth(),
                        text = stringResource(R.string.electric_truck_l),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            Row(
                modifier = Modifier.padding(0.dp, 4.dp).fillMaxWidth()) {
                Slider(
                    modifier = Modifier.weight(1f),
                    value = linearPosition.floatValue,
                    onValueChange = {
                        linearPosition.floatValue = it
                    },
                    steps = 42,
                    valueRange = 8f..50f
                )
                Text(
                    modifier = Modifier.align(Alignment.CenterVertically),
                    text = linearPosition.floatValue.toInt().toString()
                )
            }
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
            Row(modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Button(
                    modifier = Modifier.padding(4.dp, 4.dp),
                    onClick = {
                        evViewModel.downloadAndSave(navController.context)
                    }
                ) {
                    Text(text = stringResource(R.string.save_car))
                }
                Button(
                    modifier = Modifier.padding(0.dp, 4.dp),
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
                modifier = modifier.then(Modifier.clickable {
                    isDropDownExpanded.value = true
                })
            ) {
                Text(modifier = Modifier.weight(1.0f),
                    text = makers[selectedMaker.value.first].name)
                Image(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "DropDown Icon"
                )
            }
            DropdownMenu(
                modifier = modifier,
                expanded = isDropDownExpanded.value,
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
                modifier = modifier.then(Modifier.clickable {
                    isDropDownExpanded.value = true
                })
            ) {
                Text(modifier = Modifier.weight(1.0f),
                    text = models[selectedMakerModel.value.first].name)
                Image(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "DropDown Icon"
                )
            }
            DropdownMenu(
                modifier = modifier,
                expanded = isDropDownExpanded.value,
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
                modifier = modifier.then(Modifier.clickable {
                    isDropDownExpanded.value = true
                })
            ) {
                Text(modifier = Modifier.weight(1.0f),
                    text = variants[selectedMakerModelVariant.value.first].name)
                Image(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "DropDown Icon"
                )
            }
            DropdownMenu(
                modifier = modifier,
                expanded = isDropDownExpanded.value,
                onDismissRequest = {
                    isDropDownExpanded.value = false
                }) {
                variants.forEachIndexed { index, variant ->
                    DropdownMenuItem(text = {
                        Text(text = variant.name)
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