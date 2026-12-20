package com.example.ui.player

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.net.Uri
import android.util.Rational
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.FormatUtils
import com.example.data.LocalMediaScanner
import com.example.data.SubtitleParser
import com.example.model.AspectRatioMode
import com.example.model.AudioTrackInfo
import com.example.model.DecoderMode
import com.example.model.ExternalSubtitleCue
import com.example.model.ExternalSubtitleFile
import com.example.model.PlayerSettings
import com.example.model.SubtitleStyle
import com.example.model.SubtitleTrackInfo
import com.example.model.VideoItem
import com.example.ui.theme.BadgeHwBlue
import com.example.ui.theme.BadgeSwPurple
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.MxBlueAccent
import com.example.ui.theme.MxBluePrimary
import com.example.ui.theme.PlayerControlGlass
import com.example.ui.theme.PlayerControlGlassBorder
import com.example.ui.theme.PlayerPillDark
import com.example.ui.theme.PlayerScrimBottom
import com.example.ui.theme.PlayerScrimTop
import com.example.ui.theme.PlayerTrackInactive
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class GestureMode { NONE, BRIGHTNESS, VOLUME, SEEK }

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    video: VideoItem,
    settings: PlayerSettings,
    isInPipMode: Boolean,
    hostActivity: Activity,
    onBack: () -> Unit,
    onSaveProgress: (positionMs: Long, durationMs: Long, subUri: String?, subName: String?) -> Unit,
    onDecoderModeChange: (DecoderMode) -> Unit,
    onPlaybackSpeedChange: (Float) -> Unit,
    onAspectRatioChange: (AspectRatioMode) -> Unit,
    onSubtitleStyleChange: (SubtitleStyle) -> Unit,
    onEnterPip: (aspectRatio: Rational) -> Unit,
    onSetFullscreenLandscape: (enabled: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val audioManager = remember { hostActivity.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    // Playback state
    var decoderMode by remember(video.uriString) { mutableStateOf(settings.decoderMode) }
    var player by remember(video.uriString, decoderMode) {
        mutableStateOf(PlayerEngineFactory.createPlayer(hostActivity, decoderMode))
    }

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var currentPositionMs by remember { mutableLongStateOf(video.resumePositionMs) }
    var durationMs by remember { mutableLongStateOf(video.durationMs) }
    var bufferedPositionMs by remember { mutableLongStateOf(0L) }
    var videoAspectRatio by remember { mutableStateOf(Rational(16, 9)) }

    // Tracks & subtitles
    var audioTracks by remember { mutableStateOf<List<AudioTrackInfo>>(emptyList()) }
    var isAudioDisabled by remember { mutableStateOf(false) }
    var embeddedSubtitles by remember { mutableStateOf<List<SubtitleTrackInfo>>(emptyList()) }
    var externalSubtitleFiles by remember(video.uriString) {
        mutableStateOf(listOfNotNull(video.matchingSubtitle))
    }
    var selectedSubtitleId by remember(video.uriString) {
        mutableStateOf(video.matchingSubtitle?.let { "ext_${it.uriString}" })
    }
    var externalCues by remember(video.uriString) { mutableStateOf<List<ExternalSubtitleCue>>(emptyList()) }
    var embeddedCueText by remember { mutableStateOf("") }

    // UI overlays & lock
    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var lockHintVisible by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var hudBadgeText by remember { mutableStateOf<String?>(null) }
    var interactionTick by remember { mutableIntStateOf(0) }

    // Gesture states
    var gestureMode by remember { mutableStateOf(GestureMode.NONE) }
    var brightnessLevel by remember {
        val current = hostActivity.window.attributes.screenBrightness
        mutableFloatStateOf(if (current in 0.01f..1f) current else 0.55f)
    }
    var volumeLevel by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume)
    }
    var seekPreviewPositionMs by remember { mutableLongStateOf(0L) }
    var seekPreviewDeltaMs by remember { mutableLongStateOf(0L) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var sliderDragFraction by remember { mutableFloatStateOf(0f) }
    var doubleTapFeedback by remember { mutableStateOf<String?>(null) }

    // Pre-fetch localized toast strings
    val msgSwitchedHw = stringResource(R.string.decoder_switched_hw)
    val msgSwitchedSw = stringResource(R.string.decoder_switched_sw)
    val msgAspectFit = stringResource(R.string.player_aspect_fit_full)
    val msgAspectStretch = stringResource(R.string.player_aspect_stretch_full)
    val msgAspectCrop = stringResource(R.string.player_aspect_crop_full)
    val msgPlaybackError = stringResource(R.string.playback_error)
    val msgSubtitleLoadFailed = stringResource(R.string.subtitle_load_failed)

    // External subtitle file picker (zero-permission SAF)
    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val name = LocalMediaScanner.getDisplayName(hostActivity, uri)
                val cues = SubtitleParser.loadFromUri(hostActivity, uri, name)
                if (cues.isEmpty()) {
                    Toast.makeText(hostActivity, msgSubtitleLoadFailed, Toast.LENGTH_SHORT).show()
                } else {
                    val file = ExternalSubtitleFile(uri.toString(), name)
                    externalSubtitleFiles = (listOf(file) + externalSubtitleFiles).distinctBy { it.uriString }
                    externalCues = cues
                    selectedSubtitleId = "ext_${file.uriString}"
                    PlayerEngineFactory.selectEmbeddedSubtitle(player, null)
                    hudBadgeText = name
                }
            }
        }
    }

    // Enter fullscreen landscape mode on launch & restore on exit
    DisposableEffect(Unit) {
        onSetFullscreenLandscape(true)
        hostActivity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            hostActivity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            onSetFullscreenLandscape(false)
        }
    }

    // Load auto-matched external Arabic/English subtitle if present
    LaunchedEffect(video.matchingSubtitle?.uriString) {
        val matched = video.matchingSubtitle ?: return@LaunchedEffect
        val cues = SubtitleParser.loadFromUri(hostActivity, Uri.parse(matched.uriString), matched.name)
        if (cues.isNotEmpty()) {
            externalCues = cues
            selectedSubtitleId = "ext_${matched.uriString}"
        }
    }

    // Configure & release ExoPlayer lifecycle
    DisposableEffect(player) {
        val currentPlayer = player
        playbackError = null
        isBuffering = true

        val resumeAt = currentPositionMs
        currentPlayer.setMediaItem(MediaItem.fromUri(video.uri))
        currentPlayer.playbackParameters = PlaybackParameters(settings.playbackSpeed)
        if (resumeAt > 1_500L) {
            currentPlayer.seekTo(resumeAt)
        }
        currentPlayer.prepare()
        currentPlayer.playWhenReady = true

        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    val dur = currentPlayer.duration
                    if (dur != C.TIME_UNSET && dur > 0L) {
                        durationMs = dur
                    }
                    playbackError = null
                } else if (playbackState == Player.STATE_ENDED) {
                    controlsVisible = true
                    val activeExt = externalSubtitleFiles.firstOrNull { "ext_${it.uriString}" == selectedSubtitleId }
                    onSaveProgress(0L, durationMs, activeExt?.uriString, activeExt?.name)
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing) {
                    val activeExt = externalSubtitleFiles.firstOrNull { "ext_${it.uriString}" == selectedSubtitleId }
                    onSaveProgress(
                        currentPlayer.currentPosition,
                        durationMs,
                        activeExt?.uriString,
                        activeExt?.name
                    )
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val ratio = (videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height
                    val clamped = ratio.coerceIn(0.45f, 2.35f)
                    videoAspectRatio = Rational((clamped * 1000).roundToInt(), 1000)
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                audioTracks = PlayerEngineFactory.extractAudioTracks(tracks)
                embeddedSubtitles = PlayerEngineFactory.extractEmbeddedSubtitleTracks(tracks)
                isAudioDisabled = currentPlayer.trackSelectionParameters.disabledTrackTypes
                    .contains(C.TRACK_TYPE_AUDIO)
                // If an external subtitle is active, keep embedded subtitles disabled
                if (selectedSubtitleId?.startsWith("ext_") == true) {
                    PlayerEngineFactory.selectEmbeddedSubtitle(currentPlayer, null)
                }
            }

            override fun onCues(cueGroup: CueGroup) {
                embeddedCueText = cueGroup.cues
                    .mapNotNull { it.text?.toString()?.trim() }
                    .filter { it.isNotEmpty() }
                    .joinToString("\n")
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playbackError = msgPlaybackError
                controlsVisible = true
            }
        }

        currentPlayer.addListener(listener)

        onDispose {
            val activeExt = externalSubtitleFiles.firstOrNull { "ext_${it.uriString}" == selectedSubtitleId }
            onSaveProgress(
                currentPlayer.currentPosition,
                currentPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: durationMs,
                activeExt?.uriString,
                activeExt?.name
            )
            currentPlayer.removeListener(listener)
            currentPlayer.release()
        }
    }

    // Apply live playback speed updates
    LaunchedEffect(player, settings.playbackSpeed) {
        player.playbackParameters = PlaybackParameters(settings.playbackSpeed)
    }

    // Poll player position smoothly (120ms for crisp subtitle timing & smooth progress bar)
    LaunchedEffect(player) {
        var saveCounter = 0
        while (true) {
            if (!isDraggingSlider && gestureMode != GestureMode.SEEK) {
                currentPositionMs = player.currentPosition.coerceAtLeast(0L)
            }
            bufferedPositionMs = player.bufferedPosition.coerceAtLeast(0L)
            val dur = player.duration
            if (dur != C.TIME_UNSET && dur > 0L) durationMs = dur

            saveCounter++
            if (saveCounter >= 40 && player.isPlaying) { // ~every 5s
                saveCounter = 0
                val activeExt = externalSubtitleFiles.firstOrNull { "ext_${it.uriString}" == selectedSubtitleId }
                onSaveProgress(currentPositionMs, durationMs, activeExt?.uriString, activeExt?.name)
            }
            delay(120L)
        }
    }

    // Auto-hide controls after 4 seconds while playing
    LaunchedEffect(controlsVisible, isPlaying, interactionTick, showAudioSheet, showSubtitleSheet, showSettingsSheet) {
        if (controlsVisible && isPlaying && !showAudioSheet && !showSubtitleSheet && !showSettingsSheet && gestureMode == GestureMode.NONE) {
            delay(4_000L)
            controlsVisible = false
        }
    }

    // Auto-hide lock button hint
    LaunchedEffect(lockHintVisible) {
        if (lockHintVisible) {
            delay(3_000L)
            lockHintVisible = false
        }
    }

    // Auto-hide transient HUD badge (HW/SW, Aspect, Subtitle Loaded)
    LaunchedEffect(hudBadgeText) {
        if (hudBadgeText != null) {
            delay(1_800L)
            hudBadgeText = null
        }
    }

    // Auto-hide double-tap seek indicator
    LaunchedEffect(doubleTapFeedback) {
        if (doubleTapFeedback != null) {
            delay(750L)
            doubleTapFeedback = null
        }
    }

    BackHandler {
        if (isLocked) {
            lockHintVisible = true
        } else {
            onBack()
        }
    }

    // Compute currently active subtitle text (external SRT/ASS or embedded)
    val activeSubtitleText = remember(selectedSubtitleId, externalCues, embeddedCueText, currentPositionMs, settings.subtitleStyle.delayMs) {
        when {
            selectedSubtitleId == null -> ""
            selectedSubtitleId!!.startsWith("ext_") -> {
                SubtitleParser.findActiveText(
                    externalCues,
                    currentPositionMs - settings.subtitleStyle.delayMs
                )
            }
            else -> embeddedCueText
        }
    }

    val switchDecoder: (DecoderMode) -> Unit = { target ->
        if (target != decoderMode) {
            currentPositionMs = player.currentPosition.coerceAtLeast(0L)
            decoderMode = target
            onDecoderModeChange(target)
            hudBadgeText = if (target == DecoderMode.HW) msgSwitchedHw else msgSwitchedSw
            interactionTick++
        }
    }

    val cycleAspectRatio: () -> Unit = {
        val next = settings.aspectRatioMode.next()
        onAspectRatioChange(next)
        hudBadgeText = when (next) {
            AspectRatioMode.FIT -> msgAspectFit
            AspectRatioMode.STRETCH -> msgAspectStretch
            AspectRatioMode.CROP -> msgAspectCrop
        }
        interactionTick++
    }

    val resizeMode = when (settings.aspectRatioMode) {
        AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        AspectRatioMode.STRETCH -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        AspectRatioMode.CROP -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    }

    val externalTrackModels = remember(externalSubtitleFiles, selectedSubtitleId) {
        externalSubtitleFiles.map { file ->
            val id = "ext_${file.uriString}"
            SubtitleTrackInfo(
                id = id,
                label = file.name,
                language = "",
                isExternal = true,
                isSelected = selectedSubtitleId == id,
                externalFile = file
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // 1. Video Surface (Media3 PlayerView with native controller disabled)
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    keepScreenOn = true
                    subtitleView?.visibility = android.view.View.GONE
                    this.player = player
                    this.resizeMode = resizeMode
                }
            },
            update = { view ->
                if (view.player !== player) {
                    view.player = player
                }
                if (view.resizeMode != resizeMode) {
                    view.resizeMode = resizeMode
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Touch Gesture Layer (disabled when PiP or locked!)
        if (!isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isLocked, durationMs, player) {
                        detectTapGestures(
                            onTap = {
                                if (isLocked) {
                                    lockHintVisible = !lockHintVisible
                                } else {
                                    controlsVisible = !controlsVisible
                                    if (controlsVisible) interactionTick++
                                }
                            },
                            onDoubleTap = { offset ->
                                if (isLocked) {
                                    lockHintVisible = true
                                    return@detectTapGestures
                                }
                                if (offset.x < size.width / 2f) {
                                    val target = (player.currentPosition - 10_000L).coerceAtLeast(0L)
                                    player.seekTo(target)
                                    currentPositionMs = target
                                    doubleTapFeedback = "-10s"
                                } else {
                                    val maxPos = if (durationMs > 0L) durationMs else Long.MAX_VALUE
                                    val target = (player.currentPosition + 10_000L).coerceAtMost(maxPos)
                                    player.seekTo(target)
                                    currentPositionMs = target
                                    doubleTapFeedback = "+10s"
                                }
                                interactionTick++
                            }
                        )
                    }
                    .pointerInput(isLocked, durationMs, player) {
                        if (isLocked) return@pointerInput
                        var startX = 0f
                        var totalDragX = 0f
                        var totalDragY = 0f
                        var startBrightness = brightnessLevel
                        var startVolume = volumeLevel
                        var startSeekPos = 0L

                        detectDragGestures(
                            onDragStart = { offset ->
                                startX = offset.x
                                totalDragX = 0f
                                totalDragY = 0f
                                gestureMode = GestureMode.NONE
                                startBrightness = brightnessLevel
                                startVolume = audioManager
                                    .getStreamVolume(AudioManager.STREAM_MUSIC)
                                    .toFloat() / maxVolume
                                startSeekPos = player.currentPosition.coerceAtLeast(0L)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                totalDragX += dragAmount.x
                                totalDragY += dragAmount.y

                                if (gestureMode == GestureMode.NONE) {
                                    val threshold = 18f
                                    if (abs(totalDragX) > threshold || abs(totalDragY) > threshold) {
                                        gestureMode = if (abs(totalDragX) > abs(totalDragY)) {
                                            GestureMode.SEEK
                                        } else if (startX < size.width / 2f) {
                                            GestureMode.BRIGHTNESS
                                        } else {
                                            GestureMode.VOLUME
                                        }
                                    }
                                }

                                when (gestureMode) {
                                    GestureMode.BRIGHTNESS -> {
                                        val delta = -totalDragY / (size.height * 0.72f)
                                        val updated = (startBrightness + delta).coerceIn(0.01f, 1.0f)
                                        brightnessLevel = updated
                                        val lp = hostActivity.window.attributes
                                        lp.screenBrightness = updated
                                        hostActivity.window.attributes = lp
                                    }
                                    GestureMode.VOLUME -> {
                                        val delta = -totalDragY / (size.height * 0.72f)
                                        val updated = (startVolume + delta).coerceIn(0f, 1.0f)
                                        volumeLevel = updated
                                        val targetVol = (updated * maxVolume).roundToInt()
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                    }
                                    GestureMode.SEEK -> {
                                        if (durationMs > 0L) {
                                            val seekRangeMs = (durationMs.coerceAtMost(180_000L)).toFloat()
                                            val deltaMs = ((totalDragX / size.width.toFloat()) * seekRangeMs).toLong()
                                            val target = (startSeekPos + deltaMs).coerceIn(0L, durationMs)
                                            seekPreviewPositionMs = target
                                            seekPreviewDeltaMs = target - startSeekPos
                                        }
                                    }
                                    GestureMode.NONE -> Unit
                                }
                            },
                            onDragEnd = {
                                if (gestureMode == GestureMode.SEEK && durationMs > 0L) {
                                    player.seekTo(seekPreviewPositionMs)
                                    currentPositionMs = seekPreviewPositionMs
                                }
                                gestureMode = GestureMode.NONE
                                interactionTick++
                            },
                            onDragCancel = {
                                gestureMode = GestureMode.NONE
                            }
                        )
                    }
            )
        }

        // 3. Subtitle Overlay (custom styled for crisp Arabic RTL + SRT/ASS + customizable size & shadow)
        if (activeSubtitleText.isNotEmpty() && !isInPipMode) {
            val subStyle = settings.subtitleStyle
            val isSubRtl = subStyle.forceRtl || FormatUtils.containsArabic(activeSubtitleText)
            val bottomOffset = if (controlsVisible && !isLocked) 88.dp else 28.dp

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 36.dp)
                    .padding(bottom = bottomOffset),
                contentAlignment = Alignment.Center
            ) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (isSubRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                ) {
                    Text(
                        text = activeSubtitleText,
                        style = TextStyle(
                            fontFamily = CairoFontFamily,
                            fontSize = subStyle.fontSizeSp.sp,
                            lineHeight = (subStyle.fontSizeSp * 1.35f).sp,
                            fontWeight = FontWeight.SemiBold,
                            color = subStyle.textColor.colorValue,
                            textAlign = TextAlign.Center,
                            shadow = if (subStyle.hasShadow) {
                                Shadow(
                                    color = Color.Black,
                                    offset = Offset(2f, 2f),
                                    blurRadius = 6f
                                )
                            } else null
                        ),
                        modifier = Modifier
                            .then(
                                if (subStyle.hasBackgroundBox) {
                                    Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xB3000000))
                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                } else Modifier
                            )
                            .testTag("subtitle_overlay_text")
                    )
                }
            }
        }

        // 4. Buffering Indicator
        if (isBuffering && playbackError == null && !isInPipMode) {
            CircularProgressIndicator(
                color = MxBluePrimary,
                strokeWidth = 3.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(48.dp)
            )
        }

        // 5. Gesture Feedback Overlays (Brightness / Volume vertical pills + Seek pill)
        if (!isInPipMode) {
            AnimatedVisibility(
                visible = gestureMode == GestureMode.BRIGHTNESS,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 36.dp)
            ) {
                VerticalGestureGauge(
                    icon = if (brightnessLevel < 0.4f) Icons.Rounded.BrightnessLow else Icons.Rounded.BrightnessHigh,
                    value = brightnessLevel,
                    label = "${(brightnessLevel * 100).roundToInt()}%"
                )
            }

            AnimatedVisibility(
                visible = gestureMode == GestureMode.VOLUME,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 36.dp)
            ) {
                VerticalGestureGauge(
                    icon = when {
                        volumeLevel <= 0.01f -> Icons.AutoMirrored.Rounded.VolumeMute
                        volumeLevel < 0.5f -> Icons.AutoMirrored.Rounded.VolumeDown
                        else -> Icons.AutoMirrored.Rounded.VolumeUp
                    },
                    value = volumeLevel,
                    label = "${(volumeLevel * 100).roundToInt()}%"
                )
            }

            AnimatedVisibility(
                visible = gestureMode == GestureMode.SEEK,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PlayerPillDark,
                    border = BorderStroke(1.dp, PlayerControlGlassBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = FormatUtils.formatDuration(seekPreviewPositionMs),
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "[ ${FormatUtils.formatSeekDelta(seekPreviewDeltaMs)} ]",
                            style = MaterialTheme.typography.labelLarge,
                            color = MxBlueAccent
                        )
                    }
                }
            }

            // Double-tap ±10s pill
            AnimatedVisibility(
                visible = doubleTapFeedback != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(
                        if (doubleTapFeedback?.startsWith("-") == true) Alignment.CenterStart else Alignment.CenterEnd
                    )
                    .padding(horizontal = 72.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = PlayerPillDark,
                    border = BorderStroke(1.dp, MxBluePrimary.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = doubleTapFeedback.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                    )
                }
            }

            // Transient HUD badge (decoder switched / aspect ratio / subtitle loaded)
            AnimatedVisibility(
                visible = hudBadgeText != null && gestureMode == GestureMode.NONE,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 68.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PlayerPillDark,
                    border = BorderStroke(1.dp, PlayerControlGlassBorder)
                ) {
                    Text(
                        text = hudBadgeText.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .widthIn(max = 360.dp)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // 6. Locked Screen Floating Unlock Button
        AnimatedVisibility(
            visible = isLocked && lockHintVisible && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(16.dp)
        ) {
            Surface(
                onClick = {
                    isLocked = false
                    lockHintVisible = false
                    controlsVisible = true
                    interactionTick++
                },
                shape = RoundedCornerShape(24.dp),
                color = PlayerPillDark,
                border = BorderStroke(1.dp, MxBluePrimary.copy(alpha = 0.8f)),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("player_unlock_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = stringResource(R.string.player_unlock),
                        tint = MxBlueAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.player_unlock),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }
        }

        // 7. Full MX-Player-Style Translucent Overlay Controls
        AnimatedVisibility(
            visible = controlsVisible && !isLocked && !isInPipMode && playbackError == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            // Keep MX Player bar geometry clean & consistent (Back left, controls right, Lock left, Fit/PiP right)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Top translucent gradient bar
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(PlayerScrimTop, Color.Transparent)
                                )
                            )
                            .windowInsetsPadding(WindowInsets.displayCutout)
                            .padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 22.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("player_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = Color.White
                            )
                        }

                        Text(
                            text = video.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp)
                        )

                        // Audio Track Selector
                        IconButton(
                            onClick = {
                                showAudioSheet = true
                                interactionTick++
                            },
                            modifier = Modifier.testTag("player_audio_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Audiotrack,
                                contentDescription = stringResource(R.string.player_audio_tracks),
                                tint = Color.White
                            )
                        }

                        // Subtitle Selector
                        IconButton(
                            onClick = {
                                showSubtitleSheet = true
                                interactionTick++
                            },
                            modifier = Modifier.testTag("player_subtitle_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Subtitles,
                                contentDescription = stringResource(R.string.player_subtitles),
                                tint = if (selectedSubtitleId != null) MxBlueAccent else Color.White
                            )
                        }

                        // Decoder Switcher ("HW" / "SW")
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    switchDecoder(
                                        if (decoderMode == DecoderMode.HW) DecoderMode.SW else DecoderMode.HW
                                    )
                                }
                                .testTag("player_decoder_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (decoderMode == DecoderMode.HW) {
                                    BadgeHwBlue.copy(alpha = 0.25f)
                                } else {
                                    BadgeSwPurple.copy(alpha = 0.3f)
                                },
                                border = BorderStroke(
                                    1.2.dp,
                                    if (decoderMode == DecoderMode.HW) BadgeHwBlue else BadgeSwPurple
                                )
                            ) {
                                Text(
                                    text = if (decoderMode == DecoderMode.HW) "HW" else "SW",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }

                        // 3-Dot Settings Menu
                        IconButton(
                            onClick = {
                                showSettingsSheet = true
                                interactionTick++
                            },
                            modifier = Modifier.testTag("player_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.player_settings),
                                tint = Color.White
                            )
                        }
                    }

                    // Center Controls: Rewind 10s, Play/Pause, Forward 10s
                    if (!isBuffering) {
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(42.dp)
                        ) {
                            Surface(
                                onClick = {
                                    val target = (player.currentPosition - 10_000L).coerceAtLeast(0L)
                                    player.seekTo(target)
                                    currentPositionMs = target
                                    doubleTapFeedback = "-10s"
                                    interactionTick++
                                },
                                shape = CircleShape,
                                color = PlayerControlGlass,
                                border = BorderStroke(1.dp, PlayerControlGlassBorder),
                                modifier = Modifier
                                    .size(56.dp)
                                    .testTag("player_rewind_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Replay10,
                                        contentDescription = stringResource(R.string.player_rewind_10),
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    if (player.playbackState == Player.STATE_ENDED) {
                                        player.seekTo(0L)
                                        player.play()
                                    } else if (player.isPlaying) {
                                        player.pause()
                                    } else {
                                        player.play()
                                    }
                                    interactionTick++
                                },
                                shape = CircleShape,
                                color = MxBluePrimary.copy(alpha = 0.88f),
                                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .size(72.dp)
                                    .testTag("player_play_pause_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(
                                            if (isPlaying) R.string.player_pause else R.string.player_play
                                        ),
                                        tint = Color.White,
                                        modifier = Modifier.size(40.dp)
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    val maxPos = if (durationMs > 0L) durationMs else Long.MAX_VALUE
                                    val target = (player.currentPosition + 10_000L).coerceAtMost(maxPos)
                                    player.seekTo(target)
                                    currentPositionMs = target
                                    doubleTapFeedback = "+10s"
                                    interactionTick++
                                },
                                shape = CircleShape,
                                color = PlayerControlGlass,
                                border = BorderStroke(1.dp, PlayerControlGlassBorder),
                                modifier = Modifier
                                    .size(56.dp)
                                    .testTag("player_forward_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Forward10,
                                        contentDescription = stringResource(R.string.player_forward_10),
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Translucent Bar: Lock | Current Time | Blue Seekbar | Total Duration | Fit Toggle | PiP
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, PlayerScrimBottom)
                                )
                            )
                            .windowInsetsPadding(WindowInsets.displayCutout)
                            .padding(start = 6.dp, end = 6.dp, top = 20.dp, bottom = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Lock Screen Button
                            IconButton(
                                onClick = {
                                    isLocked = true
                                    controlsVisible = false
                                    lockHintVisible = true
                                },
                                modifier = Modifier.testTag("player_lock_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LockOpen,
                                    contentDescription = stringResource(R.string.player_lock),
                                    tint = Color.White
                                )
                            }

                            // Current Timestamp
                            val displayPos = if (isDraggingSlider && durationMs > 0L) {
                                (sliderDragFraction * durationMs).toLong()
                            } else {
                                currentPositionMs
                            }
                            Text(
                                text = FormatUtils.formatDuration(displayPos),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )

                            // Sleek MX Blue Seekbar
                            val sliderValue = if (isDraggingSlider) {
                                sliderDragFraction
                            } else if (durationMs > 0L) {
                                (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                val bufferedFraction = if (durationMs > 0L) {
                                    (bufferedPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                // Subtle buffered track line
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp)
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(PlayerTrackInactive)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(bufferedFraction)
                                            .clip(CircleShape)
                                            .background(com.example.ui.theme.PlayerTrackBuffered)
                                    )
                                }

                                Slider(
                                    value = sliderValue,
                                    onValueChange = { fraction ->
                                        isDraggingSlider = true
                                        sliderDragFraction = fraction
                                        interactionTick++
                                    },
                                    onValueChangeFinished = {
                                        if (durationMs > 0L) {
                                            val target = (sliderDragFraction * durationMs).toLong()
                                            player.seekTo(target)
                                            currentPositionMs = target
                                        }
                                        isDraggingSlider = false
                                        interactionTick++
                                    },
                                    colors = SliderDefaults.colors(
                                        thumbColor = MxBluePrimary,
                                        activeTrackColor = MxBluePrimary,
                                        inactiveTrackColor = Color.Transparent
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("player_seekbar")
                                )
                            }

                            // Total Duration
                            Text(
                                text = FormatUtils.formatDuration(durationMs),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )

                            // Aspect Ratio / Screen Fit Toggle (Fit / Stretch / Crop)
                            IconButton(
                                onClick = cycleAspectRatio,
                                modifier = Modifier.testTag("player_aspect_button")
                            ) {
                                val aspectIcon = when (settings.aspectRatioMode) {
                                    AspectRatioMode.FIT -> Icons.Rounded.FitScreen
                                    AspectRatioMode.STRETCH -> Icons.Rounded.AspectRatio
                                    AspectRatioMode.CROP -> Icons.Rounded.Crop
                                }
                                Icon(
                                    imageVector = aspectIcon,
                                    contentDescription = stringResource(R.string.player_aspect_fit_full),
                                    tint = Color.White
                                )
                            }

                            // Picture-in-Picture (PiP) Button
                            IconButton(
                                onClick = {
                                    onEnterPip(videoAspectRatio)
                                },
                                modifier = Modifier.testTag("player_pip_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureInPictureAlt,
                                    contentDescription = stringResource(R.string.player_pip),
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // 8. Playback Error Overlay
        if (playbackError != null && !isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xCC0A0F17)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = PlayerPillDark,
                    border = BorderStroke(1.dp, ErrorCoral.copy(alpha = 0.6f)),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 380.dp)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = ErrorCoral,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = playbackError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    playbackError = null
                                    switchDecoder(DecoderMode.SW)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BadgeSwPurple)
                            ) {
                                Text("SW")
                            }
                            Button(
                                onClick = {
                                    playbackError = null
                                    player.prepare()
                                    player.play()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MxBluePrimary)
                            ) {
                                Text(stringResource(R.string.retry))
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal Sheets
    if (showAudioSheet) {
        AudioTracksSheet(
            tracks = audioTracks,
            isAudioDisabled = isAudioDisabled,
            onSelectTrack = { track ->
                PlayerEngineFactory.selectAudioTrack(player, track)
                isAudioDisabled = track == null
            },
            onDismiss = { showAudioSheet = false }
        )
    }

    if (showSubtitleSheet) {
        SubtitlesSheet(
            embeddedTracks = embeddedSubtitles,
            externalTracks = externalTrackModels,
            selectedSubtitleId = selectedSubtitleId,
            subtitleStyle = settings.subtitleStyle,
            onSelectSubtitle = { track ->
                if (track == null) {
                    selectedSubtitleId = null
                    externalCues = emptyList()
                    PlayerEngineFactory.selectEmbeddedSubtitle(player, null)
                } else if (track.isExternal && track.externalFile != null) {
                    scope.launch {
                        val cues = SubtitleParser.loadFromUri(
                            hostActivity,
                            Uri.parse(track.externalFile.uriString),
                            track.externalFile.name
                        )
                        externalCues = cues
                        selectedSubtitleId = track.id
                        PlayerEngineFactory.selectEmbeddedSubtitle(player, null)
                    }
                } else {
                    selectedSubtitleId = track.id
                    externalCues = emptyList()
                    PlayerEngineFactory.selectEmbeddedSubtitle(player, track)
                }
            },
            onOpenExternalSubtitle = {
                subtitlePicker.launch(arrayOf("*/*"))
            },
            onStyleChange = onSubtitleStyleChange,
            onDismiss = { showSubtitleSheet = false }
        )
    }

    if (showSettingsSheet) {
        PlayerSettingsSheet(
            playbackSpeed = settings.playbackSpeed,
            decoderMode = decoderMode,
            aspectRatioMode = settings.aspectRatioMode,
            onSpeedChange = { speed ->
                onPlaybackSpeedChange(speed)
                player.playbackParameters = PlaybackParameters(speed)
            },
            onDecoderChange = { mode ->
                showSettingsSheet = false
                switchDecoder(mode)
            },
            onAspectRatioChange = onAspectRatioChange,
            onOpenSubtitlesClick = { showSubtitleSheet = true },
            onDismiss = { showSettingsSheet = false }
        )
    }
}

@Composable
private fun VerticalGestureGauge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: Float,
    label: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = PlayerPillDark,
        border = BorderStroke(1.dp, PlayerControlGlassBorder)
    ) {
        Column(
            modifier = Modifier
                .width(54.dp)
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MxBlueAccent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(104.dp)
                    .clip(CircleShape)
                    .background(PlayerTrackInactive),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(value.coerceIn(0f, 1f))
                        .clip(CircleShape)
                        .background(MxBluePrimary)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
