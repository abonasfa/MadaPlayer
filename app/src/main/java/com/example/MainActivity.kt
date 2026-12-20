package com.example

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.browser.LibraryScreen
import com.example.ui.player.VideoPlayerScreen
import com.example.ui.theme.MadaPlayerTheme
import com.example.viewmodel.LibraryViewModel

class MainActivity : ComponentActivity() {

    private val libraryViewModel: LibraryViewModel by viewModels()
    private var isInPipModeState by mutableStateOf(false)
    private var lastVideoAspectRatio: Rational = Rational(16, 9)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        handleIncomingIntent(intent)

        setContent {
            val uiState by libraryViewModel.uiState.collectAsStateWithLifecycle()

            // Zero-permission SAF folder picker
            val folderPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocumentTree()
            ) { treeUri: Uri? ->
                if (treeUri != null) {
                    libraryViewModel.onFolderAdded(treeUri)
                }
            }

            // Zero-permission Android Photo Picker (multi-video)
            val photoPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 50)
            ) { uris: List<Uri> ->
                if (uris.isNotEmpty()) {
                    libraryViewModel.onVideosPicked(uris, playImmediately = false)
                }
            }

            // Zero-permission single video file opener (supports MKV, AVI, MOV, MP4, WebM)
            val openFileLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                if (uri != null) {
                    libraryViewModel.onVideosPicked(listOf(uri), playImmediately = true)
                }
            }

            MadaPlayerTheme(appLanguage = uiState.settings.language) {
                val activeVideo = uiState.activeVideo
                if (activeVideo != null) {
                    VideoPlayerScreen(
                        video = activeVideo,
                        settings = uiState.settings,
                        isInPipMode = isInPipModeState,
                        hostActivity = this,
                        onBack = { libraryViewModel.closePlayer() },
                        onSaveProgress = { pos, dur, subUri, subName ->
                            libraryViewModel.saveProgress(activeVideo, pos, dur, subUri, subName)
                        },
                        onDecoderModeChange = libraryViewModel::updateDecoderMode,
                        onPlaybackSpeedChange = libraryViewModel::updatePlaybackSpeed,
                        onAspectRatioChange = libraryViewModel::updateAspectRatio,
                        onSubtitleStyleChange = libraryViewModel::updateSubtitleStyle,
                        onEnterPip = { ratio ->
                            lastVideoAspectRatio = ratio
                            enterPipMode(ratio)
                        },
                        onSetFullscreenLandscape = ::setFullscreenLandscape
                    )
                } else {
                    LibraryScreen(
                        uiState = uiState,
                        onAddFolderClick = { folderPickerLauncher.launch(null) },
                        onPickVideosClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        onOpenFileClick = { openFileLauncher.launch(arrayOf("video/*")) },
                        onRefreshClick = libraryViewModel::refreshLibrary,
                        onOpenFolder = libraryViewModel::openFolder,
                        onRemoveFolder = libraryViewModel::onFolderRemoved,
                        onPlayVideo = libraryViewModel::openVideo,
                        onSelectTab = libraryViewModel::selectTab,
                        onSortSelected = libraryViewModel::setSortOrder,
                        onSearchActiveChange = libraryViewModel::setSearchActive,
                        onSearchQueryChange = libraryViewModel::updateSearchQuery,
                        onLanguageSelected = libraryViewModel::updateLanguage
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (libraryViewModel.uiState.value.activeVideo != null && !isInPipModeState) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
            ) {
                runCatching { enterPipMode(lastVideoAspectRatio, silent = true) }
            }
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                libraryViewModel.openIncomingVideoUri(uri)
            }
        }
    }

    private fun enterPipMode(aspectRatio: Rational, silent: Boolean = false) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            val safeRatio = aspectRatio.toFloat().let { r ->
                when {
                    r < 0.42f -> Rational(42, 100)
                    r > 2.38f -> Rational(238, 100)
                    else -> aspectRatio
                }
            }
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(safeRatio)
                .build()
            enterPictureInPictureMode(params)
        } else if (!silent) {
            Toast.makeText(this, getString(R.string.pip_not_supported), Toast.LENGTH_SHORT).show()
        }
    }

    private fun setFullscreenLandscape(enabled: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (enabled) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            controller.show(WindowInsetsCompat.Type.systemBars())
            val lp = window.attributes
            lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            window.attributes = lp
        }
    }
}
