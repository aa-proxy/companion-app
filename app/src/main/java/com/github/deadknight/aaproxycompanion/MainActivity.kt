package com.github.deadknight.aaproxycompanion

import android.Manifest
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.car.app.connection.CarConnection
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.facebook.flipper.plugins.network.FlipperOkhttpInterceptor
import com.github.deadknight.aaproxycompanion.service.BtBridge
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.models.SETTINGS_KEYS
import com.github.deadknight.aaproxycompanion.ui.Destinations
import com.github.deadknight.aaproxycompanion.ui.aa.AAScreen
import com.github.deadknight.aaproxycompanion.ui.bluetoothdevices.BluetoothDevicesScreen
import com.github.deadknight.aaproxycompanion.ui.config.ConfigScreen
import com.github.deadknight.aaproxycompanion.ui.console.ConsoleAAProxyScreen
import com.github.deadknight.aaproxycompanion.ui.console.ConsoleMessagesScreen
import com.github.deadknight.aaproxycompanion.ui.console.ConsoleTabDestination
import com.github.deadknight.aaproxycompanion.ui.crashreports.CrashReportsScreen
import com.github.deadknight.aaproxycompanion.ui.displayinjection.DisplayInjectionScreen
import com.github.deadknight.aaproxycompanion.ui.ev.EvScreen
import com.github.deadknight.aaproxycompanion.ui.aa.HdmiScreen
import com.github.deadknight.aaproxycompanion.ui.mediatap.MediaTapPlayerScreen
import com.github.deadknight.aaproxycompanion.ui.wasm.WasmStoreScreen
import com.github.deadknight.aaproxycompanion.ui.wasm.WasmAppsScreen
import com.github.deadknight.aaproxycompanion.ui.overlay.OverlayScreen
import com.github.deadknight.aaproxycompanion.ui.ocrcamera.OcrCameraScreen
import com.github.deadknight.aaproxycompanion.ui.navigate
import com.github.deadknight.aaproxycompanion.ui.pbd.PairedBluetoothDevicesScreen
import com.github.deadknight.aaproxycompanion.ui.pluginselector.PluginSelectorScreen
import com.github.deadknight.aaproxycompanion.ui.sdr.SdrScreen
import com.github.deadknight.aaproxycompanion.ui.sdruiprofiles.SdrUiProfilesScreen
import com.github.deadknight.aaproxycompanion.ui.settings.SettingsCache
import com.github.deadknight.aaproxycompanion.ui.settings.SettingsScreen
import com.github.deadknight.aaproxycompanion.ui.shared.LockScreenOrientation
import com.github.deadknight.aaproxycompanion.ui.shared.VEM_URL
import com.github.deadknight.aaproxycompanion.ui.shared.WEB_URL
import com.github.deadknight.aaproxycompanion.ui.theme.AAProxyCompanionTheme
import com.github.deadknight.aaproxycompanion.ui.version.VersionScreen
import com.github.deadknight.aaproxycompanion.ui.version.VersionViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch

val sharedPrefName = "VEM"
private const val PERMISSION_CAR_VENDOR_EXTENSION =
    "com.google.android.gms.permission.CAR_VENDOR_EXTENSION"

data class BusData(
    val wifiSwitch: String,
    val wifiData: String
)

data class ConfigSection(
    val key: String,
    val title: String,
)

object UploadEventBus {
    private val _uploadResultFlow = MutableSharedFlow<BusData>(replay = 1)
    val uploadResultFlow: SharedFlow<BusData> = _uploadResultFlow

    suspend fun emitResult(result: BusData) {
        _uploadResultFlow.emit(result)
    }
}

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_OPEN_DESTINATION = "open_destination"
        const val EXTRA_REQUEST_BT_PERMISSIONS = "request_bt_permissions"
        const val DESTINATION_BLUETOOTH_DEVICES = "bluetooth_devices"
    }

    var connectivityManager: ConnectivityManager? = null

    private var hasNotificationPermissionGranted = false
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            hasNotificationPermissionGranted = isGranted
            if (!isGranted) {

            } else {
                Toast.makeText(applicationContext, "notification permission granted", Toast.LENGTH_SHORT)
                    .show()
            }
        }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        // network is available for use
        override fun onAvailable(network: Network) {
            super.onAvailable(network)

            //uploadUnsavedData()
        }

        // Network capabilities have changed for the network
        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            super.onCapabilitiesChanged(network, networkCapabilities)
            //val unmetered = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        }

        // lost network connection
        override fun onLost(network: Network) {
            super.onLost(network)
        }
    }

    fun getSSID(): String? {
        val wifiInfo = (getSystemService(WIFI_SERVICE) as WifiManager?)?.connectionInfo
        val name = wifiInfo?.ssid
        return name
    }

    fun uploadUnsavedData() {
        if(getSSID() == "AAWirelessDongle") {
            val sharedPreferences = getSharedPreferences(sharedPrefName, Context.MODE_PRIVATE)
            val currentVem = sharedPreferences.getString(sharedPrefName, null)
            currentVem?.let {
                /*GlobalScope.launch(Dispatchers.IO) {
                    val result = WService.call {
                        WService.instance().webApi.sendVemModel(it)
                    }
                    when(result) {
                        is ServiceResult.Success -> {
                            sharedPreferences.edit().remove(sharedPrefName).apply()
                        }
                        else -> {

                        }
                    }
                }*/
            }
        }
    }

    fun registerNetworkChangeListener() {
        //uploadUnsavedData()

        val networkRequestBuilder = NetworkRequest.Builder()

        val networkRequest = networkRequestBuilder.addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
            .build()

        connectivityManager?.requestNetwork(networkRequest, networkCallback)
    }

    private fun requestVecPermissionIfNeeded() {
        if (ContextCompat.checkSelfPermission(
                this,
                PERMISSION_CAR_VENDOR_EXTENSION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            vecPermissionLauncher?.launch(PERMISSION_CAR_VENDOR_EXTENSION)
        } else {
            Log.d("VEC_PERMISSION", "CAR_VENDOR_EXTENSION already granted")
        }
    }


    private fun requestBluetoothPermissionsIfNeeded() {
        val permissions = requiredBluetoothPermissionsForRuntime()
        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }.toTypedArray()

        if (missing.isEmpty()) {
            BtBridge.ensureConnected(applicationContext)
        } else {
            requestBluetoothPermissionLauncher?.launch(missing)
        }
    }

    private fun requiredBluetoothPermissionsForRuntime(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.ACCESS_FINE_LOCATION,
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
            )
        }
    }

    private fun handleBtPermissionIntent(intent: android.content.Intent?) {
        if (intent?.getBooleanExtra(EXTRA_REQUEST_BT_PERMISSIONS, false) == true) {
            intent.removeExtra(EXTRA_REQUEST_BT_PERMISSIONS)
            requestBluetoothPermissionsIfNeeded()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

        requestBluetoothPermissionLauncher =
            registerForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) { isGranted: Map<String, @JvmSuppressWildcards Boolean> ->
                if (!isGranted.values.contains(false)) {
                    BtBridge.ensureConnected(applicationContext)
                    //registerNetworkChangeListener()
                    //startBluetoothScan()
                } else {
                    // Explain to the user that the feature is unavailable because the
                    // feature requires a permission that the user has denied. At the
                    // same time, respect the user's decision. Don't link to system
                    // settings in an effort to convince the user to change their
                    // decision.
                }
            }

        vecPermissionLauncher =
            registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                Log.d("VEC_PERMISSION", "CAR_VENDOR_EXTENSION granted=$granted")
            }

        handleBtPermissionIntent(intent)

        registerWifiReceiverOnce(applicationContext)

        val app = applicationContext as AAProxyCompanionApplication
        val appScope = app.applicationScope
        val debug = resources.getBoolean(R.bool.debug)
        val flipperInterceptor = FlipperOkhttpInterceptor(AAProxyCompanionApplication.networkFlipperPlugin)

        appScope.launch {
            WService.init(
                context = applicationContext,
                coroutineScope = appScope,
                urls = VEM_URL,
                deviceUrl = WEB_URL,
                debug = debug,
                interceptor = flipperInterceptor,
                force = false,
                probePath = "health.php"
            )
        }

        if(Build.VERSION.SDK_INT <= Build.VERSION_CODES.R) {
            when {
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
                        && ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.BLUETOOTH
                ) == PackageManager.PERMISSION_GRANTED
                        && ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.ACCESS_NETWORK_STATE
                ) == PackageManager.PERMISSION_GRANTED -> {
                    // Already granted
                    //Toast.makeText(this, "Already granted ✅", Toast.LENGTH_SHORT).show()
                }

                shouldShowRequestPermissionRationale(Manifest.permission.BLUETOOTH)
                        || shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)
                        || shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_NETWORK_STATE) -> {
                    // Explain to the user why this permission is needed, then request again
                    AlertDialog.Builder(this)
                        .setTitle("Permission Required")
                        .setMessage("This app needs Bluetooth and Location permission to connect to devices.")
                        .setPositiveButton("OK") { _, _ ->
                            requestBluetoothPermissionLauncher?.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.BLUETOOTH,
                                    Manifest.permission.ACCESS_NETWORK_STATE,
                                    PERMISSION_CAR_VENDOR_EXTENSION
                                )
                            )
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                }
                else -> {
                    // Directly request permission
                    requestBluetoothPermissionLauncher?.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.BLUETOOTH,
                            Manifest.permission.ACCESS_NETWORK_STATE,
                            PERMISSION_CAR_VENDOR_EXTENSION
                        )
                    )
                }
            }
        }
        else {
            when {
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.BLUETOOTH_SCAN
                ) == PackageManager.PERMISSION_GRANTED
                        && ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.BLUETOOTH_CONNECT
                ) == PackageManager.PERMISSION_GRANTED
                        && ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                        && ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.ACCESS_NETWORK_STATE
                ) == PackageManager.PERMISSION_GRANTED -> {
                    // Already granted
                    //Toast.makeText(this, "Already granted ✅", Toast.LENGTH_SHORT).show()
                }

                shouldShowRequestPermissionRationale(Manifest.permission.BLUETOOTH_SCAN)
                        || shouldShowRequestPermissionRationale(Manifest.permission.BLUETOOTH_CONNECT)
                        || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
                        || shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_NETWORK_STATE)
                             -> {
                    // Explain to the user why this permission is needed, then request again
                    AlertDialog.Builder(this)
                        .setTitle("Permission Required")
                        .setMessage("This app needs Bluetooth and Location permission to connect to devices.")
                        .setPositiveButton("OK") { _, _ ->
                            requestBluetoothPermissionLauncher?.launch(
                                arrayOf(
                                    Manifest.permission.BLUETOOTH_SCAN,
                                    Manifest.permission.BLUETOOTH_CONNECT,
                                    Manifest.permission.POST_NOTIFICATIONS,
                                    Manifest.permission.ACCESS_NETWORK_STATE,
                                    PERMISSION_CAR_VENDOR_EXTENSION
                                )
                            )
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                }
                else -> {
                    // You can directly ask for the permission.
                    // The registered ActivityResultCallback gets the result of this request.
                    requestBluetoothPermissionLauncher?.launch(
                        arrayOf(
                            Manifest.permission.BLUETOOTH_CONNECT,
                            Manifest.permission.BLUETOOTH_SCAN,
                            Manifest.permission.POST_NOTIFICATIONS,
                            Manifest.permission.ACCESS_NETWORK_STATE,
                            PERMISSION_CAR_VENDOR_EXTENSION
                        )
                    )
                }
            }
        }


        enableEdgeToEdge()
        setContent {
            AAProxyCompanionTheme {
                RootScreen()
            }
        }
    }


    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleBtPermissionIntent(intent)
    }

    override fun onDestroy() {
        super.onDestroy()

        try {
            unregisterReceiver(wifiConnectedReceiver)
        } catch (_: Exception) {
        }
    }
}

object RootScreenValues {
    var progressVisible: MutableState<Boolean> = mutableStateOf(false)
    var toolbarTitle: MutableState<String> = mutableStateOf("")
    var toolbarSubtitle: MutableState<String> = mutableStateOf("")
    var rootActions: MutableState<@Composable (() -> Unit)?> = mutableStateOf(null)
    var configSections: MutableState<List<ConfigSection>> = mutableStateOf(emptyList())
    var configSectionMenuOpen: MutableState<Boolean> = mutableStateOf(false)
}

var requestBluetoothPermissionLauncher: ActivityResultLauncher<Array<String>>? = null
private var vecPermissionLauncher: ActivityResultLauncher<String>? = null

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RootScreen() {

    LockScreenOrientation()

    val configuration = LocalConfiguration.current

    val versionViewModel: VersionViewModel = viewModel()
    val appVersion = versionViewModel.appVersion.collectAsStateWithLifecycle().value
    val updateContext = LocalContext.current.applicationContext
    val checkAppUpdate = SettingsCache.getSetting(updateContext, SETTINGS_KEYS.CHECK_APP_UPDATE).toBoolean()
    val showVersionDialog = remember { mutableStateOf(false) }
    if(checkAppUpdate) {
        LaunchedEffect(Unit) {
            versionViewModel.getVersionInfo(updateContext, includeBinary = false)
        }
        LaunchedEffect(appVersion.value) {
            if (versionViewModel.isAppVersionOlder())
                showVersionDialog.value = true
        }
    }

    val isAAActive = rememberAndroidAutoActive()

    val navController = rememberNavController()
    val activity = LocalContext.current as? MainActivity
    LaunchedEffect(activity?.intent) {
        if (activity?.intent?.getStringExtra(MainActivity.EXTRA_OPEN_DESTINATION) == MainActivity.DESTINATION_BLUETOOTH_DEVICES) {
            navController.navigate(Destinations.BluetoothDevices.route, Bundle())
            activity.intent.removeExtra(MainActivity.EXTRA_OPEN_DESTINATION)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val startDestination = TabDestination.CONFIG
    var selectedDestination by rememberSaveable { mutableIntStateOf(startDestination.ordinal) }
    var selectedConsoleDestination by rememberSaveable { mutableIntStateOf(ConsoleTabDestination.AA_PROXY.ordinal) }


    // Control TopBar and BottomBar
    /*when (currentRoute) {

    }*/

    Destinations.routeMap[currentRoute]?.let {
        if (it.title != R.string.empty) {
            RootScreenValues.toolbarTitle.value = stringResource(it.title)
        } else {
            RootScreenValues.toolbarTitle.value = ""
        }
        if (it.subTitle != R.string.empty) {
            RootScreenValues.toolbarSubtitle.value = stringResource(it.subTitle)
        } else {
            RootScreenValues.toolbarSubtitle.value = ""
        }
    }

    Scaffold(
        topBar = {
            if(currentRoute == ConsoleTabDestination.AA_PROXY.route
                || currentRoute == ConsoleTabDestination.MESSAGES.route
                || currentRoute == Destinations.PluginSelector.route
                || currentRoute == Destinations.PairedBluetoothDevices.route
                || currentRoute == Destinations.BluetoothDevices.route
                || currentRoute == Destinations.Version.route
                || currentRoute == Destinations.SDR.route
                || currentRoute == Destinations.SDRUIProfiles.route
                || currentRoute == Destinations.CrashReporter.route
                || currentRoute == Destinations.Overlay.route
                || currentRoute == Destinations.WasmStore.route
                || currentRoute == Destinations.WasmApps.route
                || currentRoute == Destinations.DisplayInjection.route
                || currentRoute == Destinations.Hdmi.route
                || currentRoute == Destinations.MediaTap.route
                || currentRoute == Destinations.BluetoothDevices.route) {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            RootScreenValues.toolbarTitle.value,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    navigationIcon = {
                        IconButton(onClick = {
                            navController.navigateUp()
                        }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = null
                            )
                        }
                    },
                    actions = {
                        RootScreenValues.rootActions.value?.invoke()
                    }
                )
            }
            else {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            RootScreenValues.toolbarTitle.value,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    navigationIcon = {
                        if (currentRoute == TabDestination.CONFIG.route) {
                            IconButton(onClick = {
                                RootScreenValues.configSectionMenuOpen.value = true
                            }) {
                                Icon(
                                    imageVector = Icons.Default.List,
                                    contentDescription = stringResource(R.string.config_menu)
                                )
                            }
                        }
                    },
                    actions = {
                        RootScreenValues.rootActions.value?.invoke()
                    }
                )
            }
        },
        bottomBar = {
            if(currentRoute == ConsoleTabDestination.AA_PROXY.route
                || currentRoute == ConsoleTabDestination.MESSAGES.route) {
                NavigationBar(
                    /*windowInsets = WindowInsets.systemBars
                        .only(WindowInsetsSides.Horizontal)*/
                ) {
                    ConsoleTabDestination.entries.forEachIndexed { index, destination ->
                        NavigationBarItem(
                            selected = selectedConsoleDestination == index,
                            onClick = {
                                navController.navigate(route = destination.route)
                                selectedConsoleDestination = index
                            },
                            icon = {
                                Icon(
                                    destination.icon,
                                    contentDescription = stringResource(destination.label)
                                )
                            },
                            label = { Text(stringResource(destination.label)) }
                        )
                    }
                }
            }
            else if(currentRoute == Destinations.PluginSelector.route
                || currentRoute == Destinations.PairedBluetoothDevices.route
                || currentRoute == Destinations.BluetoothDevices.route
                || currentRoute == Destinations.Version.route
                || currentRoute == Destinations.SDR.route
                || currentRoute == Destinations.SDRUIProfiles.route
                || currentRoute == Destinations.CrashReporter.route
                || currentRoute == Destinations.Overlay.route
                || currentRoute == Destinations.WasmStore.route
                || currentRoute == Destinations.WasmApps.route
                || currentRoute == Destinations.DisplayInjection.route
                || currentRoute == Destinations.Hdmi.route
                || currentRoute == Destinations.MediaTap.route
                || currentRoute == Destinations.BluetoothDevices.route) {

            }
            else {
                NavigationBar(
                    /*windowInsets = WindowInsets.systemBars
                        .only(WindowInsetsSides.Horizontal)*/
                ) {
                    TabDestination.entries.forEachIndexed { index, destination ->
                        NavigationBarItem(
                            selected = selectedDestination == index,
                            onClick = {
                                navController.navigate(route = destination.route)
                                selectedDestination = index
                            },
                            icon = {
                                Icon(
                                    destination.icon,
                                    contentDescription = stringResource(destination.label)
                                )
                            },
                            label = { Text(stringResource(destination.label)) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding)) {
            AppNavHost(navController, startDestination, modifier = Modifier)
            if(showVersionDialog.value) {
                AlertDialog(
                    icon = {
                        Image(Icons.Default.Info, contentDescription = stringResource(R.string.info))
                    },
                    title = {
                        Text(text = stringResource(R.string.app_update_available))
                    },
                    text = {
                        Text(text = stringResource(R.string.you_can_download_new_app_update))
                    },
                    dismissButton = {
                    },
                    onDismissRequest = {
                        showVersionDialog.value = false
                    },
                    confirmButton = {
                        Button(onClick = {
                            navController.navigate(Destinations.Version.route, Bundle())
                        }) {
                            Text(stringResource(R.string.ok))
                        }
                    },
                )
            }
        }
    }
}

enum class TabDestination(
    val route: String,
    val label: Int,
    val icon: ImageVector
) {
    CONFIG("config", R.string.config, Icons.Default.DeveloperMode),
    EV("ev", R.string.ev, Icons.Default.ElectricBolt),
    //OCR("ocr", R.string.camera_ocr, Icons.Default.CameraAlt),
    AA("aa", R.string.aa, Icons.Default.Android),
    SETTINGS("settings", R.string.settings, Icons.Default.Settings)
}

@Composable
fun AppNavHost(
    navController: NavHostController,
    startDestination: TabDestination,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController,
        startDestination = startDestination.route
    ) {
        TabDestination.entries.forEach { destination ->
            composable(destination.route) {
                when (destination) {
                    TabDestination.CONFIG -> ConfigScreen(modifier, navController)
                    TabDestination.EV -> EvScreen(modifier, navController)
                    //TabDestination.OCR -> OcrCameraScreen(modifier, navController)
                    TabDestination.AA -> AAScreen(modifier, navController)
                    TabDestination.SETTINGS -> SettingsScreen(modifier, navController)
                }
            }
        }
        ConsoleTabDestination.entries.forEach { destination ->
            composable(destination.route) {
                when (destination) {
                    ConsoleTabDestination.AA_PROXY -> ConsoleAAProxyScreen(modifier, navController)
                    ConsoleTabDestination.MESSAGES -> ConsoleMessagesScreen(modifier, navController)
                }
            }
        }
        composable(Destinations.PluginSelector.route) { PluginSelectorScreen(modifier, navController) }
        composable(Destinations.PairedBluetoothDevices.route) { PairedBluetoothDevicesScreen(modifier, navController) }
        composable(Destinations.Version.route) { VersionScreen(modifier, navController) }
        composable(Destinations.SDR.route) { SdrScreen(modifier, navController) }
        composable(Destinations.SDRUIProfiles.route) { SdrUiProfilesScreen(modifier, navController) }
        composable(Destinations.CrashReporter.route) { CrashReportsScreen(modifier, navController) }
        composable(Destinations.DisplayInjection.route) { DisplayInjectionScreen(modifier, navController) }
        composable(Destinations.Hdmi.route) { HdmiScreen(modifier, navController) }
        composable(Destinations.Overlay.route) { OverlayScreen(modifier) }
        composable(Destinations.WasmStore.route) { WasmStoreScreen(modifier) }
        composable(Destinations.WasmApps.route) { WasmAppsScreen(modifier) }
        composable(Destinations.MediaTap.route) { MediaTapPlayerScreen(modifier, navController) }
        composable(Destinations.BluetoothDevices.route) { BluetoothDevicesScreen(modifier, navController) }
    }
}

@Composable
fun rememberAndroidAutoActive(): State<Boolean> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val isAndroidAutoActive = remember { mutableStateOf(false) }

    DisposableEffect(context, lifecycleOwner) {
        val carConnection = CarConnection(context)

        val observer = Observer<Int> { type ->
            isAndroidAutoActive.value =
                type == CarConnection.CONNECTION_TYPE_PROJECTION
        }

        carConnection.type.observe(lifecycleOwner, observer)

        onDispose {
            carConnection.type.removeObserver(observer)
        }
    }

    return isAndroidAutoActive
}

@Composable
@Preview
fun RootScreenPreview() {
    AAProxyCompanionTheme {
        RootScreen()
    }
}
