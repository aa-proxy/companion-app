package com.github.deadknight.aaproxycompanion.ui.pluginselector

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import com.github.deadknight.aaproxycompanion.car.PluginBinding
import com.github.deadknight.aaproxycompanion.car.PluginSlot
import com.github.deadknight.aaproxycompanion.car.PluginSlotCategory
import com.github.deadknight.aaproxycompanion.car.PluginSlotManager
import com.github.deadknight.aaproxycompanion.plugin.host.DiscoveredPlugin

@Composable
fun PluginSelectorScreen(modifier: Modifier, navController: NavController, pluginSelectorViewModel: PluginSelectorViewModel = viewModel()) {
    pluginSelectorViewModel.Init(navController)

    val pluginList = pluginSelectorViewModel.pluginList.collectAsStateWithLifecycle().value
    val slotBindings = pluginSelectorViewModel.slotBindings.collectAsStateWithLifecycle().value
    val isLoading = pluginSelectorViewModel.isLoading.collectAsStateWithLifecycle().value
    val error = pluginSelectorViewModel.error.collectAsStateWithLifecycle().value
    val information = pluginSelectorViewModel.information.collectAsStateWithLifecycle().value

    val lazyListState = rememberLazyListState()

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            state = lazyListState
        ) {
            PluginSlot.values().forEach { slot ->
                item(key = "slot_header_${slot.id}") {
                    SlotHeader(
                        slot = slot,
                        binding = slotBindings[slot],
                        onClear = {
                            pluginSelectorViewModel.clearSlot(navController.context, slot)
                        }
                    )
                }

                pluginList.forEach { plugin ->
                    item(key = "${slot.id}_${plugin.packageName}_${plugin.serviceName}") {
                        PluginRow(
                            plugin = plugin,
                            checked = PluginSlotManager.matches(slotBindings[slot], plugin),
                            onCheckedChange = { checked ->
                                pluginSelectorViewModel.selectPlugin(
                                    navController.context,
                                    slot,
                                    plugin,
                                    checked
                                )
                            }
                        )
                        HorizontalDivider()
                    }
                }

                item(key = "slot_footer_${slot.id}") {
                    HorizontalDivider(
                        modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
                    )
                }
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
        if(information.value) {
            AlertDialog(
                icon = {
                    Image(Icons.Default.Info, contentDescription = stringResource(R.string.info))
                },
                title = {
                    Text(text = stringResource(R.string.please_read_carefully))
                },
                text = {
                    Column {
                        Text(
                            modifier = Modifier.padding(4.dp, 0.dp),
                            text = stringResource(R.string.eyes_on_road))
                        Image(painterResource(R.drawable.wolf), contentDescription = "")
                    }
                },
                dismissButton = {
                    Button(onClick = {
                        information.value = false
                        navController.navigateUp()
                    }) {
                        Text(stringResource(R.string.i_am_scared))
                    }
                },
                onDismissRequest = {
                    //error.value = false
                },
                confirmButton = {
                    Button(onClick = {
                        information.value = false
                    }) {
                        Text(stringResource(R.string.i_understand_risks))
                    }
                },
            )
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
                    Text(text = stringResource(R.string.no_plugin_available))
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

@Composable
private fun SlotHeader(
    slot: PluginSlot,
    binding: PluginBinding?,
    onClear: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp, 12.dp, 8.dp, 4.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = slot.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = when (slot.category) {
                        PluginSlotCategory.NAVIGATION -> "Android Auto category: NAVIGATION"
                        PluginSlotCategory.WEATHER -> "Android Auto category: WEATHER"
                    }
                )
                Text(
                    text = if (binding?.isValid == true) {
                        "Selected: ${binding.packageName}/${binding.serviceName}"
                    } else {
                        "Not mapped, service disabled"
                    }
                )
            }

            if (binding?.isValid == true) {
                Button(
                    modifier = Modifier.align(Alignment.CenterVertically),
                    onClick = onClear
                ) {
                    Text("Clear")
                }
            }
        }
    }
}

@Composable
private fun PluginRow(
    plugin: DiscoveredPlugin,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp, 8.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1.0f)
                .padding(0.dp, 0.dp, 4.dp, 0.dp)
        ) {
            Text(
                text = plugin.label,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = plugin.packageName
            )
            Text(
                text = plugin.serviceName
            )
        }
        Checkbox(
            modifier = Modifier.align(Alignment.CenterVertically),
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
