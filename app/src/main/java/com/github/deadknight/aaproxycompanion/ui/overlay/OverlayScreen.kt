package com.github.deadknight.aaproxycompanion.ui.overlay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.deadknight.aaproxycompanion.service.WService
import com.github.deadknight.aaproxycompanion.service.apis.models.OverlayStateDto
import com.github.deadknight.aaproxycompanion.service.apis.models.OverlayDisplayDto
import com.github.deadknight.aaproxycompanion.service.apis.models.OverlayUpdateDto
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Edits the live overlay JSON through the aa-proxy-rs /overlay endpoint.
 * The preview is deliberately local: it does not read/decode the actual H.264 stream.
 */
@Composable
fun OverlayScreen(modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    // TextFieldValue owns the caret and accepts a truly empty editing buffer.
    // Deliberately do NOT synchronize this map to the JSON model on every keystroke.
    val numericEdits = remember { mutableStateMapOf<String, TextFieldValue>() }
    var saved by remember { mutableStateOf<OverlayStateDto?>(null) }
    var draft by remember { mutableStateOf<OverlayStateDto?>(null) }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var currentDisplay by remember { mutableStateOf("main") }
    var displayChoices by remember { mutableStateOf(listOf(OverlayDisplayDto("main", "Main display", "", true))) }
    var displayMenuOpen by remember { mutableStateOf(false) }
    var pendingDisplay by remember { mutableStateOf<String?>(null) }
    var confirmDeleteDisplay by remember { mutableStateOf(false) }
    var builderEdited by remember { mutableStateOf(false) }
    var displayApiNotice by remember { mutableStateOf<String?>(null) }

    suspend fun refreshDisplayChoices() {
        try {
            val response = WService.instance().webApi.getOverlayDisplays()
            if (response.isSuccessful) {
                val loaded = response.body().orEmpty()
                displayChoices = (loaded.filter { it.id == "main" } + loaded.filter { it.id != "main" })
                    .distinctBy { it.id }.ifEmpty {
                        listOf(OverlayDisplayDto("main", "Main display", "", true))
                    }
                displayApiNotice = null
            } else {
                // An older proxy still supports the original main-overlay editor.
                if (displayChoices.none { it.id == "main" }) {
                    displayChoices = listOf(OverlayDisplayDto("main", "Main display", "", true))
                }
                displayApiNotice = "Display list unavailable (HTTP ${response.code()}); update aa-proxy-rs for multi-display editing."
            }
        } catch (e: Exception) {
            displayApiNotice = "Display list unavailable: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    suspend fun load(displayId: String = currentDisplay) {
        loading = true
        error = null
        notice = null
        // Keep the selected target for Retry; never show a previous display's draft on failure.
        currentDisplay = displayId
        draft = null
        saved = null
        numericEdits.clear()
        builderEdited = false
        try {
            val response = if (displayId == "main") WService.instance().webApi.getOverlay()
                else WService.instance().webApi.getOverlayForDisplay(displayId)
            if (!response.isSuccessful) {
                error = "Cannot load overlay (${response.code()}). Requires an aa-proxy-rs build with /overlay support."
            } else {
                val data = response.body() ?: throw IllegalStateException("Empty overlay response")
                val normalized = data.copy(overlay = normalizeOverlayNumbers(data.overlay))
                numericEdits.clear()
                builderEdited = false
                currentDisplay = displayId
                saved = normalized
                draft = normalized
            }
        } catch (e: Exception) {
            error = "Cannot connect to aa-proxy-rs: ${e.message ?: e.javaClass.simpleName}"
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        refreshDisplayChoices()
        load("main")
    }

    fun update(key: String, value: Any?) {
        val data = draft ?: return
        draft = data.copy(overlay = data.overlay + (key to value))
        notice = null
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Video overlay", style = MaterialTheme.typography.titleLarge)
        Text(
            "Configure the overlay for the selected Android Auto display. The preview is local and never writes to the device until Save.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (loading) {
            CircularProgressIndicator()
        } else if (draft == null) {
            Text(error ?: "No overlay configuration available.", color = MaterialTheme.colorScheme.error)
            Button(onClick = { scope.launch { load() } }) { Text("Retry") }
        } else {
            val data = draft!!
            val overlay = data.overlay
            val hasChanges = data != saved || numericEdits.isNotEmpty() ||
                (currentDisplay != "main" && saved?.exists == false)
            // Preview pending numbers, but never force the numeric text field itself to reinitialize.
            val previewOverlay = overlay + numericEdits.mapNotNull { (key, edit) ->
                val range = overlayNumericInputRanges[key] ?: return@mapNotNull null
                edit.text.toIntOrNull()?.let { key to it.coerceIn(range) }
            }.toMap()
            Text("Target display", style = MaterialTheme.typography.titleMedium)
            Box {
                OutlinedButton(
                    onClick = { displayMenuOpen = true }, enabled = !saving,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        (displayChoices.firstOrNull { it.id == currentDisplay }?.label ?: currentDisplay) +
                            "  ▾",
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                DropdownMenu(
                    expanded = displayMenuOpen,
                    onDismissRequest = { displayMenuOpen = false },
                ) {
                    displayChoices.forEach { target ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(target.label, maxLines = 1)
                                    Text(if (target.exists) "Overlay file present" else "No dedicated overlay file",
                                        style = MaterialTheme.typography.bodySmall)
                                }
                            },
                            onClick = {
                                displayMenuOpen = false
                                if (target.id != currentDisplay) {
                                    if (hasChanges || builderEdited) pendingDisplay = target.id
                                    else scope.launch { load(target.id) }
                                }
                            },
                        )
                    }
                }
            }
            displayApiNotice?.let { Text(it, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error) }
            if (currentDisplay != "main") {
                Text(
                    if (data.exists) "This display has its own overlay file."
                    else "No dedicated overlay file yet. Saving creates one for this display.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Creating or deleting a display overlay takes effect on the next Android Auto connection. " +
                    "An existing display file can be edited live when its video overlay is already active.",
                    style = MaterialTheme.typography.bodySmall)
                if (data.exists) {
                    OutlinedButton(
                        onClick = { confirmDeleteDisplay = true }, enabled = !saving,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Remove dedicated overlay") }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Enable overlay globally", style = MaterialTheme.typography.titleMedium)
                    Text("Applied when a new Android Auto session starts", style = MaterialTheme.typography.bodySmall)
                }
                Switch(
                    checked = data.enabled,
                    enabled = !saving,
                    onCheckedChange = { draft = data.copy(enabled = it); notice = null },
                )
            }

            Text("Live preview · 16:9", style = MaterialTheme.typography.titleMedium)
            OverlayFramePreview(overlay = previewOverlay)
            if (!data.enabled) {
                Text("The overlay is disabled. You can still design and save it.", style = MaterialTheme.typography.bodySmall)
            }
            Text(
                "Local, approximate preview. Sample values are used for known {{variables}}. Colored markup assumes a valid TTF font. Real video and proxy font metrics are not simulated.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text("Quick layouts", style = MaterialTheme.typography.titleMedium)
            Text("Templates replace text and a few appearance settings only; other overlay settings are retained.", style = MaterialTheme.typography.bodySmall)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                overlayTemplates.forEach { template ->
                    OutlinedButton(
                        onClick = {
                            val next = template.values.toMutableMap()
                            next["text_scale"] = if (overlay.string("font_path").isBlank())
                                template.bitmapScale else template.ttfSize
                            numericEdits.clear()
                            draft = data.copy(overlay = overlay + next)
                            notice = null
                        },
                        modifier = Modifier.weight(1f),
                        enabled = !saving,
                        contentPadding = PaddingValues(horizontal = 3.dp, vertical = 8.dp),
                    ) { Text(template.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp) }
                }
            }

            OutlinedTextField(
                value = overlay.string("text"),
                onValueChange = { if (it.length <= 8192) update("text", it) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Overlay text") },
                minLines = 3,
                maxLines = 7,
                supportingText = { Text("Supports <font color=...>, <span style=...>, <b>, <i>, <u>, <mark>, and <br>. Styling requires a loaded TTF on the proxy.") },
            )

            // Dynamic Builder has per-display draft fields; reset them on target change.
            key(currentDisplay) {
                OverlayDynamicBuilder(
                    currentText = overlay.string("text"),
                    onGeneratedText = { builderEdited = false; update("text", it) },
                    onDraftEdited = { builderEdited = true },
                )
            }

            if (builderEdited) {
                Text("Builder fields have not been generated into overlay text yet. Use Generate text before Save or switching displays.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider()
            Text("Position", style = MaterialTheme.typography.titleMedium)
            val h = overlay.string("anchor_horizontal", "right")
            val v = overlay.string("anchor_vertical", "bottom")
            listOf("top", "center", "bottom").forEach { vertical ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("left", "center", "right").forEach { horizontal ->
                        val selected = horizontal == h && vertical == v
                        OutlinedButton(
                            onClick = {
                                draft = data.copy(overlay = overlay + mapOf(
                                    "anchor_horizontal" to horizontal,
                                    "anchor_vertical" to vertical,
                                ))
                                notice = null
                            },
                            modifier = Modifier.weight(1f),
                            enabled = !saving,
                            border = if (selected) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                        ) {
                            Text(if (selected) "●" else "○")
                        }
                    }
                }
            }
            Text("Left / center / right × top / middle / bottom", style = MaterialTheme.typography.bodySmall)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OverlayIntegerField(
                    "X offset (px)", "offset_x_px", overlay,
                    overlay.number("box_margin_right_px", 100), 0..8192,
                    h != "center" && !saving, Modifier.weight(1f), numericEdits, ::update,
                )
                OverlayIntegerField(
                    "Y offset (px)", "offset_y_px", overlay,
                    overlay.number("box_margin_bottom_px", 9), 0..8192,
                    v != "center" && !saving, Modifier.weight(1f), numericEdits, ::update,
                )
            }

            HorizontalDivider()
            OutlinedTextField(
                value = overlay.string("font_path"),
                onValueChange = { if (it.length <= 500) update("font_path", it.trimStart()) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Font path on proxy (.ttf)") },
                singleLine = true,
                supportingText = { Text("Absolute path readable by aa-proxy-rs, e.g. /etc/aa-proxy-rs/GoogleSans-Regular.ttf. The companion does not upload the font.") },
            )
            if (overlay.string("font_path").isBlank()) {
                Text(
                    "No per-overlay TTF specified. The proxy may use overlay_font_path from config.toml; otherwise built-in 8×8 text cannot show inline colors, bold, or emoji. The styled preview assumes a TTF is available.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            val usesTtf = overlay.string("font_path").isNotBlank()
            val minScale = 1
            val maxScale = if (usesTtf) 64 else 6
            val scale = overlay.number("text_scale", 2)
            Text("${if (usesTtf) "TTF font size (1–4 = presets)" else "Bitmap text scale"}: $scale", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = scale.coerceIn(minScale, maxScale).toFloat(),
                onValueChange = { update("text_scale", it.roundToInt()) },
                valueRange = minScale.toFloat()..maxScale.toFloat(),
                steps = maxScale - minScale - 1,
                enabled = !saving,
            )
            val opacity = overlay.number("box_opacity_percent", 0)
            Text("Background opacity: $opacity%", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = opacity.coerceIn(0, 100).toFloat(),
                onValueChange = { update("box_opacity_percent", it.roundToInt()) },
                valueRange = 0f..100f,
                enabled = !saving,
            )

            Text("Text color", style = MaterialTheme.typography.titleMedium)
            OverlayColorChoices(
                options = listOf(
                    "White" to listOf(245, 250, 255),
                    "Cyan" to listOf(0, 220, 255),
                    "Yellow" to listOf(255, 211, 90),
                    "Green" to listOf(112, 235, 170),
                ),
                current = overlay.rgb("text_rgb", listOf(245, 250, 255)),
                onSelect = { update("text_rgb", it) },
                enabled = !saving,
            )
            OverlayColorEditor(
                title = "Custom text color", key = "text_rgb", overlay = overlay,
                fallback = listOf(245, 250, 255), enabled = !saving, onChange = ::update,
            )
            Text("Background color", style = MaterialTheme.typography.titleMedium)
            OverlayColorChoices(
                options = listOf(
                    "Navy" to listOf(16, 22, 32),
                    "Black" to listOf(0, 0, 0),
                    "Blue" to listOf(13, 40, 75),
                ),
                current = overlay.rgb("box_bg_rgb", listOf(16, 22, 32)),
                onSelect = { update("box_bg_rgb", it) },
                enabled = !saving,
            )

            OverlayColorEditor(
                title = "Custom background color", key = "box_bg_rgb", overlay = overlay,
                fallback = listOf(16, 22, 32), enabled = !saving, onChange = ::update,
            )
            HorizontalDivider()
            Text("Border and spacing", style = MaterialTheme.typography.titleMedium)
            val thickness = overlay.number("box_border_px", 0)
            Text("Border: $thickness px", style = MaterialTheme.typography.bodyMedium)
            Slider(
                value = thickness.coerceIn(0, 12).toFloat(),
                onValueChange = { update("box_border_px", it.roundToInt()) },
                valueRange = 0f..12f, steps = 11, enabled = !saving,
            )
            OverlayColorEditor(
                title = "Border color", key = "box_border_rgb", overlay = overlay,
                fallback = listOf(0, 200, 255), enabled = !saving, onChange = ::update,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OverlayIntegerField("Padding X", "box_padding_x_px", overlay, 12, 0..200, !saving, Modifier.weight(1f), numericEdits, ::update)
                OverlayIntegerField("Padding Y", "box_padding_y_px", overlay, 9, 0..200, !saving, Modifier.weight(1f), numericEdits, ::update)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OverlayIntegerField("Line space", "line_spacing_px", overlay, 6, 0..100, !saving, Modifier.weight(1f), numericEdits, ::update)
                OverlayIntegerField("Char space", "char_spacing_px", overlay, 1, 0..50, !saving, Modifier.weight(1f), numericEdits, ::update)
            }

            Text("File: ${data.text_path}", style = MaterialTheme.typography.bodySmall)
            if (data.text_path.startsWith("/dev/shm/")) {
                Text(
                    "Note: /dev/shm is RAM-backed. Changes to this file are lost after a device reboot. For persistence, set overlay_text_path to a writable persistent location in the proxy config.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Text(
                "Text/layout changes are polled live while overlay is active. Enabling/disabling requires reconnecting Android Auto (not a device reboot). The overlay may add video transcoding load.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            notice?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { scope.launch { refreshDisplayChoices(); load() } },
                    modifier = Modifier.weight(1f),
                    enabled = !saving && !loading,
                ) { Text("Reload") }
                Button(
                    onClick = {
                        // Snapshot before clearing focus: blur may commit the fields synchronously.
                        val editsAtSave = numericEdits.mapValues { it.value.text }
                        focusManager.clearFocus()
                        scope.launch {
                            saving = true
                            error = null
                            notice = null
                            try {
                                val current = draft ?: data
                                val overlayToSave = current.overlay.toMutableMap()
                                editsAtSave.forEach { (key, raw) ->
                                    val range = overlayNumericInputRanges[key] ?: return@forEach
                                    overlayToSave[key] = (raw.toIntOrNull() ?: 1).coerceIn(range)
                                }
                                val request = OverlayUpdateDto(enabled = current.enabled, overlay = overlayToSave)
                                val targetAtSave = currentDisplay
                                val response = if (targetAtSave == "main") {
                                    WService.instance().webApi.putOverlay(request)
                                } else {
                                    WService.instance().webApi.putOverlayForDisplay(targetAtSave, request)
                                }
                                if (response.isSuccessful) {
                                    val updated = response.body() ?: throw IllegalStateException("Empty save response")
                                    val normalized = updated.copy(overlay = normalizeOverlayNumbers(updated.overlay))
                                    numericEdits.clear()
                                    builderEdited = false
                                    saved = normalized
                                    draft = normalized
                                    notice = if (targetAtSave == "main")
                                        "Saved Main overlay. Reconnect Android Auto if you changed the global enable switch."
                                    else "Saved ${targetAtSave} overlay. Reconnect Android Auto if this is a newly created display file or the global switch changed."
                                    refreshDisplayChoices()
                                } else {
                                    error = "Save failed (${response.code()}): ${response.errorBody()?.string()?.take(220) ?: "Unknown error"}"
                                }
                            } catch (e: Exception) {
                                error = "Save failed: ${e.message ?: e.javaClass.simpleName}"
                            } finally {
                                saving = false
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = hasChanges && !saving && !builderEdited,
                ) {
                    if (saving) CircularProgressIndicator(modifier = Modifier.height(18.dp), strokeWidth = 2.dp)
                    else Text("Save")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
    pendingDisplay?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDisplay = null },
            title = { Text("Discard unsaved changes?") },
            text = { Text("The current display has unsaved edits. Switching will discard those edits. Continue?") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDisplay = null
                    scope.launch { load(target) }
                }) { Text("Discard and switch") }
            },
            dismissButton = { TextButton(onClick = { pendingDisplay = null }) { Text("Cancel") } },
        )
    }
    if (confirmDeleteDisplay && currentDisplay != "main") {
        AlertDialog(
            onDismissRequest = { confirmDeleteDisplay = false },
            title = { Text("Remove dedicated overlay?") },
            text = { Text("The overlay file for ${currentDisplay} will be deleted. The main overlay is not affected. " +
                "Display behavior will be recalculated on the next Android Auto connection.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteDisplay = false
                    scope.launch {
                        saving = true
                        error = null
                        try {
                            val target = currentDisplay
                            val response = WService.instance().webApi.deleteOverlayForDisplay(target)
                            if (!response.isSuccessful) {
                                error = "Delete failed (${response.code()}): ${response.errorBody()?.string()?.take(220).orEmpty()}"
                            } else {
                                load(target)
                                refreshDisplayChoices()
                                notice = "Dedicated ${target} overlay removed. Reconnect Android Auto to apply."
                            }
                        } catch (e: Exception) {
                            error = "Delete failed: ${e.message ?: e.javaClass.simpleName}"
                        } finally { saving = false }
                    }
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteDisplay = false }) { Text("Cancel") } },
        )
    }
}

// Moshi's Map<String, Any?> reader represents JSON numbers as Doubles. Serde
// expects integer JSON tokens for OverlayConfig's u8/usize/u64 fields.
private fun normalizeOverlayNumbers(map: Map<String, Any?>): Map<String, Any?> =
    map.mapValues { (_, value) -> normalizeNumberNode(value) }

private fun normalizeNumberNode(value: Any?): Any? = when (value) {
    is Double -> if (value.isFinite() && value % 1.0 == 0.0 && value >= Long.MIN_VALUE && value <= Long.MAX_VALUE) value.toLong() else value
    is List<*> -> value.map(::normalizeNumberNode)
    is Map<*, *> -> value.mapValues { normalizeNumberNode(it.value) }
    else -> value
}

private fun Map<String, Any?>.string(key: String, fallback: String = ""): String = this[key] as? String ?: fallback
private fun Map<String, Any?>.number(key: String, fallback: Int): Int = (this[key] as? Number)?.toInt() ?: fallback
private fun Map<String, Any?>.rgb(key: String, fallback: List<Int>): List<Int> {
    val raw = this[key] as? List<*> ?: return fallback
    if (raw.size != 3) return fallback
    return raw.map { ((it as? Number)?.toInt() ?: return fallback).coerceIn(0, 255) }
}
private fun List<Int>.asColor(): Color = Color(this[0] / 255f, this[1] / 255f, this[2] / 255f)

@Composable
private fun OverlayColorChoices(
    options: List<Pair<String, List<Int>>>,
    current: List<Int>,
    onSelect: (List<Int>) -> Unit,
    enabled: Boolean,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (name, rgb) ->
            OutlinedButton(
                onClick = { onSelect(rgb) },
                enabled = enabled,
                modifier = Modifier.weight(1f),
                border = if (rgb == current) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 2.dp, vertical = 4.dp),
            ) {
                Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp)
            }
        }
    }
}

private data class OverlayTemplate(
    val name: String,
    val bitmapScale: Int,
    val ttfSize: Int,
    val values: Map<String, Any?>,
)

// Intentional static examples. RPM and DTC values are not fetched automatically;
// external producers must write those values to overlay.json if desired.
private val overlayTemplates = listOf(
    OverlayTemplate("Telemetry", 2, 20, mapOf(
        "text" to "<b>RPM: 2500</b>\n<font color=\"#DCF6FF\">30/45 °C</font>",
        "anchor_horizontal" to "right", "anchor_vertical" to "bottom",
        "offset_x_px" to 105, "offset_y_px" to 12,
        "box_opacity_percent" to 0, "box_border_px" to 0,
        "text_rgb" to listOf(255, 255, 255),
        "box_padding_x_px" to 8, "box_padding_y_px" to 5,
    )),
    OverlayTemplate("Temperature", 2, 22, mapOf(
        "text" to "<font color=\"#00DFFF\">❄ 0028</font>\n<font color=\"#00DFFF\">🌡 50/40°C</font>",
        "anchor_horizontal" to "right", "anchor_vertical" to "bottom",
        "offset_x_px" to 200, "offset_y_px" to 10,
        "box_opacity_percent" to 0, "box_border_px" to 0,
        "box_padding_x_px" to 8, "box_padding_y_px" to 4,
    )),
    OverlayTemplate("DTC alert", 1, 18, mapOf(
        "text" to "<b><font color=\"#FF3333\">⚠ DTC AVISO: 3 AVERÍA(S) DETECTADA(S) [MIL ON]</font></b><br>P0100: Mass or Volume Air Flow Circuit Malfunction<br>P0171: System Too Lean (Bank 1)<br>P0A80: Replace Hybrid Battery Pack",
        "anchor_horizontal" to "right", "anchor_vertical" to "bottom",
        "offset_x_px" to 25, "offset_y_px" to 8,
        "box_opacity_percent" to 75, "box_bg_rgb" to listOf(12, 12, 18),
        "box_border_px" to 2, "box_border_rgb" to listOf(245, 44, 55),
        "text_rgb" to listOf(245, 242, 245),
        "box_padding_x_px" to 10, "box_padding_y_px" to 7,
        "max_display_lines" to 6, "max_line_chars" to 96,
    )),
)

// Ranges for the six user-editable numeric fields. Other overlay properties stay untouched.
private val overlayNumericInputRanges = mapOf(
    "offset_x_px" to (0..8192),
    "offset_y_px" to (0..8192),
    "box_padding_x_px" to (0..200),
    "box_padding_y_px" to (0..200),
    "line_spacing_px" to (0..100),
    "char_spacing_px" to (0..50),
)

@Composable
private fun OverlayIntegerField(
    title: String, key: String, overlay: Map<String, Any?>,
    fallback: Int, range: IntRange, enabled: Boolean,
    modifier: Modifier, numericEdits: MutableMap<String, TextFieldValue>,
    onChange: (String, Any?) -> Unit,
) {
    val persistedValue = overlay.number(key, fallback)
    val focusManager = LocalFocusManager.current
    // While editing, TextFieldValue is the SINGLE source of truth, including an empty string.
    // This also preserves the selection/caret during deletion and insertion.
    val displayed = numericEdits[key] ?: TextFieldValue(persistedValue.toString())

    OutlinedTextField(
        value = displayed,
        onValueChange = { next ->
            if (next.text.length <= 5 && next.text.all(Char::isDigit)) {
                numericEdits[key] = next // empty text is valid until blur
            }
        },
        label = { Text(title) },
        modifier = modifier.onFocusChanged { focus ->
            if (!focus.isFocused) {
                // Commit only on blur. Empty input becomes 1 here (not while deleting).
                val pending = numericEdits.remove(key)
                if (pending != null) {
                    val number = (pending.text.toIntOrNull() ?: 1).coerceIn(range)
                    if (number != persistedValue) onChange(key, number)
                }
            }
        },
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
    )
}

@Composable
private fun OverlayColorEditor(
    title: String, key: String, overlay: Map<String, Any?>,
    fallback: List<Int>, enabled: Boolean,
    onChange: (String, Any?) -> Unit,
) {
    val rgb = overlay.rgb(key, fallback)
    val hex = rgb.joinToString("") { "%02X".format(it) }
    var typed by remember(hex) { mutableStateOf("#$hex") }
    OutlinedTextField(
        value = typed,
        onValueChange = { raw ->
            if (raw.length <= 7 && raw.all { it == '#' || it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                typed = raw.uppercase()
                val clean = typed.removePrefix("#")
                if (clean.length == 6) {
                    val bytes = (0..2).map { clean.substring(it * 2, it * 2 + 2).toIntOrNull(16) }
                    if (bytes.all { it != null }) onChange(key, bytes.map { it!! })
                }
            }
        },
        label = { Text("$title (hex)") }, enabled = enabled,
        singleLine = true, modifier = Modifier.fillMaxWidth(),
        leadingIcon = { Box(Modifier.width(20.dp).height(20.dp).background(rgb.asColor(), RoundedCornerShape(4.dp))) },
    )
}

/** A scaled 1280×720 approximation of the rendering geometry. */
@Composable
private fun OverlayFramePreview(overlay: Map<String, Any?>) {
    val h = overlay.string("anchor_horizontal", "right")
    val v = overlay.string("anchor_vertical", "bottom")
    val alignment = when (v) {
        "top" -> when (h) { "left" -> Alignment.TopStart; "center" -> Alignment.TopCenter; else -> Alignment.TopEnd }
        "center" -> when (h) { "left" -> Alignment.CenterStart; "center" -> Alignment.Center; else -> Alignment.CenterEnd }
        else -> when (h) { "left" -> Alignment.BottomStart; "center" -> Alignment.BottomCenter; else -> Alignment.BottomEnd }
    }
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
            .background(Color(0xFF0A172A), RoundedCornerShape(10.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val height = size.height
            val color = Color(0xFF2A5268)
            drawLine(color, Offset(w * .08f, height), Offset(w * .37f, 0f), strokeWidth = 3f)
            drawLine(color, Offset(w * .27f, height), Offset(w * .56f, 0f), strokeWidth = 3f)
            drawLine(color, Offset(w * .65f, height), Offset(w * .90f, 0f), strokeWidth = 3f)
            drawLine(Color(0xFF1A384E), Offset(0f, height * .55f), Offset(w, height * .55f), strokeWidth = 2f)
            drawCircle(Color(0xFF39BFC7), radius = (height * .028f), center = Offset(w * .48f, height * .52f), style = Stroke(width = 4f))
        }
        // Static AA-like mock media view. This is *not* a screenshot or stream read.
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = 5.dp)
                .fillMaxWidth(.98f).fillMaxHeight(.78f)
                .background(Color(0xFF292A30), RoundedCornerShape(8.dp)),
        ) {
            Text("‹    ●  Spotify  ·  Playlist", Modifier.align(Alignment.TopStart).padding(8.dp),
                color = Color(0xFFD9D9DF), fontSize = 10.sp)
            Column(Modifier.align(Alignment.CenterStart).padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Iris", color = Color(0xFFF6F4F8), fontSize = 16.sp)
                Text("The Goo Goo Dolls", color = Color(0xFFB0B0B7), fontSize = 9.sp)
                Text("━━━━━━━  1:06 / 4:49", color = Color(0xFFC5C5E5), fontSize = 8.sp)
            }
            Box(Modifier.align(Alignment.CenterEnd).padding(end = 10.dp)
                .size(65.dp).background(Color(0xFF4A314E), RoundedCornerShape(4.dp)),
                contentAlignment = Alignment.Center) {
                Text("MUSIC", fontSize = 10.sp, color = Color(0xFFDEC2DF))
            }
            Text("Ⅱ       ◀◀       ▶▶", Modifier.align(Alignment.BottomStart).padding(10.dp),
                color = Color.White, fontSize = 12.sp)
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(24.dp)
            .background(Color(0xFF08090C))) {
            Text("▣     ◉     ♫     ☎     ◉", Modifier.align(Alignment.CenterStart).padding(start = 10.dp),
                color = Color(0xFFEDF0F7), fontSize = 10.sp)
            Text("5G  ▮  21:11", Modifier.align(Alignment.CenterEnd).padding(end = 8.dp),
                color = Color(0xFFDBDEE5), fontSize = 9.sp)
        }
        val ratio = maxWidth.value / 1280f
        val xPx = overlay.number("offset_x_px", overlay.number("box_margin_right_px", 100))
        val yPx = overlay.number("offset_y_px", overlay.number("box_margin_bottom_px", 9))
        val xDp = (xPx.coerceIn(0, 8192) * ratio).dp
        val yDp = (yPx.coerceIn(0, 8192) * ratio).dp
        val paddingX = (overlay.number("box_padding_x_px", 12).coerceIn(0, 2048) * ratio).dp
        val paddingY = (overlay.number("box_padding_y_px", 9).coerceIn(0, 2048) * ratio).dp
        val scale = overlay.number("text_scale", 2)
        val opacity = overlay.number("box_opacity_percent", 0).coerceIn(0, 100) / 100f
        val fg = overlay.rgb("text_rgb", listOf(245, 250, 255)).asColor()
        val bg = overlay.rgb("box_bg_rgb", listOf(16, 22, 32)).asColor().copy(alpha = opacity)
        val borderThickness = overlay.number("box_border_px", 0).coerceIn(0, 20) * ratio
        val borderColor = overlay.rgb("box_border_rgb", listOf(0, 200, 255)).asColor()
        val lines = OverlayMarkup.lines(
            overlay.string("text"),
            overlay.number("max_display_lines", 14),
            overlay.number("max_line_chars", 42).coerceIn(1, 256),
        )
        // Deliberately show the TTF-style design even when the proxy's global
        // overlay_font_path is unknown. The UI explicitly warns when JSON font_path is empty.
        val fontIsConfigured = overlay.string("font_path").isNotBlank()
        val baseFontPx = if (fontIsConfigured) {
            if (scale in 1..4) scale * 12f else scale.coerceIn(1, 200).toFloat()
        } else 8f * scale
        val boxTextSize = (baseFontPx * ratio).coerceIn(7f, 27f)
        if (lines.isNotEmpty()) {
            val withOffsets = Modifier.align(alignment).padding(
                start = if (h == "left") xDp else 0.dp,
                end = if (h == "right") xDp else 0.dp,
                top = if (v == "top") yDp else 0.dp,
                bottom = if (v == "bottom") yDp else 0.dp,
            )
            Box(
                modifier = withOffsets.widthIn(max = maxWidth * .96f)
                    .background(bg)
                    .then(if (borderThickness > 0f) Modifier.border(borderThickness.coerceAtLeast(1f).dp, borderColor) else Modifier)
                    .padding(horizontal = paddingX, vertical = paddingY),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy((overlay.number("line_spacing_px", 6) * ratio).dp)) {
                    lines.forEach { line ->
                        Text(
                            text = OverlayMarkup.renderLine(line, fg, boxTextSize, ttf = true, cssScale = ratio),
                            color = fg,
                            fontSize = boxTextSize.sp,
                            lineHeight = (boxTextSize * 1.14f).sp,
                            fontFamily = if (fontIsConfigured) FontFamily.Default else FontFamily.Monospace,
                            style = TextStyle(shadow = Shadow(Color.Black, Offset(1f, 1f), 1f)),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 400)
@Composable
private fun OverlayFramePreviewDesign() {
    MaterialTheme {
        OverlayFramePreview(
            mapOf(
                "text" to "RPM: 2450\nOIL: 90°C",
                "anchor_horizontal" to "right",
                "anchor_vertical" to "bottom",
                "offset_x_px" to 100,
                "offset_y_px" to 9,
                "text_scale" to 2,
                "box_opacity_percent" to 45,
            )
        )
    }
}

