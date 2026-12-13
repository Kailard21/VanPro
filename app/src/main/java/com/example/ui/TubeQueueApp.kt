package com.example.ui

import android.graphics.Rect
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.player.PipAutoEnterEffect
import com.example.player.PipBroadcastReceiverEffect
import com.example.player.YouTubeWebPlayer
import com.example.player.enterPipManually
import com.example.player.rememberIsInPipMode
import com.example.player.updatePipParams
import com.example.ui.components.SearchBarSection
import com.example.ui.screens.LibraryTabScreen
import com.example.ui.screens.QueueTabScreen
import com.example.ui.screens.SearchTabScreen
import com.example.ui.theme.TubeQueueTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun TubeQueueApp(
    viewModel: TubeQueueViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = uiState.strings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isInPipMode = rememberIsInPipMode()
    val snackbarHostState = remember { SnackbarHostState() }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    var openApiDrawerTrigger by remember { mutableIntStateOf(0) }
    var videoSourceRect by remember { mutableStateOf<Rect?>(null) }

    // PiP auto-enter on Home press (API 26..30 via OnUserLeaveHintListener) + RemoteActions BroadcastReceiver
    PipAutoEnterEffect(
        shouldEnterPip = uiState.shouldEnterPip,
        isPlaying = uiState.isPlaying,
        sourceRect = videoSourceRect,
        strings = strings
    )

    PipBroadcastReceiverEffect(
        isInPipMode = isInPipMode,
        onTogglePlayPause = { viewModel.togglePlayPause() },
        onNext = { viewModel.nextSong() }
    )

    // Keep Android 12+ PiP auto-enter & remote action params synchronized with player state
    LaunchedEffect(
        uiState.shouldEnterPip,
        uiState.isPlaying,
        isInPipMode,
        videoSourceRect,
        uiState.language
    ) {
        updatePipParams(
            context = context,
            shouldEnterPip = uiState.shouldEnterPip,
            isPlaying = uiState.isPlaying,
            sourceRect = if (isInPipMode) null else videoSourceRect,
            strings = strings
        )
    }

    // Show Snackbar / Toast feedback
    LaunchedEffect(uiState.toastMessage) {
        val msg = uiState.toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    // Back button returns from Tab 1/2 to Tab 0 first
    BackHandler(enabled = !isInPipMode && pagerState.currentPage > 0) {
        scope.launch {
            pagerState.animateScrollToPage(0)
        }
    }

    // SAF JSON Export Launcher
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val json = viewModel.buildExportJsonOrNull() ?: return@rememberLauncherForActivityResult
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    }
                }.isSuccess
            }
            if (saved) {
                viewModel.notifyExportSuccess()
            } else {
                viewModel.showToast(strings.toastImportReadFail)
            }
        }
    }

    // SAF JSON Import Launcher
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val rawText = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    }
                }.getOrNull()
            }
            if (rawText == null) {
                viewModel.showToast(strings.toastImportReadFail)
            } else {
                viewModel.importSongsFromJsonText(rawText)
            }
        }
    }

    TubeQueueTheme(darkTheme = !uiState.isLightTheme) {
        Scaffold(
            snackbarHost = {
                if (!isInPipMode) {
                    SnackbarHost(hostState = snackbarHostState)
                }
            },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = if (isInPipMode) Color.Black else MaterialTheme.colorScheme.background
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(if (isInPipMode) Color.Black else MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (isInPipMode) {
                                Modifier
                            } else {
                                Modifier
                                    .widthIn(max = 720.dp)
                                    .windowInsetsPadding(WindowInsets.statusBars)
                            }
                        )
                ) {
                    // Persistent Video Player Container (never unmounted during PiP transitions)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isInPipMode) {
                                    Modifier.fillMaxSize()
                                } else {
                                    Modifier.aspectRatio(16f / 9f)
                                }
                            )
                            .background(Color.Black)
                            .onGloballyPositioned { coords ->
                                val b = coords.boundsInWindow()
                                val rect = Rect(
                                    b.left.roundToInt(),
                                    b.top.roundToInt(),
                                    b.right.roundToInt(),
                                    b.bottom.roundToInt()
                                )
                                if (rect.width() > 0 && rect.height() > 0) {
                                    videoSourceRect = rect
                                }
                            }
                    ) {
                        if (uiState.activeVideo != null) {
                            YouTubeWebPlayer(
                                controller = viewModel.playerController,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (!isInPipMode) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF0A0A0E).copy(alpha = 0.88f))
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayCircleOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = strings.playerIdleTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = strings.playerIdleSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                            }
                        }

                        // Floating PiP trigger button when video is loaded and not yet in PiP
                        if (!isInPipMode && uiState.activeVideo != null) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.62f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        val ok = enterPipManually(
                                            context = context,
                                            isPlaying = uiState.isPlaying,
                                            sourceRect = videoSourceRect,
                                            strings = strings
                                        )
                                        if (!ok) {
                                            viewModel.showToast(strings.toastPipUnsupported)
                                        }
                                    },
                                    modifier = Modifier.testTag("pip_float_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PictureInPictureAlt,
                                        contentDescription = strings.pipBtnDesc,
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }

                    // Main App UI hidden automatically when in Picture-in-Picture floating window
                    if (!isInPipMode) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                SearchBarSection(
                                    query = uiState.searchQuery,
                                    suggestions = uiState.suggestions,
                                    showSuggestions = uiState.showSuggestions,
                                    strings = strings,
                                    onQueryChange = { viewModel.onSearchQueryChanged(it) },
                                    onSearch = {
                                        scope.launch { pagerState.animateScrollToPage(0) }
                                        viewModel.searchVideos()
                                    },
                                    onSuggestionClick = { suggestion ->
                                        scope.launch { pagerState.animateScrollToPage(0) }
                                        viewModel.selectSuggestion(suggestion)
                                    }
                                )

                                TabRow(
                                    selectedTabIndex = pagerState.currentPage,
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    contentColor = MaterialTheme.colorScheme.secondary,
                                    indicator = { tabPositions ->
                                        if (pagerState.currentPage < tabPositions.size) {
                                            TabRowDefaults.SecondaryIndicator(
                                                modifier = Modifier.tabIndicatorOffset(tabPositions[pagerState.currentPage]),
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                ) {
                                    val tabTitles = listOf(
                                        strings.tabSearch,
                                        "${strings.tabQueuePrefix} (${uiState.queue.size})",
                                        strings.tabFiles
                                    )
                                    tabTitles.forEachIndexed { index, title ->
                                        Tab(
                                            selected = pagerState.currentPage == index,
                                            onClick = {
                                                scope.launch { pagerState.animateScrollToPage(index) }
                                            },
                                            selectedContentColor = MaterialTheme.colorScheme.secondary,
                                            unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.testTag("tab_$index"),
                                            text = {
                                                Text(
                                                    text = title,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    fontWeight = if (pagerState.currentPage == index) FontWeight.Bold else FontWeight.Medium,
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) { page ->
                            when (page) {
                                0 -> SearchTabScreen(
                                    results = uiState.searchResults,
                                    searchStatus = uiState.searchStatus,
                                    isLoadingMore = uiState.isLoadingMore,
                                    hasMoreResults = uiState.hasMoreResults,
                                    recentlyAddedVideoId = uiState.recentlyAddedVideoId,
                                    strings = strings,
                                    onPlayNow = { video ->
                                        viewModel.addToQueue(
                                            item = video,
                                            playImmediately = true,
                                            saveToLibrary = true
                                        )
                                    },
                                    onAddToQueue = { video ->
                                        viewModel.addToQueue(
                                            item = video,
                                            playImmediately = false,
                                            saveToLibrary = true
                                        )
                                    },
                                    onLoadMore = { viewModel.loadMoreVideos() },
                                    onOpenApiSettings = {
                                        openApiDrawerTrigger++
                                        scope.launch { pagerState.animateScrollToPage(2) }
                                    }
                                )

                                1 -> QueueTabScreen(
                                    queue = uiState.queue,
                                    currentIndex = uiState.currentIndex,
                                    isPlaying = uiState.isPlaying,
                                    queueFilter = uiState.queueFilter,
                                    strings = strings,
                                    onFilterChange = { viewModel.onQueueFilterChanged(it) },
                                    onClearQueue = { viewModel.clearQueueKeepingCurrent() },
                                    onPlayIndex = { idx -> viewModel.playFromQueue(idx) },
                                    onRemoveIndex = { idx -> viewModel.removeFromQueue(idx) },
                                    onTogglePlayPause = { viewModel.togglePlayPause() },
                                    onNextSong = { viewModel.nextSong() }
                                )

                                2 -> LibraryTabScreen(
                                    savedSongs = uiState.savedSongs,
                                    savedFilter = uiState.savedFilter,
                                    showDeleteButtons = uiState.showDeleteButtons,
                                    isLightTheme = uiState.isLightTheme,
                                    language = uiState.language,
                                    customApiKey = uiState.customApiKey,
                                    openApiDrawerTrigger = openApiDrawerTrigger,
                                    strings = strings,
                                    onFilterChange = { viewModel.onSavedFilterChanged(it) },
                                    onAddSongToQueue = { song ->
                                        viewModel.addToQueue(
                                            item = song,
                                            playImmediately = false,
                                            saveToLibrary = false
                                        )
                                        viewModel.showToast(strings.toastAddedToQueue)
                                    },
                                    onDeleteSong = { videoId -> viewModel.deleteSavedSong(videoId) },
                                    onExportClick = {
                                        if (viewModel.buildExportJsonOrNull() != null) {
                                            val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                            exportLauncher.launch("youtube-songs-$dateStr.json")
                                        }
                                    },
                                    onImportClick = {
                                        importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                    },
                                    onToggleDeleteButtons = { viewModel.toggleDeleteButtons() },
                                    onToggleTheme = { viewModel.toggleTheme() },
                                    onSelectLanguage = { lang -> viewModel.setLanguage(lang) },
                                    onSaveApiKey = { key -> viewModel.saveCustomApiKey(key) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
