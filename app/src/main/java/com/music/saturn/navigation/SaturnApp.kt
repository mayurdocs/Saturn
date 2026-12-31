package com.music.saturn.navigation

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.foundation.shape.RoundedCornerShape
import com.music.saturn.SaturnApplication
import com.music.saturn.components.LocalSongLongPress
import com.music.saturn.domain.model.Song
import com.music.saturn.player.PlayerViewModel
import com.music.saturn.ui.onboarding.OnboardingScreen
import com.music.saturn.ui.onboarding.YouTubeSignInScreen
import com.music.saturn.ui.player.FullScreenPlayer
import com.music.saturn.ui.player.MiniPlayer
import com.music.saturn.ui.player.SaveToPlaylistSheetContent
import com.music.saturn.ui.player.SongActionsSheetContent
import com.music.saturn.ui.settings.SettingsViewModel
import com.music.saturn.ui.settings.UpdateAvailableDialog
import com.music.saturn.ui.theme.DefaultAccent
import com.music.saturn.ui.theme.LocalAmbientSurface
import com.music.saturn.ui.theme.LocalDynamicAccent
import com.music.saturn.ui.theme.LocalHazeState
import com.music.saturn.ui.theme.SaturnTheme
import com.music.saturn.ui.theme.extractDynamicAccent
import com.music.saturn.ui.theme.saturnGlassSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaturnApp(
    deepLinkRequest: com.music.saturn.DeepLinkPlayRequest? = null,
    onDeepLinkConsumed: () -> Unit = {},
) {
    val settingsViewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
    val playerViewModel: PlayerViewModel = viewModel(factory = PlayerViewModel.Factory)

    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    val playerState by playerViewModel.playerState.collectAsStateWithLifecycle()
    val isExpanded by playerViewModel.isExpanded.collectAsStateWithLifecycle()
    val isCurrentLiked by playerViewModel.isCurrentLiked.collectAsStateWithLifecycle()
    val likedSongIds by playerViewModel.likedSongIds.collectAsStateWithLifecycle()
    val userPlaylists by playerViewModel.userPlaylists.collectAsStateWithLifecycle()
    val sleepTimerMinutes by playerViewModel.sleepTimerMinutes.collectAsStateWithLifecycle()
    val sleepTimerMillisLeft by playerViewModel.sleepTimerMillisLeft.collectAsStateWithLifecycle()
    val lyricsState by playerViewModel.lyrics.collectAsStateWithLifecycle()
    val commentsState by playerViewModel.comments.collectAsStateWithLifecycle()
    val songInfoState by playerViewModel.songInfo.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as SaturnApplication).container }
    val userProfile by container.accountStore.profile.collectAsStateWithLifecycle()
    val connectedAccount by container.accountStore.account.collectAsStateWithLifecycle()
    val updateState by container.updateManager.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                container.updateManager.checkIfDue()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    val appScope = rememberCoroutineScope()
    var showSignInWebView by remember { mutableStateOf(false) }
    var contextMenuSong by remember { mutableStateOf<Song?>(null) }
    var playlistPickerSong by remember { mutableStateOf<Song?>(null) }
    var accentSeed by remember { mutableStateOf(DefaultAccent) }
    val currentSong = playerState.currentSong
    val hostView = androidx.compose.ui.platform.LocalView.current

    androidx.compose.runtime.DisposableEffect(hostView, isExpanded, settings.keepScreenOn) {
        val prev = hostView.keepScreenOn
        if (isExpanded && settings.keepScreenOn) {
            hostView.keepScreenOn = true
        }
        onDispose { hostView.keepScreenOn = prev }
    }

    LaunchedEffect(currentSong?.id, currentSong?.artworkUrl, currentSong?.artworkRes) {
        if (currentSong != null) {
            val extracted = extractDynamicAccent(context, currentSong.artworkUrl, currentSong.artworkRes)
            if (extracted != null) accentSeed = extracted
        }
    }

    // Play deep-linked song opened via "Play in Saturn" link on IG/FB/WhatsApp.
    LaunchedEffect(deepLinkRequest?.nonce) {
        val req = deepLinkRequest ?: return@LaunchedEffect
        playerViewModel.playSongWithRadio(req.song)
        onDeepLinkConsumed()
    }

    SaturnTheme(
        themeMode = settings.themeMode,
        glassEnabled = settings.glassMode,
        accentSeed = accentSeed,
        hasDynamicArtwork = currentSong != null,
    ) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route
        val showBottomBars = currentRoute in Routes.mainRoutes
        val appHazeState = rememberHazeState()

        CompositionLocalProvider(
            LocalSongLongPress provides { song -> contextMenuSong = song },
            LocalHazeState provides appHazeState,
        ) {
        val isDynamicTheme = settings.themeMode == com.music.saturn.settings.ThemeMode.DYNAMIC
        val dynamicGlowTop = if (isDynamicTheme && currentSong != null) {
            accentSeed.copy(alpha = 0.28f)
        } else {
            Color.Transparent
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .then(
                    if (isDynamicTheme && currentSong != null) {
                        Modifier.background(
                            Brush.verticalGradient(
                                0.0f to dynamicGlowTop,
                                0.38f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.28f),
                            )
                        )
                    } else {
                        Modifier
                    }
                ),
        ) {
            if (!userProfile.hasCompletedOnboarding) {
                OnboardingScreen(
                    initialProfile = userProfile,
                    connectedAccount = connectedAccount,
                    onSearchArtists = { q ->
                        runCatching { container.musicRepository.searchByFilter(q, "ARTISTS").artists }
                            .getOrDefault(emptyList())
                    },
                    onLoadStarterArtists = { hint ->
                        runCatching { container.musicRepository.searchByFilter("$hint artists", "ARTISTS").artists }
                            .getOrDefault(emptyList())
                    },
                    onOpenSignIn = { showSignInWebView = true },
                    onFinish = { name, moods, genres, languages, artists ->
                        appScope.launch {
                            artists.forEach { artist ->
                                if (!container.subscribedArtistsStore.isSubscribed(artist.id, artist.name)) {
                                    container.subscribedArtistsStore.toggle(artist)
                                }
                            }
                            container.recommendationBrain.seedFromOnboarding(
                                moods = moods,
                                genres = genres,
                                languages = languages,
                                artistNames = artists.map { it.name },
                            )
                            container.accountStore.completeOnboarding(
                                name = name,
                                moods = moods,
                                genres = genres,
                                languages = languages,
                                artistNames = artists.map { it.name },
                            )
                        }
                    },
                )
            } else {
                // Full-bleed navigation host so scrolling content glides cleanly behind floating pills.
                SaturnNavHost(
                    navController = navController,
                    playerViewModel = playerViewModel,
                    settingsViewModel = settingsViewModel,
                    connectedAccount = connectedAccount,
                    onOpenSignIn = { showSignInWebView = true },
                    onSignOut = {
                        appScope.launch {
                            container.accountStore.signOut()
                            val stillSignedIn = container.accountStore.account.value.isSignedIn
                            container.onAccountSessionChanged(stillSignedIn)
                            if (stillSignedIn) {
                                runCatching { container.syncAccountNow() }
                            }
                            runCatching { container.musicRepository.homeFeed(forceRefresh = true) }
                        }
                    },
                    onRetuneTaste = {
                        appScope.launch { container.accountStore.reopenOnboarding() }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .saturnGlassSource(appHazeState),
                )

                // Clean flush Apple Music-style MiniPlayer + Bottom Tab Bar over full-bleed content.
                // Capped to 560dp on wide/landscape displays so capsules stay sleek like iPadOS.
                if (showBottomBars) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .widthIn(max = 560.dp)
                            .fillMaxWidth()
                            .background(Color.Transparent),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        playerState.currentSong?.let { song ->
                            val durationMs = playerState.durationMs.takeIf { it > 0L }
                                ?: (song.durationSeconds * 1000L)
                            val progress = if (durationMs > 0L) {
                                (playerState.positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
                            } else 0f
                            MiniPlayer(
                                song = song,
                                isPlaying = playerState.isPlaying,
                                isBuffering = playerState.isBuffering,
                                progress = progress,
                                onExpand = playerViewModel::expand,
                                onTogglePlay = playerViewModel::togglePlayPause,
                                onNext = playerViewModel::skipNext,
                                onPrevious = playerViewModel::skipPrevious,
                            )
                        }
                        CapsuleBottomNav(
                            currentRoute = currentRoute,
                            onSelect = { tab -> navController.navigateToMainTab(tab.route) },
                        )
                    }
                }
            }

            // Optional in-app YouTube Music sign-in overlay (used from both Onboarding and Settings).
            AnimatedVisibility(
                visible = showSignInWebView,
                enter = slideInVertically(
                    animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                    initialOffsetY = { it },
                ) + fadeIn(tween(180)),
                exit = slideOutVertically(
                    animationSpec = tween(durationMillis = 260, easing = FastOutLinearInEasing),
                    targetOffsetY = { it },
                ) + fadeOut(tween(150)),
            ) {
                YouTubeSignInScreen(
                    switchAccount = connectedAccount.isSignedIn,
                    onSignedIn = { cookie ->
                        showSignInWebView = false
                        appScope.launch {
                            container.accountStore.saveSignedInCookie(cookie)
                            container.onAccountSessionChanged(true)
                            runCatching { container.syncAccountNow() }
                            runCatching { container.musicRepository.homeFeed(forceRefresh = true) }
                        }
                    },
                    onDismiss = { showSignInWebView = false },
                )
            }

            val downloadedIds by container.offlineDownloadStore.downloadedIds.collectAsStateWithLifecycle()
            val downloadProgressMap by container.offlineDownloadStore.progressById.collectAsStateWithLifecycle()
            AnimatedVisibility(
                visible = isExpanded && playerState.currentSong != null,
                enter = slideInVertically(
                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                    initialOffsetY = { fullHeight -> fullHeight },
                ) + fadeIn(animationSpec = tween(durationMillis = 200)),
                exit = slideOutVertically(
                    animationSpec = tween(durationMillis = 300, easing = FastOutLinearInEasing),
                    targetOffsetY = { fullHeight -> fullHeight },
                ) + fadeOut(animationSpec = tween(durationMillis = 160)),
            ) {
                FullScreenPlayer(
                    state = playerState,
                    lyricsState = lyricsState,
                    commentsState = commentsState,
                    songInfoState = songInfoState,
                    videoPlayer = playerViewModel.videoPlayer,
                    artworkAccent = accentSeed,
                    isLiked = isCurrentLiked,
                    likedIds = likedSongIds,
                    userPlaylists = userPlaylists,
                    quality = settings.audioQuality,
                    artworkLayout = settings.artworkLayout,
                    downloadedIds = downloadedIds,
                    downloadProgressMap = downloadProgressMap,
                    onToggleDownloadSong = { target ->
                        val activeProgress = downloadProgressMap[target.id]
                        val alreadyDownloaded = target.id in downloadedIds
                        when {
                            activeProgress != null -> container.offlineDownloadStore.cancel(target.id)
                            alreadyDownloaded -> container.offlineDownloadStore.remove(target.id)
                            else -> container.offlineDownloadStore.download(target) { res ->
                                val msg = res.fold(
                                    onSuccess = { "Downloaded for offline listening" },
                                    onFailure = { it.message ?: "Download failed" },
                                )
                                android.os.Handler(android.os.Looper.getMainLooper()).post {
                                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    sleepTimerMinutes = sleepTimerMinutes,
                    sleepTimerMillisLeft = sleepTimerMillisLeft,
                    playbackSpeed = settings.playbackSpeed,
                    onPlaybackSpeedChange = settingsViewModel::setPlaybackSpeed,
                    onCollapse = playerViewModel::collapse,
                    onTogglePlay = playerViewModel::togglePlayPause,
                    onNext = playerViewModel::skipNext,
                    onPrevious = playerViewModel::skipPrevious,
                    onSeek = playerViewModel::seekTo,
                    livePositionMs = playerViewModel::currentPositionMs,
                    onToggleShuffle = playerViewModel::toggleShuffle,
                    onCycleRepeat = playerViewModel::cycleRepeat,
                    onToggleRadio = playerViewModel::toggleRadio,
                    onSetVideoMode = playerViewModel::setVideoMode,
                    onOpenComments = { playerViewModel.loadComments(false) },
                    onRetryComments = { playerViewModel.loadComments(true) },
                    onOpenSongInfo = playerViewModel::loadSongInfo,
                    onToggleLike = playerViewModel::toggleLikeCurrent,
                    onToggleLikeSong = playerViewModel::toggleLike,
                    onPlayNextSong = playerViewModel::playNext,
                    onAddToQueueSong = playerViewModel::addToQueue,
                    onStartMixSong = playerViewModel::startMix,
                    onClearQueue = playerViewModel::clearQueue,
                    onCreatePlaylist = playerViewModel::createPlaylist,
                    onToggleSongInPlaylist = playerViewModel::toggleSongInPlaylist,
                    onOpenCollection = { type, id -> navController.navigate(Routes.collection(type, id)) },
                    onSetSleepTimer = playerViewModel::setSleepTimer,
                    onSelectQueueSong = { song -> playerViewModel.jumpToQueueSong(song) },
                    onRemoveFromQueue = playerViewModel::removeFromQueue,
                    onMoveInQueue = playerViewModel::moveInQueue,
                )
            }

            // Global long-press Song Options Box (works everywhere in the app!).
            contextMenuSong?.let { target ->
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                val accent = LocalDynamicAccent.current
                val songLiked = target.id in likedSongIds
                val downloadedIds by container.offlineDownloadStore.downloadedIds.collectAsStateWithLifecycle()
                val downloadProgressMap by container.offlineDownloadStore.progressById.collectAsStateWithLifecycle()
                val songDownloaded = target.id in downloadedIds
                val songDlProgress = downloadProgressMap[target.id]
                val sheetIsDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                ModalBottomSheet(
                    onDismissRequest = { contextMenuSong = null },
                    sheetState = sheetState,
                    containerColor = if (sheetIsDark) MaterialTheme.colorScheme.surfaceContainer else Color(0xFF1A1A1E),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                ) {
                    SongActionsSheetContent(
                        song = target,
                        isLiked = songLiked,
                        accent = accent,
                        canGoToAlbum = target.albumId.isNotBlank() && target.albumId != "ytsingle",
                        canGoToArtist = target.artistId.isNotBlank(),
                        showRemoveFromQueue = false,
                        isDownloaded = songDownloaded,
                        downloadProgress = songDlProgress,
                        onDownloadToggle = if (!target.isLocal && !target.videoId.isNullOrBlank()) {
                            {
                                when {
                                    songDlProgress != null -> container.offlineDownloadStore.cancel(target.id)
                                    songDownloaded -> container.offlineDownloadStore.remove(target.id)
                                    else -> container.offlineDownloadStore.download(target) { res ->
                                        val msg = res.fold(
                                            onSuccess = { "Downloaded for offline listening" },
                                            onFailure = { it.message ?: "Download failed" },
                                        )
                                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                                contextMenuSong = null
                            }
                        } else null,
                        onDismiss = { contextMenuSong = null },
                        onToggleLike = { playerViewModel.toggleLike(target) },
                        onPlayNext = {
                            playerViewModel.playNext(target)
                            contextMenuSong = null
                        },
                        onOpenSaveToPlaylist = {
                            contextMenuSong = null
                            playlistPickerSong = target
                        },
                        onShare = {
                            val url = target.videoId?.let { "https://music.youtube.com/watch?v=$it" }.orEmpty()
                            val text = buildString {
                                append("${target.title} — ${target.artistName}")
                                if (url.isNotBlank()) append("\n$url")
                            }
                            runCatching {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(Intent.createChooser(send, "Share song"))
                            }
                            contextMenuSong = null
                        },
                        onStartMix = {
                            playerViewModel.startMix(target)
                            contextMenuSong = null
                        },
                        onAddToQueue = {
                            playerViewModel.addToQueue(target)
                            contextMenuSong = null
                        },
                        onGoToAlbum = {
                            contextMenuSong = null
                            navController.navigate(Routes.collection("album", target.albumId))
                        },
                        onGoToArtist = {
                            contextMenuSong = null
                            navController.navigate(Routes.collection("artist", target.artistId))
                        },
                        onOpenOutput = {
                            contextMenuSong = null
                            navController.navigateToMainTab(Routes.SETTINGS)
                        },
                        onRemoveFromQueue = { contextMenuSong = null },
                        onDismissQueue = {
                            playerViewModel.clearQueue()
                            contextMenuSong = null
                        },
                    )
                }
            }

            // Automatic update popup whenever a newer GitHub release is published — appears right on app open
            // (skips onboarding, Sign-in WebView, and the dedicated Updates screen itself).
            val showUpdateModal = userProfile.hasCompletedOnboarding &&
                currentRoute != Routes.UPDATES &&
                !showSignInWebView &&
                updateState.showStartupPrompt &&
                updateState.release != null
            UpdateAvailableDialog(
                visible = showUpdateModal,
                state = updateState,
                onDownloadUpdate = { container.updateManager.downloadUpdate() },
                onCancelDownload = { container.updateManager.cancelDownload() },
                onInstallUpdate = { container.updateManager.launchInstaller(context) },
                onLater = { container.updateManager.dismissUpdateForCurrentVersion() },
                onRemindLater = { container.updateManager.remindMeLater() },
                onRetry = { container.updateManager.downloadUpdate() },
                onCloseAfterError = { container.updateManager.hideStartupPromptTemporarily() },
            )

            playlistPickerSong?.let { target ->
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                val sheetIsDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                ModalBottomSheet(
                    onDismissRequest = { playlistPickerSong = null },
                    sheetState = sheetState,
                    containerColor = if (sheetIsDark) MaterialTheme.colorScheme.surfaceContainer else Color(0xFF1A1A1E),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                ) {
                    SaveToPlaylistSheetContent(
                        song = target,
                        isLiked = target.id in likedSongIds,
                        likedCount = likedSongIds.size,
                        playlists = userPlaylists,
                        accent = LocalDynamicAccent.current,
                        ambient = LocalAmbientSurface.current,
                        onDismiss = { playlistPickerSong = null },
                        onToggleLike = { playerViewModel.toggleLike(target) },
                        onTogglePlaylist = { id -> playerViewModel.toggleSongInPlaylist(id, target) },
                        onCreatePlaylist = { title -> playerViewModel.createPlaylist(title, target) },
                    )
                }
            }

            // One-time-per-day Apple-Keynote-style New Year 2027 veil (ONLY Dec 31 & Jan 1).
            if (userProfile.hasCompletedOnboarding && !isExpanded && !showSignInWebView) {
                val nyIsDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                com.music.saturn.ui.home.NewYearWelcomeMoment(isDark = nyIsDark)
            }
        }
        }
    }
}
