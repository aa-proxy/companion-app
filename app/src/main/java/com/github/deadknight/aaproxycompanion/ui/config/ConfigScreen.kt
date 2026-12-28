package com.github.deadknight.aaproxycompanion.ui.config

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ThumbUpOffAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.ConfigSection
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.RootScreenValues
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.ui.Destinations
import com.github.deadknight.aaproxycompanion.ui.navigate
import com.github.deadknight.aaproxycompanion.ui.shared.KeepScreenOn
import com.github.deadknight.aaproxycompanion.ui.shared.SearchField
import com.github.deadknight.aaproxycompanion.ui.shared.findActivity

@Composable
fun ConfigScreen(modifier: Modifier, navController: NavController, configViewModel: ConfigViewModel = viewModel()) {
    configViewModel.Init(navController)

    val config = configViewModel.configJson.collectAsStateWithLifecycle()
    val configData = configViewModel.configData.collectAsStateWithLifecycle()
    val isLoading = configViewModel.isLoading.collectAsStateWithLifecycle()
    val error = configViewModel.error.collectAsStateWithLifecycle()
    val errorStr = configViewModel.errorStr.collectAsStateWithLifecycle()
    val successDialog = configViewModel.successDialog.collectAsStateWithLifecycle()
    var lastFilter by configViewModel.lastFilter.collectAsStateWithLifecycle().value
    val lazyListState = rememberLazyListState()
    var selectedSectionTarget by remember { mutableStateOf<String?>(null) }
    val sectionTarget = selectedSectionTarget
        ?: navController.currentBackStackEntry
            ?.arguments
            ?.getString(ConfigViewModel.SECTION_ARGUMENT)

    LaunchedEffect(sectionTarget, config.value.size) {
        if (sectionTarget != null) {
            val sectionIndex = config.value.indexOfFirst {
                it.key == sectionTarget || it.title == sectionTarget
            }
            if (sectionIndex >= 0) {
                lazyListState.animateScrollToItem(sectionIndex + 1)
                navController.currentBackStackEntry?.arguments?.remove(ConfigViewModel.SECTION_ARGUMENT)
            }
        }
    }

    LaunchedEffect(config.value.size) {
        RootScreenValues.configSections.value = config.value.mapNotNull { entry ->
            entry.title?.let { title -> ConfigSection(entry.key, title) }
        }
    }

    val window = navController.context.findActivity().window
    if(isLoading.value.value) {
        KeepScreenOn()
    } else {
        window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    val context = LocalContext.current

    configViewModel.createOutputLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
        onResult = { uri ->
            if (uri != null) {
                takePersistablePermissionSafe(
                    context,
                    uri,
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                configViewModel.exportBackup(context, uri)
            } else {

            }
        }
    )

    Box(modifier = modifier.then(Modifier.fillMaxSize())) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            state = lazyListState,
        ) {
            stickyHeader {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(8.dp, 4.dp),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SearchField(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        value = lastFilter
                    ) {
                        lastFilter = it
                        configViewModel.filter()
                    }
                }
            }
            items(config.value) { title ->
                if(title.title != null) {
                    val collapsed = configViewModel.isSectionCollapsed(title.key)
                    Text(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { configViewModel.toggleSection(title.key) }
                            .padding(4.dp, 4.dp),
                        text = "${if (collapsed) "▸" else "▾"} ${title.title}",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        modifier = Modifier.fillMaxWidth().padding(4.dp, 1.dp),
                        text = "--------------------",
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                }
                else {
                    Text(
                        modifier = Modifier.fillMaxWidth().padding(4.dp, 4.dp),
                        text = title.key,
                        fontWeight = FontWeight.Bold
                    )
                    when (title.value.typ) {
                        "string" -> {
                            Text(
                                modifier = Modifier.fillMaxWidth().padding(4.dp, 4.dp),
                                text = title.value.description ?: ""
                            )
                            OutlinedTextField(
                                modifier = Modifier.fillMaxWidth().padding(4.dp, 4.dp),
                                value = (configData.value[title.key] as String?) ?: "",
                                onValueChange = {
                                    configData.value[title.key] = it
                                    configViewModel.onConfigFieldChanged()
                                },
                            )
                        }
                        "integer" -> {
                            Text(
                                modifier = Modifier.fillMaxWidth().padding(4.dp, 4.dp),
                                text = title.value.description ?: ""
                            )
                            OutlinedTextField(
                                modifier = Modifier.fillMaxWidth().padding(4.dp, 4.dp).onFocusChanged { focusState ->
                                    if (!focusState.isFocused) {
                                        if (configData.value[title.key] == null) {
                                            configData.value[title.key] = 0
                                            configViewModel.onConfigFieldChanged()
                                        }
                                    }
                                },
                                value = if(configData.value[title.key] == null) "" else configData.value[title.key].toString(),
                                onValueChange = {
                                    if (it.isEmpty()) {
                                        configData.value[title.key] = null
                                        configViewModel.onConfigFieldChanged()
                                    } else {
                                        it.toIntOrNull()?.let { number ->
                                            configData.value[title.key] = number
                                            configViewModel.onConfigFieldChanged()
                                        }
                                    }
                                },
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.None,
                                    keyboardType = KeyboardType.Number
                                )
                            )
                        }
                        "boolean" -> {
                            Row(modifier = Modifier.fillMaxWidth().padding(4.dp, 4.dp)) {
                                Text(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1.0f)
                                        .padding(0.dp, 0.dp, 4.dp, 0.dp)
                                        .align(Alignment.CenterVertically),
                                    text = title.value.description ?: ""
                                )
                                Switch(
                                    modifier = Modifier
                                        .padding(0.dp, 0.dp, 4.dp, 0.dp)
                                        .align(Alignment.CenterVertically),
                                    checked = (configData.value[title.key] as Boolean?) ?: false,
                                    onCheckedChange = {
                                        configData.value[title.key] = it
                                        configViewModel.onConfigFieldChanged()
                                    }
                                )
                            }
                        }
                        "select", "radio" -> {
                            val radioOptions = title.value.values
                            var selected = radioOptions?.indexOfFirst {
                                it == configData.value[title.key]
                            }
                            if (selected == null || selected == -1)
                                selected = 0
                            val (selectedOption, onOptionSelected) = remember {
                                mutableStateOf(
                                    radioOptions?.get(selected) ?: ""
                                )
                            }
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    modifier = Modifier.fillMaxWidth().padding(0.dp, 0.dp, 4.dp, 0.dp),
                                    text = title.value.description ?: ""
                                )
                                Column(Modifier.fillMaxWidth().selectableGroup()) {
                                    radioOptions?.forEach { text ->
                                        Row(
                                            Modifier
                                                .padding(0.dp, 8.dp)
                                                .selectable(
                                                    selected = (text == selectedOption),
                                                    onClick = {
                                                        onOptionSelected(text)
                                                        configData.value[title.key] = text
                                                        configViewModel.onConfigFieldChanged()
                                                    },
                                                    role = Role.RadioButton
                                                )
                                                .padding(horizontal = 16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(
                                                selected = (text == selectedOption),
                                                onClick = null // null recommended for accessibility with screen readers
                                            )
                                            Text(
                                                text = text,
                                                style = MaterialTheme.typography.bodyLarge,
                                                modifier = Modifier.padding(start = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        "multi-select" -> {
                            val options = title.value.values ?: emptyList()

                            fun normalizeMultiSelect(raw: Any?): Set<String> {
                                return when (raw) {
                                    is List<*> -> raw
                                        .mapNotNull { it?.toString()?.trim() }
                                        .filter { it.isNotEmpty() }
                                        .toSet()

                                    is String -> raw
                                        .split(",")
                                        .map { it.trim() }
                                        .filter { it.isNotEmpty() }
                                        .toSet()

                                    else -> emptySet()
                                }
                            }

                            var selectedOptions by remember(title.key, options) {
                                mutableStateOf(normalizeMultiSelect(configData.value[title.key]))
                            }

                            fun updateMultiSelect(next: Set<String>) {
                                selectedOptions = next

                                val storedValue = next.joinToString(",")

                                configData.value[title.key] = storedValue
                                configViewModel.onConfigFieldChanged()
                            }

                            Column(modifier = Modifier.fillMaxWidth().padding(4.dp, 4.dp)) {
                                Text(
                                    modifier = Modifier.fillMaxWidth().padding(0.dp, 0.dp, 4.dp, 4.dp),
                                    text = title.value.description ?: ""
                                )

                                FlowRow(
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    options.forEach { option ->
                                        val selected = selectedOptions.contains(option)

                                        FilterChip(
                                            modifier = Modifier.padding(2.dp),
                                            selected = selected,
                                            onClick = {
                                                val next = if (selected) {
                                                    selectedOptions - option
                                                } else {
                                                    selectedOptions + option
                                                }

                                                updateMultiSelect(next)
                                            },
                                            label = {
                                                Text(
                                                    text = if (selected) "✓ $option" else option
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        else -> {

                        }
                    }
                    Text(
                        modifier = Modifier.fillMaxWidth().padding(4.dp, 1.dp),
                        text = "--------------------",
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        if (RootScreenValues.configSectionMenuOpen.value) {
            ConfigSectionSheet(
                sections = RootScreenValues.configSections.value,
                onDismiss = {
                    RootScreenValues.configSectionMenuOpen.value = false
                },
                onSelect = { section ->
                    RootScreenValues.configSectionMenuOpen.value = false
                    selectedSectionTarget = section.key
                },
            )
        }
        if(isLoading.value.value) {
            Box(modifier = modifier.fillMaxSize().clickable {  }) {
                Column(
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    if(!WService.instance().hasConnection()) {
                        Text(text = stringResource(R.string.trying_connection))
                    }
                    CircularProgressIndicator(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(0.dp, 4.dp)
                    )
                }
            }
        }
        if(error.value.value) {
            Column(modifier = Modifier.align(Alignment.Center)
                .background(MaterialTheme.colorScheme.background, RoundedCornerShape(4.dp))) {
                Text(
                    text = if(WService.instance().hasConnection()) stringResource(R.string.cannot_connect_is_aa_active) else stringResource(R.string.error_is_bluetooth_active)
                )
                Row(
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Button(
                        onClick = {
                            configViewModel.getConfig(navController.context)
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.retry_connection)
                        )
                    }
                    Button(modifier = Modifier.padding(8.dp, 0.dp),
                        onClick = {
                            navController.navigate(Destinations.BluetoothDevices.route, Bundle())
                    }) {
                        Text(stringResource(R.string.set_bluetooth_device))
                    }
                }
            }
        }
        if(errorStr.value.value.isNotEmpty()) {
            Column(modifier = Modifier.align(Alignment.Center)
                .background(MaterialTheme.colorScheme.background, RoundedCornerShape(4.dp))) {
                Text(
                    text = errorStr.value.value
                )
                Button(
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    onClick = {
                        configViewModel.getConfig(navController.context)
                    }
                ) {
                    Text(
                        text = stringResource(R.string.retry_connection)
                    )
                }
            }
        }
        if(successDialog.value.value) {
            AlertDialog(
                icon = {
                    Image(Icons.Default.ThumbUpOffAlt, contentDescription = stringResource(R.string.success))
                },
                title = {
                    Text(text = stringResource(R.string.success))
                },
                text = {
                    Text(text = stringResource(R.string.config_saved_successfully))
                },
                dismissButton = {
                },
                onDismissRequest = {
                    successDialog.value.value = false
                },
                confirmButton = {
                    Button(onClick = {
                        successDialog.value.value = false
                    }) {
                        Text(stringResource(R.string.ok))
                    }
                },
            )
        }

        /*val state = rememberWebViewState("http://10.0.0.1")

        WebView(state,
            client = object : AccompanistWebViewClient() {

                lateinit var foundNetwork: Network
                val client: OkHttpClient

                init {
                    val connectivityManager = navController.context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                    val builder: OkHttpClient.Builder = OkHttpClient.Builder()
                        .writeTimeout(1, TimeUnit.MINUTES)
                        .readTimeout(1, TimeUnit.MINUTES)
                        .connectTimeout(1, TimeUnit.MINUTES)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        val networks: Array<Network> = connectivityManager.getAllNetworks()

                        for (network in networks) {
                            val netInfo: NetworkInfo? = connectivityManager.getNetworkInfo(network)
                            if (netInfo?.type == ConnectivityManager.TYPE_WIFI) {
                                // works as expected and route traffic throw wifi

                                foundNetwork = network

                                // not works, route traffic in same way
                                builder.socketFactory(ChosenNetworkSocketFactory(foundNetwork))
                                break
                            }
                        }
                    }
                    client = builder.build()
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest
                ): WebResourceResponse? {
                    val requestOkHttpBuilder: Request.Builder =
                        Request.Builder().url(URL(request.url.toString()))

                    request.requestHeaders.forEach { (t, u) ->
                        requestOkHttpBuilder.addHeader(t, u)
                    }

                    val call = client.newCall(requestOkHttpBuilder.build())
                    try {
                        val response = call.execute()
                        return okhttpResponseToWebResourceResponse(response)
                    } catch (ex: Exception) {
                        return super.shouldInterceptRequest(view, request)
                    }
                }
            })*/
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConfigSectionSheet(
    sections: List<ConfigSection>,
    onDismiss: () -> Unit,
    onSelect: (ConfigSection) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Text(
                "Configuration sections",
                style = MaterialTheme.typography.titleMedium,
            )
            if (sections.isEmpty()) {
                Text("No configuration sections available.")
            } else {
                sections.forEach { section ->
                    Text(
                        text = section.title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(section) }
                            .padding(vertical = 14.dp),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
    }
}

/**
 * Safely take persistable permissions.
 */
fun takePersistablePermissionSafe(context: Context, uri: Uri, flags: Int) {
    try {
        context.contentResolver.takePersistableUriPermission(uri, flags)
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

/*fun okhttpResponseToWebResourceResponse(response: Response): WebResourceResponse? {
    // Get content type and charset from response headers
    val contentType = response.header("Content-Type", "text/plain")
    val mimeType = contentType?.substringBefore(";")?.trim()
    val charset = contentType?.substringAfter("charset=", "utf-8")?.trim()

    // Get response code and message
    val statusCode = response.code
    val reasonPhrase = response.message

    // Convert OkHttp headers to Map<String, String>
    val headers = response.headers.toMultimap().mapValues { it.value.joinToString("; ") }

    // Get response body stream
    val bodyStream: InputStream? = response.body?.byteStream()

    return WebResourceResponse(
        mimeType,
        charset,
        statusCode,
        reasonPhrase,
        headers,
        bodyStream
    )
}*/