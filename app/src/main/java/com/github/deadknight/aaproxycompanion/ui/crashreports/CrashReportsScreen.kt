package com.github.deadknight.aaproxycompanion.ui.crashreports

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TextSnippet
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.github.deadknight.aaproxycompanion.R
import com.github.deadknight.aaproxycompanion.service.apis.models.CrashFileDto
import com.github.deadknight.aaproxycompanion.service.apis.models.CrashListResponseDto

@Composable
fun CrashReportsScreen(
    modifier: Modifier = Modifier,
    navController: NavController,
    viewModel: CrashReportsViewModel = viewModel(),
) {
    viewModel.Init(navController)

    val crashes by viewModel.crashes.collectAsState().value
    val selectedFilename by viewModel.selectedFilename.collectAsState().value
    val selectedCrashText by viewModel.selectedCrashText.collectAsState().value
    val isLoading by viewModel.isLoading.collectAsState().value
    val isDetailLoading by viewModel.isDetailLoading.collectAsState().value
    val error by viewModel.error.collectAsState().value

    var showClearConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            CrashHeaderCard(
                crashes = crashes,
                loading = isLoading,
                onRefresh = {
                    viewModel.loadCrashes(navController.context)
                },
                onClear = { showClearConfirm = true },
            )
        }

        if (error != null) {
            item {
                CrashErrorCard(error = error.orEmpty())
            }
        }

        val files = crashes?.files.orEmpty()

        if (!isLoading && files.isEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.no_crash_files),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text("Crash files will appear here after a Rust panic is captured.")
                    }
                }
            }
        }

        items(files, key = { it.filename }) { file ->
            CrashFileCard(
                file = file,
                onOpen = { viewModel.openCrash(navController.context, file.filename) },
                onDelete = { viewModel.deleteCrash(navController.context, file.filename) },
            )
        }
    }

    if (selectedFilename != null) {
        CrashDetailSheet(
            filename = selectedFilename.orEmpty(),
            crashText = selectedCrashText,
            loading = isDetailLoading,
            onDismiss = viewModel::closeCrash,
            onDelete = { viewModel.deleteCrash(navController.context, selectedFilename.orEmpty()) },
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.clear_crash_files)) },
            text = { Text(stringResource(R.string.this_will_delete_all_crash_files)) },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        viewModel.clearCrashes(navController.context)
                    },
                ) {
                    Text(stringResource(R.string.clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun CrashHeaderCard(
    crashes: CrashListResponseDto?,
    loading: Boolean,
    onRefresh: () -> Unit,
    onClear: () -> Unit,
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.crash_reports),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = crashes?.crashDir ?: stringResource(R.string.crash_directory_unknown),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                IconButton(onClick = onRefresh) {
                    Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.refresh))
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = {},
                    label = {
                        Text(
                            if (crashes?.crashHandlerEnabled == true) {
                                stringResource(R.string.handler_enabled)
                            } else {
                                stringResource(R.string.handler_disabled)
                            },
                        )
                    },
                )

                AssistChip(
                    onClick = {},
                    label = { Text(stringResource(R.string.x_files, crashes?.files?.size ?: 0)) },
                )
            }

            if (!crashes?.files.isNullOrEmpty()) {
                OutlinedButton(onClick = onClear) {
                    Icon(Icons.Filled.Delete, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.clear_all))
                }
            }

            if (loading) {
                Text(stringResource(R.string.loading), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun CrashFileCard(
    file: CrashFileDto,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onOpen,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Filled.TextSnippet, contentDescription = null)
                Spacer(Modifier.width(10.dp))

                Column(Modifier.weight(1f)) {
                    Text(
                        text = file.filename,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )

                    Text(
                        text = buildCrashFileSubtitle(LocalContext.current, file),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete")
                }
            }
        }
    }
}

private fun buildCrashFileSubtitle(context: Context, file: CrashFileDto): String {
    val parts = mutableListOf<String>()

    file.sizeBytes?.let {
        parts += formatBytes(it)
    }

    if (!file.modified.isNullOrBlank()) {
        parts += file.modified
    }

    return parts.ifEmpty { listOf(context.getString(R.string.tap_to_view_stacktrace)) }.joinToString(" · ")
}

private fun formatBytes(bytes: Long): String {
    return when {
        bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / 1024f / 1024f)
        bytes >= 1024L -> "%.1f KB".format(bytes / 1024f)
        else -> "$bytes B"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CrashDetailSheet(
    filename: String,
    crashText: String?,
    loading: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = filename,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !crashText.isNullOrBlank(),
                    onClick = {
                        shareCrashText(
                            context = context,
                            filename = filename,
                            text = crashText.orEmpty(),
                        )
                    },
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.share))
                }

                OutlinedButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.delete))
                }
            }

            HorizontalDivider()

            if (loading) {
                Text(stringResource(R.string.loading_crash_file))
            } else {
                Text(
                    text = crashText ?: stringResource(R.string.no_crash_text_loaded),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(460.dp)
                        .verticalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                )
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

private fun shareCrashText(
    context: Context,
    filename: String,
    text: String,
) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, filename)
        putExtra(Intent.EXTRA_TEXT, text)
    }

    context.startActivity(
        Intent.createChooser(intent, context.getString(R.string.share_crash_report)),
    )
}

@Composable
private fun CrashErrorCard(error: String) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.error),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(error)
        }
    }
}