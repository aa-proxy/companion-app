package com.github.deadknight.aaproxycompanion.ui.pbd

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.R

@Composable
fun PairedBluetoothDevicesScreen(modifier: Modifier, navController: NavController, pairedBluetoothDevicesViewModel: PairedBluetoothDevicesViewModel = viewModel()) {
    pairedBluetoothDevicesViewModel.Init(navController)

    val devicesList = pairedBluetoothDevicesViewModel.devicesList.collectAsStateWithLifecycle().value
    val selectedDevice = pairedBluetoothDevicesViewModel.selectedDevice.collectAsStateWithLifecycle().value
    val isLoading = pairedBluetoothDevicesViewModel.isLoading.collectAsStateWithLifecycle().value
    val error = pairedBluetoothDevicesViewModel.error.collectAsStateWithLifecycle().value

    val lazyListState = rememberLazyListState()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp, 4.dp)
        ) {
            Button(
                modifier = Modifier.fillMaxWidth(),
                enabled = selectedDevice.value != null,
                onClick = {
                    pairedBluetoothDevicesViewModel.removeDevice()
                }
            ) {
                Text(stringResource(R.string.remove_device))
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            state = lazyListState
        ) {
            items(devicesList) {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(8.dp, 8.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1.0f)
                            .padding(0.dp, 0.dp, 4.dp, 0.dp)
                    ) {
                        Text(
                            text = it.name,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${it.mac} - ${navController.context.getString(R.string.paired)}${it.paired}"
                        )
                    }
                    Checkbox(
                        modifier = Modifier.align(Alignment.CenterVertically),
                        checked = selectedDevice.value?.mac == it.mac,
                        onCheckedChange = { checked ->
                            if(checked)
                                selectedDevice.value = it
                            else
                                selectedDevice.value = null
                        }
                    )
                }
                HorizontalDivider()
            }
        }
        if(isLoading.value) {
            Box(modifier = Modifier.fillMaxWidth().clickable {  }) {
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
                    Text(text = stringResource(R.string.no_connection_cannot_fetch_data))
                },
                dismissButton = {
                },
                onDismissRequest = {
                    //error.value = false
                },
                confirmButton = {
                    Button(onClick = {
                        error.value = false
                        navController.navigateUp()
                    }) {
                        Text(stringResource(R.string.ok))
                    }
                },
            )
        }
    }
}