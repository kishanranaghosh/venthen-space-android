package dev.venthen.space.ui.common

import java.text.DateFormat
import java.util.Date
import java.util.Locale

object Formatters {
    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "0 B"
        if (bytes < 1024L) return "$bytes B"
        val kib = bytes / 1024.0
        if (kib < 1024.0) return String.format(Locale.US, "%.1f KiB", kib)
        val mib = kib / 1024.0
        if (mib < 1024.0) return String.format(Locale.US, "%.1f MiB", mib)
        val gib = mib / 1024.0
        return String.format(Locale.US, "%.2f GiB", gib)
    }

    fun formatTimestamp(epochMs: Long): String {
        if (epochMs <= 0L) return "Unknown date"
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(epochMs))
    }
}
