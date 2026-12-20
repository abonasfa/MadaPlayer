package com.example.data

import android.content.Context
import android.net.Uri
import com.example.model.ExternalSubtitleCue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * Lightweight SRT / ASS / SSA / VTT subtitle parser with automatic
 * UTF-8, UTF-16, and Windows-1256 (Arabic) charset detection.
 */
object SubtitleParser {

    private val assTagRegex = Regex("""\{[^}]*\}""")
    private val htmlTagRegex = Regex("""<[^>]*>""")
    private val srtTimeRegex = Regex("""(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})""")
    private val vttTimeRegex = Regex("""(?:(\d{1,2}):)?(\d{2}):(\d{2})[.](\d{1,3})\s*-->\s*(?:(\d{1,2}):)?(\d{2}):(\d{2})[.](\d{1,3})""")
    private val assTimeRegex = Regex("""(\d+):(\d{2}):(\d{2})[.,](\d{1,3})""")

    suspend fun loadFromUri(
        context: Context,
        uri: Uri,
        displayName: String = ""
    ): List<ExternalSubtitleCue> = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return@withContext emptyList()
        val text = decodeSubtitleBytes(bytes)
        val lower = displayName.lowercase()
        when {
            lower.endsWith(".ass") || lower.endsWith(".ssa") || text.contains("[Events]", ignoreCase = true) -> {
                parseAss(text)
            }
            lower.endsWith(".vtt") || text.trimStart().startsWith("WEBVTT", ignoreCase = true) -> {
                parseSrtOrVtt(text)
            }
            else -> parseSrtOrVtt(text)
        }
    }

    fun decodeSubtitleBytes(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        // UTF-8 BOM
        if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte()
        ) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        // UTF-16 LE BOM
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        }
        // UTF-16 BE BOM
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        // Try strict UTF-8 decoding first
        val utf8 = runCatching {
            val decoder = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        }.getOrNull()
        if (utf8 != null) return utf8

        // Fallback to Windows-1256 (standard Arabic ANSI subtitle encoding)
        return runCatching {
            String(bytes, Charset.forName("windows-1256"))
        }.getOrElse {
            String(bytes, Charsets.ISO_8859_1)
        }
    }

    fun parseSrtOrVtt(raw: String): List<ExternalSubtitleCue> {
        val normalized = raw.replace("\r\n", "\n").replace('\r', '\n')
        val blocks = normalized.split(Regex("""\n{2,}"""))
        val cues = ArrayList<ExternalSubtitleCue>(blocks.size)

        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue

            val timeLineIndex = lines.indexOfFirst { it.contains("-->") }
            if (timeLineIndex == -1) continue

            val timeLine = lines[timeLineIndex]
            val match = srtTimeRegex.find(timeLine) ?: vttTimeRegex.find(timeLine) ?: continue

            if (match.groupValues.size < 9) continue

            val startMs = toMs(
                h = match.groupValues[1].toLongOrNull() ?: 0L,
                m = match.groupValues[2].toLongOrNull() ?: 0L,
                s = match.groupValues[3].toLongOrNull() ?: 0L,
                frac = match.groupValues[4]
            )

            val endMs = toMs(
                h = match.groupValues[5].toLongOrNull() ?: 0L,
                m = match.groupValues[6].toLongOrNull() ?: 0L,
                s = match.groupValues[7].toLongOrNull() ?: 0L,
                frac = match.groupValues[8]
            )

            if (endMs <= startMs) continue

            val text = lines.drop(timeLineIndex + 1)
                .joinToString("\n") { line ->
                    line.replace(assTagRegex, "")
                        .replace(htmlTagRegex, "")
                        .trim()
                }
                .trim()

            if (text.isNotEmpty()) {
                cues.add(ExternalSubtitleCue(startMs, endMs, text))
            }
        }

        cues.sortBy { it.startMs }
        return cues
    }

    fun parseAss(raw: String): List<ExternalSubtitleCue> {
        val normalized = raw.replace("\r\n", "\n").replace('\r', '\n')
        val lines = normalized.lines()
        val cues = ArrayList<ExternalSubtitleCue>()

        var inEvents = false
        var startIdx = 1
        var endIdx = 2
        var textIdx = 9
        var columnCount = 10

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.startsWith("[") && line.endsWith("]")) {
                inEvents = line.equals("[Events]", ignoreCase = true)
                continue
            }
            if (!inEvents) continue

            if (line.startsWith("Format:", ignoreCase = true)) {
                val cols = line.substringAfter(":").split(",").map { it.trim().lowercase() }
                if (cols.isNotEmpty()) {
                    columnCount = cols.size
                    val foundStart = cols.indexOf("start")
                    val foundEnd = cols.indexOf("end")
                    val foundText = cols.indexOf("text")
                    if (foundStart >= 0) startIdx = foundStart
                    if (foundEnd >= 0) endIdx = foundEnd
                    if (foundText >= 0) textIdx = foundText
                }
                continue
            }

            if (line.startsWith("Dialogue:", ignoreCase = true)) {
                val payload = line.substringAfter(":").trimStart()
                val parts = payload.split(",", limit = columnCount)
                if (parts.size <= maxOf(startIdx, endIdx, textIdx)) continue

                val startMs = parseAssTimestamp(parts[startIdx].trim()) ?: continue
                val endMs = parseAssTimestamp(parts[endIdx].trim()) ?: continue
                if (endMs <= startMs) continue

                val cleaned = parts[textIdx]
                    .replace(assTagRegex, "")
                    .replace("\\N", "\n")
                    .replace("\\n", "\n")
                    .replace("\\h", " ")
                    .replace(htmlTagRegex, "")
                    .trim()

                if (cleaned.isNotEmpty()) {
                    cues.add(ExternalSubtitleCue(startMs, endMs, cleaned))
                }
            }
        }

        cues.sortBy { it.startMs }
        return cues
    }

    private fun parseAssTimestamp(value: String): Long? {
        val m = assTimeRegex.find(value) ?: return null
        val h = m.groupValues[1].toLongOrNull() ?: return null
        val min = m.groupValues[2].toLongOrNull() ?: return null
        val sec = m.groupValues[3].toLongOrNull() ?: return null
        val frac = m.groupValues[4]
        val ms = when (frac.length) {
            1 -> frac.toLongOrNull()?.times(100L) ?: 0L
            2 -> frac.toLongOrNull()?.times(10L) ?: 0L
            else -> frac.take(3).toLongOrNull() ?: 0L
        }
        return (h * 3600L + min * 60L + sec) * 1000L + ms
    }

    private fun toMs(h: Long, m: Long, s: Long, frac: String): Long {
        val ms = when (frac.length) {
            1 -> frac.toLongOrNull()?.times(100L) ?: 0L
            2 -> frac.toLongOrNull()?.times(10L) ?: 0L
            else -> frac.take(3).toLongOrNull() ?: 0L
        }
        return (h * 3600L + m * 60L + s) * 1000L + ms
    }

    /**
     * Binary-search cue lookup for smooth real-time subtitle rendering.
     * Supports multiple overlapping cues (e.g., ASS dialogue lines).
     */
    fun findActiveText(cues: List<ExternalSubtitleCue>, positionMs: Long): String {
        if (cues.isEmpty()) return ""
        var low = 0
        var high = cues.lastIndex
        var candidate = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (cues[mid].startMs <= positionMs) {
                candidate = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        if (candidate == -1) return ""

        // Gather up to a small window of overlapping cues near the candidate
        val active = mutableListOf<String>()
        var idx = candidate
        while (idx >= 0 && idx >= candidate - 4) {
            val cue = cues[idx]
            if (positionMs in cue.startMs..cue.endMs) {
                active.add(0, cue.text)
            }
            idx--
        }
        return active.joinToString("\n")
    }
}
