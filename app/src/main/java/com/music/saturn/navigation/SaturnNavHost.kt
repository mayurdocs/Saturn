package com.music.saturn.navigation

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.music.saturn.SaturnApplication
import com.music.saturn.backend.ConnectedAccount
import com.music.saturn.domain.model.Song
import com.music.saturn.player.PlayerViewModel
import com.music.saturn.ui.home.HomeScreen
import com.music.saturn.ui.home.HomeViewModel
import com.music.saturn.ui.library.ArtistScreen
import com.music.saturn.ui.library.ArtistViewModel
import com.music.saturn.ui.library.CollectionScreen
import com.music.saturn.ui.library.CollectionViewModel
import com.music.saturn.ui.library.HistoryScreen
import com.music.saturn.ui.library.LibraryScreen
import com.music.saturn.ui.library.LibraryViewModel
import com.music.saturn.ui.library.UserPlaylistScreen
import android.content.Intent
import com.music.saturn.ui.replay.ReplayActivity
import com.music.saturn.ui.replay.ReplayScreen
import com.music.saturn.ui.search.CategoryScreen
import com.music.saturn.ui.search.SearchScreen
import com.music.saturn.ui.search.SearchViewModel
import kotlinx.coroutines.launch
import com.music.saturn.ui.profile.ProfileScreen
import com.music.saturn.ui.settings.AboutScreen
import com.music.saturn.ui.settings.SettingsScreen
import com.music.saturn.ui.settings.SettingsViewModel
import com.music.saturn.ui.settings.UpdatesScreen

@Composable
fun SaturnNavHost(
    navController: NavHostController,
    playerViewModel: PlayerViewModel,
    settingsViewModel: SettingsViewModel,
    connectedAccount: ConnectedAccount = ConnectedAccount(),
    onOpenSignIn: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onRetuneTaste: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        modifier = modifier,
        enterTransition = {
            fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                scaleIn(tween(260, easing = FastOutSlowInEasing), initialScale = 0.965f)
        },
        exitTransition = {
            fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                scaleOut(tween(200, easing = FastOutSlowInEasing), targetScale = 0.985f)
        },
        popEnterTransition = {
            fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                scaleIn(tween(260, easing = FastOutSlowInEasing), initialScale = 0.97f)
        },
        popExitTransition = {
            fadeOut(tween(180, easing = FastOutSlowInEasing))
        },
    ) {
        composable(Routes.HOME) {
            val viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory)
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            HomeScreen(
                state = state,
                onSongClick = { song, _ -> playerViewModel.playSongWithRadio(song) },
                onVideoClick = { video -> playerViewModel.playVideoWithRadio(video) },
                onStartMix = { song -> playerViewModel.startMix(song) },
                onToggleLike = viewModel::toggleLike,
                onSelectMood = viewModel::onSelectMood,
                onRefresh = viewModel::refresh,
                onAppResume = viewModel::onAppResume,
                onOpenSettings = { navController.navigate(Routes.PROFILE) },
                onOpenSearch = { navController.navigateToMainTab(Routes.SEARCH) },
                onOpenLibrary = { navController.navigateToMainTab(Routes.LIBRARY) },
                onOpenCollection = { type, id -> navController.navigate(Routes.collection(type, id)) },
                onRetry = viewModel::retry,
            )
        }

        composable(Routes.SEARCH) {
            val viewModel: SearchViewModel = viewModel(factory = SearchViewModel.Factory)
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            SearchScreen(
                state = state,
                onQueryChange = viewModel::onQueryChange,
                onFilterChange = viewModel::onFilterChange,
                onSubmit = { viewModel.commitSearch() },
                onSuggestionClick = viewModel::onSearchSuggestionClick,
                onRemoveRecent = viewModel::removeRecent,
                onClearRecent = viewModel::clearRecent,
                onCategoryClick = { query -> viewModel.onSearchSuggestionClick(query) },
                onOpenCategory = { title, query, colorIdx ->
                    navController.navigate(Routes.category(title, query, colorIdx))
                },
                onSongClick = { song, _ ->
                    viewModel.recordSongClick(song)
                    playerViewModel.playSongWithRadio(song)
                },
                onVideoClick = { video ->
                    viewModel.recordSongClick(video)
                    playerViewModel.playVideoWithRadio(video)
                },
                onToggleLike = viewModel::toggleLike,
                onLoadMore = viewModel::loadMoreSongs,
                onOpenCollection = { type, id -> navController.navigate(Routes.collection(type, id)) },
                onRetry = viewModel::retry,
            )
        }

        composable(Routes.LIBRARY) {
            val viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory)
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val ctx = LocalContext.current
            val container = remember(ctx) { (ctx.applicationContext as SaturnApplication).container }
            val navScope = androidx.compose.runtime.rememberCoroutineScope()
            LibraryScreen(
                state = state,
                onFilterChange = viewModel::onFilterChange,
                onSortChange = viewModel::onSortChange,
                onOpenCollection = { type, id -> navController.navigate(Routes.collection(type, id)) },
                onOpenHistory = { navController.navigate(Routes.HISTORY) },
                onOpenReplay = { ctx.startActivity(Intent(ctx, ReplayActivity::class.java)) },
                onRescanLocal = viewModel::onRescanLocal,
                onSyncAccount = viewModel::onSyncAccount,
                onRemoveDownload = viewModel::onRemoveDownload,
                onClearDownloads = viewModel::onClearDownloads,
                onSetDownloadLimit = viewModel::onSetDownloadLimit,
                onCreatePlaylist = { title, desc ->
                    navScope.launch {
                        val created = container.userPlaylistStore.createPlaylist(title, initialSong = null, description = desc)
                        navController.navigate(Routes.userPlaylist(created.id))
                    }
                },
                onSongClick = { song, list ->
                    if (song.isLocal) playerViewModel.selectSong(song, list)
                    else playerViewModel.playSongWithRadio(song)
                },
            )
        }

        composable(
            route = Routes.CATEGORY,
            arguments = listOf(
                navArgument("title") { type = NavType.StringType },
                navArgument("query") { type = NavType.StringType },
                navArgument("colorIndex") { type = NavType.IntType },
            ),
            enterTransition = {
                slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { it / 3 } +
                    fadeIn(tween(240, easing = FastOutSlowInEasing))
            },
            exitTransition = { fadeOut(tween(180)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = {
                slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 3 } +
                    fadeOut(tween(180))
            },
        ) { backStackEntry ->
            val title = android.net.Uri.decode(backStackEntry.arguments?.getString("title").orEmpty())
            val query = android.net.Uri.decode(backStackEntry.arguments?.getString("query").orEmpty())
            val colorIndex = backStackEntry.arguments?.getInt("colorIndex") ?: 0
            val ctx = LocalContext.current
            val container = remember(ctx) { (ctx.applicationContext as SaturnApplication).container }
            val likedIds by playerViewModel.likedSongIds.collectAsStateWithLifecycle()
            val catScope = androidx.compose.runtime.rememberCoroutineScope()
            CategoryScreen(
                title = title,
                query = query,
                colorIndex = colorIndex,
                repository = container.musicRepository,
                likedIds = likedIds,
                onBack = { navController.popBackStack() },
                onSongClick = { song, list -> playerViewModel.selectSong(song, list) },
                onToggleLike = { songId ->
                    catScope.launch {
                        container.musicRepository.songsByIds(listOf(songId))
                        container.musicRepository.toggleLike(songId)
                    }
                },
                onOpenCollection = { type, id -> navController.navigate(Routes.collection(type, id)) },
            )
        }

        composable(
            route = Routes.USER_PLAYLIST,
            arguments = listOf(navArgument("id") { type = NavType.StringType }),
            enterTransition = {
                slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 3 } +
                    fadeIn(tween(240, easing = FastOutSlowInEasing))
            },
            exitTransition = { fadeOut(tween(180)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = {
                slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 3 } +
                    fadeOut(tween(180))
            },
        ) { backStackEntry ->
            val id = android.net.Uri.decode(backStackEntry.arguments?.getString("id").orEmpty())
            val ctx = LocalContext.current
            val container = remember(ctx) { (ctx.applicationContext as SaturnApplication).container }
            val playerState by playerViewModel.playerState.collectAsStateWithLifecycle()
            UserPlaylistScreen(
                playlistId = id,
                playlistStore = container.userPlaylistStore,
                repository = container.musicRepository,
                currentPlayingSong = playerState.currentSong,
                onBack = { navController.popBackStack() },
                onSongClick = { song, list -> playerViewModel.selectSong(song, list) },
                onPlaylistDeleted = { navController.popBackStack() },
            )
        }

        composable(
            route = Routes.PROFILE,
            enterTransition = {
                slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { it / 4 } +
                    fadeIn(tween(240, easing = FastOutSlowInEasing))
            },
            exitTransition = { fadeOut(tween(180)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = {
                slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 4 } +
                    fadeOut(tween(180))
            },
        ) {
            val ctx = LocalContext.current
            val container = remember(ctx) { (ctx.applicationContext as SaturnApplication).container }
            val userProfile by container.accountStore.profile.collectAsStateWithLifecycle()
            val savedAccounts by container.accountStore.savedAccounts.collectAsStateWithLifecycle()
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            var channels by remember { mutableStateOf<List<com.music.bitchord.data.model.AccountChannel>>(emptyList()) }
            var isLoadingChannels by remember { mutableStateOf(false) }
            var isSwitchingChannel by remember { mutableStateOf(false) }
            var statusMessage by remember { mutableStateOf<String?>(null) }

            LaunchedEffect(connectedAccount.isSignedIn, connectedAccount.cookie) {
                if (!connectedAccount.isSignedIn) {
                    channels = emptyList()
                    isLoadingChannels = false
                    return@LaunchedEffect
                }
                isLoadingChannels = true
                runCatching { container.accountStore.ensureEmailsPopulated() }
                channels = runCatching { container.accountStore.loadAccountChannels() }.getOrDefault(emptyList())
                isLoadingChannels = false
            }

            ProfileScreen(
                connectedAccount = connectedAccount,
                savedAccounts = savedAccounts,
                localUserName = userProfile.name,
                channels = channels,
                isLoadingChannels = isLoadingChannels,
                isSwitchingChannel = isSwitchingChannel,
                statusMessage = statusMessage,
                onBack = { navController.popBackStack() },
                onSwitchAccount = { acc ->
                    if (!isSwitchingChannel) {
                        isSwitchingChannel = true
                        channels = emptyList()
                        isLoadingChannels = true
                        statusMessage = "Switching to ${acc.googleAccountLabel}…"
                        scope.launch {
                            runCatching { container.accountStore.switchSavedAccount(acc) }
                            runCatching { container.onAccountSessionChanged(true) }
                            runCatching { container.accountStore.ensureEmailsPopulated() }
                            channels = runCatching { container.accountStore.loadAccountChannels() }.getOrDefault(emptyList())
                            isLoadingChannels = false
                            runCatching { container.syncAccountNow() }
                            runCatching { container.musicRepository.homeFeed(forceRefresh = true) }
                            statusMessage = "Switched to ${acc.googleAccountLabel}"
                            isSwitchingChannel = false
                        }
                    }
                },
                onSwitchChannel = { channel ->
                    if (!isSwitchingChannel) {
                        isSwitchingChannel = true
                        statusMessage = "Switching to ${channel.name}…"
                        scope.launch {
                            runCatching { container.accountStore.switchChannel(channel) }
                            runCatching { container.onAccountSessionChanged(true) }
                            runCatching { container.syncAccountNow() }
                            runCatching { container.musicRepository.homeFeed(forceRefresh = true) }
                            statusMessage = "Active channel: ${channel.name}"
                            isSwitchingChannel = false
                        }
                    }
                },
                onAddOrSwitchAccount = onOpenSignIn,
                onSignOut = {
                    statusMessage = null
                    channels = emptyList()
                    onSignOut()
                },
            )
        }

        composable(
            route = Routes.SETTINGS,
            enterTransition = { fadeIn(tween(220, easing = FastOutSlowInEasing)) },
            exitTransition = { fadeOut(tween(160)) },
            popEnterTransition = { fadeIn(tween(200)) },
            popExitTransition = { fadeOut(tween(160)) },
        ) {
            val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
            val cacheSize by settingsViewModel.cacheSizeLabel.collectAsStateWithLifecycle()
            val clearing by settingsViewModel.isClearingCache.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { settingsViewModel.refreshCacheInfo() }
            val ctx = LocalContext.current
            val container = remember(ctx) { (ctx.applicationContext as SaturnApplication).container }
            val updateState by container.updateManager.state.collectAsStateWithLifecycle()
            val syncScope = androidx.compose.runtime.rememberCoroutineScope()
            var isSyncing by remember { mutableStateOf(false) }
            var syncMsg by remember { mutableStateOf<String?>(null) }
            SettingsScreen(
                settings = settings,
                cacheSizeLabel = cacheSize,
                isClearingCache = clearing,
                connectedAccount = connectedAccount,
                onOpenSignIn = onOpenSignIn,
                onSignOut = {
                    syncMsg = null
                    onSignOut()
                },
                onSyncAccount = {
                    if (!isSyncing) {
                        isSyncing = true
                        syncScope.launch {
                            val summary = runCatching { container.syncAccountNow() }.getOrNull()
                            syncMsg = summary?.message ?: "Sync failed — using local & Guest library."
                            runCatching { container.musicRepository.homeFeed(forceRefresh = true) }
                            isSyncing = false
                        }
                    }
                },
                isSyncingAccount = isSyncing,
                syncStatusMessage = syncMsg,
                onRetuneTaste = onRetuneTaste,
                onOpenReplay = { ctx.startActivity(Intent(ctx, ReplayActivity::class.java)) },
                onOpenUpdates = { navController.navigate(Routes.UPDATES) },
                onOpenAbout = { navController.navigate(Routes.ABOUT) },
                onBack = { navController.popBackStack() },
                showBackButton = false,
                updateAvailable = updateState.hasUpdateBadge,
                onThemeChange = settingsViewModel::setThemeMode,
                onGlassModeChange = settingsViewModel::setGlassMode,
                onArtworkLayoutChange = settingsViewModel::setArtworkLayout,
                onKeepScreenOnChange = settingsViewModel::setKeepScreenOn,
                onAudioQualityChange = settingsViewModel::setAudioQuality,
                onPreloadNextChange = settingsViewModel::setPreloadNextTrack,
                onSpatialAudioChange = settingsViewModel::setSpatialAudio,
                onCrossfadeChange = settingsViewModel::setCrossfade,
                onGaplessChange = settingsViewModel::setGaplessPlayback,
                onNormalizeChange = settingsViewModel::setNormalizeVolume,
                onAutoplayChange = settingsViewModel::setAutoplaySimilar,
                onWifiOnlyChange = settingsViewModel::setStreamOnWifiOnly,
                onPlaybackSpeedChange = settingsViewModel::setPlaybackSpeed,
                onCacheLimitChange = settingsViewModel::setCacheLimit,
                onResetSettings = settingsViewModel::resetSettings,
                onClearCache = settingsViewModel::clearCache,
            )
        }

        composable(
            route = Routes.ABOUT,
            enterTransition = {
                slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { it / 4 } +
                    fadeIn(tween(240, easing = FastOutSlowInEasing))
            },
            exitTransition = { fadeOut(tween(180)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = {
                slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 4 } +
                    fadeOut(tween(180))
            },
        ) {
            AboutScreen(
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = Routes.UPDATES,
            enterTransition = {
                slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { it / 4 } +
                    fadeIn(tween(240, easing = FastOutSlowInEasing))
            },
            exitTransition = { fadeOut(tween(180)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = {
                slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 4 } +
                    fadeOut(tween(180))
            },
        ) {
            val ctx = LocalContext.current
            val container = remember(ctx) { (ctx.applicationContext as SaturnApplication).container }
            val updateState by container.updateManager.state.collectAsStateWithLifecycle()
            UpdatesScreen(
                state = updateState,
                onCheckForUpdates = { container.updateManager.checkForUpdates(manual = true) },
                onDownloadUpdate = { container.updateManager.downloadUpdate() },
                onCancelDownload = { container.updateManager.cancelDownload() },
                onInstallUpdate = { container.updateManager.launchInstaller(ctx) },
                onDeleteDownload = { container.updateManager.deleteDownloadedUpdate() },
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = Routes.REPLAY,
            enterTransition = {
                slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { it / 4 } +
                    fadeIn(tween(240, easing = FastOutSlowInEasing))
            },
            exitTransition = { fadeOut(tween(180)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = {
                slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 4 } +
                    fadeOut(tween(180))
            },
        ) {
            val ctx = LocalContext.current
            val container = remember(ctx) { (ctx.applicationContext as SaturnApplication).container }
            val snapshot = remember(container) { container.recommendationBrain.getReplaySnapshot() }
            var resolvedSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
            LaunchedEffect(snapshot.topSongs) {
                resolvedSongs = container.musicRepository.songsByIds(snapshot.topSongs.map { it.songId })
            }
            ReplayScreen(
                snapshot = snapshot,
                resolvedSongs = resolvedSongs,
                onBack = { navController.popBackStack() },
                onPlayTopMix = { songs ->
                    if (songs.isNotEmpty()) playerViewModel.selectSong(songs.first(), songs)
                },
                onSongClick = { song -> playerViewModel.playSongWithRadio(song) },
            )
        }

        composable(
            route = Routes.HISTORY,
            enterTransition = {
                slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { it / 4 } +
                    fadeIn(tween(240, easing = FastOutSlowInEasing))
            },
            exitTransition = { fadeOut(tween(180)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = {
                slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 4 } +
                    fadeOut(tween(180))
            },
        ) {
            val ctx = LocalContext.current
            val container = remember(ctx) { (ctx.applicationContext as SaturnApplication).container }
            val historySongs by remember(container) { container.musicRepository.recentlyPlayed() }
                .collectAsStateWithLifecycle(initialValue = emptyList())
            HistoryScreen(
                songs = historySongs,
                onBack = { navController.popBackStack() },
                onSongClick = { song -> playerViewModel.playSongWithRadio(song) },
                onStartMix = { song -> playerViewModel.startMix(song) },
            )
        }

        composable(
            route = Routes.COLLECTION,
            arguments = listOf(
                navArgument("type") { type = NavType.StringType },
                navArgument("id") { type = NavType.StringType },
            ),
            enterTransition = {
                slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 3 } +
                    fadeIn(tween(240, easing = FastOutSlowInEasing))
            },
            exitTransition = {
                fadeOut(tween(180)) + scaleOut(tween(200), targetScale = 0.97f)
            },
            popEnterTransition = {
                fadeIn(tween(220)) + scaleIn(tween(240), initialScale = 0.97f)
            },
            popExitTransition = {
                slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 3 } +
                    fadeOut(tween(180))
            },
        ) { backStackEntry ->
            val type = backStackEntry.arguments?.getString("type").orEmpty()
            val id = backStackEntry.arguments?.getString("id").orEmpty()
            if (type == "artist") {
                val viewModel: ArtistViewModel = viewModel(
                    key = "artist-$id",
                    factory = ArtistViewModel.factory(id),
                )
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val likedIds by viewModel.likedIds.collectAsStateWithLifecycle()
                ArtistScreen(
                    state = state,
                    likedIds = likedIds,
                    onBack = { navController.popBackStack() },
                    onToggleSubscribe = viewModel::toggleSubscribe,
                    onSongClick = { song, _ -> playerViewModel.playSongWithRadio(song) },
                    onShufflePlay = { songs ->
                        if (songs.isNotEmpty()) playerViewModel.selectSong(songs.first(), songs)
                    },
                    onStartRadio = { song -> playerViewModel.playSongWithRadio(song) },
                    onToggleLike = viewModel::toggleLike,
                    onOpenCollection = { t, cid -> navController.navigate(Routes.collection(t, cid)) },
                    onRetry = viewModel::retry,
                )
            } else {
                val viewModel: CollectionViewModel = viewModel(
                    key = "collection-$type-$id",
                    factory = CollectionViewModel.factory(type, id),
                )
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val likedIds by viewModel.likedIds.collectAsStateWithLifecycle()
                CollectionScreen(
                    type = type,
                    state = state,
                    likedIds = likedIds,
                    onBack = { navController.popBackStack() },
                    onSongClick = { song, queue -> playerViewModel.selectSong(song, queue) },
                    onToggleLike = viewModel::toggleLike,
                    onRetry = viewModel::retry,
                )
            }
        }
    }
}
