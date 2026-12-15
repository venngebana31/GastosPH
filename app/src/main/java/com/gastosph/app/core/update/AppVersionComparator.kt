package com.gastosph.app.core.update

/**
 * Pure-Kotlin semantic version comparator for GitHub release tags (e.g. `v1.0.1`, `1.2.0`)
 * versus the installed `BuildConfig.VERSION_NAME`.
 */
object AppVersionComparator {

    data class ParsedVersion(
        val numericParts: List<Int>,
        val preRelease: String?,
    ) : Comparable<ParsedVersion> {
        override fun compareTo(other: ParsedVersion): Int {
            val maxLen = maxOf(numericParts.size, other.numericParts.size)
            for (i in 0 until maxLen) {
                val a = numericParts.getOrElse(i) { 0 }
                val b = other.numericParts.getOrElse(i) { 0 }
                if (a != b) return a.compareTo(b)
            }
            // Stable release (preRelease == null) is newer than a pre-release of the same core version.
            return when {
                preRelease == null && other.preRelease == null -> 0
                preRelease == null -> 1
                other.preRelease == null -> -1
                else -> preRelease.compareTo(other.preRelease, ignoreCase = true)
            }
        }
    }

    /** Parses strings like `v1.2.3`, `1.2`, or `v1.2.3-rc1`. Returns `null` if invalid. */
    fun parse(raw: String): ParsedVersion? {
        val trimmed = raw.trim().removePrefix("v").removePrefix("V")
        if (trimmed.isEmpty()) return null

        val dashIndex = trimmed.indexOf('-')
        val corePart = if (dashIndex >= 0) trimmed.substring(0, dashIndex) else trimmed
        val prePart = if (dashIndex >= 0) trimmed.substring(dashIndex + 1).ifBlank { null } else null

        val segments = corePart.split('.')
        if (segments.isEmpty()) return null
        val numbers = segments.map { seg -> seg.toIntOrNull() ?: return null }
        if (numbers.any { it < 0 }) return null

        return ParsedVersion(numericParts = numbers, preRelease = prePart)
    }

    /** Returns `true` when [remoteTag] represents a strictly newer version than [installedVersion]. */
    fun isNewer(remoteTag: String, installedVersion: String): Boolean {
        val remote = parse(remoteTag) ?: return false
        val installed = parse(installedVersion) ?: return false
        return remote > installed
    }

    /** Normalizes a tag like `v1.0.1` to `1.0.1` for clean UI display. */
    fun displayVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V")
}
