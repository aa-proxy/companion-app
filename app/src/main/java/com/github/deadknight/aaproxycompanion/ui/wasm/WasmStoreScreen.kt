package com.github.deadknight.aaproxycompanion.ui.wasm

import android.net.Uri
import java.io.IOException
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.models.WasmHookInfoDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import java.net.URI

/**
 * HTTPS catalog + local WASM manager. All installation still uses aa-proxy-rs /wasm-hooks;
 * the catalog is pinned to the aa-proxy GitHub registry (schema v2).
 */
private data class PendingStoreInstall(
    val script: WasmCatalogEntry,
    val existed: Boolean,
    val existingHash: String?,
)

@Composable
fun WasmStoreScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hooks by remember { mutableStateOf<List<WasmHookInfoDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedName by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    var confirmOverwrite by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(0) }
    var catalogLoaded by remember { mutableStateOf(false) }
    var catalogItems by remember { mutableStateOf<List<WasmCatalogEntry>>(emptyList()) }
    var catalogBusy by remember { mutableStateOf(false) }
    var catalogError by remember { mutableStateOf<String?>(null) }
    var catalogSearch by remember { mutableStateOf("") }
    var differencesOnly by remember { mutableStateOf(false) }
    var onlineRequest by remember { mutableStateOf<PendingStoreInstall?>(null) }
    var expandedInfoId by remember { mutableStateOf<String?>(null) }
    var details by remember { mutableStateOf<Map<String, WasmModuleInfo>>(emptyMap()) }
    var infoBusyId by remember { mutableStateOf<String?>(null) }
    var infoError by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    suspend fun refresh(showSpinner: Boolean = true): Boolean {
        if (showSpinner) loading = true
        return try {
            val response = WService.instance().webApi.getWasmHooks()
            if (!response.isSuccessful) throw IllegalStateException(httpFailure(response))
            hooks = response.body() ?: emptyList()
            error = null
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "Cannot list WASM hooks: ${e.message ?: e.javaClass.simpleName}"
            false
        } finally {
            if (showSpinner) loading = false
        }
    }

    suspend fun waitForWatcher(name: String) {
        // PUT returns pending: load validation belongs to the registry, not to the HTTP 200.
        repeat(8) {
            delay(500)
            if (!refresh(showSpinner = false)) return
            val hook = hooks.firstOrNull { it.name == name }
            if (hook?.loaded == true || hook?.error != null) return
        }
    }

    suspend fun upload() {
        val uri = selectedUri ?: return
        val name = selectedName.trim()
        if (!WasmImport.validName(name)) {
            error = "Use an ASCII .wasm filename (letters, digits, dots, _ or -), max 128 characters."
            return
        }
        busy = true
        error = null
        notice = null
        try {
            val bytes = withContext(Dispatchers.IO) { WasmImport.readBytes(context.contentResolver, uri) }
            val response = WService.instance().webApi.putWasmHook(
                name,
                bytes.toRequestBody("application/wasm".toMediaType()),
            )
            if (!response.isSuccessful) throw IllegalStateException(httpFailure(response))
            selectedUri = null
            selectedName = ""
            confirmOverwrite = false
            notice = "Uploaded $name. Checking hot-reload status…"
            waitForWatcher(name)
            val state = hooks.firstOrNull { it.name == name }
            notice = when {
                state?.loaded == true -> "$name loaded successfully."
                state?.error != null -> "$name was uploaded, but failed to load. See the error below."
                else -> "$name was uploaded. Still pending; tap Refresh to check its load status."
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "Upload failed: ${e.message ?: e.javaClass.simpleName}"
        } finally {
            busy = false
        }
    }

    suspend fun remove(name: String) {
        busy = true
        error = null
        notice = null
        confirmDelete = null
        try {
            val response = WService.instance().webApi.deleteWasmHook(name)
            if (!response.isSuccessful) throw IllegalStateException(httpFailure(response))
            notice = "$name deleted. Runtime unloading is handled by the file watcher."
            refresh(showSpinner = false)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "Delete failed: ${e.message ?: e.javaClass.simpleName}"
        } finally {
            busy = false
        }
    }

    suspend fun loadCatalog(force: Boolean = false) {
        catalogBusy = true
        catalogError = null
        try {
            catalogItems = WasmCatalogClient.fetchCatalog(force)
            catalogLoaded = true
            if (force) {
                expandedInfoId = null
                details = emptyMap()
                infoError = emptyMap()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Retain the previous successful list when offline.
            catalogLoaded = catalogItems.isNotEmpty()
            catalogError = "Catalog failed: ${e.message ?: e.javaClass.simpleName}"
        } finally {
            catalogBusy = false
        }
    }

    suspend fun openDetails(id: String) {
        if (expandedInfoId == id) {
            expandedInfoId = null
            return
        }
        expandedInfoId = id
        if (details.containsKey(id) || infoBusyId == id) return
        infoBusyId = id
        infoError = infoError - id
        try {
            val info = WasmCatalogClient.fetchInfo(id)
            details = details + (id to info)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            infoError = infoError + (id to (e.message ?: e.javaClass.simpleName))
        } finally {
            infoBusyId = null
        }
    }

    suspend fun preflightCompatibility(item: WasmCatalogEntry) {
        if (!item.needsCompatibility()) return
        val response = WService.instance().webApi.getWasmRuntimeInfo()
        if (!response.isSuccessful) throw IOException("Runtime compatibility unavailable (HTTP ${response.code()}); update aa-proxy-rs")
        item.checkCompatibility(response.body() ?: throw IOException("Empty runtime compatibility response"))
    }

    suspend fun installFromCatalog(confirmation: PendingStoreInstall) {
        val item = confirmation.script
        busy = true
        error = null
        notice = null
        try {
            // Require current proxy state to match what the user approved for overwrite.
            val response = WService.instance().webApi.getWasmHooks()
            if (!response.isSuccessful) throw IOException(httpFailure(response))
            val current = response.body().orEmpty().firstOrNull { it.name == item.filename }
            if ((current != null) != confirmation.existed ||
                (confirmation.existingHash != null &&
                    !confirmation.existingHash.equals(current?.sha256, ignoreCase = true))) {
                throw IOException("The installed file changed since confirmation. Refresh and retry.")
            }

            preflightCompatibility(item)
            // Do not send a single byte to the proxy until SHA-256 & WASM signature are verified.
            val bytes = WasmCatalogClient.downloadVerified(item)
            // Re-check after download, because it can take several seconds.
            val recheck = WService.instance().webApi.getWasmHooks()
            if (!recheck.isSuccessful) throw IOException(httpFailure(recheck))
            val after = recheck.body().orEmpty().firstOrNull { it.name == item.filename }
            if ((after != null) != confirmation.existed ||
                (confirmation.existingHash != null &&
                    !confirmation.existingHash.equals(after?.sha256, ignoreCase = true))) {
                throw IOException("The installed file changed during download. Nothing uploaded.")
            }
            preflightCompatibility(item)
            val installed = WService.instance().webApi.putWasmHook(
                item.filename,
                bytes.toRequestBody("application/wasm".toMediaType()),
            )
            if (!installed.isSuccessful) throw IOException(httpFailure(installed))
            waitForWatcher(item.filename)
            val hook = hooks.firstOrNull { it.name == item.filename }
            notice = when {
                hook?.error != null -> "${item.name} uploaded, but hook failed to load. Review Installed."
                hook?.loaded == true && hook.sha256 != null &&
                    !hook.sha256.equals(item.sha256, ignoreCase = true) ->
                    "${item.name} loaded but installed SHA differs. Check proxy!"
                hook?.loaded == true -> "${item.name} installed and loaded."
                else -> "${item.name} uploaded; watcher still pending. Tap Refresh."
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "Online install failed: ${e.message ?: e.javaClass.simpleName}"
        } finally {
            busy = false
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            selectedUri = uri
            selectedName = try {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    }.orEmpty()
            } catch (_: Exception) { "" }
            error = null
            notice = null
        }
    }

    LaunchedEffect(Unit) {
        refresh()
        loadCatalog()
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("WASM Store", style = MaterialTheme.typography.titleLarge)
        Text(
            "Manage hook files on aa-proxy-rs. Files are installed into the engine's active watch directory. Only install WASM modules you trust.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TabRow(selectedTabIndex = activeTab) {
            Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Online store") })
            Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Installed (${hooks.size})") })
        }

        if (activeTab == 0) {
            Text("Official aa-proxy catalog", style = MaterialTheme.typography.titleMedium)
            Text("github.com/aa-proxy/wasm-catalog-registry", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !catalogBusy && !busy,
                    onClick = { scope.launch { loadCatalog(force = true) } },
                ) { Text("Refresh catalog") }
                OutlinedButton(
                    enabled = !busy && !loading,
                    onClick = { scope.launch { refresh() } },
                ) { Text("Refresh device") }
            }
            if (catalogBusy) CircularProgressIndicator()
            catalogError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (catalogLoaded) {
                Text("Available scripts (${catalogItems.size})", style = MaterialTheme.typography.titleMedium)
                if (catalogItems.isEmpty()) {
                    Text("This catalog has no published scripts yet.")
                } else {
                    OutlinedTextField(
                        value = catalogSearch,
                        onValueChange = { catalogSearch = it.take(120) },
                        label = { Text("Search name, author or category") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("Show differing installed files", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        Switch(checked = differencesOnly, onCheckedChange = { differencesOnly = it })
                    }
                    val filtered = catalogItems.filter { script ->
                        val match = catalogSearch.isBlank() ||
                            listOf(script.name, script.author, script.category, script.filename)
                                .any { it.contains(catalogSearch.trim(), ignoreCase = true) }
                        val installed = hooks.firstOrNull { it.name == script.filename }
                        val differs = installed?.sha256 != null &&
                            !installed.sha256.equals(script.sha256, ignoreCase = true)
                        match && (!differencesOnly || differs)
                    }
                    if (filtered.isEmpty()) Text("No matching scripts.")
                    filtered.forEach { item ->
                        val local = hooks.firstOrNull { it.name == item.filename }
                        OnlineWasmCard(
                            item = item,
                            installed = local,
                            enabled = !busy && !catalogBusy && !loading,
                            onInstall = {
                                onlineRequest = PendingStoreInstall(
                                    script = item,
                                    existed = local != null,
                                    existingHash = local?.sha256,
                                )
                            },
                            info = details[item.id],
                            showInfo = expandedInfoId == item.id,
                            loadingInfo = infoBusyId == item.id,
                            infoError = infoError[item.id],
                            onDetails = { scope.launch { openDetails(item.id) } },
                        )
                    }
                }
            }
            Text(
                "Security: catalogs and modules must use HTTPS. SHA-256 is checked before upload. " +
                    "A checksum alone does not prove the publisher is trustworthy: use only catalogs you trust.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            notice?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        } else {
        com.github.deadknight.aaproxycompanion.ui.console.RuntimeDiagnosticsPanel()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = !busy,
                onClick = { filePicker.launch(arrayOf("application/wasm", "application/octet-stream", "*/*")) },
            ) { Text("Add from file") }
            OutlinedButton(
                enabled = !busy && !loading,
                onClick = { scope.launch { refresh() } },
            ) { Text("Refresh") }
        }

        if (selectedUri != null) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Install selected module", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = selectedName,
                        onValueChange = { selectedName = it },
                        label = { Text("Script filename (.wasm)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        isError = !WasmImport.validName(selectedName),
                        supportingText = { Text("Maximum 16 MiB. Existing filenames will be replaced only after confirmation.") },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = !busy && WasmImport.validName(selectedName),
                            onClick = {
                                scope.launch {
                                    // Recheck server immediately before a potentially destructive PUT.
                                    if (refresh(showSpinner = false)) {
                                        if (hooks.any { it.name == selectedName.trim() }) confirmOverwrite = true
                                        else upload()
                                    }
                                }
                            },
                        ) { Text("Install") }
                        OutlinedButton(enabled = !busy, onClick = { selectedUri = null; selectedName = "" }) {
                            Text("Cancel")
                        }
                    }
                }
            }
        }

        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        notice?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        HorizontalDivider()
        Text("Installed hooks (${hooks.size})", style = MaterialTheme.typography.titleMedium)
        if (loading || busy) CircularProgressIndicator()
        if (!loading && hooks.isEmpty() && error == null) {
            Text("No WASM scripts installed.", style = MaterialTheme.typography.bodyMedium)
        }
        hooks.forEach { hook ->
            WasmHookCard(hook, enabled = !busy, onDelete = { confirmDelete = hook.name })
        }
        Spacer(Modifier.padding(bottom = 8.dp))
        Text(
            "Manage local WASM files. Online catalog metadata is not required for manual installation. " +
                "Script-specific options remain in Config.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        }

    }

    onlineRequest?.let { request ->
        val existing = request.existed
        val host = try { URI(request.script.downloadUrl).host ?: "unknown host" } catch (_: Exception) { "unknown host" }
        AlertDialog(
            onDismissRequest = { if (!busy) onlineRequest = null },
            title = { Text(if (existing) "Replace ${request.script.filename}?" else "Install ${request.script.name}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${request.script.name} · v${request.script.version} · ${request.script.author}")
                    Text("Download host: $host")
                    Text("Expected SHA-256: ${request.script.sha256}", style = MaterialTheme.typography.bodySmall)
                    if (existing) Text("The existing WASM file will be overwritten. No automatic rollback is available.")
                    Text("Only proceed if you trust this catalog and publisher.")
                }
            },
            confirmButton = {
                Button(enabled = !busy, onClick = {
                    onlineRequest = null
                    scope.launch { installFromCatalog(request) }
                }) { Text(if (existing) "Verify & replace" else "Verify & install") }
            },
            dismissButton = { OutlinedButton(enabled = !busy, onClick = { onlineRequest = null }) { Text("Cancel") } },
        )
    }

    confirmDelete?.let { name ->
        AlertDialog(
            onDismissRequest = { if (!busy) confirmDelete = null },
            title = { Text("Delete $name?") },
            text = { Text("The WASM file will be removed from aa-proxy-rs. This cannot be undone from the companion.") },
            confirmButton = {
                Button(enabled = !busy, onClick = { scope.launch { remove(name) } }) { Text("Delete") }
            },
            dismissButton = { OutlinedButton(onClick = { confirmDelete = null }) { Text("Cancel") } },
        )
    }

    if (confirmOverwrite) {
        AlertDialog(
            onDismissRequest = { if (!busy) confirmOverwrite = false },
            title = { Text("Replace ${selectedName.trim()}?") },
            text = { Text("This will overwrite the installed file. The new hook will be loaded by the watcher; upload success does not guarantee a valid hook.") },
            confirmButton = {
                Button(enabled = !busy, onClick = { confirmOverwrite = false; scope.launch { upload() } }) {
                    Text("Replace")
                }
            },
            dismissButton = { OutlinedButton(onClick = { confirmOverwrite = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun OnlineWasmCard(
    item: WasmCatalogEntry,
    installed: WasmHookInfoDto?,
    enabled: Boolean,
    onInstall: () -> Unit,
    info: WasmModuleInfo?,
    showInfo: Boolean,
    loadingInfo: Boolean,
    infoError: String?,
    onDetails: () -> Unit,
) {
    val verifiedInstalled = installed?.sha256?.equals(item.sha256, ignoreCase = true) == true
    val status = when {
        verifiedInstalled -> "Installed · SHA verified"
        installed?.sha256 != null -> "Different installed SHA · check version"
        installed != null -> "Installed · version unknown (proxy SHA unavailable)"
        else -> "Not installed"
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text(item.name, fontWeight = FontWeight.SemiBold)
                    Text("v${item.version} · ${item.category}", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton(enabled = enabled && !verifiedInstalled, onClick = onInstall) {
                    Text(if (verifiedInstalled) "Installed" else if (installed != null) "Replace" else "Install")
                }
            }
            if (item.description.isNotBlank()) Text(item.description, style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = onDetails) { Text(if (showInfo) "Hide details" else "Details") }
            if (showInfo) {
                if (loadingInfo) CircularProgressIndicator()
                infoError?.let { Text("Details unavailable: $it", color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall) }
                info?.let { data ->
                    if (data.description.isNotBlank()) Text(data.description, style = MaterialTheme.typography.bodyMedium)
                    if (data.capabilities.isNotEmpty()) Text("Capabilities: " + data.capabilities.joinToString(),
                        style = MaterialTheme.typography.bodySmall)
                    data.releases.take(8).forEach { release ->
                        Text("v${release.version}: ${release.changelog}", style = MaterialTheme.typography.bodySmall)
                    }
                    data.sourceUrl?.let { Text("Source: $it", style = MaterialTheme.typography.bodySmall) }
                }
            }
            if (item.author.isNotBlank()) Text("By ${item.author}", style = MaterialTheme.typography.labelSmall)
            Text(status, style = MaterialTheme.typography.labelSmall,
                color = if (verifiedInstalled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${item.filename} · SHA ${item.sha256.take(16)}…", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            item.minProxyVersion?.let {
                Text("Min proxy version: $it (not automatically checked)", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun WasmHookCard(hook: WasmHookInfoDto, enabled: Boolean, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(hook.name, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${"%.1f".format(java.util.Locale.US, hook.size / 1024.0)} KiB" +
                            (hook.version?.let { " · v$it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(enabled = enabled, onClick = onDelete) { Text("Delete") }
            }
            Text(
                when {
                    hook.error != null -> "Load failed"
                    hook.loaded -> "Loaded"
                    else -> "Not loaded / pending"
                },
                color = if (hook.error != null) MaterialTheme.colorScheme.error
                    else if (hook.loaded) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            hook.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            hook.description?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            hook.sha256?.let {
                Text("SHA-256 ${it.take(16)}…", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private fun httpFailure(response: Response<*>): String {
    val details = response.errorBody()?.string()?.take(240)?.trim().orEmpty()
    return "HTTP ${response.code()}${if (details.isBlank()) "" else ": $details"}"
}
