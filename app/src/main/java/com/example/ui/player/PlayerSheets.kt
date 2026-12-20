package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SubtitlesOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FormatUtils
import com.example.model.AspectRatioMode
import com.example.model.AudioTrackInfo
import com.example.model.DecoderMode
import com.example.model.SubtitleColor
import com.example.model.SubtitleStyle
import com.example.model.SubtitleTrackInfo
import com.example.ui.theme.BadgeHwBlue
import com.example.ui.theme.BadgeSwPurple
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceBorder
import com.example.ui.theme.CinemaSurfaceElevated
import com.example.ui.theme.CinemaSurfaceHighlight
import com.example.ui.theme.CinemaTextMuted
import com.example.ui.theme.CinemaTextPrimary
import com.example.ui.theme.CinemaTextSecondary
import com.example.ui.theme.MxBlueAccent
import com.example.ui.theme.MxBlueContainer
import com.example.ui.theme.MxBluePrimary
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioTracksSheet(
    tracks: List<AudioTrackInfo>,
    isAudioDisabled: Boolean,
    onSelectTrack: (AudioTrackInfo?) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CinemaSurface,
        contentColor = CinemaTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            SheetHeader(
                icon = Icons.Rounded.Audiotrack,
                title = stringResource(R.string.player_audio_tracks)
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (tracks.isEmpty()) {
                Text(
                    text = stringResource(R.string.audio_track_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CinemaTextSecondary,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                tracks.forEach { track ->
                    SelectableTrackRow(
                        title = track.label,
                        subtitle = track.details,
                        selected = !isAudioDisabled && track.isSelected,
                        onClick = {
                            onSelectTrack(track)
                            onDismiss()
                        }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            SelectableTrackRow(
                title = stringResource(R.string.audio_track_disable),
                subtitle = "",
                selected = isAudioDisabled,
                leadingIcon = Icons.Rounded.VolumeOff,
                onClick = {
                    onSelectTrack(null)
                    onDismiss()
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubtitlesSheet(
    embeddedTracks: List<SubtitleTrackInfo>,
    externalTracks: List<SubtitleTrackInfo>,
    selectedSubtitleId: String?,
    subtitleStyle: SubtitleStyle,
    onSelectSubtitle: (SubtitleTrackInfo?) -> Unit,
    onOpenExternalSubtitle: () -> Unit,
    onStyleChange: (SubtitleStyle) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CinemaSurface,
        contentColor = CinemaTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState())
        ) {
            SheetHeader(
                icon = Icons.Rounded.Subtitles,
                title = stringResource(R.string.player_subtitles)
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Open external SRT/ASS file button
            Button(
                onClick = onOpenExternalSubtitle,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MxBlueContainer,
                    contentColor = MxBlueAccent
                ),
                border = BorderStroke(1.dp, MxBluePrimary.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_subtitle_file_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.subtitle_load_file))
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.subtitle_encoding_note),
                style = MaterialTheme.typography.bodySmall,
                color = CinemaTextMuted
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Subtitle Off
            SelectableTrackRow(
                title = stringResource(R.string.subtitle_off),
                subtitle = "",
                selected = selectedSubtitleId == null,
                leadingIcon = Icons.Rounded.SubtitlesOff,
                onClick = { onSelectSubtitle(null) }
            )

            if (externalTracks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.subtitle_external),
                    style = MaterialTheme.typography.labelMedium,
                    color = MxBlueAccent,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                externalTracks.forEach { track ->
                    SelectableTrackRow(
                        title = track.label,
                        subtitle = stringResource(R.string.subtitle_external),
                        selected = selectedSubtitleId == track.id,
                        onClick = { onSelectSubtitle(track) }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            if (embeddedTracks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.subtitle_embedded),
                    style = MaterialTheme.typography.labelMedium,
                    color = MxBlueAccent,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                embeddedTracks.forEach { track ->
                    SelectableTrackRow(
                        title = track.label,
                        subtitle = track.language.ifBlank { stringResource(R.string.subtitle_embedded) },
                        selected = selectedSubtitleId == track.id,
                        onClick = { onSelectSubtitle(track) }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = CinemaSurfaceBorder)
            Spacer(modifier = Modifier.height(14.dp))

            // Live Arabic/English subtitle preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF06090F))
                    .border(1.dp, CinemaSurfaceBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (subtitleStyle.forceRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                ) {
                    Text(
                        text = stringResource(R.string.subtitle_preview_text),
                        style = TextStyle(
                            fontFamily = CairoFontFamily,
                            fontSize = subtitleStyle.fontSizeSp.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = subtitleStyle.textColor.colorValue,
                            shadow = if (subtitleStyle.hasShadow) {
                                Shadow(color = Color.Black, offset = Offset(1.5f, 2f), blurRadius = 6f)
                            } else null,
                            textAlign = TextAlign.Center
                        ),
                        modifier = Modifier
                            .then(
                                if (subtitleStyle.hasBackgroundBox) {
                                    Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xAA000000))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                } else Modifier
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Font Size Slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.subtitle_font_size),
                    style = MaterialTheme.typography.titleSmall,
                    color = CinemaTextPrimary
                )
                Text(
                    text = "${subtitleStyle.fontSizeSp.roundToInt()} sp",
                    style = MaterialTheme.typography.labelLarge,
                    color = MxBlueAccent
                )
            }
            Slider(
                value = subtitleStyle.fontSizeSp,
                onValueChange = { onStyleChange(subtitleStyle.copy(fontSizeSp = it)) },
                valueRange = 14f..38f,
                colors = SliderDefaults.colors(
                    thumbColor = MxBluePrimary,
                    activeTrackColor = MxBluePrimary,
                    inactiveTrackColor = CinemaSurfaceHighlight
                ),
                modifier = Modifier.testTag("subtitle_size_slider")
            )

            // Color swatches
            Text(
                text = stringResource(R.string.subtitle_text_color),
                style = MaterialTheme.typography.titleSmall,
                color = CinemaTextPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SubtitleColor.entries.forEach { swatch ->
                    val isSelected = subtitleStyle.textColor == swatch
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onStyleChange(subtitleStyle.copy(textColor = swatch)) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatch.colorValue)
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) MxBluePrimary else CinemaSurfaceBorder,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = swatch.key,
                                    tint = Color.Black,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Shadow, Background Box, RTL toggles
            ToggleRow(
                title = stringResource(R.string.subtitle_shadow),
                checked = subtitleStyle.hasShadow,
                onCheckedChange = { onStyleChange(subtitleStyle.copy(hasShadow = it)) }
            )
            ToggleRow(
                title = stringResource(R.string.subtitle_background),
                checked = subtitleStyle.hasBackgroundBox,
                onCheckedChange = { onStyleChange(subtitleStyle.copy(hasBackgroundBox = it)) }
            )
            ToggleRow(
                title = stringResource(R.string.subtitle_rtl_direction),
                checked = subtitleStyle.forceRtl,
                onCheckedChange = { onStyleChange(subtitleStyle.copy(forceRtl = it)) }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Sync offset stepper
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.subtitle_delay_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = CinemaTextPrimary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            onStyleChange(
                                subtitleStyle.copy(
                                    delayMs = (subtitleStyle.delayMs - 500L).coerceAtLeast(-10_000L)
                                )
                            )
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "-0.5s",
                            tint = CinemaTextPrimary
                        )
                    }
                    Text(
                        text = FormatUtils.formatDelayOffset(subtitleStyle.delayMs),
                        style = MaterialTheme.typography.labelLarge,
                        color = MxBlueAccent,
                        modifier = Modifier.width(56.dp),
                        textAlign = TextAlign.Center
                    )
                    IconButton(
                        onClick = {
                            onStyleChange(
                                subtitleStyle.copy(
                                    delayMs = (subtitleStyle.delayMs + 500L).coerceAtMost(10_000L)
                                )
                            )
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "+0.5s",
                            tint = CinemaTextPrimary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerSettingsSheet(
    playbackSpeed: Float,
    decoderMode: DecoderMode,
    aspectRatioMode: AspectRatioMode,
    onSpeedChange: (Float) -> Unit,
    onDecoderChange: (DecoderMode) -> Unit,
    onAspectRatioChange: (AspectRatioMode) -> Unit,
    onOpenSubtitlesClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val speedPresets = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CinemaSurface,
        contentColor = CinemaTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState())
        ) {
            SheetHeader(
                icon = Icons.Rounded.Speed,
                title = stringResource(R.string.player_settings)
            )
            Spacer(modifier = Modifier.height(14.dp))

            // Playback speed
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.speed_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = CinemaTextPrimary
                )
                Text(
                    text = FormatUtils.formatSpeed(playbackSpeed),
                    style = MaterialTheme.typography.labelLarge,
                    color = MxBlueAccent
                )
            }
            Slider(
                value = playbackSpeed,
                onValueChange = { raw ->
                    val snapped = ((raw * 20f).roundToInt() / 20f).coerceIn(0.5f, 2.0f)
                    onSpeedChange(snapped)
                },
                valueRange = 0.5f..2.0f,
                colors = SliderDefaults.colors(
                    thumbColor = MxBluePrimary,
                    activeTrackColor = MxBluePrimary,
                    inactiveTrackColor = CinemaSurfaceHighlight
                ),
                modifier = Modifier.testTag("speed_slider")
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                speedPresets.forEach { preset ->
                    val selected = kotlin.math.abs(playbackSpeed - preset) < 0.03f
                    Surface(
                        onClick = { onSpeedChange(preset) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MxBluePrimary else CinemaSurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MxBlueAccent else CinemaSurfaceBorder
                        ),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Text(
                                text = FormatUtils.formatSpeed(preset),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) Color.White else CinemaTextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(color = CinemaSurfaceBorder)
            Spacer(modifier = Modifier.height(16.dp))

            // Decoder mode
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Memory,
                    contentDescription = null,
                    tint = MxBlueAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.decoder_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = CinemaTextPrimary
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.decoder_description),
                style = MaterialTheme.typography.bodySmall,
                color = CinemaTextMuted
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DecoderOptionCard(
                    title = stringResource(R.string.decoder_hw_full),
                    badge = "HW",
                    accentColor = BadgeHwBlue,
                    selected = decoderMode == DecoderMode.HW,
                    onClick = { onDecoderChange(DecoderMode.HW) },
                    modifier = Modifier.weight(1f)
                )
                DecoderOptionCard(
                    title = stringResource(R.string.decoder_sw_full),
                    badge = "SW",
                    accentColor = BadgeSwPurple,
                    selected = decoderMode == DecoderMode.SW,
                    onClick = { onDecoderChange(DecoderMode.SW) },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(color = CinemaSurfaceBorder)
            Spacer(modifier = Modifier.height(16.dp))

            // Aspect Ratio
            Text(
                text = "${stringResource(R.string.player_aspect_fit_full)} / ${stringResource(R.string.player_aspect_stretch_full)} / ${stringResource(R.string.player_aspect_crop_full)}",
                style = MaterialTheme.typography.titleSmall,
                color = CinemaTextPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AspectOptionChip(
                    label = stringResource(R.string.player_aspect_fit_full),
                    selected = aspectRatioMode == AspectRatioMode.FIT,
                    onClick = { onAspectRatioChange(AspectRatioMode.FIT) },
                    modifier = Modifier.weight(1f)
                )
                AspectOptionChip(
                    label = stringResource(R.string.player_aspect_stretch_full),
                    selected = aspectRatioMode == AspectRatioMode.STRETCH,
                    onClick = { onAspectRatioChange(AspectRatioMode.STRETCH) },
                    modifier = Modifier.weight(1f)
                )
                AspectOptionChip(
                    label = stringResource(R.string.player_aspect_crop_full),
                    selected = aspectRatioMode == AspectRatioMode.CROP,
                    onClick = { onAspectRatioChange(AspectRatioMode.CROP) },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                onClick = {
                    onDismiss()
                    onOpenSubtitlesClick()
                },
                shape = RoundedCornerShape(12.dp),
                color = CinemaSurfaceElevated,
                border = BorderStroke(1.dp, CinemaSurfaceBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Subtitles,
                            contentDescription = null,
                            tint = MxBlueAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.player_subtitles),
                            style = MaterialTheme.typography.titleSmall,
                            color = CinemaTextPrimary
                        )
                    }
                    Text(
                        text = "${subtitleSummaryLabel(aspectRatioMode = null)}".ifBlank { "SRT / ASS" },
                        style = MaterialTheme.typography.labelMedium,
                        color = CinemaTextMuted
                    )
                }
            }
        }
    }
}

private fun subtitleSummaryLabel(aspectRatioMode: AspectRatioMode?): String =
    if (aspectRatioMode == null) "SRT / ASS" else ""

@Composable
private fun SheetHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MxBluePrimary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = CinemaTextPrimary
        )
    }
}

@Composable
private fun SelectableTrackRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MxBlueContainer else CinemaSurfaceElevated,
        border = BorderStroke(1.dp, if (selected) MxBluePrimary else CinemaSurfaceBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (selected) MxBlueAccent else CinemaTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) Color.White else CinemaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = CinemaTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MxBlueAccent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = CinemaTextPrimary
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MxBluePrimary,
                uncheckedThumbColor = CinemaTextSecondary,
                uncheckedTrackColor = CinemaSurfaceHighlight
            )
        )
    }
}

@Composable
private fun DecoderOptionCard(
    title: String,
    badge: String,
    accentColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accentColor.copy(alpha = 0.2f) else CinemaSurfaceElevated,
        border = BorderStroke(1.5.dp, if (selected) accentColor else CinemaSurfaceBorder),
        modifier = modifier.height(54.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(accentColor)
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Color.White else CinemaTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AspectOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MxBluePrimary else CinemaSurfaceElevated,
        border = BorderStroke(1.dp, if (selected) MxBlueAccent else CinemaSurfaceBorder),
        modifier = modifier.height(48.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) Color.White else CinemaTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}
