package com.example.data

import java.util.Locale
import kotlin.math.abs

object FormatUtils {

    fun formatDuration(durationMs: Long): String {
        val safeMs = durationMs.coerceAtLeast(0L)
        val totalSeconds = safeMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatSeekDelta(deltaMs: Long): String {
        val sign = if (deltaMs >= 0L) "+" else "-"
        return "$sign${formatDuration(abs(deltaMs))}"
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun formatSpeed(speed: Float): String {
        return if (speed % 1f == 0f) {
            String.format(Locale.US, "%.1fx", speed)
        } else {
            val formatted = String.format(Locale.US, "%.2f", speed).trimEnd('0')
            "${formatted}x"
        }
    }

    fun formatDelayOffset(delayMs: Long): String {
        val seconds = delayMs / 1000.0
        return if (delayMs == 0L) {
            "0.0s"
        } else {
            String.format(Locale.US, "%+.1fs", seconds)
        }
    }

    fun containsArabic(text: String): Boolean {
        return text.any { ch ->
            ch in '\u0600'..'\u06FF' ||
                ch in '\u0750'..'\u077F' ||
                ch in '\u08A0'..'\u08FF' ||
                ch in '\uFB50'..'\uFDFF' ||
                ch in '\uFE70'..'\uFEFF'
        }
    }
}
