package com.github.deadknight.aaproxycompanion.ui.overlay

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp

/**
 * Local preview of aa-proxy-rs' limited HTML styling. It is not an Android WebView:
 * only the tags and CSS declarations understood by overlay.rs are interpreted.
 * The actual AA video is never decoded or accessed by this module.
 */
internal object OverlayMarkup {
    private data class Style(
        val fg: Color,
        val bg: Color? = null,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val underline: Boolean = false,
        val fontPx: Float,
    )

    private val supportedTags = setOf("b", "strong", "i", "em", "u", "font", "span", "mark")
    private val attrPattern = Regex("([a-zA-Z][a-zA-Z0-9_-]*)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s/>]+))")
    private val dynamicValues = mapOf(
        "battery_level_percentage" to "72",
        "speed_kmh" to "80",
        "external_temp_celsius" to "24",
        "battery_level_wh" to "380",
        "battery_capacity_wh" to "520",
    )

    private fun decodeEntities(text: String) = text
        .replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&amp;", "&").replace("&quot;", "\"")
        .replace("&#39;", "'").replace("&apos;", "'").replace("&deg;", "°")

    // Escape both closing braces as well: Android ICU rejects bare "}}" in regex patterns.
    private val variablePattern = Regex("""\{\{([a-zA-Z0-9_]+)(?::[0-9]+)?\}\}""")

    private fun sampleVariables(raw: String): String =
        variablePattern.replace(raw) { match -> dynamicValues[match.groupValues[1]] ?: match.value }

    // Show explicit fallback values rather than raw ws.overlay placeholders in local preview.
    private val overlayDynamicFallbackPattern = Regex("""\{\{ws\.[a-z0-9_.-]+(?::[0-6])?\s*\|\s*([^{}|]*)\}\}""")

    fun lines(raw: String, maxLines: Int, maxChars: Int): List<String> {
        if (raw.isBlank()) return emptyList()
        val normalized = overlayDynamicFallbackPattern.replace(sampleVariables(raw)) { match ->
            match.groupValues[1].trim().ifEmpty { "—" }
        }
            .replace("\\r\\n", "\n").replace("\\n", "\n").replace("\\r", "\n")
            .replace("\r\n", "\n").replace('\r', '\n')
            .replace(Regex("(?i)<br\\s*/?>|</p>|</div>"), "\n")
        val result = normalized.split('\n').map { line ->
            val expanded = line.replace("\t", "  ").trimEnd()
            // Proxy truncates visible characters while retaining markup tags.
            val out = StringBuilder()
            var inTag = false
            var visibleCount = 0
            for (ch in expanded) {
                if (ch == '<') inTag = true
                if (inTag || visibleCount < maxChars) {
                    out.append(ch)
                    if (!inTag && ch != '>') visibleCount++
                }
                if (ch == '>') inTag = false
            }
            out.toString()
        }.dropWhile(String::isBlank).dropLastWhile(String::isBlank)
        return result.take(maxLines.coerceIn(1, 64))
    }

    /** Built-in bitmap font ignores styling, exactly as the Rust renderer does. */
    fun renderLine(line: String, defaultFg: Color, defaultFontPx: Float, ttf: Boolean, cssScale: Float = 1f): AnnotatedString {
        if (!ttf) {
            val stripped = line.replace(Regex("<[^>]*>"), "")
            return AnnotatedString(decodeEntities(stripped))
        }
        val stack = mutableListOf(Style(defaultFg, fontPx = defaultFontPx))
        val result = AnnotatedString.Builder()
        val tagRegex = Regex("<([^>]*)>")
        var pos = 0
        fun appendText(text: String) {
            if (text.isEmpty()) return
            val style = stack.last()
            result.pushStyle(SpanStyle(
                color = style.fg,
                background = style.bg ?: Color.Unspecified,
                fontWeight = if (style.bold) FontWeight.Bold else FontWeight.Normal,
                fontStyle = if (style.italic) FontStyle.Italic else FontStyle.Normal,
                textDecoration = if (style.underline) TextDecoration.Underline else TextDecoration.None,
                fontSize = style.fontPx.sp,
            ))
            result.append(decodeEntities(text))
            result.pop()
        }
        for (m in tagRegex.findAll(line)) {
            appendText(line.substring(pos, m.range.first))
            pos = m.range.last + 1
            val body = m.groupValues[1].trim()
            val closing = body.startsWith('/')
            val tag = body.removePrefix("/").trim().substringBefore(' ').lowercase().trimEnd('/')
            if (tag !in supportedTags) continue
            if (closing) {
                if (stack.size > 1) stack.removeAt(stack.lastIndex)
                continue
            }
            val attrs = attrPattern.findAll(body).associate {
                it.groupValues[1].lowercase() to it.groupValues.drop(2).firstOrNull(String::isNotEmpty).orEmpty()
            }
            var next = stack.last()
            when (tag) {
                "b", "strong" -> next = next.copy(bold = true)
                "i", "em" -> next = next.copy(italic = true)
                "u" -> next = next.copy(underline = true)
                "mark" -> next = next.copy(bg = Color.Yellow)
                "font" -> parseColor(attrs["color"])?.let { next = next.copy(fg = it) }
            }
            if (tag == "span" || tag == "mark") {
                attrs["style"]?.split(';')?.forEach { declaration ->
                    val prop = declaration.substringBefore(':').trim().lowercase()
                    val value = declaration.substringAfter(':', "").trim()
                    when (prop) {
                        "color" -> parseColor(value)?.let { next = next.copy(fg = it) }
                        "background-color", "background" -> {
                            if (value.equals("transparent", true) || value.equals("none", true)) next = next.copy(bg = null)
                            else parseColor(value)?.let { next = next.copy(bg = it) }
                        }
                        "font-weight" -> when (value.lowercase()) {
                            "bold", "bolder", "700", "800", "900" -> next = next.copy(bold = true)
                            "normal", "lighter", "400" -> next = next.copy(bold = false)
                        }
                        "font-style" -> when (value.lowercase()) {
                            "italic", "oblique" -> next = next.copy(italic = true)
                            "normal" -> next = next.copy(italic = false)
                        }
                        "text-decoration", "text-decoration-line" -> {
                            if ("underline" in value.lowercase()) next = next.copy(underline = true)
                            else if ("none" in value.lowercase()) next = next.copy(underline = false)
                        }
                        "font-size" -> {
                            val numeric = Regex("^[0-9.]+").find(value)?.value?.toFloatOrNull()
                            if (numeric != null && numeric in 6f..120f) next = next.copy(fontPx = numeric * cssScale)
                        }
                    }
                }
            }
            stack.add(next)
        }
        appendText(line.substring(pos))
        return result.toAnnotatedString()
    }

    private fun parseColor(value: String?): Color? {
        val v = value?.trim()?.lowercase() ?: return null
        val hex = v.removePrefix("#")
        if (v.startsWith('#')) {
            val expanded = if (hex.length == 3 && hex.all { it.isHexDigit() })
                hex.map { "$it$it" }.joinToString("") else hex.take(6)
            return if (expanded.length == 6 && expanded.all { it.isHexDigit() })
                Color(0xFF000000 or (expanded.toLong(16))) else null
        }
        if (v.startsWith("rgb(") || v.startsWith("rgba(")) {
            val rgb = v.substringAfter('(').substringBefore(')').split(',').take(3).map { it.trim().toIntOrNull() }
            if (rgb.size == 3 && rgb.all { it != null && it in 0..255 }) {
                return Color(0xFF000000 or ((rgb[0]!! shl 16) or (rgb[1]!! shl 8) or rgb[2]!!).toLong())
            }
        }
        return when (v) {
            "red" -> Color.Red; "white" -> Color.White; "black" -> Color.Black
            "yellow" -> Color.Yellow; "lime" -> Color(0xFF32CD32); "green" -> Color(0xFF00FF00)
            "blue" -> Color(0xFF0064FF); "cyan", "aqua" -> Color.Cyan
            "orange" -> Color(0xFFFFA500)
            "gray", "grey" -> Color.Gray; "gold" -> Color(0xFFFFD700)
            "lightgray", "lightgrey" -> Color(0xFFD3D3D3); "darkgray", "darkgrey" -> Color(0xFF404040)
            "silver" -> Color(0xFFC0C0C0); "maroon" -> Color(0xFF800000)
            "olive" -> Color(0xFF808000); "navy" -> Color(0xFF000080)
            "purple" -> Color(0xFF800080); "teal" -> Color(0xFF008080)
            "coral" -> Color(0xFFFF7F50); "tomato" -> Color(0xFFFF6347)
            "magenta", "fuchsia" -> Color.Magenta
            else -> null
        }
    }

    private fun Char.isHexDigit() = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'
}
