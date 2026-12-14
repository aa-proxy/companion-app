package com.github.deadknight.aaproxycompanion.ui.settings

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ThumbUpOffAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.BuildConfig
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.car.NavigationCarAppService
import com.github.deadknight.aaproxycompanion.service.apis.models.SETTINGS_KEYS
import com.github.deadknight.aaproxycompanion.ui.Destinations
import com.github.deadknight.aaproxycompanion.ui.navigate
import com.github.deadknight.aaproxycompanion.ui.shared.checkC
import com.github.deadknight.aaproxycompanion.ui.version.ScrollableTextDialog
import kotlin.math.roundToInt


const val SHARED_PREF_SETTINGS_KEY = "settings"

fun convertStringDensityToFloat(strDensity: String?) : Float {
    if(strDensity != null) {
        val fValue = strDensity.toFloatOrNull()
        if(fValue != null) {
            val fNorm = fValue / 10f
            if(fNorm < 0.1f || fNorm > 10f)
                return 1f
            return fNorm
        }
    }

    return 1f
}

private fun convertStringDensityToFloat(settingsKeys: SnapshotStateMap<SETTINGS_KEYS, String>) : Float {
    val strDensity = settingsKeys[SETTINGS_KEYS.AA_DPI]
    return convertStringDensityToFloat(strDensity)
}

@Composable
fun SettingsScreen(modifier: Modifier, navController: NavController, settingsViewModel: SettingsViewModel = viewModel()) {
    settingsViewModel.Init(navController)

    val settingsKeys = settingsViewModel.settingsKeys.collectAsStateWithLifecycle().value
    val cc = settingsViewModel.cc.collectAsStateWithLifecycle().value
    val isLoading = settingsViewModel.isLoading.collectAsStateWithLifecycle().value
    val error = settingsViewModel.error.collectAsStateWithLifecycle().value
    val successDialog = settingsViewModel.successDialog.collectAsStateWithLifecycle().value
    val scrollState = rememberScrollState()
    var revealRequested by remember { mutableStateOf(false) }
    var hiddenSectionHeight by remember { mutableIntStateOf(0) }
    val hiddenSettingsVisible = cc.intValue >= 10

    // Wait for the newly revealed controls to be measured before scrolling.
    LaunchedEffect(revealRequested, hiddenSectionHeight) {
        if (revealRequested && hiddenSectionHeight > 0) {
            val maxScroll = scrollState.maxValue
            val viewportHeight = scrollState.viewportSize
            // Show the entire section when it fits; otherwise reveal its start.
            val overflow = (hiddenSectionHeight - viewportHeight).coerceAtLeast(0)
            scrollState.animateScrollTo((maxScroll - overflow).coerceIn(0, maxScroll))
            revealRequested = false
        }
    }

    Box(modifier = modifier.then(Modifier.fillMaxSize())) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp, 0.dp)
                .verticalScroll(scrollState)
        ) {
            Text(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(0.dp, 4.dp),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                text = stringResource(R.string.version_info)
            )
            HorizontalDivider()
            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp, 4.dp),
                onClick = {
                    navController.navigate(Destinations.Version.route, Bundle())
                }
            ) {
                Text(stringResource(R.string.version_info))
            }
            Text(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(0.dp, 4.dp),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                text = stringResource(R.string.bluetooth)
            )
            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp, 4.dp)
            ) {
                Text(
                    modifier = Modifier
                        .weight(1f)
                        .align(Alignment.CenterVertically),
                    text = stringResource(R.string.remove_the_bluetooth_device_below_after_disconnect)
                )
                Switch(
                    modifier = Modifier.align(Alignment.CenterVertically),
                    checked = settingsKeys[SETTINGS_KEYS.REMOVE_BT].toBoolean(),
                    onCheckedChange = {
                        settingsKeys[SETTINGS_KEYS.REMOVE_BT] = it.toString()
                        settingsViewModel.updateField(SETTINGS_KEYS.REMOVE_BT, it.toString())
                    }
                )
            }
            OutlinedTextField(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp, 4.dp),
                placeholder = {
                    Text(
                        text = stringResource(R.string.bluetooth_pair_name)
                    )
                },
                value = settingsKeys[SETTINGS_KEYS.REMOVE_BT_NAME] ?: "",
                onValueChange = {
                    settingsKeys[SETTINGS_KEYS.REMOVE_BT_NAME] = it
                    settingsViewModel.updateField(SETTINGS_KEYS.REMOVE_BT_NAME, it)
                },
            )
            Text(
                modifier = Modifier.padding(4.dp, 4.dp),
                text = stringResource(R.string.bt_alias_to_search)
            )
            OutlinedTextField(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp, 4.dp),
                value = settingsKeys[SETTINGS_KEYS.BT_ALIAS] ?: "",
                onValueChange = {
                    settingsKeys[SETTINGS_KEYS.BT_ALIAS] = it
                    settingsViewModel.updateField(SETTINGS_KEYS.BT_ALIAS, it)
                },
                label = {
                    Text(
                        text = stringResource(R.string.bt_alias)
                    )
                }
            )
            Text(
                modifier = Modifier.padding(4.dp, 4.dp),
                text = stringResource(R.string.aa_proxy_rs_fallback_device, settingsKeys[SETTINGS_KEYS.AA_PROXY_RS_BT_MAC]?.takeIf { it.isNotBlank() } ?: stringResource(R.string.a_not_selected))
            )
            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp, 4.dp),
                onClick = {
                    navController.navigate(Destinations.BluetoothDevices.route, Bundle())
                }
            ) {
                Text(stringResource(R.string.select_aa_proxy_rs_bluetooth_device) )
            }
            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp, 4.dp),
                onClick = {
                    navController.navigate(
                        Destinations.BluetoothDevices.route,
                        Bundle().apply {
                            putString(
                                Destinations.BluetoothDevices.Parameters.MODE.name,
                                Destinations.BluetoothDevices.Mode.CONFIG_ENTRY.name,
                            )
                            putString(Destinations.BluetoothDevices.Parameters.CONFIG_KEY.name, "bt_wireless_proxy_hu_mac")
                            putString(
                                Destinations.BluetoothDevices.Parameters.TITLE.name,
                                "Select HU Bluetooth device",
                            )
                            putString(
                                Destinations.BluetoothDevices.Parameters.DESCRIPTION.name,
                                "Select the head unit Bluetooth device. The selected MAC will be sent directly with /config-entry for bt_wireless_proxy_hu_mac.",
                            )
                        },
                    )
                }
            ) {
                Text(stringResource(R.string.select_hu_bluetooth_device))
            }
            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp, 4.dp),
                onClick = {
                    navController.navigate(Destinations.PairedBluetoothDevices.route, Bundle())
                }
            ) {
                Text(stringResource(R.string.paired_bluetooth_devices))
            }

            //AA
            Text(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(0.dp, 4.dp),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                text = stringResource(R.string.android_auto)
            )
            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp, 4.dp)
            ) {
                Text(
                    modifier = Modifier
                        .weight(1f)
                        .align(Alignment.CenterVertically),
                    text = stringResource(R.string.use_mph)
                )
                Switch(
                    modifier = Modifier.align(Alignment.CenterVertically),
                    checked = settingsKeys[SETTINGS_KEYS.USE_MPH].toBoolean(),
                    onCheckedChange = {
                        settingsKeys[SETTINGS_KEYS.USE_MPH] = it.toString()
                        settingsViewModel.updateField(SETTINGS_KEYS.USE_MPH, it.toString())
                    }
                )
            }
            Text(
                modifier = Modifier.padding(4.dp, 4.dp),
                text = stringResource(R.string.trip_computer_update_interval_ms)
            )
            OutlinedTextField(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp, 4.dp)
                    .onFocusChanged { focusState ->
                        if (!focusState.isFocused) {
                            if (settingsKeys[SETTINGS_KEYS.TRIP_UPDATE_SPEED] == "") {
                                settingsKeys[SETTINGS_KEYS.TRIP_UPDATE_SPEED] = "4000"
                            }
                        }
                    },
                value = settingsKeys[SETTINGS_KEYS.TRIP_UPDATE_SPEED] ?: "4000",
                onValueChange = {
                    if (it.isEmpty()) {
                        settingsKeys[SETTINGS_KEYS.TRIP_UPDATE_SPEED] = ""
                        settingsViewModel.updateField(SETTINGS_KEYS.TRIP_UPDATE_SPEED, "4000")
                    } else {
                        it.toIntOrNull()?.let { number ->
                            settingsKeys[SETTINGS_KEYS.TRIP_UPDATE_SPEED] = number.toString()
                            settingsViewModel.updateField(SETTINGS_KEYS.TRIP_UPDATE_SPEED, number.toString())
                        }
                    }
                },
                label = {
                    Text(
                        text = stringResource(R.string.interval_ms)
                    )
                }
            )
            Text(
                modifier = Modifier.padding(4.dp, 4.dp),
                text = stringResource(R.string.density_multiplier_for_custom_aa_views)
            )
            Row(
                modifier = Modifier
                    .padding(0.dp, 4.dp)
                    .fillMaxWidth()) {
                Slider(
                    modifier = Modifier.weight(1f),
                    value = convertStringDensityToFloat(settingsKeys),
                    onValueChange = {
                        settingsKeys[SETTINGS_KEYS.AA_DPI] = (it * 10f).roundToInt().toString()
                        settingsViewModel.updateField(SETTINGS_KEYS.AA_DPI, (it * 10f).roundToInt().toString())

                    },
                    steps = 100,
                    valueRange = 0f..10f
                )
                Text(
                    modifier = Modifier.align(Alignment.CenterVertically),
                    text = convertStringDensityToFloat(settingsKeys).toString()
                )
            }
            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp, 4.dp),
                onClick = {
                    navController.navigate(Destinations.PluginSelector.route, Bundle())
                }
            ) {
                Text(stringResource(R.string.plugin_selector))
            }
            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp, 4.dp),
                onClick = {
                    val intent = Intent("com.google.android.projection.gearhead.SETTINGS")
                    navController.context.startActivity(intent)
                }
            ) {
                Text(stringResource(R.string.open_android_auto_settings))
            }
            Text(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp, 4.dp)
                    .clickable {
                        if (cc.intValue < 10) {
                            cc.intValue++
                            if (cc.intValue >= 10) revealRequested = true
                        }
                    },
                text = stringResource(R.string.version_code, BuildConfig.VERSION_NAME)
            )
            if (hiddenSettingsVisible) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { hiddenSectionHeight = it.height }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp, 4.dp)
                    ) {
                        Text(
                            modifier = Modifier
                                .weight(1f)
                                .align(Alignment.CenterVertically),
                            text = stringResource(R.string.enable_auto_you_know_what_update)
                        )
                        Switch(
                            modifier = Modifier.align(Alignment.CenterVertically),
                            checked = settingsKeys[SETTINGS_KEYS.ACU].toBoolean(),
                            onCheckedChange = {
                                settingsKeys[SETTINGS_KEYS.ACU] = it.toString()
                                settingsViewModel.updateField(SETTINGS_KEYS.ACU, it.toString())
                            }
                        )
                    }
                    Button(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp, 4.dp),
                        onClick = {
                            isLoading.value = true
                            checkC(settingsViewModel.viewModelScope, navController.context, true) {
                                isLoading.value = false
                                successDialog.value = true
                            }
                        }
                    ) {
                        Text(stringResource(R.string.force_update))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp, 4.dp)
                    ) {
                        Text(
                            modifier = Modifier
                                .weight(1f)
                                .align(Alignment.CenterVertically),
                            text = stringResource(R.string.enable_direct_connection)
                        )
                        Switch(
                            modifier = Modifier.align(Alignment.CenterVertically),
                            checked = settingsKeys[SETTINGS_KEYS.DIRECT_CONNECTION].toBoolean(),
                            onCheckedChange = {
                                settingsKeys[SETTINGS_KEYS.DIRECT_CONNECTION] = it.toString()
                                settingsViewModel.updateField(SETTINGS_KEYS.DIRECT_CONNECTION, it.toString())
                            }
                        )
                    }
                    OutlinedTextField(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp, 4.dp)
                            .onFocusChanged { focusState ->
                                if (!focusState.isFocused) {
                                    if (settingsKeys[SETTINGS_KEYS.DIRECT_CONNECTION_IP] == "") {
                                        settingsKeys[SETTINGS_KEYS.DIRECT_CONNECTION_IP] =
                                            "192.168.1.166"
                                    }
                                }
                            },
                        value = settingsKeys[SETTINGS_KEYS.DIRECT_CONNECTION_IP] ?: "192.168.1.166",
                        onValueChange = {
                            if (it.isEmpty()) {
                                settingsKeys[SETTINGS_KEYS.DIRECT_CONNECTION_IP] = ""
                                settingsViewModel.updateField(SETTINGS_KEYS.DIRECT_CONNECTION_IP, "192.168.1.166")
                            } else {
                                settingsKeys[SETTINGS_KEYS.DIRECT_CONNECTION_IP] = it
                                settingsViewModel.updateField(SETTINGS_KEYS.DIRECT_CONNECTION_IP,
                                    it
                                )
                            }
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.direct_connection_ip)
                            )
                        }
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp, 4.dp)
                    ) {
                        Text(
                            modifier = Modifier
                                .weight(1f)
                                .align(Alignment.CenterVertically),
                            text = stringResource(R.string.enable_custom_aa_view)
                        )
                        Switch(
                            modifier = Modifier.align(Alignment.CenterVertically),
                            checked = settingsKeys[SETTINGS_KEYS.CUSTOM_AA_VIEW].toBoolean(),
                            onCheckedChange = {
                                settingsKeys[SETTINGS_KEYS.CUSTOM_AA_VIEW] = it.toString()
                                settingsViewModel.updateField(SETTINGS_KEYS.CUSTOM_AA_VIEW, it.toString())

                                val serviceName = ComponentName(navController.context, NavigationCarAppService::class.java)
                                val pm = navController.context.packageManager
                                pm.setComponentEnabledSetting(
                                    serviceName,
                                    if(it) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                                    PackageManager.DONT_KILL_APP
                                )
                            }
                        )
                    }
                }
            }
        }
        if(isLoading.value) {
            Box(modifier = modifier
                .fillMaxSize()
                .clickable { }) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(0.dp, 4.dp)
                )
            }
        }
        if(error.value) {
            AlertDialog(
                icon = {
                    Image(Icons.Default.ErrorOutline, contentDescription = stringResource(R.string.error))
                },
                title = {
                    Text(text = stringResource(R.string.error))
                },
                text = {
                    Text(text = stringResource(R.string.operation_failed))
                },
                dismissButton = {
                },
                onDismissRequest = {
                    error.value = false
                },
                confirmButton = {
                    Button(onClick = {
                        error.value = false
                    }) {
                        Text(stringResource(R.string.ok))
                    }
                },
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
                    Text(text = stringResource(R.string.operation_successfull))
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
    }
}