package com.github.deadknight.aaproxycompanion.ui.overlay

/** Stateless formatting shared by the Companion's Dynamic Overlay Builder. */
internal enum class OverlayFieldKind(val label: String) {
    API("Dynamic REST / WS"), LEGACY("Existing WS topic"), STATIC("Static text")
}

internal data class OverlayDynamicField(
    val kind: OverlayFieldKind = OverlayFieldKind.API,
    val label: String = "New value",
    val source: String = "custom",
    val key: String = "value",
    // Deliberately empty: sample data must never be mistaken for live telemetry.
    val sample: String = "",
    val unit: String = "",
    val fallback: String = "—",
    val decimals: String = "0",
    val color: String = "#bfeff4",
)

internal object OverlayDynamicModel {
    private val ident = Regex("[a-z0-9_-]{1,48}")
    private val color = Regex("#[a-fA-F0-9]{6}")
    private val fontLine = Regex("""^<font color="(#[0-9a-fA-F]{6})">([^<>]*?)</font>$""")
    private val variable = Regex("""^\{\{ws\.(overlay\.)?([a-z0-9_-]+)\.([a-z0-9_-]+):([0-6]) \| ([^{}|<>]*)\}\}([^<>]*)$""")

    private fun escapeText(text: String) = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    private fun unescapeText(text: String) = text.replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")

    fun generate(fields: List<OverlayDynamicField>): String {
        require(fields.isNotEmpty()) { "Add at least one field first." }
        require(fields.size <= 32) { "Maximum 32 fields per layout." }
        val result = fields.mapIndexed { index, field ->
            val n = index + 1
            val label = field.label.trim()
            require(label.isNotEmpty() && label.length <= 80) { "Field $n: label is required (max 80 characters)." }
            require(color.matches(field.color)) { "Field $n: invalid #RRGGBB color." }
            val value = if (field.kind == OverlayFieldKind.STATIC) {
                escapeText(field.sample)
            } else {
                require(ident.matches(field.source) && ident.matches(field.key)) {
                    "Field $n: source and key must contain 1–48 lowercase letters, digits, _ or -."
                }
                val precision = field.decimals.toIntOrNull()
                require(precision != null && precision in 0..6) { "Field $n: decimals must be 0–6." }
                val fallback = field.fallback.trim().ifEmpty { "—" }
                require(!fallback.contains("}}") && '|' !in fallback && '<' !in fallback) {
                    "Field $n: fallback contains unsupported characters."
                }
                val prefix = if (field.kind == OverlayFieldKind.API) "ws.overlay" else "ws"
                "{{${prefix}.${field.source}.${field.key}:$precision | $fallback}}"
            }
            "<font color=\"${field.color}\">${escapeText(label)}: ${value}${escapeText(field.unit)}</font>"
        }.joinToString("\n")
        require(result.toByteArray(Charsets.UTF_8).size <= 8192) { "Overlay text exceeds 8192 bytes." }
        return result
    }

    /** Only restore complete, exact Builder layouts. Never rewrite hand-authored text. */
    fun restore(text: String): List<OverlayDynamicField>? {
        val lines = text.trim().lines().filter(String::isNotBlank)
        if (lines.isEmpty() || lines.size > 32) return null
        return lines.map { line ->
            val outer = fontLine.matchEntire(line) ?: return null
            val split = outer.groupValues[2].indexOf(": ")
            if (split < 1) return null
            val label = unescapeText(outer.groupValues[2].substring(0, split))
            val content = outer.groupValues[2].substring(split + 2)
            val match = variable.matchEntire(content)
            if (match == null) {
                OverlayDynamicField(kind = OverlayFieldKind.STATIC, label = label,
                    sample = unescapeText(content), color = outer.groupValues[1])
            } else {
                OverlayDynamicField(
                    kind = if (match.groupValues[1].isEmpty()) OverlayFieldKind.LEGACY else OverlayFieldKind.API,
                    label = label, source = match.groupValues[2], key = match.groupValues[3],
                    decimals = match.groupValues[4], fallback = match.groupValues[5],
                    unit = unescapeText(match.groupValues[6]), sample = "", color = outer.groupValues[1],
                )
            }
        }
    }

    fun sampleBatches(fields: List<OverlayDynamicField>, ttlMs: Int, includeEmpty: Boolean): List<Map<String, Any?>> {
        require(ttlMs in 250..60000) { "TTL must be between 250 and 60000 ms." }
        val grouped = linkedMapOf<String, MutableMap<String, Any?>>()
        fields.filter { it.kind == OverlayFieldKind.API && ident.matches(it.source) && ident.matches(it.key) }
            .forEach { field ->
                val raw = field.sample.trim()
                if (raw.isEmpty() && !includeEmpty) return@forEach
                val value: Any? = if (raw.isEmpty()) null
                    else raw.toLongOrNull() ?: raw.toDoubleOrNull()?.takeIf { it.isFinite() } ?: raw
                grouped.getOrPut(field.source) { linkedMapOf() }[field.key] = value
            }
        return grouped.map { (source, values) -> mapOf("source" to source, "values" to values, "ttl_ms" to ttlMs) }
    }

    // No extra JSON dependency; only used for readable, copyable sample snippets.
    private fun json(value: Any?): String = when (value) {
        null -> "null"
        is String -> "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"")
            .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t") + "\""
        is Number, is Boolean -> value.toString()
        is Map<*, *> -> value.entries.joinToString(",", "{", "}") { json(it.key.toString()) + ":" + json(it.value) }
        is Iterable<*> -> value.joinToString(",", "[", "]") { json(it) }
        else -> json(value.toString())
    }
    private fun shellQuote(text: String) = "'" + text.replace("'", "'\\''") + "'"

    fun restExample(fields: List<OverlayDynamicField>, ttlMs: Int): String {
        val batches = sampleBatches(fields, ttlMs, true)
        if (batches.isEmpty()) return "# Add a Dynamic REST / WS field first."
        return "# Replace null with real sensor values before sending.\n" + batches.joinToString("\n\n") {
            "curl -X POST 'http://DEVICE_IP/overlay/data' \\\n  -H 'Content-Type: application/json' \\\n  -H \"Authorization: Bearer \${OVERLAY_DATA_TOKEN:?Set OVERLAY_DATA_TOKEN first}\" \\\n  -d " + shellQuote(json(it))
        }
    }
    fun wsExample(fields: List<OverlayDynamicField>, ttlMs: Int): String {
        val batches = sampleBatches(fields, ttlMs, true)
        if (batches.isEmpty()) return "// Add a Dynamic REST / WS field first."
        return """// Replace null with actual sensor values. Partial updates merge; TTL is per field.
const socket = new WebSocket('ws://DEVICE_IP/ws/overlay');
socket.addEventListener('open', () => {
  socket.send(JSON.stringify({type:'auth', token:'YOUR_TOKEN'}));
});
socket.addEventListener('message', ({data}) => {
  const message = JSON.parse(data);
  if (message.type === 'authenticated') {
""" + batches.joinToString("\n") { "    socket.send(JSON.stringify({type:'update', ...${json(it)}}));" } + "\n  }\n});"
    }
}
