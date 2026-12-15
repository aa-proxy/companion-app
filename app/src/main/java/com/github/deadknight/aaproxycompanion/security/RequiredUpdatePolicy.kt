package com.github.deadknight.aaproxycompanion.security

import java.net.URI

/** UI policy only: never changes authenticated API access or APK installation rules. */
internal object RequiredUpdatePolicy {
    private fun parts(value: String): List<Int>? {
        val pieces = value.trim().split('.')
        if (pieces.size !in 1..4) return null
        val parsed = pieces.map { part ->
            if (part.length !in 1..10 || part.any { it !in '0'..'9' }) return null
            part.toIntOrNull() ?: return null
        }
        return parsed + List(4 - parsed.size) { 0 }
    }

    private fun compare(a: List<Int>, b: List<Int>): Int {
        for (i in 0..3) {
            val cmp = a[i].compareTo(b[i])
            if (cmp != 0) return cmp
        }
        return 0
    }

    fun isBelowMinimum(installed: String, minimum: String): Boolean {
        val current = parts(installed) ?: return false
        val required = parts(minimum) ?: return false
        return compare(current, required) < 0
    }

    private fun validUrl(value: String): Boolean = try {
        val url = URI(value)
        url.scheme.equals("https", ignoreCase = true) && !url.host.isNullOrBlank() &&
            url.userInfo == null && url.fragment == null
    } catch (_: Exception) { false }

    fun select(
        installed: String, minimum: String,
        stable: String, stableUrl: String,
        beta: String, betaUrl: String, betaChannel: Boolean
    ): Pair<String, String>? {
        val current = parts(installed) ?: return null
        val required = parts(minimum) ?: return null
        if (compare(current, required) >= 0) return null
        // Never force a stable-channel user onto beta. Beta users can fall back to stable.
        val candidates = if (betaChannel) listOf(beta to betaUrl, stable to stableUrl)
            else listOf(stable to stableUrl)
        return candidates.firstOrNull { (name, url) ->
            val candidate = parts(name) ?: return@firstOrNull false
            compare(candidate, required) >= 0 && compare(candidate, current) > 0 && validUrl(url)
        }
    }
}
