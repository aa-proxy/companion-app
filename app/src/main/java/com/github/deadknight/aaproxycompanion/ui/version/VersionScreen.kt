package com.github.deadknight.aaproxycompanion.ui.version

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.service.apis.models.SETTINGS_KEYS
import com.github.deadknight.aaproxycompanion.ui.settings.SettingsCache
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersionScreen(modifier: Modifier, navController: NavController, versionViewModel: VersionViewModel = viewModel()) {
    versionViewModel.Init(navController)

    val settingsKeys = versionViewModel.settingsKeys.collectAsStateWithLifecycle().value
    val versionList = versionViewModel.versionList.collectAsStateWithLifecycle().value
    val updateList = versionViewModel.updateList.collectAsStateWithLifecycle().value
    val appVersion = versionViewModel.appVersion.collectAsStateWithLifecycle().value
    val version = versionViewModel.version.collectAsStateWithLifecycle().value
    val selectedDevice = versionViewModel.selectedDevice.collectAsStateWithLifecycle().value
    val versionToWork = versionViewModel.versionToWork.collectAsStateWithLifecycle().value
    val progressText = versionViewModel.progressText.collectAsStateWithLifecycle().value
    val downloadProgress = versionViewModel.downloadProgress.collectAsStateWithLifecycle().value
    val showChangelogDialog = versionViewModel.showChangelogDialog.collectAsStateWithLifecycle().value
    val showBoardDialog = versionViewModel.showBoardDialog.collectAsStateWithLifecycle().value
    val showVersionDialog = versionViewModel.showVersionDialog.collectAsStateWithLifecycle().value
    val isLoading = versionViewModel.isLoading.collectAsStateWithLifecycle().value
    val error = versionViewModel.error.collectAsStateWithLifecycle().value
    val isDownloading = versionViewModel.isDownloading.collectAsStateWithLifecycle().value
    val animatedProgress by animateFloatAsState(
        targetValue = downloadProgress.value,
        animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec, label = ""
    )
    val modalBottomSheetState = rememberModalBottomSheetState()
    val unknownAppsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        versionViewModel.onReturnedFromUnknownSourcesSettings(navController.context)
    }

    LaunchedEffect(Unit) {
        versionViewModel.openUnknownSourcesSettings.collect {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${navController.context.packageName}")
            )

            unknownAppsLauncher.launch(intent)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .padding(8.dp, 8.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().weight(1.0f)
                .scrollable(rememberScrollState(), Orientation.Vertical)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp, 4.dp)
                ) {
                    Text(
                        modifier = Modifier.weight(1f).align(Alignment.CenterVertically),
                        text = stringResource(R.string.automatically_check_new_app_updates)
                    )
                    Switch(
                        modifier = Modifier.align(Alignment.CenterVertically),
                        checked = settingsKeys[SETTINGS_KEYS.CHECK_APP_UPDATE].toBoolean(),
                        onCheckedChange = {
                            settingsKeys[SETTINGS_KEYS.CHECK_APP_UPDATE] = it.toString()
                            versionViewModel.updateField(SETTINGS_KEYS.CHECK_APP_UPDATE, it.toString())
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp, 4.dp)
                ) {
                    Text(
                        modifier = Modifier.weight(1f).align(Alignment.CenterVertically),
                        text = stringResource(R.string.automatically_check_new_binary_updates)
                    )
                    Switch(
                        modifier = Modifier.align(Alignment.CenterVertically),
                        checked = settingsKeys[SETTINGS_KEYS.CHECK_BINARY_UPDATE].toBoolean(),
                        enabled = false,
                        onCheckedChange = {
                            settingsKeys[SETTINGS_KEYS.CHECK_BINARY_UPDATE] = it.toString()
                            versionViewModel.updateField(SETTINGS_KEYS.CHECK_BINARY_UPDATE, it.toString())
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp, 4.dp)
                ) {
                    Text(
                        modifier = Modifier.weight(1f).align(Alignment.CenterVertically),
                        text = stringResource(R.string.beta_channel_for_app)
                    )
                    Switch(
                        modifier = Modifier.align(Alignment.CenterVertically),
                        checked = settingsKeys[SETTINGS_KEYS.APP_BETA_CHANNEL].toBoolean(),
                        onCheckedChange = {
                            settingsKeys[SETTINGS_KEYS.APP_BETA_CHANNEL] = it.toString()
                            versionViewModel.updateField(SETTINGS_KEYS.APP_BETA_CHANNEL, it.toString())
                            versionViewModel.getVersionInfo()
                        }
                    )
                }
                Button(
                    modifier = Modifier.padding(0.dp, 0.dp, 0.dp, 8.dp)
                        .align(Alignment.CenterHorizontally),
                    enabled = versionViewModel.binaryReady.value,
                    onClick = { showBoardDialog.value = true })
                {
                    if(selectedDevice.value == null)
                        Text(text = stringResource(R.string.device_cannot_be_detected_please_chose))
                    else
                        Text(text = selectedDevice.value?.board.toString())
                }

                Text(
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    text = progressText.value,
                )
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().padding(15.dp, 20.dp),
                    progress = {
                        animatedProgress
                    }
                )

                if(versionViewModel.isUpToDate()) {
                    Text(
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        text = "APK is up to date",
                    )
                }

                val isOnBetaChannel = SettingsCache.getSetting(
                    navController.context,
                    SETTINGS_KEYS.APP_BETA_CHANNEL
                ).toBoolean()
                Text(
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    text = stringResource(R.string.latest_app_x, if (isOnBetaChannel)
                        appVersion.value.betaVersion
                    else
                        appVersion.value.version),
                )
                Text(
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    text = if (versionViewModel.binaryReady.value) stringResource(R.string.latest_binary_x, version.value.version)
                        else versionViewModel.binaryStatus.value,
                )

                if (versionViewModel.apkStatus.value.isNotBlank()) {
                    Text(modifier = Modifier.align(Alignment.CenterHorizontally), text = versionViewModel.apkStatus.value)
                }
                Row(modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    TextButton(
                        modifier = Modifier.padding(0.dp, 0.dp, 8.dp, 0.dp),
                        enabled = versionViewModel.binaryReady.value,
                        onClick = { showChangelogDialog.value = true }) {
                        Text(text = stringResource(R.string.changelog))
                    }
                    TextButton(enabled = versionViewModel.binaryReady.value, onClick = { showVersionDialog.value = true }) {
                        Text(text = stringResource(R.string.downgrade))
                    }
                }
            }
            Button(
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading.value,
                onClick = {
                    versionViewModel.getVersionInfo()
                }
            ) {
                Text(stringResource(R.string.recheck))
            }
            Row(
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    modifier = Modifier.weight(1.0f).padding(0.dp, 0.dp, 8.dp, 0.dp),
                    enabled = !isLoading.value && selectedDevice.value != null && versionViewModel.isBinaryVersionOlder(),
                    onClick = {
                        versionViewModel.startUpdate()
                    }
                ) {
                    Text(stringResource(R.string.start_binary_update))
                }
                Button(
                    modifier = Modifier.weight(1.0f),
                    enabled = !isLoading.value && versionViewModel.isAppVersionOlder(),
                    onClick = {
                        versionViewModel.startAppUpdate()
                    }
                ) {
                    Text(stringResource(R.string.start_app_update))
                }
            }

        }

        if(showChangelogDialog.value) {
            ScrollableTextDialog(
                title = stringResource(R.string.changelog),
                text = {
                    Column {
                        versionList.forEach {
                            Text(
                                text = it.name.toString(),
                                style = MaterialTheme.typography.titleLarge)
                            HorizontalDivider(
                                modifier = Modifier.padding(0.dp, 8.dp)
                            )
                            Text(text = it.changelog.toString())
                        }
                    }
                }
            ) {
                showChangelogDialog.value = false
            }
        }
        if(showBoardDialog.value) {
            ModalBottomSheet(
                onDismissRequest = {
                    showBoardDialog.value = false
                },
                sheetState = modalBottomSheetState
            ) {
                updateList.forEach { swupdate ->
                    OutlinedButton(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp, 0.dp),
                        onClick = {
                            selectedDevice.value = swupdate
                            showBoardDialog.value = false
                        }) {
                        Text(swupdate.board)
                    }
                }
            }
        }
        if(showVersionDialog.value) {
            ModalBottomSheet(
                onDismissRequest = {
                    showVersionDialog.value = false
                },
                sheetState = modalBottomSheetState
            ) {
                versionList.forEach { version ->
                    OutlinedButton(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp, 0.dp),
                        onClick = {
                            versionToWork.value = version
                        }) {
                        Text(version.name.toString())
                    }
                }
            }
        }
        if(isLoading.value) {
            Box(modifier = Modifier.fillMaxSize().clickable {  }) {
                Column(
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(0.dp, 4.dp)
                    )
                    if(isDownloading.value) {
                        Button(
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                            onClick = {
                                versionViewModel.stopLoading()
                                versionViewModel.downloader.cancel()
                            }
                        ) {
                            Text(text = stringResource(R.string.cancel))
                        }
                    }
                }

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
                        //navController.navigateUp()
                    }) {
                        Text(stringResource(R.string.ok))
                    }
                },
            )
        }
    }
}

@Composable
fun ScrollableTextDialog(
    title: String,
    text: @Composable BoxScope.() -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = title)
        },
        text = {
            Box(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                text.invoke(this)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("OK")
            }
        }
    )
}

fun Context.startApkInstaller(apkFile: File) {
    val apkUri: Uri = FileProvider.getUriForFile(
        this,
        "${packageName}.fileprovider",
        apkFile
    )

    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(apkUri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    startActivity(intent)
}

fun Context.canInstallUnknownApps(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        packageManager.canRequestPackageInstalls()
    } else {
        true
    }
}