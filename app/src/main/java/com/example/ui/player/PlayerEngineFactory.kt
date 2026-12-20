package com.example.ui.player

import android.content.Context
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import com.example.model.AudioTrackInfo
import com.example.model.DecoderMode
import com.example.model.SubtitleTrackInfo
import java.util.Locale

@OptIn(UnstableApi::class)
object PlayerEngineFactory {

    fun createPlayer(context: Context, decoderMode: DecoderMode): ExoPlayer {
        val codecSelector = MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            val available = MediaCodecSelector.DEFAULT.getDecoderInfos(
                mimeType,
                requiresSecureDecoder,
                requiresTunnelingDecoder
            )
            if (available.size <= 1) {
                available
            } else {
                when (decoderMode) {
                    DecoderMode.SW -> available.sortedBy { info ->
                        if (isSoftwareCodec(info)) 0 else 1
                    }
                    DecoderMode.HW -> available.sortedBy { info ->
                        if (isSoftwareCodec(info)) 1 else 0
                    }
                }
            }
        }

        val renderersFactory = DefaultRenderersFactory(context)
            .setExtensionRendererMode(
                if (decoderMode == DecoderMode.SW) {
                    DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                } else {
                    DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                }
            )
            .setEnableDecoderFallback(true)
            .setMediaCodecSelector(codecSelector)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        return ExoPlayer.Builder(context, renderersFactory)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(10_000L)
            .setSeekForwardIncrementMs(10_000L)
            .build()
    }

    private fun isSoftwareCodec(info: MediaCodecInfo): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && info.softwareOnly) {
            return true
        }
        val lower = info.name.lowercase(Locale.US)
        return lower.startsWith("omx.google.") ||
            lower.startsWith("c2.android.") ||
            lower.contains(".sw.") ||
            lower.contains(".software.")
    }

    fun extractAudioTracks(tracks: Tracks): List<AudioTrackInfo> {
        val result = mutableListOf<AudioTrackInfo>()
        tracks.groups.forEachIndexed { groupIdx, group ->
            if (group.type == C.TRACK_TYPE_AUDIO) {
                for (trackIdx in 0 until group.length) {
                    if (!group.isTrackSupported(trackIdx)) continue
                    val format = group.getTrackFormat(trackIdx)
                    val langCode = format.language.orEmpty()
                    val langName = if (langCode.isNotBlank() && langCode != "und") {
                        Locale(langCode).getDisplayLanguage(Locale.getDefault()).replaceFirstChar { it.uppercase() }
                    } else {
                        ""
                    }
                    val label = format.label?.takeIf { it.isNotBlank() }
                        ?: langName.ifBlank { "Track ${result.size + 1}" }
                    val channels = when (format.channelCount) {
                        1 -> "Mono"
                        2 -> "Stereo"
                        6 -> "5.1"
                        8 -> "7.1"
                        else -> if (format.channelCount > 0) "${format.channelCount}ch" else ""
                    }
                    val codec = format.sampleMimeType
                        ?.substringAfter('/')
                        ?.uppercase(Locale.US)
                        .orEmpty()
                    val details = listOf(channels, codec).filter { it.isNotBlank() }.joinToString(" • ")

                    result.add(
                        AudioTrackInfo(
                            groupIndex = groupIdx,
                            trackIndex = trackIdx,
                            label = label,
                            language = langName,
                            details = details,
                            isSelected = group.isTrackSelected(trackIdx)
                        )
                    )
                }
            }
        }
        return result
    }

    fun extractEmbeddedSubtitleTracks(tracks: Tracks): List<SubtitleTrackInfo> {
        val result = mutableListOf<SubtitleTrackInfo>()
        tracks.groups.forEachIndexed { groupIdx, group ->
            if (group.type == C.TRACK_TYPE_TEXT) {
                for (trackIdx in 0 until group.length) {
                    if (!group.isTrackSupported(trackIdx)) continue
                    val format = group.getTrackFormat(trackIdx)
                    val langCode = format.language.orEmpty()
                    val langName = if (langCode.isNotBlank() && langCode != "und") {
                        Locale(langCode).getDisplayLanguage(Locale.getDefault()).replaceFirstChar { it.uppercase() }
                    } else {
                        ""
                    }
                    val label = format.label?.takeIf { it.isNotBlank() }
                        ?: langName.ifBlank { "Subtitle ${result.size + 1}" }
                    result.add(
                        SubtitleTrackInfo(
                            id = "embedded_${groupIdx}_$trackIdx",
                            label = label,
                            language = langName,
                            isExternal = false,
                            isSelected = group.isTrackSelected(trackIdx),
                            groupIndex = groupIdx,
                            trackIndex = trackIdx
                        )
                    )
                }
            }
        }
        return result
    }

    fun selectAudioTrack(player: ExoPlayer, track: AudioTrackInfo?) {
        val paramsBuilder = player.trackSelectionParameters.buildUpon()
        if (track == null) {
            paramsBuilder.setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
        } else {
            val group = player.currentTracks.groups.getOrNull(track.groupIndex) ?: return
            paramsBuilder.setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            paramsBuilder.setOverrideForType(
                TrackSelectionOverride(group.mediaTrackGroup, listOf(track.trackIndex))
            )
        }
        player.trackSelectionParameters = paramsBuilder.build()
    }

    fun selectEmbeddedSubtitle(player: ExoPlayer, track: SubtitleTrackInfo?) {
        val paramsBuilder = player.trackSelectionParameters.buildUpon()
        if (track == null) {
            paramsBuilder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            paramsBuilder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
        } else {
            val group = player.currentTracks.groups.getOrNull(track.groupIndex) ?: return
            paramsBuilder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            paramsBuilder.setOverrideForType(
                TrackSelectionOverride(group.mediaTrackGroup, listOf(track.trackIndex))
            )
        }
        player.trackSelectionParameters = paramsBuilder.build()
    }
}
