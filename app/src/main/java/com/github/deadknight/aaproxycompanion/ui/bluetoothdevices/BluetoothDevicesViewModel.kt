package com.github.deadknight.aaproxycompanion.ui.bluetoothdevices

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.service.BtBridge
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.models.ConfigEntryUpdate
import com.github.deadknight.aaproxycompanion.service.apis.models.SETTINGS_KEYS
import com.github.deadknight.aaproxycompanion.ui.Destinations
import com.github.deadknight.aaproxycompanion.ui.settings.SettingsCache
import com.github.deadknight.aaproxycompanion.ui.shared.ComposableLifecycleHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "BluetoothDevices"

data class BluetoothDeviceItem(
    val name: String?,
    val address: String,
    val bondState: Int,
    val type: Int,
    val source: LocalBluetoothDeviceSource,
    val rssi: Short? = null,
    val lastSeenAtMillis: Long = System.currentTimeMillis(),
) {
    val displayName: String
        get() = name?.takeIf { it.isNotBlank() } ?: "Unknown device"

    val isPaired: Boolean
        get() = bondState == BluetoothDevice.BOND_BONDED
}

enum class LocalBluetoothDeviceSource {
    BONDED,
    SCAN,
}

enum class BluetoothDeviceTypeFilter {
    CLASSIC,
    BLE,
}

const val AA_PROXY_RS_BT_MAC_RESULT_KEY = "aa_proxy_rs_bt_mac"

class BluetoothDevicesViewModel : ViewModel() {
    private var bluetoothManager: BluetoothManager? = null
    private val adapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter ?: BluetoothAdapter.getDefaultAdapter()

    private val _filteredDevices = MutableStateFlow<List<BluetoothDeviceItem>>(emptyList())
    val filteredDevices = _filteredDevices.asStateFlow()

    private val _devices = MutableStateFlow<List<BluetoothDeviceItem>>(emptyList())
    val devices = _devices.asStateFlow()

    private val _selectedTypeFilters = MutableStateFlow<Set<BluetoothDeviceTypeFilter>>(emptySet())
    val selectedTypeFilters = _selectedTypeFilters.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning = _isScanning.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    private val _selectedAddress = MutableStateFlow<String?>(null)
    val selectedAddress = _selectedAddress.asStateFlow()

    private val _selectedConfiguredAddress = MutableStateFlow<String?>(null)
    val selectedConfiguredAddress = _selectedConfiguredAddress.asStateFlow()

    private val _title = MutableStateFlow<String?>(null)
    val title = _title.asStateFlow()

    private val _description = MutableStateFlow<String?>(null)
    val description = _description.asStateFlow()

    private val _authState = MutableStateFlow<BtBridge.BtAuthUiState>(BtBridge.BtAuthUiState.Idle)
    val authState = _authState.asStateFlow()

    private val _closeWithoutResult = MutableStateFlow(false)
    val closeWithoutResult = _closeWithoutResult.asStateFlow()

    private var mode: Destinations.BluetoothDevices.Mode = Destinations.BluetoothDevices.Mode.AA_PROXY_RS_BT_MAC
    private var configKey: String? = null
    private var receiverRegistered = false
    private var pendingBondAddress: String? = null
    private var pendingSelectedAddressForClose: String? = null
    private var authCollectorStarted = false

    @Composable
    fun Init(navController: NavController) {
        bluetoothManager = navController.context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        readParameters(navController)
        refreshSelectedConfiguredAddress(navController.context)
        startAuthStateCollector()

        ComposableLifecycleHandler { event ->
            if (event == Lifecycle.Event.ON_START) {
                BtBridge.setDeviceSelectionScreenVisible(true)
                loadBondedDevices(navController.context)
            } else if (event == Lifecycle.Event.ON_STOP) {
                BtBridge.setDeviceSelectionScreenVisible(false)
                stopDiscovery(navController.context)
                if (receiverRegistered) {
                    runCatching { navController.context.unregisterReceiver(discoveryReceiver) }
                    receiverRegistered = false
                }
            }
        }
    }

    private fun startAuthStateCollector() {
        if (authCollectorStarted) return
        authCollectorStarted = true
        viewModelScope.launch {
            BtBridge.authUiState.collect { state ->
                _authState.value = state
                if (state is BtBridge.BtAuthUiState.Authenticated) {
                    pendingSelectedAddressForClose?.let { address ->
                        pendingSelectedAddressForClose = null
                        _selectedAddress.value = address
                    }
                }
            }
        }
    }

    private fun readParameters(navController: NavController) {
        val args = navController.currentBackStackEntry?.arguments
        mode = runCatching {
            Destinations.BluetoothDevices.Mode.valueOf(
                args?.getString(Destinations.BluetoothDevices.Parameters.MODE.name)
                    ?: Destinations.BluetoothDevices.Mode.AA_PROXY_RS_BT_MAC.name
            )
        }.getOrDefault(Destinations.BluetoothDevices.Mode.AA_PROXY_RS_BT_MAC)
        configKey = args?.getString(Destinations.BluetoothDevices.Parameters.CONFIG_KEY.name)
        _title.value = args?.getString(Destinations.BluetoothDevices.Parameters.TITLE.name, navController.context.getString(R.string.aa_proxy_rs_bluetooth_device)) ?: navController.context.getString(R.string.aa_proxy_rs_bluetooth_device)
        _description.value = args?.getString(Destinations.BluetoothDevices.Parameters.DESCRIPTION.name, navController.context.getString(R.string.select_paired_device)) ?: navController.context.getString(R.string.select_paired_device)
    }

    private fun refreshSelectedConfiguredAddress(context: Context) {
        _selectedConfiguredAddress.value = when (mode) {
            Destinations.BluetoothDevices.Mode.AA_PROXY_RS_BT_MAC -> SettingsCache.getSetting(context, SETTINGS_KEYS.AA_PROXY_RS_BT_MAC)
            Destinations.BluetoothDevices.Mode.CONFIG_ENTRY -> null
        }
    }

    private val discoveryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    val device = intent.bluetoothDeviceExtra() ?: return
                    val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE)
                        .takeUnless { it == Short.MIN_VALUE }
                    upsertDevice(device.toLocalItem(LocalBluetoothDeviceSource.SCAN, rssi))
                }

                BluetoothAdapter.ACTION_DISCOVERY_STARTED -> {
                    _isScanning.value = true
                }

                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _isScanning.value = false
                }

                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    val device = intent.bluetoothDeviceExtra() ?: return
                    upsertDevice(device.toLocalItem(LocalBluetoothDeviceSource.BONDED, null))
                    if (device.address.equals(pendingBondAddress, ignoreCase = true)) {
                        when (device.bondState) {
                            BluetoothDevice.BOND_BONDED -> saveSelectedDevice(context, device.address)
                            BluetoothDevice.BOND_NONE -> {
                                pendingBondAddress = null
                                _error.value = context.getString(R.string.bluetooth_pairing_failed_or_cancelled)
                            }
                        }
                    }
                }
            }
        }
    }

    fun loadBondedDevices(context: Context) {
        _error.value = null
        val currentAdapter = adapter
        if (currentAdapter == null) {
            _error.value = context.getString(R.string.bluetooth_adapter_not_available)
            return
        }
        if (!hasBluetoothConnectPermission(context)) {
            _error.value = context.getString(R.string.bluetooth_permission_required)
            return
        }

        runCatching {
            currentAdapter.bondedDevices.orEmpty().forEach { device ->
                upsertDevice(device.toLocalItem(LocalBluetoothDeviceSource.BONDED, null))
            }
        }.onFailure {
            _error.value = it.message ?: context.getString(R.string.bluetooth_load_paired_failed)
        }
    }

    fun startDiscovery(context: Context) {
        _error.value = null
        val currentAdapter = adapter
        if (currentAdapter == null) {
            _error.value = context.getString(R.string.bluetooth_adapter_not_available)
            return
        }
        if (!hasRequiredScanPermissions(context)) {
            _error.value = context.getString(R.string.bluetooth_scan_permission_required)
            return
        }

        runCatching {
            registerReceiverIfNeeded(context)
            @SuppressLint("MissingPermission")
            if (currentAdapter.isDiscovering) currentAdapter.cancelDiscovery()
            @SuppressLint("MissingPermission")
            val started = currentAdapter.startDiscovery()
            _isScanning.value = started
            if (!started) _error.value = context.getString(R.string.bluetooth_discovery_could_not_start)
        }.onFailure {
            _isScanning.value = false
            _error.value = it.message ?: context.getString(R.string.bluetooth_discovery_failed)
        }
    }

    fun stopDiscovery(context: Context) {
        val currentAdapter = adapter
        runCatching {
            if (currentAdapter != null && hasRequiredScanPermissions(context)) {
                @SuppressLint("MissingPermission")
                if (currentAdapter.isDiscovering) currentAdapter.cancelDiscovery()
            }
        }
        _isScanning.value = false
    }

    fun clearSelectedDevice(context: Context) {
        if (mode == Destinations.BluetoothDevices.Mode.AA_PROXY_RS_BT_MAC) {
            SettingsCache.setSetting(context, SETTINGS_KEYS.AA_PROXY_RS_BT_MAC, "")
            BtBridge.clearBtSetupSkipped(context)
            BtBridge.resetAuthUiState()
            _selectedConfiguredAddress.value = ""
        }
        _selectedAddress.value = null
    }

    @SuppressLint("MissingPermission")
    fun selectDevice(context: Context, item: BluetoothDeviceItem) {
        _error.value = null
        val currentAdapter = adapter ?: run {
            _error.value = context.getString(R.string.bluetooth_adapter_not_available)
            return
        }
        if (!hasBluetoothConnectPermission(context)) {
            _error.value = context.getString(R.string.bluetooth_permission_required)
            return
        }

        stopDiscovery(context)

        val device = runCatching { currentAdapter.getRemoteDevice(item.address) }.getOrNull() ?: run {
            _error.value = context.getString(R.string.bluetooth_open_selected_device_failed)
            return
        }

        if (device.bondState == BluetoothDevice.BOND_BONDED) {
            saveSelectedDevice(context, device.address)
            return
        }

        registerReceiverIfNeeded(context)
        pendingBondAddress = device.address
        val started = runCatching { device.createBond() }.getOrDefault(false)
        if (!started) {
            pendingBondAddress = null
            _error.value = context.getString(R.string.bluetooth_pairing_could_not_start)
        }
    }

    private fun saveSelectedDevice(context: Context, address: String) {
        pendingBondAddress = null
        when (mode) {
            Destinations.BluetoothDevices.Mode.AA_PROXY_RS_BT_MAC -> {
                SettingsCache.setSetting(context, SETTINGS_KEYS.AA_PROXY_RS_BT_MAC, address)
                BtBridge.clearBtSetupSkipped(context)
                _selectedConfiguredAddress.value = address
                pendingSelectedAddressForClose = address
                viewModelScope.launch(Dispatchers.IO) {
                    BtBridge.reconnectForDeviceSelection(context.applicationContext)
                }
            }

            Destinations.BluetoothDevices.Mode.CONFIG_ENTRY -> {
                updateConfigEntryAndClose(address)
            }
        }
    }

    fun provisionBluetoothAuth(context: Context) {
        BtBridge.provisionAuth(context.applicationContext)
    }

    fun skipBluetoothSetup(context: Context) {
        pendingSelectedAddressForClose = null
        pendingBondAddress = null
        SettingsCache.setSetting(context, SETTINGS_KEYS.AA_PROXY_RS_BT_MAC, "")
        SettingsCache.setSetting(context, SETTINGS_KEYS.COMPANION_BT_AUTH_TOKEN, "")
        BtBridge.setBtSetupSkipped(context, true)
        _selectedConfiguredAddress.value = ""
        _closeWithoutResult.value = true
    }

    private fun updateConfigEntryAndClose(address: String) {
        val key = configKey?.takeIf { it.isNotBlank() } ?: run {
            Log.w(TAG, "CONFIG_ENTRY mode selected without CONFIG_KEY")
            _selectedConfiguredAddress.value = address
            _selectedAddress.value = address
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val result = WService.call(errorHandled = true) {
                WService.instance().webApi.updateConfigEntry(ConfigEntryUpdate(key = key, value = address))
            }
            if (result !is ServiceResult.Success) {
                Log.w(TAG, "Failed to update config-entry key=$key value=$address result=$result")
            }
            withContext(Dispatchers.Main) {
                _selectedConfiguredAddress.value = address
                _selectedAddress.value = address
            }
        }
    }

    private fun registerReceiverIfNeeded(context: Context) {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        ContextCompat.registerReceiver(
            context,
            discoveryReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED,
        )
        receiverRegistered = true
    }

    private fun upsertDevice(device: BluetoothDeviceItem?) {
        if (device == null) return
        val next = _devices.value
            .filterNot { it.address.equals(device.address, ignoreCase = true) }
            .plus(device)
            .sortedWith(
                compareByDescending<BluetoothDeviceItem> { it.isPaired }
                    .thenBy { it.displayName.lowercase() }
                    .thenBy { it.address }
            )
        _devices.value = next
        filter()
    }

    fun toggleTypeFilter(filter: BluetoothDeviceTypeFilter) {
        val current = _selectedTypeFilters.value
        _selectedTypeFilters.value = if (filter in current) current - filter else current + filter
        filter()
    }

    fun clearTypeFilters() {
        _selectedTypeFilters.value = emptySet()
        filter()
    }

    fun filter() {
        val selectedFilters = _selectedTypeFilters.value
        _filteredDevices.value = if (selectedFilters.isEmpty()) {
            _devices.value
        } else {
            _devices.value.filter { device -> device.matchesAnyTypeFilter(selectedFilters) }
        }
    }

    private fun BluetoothDeviceItem.matchesAnyTypeFilter(filters: Set<BluetoothDeviceTypeFilter>): Boolean {
        return filters.any { filter ->
            when (filter) {
                BluetoothDeviceTypeFilter.CLASSIC -> type == BluetoothDevice.DEVICE_TYPE_CLASSIC || type == BluetoothDevice.DEVICE_TYPE_DUAL
                BluetoothDeviceTypeFilter.BLE -> type == BluetoothDevice.DEVICE_TYPE_LE || type == BluetoothDevice.DEVICE_TYPE_DUAL
            }
        }
    }

    private fun hasBluetoothConnectPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun hasRequiredScanPermissions(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    private fun BluetoothDevice.toLocalItem(source: LocalBluetoothDeviceSource, rssi: Short?): BluetoothDeviceItem? {
        return runCatching {
            BluetoothDeviceItem(
                name = name,
                address = address,
                bondState = bondState,
                type = type,
                source = source,
                rssi = rssi,
            )
        }.getOrNull()
    }

    private fun Intent.bluetoothDeviceExtra(): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }
}
