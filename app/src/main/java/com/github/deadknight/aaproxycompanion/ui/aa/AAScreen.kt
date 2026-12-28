package com.github.deadknight.aaproxycompanion.ui.aa

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.ui.Destinations
import com.github.deadknight.aaproxycompanion.ui.navigate
import com.github.deadknight.aaproxycompanion.ui.shared.findActivity
import kotlin.math.roundToInt

@Composable
fun AAScreen(modifier: Modifier, navController: NavController, evViewModel: AAViewModel = viewModel()) {
    evViewModel.Init(navController)
    val progressVisible = evViewModel.progressVisible.collectAsStateWithLifecycle().value
    val error = evViewModel.error.collectAsStateWithLifecycle().value
    val successDialog = evViewModel.successDialog.collectAsStateWithLifecycle().value
    val lastBatteryData = evViewModel.lastBatteryData.collectAsStateWithLifecycle().value
    val percentToSet = evViewModel.percentToSet.collectAsStateWithLifecycle().value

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
            Text(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(0.dp, 4.dp),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                text = stringResource(R.string.battery_setter)
            )
            HorizontalDivider()
            Text(
                modifier = Modifier.padding(0.dp, 4.dp, 0.dp, 0.dp),
                text = stringResource(R.string.last_battery_percent_x,
                    lastBatteryData.value?.batteryLevelPercentage?.roundToInt() ?: 0
                ),
                style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth().padding(0.dp, 4.dp),
                value = percentToSet.value,
                onValueChange = { text ->
                    percentToSet.value = text
                },
                label = {
                    Text(stringResource(R.string.battery_percent_to_set))
                }
            )
            Button(
                modifier = Modifier.fillMaxWidth().padding(4.dp, 4.dp),
                onClick = {
                    evViewModel.setBatteryData(navController.context)
                }
            ) {
                Text(text = stringResource(R.string.set))
            }
            Text(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(0.dp, 4.dp),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                text = stringResource(R.string.sdr_related)
            )
            HorizontalDivider()
            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp, 4.dp),
                onClick = {
                    navController.navigate(Destinations.SDR.route, Bundle())
                }
            ) {
                Text(stringResource(R.string.sdr_info))
            }
            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp, 4.dp),
                onClick = {
                    navController.navigate(Destinations.SDRUIProfiles.route, Bundle())
                }
            ) {
                Text(stringResource(R.string.sdr_ui_profiles))
            }
            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp, 4.dp),
                onClick = {
                    navController.navigate(Destinations.DisplayInjection.route, Bundle())
                }
            ) {
                Text(stringResource(R.string.display_injection))
            }
            Button(
                modifier = Modifier.fillMaxWidth().padding(4.dp, 4.dp),
                onClick = { navController.navigate(Destinations.Hdmi.route, Bundle()) },
            ) {
                Text(stringResource(R.string.hdmi_settings))
            }
            Button(
                modifier = Modifier.fillMaxWidth().padding(4.dp, 4.dp),
                onClick = { navController.navigate(Destinations.WasmStore.route, Bundle()) },
            ) {
                Text(stringResource(R.string.wasm_store))
            }
            Button(
                modifier = Modifier.fillMaxWidth().padding(4.dp, 4.dp),
                onClick = { navController.navigate(Destinations.WasmApps.route, Bundle()) },
            ) {
                Text(stringResource(R.string.wasm_apps))
            }
            Button(
                modifier = Modifier.fillMaxWidth().padding(4.dp, 4.dp),
                onClick = { navController.navigate(Destinations.Overlay.route, Bundle()) },
            ) {
                Text(stringResource(R.string.overlay_editor))
            }
        }
        if(progressVisible.value) {
            Box(
                modifier = Modifier.fillMaxSize().clickable {  }
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center).scale(1.5f)
                )
            }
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