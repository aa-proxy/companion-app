package com.github.deadknight.aaproxycompanion.ui.bluetoothdevices

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.service.BtBridge

@Composable
fun BluetoothDevicesScreen(
    modifier: Modifier = Modifier,
    navController: NavController,
    viewModel: BluetoothDevicesViewModel = viewModel()
) {
    viewModel.Init(navController)
    val context = LocalContext.current
    val devices by viewModel.filteredDevices.collectAsState()
    val selectedTypeFilters by viewModel.selectedTypeFilters.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val error by viewModel.error.collectAsState()
    val selectedAddress by viewModel.selectedAddress.collectAsState()
    val selectedConfiguredAddress by viewModel.selectedConfiguredAddress.collectAsState()
    val title by viewModel.title.collectAsState()
    val description by viewModel.description.collectAsState()
    val authState by viewModel.authState.collectAsState()
    val closeWithoutResult by viewModel.closeWithoutResult.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.loadBondedDevices(context)
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(requiredBluetoothPermissions())
    }

    LaunchedEffect(selectedAddress) {
        val address = selectedAddress
        if (!address.isNullOrBlank()) {
            navController.previousBackStackEntry
                ?.savedStateHandle
                ?.set(AA_PROXY_RS_BT_MAC_RESULT_KEY, address)
            navController.popBackStack()
        }
    }

    LaunchedEffect(closeWithoutResult) {
        if (closeWithoutResult) {
            navController.popBackStack()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                BluetoothHeaderCard(
                    title = title ?: stringResource(R.string.aa_proxy_rs_bluetooth_device),
                    description = description ?: stringResource(R.string.select_paired_device),
                    selectedAddress = selectedConfiguredAddress,
                    isScanning = isScanning,
                    error = error,
                    onRefresh = { viewModel.loadBondedDevices(context) },
                    onScan = { viewModel.startDiscovery(context) },
                    onStopScan = { viewModel.stopDiscovery(context) },
                    onRequestPermissions = { permissionLauncher.launch(requiredBluetoothPermissions()) },
                    onOpenSettings = { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) },
                    onClearSelected = { viewModel.clearSelectedDevice(context) },
                    onSkipSetup = { viewModel.skipBluetoothSetup(context) },
                )
            }

            item {
                BluetoothTypeFilterRow(
                    selectedFilters = selectedTypeFilters,
                    onToggle = viewModel::toggleTypeFilter,
                    onClear = viewModel::clearTypeFilters,
                )
            }

            if (devices.isEmpty()) {
                item { EmptyBluetoothCard() }
            } else {
                items(devices, key = { it.address }) { device ->
                    BluetoothDeviceCard(
                        device = device,
                        selected = device.address.equals(selectedConfiguredAddress, ignoreCase = true),
                        onCopy = { copyToClipboard(context, "Bluetooth MAC", device.address) },
                        onSelect = { viewModel.selectDevice(context, device) },
                    )
                }
            }
        }
    }

    BluetoothAuthDialog(
        state = authState,
        onProvision = { viewModel.provisionBluetoothAuth(context) },
        onSkip = { viewModel.skipBluetoothSetup(context) },
    )
}

@Composable
private fun BluetoothAuthDialog(
    state: BtBridge.BtAuthUiState,
    onProvision: () -> Unit,
    onSkip: () -> Unit,
) {
    when (state) {
        is BtBridge.BtAuthUiState.SetupRequired -> {
            AlertDialog(
                onDismissRequest = {},
                title = { Text(stringResource(R.string.bt_auth_setup_title)) },
                text = {
                    Text(
                        stringResource(
                            R.string.bt_auth_setup_body,
                            state.deviceName?.takeIf { it.isNotBlank() } ?: state.deviceAddress
                        )
                    )
                },
                confirmButton = {
                    TextButton(onClick = onProvision) {
                        Text(stringResource(R.string.set_up_secure_access))
                    }
                },
                dismissButton = {
                    TextButton(onClick = onSkip) {
                        Text(stringResource(R.string.not_now))
                    }
                },
            )
        }

        BtBridge.BtAuthUiState.Provisioning -> {
            AlertDialog(
                onDismissRequest = {},
                title = { Text(stringResource(R.string.bt_auth_setting_up_title)) },
                text = { Text(stringResource(R.string.bt_auth_setting_up_body)) },
                confirmButton = {},
            )
        }

        is BtBridge.BtAuthUiState.Failed -> {
            AlertDialog(
                onDismissRequest = {},
                title = { Text(stringResource(R.string.bt_auth_failed_title)) },
                text = { Text(state.message) },
                confirmButton = {
                    TextButton(onClick = onProvision) {
                        Text(stringResource(R.string.try_again))
                    }
                },
                dismissButton = {
                    TextButton(onClick = onSkip) {
                        Text(stringResource(R.string.not_now))
                    }
                },
            )
        }

        else -> Unit
    }
}

@Composable
private fun BluetoothTypeFilterRow(
    selectedFilters: Set<BluetoothDeviceTypeFilter>,
    onToggle: (BluetoothDeviceTypeFilter) -> Unit,
    onClear: () -> Unit,
) {
    Card {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Device type filter",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "If no type is selected, all devices are shown.",
                style = MaterialTheme.typography.bodySmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = BluetoothDeviceTypeFilter.CLASSIC in selectedFilters,
                    onClick = { onToggle(BluetoothDeviceTypeFilter.CLASSIC) },
                    label = { Text("Classic") },
                )
                FilterChip(
                    selected = BluetoothDeviceTypeFilter.BLE in selectedFilters,
                    onClick = { onToggle(BluetoothDeviceTypeFilter.BLE) },
                    label = { Text("BLE") },
                )
                if (selectedFilters.isNotEmpty()) {
                    OutlinedButton(onClick = onClear) {
                        Text(stringResource(R.string.clear_selected))
                    }
                }
            }
        }
    }
}

@Composable
private fun BluetoothHeaderCard(
    title: String,
    description: String,
    selectedAddress: String?,
    isScanning: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onScan: () -> Unit,
    onStopScan: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onClearSelected: () -> Unit,
    onSkipSetup: () -> Unit,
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
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = stringResource(R.string.selected_x, selectedAddress?.takeIf { it.isNotBlank() } ?: stringResource(R.string.a_not_selected)),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (isScanning) CircularProgressIndicator()
            }

            error?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                OutlinedButton(onClick = onRequestPermissions) { Text(stringResource(R.string.permissions)) }
                OutlinedButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Text(stringResource(R.string.paired))
                }
            }
            if (isScanning) {
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onStopScan) {
                    Icon(Icons.Default.Stop, contentDescription = null)
                    Text(stringResource(R.string.stop))
                }
            } else {
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onScan) {
                    Icon(Icons.Default.Search, contentDescription = null)
                    Text(stringResource(R.string.scan))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                OutlinedButton(onClick = onOpenSettings) { Text(stringResource(R.string.open_bluetooth_settings)) }
                OutlinedButton(onClick = onClearSelected) { Text(stringResource(R.string.clear_selected)) }
                OutlinedButton(onClick = onSkipSetup) { Text(stringResource(R.string.skip_bluetooth_setup)) }
            }
        }
    }
}

@Composable
private fun EmptyBluetoothCard() {
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.no_devices_yet),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.grant_permissions),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun BluetoothDeviceCard(
    device: BluetoothDeviceItem,
    selected: Boolean,
    onCopy: () -> Unit,
    onSelect: () -> Unit,
) {
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.Bluetooth, contentDescription = null)
                    Column {
                        Text(
                            text = device.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(text = device.address, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = {}, label = { Text(if (device.isPaired) stringResource(R.string.paired) else stringResource(R.string.not_paired)) })
                AssistChip(onClick = {}, label = { Text(device.source.name.lowercase()) })
                device.rssi?.let { rssi -> AssistChip(onClick = {}, label = { Text("RSSI $rssi") }) }
                AssistChip(onClick = {}, label = { Text(deviceTypeLabel(device.type)) })
                if (selected) AssistChip(onClick = {}, label = { Text(stringResource(R.string.a_selected)) })
            }

            Spacer(Modifier.height(4.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onCopy) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null)
                    Text(stringResource(R.string.copy_mac))
                }
                Button(onClick = onSelect) {
                    Text(if (device.isPaired) stringResource(R.string.use_for_aa_proxy_rs) else stringResource(R.string.pair_and_use))
                }
            }
        }
    }
}

fun deviceTypeLabel(type: Int): String {
    return when (type) {
        BluetoothDevice.DEVICE_TYPE_CLASSIC -> "classic"
        BluetoothDevice.DEVICE_TYPE_LE -> "ble"
        BluetoothDevice.DEVICE_TYPE_DUAL -> "dual"
        else -> "unknown"
    }
}

private fun requiredBluetoothPermissions(): Array<String> {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.ACCESS_FINE_LOCATION)
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }
}

private fun copyToClipboard(context: Context, label: String, value: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
}
