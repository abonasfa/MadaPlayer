package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.LocalMediaScanner
import com.example.data.PreferencesRepository
import com.example.model.AppLanguage
import com.example.model.AspectRatioMode
import com.example.model.BrowserTab
import com.example.model.DecoderMode
import com.example.model.PlayerSettings
import com.example.model.RecentVideoEntry
import com.example.model.SortOrder
import com.example.model.SubtitleStyle
import com.example.model.VideoFolder
import com.example.model.VideoItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryUiState(
    val folders: List<VideoFolder> = emptyList(),
    val recentVideos: List<RecentVideoEntry> = emptyList(),
    val selectedFolderUri: String? = null,
    val activeTab: BrowserTab = BrowserTab.FOLDERS,
    val sortOrder: SortOrder = SortOrder.NAME,
    val sortAscending: Boolean = true,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val isScanning: Boolean = false,
    val activeVideo: VideoItem? = null,
    val settings: PlayerSettings = PlayerSettings()
) {
    val selectedFolder: VideoFolder?
        get() = folders.firstOrNull { it.uriString == selectedFolderUri }

    val allVideos: List<VideoItem>
        get() = folders.flatMap { it.videos }.distinctBy { it.uriString }
}

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PreferencesRepository(application.applicationContext)
    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private var latestFolderUris: List<String> = emptyList()
    private var latestPickedUris: List<String> = emptyList()
    private var latestRecentMap: Map<String, RecentVideoEntry> = emptyMap()

    init {
        viewModelScope.launch {
            repository.playerSettings.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }

        viewModelScope.launch {
            combine(
                repository.savedFolderUris,
                repository.pickedVideoUris,
                repository.recentVideos
            ) { folderUris, pickedUris, recentList ->
                Triple(folderUris, pickedUris, recentList)
            }.collect { (folderUris, pickedUris, recentList) ->
                val needsRescan = folderUris != latestFolderUris || pickedUris != latestPickedUris
                latestFolderUris = folderUris
                latestPickedUris = pickedUris
                latestRecentMap = recentList.associateBy { it.uriString }
                _uiState.update { state ->
                    state.copy(
                        recentVideos = recentList,
                        folders = if (!needsRescan) mergeRecentProgress(state.folders, latestRecentMap) else state.folders
                    )
                }
                if (needsRescan) {
                    refreshLibrary()
                }
            }
        }
    }

    fun refreshLibrary() {
        val ctx = getApplication<Application>().applicationContext
        val folderUris = latestFolderUris
        val pickedUris = latestPickedUris
        val recentMap = latestRecentMap

        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true) }
            val scannedFolders = mutableListOf<VideoFolder>()

            for (uri in folderUris) {
                scannedFolders.add(LocalMediaScanner.scanFolder(ctx, uri, recentMap))
            }

            if (pickedUris.isNotEmpty()) {
                val pickedTitle = ctx.getString(R.string.picked_videos_folder)
                LocalMediaScanner.resolvePickedVideos(ctx, pickedUris, pickedTitle, recentMap)?.let {
                    scannedFolders.add(0, it)
                }
            }

            _uiState.update { state ->
                val stillExists = state.selectedFolderUri == null ||
                    scannedFolders.any { it.uriString == state.selectedFolderUri }
                state.copy(
                    folders = scannedFolders,
                    selectedFolderUri = if (stillExists) state.selectedFolderUri else null,
                    isScanning = false
                )
            }
        }
    }

    fun onFolderAdded(treeUri: Uri) {
        val ctx = getApplication<Application>().applicationContext
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            ctx.contentResolver.takePersistableUriPermission(treeUri, flags)
        }
        viewModelScope.launch {
            repository.addSavedFolder(treeUri.toString())
        }
    }

    fun onFolderRemoved(folderUriString: String) {
        val ctx = getApplication<Application>().applicationContext
        viewModelScope.launch {
            if (folderUriString == LocalMediaScanner.PICKED_BUCKET_ID) {
                latestPickedUris.forEach { uriStr ->
                    runCatching {
                        ctx.contentResolver.releasePersistableUriPermission(
                            Uri.parse(uriStr),
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                    repository.removePickedVideo(uriStr)
                }
            } else {
                runCatching {
                    ctx.contentResolver.releasePersistableUriPermission(
                        Uri.parse(folderUriString),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                repository.removeSavedFolder(folderUriString)
            }
            _uiState.update { state ->
                if (state.selectedFolderUri == folderUriString) {
                    state.copy(selectedFolderUri = null)
                } else {
                    state
                }
            }
        }
    }

    fun onVideosPicked(uris: List<Uri>, playImmediately: Boolean = false) {
        if (uris.isEmpty()) return
        val ctx = getApplication<Application>().applicationContext
        val uriStrings = mutableListOf<String>()
        for (uri in uris) {
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            uriStrings.add(uri.toString())
        }
        viewModelScope.launch {
            repository.addPickedVideos(uriStrings)
            if (playImmediately) {
                val first = LocalMediaScanner.resolveSingleUri(
                    context = ctx,
                    uri = uris.first(),
                    folderName = ctx.getString(R.string.picked_videos_folder),
                    recent = latestRecentMap[uris.first().toString()]
                )
                if (first != null) {
                    openVideo(first)
                }
            }
        }
    }

    fun openIncomingVideoUri(uri: Uri) {
        val ctx = getApplication<Application>().applicationContext
        runCatching {
            ctx.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        viewModelScope.launch {
            val item = LocalMediaScanner.resolveSingleUri(
                context = ctx,
                uri = uri,
                folderName = "",
                recent = latestRecentMap[uri.toString()]
            )
            if (item != null) {
                openVideo(item)
            }
        }
    }

    fun openFolder(folderUriString: String?) {
        _uiState.update { it.copy(selectedFolderUri = folderUriString) }
    }

    fun selectTab(tab: BrowserTab) {
        _uiState.update { it.copy(activeTab = tab, selectedFolderUri = null) }
    }

    fun setSortOrder(order: SortOrder) {
        _uiState.update { state ->
            val ascending = if (state.sortOrder == order) !state.sortAscending else (order == SortOrder.NAME)
            state.copy(sortOrder = order, sortAscending = ascending)
        }
    }

    fun setSearchActive(active: Boolean) {
        _uiState.update {
            it.copy(
                isSearchActive = active,
                searchQuery = if (active) it.searchQuery else ""
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun openVideo(video: VideoItem) {
        _uiState.update { it.copy(activeVideo = video) }
    }

    fun closePlayer() {
        _uiState.update { it.copy(activeVideo = null) }
    }

    fun saveProgress(
        video: VideoItem,
        positionMs: Long,
        durationMs: Long,
        subtitleUriString: String?,
        subtitleName: String?
    ) {
        viewModelScope.launch {
            val effectiveDuration = if (durationMs > 0L) durationMs else video.durationMs
            val clampedPos = if (effectiveDuration > 0L) {
                if (positionMs >= effectiveDuration - 3_000L) 0L else positionMs.coerceAtLeast(0L)
            } else {
                positionMs.coerceAtLeast(0L)
            }
            repository.saveVideoProgress(
                RecentVideoEntry(
                    uriString = video.uriString,
                    title = video.title,
                    folderName = video.folderName,
                    folderUriString = video.folderUriString,
                    durationMs = effectiveDuration,
                    sizeBytes = video.sizeBytes,
                    resumePositionMs = clampedPos,
                    lastPlayedMs = System.currentTimeMillis(),
                    subtitleUriString = subtitleUriString ?: video.matchingSubtitle?.uriString,
                    subtitleName = subtitleName ?: video.matchingSubtitle?.name
                )
            )
        }
    }

    fun updateDecoderMode(mode: DecoderMode) {
        viewModelScope.launch { repository.updateDecoderMode(mode) }
    }

    fun updatePlaybackSpeed(speed: Float) {
        viewModelScope.launch { repository.updatePlaybackSpeed(speed) }
    }

    fun updateAspectRatio(mode: AspectRatioMode) {
        viewModelScope.launch { repository.updateAspectRatio(mode) }
    }

    fun updateSubtitleStyle(style: SubtitleStyle) {
        viewModelScope.launch { repository.updateSubtitleStyle(style) }
    }

    fun updateLanguage(language: AppLanguage) {
        viewModelScope.launch { repository.updateLanguage(language) }
    }

    private fun mergeRecentProgress(
        folders: List<VideoFolder>,
        recentMap: Map<String, RecentVideoEntry>
    ): List<VideoFolder> {
        return folders.map { folder ->
            folder.copy(
                videos = folder.videos.map { video ->
                    val recent = recentMap[video.uriString]
                    if (recent != null) {
                        video.copy(
                            resumePositionMs = recent.resumePositionMs,
                            lastPlayedMs = recent.lastPlayedMs,
                            durationMs = if (video.durationMs > 0L) video.durationMs else recent.durationMs
                        )
                    } else video
                }
            )
        }
    }
}
