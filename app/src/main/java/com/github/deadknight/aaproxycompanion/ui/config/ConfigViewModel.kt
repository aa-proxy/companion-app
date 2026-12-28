package com.github.deadknight.aaproxycompanion.ui.config

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.toMutableStateMap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.RootScreenValues
import com.github.deadknight.aaproxycompanion.service.BtBridge
import com.github.deadknight.aaproxycompanion.service.INTENT_CONFIG_CONNECTED
import com.github.deadknight.aaproxycompanion.service.INTENT_WIFI_CONNECTED
import com.github.deadknight.aaproxycompanion.service.SerializerMoshi
import com.github.deadknight.aaproxycompanion.service.ServiceResult
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.models.ConfigJson
import com.github.deadknight.aaproxycompanion.service.apis.models.ConfigValue
import com.github.deadknight.aaproxycompanion.service.apis.models.ConfigValueFlat
import com.github.deadknight.aaproxycompanion.service.apis.models.ConfigValues
import com.github.deadknight.aaproxycompanion.service.apis.models.ConfigValuesFlat
import com.github.deadknight.aaproxycompanion.service.apis.models.SETTINGS_KEYS
import com.github.deadknight.aaproxycompanion.ui.Destinations
import com.github.deadknight.aaproxycompanion.ui.console.ConsoleTabDestination
import com.github.deadknight.aaproxycompanion.ui.navigate
import com.github.deadknight.aaproxycompanion.ui.settings.SettingsCache
import com.github.deadknight.aaproxycompanion.ui.shared.ComposableLifecycleHandler
import com.github.deadknight.aaproxycompanion.ui.shared.fromJson
import com.github.deadknight.aaproxycompanion.ui.shared.saveFile
import com.github.deadknight.aaproxycompanion.ui.shared.toJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.IOException
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

var StopBt = false

class ConfigViewModel : ViewModel() {
    companion object {
        const val SECTION_ARGUMENT = "config_section"
    }

    private val _originalConfigJson = MutableStateFlow(mutableStateOf(ConfigValuesFlat()))
    val originalConfigJson = _originalConfigJson.asStateFlow()

    private val _configJson = MutableStateFlow(mutableStateListOf<ConfigValueFlat>())
    val configJson = _configJson.asStateFlow()

    private val _configData = MutableStateFlow(mutableStateMapOf<String, Any?>())
    val configData = _configData.asStateFlow()

    private val _isLoading = MutableStateFlow(mutableStateOf(true))
    val isLoading = _isLoading.asStateFlow()

    private val _error = MutableStateFlow(mutableStateOf(false))
    val error = _error.asStateFlow()

    private val _errorStr = MutableStateFlow(mutableStateOf(""))
    val errorStr = _errorStr.asStateFlow()

    private val _successDialog = MutableStateFlow(mutableStateOf(false))
    val successDialog = _successDialog.asStateFlow()

    private val _expanded = MutableStateFlow(mutableStateOf(false))
    private val expanded = _expanded.asStateFlow()

    private lateinit var keyTypeMap: MutableMap<String, String>

    private var configSchema: ConfigJson? = null
    private val collapsedSections = mutableStateMapOf<String, Boolean>()

    private var pendingConnectionErrorJob: Job? = null

    lateinit var createOutputLauncher: ManagedActivityResultLauncher<String, Uri?>

    private val _lastFilter = MutableStateFlow(mutableStateOf(""))
    val lastFilter = _lastFilter.asStateFlow()

    private val configConnectedListener = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            StopBt = true
            getConfig(context)
        }
    }

    @Composable
    fun Init(navController: NavController) {
        ComposableLifecycleHandler { event ->
            if (event == Lifecycle.Event.ON_START) {
                RootScreenValues.rootActions.value = {
                    val expandedPar = expanded.collectAsStateWithLifecycle().value
                    val context = LocalContext.current

                    IconButton(onClick = {
                        updateConfig(navController.context)
                    }) {
                        Icon(Icons.Default.Save, null)
                    }
                    IconButton(
                        onClick = {
                            expandedPar.value = true
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = stringResource(R.string.config_menu)
                        )
                    }
                    DropdownMenu(
                        expanded = expandedPar.value,
                        onDismissRequest = { expandedPar.value = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.apply_restart)
                                )
                            },
                            onClick = {
                                expandedPar.value = false
                                restart(context)
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.reboot_device)
                                )
                            },
                            onClick = {
                                expandedPar.value = false
                                reboot(context)
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(stringResource(R.string.log_messages))
                            },
                            onClick = {
                                expandedPar.value = false
                                navController.navigate(ConsoleTabDestination.AA_PROXY.route, Bundle())
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(stringResource(R.string.crash_reporter))
                            },
                            onClick = {
                                expandedPar.value = false
                                navController.navigate(Destinations.CrashReporter.route, Bundle())
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.backup_device_last_backup,
                                        if(SettingsCache.getSetting(context, SETTINGS_KEYS.LAST_BACKUP) != null) {
                                            val str = SettingsCache.getSetting(
                                                context,
                                                SETTINGS_KEYS.LAST_BACKUP
                                            )
                                            try {
                                                val dt = OffsetDateTime.parse(str)
                                                DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
                                                dt.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM))
                                            } catch (ex: Exception) {
                                                str.toString()
                                            }
                                        }
                                        else
                                            stringResource(R.string.unknown))
                                )
                            },
                            onClick = {
                                expandedPar.value = false
                                backupDevice(navController.context)
                            }
                        )
                        if (SettingsCache.getSetting(context, SETTINGS_KEYS.LAST_BACKUP) != null) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.export_backup)
                                    )
                                },
                                onClick = {
                                    expandedPar.value = false
                                    // The picker creates the target file right away, so
                                    // only open it when there is something to export.
                                    if (hasLocalBackup(context)) {
                                        createOutputLauncher.launch("backup.zip")
                                    } else {
                                        Toast.makeText(context, context.getString(R.string.no_backup_to_export), Toast.LENGTH_LONG).show()
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(stringResource(R.string.restore))
                                },
                                onClick = {
                                    expandedPar.value = false
                                    restoreDevice(navController.context)
                                }
                            )
                        }
                    }
                }

                ContextCompat.registerReceiver(navController.context.applicationContext, configConnectedListener, IntentFilter(INTENT_CONFIG_CONNECTED), ContextCompat.RECEIVER_EXPORTED)

                viewModelScope.launch(Dispatchers.IO) {
                    delay(2000)
                    getConfig(navController.context)
                }
            }
            else if (event == Lifecycle.Event.ON_STOP) {
                RootScreenValues.rootActions.value = null
                navController.context.applicationContext.unregisterReceiver(configConnectedListener)
            }
        }
    }

    private fun updateConfigValues(result: Map<*, *>) {
        _configData.value = result.map {
            it.key.toString() to when(keyTypeMap[it.key]) {
                "string", "select", "radio" -> {
                    if(it.value == null)
                        null
                    else
                        it.value.toString()
                }
                "integer" -> {
                    if(it.value == null)
                        null
                    else
                        it.value.toString().toFloat().toInt()
                }
                "boolean" -> {
                    if(it.value == null)
                        null
                    else
                        it.value.toString().toBoolean()
                }
                "multi-select" -> {
                    when (val raw = it.value) {
                        null -> null
                        is List<*> -> raw.mapNotNull { item -> item?.toString()?.trim() }.filter { item -> item.isNotEmpty() }.joinToString(",")
                        else -> raw.toString()
                    }
                }
                else -> { null }
            }
        }.toMutableStateMap()
        filter()
        _isLoading.value.value = false
    }

    private fun updateConfigData(context: Context, configJsonData: ConfigJson) {
        configSchema = configJsonData
        keyTypeMap = mutableMapOf()
        collectConfigKeyTypes(configJsonData)
        rebuildConfigList()
        getConfigData(context)
    }

    private fun collectConfigKeyTypes(configJsonData: ConfigJson) {
        keyTypeMap.clear()
        configJsonData.titles?.forEach { section ->
            collectConfigKeyTypes(section)
        }
    }

    private fun collectConfigKeyTypes(section: ConfigValues) {
        section.values?.forEach { entry ->
            keyTypeMap[entry.key] = entry.value.typ ?: "string"
        }
        section.subsections?.forEach { subsection ->
            collectConfigKeyTypes(subsection)
        }
    }

    private fun rebuildConfigList() {
        val rows = buildConfigRows(_lastFilter.value.value)
        _originalConfigJson.value.value = ConfigValuesFlat(buildConfigRows(""))
        _configJson.value.clear()
        _configJson.value.addAll(rows)
    }

    private fun buildConfigRows(search: String): MutableList<ConfigValueFlat> {
        val schema = configSchema
        if (schema == null) {
            return mutableListOf()
        }

        val allRows = mutableListOf<ConfigValueFlat>()
        schema.titles?.forEach { section ->
            flattenConfigSection(
                section = section,
                parentPath = "",
                depth = 0,
                ignoreCollapsed = search.isNotEmpty(),
                out = allRows
            )
        }

        if (search.isEmpty()) {
            return allRows
        }

        return allRows.filter { row ->
            row.key.contains(search, ignoreCase = true) ||
                row.title?.contains(search, ignoreCase = true) == true ||
                row.value.description?.contains(search, ignoreCase = true) == true
        }.toMutableList()
    }

    private fun flattenConfigSection(
        section: ConfigValues,
        parentPath: String,
        depth: Int,
        ignoreCollapsed: Boolean,
        out: MutableList<ConfigValueFlat>
    ) {
        if (!isRequiresSatisfied(section.requires)) {
            return
        }

        val rawTitle = section.title.orEmpty()
        val sectionPath = when {
            parentPath.isEmpty() -> rawTitle
            rawTitle.isEmpty() -> parentPath
            else -> "$parentPath/$rawTitle"
        }
        val sectionId = "__section:$sectionPath"
        if (!collapsedSections.containsKey(sectionId)) {
            collapsedSections[sectionId] = section.collapsedByDefault == true
        }

        if (rawTitle.isNotEmpty()) {
            val title = if (depth == 0) {
                rawTitle
            } else {
                "${"  ".repeat((depth - 1).coerceAtLeast(0))}↳ $rawTitle"
            }
            out.add(ConfigValueFlat(title, sectionId, ConfigValue()))
        }

        val collapsed = !ignoreCollapsed && collapsedSections[sectionId] == true
        if (collapsed) {
            return
        }

        section.values?.forEach { entry ->
            if (isRequiresSatisfied(entry.value.requires)) {
                out.add(ConfigValueFlat(null, entry.key, entry.value))
            }
        }

        section.subsections?.forEach { subsection ->
            flattenConfigSection(
                section = subsection,
                parentPath = sectionPath,
                depth = depth + 1,
                ignoreCollapsed = ignoreCollapsed,
                out = out
            )
        }
    }

    private fun isRequiresSatisfied(requires: Any?): Boolean {
        return when (requires) {
            null -> true
            is String -> isTruthyConfigValue(_configData.value[requires])
            is List<*> -> requires.all { isRequiresSatisfied(it) }
            is Map<*, *> -> {
                val field = requires["field"]?.toString() ?: return true
                val currentValue = _configData.value[field]
                when {
                    requires.containsKey("equals") -> {
                        val expected = requires["equals"]?.toString()
                        configValueAsString(currentValue) == expected
                    }
                    requires.containsKey("contains") -> {
                        val expected = requires["contains"]?.toString() ?: return false
                        configValueContains(currentValue, expected)
                    }
                    else -> isTruthyConfigValue(currentValue)
                }
            }
            else -> true
        }
    }

    private fun isTruthyConfigValue(value: Any?): Boolean {
        return when (value) {
            null -> false
            is Boolean -> value
            is Number -> value.toDouble() != 0.0
            is List<*> -> value.isNotEmpty()
            is String -> {
                val normalized = value.trim()
                normalized.isNotEmpty() &&
                    !normalized.equals("false", ignoreCase = true) &&
                    normalized != "0"
            }
            else -> true
        }
    }

    private fun configValueAsString(value: Any?): String? {
        return when (value) {
            null -> null
            is Boolean -> value.toString()
            is Number -> value.toString()
            is List<*> -> value.joinToString(",") { it?.toString().orEmpty() }
            else -> value.toString()
        }
    }

    private fun configValueContains(value: Any?, expected: String): Boolean {
        return when (value) {
            is List<*> -> value.any { it?.toString() == expected }
            is String -> value.split(",").map { it.trim() }.contains(expected)
            else -> configValueAsString(value) == expected
        }
    }

    fun isSectionCollapsed(sectionId: String): Boolean {
        if (!sectionId.startsWith("__section:")) {
            return false
        }
        if (_lastFilter.value.value.isNotEmpty()) {
            return false
        }
        return collapsedSections[sectionId] == true
    }

    fun toggleSection(sectionId: String) {
        if (!sectionId.startsWith("__section:")) {
            return
        }
        collapsedSections[sectionId] = !(collapsedSections[sectionId] ?: false)
        filter()
    }

    fun onConfigFieldChanged() {
        filter()
    }

    private fun hasLoadedConfig(): Boolean {
        return _configJson.value.isNotEmpty() || _configData.value.isNotEmpty()
    }

    private fun clearState() {
        pendingConnectionErrorJob?.cancel()
        pendingConnectionErrorJob = null
        _error.value.value = false
        _errorStr.value.value = ""
        _isLoading.value.value = true
    }

    private fun showConnectionErrorLater(context: Context, triggerBtConnect: Boolean = true) {
        if (triggerBtConnect) {
            BtBridge.ensureConnected(context)
            BtBridge.requestDeviceSelection(context)
        }

        _error.value.value = false
        _errorStr.value.value = ""
        _isLoading.value.value = true

        pendingConnectionErrorJob?.cancel()
        pendingConnectionErrorJob = viewModelScope.launch(Dispatchers.Main) {
            delay(2_500L)

            if (WService.instance().hasConnection()) {
                getConfig(context)
                return@launch
            }

            _isLoading.value.value = false

            if (!hasLoadedConfig()) {
                _error.value.value = true
            }
        }
    }

    private fun finishConfigLoadError(context: Context, result: ServiceResult<*>) {
        when (result) {
            is ServiceResult.NetworkError -> showConnectionErrorLater(context)
            else -> {
                pendingConnectionErrorJob?.cancel()
                pendingConnectionErrorJob = null
                _isLoading.value.value = false

                if (!hasLoadedConfig()) {
                    _error.value.value = true
                }
            }
        }
    }

    fun getConfig(context: Context) {
        clearState()
        if(WService.instance().hasConnection()) {
            viewModelScope.launch(Dispatchers.IO) {
                val treeResult = WService.call(errorHandled = true) {
                    WService.instance().webApi.getConfigDataTree()
                }

                val result = when (treeResult) {
                    is ServiceResult.Success -> treeResult
                    is ServiceResult.GenericError -> {
                        WService.call(errorHandled = true) {
                            WService.instance().webApi.getConfigData()
                        }
                    }
                    else -> treeResult
                }

                when(result) {
                    is ServiceResult.Success -> {
                        viewModelScope.launch(Dispatchers.Main) {
                            updateConfigData(context, result.value)
                        }
                    }
                    else -> {
                        finishConfigLoadError(context, result)
                    }
                }
            }
        }
        else {
            showConnectionErrorLater(context)
        }
    }

    private fun getConfigData(context: Context) {
        if(WService.instance().hasConnection()) {
            viewModelScope.launch(Dispatchers.IO) {
                val result = WService.call {
                    WService.instance().webApi.getConfig()
                }
                when(result) {
                    is ServiceResult.Success -> {
                        viewModelScope.launch(Dispatchers.Main) {
                            updateConfigValues(result.value)
                        }
                    }
                    else -> {
                        finishConfigLoadError(context, result)
                    }
                }
            }
        }
        else {
            showConnectionErrorLater(context)
        }
    }

    private fun updateConfig(context: Context) {
        clearState()
        if(WService.instance().hasConnection()) {
            viewModelScope.launch(Dispatchers.IO) {
                val result = WService.call {
                    WService.instance().webApi.postConfig(SerializerMoshi.moshiKotlin.toJson(Map::class.java, _configData.value))
                }
                when(result) {
                    is ServiceResult.Success -> {
                        _isLoading.value.value = false
                        _successDialog.value.value = true
                    }
                    else -> {
                        _isLoading.value.value = false
                        error.value.value = true
                    }
                }
            }
        }
        else {
            BtBridge.requestDeviceSelection(context)
            _isLoading.value.value = false
            error.value.value = true
        }
    }

    private fun reboot(context: Context) {
        clearState()
        if(WService.instance().hasConnection()) {
            viewModelScope.launch(Dispatchers.IO) {
                val result = WService.call {
                    WService.instance().webApi.reboot()
                }
                when(result) {
                    is ServiceResult.Success -> {
                        _isLoading.value.value = false
                    }
                    else -> {
                        _isLoading.value.value = false
                        error.value.value = true
                    }
                }
            }
        } else {
            BtBridge.requestDeviceSelection(context)
            _isLoading.value.value = false
            error.value.value = true
        }
    }

    private fun restart(context: Context) {
        clearState()
        if(WService.instance().hasConnection()) {
            viewModelScope.launch(Dispatchers.IO) {
                val result = WService.call {
                    WService.instance().webApi.restart()
                }
                when(result) {
                    is ServiceResult.Success -> {
                        _isLoading.value.value = false
                    }
                    else -> {
                        _isLoading.value.value = false
                        error.value.value = true
                    }
                }
            }
        } else {
            BtBridge.requestDeviceSelection(context)
            _isLoading.value.value = false
            error.value.value = true
        }
    }

    fun backupDevice(context: Context) {
        clearState()
        if(WService.instance().hasConnection()) {
            viewModelScope.launch(Dispatchers.IO) {
                val result = WService.call {
                    WService.instance().webApi.userdataBackup()
                }
                when(result) {
                    is ServiceResult.Success -> {
                        try {
                            val location = context.getExternalFilesDir("backup")
                            val fileToBackup = File(location, "backup.zip")
                            result.value.saveFile(fileToBackup.absolutePath)
                            SettingsCache.setSetting(context, SETTINGS_KEYS.LAST_BACKUP, OffsetDateTime.now().toString())
                            _isLoading.value.value = false
                        } catch (ex: Exception) {
                            error.value.value = true
                            _isLoading.value.value = false
                        }
                    }
                    else -> {
                        _isLoading.value.value = false
                        error.value.value = true
                    }
                }
            }
        } else {
            _isLoading.value.value = false
            Toast.makeText(context, context.resources.getString(R.string.currently_not_working_on_ble), Toast.LENGTH_SHORT).show()
        }
    }

    private fun localBackupFile(context: Context): File =
        File(context.getExternalFilesDir("backup"), "backup.zip")

    private fun hasLocalBackup(context: Context): Boolean {
        val file = localBackupFile(context)
        return file.isFile && file.length() > 0L
    }

    fun exportBackup(context: Context, outputUri: Uri) {
        clearState()
        viewModelScope.launch(Dispatchers.IO) {
            val exported = try {
                val fileToExport = localBackupFile(context)
                if (!hasLocalBackup(context)) {
                    throw IOException("No backup to export")
                }
                val out = context.contentResolver.openOutputStream(outputUri, "wt")
                    ?: throw IOException("Cannot open $outputUri for writing")
                out.use { output ->
                    fileToExport.inputStream().use { input ->
                        input.copyTo(output)
                    }
                    output.flush()
                }
                true
            } catch (ex: Exception) {
                Log.e("ConfigViewModel", "Exporting backup failed: ${ex.message}", ex)
                false
            }
            if (!exported) {
                // The picker already created the document; do not leave it empty or truncated.
                try {
                    DocumentsContract.deleteDocument(context.contentResolver, outputUri)
                } catch (ex: Exception) {
                    Log.w("ConfigViewModel", "Cannot remove incomplete backup file: ${ex.message}")
                }
            }
            _isLoading.value.value = false
            if (exported) {
                _successDialog.value.value = true
            } else {
                _errorStr.value.value = context.getString(R.string.error)
            }
        }
    }

    fun restoreDevice(context: Context) {
        clearState()
        if(WService.instance().hasConnection()) {
            try {
                val location = context.getExternalFilesDir("backup")
                val fileToRestore = File(location, "backup.zip")
                val arr = fileToRestore.readBytes()
                val requestBody = arr.toRequestBody("application/zip".toMediaType())
                viewModelScope.launch(Dispatchers.IO) {
                    val result = WService.call {
                        WService.instance().webApi.userdataRestore(requestBody)
                    }
                    when (result) {
                        is ServiceResult.Success -> {
                            _isLoading.value.value = false
                        }

                        else -> {
                            _isLoading.value.value = false
                            error.value.value = true
                        }
                    }
                }
            } catch (ex: Exception) {
                _isLoading.value.value = false
            }
        } else {
            _isLoading.value.value = false
            Toast.makeText(context, context.resources.getString(R.string.currently_not_working_on_ble), Toast.LENGTH_SHORT).show()
        }
    }

    fun filter(value: String? = null) {
        if(value != null) {
            _lastFilter.value.value = value
        }

        rebuildConfigList()
    }
}