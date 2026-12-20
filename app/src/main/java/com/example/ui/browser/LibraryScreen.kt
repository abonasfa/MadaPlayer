package com.example.ui.browser

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FormatUtils
import com.example.model.AppLanguage
import com.example.model.BrowserTab
import com.example.model.SortOrder
import com.example.model.VideoFolder
import com.example.model.VideoItem
import com.example.ui.theme.BadgeNewGreen
import com.example.ui.theme.BadgeSubAmber
import com.example.ui.theme.CinemaBackground
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceBorder
import com.example.ui.theme.CinemaSurfaceElevated
import com.example.ui.theme.CinemaSurfaceHighlight
import com.example.ui.theme.CinemaTextMuted
import com.example.ui.theme.CinemaTextPrimary
import com.example.ui.theme.CinemaTextSecondary
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.MxBlueAccent
import com.example.ui.theme.MxBlueContainer
import com.example.ui.theme.MxBluePrimary
import com.example.viewmodel.LibraryUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    onAddFolderClick: () -> Unit,
    onPickVideosClick: () -> Unit,
    onOpenFileClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onOpenFolder: (String?) -> Unit,
    onRemoveFolder: (String) -> Unit,
    onPlayVideo: (VideoItem) -> Unit,
    onSelectTab: (BrowserTab) -> Unit,
    onSortSelected: (SortOrder) -> Unit,
    onSearchActiveChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit
) {
    val activeFolder = uiState.selectedFolder
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var langMenuExpanded by remember { mutableStateOf(false) }
    var fabMenuExpanded by remember { mutableStateOf(false) }

    BackHandler(enabled = uiState.isSearchActive || activeFolder != null) {
        when {
            uiState.isSearchActive -> onSearchActiveChange(false)
            activeFolder != null -> onOpenFolder(null)
        }
    }

    val query = uiState.searchQuery.trim().lowercase()

    val filteredFolders = remember(uiState.folders, query, uiState.sortOrder, uiState.sortAscending) {
        val base = if (query.isEmpty()) uiState.folders else uiState.folders.filter {
            it.name.lowercase().contains(query)
        }
        val sorted = when (uiState.sortOrder) {
            SortOrder.NAME -> base.sortedBy { it.name.lowercase() }
            SortOrder.SIZE -> base.sortedBy { it.totalSizeBytes }
            SortOrder.DATE -> base.sortedBy { it.videos.maxOfOrNull { v -> v.lastModifiedMs } ?: 0L }
            SortOrder.DURATION -> base.sortedBy { it.videos.sumOf { v -> v.durationMs } }
        }
        if (uiState.sortAscending) sorted else sorted.reversed()
    }

    val displayedVideos = remember(
        activeFolder,
        uiState.activeTab,
        uiState.folders,
        uiState.recentVideos,
        query,
        uiState.sortOrder,
        uiState.sortAscending
    ) {
        val source = when {
            activeFolder != null -> activeFolder.videos
            uiState.activeTab == BrowserTab.RECENT -> uiState.recentVideos.map { it.toVideoItem() }
            else -> uiState.allVideos
        }
        val filtered = if (query.isEmpty()) source else source.filter {
            it.title.lowercase().contains(query) || it.folderName.lowercase().contains(query)
        }
        if (activeFolder == null && uiState.activeTab == BrowserTab.RECENT && query.isEmpty()) {
            filtered
        } else {
            val sorted = when (uiState.sortOrder) {
                SortOrder.NAME -> filtered.sortedBy { it.title.lowercase() }
                SortOrder.DATE -> filtered.sortedBy { it.lastModifiedMs }
                SortOrder.SIZE -> filtered.sortedBy { it.sizeBytes }
                SortOrder.DURATION -> filtered.sortedBy { it.durationMs }
            }
            if (uiState.sortAscending) sorted else sorted.reversed()
        }
    }

    val showEmptyLibrary = activeFolder == null &&
        uiState.folders.isEmpty() &&
        uiState.recentVideos.isEmpty() &&
        !uiState.isScanning

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaBackground),
        containerColor = CinemaBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column(
                modifier = Modifier.background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF0E1B2E), CinemaBackground)
                    )
                )
            ) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = CinemaTextPrimary,
                        actionIconContentColor = CinemaTextPrimary,
                        navigationIconContentColor = CinemaTextPrimary
                    ),
                    navigationIcon = {
                        if (activeFolder != null) {
                            IconButton(
                                onClick = { onOpenFolder(null) },
                                modifier = Modifier.testTag("browser_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.action_back)
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .padding(start = 12.dp, end = 4.dp)
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(MxBluePrimary, MxBlueAccent)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = activeFolder?.name ?: stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (activeFolder != null) {
                                Text(
                                    text = formatVideoCount(activeFolder.videoCount),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CinemaTextSecondary
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { onSearchActiveChange(!uiState.isSearchActive) },
                            modifier = Modifier.testTag("browser_search_button")
                        ) {
                            Icon(
                                imageVector = if (uiState.isSearchActive) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.action_search)
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { sortMenuExpanded = true },
                                modifier = Modifier.testTag("browser_sort_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = stringResource(R.string.action_sort)
                                )
                            }
                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false },
                                containerColor = CinemaSurfaceElevated
                            ) {
                                SortOptionItem(SortOrder.NAME, uiState.sortOrder, stringResource(R.string.sort_name)) {
                                    sortMenuExpanded = false
                                    onSortSelected(SortOrder.NAME)
                                }
                                SortOptionItem(SortOrder.DATE, uiState.sortOrder, stringResource(R.string.sort_date)) {
                                    sortMenuExpanded = false
                                    onSortSelected(SortOrder.DATE)
                                }
                                SortOptionItem(SortOrder.SIZE, uiState.sortOrder, stringResource(R.string.sort_size)) {
                                    sortMenuExpanded = false
                                    onSortSelected(SortOrder.SIZE)
                                }
                                SortOptionItem(SortOrder.DURATION, uiState.sortOrder, stringResource(R.string.sort_duration)) {
                                    sortMenuExpanded = false
                                    onSortSelected(SortOrder.DURATION)
                                }
                            }
                        }

                        Box {
                            IconButton(
                                onClick = { langMenuExpanded = true },
                                modifier = Modifier.testTag("browser_language_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = stringResource(R.string.action_language)
                                )
                            }
                            DropdownMenu(
                                expanded = langMenuExpanded,
                                onDismissRequest = { langMenuExpanded = false },
                                containerColor = CinemaSurfaceElevated
                            ) {
                                LanguageOptionItem(AppLanguage.SYSTEM, uiState.settings.language, stringResource(R.string.lang_system)) {
                                    langMenuExpanded = false
                                    onLanguageSelected(AppLanguage.SYSTEM)
                                }
                                LanguageOptionItem(AppLanguage.ENGLISH, uiState.settings.language, stringResource(R.string.lang_english)) {
                                    langMenuExpanded = false
                                    onLanguageSelected(AppLanguage.ENGLISH)
                                }
                                LanguageOptionItem(AppLanguage.ARABIC, uiState.settings.language, stringResource(R.string.lang_arabic)) {
                                    langMenuExpanded = false
                                    onLanguageSelected(AppLanguage.ARABIC)
                                }
                            }
                        }

                        if (uiState.folders.isNotEmpty()) {
                            IconButton(
                                onClick = onRefreshClick,
                                modifier = Modifier.testTag("browser_refresh_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.action_refresh)
                                )
                            }
                        }
                    }
                )

                AnimatedVisibility(visible = uiState.isSearchActive) {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.search_placeholder),
                                color = CinemaTextMuted
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MxBlueAccent
                            )
                        },
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.action_clear_search)
                                    )
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MxBluePrimary,
                            unfocusedBorderColor = CinemaSurfaceBorder,
                            focusedContainerColor = CinemaSurface,
                            unfocusedContainerColor = CinemaSurface,
                            focusedTextColor = CinemaTextPrimary,
                            unfocusedTextColor = CinemaTextPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .testTag("browser_search_input")
                    )
                }

                if (activeFolder == null && !showEmptyLibrary) {
                    BrowserTabStrip(
                        activeTab = uiState.activeTab,
                        onSelectTab = onSelectTab
                    )
                }

                AnimatedVisibility(visible = uiState.isScanning) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = MxBluePrimary,
                        trackColor = CinemaSurfaceElevated
                    )
                }
            }
        },
        floatingActionButton = {
            if (!showEmptyLibrary) {
                Box(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                    ExtendedFloatingActionButton(
                        onClick = { fabMenuExpanded = true },
                        containerColor = MxBluePrimary,
                        contentColor = Color.White,
                        shape = RoundedCornerShape(16.dp),
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null
                            )
                        },
                        text = {
                            Text(
                                text = stringResource(R.string.action_add_folder),
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        modifier = Modifier.testTag("browser_add_fab")
                    )
                    DropdownMenu(
                        expanded = fabMenuExpanded,
                        onDismissRequest = { fabMenuExpanded = false },
                        containerColor = CinemaSurfaceElevated
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_add_folder)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.CreateNewFolder,
                                    contentDescription = null,
                                    tint = MxBlueAccent
                                )
                            },
                            onClick = {
                                fabMenuExpanded = false
                                onAddFolderClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_pick_videos)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.VideoLibrary,
                                    contentDescription = null,
                                    tint = MxBlueAccent
                                )
                            },
                            onClick = {
                                fabMenuExpanded = false
                                onPickVideosClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_open_file)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.VideoFile,
                                    contentDescription = null,
                                    tint = MxBlueAccent
                                )
                            },
                            onClick = {
                                fabMenuExpanded = false
                                onOpenFileClick()
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isExpanded = maxWidth >= 600.dp
            val columns = if (isExpanded) 2 else 1

            when {
                showEmptyLibrary -> {
                    EmptyLibraryView(
                        onAddFolderClick = onAddFolderClick,
                        onPickVideosClick = onPickVideosClick,
                        onOpenFileClick = onOpenFileClick
                    )
                }

                activeFolder == null && uiState.activeTab == BrowserTab.FOLDERS -> {
                    if (filteredFolders.isEmpty()) {
                        EmptyListNotice(
                            icon = Icons.Rounded.Folder,
                            message = stringResource(
                                if (query.isNotEmpty()) R.string.no_search_results else R.string.empty_library_title
                            )
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("folders_grid")
                        ) {
                            items(filteredFolders, key = { it.uriString }) { folder ->
                                FolderCard(
                                    folder = folder,
                                    onClick = { onOpenFolder(folder.uriString) },
                                    onRemoveClick = { onRemoveFolder(folder.uriString) }
                                )
                            }
                        }
                    }
                }

                else -> {
                    if (displayedVideos.isEmpty()) {
                        val messageRes = when {
                            query.isNotEmpty() -> R.string.no_search_results
                            activeFolder == null && uiState.activeTab == BrowserTab.RECENT -> R.string.no_recent_videos
                            else -> R.string.no_videos_in_folder
                        }
                        EmptyListNotice(
                            icon = Icons.Rounded.Movie,
                            message = stringResource(messageRes)
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("videos_grid")
                        ) {
                            items(displayedVideos, key = { it.uriString }) { video ->
                                VideoCard(
                                    video = video,
                                    showFolderName = activeFolder == null,
                                    onClick = { onPlayVideo(video) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowserTabStrip(
    activeTab: BrowserTab,
    onSelectTab: (BrowserTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TabPill(
            label = stringResource(R.string.tab_folders),
            icon = Icons.Rounded.Folder,
            selected = activeTab == BrowserTab.FOLDERS,
            testTag = "tab_folders",
            onClick = { onSelectTab(BrowserTab.FOLDERS) },
            modifier = Modifier.weight(1f)
        )
        TabPill(
            label = stringResource(R.string.tab_all_videos),
            icon = Icons.Rounded.VideoLibrary,
            selected = activeTab == BrowserTab.ALL_VIDEOS,
            testTag = "tab_all_videos",
            onClick = { onSelectTab(BrowserTab.ALL_VIDEOS) },
            modifier = Modifier.weight(1f)
        )
        TabPill(
            label = stringResource(R.string.tab_recent),
            icon = Icons.Rounded.History,
            selected = activeTab == BrowserTab.RECENT,
            testTag = "tab_recent",
            onClick = { onSelectTab(BrowserTab.RECENT) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TabPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MxBlueContainer else CinemaSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MxBluePrimary.copy(alpha = 0.7f) else CinemaSurfaceBorder
        ),
        modifier = modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MxBlueAccent else CinemaTextSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Color.White else CinemaTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FolderCard(
    folder: VideoFolder,
    onClick: () -> Unit,
    onRemoveClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CinemaSurface,
        border = BorderStroke(1.dp, CinemaSurfaceBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("folder_card_${folder.name}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Folder preview with MX-style layered stack look
            Box(
                modifier = Modifier
                    .width(76.dp)
                    .height(58.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .fillMaxWidth(0.9f)
                        .fillMaxHeight(0.88f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(CinemaSurfaceHighlight)
                )
                if (folder.previewVideoUri != null && !folder.permissionLost) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth(0.92f)
                            .fillMaxHeight(0.88f)
                            .clip(RoundedCornerShape(10.dp))
                    ) {
                        VideoThumbnail(
                            uriString = folder.previewVideoUri!!,
                            contentDescription = folder.name,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0x55000000))
                        )
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = MxBlueAccent,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(5.dp)
                                .size(18.dp)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth(0.92f)
                            .fillMaxHeight(0.88f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        if (folder.permissionLost) Color(0xFF3A1E24) else MxBlueContainer,
                                        CinemaSurfaceElevated
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (folder.permissionLost) Icons.Rounded.FolderOff else Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = if (folder.permissionLost) ErrorCoral else MxBluePrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = CinemaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (folder.permissionLost) {
                    Text(
                        text = stringResource(R.string.folder_permission_lost),
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorCoral,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = formatVideoCount(folder.videoCount),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MxBlueAccent
                        )
                        val sizeText = FormatUtils.formatFileSize(folder.totalSizeBytes)
                        if (sizeText.isNotEmpty()) {
                            Text(
                                text = "•  $sizeText",
                                style = MaterialTheme.typography.bodySmall,
                                color = CinemaTextSecondary
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = onRemoveClick,
                modifier = Modifier.testTag("remove_folder_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.action_remove_folder),
                    tint = CinemaTextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun VideoCard(
    video: VideoItem,
    showFolderName: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CinemaSurface,
        border = BorderStroke(1.dp, CinemaSurfaceBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("video_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(124.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
            ) {
                VideoThumbnail(
                    uriString = video.uriString,
                    contentDescription = video.title,
                    modifier = Modifier.fillMaxSize()
                )

                // Duration pill
                if (video.durationMs > 0L) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(5.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xCC06090F))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = FormatUtils.formatDuration(video.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Subtle center play indicator
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(0x88000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Resume watch progress bar
                if (video.isWatchedProgress) {
                    val progress = (video.resumePositionMs.toFloat() / video.durationMs.toFloat())
                        .coerceIn(0.02f, 1f)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Color(0x66FFFFFF))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progress)
                                .background(MxBluePrimary)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = CinemaTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (video.resolutionLabel.isNotEmpty()) {
                        MetaBadge(text = video.resolutionLabel, containerColor = MxBlueContainer, textColor = MxBlueAccent)
                    }
                    if (video.formatExtension.isNotEmpty()) {
                        MetaBadge(text = video.formatExtension, containerColor = CinemaSurfaceHighlight, textColor = CinemaTextSecondary)
                    }
                    if (video.matchingSubtitle != null) {
                        MetaBadge(
                            text = stringResource(R.string.subtitle_badge),
                            containerColor = BadgeSubAmber.copy(alpha = 0.2f),
                            textColor = BadgeSubAmber
                        )
                    }
                    if (video.lastPlayedMs == 0L) {
                        MetaBadge(
                            text = stringResource(R.string.new_label),
                            containerColor = BadgeNewGreen.copy(alpha = 0.18f),
                            textColor = BadgeNewGreen
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                val metaParts = buildList {
                    val size = FormatUtils.formatFileSize(video.sizeBytes)
                    if (size.isNotEmpty()) add(size)
                    if (showFolderName && video.folderName.isNotBlank()) add(video.folderName)
                    if (video.isWatchedProgress) {
                        add("${FormatUtils.formatDuration(video.resumePositionMs)}")
                    }
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString("  •  "),
                        style = MaterialTheme.typography.bodySmall,
                        color = CinemaTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun MetaBadge(
    text: String,
    containerColor: Color,
    textColor: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(containerColor)
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun EmptyLibraryView(
    onAddFolderClick: () -> Unit,
    onPickVideosClick: () -> Unit,
    onOpenFileClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(CinemaSurface)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_empty_videos_1797804894737),
                    contentDescription = stringResource(R.string.empty_library_title),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, CinemaBackground.copy(alpha = 0.55f))
                            )
                        )
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = stringResource(R.string.empty_library_title),
                style = MaterialTheme.typography.headlineSmall,
                color = CinemaTextPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.empty_library_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = CinemaTextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onAddFolderClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MxBluePrimary,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("empty_add_folder_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CreateNewFolder,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.action_add_folder),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onPickVideosClick,
                border = BorderStroke(1.dp, MxBluePrimary.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MxBlueAccent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("empty_pick_videos_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.VideoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.action_pick_videos),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            TextButton(
                onClick = onOpenFileClick,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_open_file_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.VideoFile,
                    contentDescription = null,
                    tint = CinemaTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_open_file),
                    color = CinemaTextSecondary
                )
            }
        }
    }
}

@Composable
private fun EmptyListNotice(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    message: String
) {
    AnimatedVisibility(
        visible = true,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(CinemaSurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MxBlueAccent.copy(alpha = 0.8f),
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = CinemaTextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun SortOptionItem(
    order: SortOrder,
    selectedOrder: SortOrder,
    label: String,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(label) },
        trailingIcon = {
            if (order == selectedOrder) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MxBlueAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
        },
        onClick = onClick
    )
}

@Composable
private fun LanguageOptionItem(
    lang: AppLanguage,
    selectedLang: AppLanguage,
    label: String,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(label) },
        trailingIcon = {
            if (lang == selectedLang) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MxBlueAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
        },
        onClick = onClick
    )
}

@Composable
private fun formatVideoCount(count: Int): String {
    return if (count == 1) {
        stringResource(R.string.videos_count_one, count)
    } else {
        stringResource(R.string.videos_count_many, count)
    }
}
