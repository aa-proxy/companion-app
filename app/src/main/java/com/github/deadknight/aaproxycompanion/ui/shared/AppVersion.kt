package com.github.deadknight.aaproxycompanion.ui.shared

data class AppVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val beta: Int
) : Comparable<AppVersion> {

    override fun compareTo(other: AppVersion): Int {
        return compareValuesBy(
            this,
            other,
            AppVersion::major,
            AppVersion::minor,
            AppVersion::patch,
            AppVersion::beta
        )
    }

    companion object {
        fun parse(value: String): AppVersion {
            val parts = value.split(".").map { it.toIntOrNull() ?: 0 }

            return AppVersion(
                major = parts.getOrNull(0) ?: 0,
                minor = parts.getOrNull(1) ?: 0,
                patch = parts.getOrNull(2) ?: 0,
                beta = parts.getOrNull(3) ?: 0
            )
        }
    }
}