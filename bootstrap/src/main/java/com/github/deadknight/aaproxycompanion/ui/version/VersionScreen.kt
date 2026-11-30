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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.github.deadknight.aaproxycompanion.service.apis.models.SettingsCache
import java.io.File

@Composable
fun VersionScreen(modifier: Modifier, navController: NavController, versionViewModel: VersionViewModel = viewModel()) {
    versionViewModel.Init(navController)

    val settingsKeys = versionViewModel.settingsKeys.collectAsStateWithLifecycle().value
    val appVersion = versionViewModel.appVersion.collectAsStateWithLifecycle().value
    val progressText = versionViewModel.progressText.collectAsStateWithLifecycle().value
    val downloadProgress = versionViewModel.downloadProgress.collectAsStateWithLifecycle().value
    val isLoading = versionViewModel.isLoading.collectAsStateWithLifecycle().value
    val error = versionViewModel.error.collectAsStateWithLifecycle().value
    val isDownloading = versionViewModel.isDownloading.collectAsStateWithLifecycle().value
    val animatedProgress by animateFloatAsState(
        targetValue = downloadProgress.value,
        animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec, label = ""
    )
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
                        text = stringResource(R.string.up_to_date),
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
                        appVersion.value.version
                    ),
                )
            }
            Button(
                modifier = Modifier.fillMaxWidth(),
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
                    modifier = Modifier.weight(1.0f),
                    enabled = versionViewModel.isAppVersionOlder(),
                    onClick = {
                        versionViewModel.startAppUpdate()
                    }
                ) {
                    Text(stringResource(R.string.start_app_update))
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