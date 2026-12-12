package com.example.ui

import java.util.Locale
import kotlin.math.roundToInt

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}

fun formatDurationArabic(ms: Long): String {
    if (ms <= 0L) return "—"
    val totalSec = ms / 1000L
    val mins = totalSec / 60L
    val hours = mins / 60L
    return when {
        hours > 0 -> "${hours}س ${mins % 60}د"
        mins > 0 -> "${mins}د"
        else -> "${totalSec}ث"
    }
}

fun formatPercent(value: Float): String {
    return "${value.roundToInt().coerceIn(0, 100)}%"
}

fun formatSpeedKbps(kbps: Float): String {
    return if (kbps >= 1024f) {
        String.format(Locale.US, "%.1f MB/s", kbps / 1024f)
    } else {
        String.format(Locale.US, "%.0f KB/s", kbps)
    }
}

fun formatClockMhz(mhz: Int, compact: Boolean = false): String {
    val safeMhz = if (mhz <= 0) 2400 else mhz
    return if (safeMhz >= 1000) {
        String.format(Locale.US, if (compact) "%.2fGHz" else "%.2f GHz", safeMhz / 1000f)
    } else {
        if (compact) "${safeMhz}MHz" else "$safeMhz MHz"
    }
}

