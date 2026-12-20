package com.example.model

import android.net.Uri
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.SubCyan
import com.example.ui.theme.SubGreen
import com.example.ui.theme.SubWhite
import com.example.ui.theme.SubYellow

enum class AppLanguage(val code: String) {
    SYSTEM("system"),
    ENGLISH("en"),
    ARABIC("ar");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

enum class DecoderMode {
    HW,
    SW;

    companion object {
        fun fromName(name: String?): DecoderMode =
            entries.firstOrNull { it.name == name } ?: HW
    }
}

enum class AspectRatioMode {
    FIT,
    STRETCH,
    CROP;

    fun next(): AspectRatioMode = when (this) {
        FIT -> STRETCH
        STRETCH -> CROP
        CROP -> FIT
    }
}

enum class SortOrder {
    NAME,
    DATE,
    SIZE,
    DURATION
}

enum class BrowserTab {
    FOLDERS,
    ALL_VIDEOS,
    RECENT
}

enum class SubtitleColor(val colorValue: Color, val key: String) {
    WHITE(SubWhite, "white"),
    YELLOW(SubYellow, "yellow"),
    CYAN(SubCyan, "cyan"),
    GREEN(SubGreen, "green");

    companion object {
        fun fromKey(key: String?): SubtitleColor =
            entries.firstOrNull { it.key == key } ?: WHITE
    }
}

data class SubtitleStyle(
    val fontSizeSp: Float = 20f,
    val hasShadow: Boolean = true,
    val hasBackgroundBox: Boolean = false,
    val textColor: SubtitleColor = SubtitleColor.WHITE,
    val forceRtl: Boolean = false,
    val delayMs: Long = 0L
)

data class PlayerSettings(
    val decoderMode: DecoderMode = DecoderMode.HW,
    val playbackSpeed: Float = 1.0f,
    val aspectRatioMode: AspectRatioMode = AspectRatioMode.FIT,
    val subtitleStyle: SubtitleStyle = SubtitleStyle(),
    val language: AppLanguage = AppLanguage.SYSTEM
)

data class ExternalSubtitleFile(
    val uriString: String,
    val name: String
)

data class VideoItem(
    val id: String,
    val uriString: String,
    val title: String,
    val folderUriString: String,
    val folderName: String,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val lastModifiedMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val mimeType: String = "video/*",
    val matchingSubtitle: ExternalSubtitleFile? = null,
    val resumePositionMs: Long = 0L,
    val lastPlayedMs: Long = 0L
) {
    val uri: Uri get() = Uri.parse(uriString)
    val isWatchedProgress: Boolean
        get() = durationMs > 0 && resumePositionMs > 2_000L && resumePositionMs < durationMs - 2_000L
    val resolutionLabel: String
        get() = when {
            width >= 3800 || height >= 2100 -> "4K"
            width >= 1900 || height >= 1060 -> "1080p"
            width >= 1260 || height >= 700 -> "720p"
            height > 0 -> "${height}p"
            else -> ""
        }
    val formatExtension: String
        get() = title.substringAfterLast('.', "").uppercase().takeIf { it.length in 2..4 } ?: ""
}

data class VideoFolder(
    val uriString: String,
    val name: String,
    val isPickedBucket: Boolean = false,
    val videos: List<VideoItem> = emptyList(),
    val permissionLost: Boolean = false
) {
    val videoCount: Int get() = videos.size
    val totalSizeBytes: Long get() = videos.sumOf { it.sizeBytes }
    val previewVideoUri: String? get() = videos.firstOrNull()?.uriString
}

data class RecentVideoEntry(
    val uriString: String,
    val title: String,
    val folderName: String,
    val folderUriString: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val resumePositionMs: Long,
    val lastPlayedMs: Long,
    val subtitleUriString: String? = null,
    val subtitleName: String? = null
) {
    fun toVideoItem(): VideoItem = VideoItem(
        id = uriString,
        uriString = uriString,
        title = title,
        folderUriString = folderUriString,
        folderName = folderName,
        durationMs = durationMs,
        sizeBytes = sizeBytes,
        lastModifiedMs = lastPlayedMs,
        matchingSubtitle = if (!subtitleUriString.isNullOrBlank() && !subtitleName.isNullOrBlank()) {
            ExternalSubtitleFile(subtitleUriString, subtitleName)
        } else {
            null
        },
        resumePositionMs = resumePositionMs,
        lastPlayedMs = lastPlayedMs
    )
}

data class AudioTrackInfo(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String,
    val details: String,
    val isSelected: Boolean
)

data class SubtitleTrackInfo(
    val id: String,
    val label: String,
    val language: String,
    val isExternal: Boolean,
    val isSelected: Boolean,
    val groupIndex: Int = -1,
    val trackIndex: Int = -1,
    val externalFile: ExternalSubtitleFile? = null
)

data class ExternalSubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)
