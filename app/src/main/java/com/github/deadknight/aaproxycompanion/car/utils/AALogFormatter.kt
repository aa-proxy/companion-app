package com.github.deadknight.aaproxycompanion.car.utils

data class CarLogRow(
    val title: String,
    val text: String?,
    val raw: String
)

object AALogFormatter {

    private val logRegex = Regex(
        """^(\d{4}-\d{2}-\d{2}),\s+(\d{2}:\d{2}:\d{2})\.\d+\s+\[(\w+)]\s*(.*)$"""
    )

    fun format(rawLine: String): CarLogRow {
        val cleaned = rawLine
            .replace(Regex("""\u001B\[[;\d]*m"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()

        val match = logRegex.find(cleaned)
        if (match == null) {
            return CarLogRow(
                title = cleaned.take(60),
                text = null,
                raw = rawLine
            )
        }

        val level = match.groupValues[3]
        val tail = stripLeadingEmoji(match.groupValues[4].trim())

        val component = extractComponent(tail)
        val message = extractMessage(tail, component)

        val title = if (component != null) {
            "$component • $level"
        } else {
            level
        }

        return CarLogRow(
            title = title,
            text = message,
            raw = rawLine
        )
    }

    private fun extractComponent(tail: String): String? {
        val known = listOf("bluetooth", "usb", "proxy", "main")
        return known.firstOrNull { tail.startsWith("$it:") }
    }

    private fun extractMessage(tail: String, component: String?): String {
        val withoutComponent = if (component != null) {
            tail.removePrefix("$component:").trim()
        } else {
            tail
        }

        return stripLeadingEmoji(withoutComponent)
    }

    private fun stripLeadingEmoji(text: String): String {
        return text
            .replace(Regex("""^[\p{So}\p{Cn}]+\s*"""), "")
            .trim()
    }
}