package com.github.deadknight.aaproxycompanion.ui.ocrcamera

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.abs
import kotlin.math.min

private enum class RoiDragMode {
    MOVE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
}

private val frameSizes = listOf("QQVGA", "QVGA", "CIF", "VGA", "SVGA", "XGA", "SXGA", "UXGA")

@Composable
fun OcrCameraScreen(
    modifier: Modifier = Modifier,
    navController: NavController,
    viewModel: OcrCameraViewModel = viewModel(),
) {
    val status by viewModel.status.collectAsState()
    val camera by viewModel.camera.collectAsState()
    val ocr by viewModel.ocr.collectAsState()
    val debug by viewModel.debug.collectAsState()
    val bitmap by viewModel.bitmap.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val error by viewModel.error.collectAsState()

    DisposableEffect(Unit) {
        viewModel.startPolling()
        onDispose { viewModel.stopPolling() }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ConnectionSummary(status = status, error = error)
        }
        item {
            CameraPreview(
                bitmap = bitmap,
                roi = ocr.roi,
                onRoiChanged = viewModel::updateRoi,
            )
        }
        item {
            CameraSettingsCard(
                settings = camera,
                onChanged = viewModel::updateCamera,
            )
        }
        item {
            OcrSettingsCard(
                settings = ocr,
                onChanged = viewModel::updateOcr,
            )
        }
        item {
            DebugSettingsCard(
                settings = debug,
                onChanged = viewModel::updateDebug,
            )
        }
        if (debug.enabled && status.debugLogs.isNotEmpty()) {
            item {
                DebugLogCard(status.debugLogs)
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = viewModel::focus,
                    enabled = !busy && status.serialConnected,
                ) {
                    Text("Focus")
                }
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = viewModel::applyAll,
                    enabled = !busy,
                ) {
                    if (busy) CircularProgressIndicator(modifier = Modifier.height(20.dp))
                    else Text("Apply")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ConnectionSummary(status: OcrCameraStatus, error: String?) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = if (status.serialConnected) "ESP32 USB connected" else "ESP32 USB disconnected",
                style = MaterialTheme.typography.titleMedium,
            )
            when {
                status.imageAvailable -> Text("Camera image available · frames ${status.framesReceived}")
                !status.cameraError.isNullOrBlank() -> Text(
                    text = "Camera error: ${status.cameraError}",
                    color = MaterialTheme.colorScheme.error,
                )
                else -> Text("Waiting for camera image")
            }
            if (status.lastCameraMessage.isNotBlank()) {
                Text("Last: ${status.lastCameraMessage}")
            }
            Text(
                "Serial bytes ${status.bytesReceived} · timeouts ${status.readTimeouts} · " +
                    "markers ${status.imageMarkersSeen} · reconnects ${status.reconnects}"
            )
            Text(
                "Port opens ${status.portOpenSuccesses}/${status.portOpenAttempts}"
            )
            status.batteryLevel?.let { Text("OCR battery: ${it.toInt()}%") }
            if (status.text.isNotBlank()) Text("OCR: ${status.text.trim()}")
            error?.let {
                Text(text = it, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun CameraPreview(
    bitmap: Bitmap?,
    roi: NormalizedRoi,
    onRoiChanged: (NormalizedRoi) -> Unit,
) {
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    val outlineColor = MaterialTheme.colorScheme.primary

    Card(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .background(Color.Black)
                .onSizeChanged { containerSize = it },
        ) {
            if (bitmap == null) {
                Text(
                    text = "Waiting for image…",
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "OV5640 camera image",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )

                RoiOverlay(
                    bitmap = bitmap,
                    containerSize = containerSize,
                    roi = roi,
                    color = outlineColor,
                    onRoiChanged = onRoiChanged,
                )
            }
        }
    }
}

@Composable
private fun RoiOverlay(
    bitmap: Bitmap,
    containerSize: IntSize,
    roi: NormalizedRoi,
    color: Color,
    onRoiChanged: (NormalizedRoi) -> Unit,
) {
    if (containerSize.width <= 0 || containerSize.height <= 0) return

    val imageScale = min(
        containerSize.width.toFloat() / bitmap.width.toFloat(),
        containerSize.height.toFloat() / bitmap.height.toFloat(),
    )
    val displayedWidth = bitmap.width * imageScale
    val displayedHeight = bitmap.height * imageScale
    val imageLeft = (containerSize.width - displayedWidth) / 2f
    val imageTop = (containerSize.height - displayedHeight) / 2f

    var dragMode by remember { mutableStateOf(RoiDragMode.MOVE) }
    var workingRoi by remember { mutableStateOf(roi) }
    val latestRoi = rememberUpdatedState(roi)

    androidx.compose.foundation.Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(displayedWidth, displayedHeight) {
                val handleRadius = 28.dp.toPx()
                detectDragGestures(
                    onDragStart = { point ->
                        workingRoi = latestRoi.value
                        val left = imageLeft + workingRoi.x * displayedWidth
                        val top = imageTop + workingRoi.y * displayedHeight
                        val right = left + workingRoi.width * displayedWidth
                        val bottom = top + workingRoi.height * displayedHeight
                        dragMode = when {
                            point.near(left, top, handleRadius) -> RoiDragMode.TOP_LEFT
                            point.near(right, top, handleRadius) -> RoiDragMode.TOP_RIGHT
                            point.near(left, bottom, handleRadius) -> RoiDragMode.BOTTOM_LEFT
                            point.near(right, bottom, handleRadius) -> RoiDragMode.BOTTOM_RIGHT
                            else -> RoiDragMode.MOVE
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val dx = dragAmount.x / displayedWidth
                        val dy = dragAmount.y / displayedHeight
                        val minSize = 0.02f
                        val base = workingRoi
                        val next = when (dragMode) {
                            RoiDragMode.MOVE -> base.copy(x = base.x + dx, y = base.y + dy)
                            RoiDragMode.TOP_LEFT -> base.copy(
                                x = base.x + dx,
                                y = base.y + dy,
                                width = base.width - dx,
                                height = base.height - dy,
                            )
                            RoiDragMode.TOP_RIGHT -> base.copy(
                                y = base.y + dy,
                                width = base.width + dx,
                                height = base.height - dy,
                            )
                            RoiDragMode.BOTTOM_LEFT -> base.copy(
                                x = base.x + dx,
                                width = base.width - dx,
                                height = base.height + dy,
                            )
                            RoiDragMode.BOTTOM_RIGHT -> base.copy(
                                width = base.width + dx,
                                height = base.height + dy,
                            )
                        }.constrained(minSize)
                        workingRoi = next
                        onRoiChanged(next)
                    },
                )
            },
    ) {
        val left = imageLeft + roi.x * displayedWidth
        val top = imageTop + roi.y * displayedHeight
        val width = roi.width * displayedWidth
        val height = roi.height * displayedHeight
        val right = left + width
        val bottom = top + height

        drawRect(
            color = color,
            topLeft = Offset(left, top),
            size = Size(width, height),
            style = Stroke(width = 3.dp.toPx()),
        )
        val radius = 7.dp.toPx()
        drawCircle(color, radius, Offset(left, top))
        drawCircle(color, radius, Offset(right, top))
        drawCircle(color, radius, Offset(left, bottom))
        drawCircle(color, radius, Offset(right, bottom))
    }
}

private fun Offset.near(x: Float, y: Float, radius: Float): Boolean =
    abs(this.x - x) <= radius && abs(this.y - y) <= radius

@Composable
private fun CameraSettingsCard(
    settings: CameraSettings,
    onChanged: (CameraSettings) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Camera", style = MaterialTheme.typography.titleMedium)

            Button(onClick = {
                val current = frameSizes.indexOf(settings.frameSize).coerceAtLeast(0)
                onChanged(settings.copy(frameSize = frameSizes[(current + 1) % frameSizes.size]))
            }) {
                Text("Resolution: ${settings.frameSize}")
            }

            Text("JPEG quality: ${settings.jpegQuality} (lower is better)")
            Slider(
                value = settings.jpegQuality.toFloat(),
                onValueChange = { onChanged(settings.copy(jpegQuality = it.toInt().coerceIn(4, 63))) },
                valueRange = 4f..63f,
                steps = 58,
            )

            Button(onClick = {
                onChanged(settings.copy(fbCount = if (settings.fbCount == 1) 2 else 1))
            }) {
                Text("Frame buffers: ${settings.fbCount}")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Horizontal mirror correction")
                    Text(
                        if (settings.mirror) "Enabled" else "Disabled",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(
                    checked = settings.mirror,
                    onCheckedChange = { onChanged(settings.copy(mirror = it)) },
                )
            }

            NumberField(
                label = "Capture interval (ms)",
                value = settings.captureIntervalMs,
                onValue = { onChanged(settings.copy(captureIntervalMs = it.coerceIn(100, 60_000))) },
            )
        }
    }
}

@Composable
private fun OcrSettingsCard(
    settings: OcrSettings,
    onChanged: (OcrSettings) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("OCR", style = MaterialTheme.typography.titleMedium)

            Button(onClick = {
                val rotations = listOf(0, 90, 180, 270)
                val current = rotations.indexOf(settings.rotationDegrees).coerceAtLeast(0)
                onChanged(settings.copy(rotationDegrees = rotations[(current + 1) % rotations.size]))
            }) {
                Text("Rotation: ${settings.rotationDegrees}°")
            }

            NumberField(
                label = "OCR interval (ms)",
                value = settings.ocrIntervalMs,
                onValue = { onChanged(settings.copy(ocrIntervalMs = it.coerceIn(100, 60_000))) },
            )
            NumberField(
                label = "Stable before send (ms)",
                value = settings.stabilityMs,
                onValue = { onChanged(settings.copy(stabilityMs = it.coerceIn(0, 300_000))) },
            )

            OutlinedTextField(
                modifier = Modifier.fillMaxWidth(),
                value = settings.allowedChars,
                onValueChange = { onChanged(settings.copy(allowedChars = it.take(128))) },
                label = { Text("Allowed OCR characters") },
                singleLine = true,
            )

            Text("ROI upscale: ${"%.1f".format(settings.upscale)}×")
            Slider(
                value = settings.upscale,
                onValueChange = { onChanged(settings.copy(upscale = it.coerceIn(1f, 4f))) },
                valueRange = 1f..4f,
                steps = 5,
            )
        }
    }
}


@Composable
private fun DebugSettingsCard(
    settings: DebugSettings,
    onChanged: (DebugSettings) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Serial debug", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (settings.enabled) "Detailed events are kept in a bounded queue"
                        else "Only the latest message is retained"
                    )
                }
                Switch(
                    checked = settings.enabled,
                    onCheckedChange = { onChanged(settings.copy(enabled = it)) },
                )
            }

            if (settings.enabled) {
                NumberField(
                    label = "Debug queue size",
                    value = settings.queueCapacity.toLong(),
                    onValue = {
                        onChanged(settings.copy(queueCapacity = it.toInt().coerceIn(1, 1_000)))
                    },
                )
                NumberField(
                    label = "Debug heartbeat (ms)",
                    value = settings.heartbeatIntervalMs,
                    onValue = {
                        onChanged(settings.copy(heartbeatIntervalMs = it.coerceIn(1_000, 60_000)))
                    },
                )
            }
        }
    }
}

@Composable
private fun DebugLogCard(logs: List<CameraDebugLogEntry>) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("Serial debug log (${logs.size})", style = MaterialTheme.typography.titleMedium)
            logs.takeLast(40).asReversed().forEach { entry ->
                Text(
                    text = "[${entry.level}] ${entry.event}: ${entry.message}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (entry.level == "error") MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun NumberField(
    label: String,
    value: Long,
    onValue: (Long) -> Unit,
) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = text,
        onValueChange = { next ->
            text = next.filter(Char::isDigit)
            text.toLongOrNull()?.let(onValue)
        },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
    )
}
