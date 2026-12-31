package com.music.saturn.ui.player

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.automirrored.rounded.Comment
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.ThumbUpOffAlt
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import android.view.TextureView
import com.music.bitchord.data.compactCount
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.saturn.backend.UserPlaylist
import com.music.saturn.components.EmptyState
import com.music.saturn.components.MiniEqualizerBars
import com.music.saturn.components.SaturnArtwork
import com.music.saturn.components.SaturnPlayerIcons
import com.music.saturn.components.SaturnCapsule
import com.music.saturn.components.SaturnIconButton
import com.music.saturn.components.SaturnMotion
import com.music.saturn.components.formatDuration
import com.music.saturn.components.formatRemaining
import com.music.saturn.components.pressScale
import com.music.saturn.domain.model.Song
import com.music.saturn.domain.model.SongArtist
import com.music.saturn.player.CommentsUiState
import com.music.saturn.player.LyricsUiState
import com.music.saturn.player.PlayerState
import com.music.saturn.player.RepeatMode
import com.music.saturn.player.SongInfoUiState
import com.music.saturn.settings.ArtworkLayout
import com.music.saturn.settings.AudioQuality
import com.music.saturn.settings.PlaybackSpeedOption
import com.music.saturn.ui.theme.LocalAmbientSurface
import com.music.saturn.ui.theme.LocalDynamicAccent
import com.music.saturn.ui.theme.saturnGlassSource
import com.music.saturn.ui.theme.saturnLiquidGlass
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class PlayerTab(val label: String) { SONG("Song"), UP_NEXT("Up next"), LYRICS("Lyrics") }
private enum class PlayerModal { TIMER, OUTPUT, COMMENTS, INFO, SONG_ACTIONS, SAVE_TO_PLAYLIST }

/**
 * YouTube Music-style Full Screen Player fused with dynamic artwork accent theming:
 * - Inline Song / Up Next (Queue) / Lyrics pill tabs
 * - Crisp HQ 1200px rounded-square cover art over a smooth blurred ambient canvas
 * - Dynamic artwork-colored play button, scrubber, active lyrics, and equalizer
 * - Zero volume bar & 100% transparent status/navigation bars
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullScreenPlayer(
    state: PlayerState,
    lyricsState: LyricsUiState,
    commentsState: CommentsUiState = CommentsUiState(),
    songInfoState: SongInfoUiState = SongInfoUiState(),
    videoPlayer: Player? = null,
    artworkAccent: Color = Color.White,
    isLiked: Boolean,
    likedIds: Set<String> = emptySet(),
    userPlaylists: List<UserPlaylist> = emptyList(),
    quality: AudioQuality,
    artworkLayout: ArtworkLayout = ArtworkLayout.FULL_SCREEN,
    downloadedIds: Set<String> = emptySet(),
    downloadProgressMap: Map<String, Float> = emptyMap(),
    onToggleDownloadSong: (Song) -> Unit = {},
    sleepTimerMinutes: Int?,
    sleepTimerMillisLeft: Long? = null,
    playbackSpeed: PlaybackSpeedOption = PlaybackSpeedOption.NORMAL,
    onPlaybackSpeedChange: (PlaybackSpeedOption) -> Unit = {},
    onCollapse: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    livePositionMs: () -> Long = { state.positionMs },
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleRadio: () -> Unit,
    onSetVideoMode: (Boolean) -> Unit = {},
    onOpenComments: () -> Unit = {},
    onRetryComments: () -> Unit = {},
    onOpenSongInfo: () -> Unit = {},
    onToggleLike: () -> Unit,
    onToggleLikeSong: (Song) -> Unit = { onToggleLike() },
    onPlayNextSong: (Song) -> Unit = {},
    onAddToQueueSong: (Song) -> Unit = {},
    onStartMixSong: (Song) -> Unit = { onToggleRadio() },
    onClearQueue: () -> Unit = {},
    onCreatePlaylist: (String, Song) -> Unit = { _, _ -> },
    onToggleSongInPlaylist: (String, Song) -> Unit = { _, _ -> },
    onOpenCollection: (type: String, id: String) -> Unit = { _, _ -> },
    onSetSleepTimer: (Int?) -> Unit,
    onSelectQueueSong: (Song) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onMoveInQueue: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val song = state.currentSong ?: return
    val context = LocalContext.current
    val accent = LocalDynamicAccent.current
    val ambient = LocalAmbientSurface.current
    val deepBase = remember(ambient) {
        Color(ColorUtils.blendARGB(ambient.toArgbCompat(), 0xFF060608.toInt(), 0.72f))
    }

    var activeTab by remember { mutableStateOf(PlayerTab.SONG) }
    var modal by remember { mutableStateOf<PlayerModal?>(null) }
    var actionTarget by remember { mutableStateOf<Pair<Int?, Song>?>(null) }
    var moreOpen by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val playerHazeState = rememberHazeState()
    val scope = rememberCoroutineScope()

    fun openSongActions(index: Int?, target: Song) {
        actionTarget = index to target
        modal = PlayerModal.SONG_ACTIONS
    }

    fun shareSong(target: Song) {
        val url = target.videoId?.let { "https://music.youtube.com/watch?v=$it" }.orEmpty()
        val text = if (url.isNotBlank()) {
            "${target.title} – ${target.artistName}\n$url"
        } else {
            "${target.title} – ${target.artistName}"
        }
        runCatching {
            context.startActivity(
                Intent.createChooser(
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    },
                    "Share song",
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    // Drag-down gesture to dismiss cleanly from Song view.
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val animatedOffsetY by animateFloatAsState(
        targetValue = dragOffsetY,
        animationSpec = tween(durationMillis = 120),
        label = "ytPlayerDrag",
    )

    // Keep system status & navigation bars 100% transparent with light icons over the dark player.
    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(view) {
            val window = (view.context as? Activity)?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            val prevLightStatus = controller?.isAppearanceLightStatusBars
            val prevLightNav = controller?.isAppearanceLightNavigationBars
            controller?.isAppearanceLightStatusBars = false
            controller?.isAppearanceLightNavigationBars = false
            if (window != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
            onDispose {
                if (prevLightStatus != null) controller.isAppearanceLightStatusBars = prevLightStatus
                if (prevLightNav != null) controller.isAppearanceLightNavigationBars = prevLightNav
            }
        }
    }

    fun closeModal() {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) modal = null
        }
    }

    BackHandler {
        if (activeTab != PlayerTab.SONG) activeTab = PlayerTab.SONG else onCollapse()
    }

    val durationSeconds = state.durationSeconds.coerceAtLeast(0).takeIf { it > 0 }
        ?: song.durationSeconds.coerceAtLeast(0)
    val elapsedSeconds = (state.positionMs / 1000L).toInt().coerceIn(0, durationSeconds)
    val progress = if (durationSeconds > 0) elapsedSeconds.toFloat() / durationSeconds else 0f

    // Live video-reactive backdrop palette & natural video aspect ratio (16:9 default).
    var liveVideoPalette by remember(song.id) { mutableStateOf<VideoFramePalette?>(null) }
    var videoAspectRatio by remember(song.id) { mutableFloatStateOf(16f / 9f) }
    LaunchedEffect(state.isVideoMode, state.videoError) {
        if (!state.isVideoMode || state.videoError != null) {
            liveVideoPalette = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .offset { IntOffset(0, animatedOffsetY.roundToInt().coerceAtLeast(0)) }
            .clipToBounds()
            .background(deepBase)
            .pointerInput(activeTab) {
                if (activeTab == PlayerTab.SONG) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dragOffsetY > 180f) onCollapse()
                            dragOffsetY = 0f
                        },
                        onDragCancel = { dragOffsetY = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            if (dragAmount > 0 || dragOffsetY > 0f) {
                                dragOffsetY = (dragOffsetY + dragAmount).coerceAtLeast(0f)
                            }
                        },
                    )
                }
            },
    ) {
        // BitChord true-artwork 6×6 bilinear mesh backdrop + full-bleed art, registered as
        // the live Haze backdrop source for floating Liquid Glass controls in the player.
        // When Video mode is active, dynamically shift the ENTIRE background using live sampled video frame colors!
        val isPlayerLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE
        Box(
            modifier = Modifier
                .fillMaxSize()
                .saturnGlassSource(playerHazeState),
        ) {
        val activeVideoPalette = liveVideoPalette
        if (state.isVideoMode && activeVideoPalette != null) {
            LiveVideoGradientBackdrop(
                palette = activeVideoPalette,
                isPlaying = state.isPlaying,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (activeTab != PlayerTab.LYRICS && !isPlayerLandscape) {
            SaturnArtworkBackdrop(
                artworkUrl = song.artworkUrl,
                artworkRes = song.artworkRes,
                fallbackColor = deepBase,
                modifier = Modifier.fillMaxSize(),
            )
            val cfBackdropTarget = state.crossfadeTargetSong
            val cfBackdropAlpha = state.crossfadeProgress.coerceIn(0f, 1f)
            if (cfBackdropTarget != null && cfBackdropAlpha > 0.005f) {
                SaturnArtworkBackdrop(
                    artworkUrl = cfBackdropTarget.artworkUrl,
                    artworkRes = cfBackdropTarget.artworkRes,
                    fallbackColor = deepBase,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = cfBackdropAlpha },
                )
            }
        } else {
            // 100% edge-to-edge Animated Dynamic artwork-color gradient
            // (drifting silky color orbs behind status bar, drag handle & nav bar — zero artwork photo bleed!).
            AnimatedLyricsGradientBackdrop(
                accent = artworkAccent,
                isPlaying = state.isPlaying,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // True seamless full-bleed artwork melt in Audio + Portrait FULL_SCREEN mode only.
        // In Video mode, the crisp full-width rectangular 16:9 video frame renders cleanly above controls
        // over the live video-reactive gradient backdrop!
        androidx.compose.animation.AnimatedVisibility(
            visible = activeTab == PlayerTab.SONG && artworkLayout == ArtworkLayout.FULL_SCREEN && !isPlayerLandscape && !state.isVideoMode,
            enter = fadeIn(tween(320)),
            exit = fadeOut(tween(240)),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val mediaHeight = maxHeight * 0.72f
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(mediaHeight)
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0.00f to Color.Black,
                                    0.46f to Color.Black,
                                    0.64f to Color.Black.copy(alpha = 0.72f),
                                    0.80f to Color.Black.copy(alpha = 0.28f),
                                    0.93f to Color.Black.copy(alpha = 0.06f),
                                    1.00f to Color.Transparent,
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                        },
                ) {
                    run {
                        AnimatedContent(
                            targetState = song,
                            contentKey = { it.id },
                            transitionSpec = {
                                if (targetState.id == state.lastCrossfadedSongId) {
                                    androidx.compose.animation.EnterTransition.None togetherWith
                                        androidx.compose.animation.ExitTransition.None
                                } else {
                                    (fadeIn(tween(460)) + scaleIn(initialScale = 1.035f, animationSpec = tween(500))) togetherWith
                                        (fadeOut(tween(360)) + scaleOut(targetScale = 0.985f, animationSpec = tween(360)))
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                            label = "appleFullBleedArt",
                        ) { displayed ->
                            SaturnArtwork(
                                artworkRes = displayed.artworkRes,
                                artworkUrl = displayed.artworkUrl,
                                contentDescription = displayed.title,
                                shape = RoundedCornerShape(0.dp),
                                contentScale = ContentScale.Crop,
                                largeFallback = true,
                                highQuality = true,
                                showFallbackIcon = false,
                                crossfadeMillis = 0,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        // Live artwork crossfade synced 1:1 with audio Crossfade volume automation.
                        val cfTarget = state.crossfadeTargetSong
                        val cfAlpha = state.crossfadeProgress.coerceIn(0f, 1f)
                        if (cfTarget != null && cfAlpha > 0.005f) {
                            SaturnArtwork(
                                artworkRes = cfTarget.artworkRes,
                                artworkUrl = cfTarget.artworkUrl,
                                contentDescription = cfTarget.title,
                                shape = RoundedCornerShape(0.dp),
                                contentScale = ContentScale.Crop,
                                largeFallback = true,
                                highQuality = true,
                                showFallbackIcon = false,
                                crossfadeMillis = 0,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { alpha = cfAlpha },
                            )
                        }
                    }
                }
            }
        }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Pure Apple Music top handle pill across Song, Queue & Lyrics (tap to return or collapse).
            // Clean Apple Music–inspired monochrome Song / Video toggle at the top (no drag handle bar above it!).
            if (activeTab == PlayerTab.SONG && !song.isLocal && !song.videoId.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (isPlayerLandscape) 6.dp else 12.dp, bottom = if (isPlayerLandscape) 2.dp else 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    YtSongVideoIconToggle(
                        isVideoMode = state.isVideoMode,
                        accent = Color.White,
                        hazeState = playerHazeState,
                        onSelect = onSetVideoMode,
                    )
                }
            } else {
                Spacer(Modifier.height(if (isPlayerLandscape) 6.dp else 10.dp))
            }

            // Live Sleep Timer countdown pill — high-contrast dark frosted surface so it stays
            // razor-sharp over both dark and bright full-bleed album artwork.
            androidx.compose.animation.AnimatedVisibility(
                visible = sleepTimerMillisLeft != null && sleepTimerMillisLeft > 0L && activeTab == PlayerTab.SONG,
                enter = fadeIn(tween(240)) + scaleIn(
                    animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.80f, stiffness = 360f),
                    initialScale = 0.88f,
                ),
                exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.90f),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                val activeMs = sleepTimerMillisLeft ?: 0L
                val timerInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .padding(top = 2.dp, bottom = 8.dp)
                        .pressScale(timerInteraction, 0.94f)
                        .saturnLiquidGlass(
                            shape = CircleShape,
                            elevation = 10.dp,
                            darkModeOverride = true,
                            tintAlphaDark = 0.50f,
                            solidDarkColor = Color.Black.copy(alpha = 0.56f),
                            hazeStateOverride = playerHazeState,
                        )
                        .clickable(
                            interactionSource = timerInteraction,
                            indication = ripple(bounded = true),
                            role = Role.Button,
                            onClick = { modal = PlayerModal.TIMER },
                        )
                        .padding(horizontal = 13.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bedtime,
                        contentDescription = "Sleep Timer active",
                        tint = Color.White,
                        modifier = Modifier.size(13.5.dp),
                    )
                    Text(
                        text = formatSleepCountdown(activeMs),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.25.sp,
                        style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                        color = Color.White,
                    )
                }
            }

            // Main animated content area: Song / Up Next Queue / Lyrics!
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    val forward = targetState.ordinal > initialState.ordinal
                    (slideInHorizontally(SaturnMotion.ExpressiveIntOffset) { if (forward) it / 5 else -it / 5 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(SaturnMotion.ExpressiveIntOffset) { if (forward) -it / 5 else it / 5 } + fadeOut(tween(180)))
                },
                modifier = Modifier.weight(1f),
                label = "playerTabSwitch",
            ) { tab ->
                when (tab) {
                    PlayerTab.SONG -> if (isPlayerLandscape) {
                        // True Apple Music iPad/macOS Landscape Full Player:
                        // Left: artwork + title/artist + seek + transport + dock
                        // Right: DIRECT live silky lyrics flowing full-height with NO duplicate header!
                        val latestPlaying by androidx.compose.runtime.rememberUpdatedState(state.isPlaying)
                        val latestToggle by androidx.compose.runtime.rememberUpdatedState(onTogglePlay)
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LandscapePlayerLeftPane(
                                song = song,
                                state = state,
                                videoPlayer = videoPlayer,
                                playerHazeState = playerHazeState,
                                isLiked = isLiked,
                                elapsedSeconds = elapsedSeconds,
                                durationSeconds = durationSeconds,
                                progress = progress,
                                onToggleLike = onToggleLike,
                                onTogglePlay = onTogglePlay,
                                onNext = onNext,
                                onPrevious = onPrevious,
                                onSeek = onSeek,
                                onSetVideoMode = onSetVideoMode,
                                onOpenAlbum = { albumId ->
                                    onCollapse()
                                    onOpenCollection("album", albumId)
                                },
                                onOpenArtist = { artistId ->
                                    onCollapse()
                                    onOpenCollection("artist", artistId)
                                },
                                onOpenUpNext = { activeTab = PlayerTab.UP_NEXT },
                                onOpenOutput = { modal = PlayerModal.OUTPUT },
                                onOpenMore = { openSongActions(state.currentIndex, song) },
                                videoAspectRatio = videoAspectRatio,
                                onVideoAspectRatio = { ratio -> videoAspectRatio = ratio },
                                onVideoPalette = { pal -> liveVideoPalette = pal },
                                modifier = Modifier
                                    .weight(0.42f)
                                    .fillMaxHeight(),
                            )
                            SaturnLyricsPanel(
                                song = song,
                                lyricsState = lyricsState,
                                positionMs = state.positionMs,
                                livePositionMs = livePositionMs,
                                isPlaying = state.isPlaying,
                                isBuffering = state.isBuffering,
                                playbackSpeed = state.speed,
                                songDurationMs = state.durationMs.takeIf { it > 0L } ?: (song.durationSeconds * 1000L),
                                accent = accent,
                                artworkColor = artworkAccent,
                                showHeader = false,
                                onSeek = onSeek,
                                onPausePlayback = { if (latestPlaying) latestToggle() },
                                onResumePlayback = { if (!latestPlaying) latestToggle() },
                                modifier = Modifier
                                    .weight(0.58f)
                                    .fillMaxHeight(),
                            )
                        }
                    } else YtNowPlayingContent(
                        song = song,
                        state = state,
                        songInfoState = songInfoState,
                        videoPlayer = videoPlayer,
                        playerHazeState = playerHazeState,
                        quality = quality,
                        artworkLayout = artworkLayout,
                        videoAspectRatio = videoAspectRatio,
                        onVideoAspectRatio = { ratio -> videoAspectRatio = ratio },
                        onVideoPalette = { pal -> liveVideoPalette = pal },
                        sleepTimerMinutes = sleepTimerMinutes,
                        isLiked = isLiked,
                        accent = accent,
                        elapsedSeconds = elapsedSeconds,
                        durationSeconds = durationSeconds,
                        progress = progress,
                        onToggleLike = onToggleLike,
                        onTogglePlay = onTogglePlay,
                        onNext = onNext,
                        onPrevious = onPrevious,
                        onSeek = onSeek,
                        onToggleShuffle = onToggleShuffle,
                        onCycleRepeat = onCycleRepeat,
                        onToggleRadio = onToggleRadio,
                        onSetVideoMode = onSetVideoMode,
                        onOpenAlbum = { albumId ->
                            onCollapse()
                            onOpenCollection("album", albumId)
                        },
                        onOpenArtist = { artistId ->
                            onCollapse()
                            onOpenCollection("artist", artistId)
                        },
                        onOpenComments = {
                            onOpenComments()
                            modal = PlayerModal.COMMENTS
                        },
                        onOpenInfo = {
                            onOpenSongInfo()
                            modal = PlayerModal.INFO
                        },
                        onOpenUpNext = { activeTab = PlayerTab.UP_NEXT },
                        onOpenLyrics = { activeTab = PlayerTab.LYRICS },
                        onOpenTimer = { modal = PlayerModal.TIMER },
                        onOpenOutput = { modal = PlayerModal.OUTPUT },
                        onOpenSaveToPlaylist = {
                            actionTarget = state.currentIndex to song
                            modal = PlayerModal.SAVE_TO_PLAYLIST
                        },
                        onOpenMore = { openSongActions(state.currentIndex, song) },
                        onShare = { shareSong(song) },
                    )
                    PlayerTab.UP_NEXT -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        YtQueueView(
                            song = song,
                            state = state,
                            isLiked = isLiked,
                            elapsedSeconds = elapsedSeconds,
                            durationSeconds = durationSeconds,
                            progress = progress,
                            accent = Color.White,
                            onToggleLike = onToggleLike,
                            onTogglePlay = onTogglePlay,
                            onNext = onNext,
                            onPrevious = onPrevious,
                            onSeek = onSeek,
                            onSelectSong = onSelectQueueSong,
                            onRemove = onRemoveFromQueue,
                            onMove = onMoveInQueue,
                            onOpenSongActions = { idx, target -> openSongActions(idx, target) },
                            onToggleRadio = onToggleRadio,
                            onToggleShuffle = onToggleShuffle,
                            onCycleRepeat = onCycleRepeat,
                            onClearQueue = onClearQueue,
                            onOpenLyrics = { activeTab = PlayerTab.LYRICS },
                            onOpenOutput = { modal = PlayerModal.OUTPUT },
                            onCloseQueue = { activeTab = PlayerTab.SONG },
                        )
                    }
                    PlayerTab.LYRICS -> {
                        val latestPlaying by androidx.compose.runtime.rememberUpdatedState(state.isPlaying)
                        val latestToggle by androidx.compose.runtime.rememberUpdatedState(onTogglePlay)
                        if (isPlayerLandscape) {
                            // Apple Music iPad-style two-pane Lyrics: left artwork + compact transport, right full silky lyrics!
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 24.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(0.38f)
                                        .fillMaxHeight()
                                        .padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .widthIn(max = 260.dp)
                                            .aspectRatio(1f)
                                            .shadow(22.dp, RoundedCornerShape(18.dp), ambientColor = Color.Black, spotColor = Color.Black)
                                            .clip(RoundedCornerShape(18.dp))
                                            .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                                            .clickable(role = Role.Button) { activeTab = PlayerTab.SONG },
                                    ) {
                                        SaturnArtwork(
                                            artworkRes = song.artworkRes,
                                            artworkUrl = song.artworkUrl,
                                            contentDescription = song.title,
                                            shape = RoundedCornerShape(18.dp),
                                            contentScale = ContentScale.Crop,
                                            largeFallback = true,
                                            highQuality = true,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    Spacer(Modifier.height(14.dp))
                                    Text(
                                        text = song.title,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = song.artistName,
                                        fontSize = 13.5.sp,
                                        color = Color.White.copy(alpha = 0.72f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        SaturnIconButton(
                                            icon = SaturnPlayerIcons.SkipPrevious,
                                            contentDescription = "Previous",
                                            onClick = onPrevious,
                                            tint = Color.White,
                                            size = 42.dp,
                                            iconSize = 26.dp,
                                        )
                                        SaturnIconButton(
                                            icon = if (state.isPlaying) SaturnPlayerIcons.Pause else SaturnPlayerIcons.Play,
                                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                                            onClick = onTogglePlay,
                                            tint = Color.White,
                                            size = 48.dp,
                                            iconSize = 32.dp,
                                        )
                                        SaturnIconButton(
                                            icon = SaturnPlayerIcons.SkipNext,
                                            contentDescription = "Next",
                                            onClick = onNext,
                                            tint = Color.White,
                                            size = 42.dp,
                                            iconSize = 26.dp,
                                        )
                                    }
                                }
                                SaturnLyricsPanel(
                                    song = song,
                                    lyricsState = lyricsState,
                                    positionMs = state.positionMs,
                                    livePositionMs = livePositionMs,
                                    isPlaying = state.isPlaying,
                                    isBuffering = state.isBuffering,
                                    playbackSpeed = state.speed,
                                    songDurationMs = state.durationMs.takeIf { it > 0L } ?: (song.durationSeconds * 1000L),
                                    accent = accent,
                                    artworkColor = artworkAccent,
                                    showHeader = false,
                                    onSeek = onSeek,
                                    onPausePlayback = { if (latestPlaying) latestToggle() },
                                    onResumePlayback = { if (!latestPlaying) latestToggle() },
                                    modifier = Modifier.weight(0.62f).fillMaxHeight(),
                                )
                            }
                        } else {
                            SaturnLyricsPanel(
                                song = song,
                                lyricsState = lyricsState,
                                positionMs = state.positionMs,
                                livePositionMs = livePositionMs,
                                isPlaying = state.isPlaying,
                                isBuffering = state.isBuffering,
                                playbackSpeed = state.speed,
                                songDurationMs = state.durationMs.takeIf { it > 0L } ?: (song.durationSeconds * 1000L),
                                accent = accent,
                                artworkColor = artworkAccent,
                                onSeek = onSeek,
                                onPausePlayback = { if (latestPlaying) latestToggle() },
                                onResumePlayback = { if (!latestPlaying) latestToggle() },
                            )
                        }
                    }
                }
            }
        }

        if (modal != null) {
            val isInfoModal = modal == PlayerModal.INFO
            val themeIsDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            val sheetContainer = if (isInfoModal) {
                if (themeIsDark) MaterialTheme.colorScheme.background else Color(0xFFF2F2F7)
            } else {
                // Keep all player control sheets dark Apple Music style so white text stays
                // razor-sharp even when the app is in Light Mode!
                if (themeIsDark) MaterialTheme.colorScheme.surfaceContainer else Color(0xFF141418)
            }
            val sheetContent = if (isInfoModal && !themeIsDark) Color(0xFF000000) else Color.White
            ModalBottomSheet(
                onDismissRequest = { closeModal() },
                sheetState = sheetState,
                containerColor = sheetContainer,
                contentColor = sheetContent,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                scrimColor = Color.Black.copy(alpha = 0.55f),
            ) {
                when (modal) {
                    PlayerModal.TIMER -> TimerSheetContent(
                        selectedMinutes = sleepTimerMinutes,
                        millisLeft = sleepTimerMillisLeft,
                        onSelect = { minutes ->
                            onSetSleepTimer(minutes)
                            closeModal()
                        },
                    )
                    PlayerModal.COMMENTS -> CommentsSheetContent(
                        song = song,
                        commentsState = commentsState,
                        accent = accent,
                        onRetry = onRetryComments,
                    )
                    PlayerModal.INFO -> SongInfoSheetContent(
                        song = song,
                        infoState = songInfoState,
                        state = state,
                        quality = quality,
                        accent = accent,
                        canViewArtist = song.artistId.isNotBlank() || song.artists.any { it.id.isNotBlank() },
                        canViewAlbum = song.albumId.isNotBlank() &&
                            !song.albumTitle.equals("Single", ignoreCase = true),
                        onShare = { shareSong(song) },
                        onViewArtist = {
                            val targetId = song.artists.firstOrNull { it.id.isNotBlank() }?.id ?: song.artistId
                            if (targetId.isNotBlank()) {
                                closeModal()
                                onCollapse()
                                onOpenCollection("artist", targetId)
                            }
                        },
                        onViewAlbum = {
                            if (song.albumId.isNotBlank()) {
                                closeModal()
                                onCollapse()
                                onOpenCollection("album", song.albumId)
                            }
                        },
                        onOpenBluetooth = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        },
                    )
                    PlayerModal.OUTPUT -> OutputSheetContent(
                        state = state,
                        quality = quality,
                        accent = accent,
                        onOpenOutputSwitcher = {
                            val openedPanel = runCatching {
                                val panelIntent = Intent("com.android.settings.panel.action.MEDIA_OUTPUT")
                                    .putExtra("com.android.settings.panel.extra.PACKAGE_NAME", context.packageName)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(panelIntent)
                            }.isSuccess
                            if (!openedPanel) {
                                val openedSysUi = runCatching {
                                    val transferIntent = Intent("android.media.action.MEDIA_OUTPUT_TRANSFER")
                                        .putExtra("com.android.settings.panel.extra.PACKAGE_NAME", context.packageName)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    context.startActivity(transferIntent)
                                }.isSuccess
                                if (!openedSysUi) {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }
                            }
                        },
                        onOpenBluetooth = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        },
                    )
                    PlayerModal.SONG_ACTIONS -> {
                        val (targetIdx, targetSong) = actionTarget ?: (state.currentIndex to song)
                        val targetLiked = targetSong.id in likedIds || (targetSong.id == song.id && isLiked)
                        val canAlbum = targetSong.albumId.isNotBlank() &&
                            targetSong.albumId != "ytsingle" &&
                            !targetSong.albumId.startsWith("ytart:")
                        val canArtist = targetSong.artistId.isNotBlank() || targetSong.artistName.isNotBlank()
                        SongActionsSheetContent(
                            song = targetSong,
                            isLiked = targetLiked,
                            accent = accent,
                            canGoToAlbum = canAlbum,
                            canGoToArtist = canArtist,
                            showRemoveFromQueue = targetIdx != null,
                            onDismiss = { closeModal() },
                            onToggleLike = { onToggleLikeSong(targetSong) },
                            onPlayNext = {
                                onPlayNextSong(targetSong)
                                closeModal()
                            },
                            onOpenSaveToPlaylist = {
                                modal = PlayerModal.SAVE_TO_PLAYLIST
                            },
                            onShare = {
                                shareSong(targetSong)
                                closeModal()
                            },
                            onStartMix = {
                                onStartMixSong(targetSong)
                                closeModal()
                            },
                            onAddToQueue = {
                                onAddToQueueSong(targetSong)
                                closeModal()
                            },
                            onGoToAlbum = {
                                closeModal()
                                onCollapse()
                                onOpenCollection("album", targetSong.albumId)
                            },
                            onGoToArtist = {
                                closeModal()
                                onCollapse()
                                onOpenCollection("artist", targetSong.artistId)
                            },
                            onOpenOutput = { modal = PlayerModal.OUTPUT },
                            onRemoveFromQueue = {
                                targetIdx?.let { onRemoveFromQueue(it) }
                                closeModal()
                            },
                            onDismissQueue = {
                                closeModal()
                                onClearQueue()
                            },
                            sleepTimerMinutes = sleepTimerMinutes,
                            sleepTimerMillisLeft = sleepTimerMillisLeft,
                            onOpenSleepTimer = { modal = PlayerModal.TIMER },
                            playbackSpeed = playbackSpeed,
                            onPlaybackSpeedChange = onPlaybackSpeedChange,
                            isDownloaded = targetSong.id in downloadedIds,
                            downloadProgress = downloadProgressMap[targetSong.id],
                            onDownloadToggle = if (!targetSong.isLocal && !targetSong.videoId.isNullOrBlank()) {
                                {
                                    onToggleDownloadSong(targetSong)
                                    closeModal()
                                }
                            } else null,
                        )
                    }
                    PlayerModal.SAVE_TO_PLAYLIST -> {
                        val (_, targetSong) = actionTarget ?: (state.currentIndex to song)
                        val targetLiked = targetSong.id in likedIds || (targetSong.id == song.id && isLiked)
                        SaveToPlaylistSheetContent(
                            song = targetSong,
                            isLiked = targetLiked,
                            likedCount = likedIds.size,
                            playlists = userPlaylists,
                            accent = accent,
                            ambient = ambient,
                            onDismiss = { closeModal() },
                            onToggleLike = { onToggleLikeSong(targetSong) },
                            onTogglePlaylist = { plId -> onToggleSongInPlaylist(plId, targetSong) },
                            onCreatePlaylist = { title -> onCreatePlaylist(title, targetSong) },
                        )
                    }
                    null -> Unit
                }
            }
        }
    }
}

@Composable
private fun PlayerModePill(
    selected: PlayerTab,
    accent: Color,
    onSelect: (PlayerTab) -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .widthIn(max = 264.dp)
            .fillMaxWidth()
            .height(36.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.12f))
            .padding(3.dp),
    ) {
        val tabW = maxWidth / PlayerTab.entries.size
        val offset by animateDpAsState(
            targetValue = tabW * selected.ordinal,
            animationSpec = SaturnMotion.ExpressiveDp,
            label = "playerPillSlide",
        )
        Box(
            modifier = Modifier
                .offset(x = offset)
                .width(tabW)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.92f)),
        )
        Row(modifier = Modifier.fillMaxSize()) {
            PlayerTab.entries.forEach { tab ->
                val isSelected = tab == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                        ) { onSelect(tab) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tab.label,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun YtNowPlayingContent(
    song: Song,
    state: PlayerState,
    songInfoState: SongInfoUiState,
    videoPlayer: Player?,
    playerHazeState: HazeState,
    quality: AudioQuality,
    artworkLayout: ArtworkLayout,
    videoAspectRatio: Float = 16f / 9f,
    onVideoAspectRatio: (Float) -> Unit = {},
    onVideoPalette: (VideoFramePalette) -> Unit = {},
    sleepTimerMinutes: Int?,
    isLiked: Boolean,
    accent: Color,
    elapsedSeconds: Int,
    durationSeconds: Int,
    progress: Float,
    onToggleLike: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleRadio: () -> Unit,
    onSetVideoMode: (Boolean) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenComments: () -> Unit,
    onOpenInfo: () -> Unit,
    onOpenUpNext: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenTimer: () -> Unit,
    onOpenOutput: () -> Unit,
    onOpenSaveToPlaylist: () -> Unit,
    onOpenMore: () -> Unit,
    onShare: () -> Unit,
) {
    val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
        android.content.res.Configuration.ORIENTATION_LANDSCAPE

    val artworkBlock: @Composable (Modifier) -> Unit = { boxMod ->
        val playScale by animateFloatAsState(
            targetValue = if (state.isPlaying) 1.0f else 0.94f,
            animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.78f, stiffness = 280f),
            label = "squareArtPlayScale",
        )
        val showVideoSurface = state.isVideoMode && videoPlayer != null && state.videoError == null
        val targetRatio = if (showVideoSurface) videoAspectRatio.coerceIn(0.65f, 2.35f) else 1f
        val animatedRatio by animateFloatAsState(
            targetValue = targetRatio,
            animationSpec = tween(durationMillis = 320, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            label = "mediaAspectRatio",
        )
        val cornerRadius = if (showVideoSurface) 14.dp else 18.dp
        Box(
            modifier = boxMod
                .aspectRatio(animatedRatio)
                .graphicsLayer {
                    scaleX = if (showVideoSurface) 1f else playScale
                    scaleY = if (showVideoSurface) 1f else playScale
                }
                .shadow(
                    elevation = 24.dp,
                    shape = RoundedCornerShape(cornerRadius),
                    ambientColor = Color.Black.copy(alpha = 0.65f),
                    spotColor = Color.Black.copy(alpha = 0.70f),
                )
                .clip(RoundedCornerShape(cornerRadius))
                .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(cornerRadius)),
            contentAlignment = Alignment.Center,
        ) {
            if (showVideoSurface) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    FullBleedVideoSurface(
                        player = videoPlayer,
                        songId = song.id,
                        fitInside = true,
                        isPlaying = state.isPlaying,
                        onVideoAspectRatio = onVideoAspectRatio,
                        onVideoPalette = onVideoPalette,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (state.isVideoLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(30.dp),
                                )
                                Spacer(Modifier.height(8.dp))
                                Text("Finding video…", fontSize = 12.sp, color = Color.White.copy(alpha = 0.85f))
                            }
                        }
                    }
                }
            } else {
                AnimatedContent(
                    targetState = song,
                    contentKey = { it.id },
                    transitionSpec = {
                        if (targetState.id == state.lastCrossfadedSongId) {
                            androidx.compose.animation.EnterTransition.None togetherWith
                                androidx.compose.animation.ExitTransition.None
                        } else {
                            (fadeIn(tween(400)) + scaleIn(initialScale = 1.04f, animationSpec = tween(420))) togetherWith
                                (fadeOut(tween(300)) + scaleOut(targetScale = 0.97f, animationSpec = tween(300)))
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    label = "squareAlbumArt",
                ) { displayed ->
                    SaturnArtwork(
                        artworkRes = displayed.artworkRes,
                        artworkUrl = displayed.artworkUrl,
                        contentDescription = displayed.title,
                        shape = RoundedCornerShape(18.dp),
                        contentScale = ContentScale.Crop,
                        largeFallback = true,
                        highQuality = true,
                        showFallbackIcon = false,
                        crossfadeMillis = 0,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                val cfTarget = state.crossfadeTargetSong
                val cfAlpha = state.crossfadeProgress.coerceIn(0f, 1f)
                if (cfTarget != null && cfAlpha > 0.005f) {
                    SaturnArtwork(
                        artworkRes = cfTarget.artworkRes,
                        artworkUrl = cfTarget.artworkUrl,
                        contentDescription = cfTarget.title,
                        shape = RoundedCornerShape(18.dp),
                        contentScale = ContentScale.Crop,
                        largeFallback = true,
                        highQuality = true,
                        showFallbackIcon = false,
                        crossfadeMillis = 0,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = cfAlpha },
                    )
                }
                // Graceful fallback pill over crisp album artwork when no music video exists
                // (keeps Video preference ON for the next track in the queue!).
                if (state.isVideoMode && state.videoError != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.62f))
                            .border(0.6.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "No video · Playing audio",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.90f),
                        )
                    }
                }
            }
        }
    }

    val controlsBlock: @Composable (Modifier) -> Unit = { ctrlMod ->
    Column(
        modifier = ctrlMod,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = if (isLandscape) Arrangement.Center else Arrangement.Top,
    ) {

        // Apple Music / BitChord song title, clickable artists (2-3+), frosted Star & ••• discs.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val canOpenAlbum = song.albumId.isNotBlank() &&
                    song.albumId != "ytsingle" &&
                    !song.albumId.startsWith("ytart:")
                Text(
                    text = song.title,
                    fontSize = 22.sp,
                    lineHeight = 27.sp,
                    letterSpacing = (-0.3).sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .basicMarquee(
                            iterations = Int.MAX_VALUE,
                            initialDelayMillis = 1200,
                            repeatDelayMillis = 1600,
                            velocity = 34.dp,
                        )
                        .clickable(
                            enabled = canOpenAlbum,
                            role = Role.Button,
                            onClick = { onOpenAlbum(song.albumId) },
                        ),
                )
                Spacer(Modifier.height(2.dp))
                val creditedArtists = remember(song.id, song.artists, song.artistName, song.artistId) {
                    resolveCreditedArtists(song)
                }
                val artistScroll = rememberScrollState()
                LaunchedEffect(song.id, creditedArtists) {
                    artistScroll.scrollTo(0)
                    kotlinx.coroutines.delay(1400L)
                    while (artistScroll.maxValue > 0) {
                        val dur = (artistScroll.maxValue * 18).coerceIn(1800, 10_000)
                        artistScroll.animateScrollTo(
                            artistScroll.maxValue,
                            animationSpec = tween(durationMillis = dur, easing = androidx.compose.animation.core.LinearEasing),
                        )
                        kotlinx.coroutines.delay(1400L)
                        artistScroll.animateScrollTo(
                            0,
                            animationSpec = tween(durationMillis = (dur * 0.7f).toInt().coerceAtLeast(1200), easing = androidx.compose.animation.core.LinearEasing),
                        )
                        kotlinx.coroutines.delay(1600L)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .horizontalScroll(artistScroll),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    creditedArtists.forEachIndexed { idx, artist ->
                        Text(
                            text = artist.name,
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.Normal,
                            color = Color.White.copy(alpha = 0.74f),
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .clickable(role = Role.Button) {
                                    onOpenArtist(artist.id)
                                },
                        )
                        if (idx < creditedArtists.lastIndex) {
                            Text(
                                text = ", ",
                                fontSize = 16.5.sp,
                                color = Color.White.copy(alpha = 0.50f),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            // Frosted circular Star (Favorite) disc — straight from BitChord / Apple Music.
            val starInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .pressScale(starInteraction, 0.86f)
                    .saturnLiquidGlass(
                        shape = CircleShape,
                        elevation = 6.dp,
                        darkModeOverride = true,
                        tintAlphaDark = 0.28f,
                        solidDarkColor = Color.White.copy(alpha = 0.16f),
                        hazeStateOverride = playerHazeState,
                    )
                    .clickable(
                        interactionSource = starInteraction,
                        indication = ripple(bounded = true),
                        role = Role.Button,
                        onClick = onToggleLike,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isLiked) SaturnPlayerIcons.StarFilled else SaturnPlayerIcons.Star,
                    contentDescription = if (isLiked) "Unfavorite" else "Favorite",
                    tint = Color.White,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            // Frosted circular ••• More disc.
            val moreInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .pressScale(moreInteraction, 0.86f)
                    .saturnLiquidGlass(
                        shape = CircleShape,
                        elevation = 6.dp,
                        darkModeOverride = true,
                        tintAlphaDark = 0.28f,
                        solidDarkColor = Color.White.copy(alpha = 0.16f),
                        hazeStateOverride = playerHazeState,
                    )
                    .clickable(
                        interactionSource = moreInteraction,
                        indication = ripple(bounded = true),
                        role = Role.Button,
                        onClick = onOpenMore,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SaturnPlayerIcons.MoreHoriz,
                    contentDescription = "More options",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        // BitChord ThinSlider progress bar (sleek hairline bar that thickens while scrubbing, no dot!)
        Column(modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp)) {
            BitChordThinSlider(
                value = progress,
                onSeekFraction = { fraction -> onSeek((fraction * durationSeconds * 1000L).toLong()) },
            )
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = formatDuration(elapsedSeconds),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.2.sp,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                    color = Color.White.copy(alpha = 0.72f),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = formatRemaining(durationSeconds - elapsedSeconds),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.2.sp,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                    color = Color.White.copy(alpha = 0.72f),
                )
            }
        }

        Spacer(Modifier.height(26.dp))

        // Pure Apple Music / BitChord 3-button transport with exact BitChord glyphs.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 320.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SaturnIconButton(
                icon = SaturnPlayerIcons.SkipPrevious,
                contentDescription = "Previous",
                onClick = onPrevious,
                tint = Color.White,
                size = 64.dp,
                iconSize = 40.dp,
            )
            val playInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(74.dp)
                    .pressScale(playInteraction, 0.88f)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = playInteraction,
                        indication = ripple(bounded = false, radius = 42.dp),
                        role = Role.Button,
                        onClick = onTogglePlay,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (state.isBuffering && !state.isPlaying) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(34.dp),
                    )
                } else {
                    AnimatedContent(
                        targetState = state.isPlaying,
                        transitionSpec = {
                            (scaleIn(SaturnMotion.ExpressiveFloat, 0.65f) + fadeIn()) togetherWith
                                (scaleOut(SaturnMotion.SnappyFloat, 0.65f) + fadeOut())
                        },
                        label = "bcFullPlayPause",
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) SaturnPlayerIcons.Pause else SaturnPlayerIcons.Play,
                            contentDescription = if (playing) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(50.dp),
                        )
                    }
                }
            }
            SaturnIconButton(
                icon = SaturnPlayerIcons.SkipNext,
                contentDescription = "Next",
                onClick = onNext,
                tint = Color.White,
                size = 64.dp,
                iconSize = 40.dp,
            )
        }

        Spacer(Modifier.height(34.dp))

        // Authentic Apple Music bottom 3-icon dock: Lyrics · AirPlay (Audio Output) · Queue
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .padding(bottom = 22.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SaturnIconButton(
                icon = SaturnPlayerIcons.LyricsQuote,
                contentDescription = "Lyrics",
                onClick = onOpenLyrics,
                tint = Color.White.copy(alpha = 0.74f),
                size = 48.dp,
                iconSize = 24.dp,
            )
            SaturnIconButton(
                icon = SaturnPlayerIcons.AirPlay,
                contentDescription = "Audio output",
                onClick = onOpenOutput,
                tint = Color.White.copy(alpha = 0.74f),
                size = 48.dp,
                iconSize = 25.dp,
            )
            SaturnIconButton(
                icon = SaturnPlayerIcons.Queue,
                contentDescription = "Queue",
                onClick = onOpenUpNext,
                tint = Color.White.copy(alpha = 0.74f),
                size = 48.dp,
                iconSize = 24.dp,
            )
        }
    }
    }

    if (isLandscape) {
        // Two-pane Apple Music / iPadOS landscape Now Playing layout!
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .weight(0.46f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                artworkBlock(
                    Modifier
                        .fillMaxHeight(0.84f)
                        .widthIn(max = 360.dp),
                )
            }
            controlsBlock(
                Modifier
                    .weight(0.54f)
                    .fillMaxHeight()
                    .padding(end = 8.dp),
            )
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = artworkLayout == ArtworkLayout.SQUARE || state.isVideoMode,
                    enter = fadeIn(tween(320)) + scaleIn(
                        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.84f, stiffness = 320f),
                        initialScale = 0.92f,
                    ),
                    exit = fadeOut(tween(220)) + scaleOut(
                        animationSpec = tween(220),
                        targetScale = 0.94f,
                    ),
                ) {
                    artworkBlock(
                        Modifier
                            .fillMaxWidth()
                            .widthIn(max = if (state.isVideoMode) 520.dp else 390.dp)
                            .padding(
                                horizontal = if (state.isVideoMode) 0.dp else 4.dp,
                                vertical = 14.dp,
                            ),
                    )
                }
            }
            controlsBlock(Modifier.fillMaxWidth())
        }
    }
}

/**
 * True Apple Music iPad / macOS landscape left pane:
 * Crisp centered rounded artwork (or live video), Title/Artist + Star/•••, hairline seek slider,
 * 3-button transport, and compact bottom Queue · Info dock.
 */
@Composable
private fun LandscapePlayerLeftPane(
    song: Song,
    state: PlayerState,
    videoPlayer: Player?,
    playerHazeState: HazeState,
    isLiked: Boolean,
    elapsedSeconds: Int,
    durationSeconds: Int,
    progress: Float,
    onToggleLike: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onSetVideoMode: (Boolean) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenUpNext: () -> Unit,
    onOpenOutput: () -> Unit,
    onOpenMore: () -> Unit,
    videoAspectRatio: Float = 16f / 9f,
    onVideoAspectRatio: (Float) -> Unit = {},
    onVideoPalette: (VideoFramePalette) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val playScale by animateFloatAsState(
            targetValue = if (state.isPlaying) 1.0f else 0.94f,
            animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.78f, stiffness = 280f),
            label = "lsArtPlayScale",
        )
        val showLsVideo = state.isVideoMode && videoPlayer != null && state.videoError == null
        val targetRatio = if (showLsVideo) videoAspectRatio.coerceIn(1.1f, 2.35f) else 1f
        val animatedRatio by animateFloatAsState(
            targetValue = targetRatio,
            animationSpec = tween(durationMillis = 320, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            label = "lsMediaRatio",
        )
        val cornerRadius = if (showLsVideo) 14.dp else 18.dp
        Box(
            modifier = Modifier
                .weight(1f, fill = false)
                .widthIn(max = if (showLsVideo) 440.dp else 310.dp)
                .aspectRatio(animatedRatio)
                .graphicsLayer {
                    scaleX = if (showLsVideo) 1f else playScale
                    scaleY = if (showLsVideo) 1f else playScale
                }
                .shadow(
                    elevation = 24.dp,
                    shape = RoundedCornerShape(cornerRadius),
                    ambientColor = Color.Black.copy(alpha = 0.65f),
                    spotColor = Color.Black.copy(alpha = 0.72f),
                )
                .clip(RoundedCornerShape(cornerRadius))
                .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(cornerRadius)),
            contentAlignment = Alignment.Center,
        ) {
            if (showLsVideo) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    FullBleedVideoSurface(
                        player = videoPlayer,
                        songId = song.id,
                        fitInside = true,
                        isPlaying = state.isPlaying,
                        onVideoAspectRatio = onVideoAspectRatio,
                        onVideoPalette = onVideoPalette,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (state.isVideoLoading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            } else {
                AnimatedContent(
                    targetState = song,
                    contentKey = { it.id },
                    transitionSpec = {
                        if (targetState.id == state.lastCrossfadedSongId) {
                            androidx.compose.animation.EnterTransition.None togetherWith
                                androidx.compose.animation.ExitTransition.None
                        } else {
                            (fadeIn(tween(400)) + scaleIn(initialScale = 1.04f, animationSpec = tween(420))) togetherWith
                                (fadeOut(tween(300)) + scaleOut(targetScale = 0.97f, animationSpec = tween(300)))
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    label = "lsAlbumArt",
                ) { displayed ->
                    SaturnArtwork(
                        artworkRes = displayed.artworkRes,
                        artworkUrl = displayed.artworkUrl,
                        contentDescription = displayed.title,
                        shape = RoundedCornerShape(18.dp),
                        contentScale = ContentScale.Crop,
                        largeFallback = true,
                        highQuality = true,
                        showFallbackIcon = false,
                        crossfadeMillis = 0,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val canOpenAlbum = song.albumId.isNotBlank() &&
                    song.albumId != "ytsingle" &&
                    !song.albumId.startsWith("ytart:")
                Text(
                    text = song.title,
                    fontSize = 19.sp,
                    lineHeight = 23.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1200, velocity = 34.dp)
                        .clickable(enabled = canOpenAlbum, role = Role.Button) { onOpenAlbum(song.albumId) },
                )
                val firstArtist = remember(song.id, song.artists, song.artistName, song.artistId) {
                    resolveCreditedArtists(song).firstOrNull()
                }
                Text(
                    text = song.artistName,
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clickable(enabled = firstArtist != null, role = Role.Button) {
                            firstArtist?.let { onOpenArtist(it.id) }
                        },
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .saturnLiquidGlass(
                        shape = CircleShape,
                        elevation = 6.dp,
                        darkModeOverride = true,
                        tintAlphaDark = 0.28f,
                        solidDarkColor = Color.White.copy(alpha = 0.16f),
                        hazeStateOverride = playerHazeState,
                    )
                    .clickable(role = Role.Button, onClick = onToggleLike),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isLiked) SaturnPlayerIcons.StarFilled else SaturnPlayerIcons.Star,
                    contentDescription = if (isLiked) "Unfavorite" else "Favorite",
                    tint = Color.White,
                    modifier = Modifier.size(17.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .saturnLiquidGlass(
                        shape = CircleShape,
                        elevation = 6.dp,
                        darkModeOverride = true,
                        tintAlphaDark = 0.28f,
                        solidDarkColor = Color.White.copy(alpha = 0.16f),
                        hazeStateOverride = playerHazeState,
                    )
                    .clickable(role = Role.Button, onClick = onOpenMore),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SaturnPlayerIcons.MoreHoriz,
                    contentDescription = "More options",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Column(modifier = Modifier.fillMaxWidth().widthIn(max = 360.dp)) {
            BitChordThinSlider(
                value = progress,
                onSeekFraction = { fraction -> onSeek((fraction * durationSeconds * 1000L).toLong()) },
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = formatDuration(elapsedSeconds),
                    fontSize = 11.sp,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                    color = Color.White.copy(alpha = 0.68f),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = formatRemaining(durationSeconds - elapsedSeconds),
                    fontSize = 11.sp,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                    color = Color.White.copy(alpha = 0.68f),
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 260.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SaturnIconButton(
                icon = SaturnPlayerIcons.SkipPrevious,
                contentDescription = "Previous",
                onClick = onPrevious,
                tint = Color.White,
                size = 48.dp,
                iconSize = 30.dp,
            )
            SaturnIconButton(
                icon = if (state.isPlaying) SaturnPlayerIcons.Pause else SaturnPlayerIcons.Play,
                contentDescription = if (state.isPlaying) "Pause" else "Play",
                onClick = onTogglePlay,
                tint = Color.White,
                size = 56.dp,
                iconSize = 38.dp,
            )
            SaturnIconButton(
                icon = SaturnPlayerIcons.SkipNext,
                contentDescription = "Next",
                onClick = onNext,
                tint = Color.White,
                size = 48.dp,
                iconSize = 30.dp,
            )
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 220.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SaturnIconButton(
                icon = SaturnPlayerIcons.AirPlay,
                contentDescription = "Audio output",
                onClick = onOpenOutput,
                tint = Color.White.copy(alpha = 0.72f),
                size = 40.dp,
                iconSize = 22.dp,
            )
            SaturnIconButton(
                icon = SaturnPlayerIcons.Queue,
                contentDescription = "Queue",
                onClick = onOpenUpNext,
                tint = Color.White.copy(alpha = 0.72f),
                size = 40.dp,
                iconSize = 21.dp,
            )
        }
    }
}

/** BitChord-style hairline seek bar: expands thicker while dragging, rounded ends, zero thumb dot. */
@Composable
private fun BitChordThinSlider(
    value: Float,
    onSeekFraction: (Float) -> Unit,
) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val currentOnSeek by rememberUpdatedState(onSeekFraction)
    val shown = (dragging ?: value).coerceIn(0f, 1f)
    val trackHeight by animateDpAsState(
        targetValue = if (dragging != null) 12.dp else 6.dp,
        animationSpec = SaturnMotion.ExpressiveDp,
        label = "bcSliderHeight",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    dragging = (down.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    drag(down.id) { change ->
                        dragging = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        change.consume()
                    }
                    dragging?.let { currentOnSeek(it) }
                    dragging = null
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp),
        ) {
            val th = trackHeight.toPx()
            val cy = size.height / 2f
            val r = CornerRadius(th / 2f, th / 2f)
            drawRoundRect(
                color = Color.White.copy(alpha = 0.24f),
                topLeft = androidx.compose.ui.geometry.Offset(0f, cy - th / 2f),
                size = Size(size.width, th),
                cornerRadius = r,
            )
            val fillW = size.width * shown
            if (fillW > 0f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = if (dragging != null) 0.98f else 0.88f),
                    topLeft = androidx.compose.ui.geometry.Offset(0f, cy - th / 2f),
                    size = Size(fillW, th),
                    cornerRadius = r,
                )
            }
        }
    }
}

/** Compact icon-only Song | Video capsule toggle centered in the top header bar. */
@Composable
private fun FullBleedVideoSurface(
    player: Player,
    songId: String,
    fitInside: Boolean = true,
    isPlaying: Boolean = true,
    onVideoAspectRatio: ((Float) -> Unit)? = null,
    onVideoPalette: ((VideoFramePalette) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    androidx.compose.runtime.key(songId) {
        var textureRef by remember { mutableStateOf<TextureView?>(null) }
        val latestOnRatio by androidx.compose.runtime.rememberUpdatedState(onVideoAspectRatio)
        val latestOnPalette by androidx.compose.runtime.rememberUpdatedState(onVideoPalette)

        fun applyVideoMatrix(view: TextureView?, videoW: Int, videoH: Int) {
            if (view == null || videoW <= 0 || videoH <= 0) return
            val vw = view.width.toFloat()
            val vh = view.height.toFloat()
            if (vw <= 0f || vh <= 0f) return
            val videoRatio = videoW.toFloat() / videoH.toFloat()
            val viewRatio = vw / vh
            val scaleX: Float
            val scaleY: Float
            if (fitInside) {
                // Fit-inside: show the entire rectangular video frame with zero stretching or edge clipping.
                if (videoRatio > viewRatio) {
                    scaleX = 1f
                    scaleY = viewRatio / videoRatio
                } else {
                    scaleX = videoRatio / viewRatio
                    scaleY = 1f
                }
            } else {
                if (videoRatio > viewRatio) {
                    scaleX = videoRatio / viewRatio
                    scaleY = 1f
                } else {
                    scaleX = 1f
                    scaleY = viewRatio / videoRatio
                }
            }
            val matrix = android.graphics.Matrix().apply {
                setScale(scaleX, scaleY, vw / 2f, vh / 2f)
            }
            view.setTransform(matrix)
        }

        // Lightweight throttled frame sampling (reused 32×18 Bitmap, < 0.3 ms per sample)
        // so the full-screen background shifts organically with the playing video!
        LaunchedEffect(textureRef, isPlaying, songId) {
            val tv = textureRef ?: return@LaunchedEffect
            val callback = latestOnPalette ?: return@LaunchedEffect
            val sampleBitmap = android.graphics.Bitmap.createBitmap(
                32,
                18,
                android.graphics.Bitmap.Config.ARGB_8888,
            )
            try {
                // Quick initial sample shortly after playback surface binds
                kotlinx.coroutines.delay(250L)
                while (true) {
                    if (tv.isAvailable && tv.width > 0 && tv.height > 0) {
                        val sampled = runCatching { tv.getBitmap(sampleBitmap) }.getOrNull()
                        if (sampled != null) {
                            callback(extractVideoFramePalette(sampled))
                        }
                    }
                    kotlinx.coroutines.delay(if (isPlaying) 800L else 2_400L)
                }
            } finally {
                sampleBitmap.recycle()
            }
        }

        DisposableEffect(player, textureRef) {
            val tv = textureRef
            val listener = object : Player.Listener {
                override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                    if (videoSize.width > 0 && videoSize.height > 0) {
                        val par = if (videoSize.pixelWidthHeightRatio > 0f) videoSize.pixelWidthHeightRatio else 1f
                        val ratio = (videoSize.width.toFloat() * par) / videoSize.height.toFloat()
                        if (ratio in 0.5f..2.6f) latestOnRatio?.invoke(ratio)
                    }
                    applyVideoMatrix(tv, videoSize.width, videoSize.height)
                }
            }
            player.addListener(listener)
            val vs = player.videoSize
            if (vs.width > 0 && vs.height > 0) {
                val par = if (vs.pixelWidthHeightRatio > 0f) vs.pixelWidthHeightRatio else 1f
                val ratio = (vs.width.toFloat() * par) / vs.height.toFloat()
                if (ratio in 0.5f..2.6f) latestOnRatio?.invoke(ratio)
            }
            applyVideoMatrix(tv, vs.width, vs.height)
            onDispose {
                player.removeListener(listener)
            }
        }

        AndroidView(
            factory = { ctx ->
                TextureView(ctx).apply {
                    addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                        val vs = player.videoSize
                        applyVideoMatrix(v as? TextureView, vs.width, vs.height)
                    }
                    player.setVideoTextureView(this)
                    textureRef = this
                }
            },
            update = { texture ->
                player.setVideoTextureView(texture)
                textureRef = texture
                val vs = player.videoSize
                applyVideoMatrix(texture, vs.width, vs.height)
            },
            onRelease = { texture ->
                runCatching { player.clearVideoTextureView(texture) }
                if (textureRef === texture) textureRef = null
            },
            modifier = modifier,
        )
    }
}

@Composable
private fun YtSongVideoIconToggle(
    isVideoMode: Boolean,
    accent: Color,
    hazeState: HazeState? = null,
    onSelect: (Boolean) -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .width(86.dp)
            .height(32.dp)
            .saturnLiquidGlass(
                shape = CircleShape,
                elevation = 8.dp,
                darkModeOverride = true,
                tintAlphaDark = 0.44f,
                solidDarkColor = Color.Black.copy(alpha = 0.46f),
                hazeStateOverride = hazeState,
            )
            .padding(3.dp),
    ) {
        val half = maxWidth / 2
        val slideX by animateDpAsState(
            targetValue = if (isVideoMode) half else 0.dp,
            animationSpec = SaturnMotion.ExpressiveDp,
            label = "songVideoIconSlide",
        )
        Box(
            modifier = Modifier
                .offset(x = slideX)
                .width(half)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(accent),
        )
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Tab,
                    ) { onSelect(false) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = "Audio mode for queue",
                    tint = if (!isVideoMode) Color(0xFF141418) else Color.White.copy(alpha = 0.68f),
                    modifier = Modifier.size(16.dp),
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Tab,
                    ) { onSelect(true) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SmartDisplay,
                    contentDescription = "Video mode for queue",
                    tint = if (isVideoMode) Color(0xFF141418) else Color.White.copy(alpha = 0.68f),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun YtPlayerActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .height(36.dp)
            .pressScale(interaction, 0.92f)
            .clip(CircleShape)
            .background(if (active) accent.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.11f))
            .border(
                BorderStroke(
                    width = 0.8.dp,
                    color = if (active) accent.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.13f),
                ),
                shape = CircleShape,
            )
            .clickable(
                interactionSource = interaction,
                indication = ripple(bounded = true),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) accent else Color.White.copy(alpha = 0.92f),
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (active) Color.White else Color.White.copy(alpha = 0.90f),
            maxLines = 1,
        )
    }
}

@Composable
private fun PlayerBottomActionDock(
    accent: Color,
    onOpenUpNext: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenInfo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(50.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.09f))
            .border(BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)), CircleShape)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DockTabButton(
            icon = Icons.AutoMirrored.Rounded.QueueMusic,
            label = "Up next",
            tint = Color.White.copy(alpha = 0.90f),
            onClick = onOpenUpNext,
            modifier = Modifier.weight(1f),
        )
        DockTabButton(
            icon = Icons.Rounded.Lyrics,
            label = "Lyrics",
            tint = Color.White.copy(alpha = 0.90f),
            onClick = onOpenLyrics,
            modifier = Modifier.weight(1f),
        )
        DockTabButton(
            icon = Icons.Rounded.Info,
            label = "Info",
            tint = accent,
            onClick = onOpenInfo,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DockTabButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .fillMaxHeight()
            .pressScale(interaction, 0.90f)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = ripple(bounded = true),
                role = Role.Button,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = tint.copy(alpha = 0.92f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val ARTIST_SPLIT_REGEX = Regex("""\s*(?:,|&|\bfeat\.?|\bft\.?|\bx\b)\s*""", RegexOption.IGNORE_CASE)

private fun resolveCreditedArtists(song: Song): List<SongArtist> {
    if (song.artists.isNotEmpty()) return song.artists
    val parts = song.artistName.split(ARTIST_SPLIT_REGEX)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    if (parts.isEmpty()) return listOf(SongArtist(song.artistName, song.artistId))
    return parts.mapIndexed { idx, name ->
        val id = if (idx == 0 && song.artistId.isNotBlank()) song.artistId else "ytart:${name.lowercase()}"
        SongArtist(name = name, id = id)
    }
}

@Composable
private fun DynamicPillSlider(
    value: Float,
    accent: Color,
    onSeekFraction: (Float) -> Unit,
) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val currentOnSeek by rememberUpdatedState(onSeekFraction)
    val shown = (dragging ?: value).coerceIn(0f, 1f)
    val trackHeight by animateDpAsState(
        targetValue = if (dragging != null) 7.dp else 4.dp,
        animationSpec = SaturnMotion.ExpressiveDp,
        label = "dynTrackHeight",
    )
    val thumbRadius by animateDpAsState(
        targetValue = if (dragging != null) 9.dp else 6.dp,
        animationSpec = SaturnMotion.ExpressiveDp,
        label = "dynThumbRadius",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val initial = (down.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    dragging = initial
                    drag(down.id) { change ->
                        dragging = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        change.consume()
                    }
                    dragging?.let { currentOnSeek(it) }
                    dragging = null
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp),
        ) {
            val th = trackHeight.toPx()
            val cy = size.height / 2f
            val r = CornerRadius(th / 2f, th / 2f)
            drawRoundRect(
                color = Color.White.copy(alpha = 0.24f),
                topLeft = androidx.compose.ui.geometry.Offset(0f, cy - th / 2f),
                size = Size(size.width, th),
                cornerRadius = r,
            )
            val fillW = size.width * shown
            if (fillW > 0f) {
                drawRoundRect(
                    color = accent,
                    topLeft = androidx.compose.ui.geometry.Offset(0f, cy - th / 2f),
                    size = Size(fillW, th),
                    cornerRadius = r,
                )
            }
            drawCircle(
                color = accent,
                radius = thumbRadius.toPx(),
                center = androidx.compose.ui.geometry.Offset(fillW.coerceIn(0f, size.width), cy),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun YtQueueView(
    song: Song,
    state: PlayerState,
    isLiked: Boolean,
    elapsedSeconds: Int,
    durationSeconds: Int,
    progress: Float,
    accent: Color,
    onToggleLike: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onSelectSong: (Song) -> Unit,
    onRemove: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onOpenSongActions: (Int, Song) -> Unit,
    onToggleRadio: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onClearQueue: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenOutput: () -> Unit,
    onCloseQueue: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val fallbackRowHeightPx = with(density) { 62.dp.toPx() }
    val listState = rememberLazyListState()
    val currentMove by rememberUpdatedState(onMove)
    val currentRemove by rememberUpdatedState(onRemove)
    val currentOpenActions by rememberUpdatedState(onOpenSongActions)

    val ordered = remember(state.queue, state.currentIndex) {
        val size = state.queue.size
        val start = state.currentIndex.coerceIn(0, (size - 1).coerceAtLeast(0))
        (start until size).map { index -> index to state.queue[index] } +
            (0 until start).map { index -> index to state.queue[index] }
    }
    // Separate upcoming tracks (excluding currently playing song shown in header).
    val upcoming = remember(ordered, state.currentIndex) {
        ordered.filter { (idx, _) -> idx != state.currentIndex }
    }
    val currentOrdered by rememberUpdatedState(upcoming)
    var draggedSongId by remember { mutableStateOf<String?>(null) }
    var dragDeltaY by remember { mutableFloatStateOf(0f) }
    var dragAutoScrollDelta by remember { mutableFloatStateOf(0f) }

    // Smooth auto-scroll while holding a song near the top or bottom edge of the queue!
    LaunchedEffect(draggedSongId, dragAutoScrollDelta) {
        if (draggedSongId == null || dragAutoScrollDelta == 0f) return@LaunchedEffect
        while (draggedSongId != null && dragAutoScrollDelta != 0f) {
            val scrolled = listState.scrollBy(dragAutoScrollDelta)
            if (scrolled != 0f) {
                dragDeltaY += scrolled
                val live = currentOrdered
                val pos = live.indexOfFirst { it.second.id == draggedSongId }
                val rowH = listState.layoutInfo.visibleItemsInfo
                    .map { it.size }
                    .takeIf { it.isNotEmpty() }
                    ?.average()
                    ?.toFloat()
                    ?.coerceAtLeast(48f) ?: fallbackRowHeightPx
                if (pos >= 0) {
                    var curPos = pos
                    while (dragDeltaY > rowH * 0.55f && curPos < live.lastIndex) {
                        currentMove(live[curPos].first, live[curPos + 1].first)
                        curPos++
                        dragDeltaY -= rowH
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    while (dragDeltaY < -rowH * 0.55f && curPos > 0) {
                        currentMove(live[curPos].first, live[curPos - 1].first)
                        curPos--
                        dragDeltaY += rowH
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            }
            kotlinx.coroutines.delay(16)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // 1) Apple Music Now Playing header: 52dp art · Title/Artist · Star disc · ••• disc
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SaturnArtwork(
                artworkRes = song.artworkRes,
                artworkUrl = song.artworkUrl,
                contentDescription = song.title,
                shape = RoundedCornerShape(8.dp),
                artworkPx = CARD_ART_PX,
                modifier = Modifier.size(52.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.artistName,
                    fontSize = 13.5.sp,
                    color = Color.White.copy(alpha = 0.68f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            val starInt = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .pressScale(starInt, 0.86f)
                    .clip(CircleShape)
                    .background(if (isLiked) Color.White else Color.White.copy(alpha = 0.16f))
                    .clickable(interactionSource = starInt, indication = ripple(bounded = true), role = Role.Button, onClick = onToggleLike),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isLiked) SaturnPlayerIcons.StarFilled else SaturnPlayerIcons.Star,
                    contentDescription = "Favorite",
                    tint = if (isLiked) Color(0xFF1A1A1E) else Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            val moreInt = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .pressScale(moreInt, 0.86f)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f))
                    .clickable(interactionSource = moreInt, indication = ripple(bounded = true), role = Role.Button) {
                        onOpenSongActions(state.currentIndex, song)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SaturnPlayerIcons.MoreHoriz,
                    contentDescription = "More options",
                    tint = Color.White,
                    modifier = Modifier.size(19.dp),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // 2) Exact 3 wide Apple Music mode buttons: Shuffle · Repeat · Infinity (AutoPlay)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppleQueueModeButton(
                icon = SaturnPlayerIcons.Shuffle,
                contentDescription = "Shuffle",
                active = state.shuffle,
                onClick = onToggleShuffle,
                modifier = Modifier.weight(1f),
            )
            AppleQueueModeButton(
                icon = if (state.repeatMode == RepeatMode.ONE) SaturnPlayerIcons.RepeatOne else SaturnPlayerIcons.Repeat,
                contentDescription = "Repeat",
                active = state.repeatMode != RepeatMode.OFF,
                onClick = onCycleRepeat,
                modifier = Modifier.weight(1f),
            )
            AppleQueueModeButton(
                icon = SaturnPlayerIcons.Infinity,
                contentDescription = "AutoPlay",
                active = state.radioEnabled,
                onClick = onToggleRadio,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(16.dp))

        // 3) Queue header + Clear
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Continue Playing",
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.weight(1f),
            )
            if (upcoming.isNotEmpty()) {
                Text(
                    text = "Clear",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClick = onClearQueue)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }

        // 4) Clean unlimited-distance draggable / swipeable queue list (zero red background!)
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 10.dp),
            userScrollEnabled = draggedSongId == null,
        ) {
            items(
                items = upcoming,
                key = { (_, s) -> "apq-${s.id}" },
            ) { (index, itemSong) ->
                val isDragging = draggedSongId == itemSong.id
                val rowBg by animateColorAsState(
                    targetValue = if (isDragging) Color.White.copy(alpha = 0.16f) else Color.Transparent,
                    label = "apQueueRowBg",
                )
                val dragScale by animateFloatAsState(
                    targetValue = if (isDragging) 1.035f else 1f,
                    animationSpec = SaturnMotion.SnappyFloat,
                    label = "apQueueDragScale",
                )
                val currentIndexForItem by rememberUpdatedState(index)
                val dismissState = rememberSwipeToDismissBoxState()
                LaunchedEffect(dismissState.currentValue) {
                    if (dismissState.currentValue != SwipeToDismissBoxValue.Settled && !isDragging) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentRemove(currentIndexForItem)
                    }
                }

                SwipeToDismissBox(
                    state = dismissState,
                    gesturesEnabled = draggedSongId == null,
                    enableDismissFromStartToEnd = true,
                    enableDismissFromEndToStart = true,
                    backgroundContent = {
                        val direction = dismissState.dismissDirection
                        if (direction != SwipeToDismissBoxValue.Settled) {
                            val align = when (direction) {
                                SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                                else -> Alignment.CenterEnd
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp, vertical = 2.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .padding(horizontal = 18.dp),
                                contentAlignment = align,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove from queue",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .zIndex(if (isDragging) 1f else 0f)
                        .animateItem(placementSpec = if (isDragging) null else SaturnMotion.ExpressiveIntOffset)
                        .graphicsLayer {
                            translationY = if (isDragging) dragDeltaY else 0f
                            scaleX = dragScale
                            scaleY = dragScale
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 1.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(rowBg)
                            .combinedClickable(
                                role = Role.Button,
                                onClick = { onSelectSong(itemSong) },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    currentOpenActions(currentIndexForItem, itemSong)
                                },
                            )
                            .padding(start = 4.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SaturnArtwork(
                            artworkRes = itemSong.artworkRes,
                            artworkUrl = itemSong.artworkUrl,
                            contentDescription = null,
                            shape = RoundedCornerShape(6.dp),
                            artworkPx = CARD_ART_PX,
                            modifier = Modifier.size(46.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = itemSong.title,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = itemSong.artistName,
                                fontSize = 12.5.sp,
                                color = Color.White.copy(alpha = 0.62f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        // Crisp 3-line Apple Music drag handle (hold & slide freely anywhere in the queue!).
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .pointerInput(itemSong.id) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            draggedSongId = itemSong.id
                                            dragDeltaY = 0f
                                            dragAutoScrollDelta = 0f
                                        },
                                        onDragEnd = {
                                            draggedSongId = null
                                            dragDeltaY = 0f
                                            dragAutoScrollDelta = 0f
                                        },
                                        onDragCancel = {
                                            draggedSongId = null
                                            dragDeltaY = 0f
                                            dragAutoScrollDelta = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragDeltaY += dragAmount.y
                                            val liveList = currentOrdered
                                            var curPos = liveList.indexOfFirst { it.second.id == itemSong.id }
                                            if (curPos < 0) return@detectDragGesturesAfterLongPress
                                            val rowH = listState.layoutInfo.visibleItemsInfo
                                                .map { it.size }
                                                .takeIf { it.isNotEmpty() }
                                                ?.average()
                                                ?.toFloat()
                                                ?.coerceAtLeast(48f) ?: fallbackRowHeightPx

                                            while (dragDeltaY > rowH * 0.55f && curPos < liveList.lastIndex) {
                                                currentMove(liveList[curPos].first, liveList[curPos + 1].first)
                                                curPos++
                                                dragDeltaY -= rowH
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            while (dragDeltaY < -rowH * 0.55f && curPos > 0) {
                                                currentMove(liveList[curPos].first, liveList[curPos - 1].first)
                                                curPos--
                                                dragDeltaY += rowH
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }

                                            // Edge auto-scroll when dragging near top or bottom of visible queue.
                                            val viewport = listState.layoutInfo
                                            val activeItem = viewport.visibleItemsInfo.firstOrNull { it.key == "apq-${itemSong.id}" }
                                            dragAutoScrollDelta = if (activeItem != null) {
                                                val itemCenter = activeItem.offset + dragDeltaY + activeItem.size / 2f
                                                val edge = rowH * 1.15f
                                                when {
                                                    itemCenter > viewport.viewportEndOffset - edge -> 14f
                                                    itemCenter < viewport.viewportStartOffset + edge -> -14f
                                                    else -> 0f
                                                }
                                            } else {
                                                0f
                                            }
                                        },
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = SaturnPlayerIcons.DragLines,
                                contentDescription = "Hold to reorder",
                                tint = if (isDragging) Color.White else Color.White.copy(alpha = 0.45f),
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }
            }
        }

        // 5) Persistent compact Apple Music bottom player dock inside Queue (Screenshot 2 exact match!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BitChordThinSlider(
                value = progress,
                onSeekFraction = { fraction -> onSeek((fraction * durationSeconds * 1000L).toLong()) },
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = formatDuration(elapsedSeconds),
                    fontSize = 11.5.sp,
                    color = Color.White.copy(alpha = 0.56f),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = formatRemaining(durationSeconds - elapsedSeconds),
                    fontSize = 11.5.sp,
                    color = Color.White.copy(alpha = 0.56f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 300.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SaturnIconButton(
                    icon = SaturnPlayerIcons.SkipPrevious,
                    contentDescription = "Previous",
                    onClick = onPrevious,
                    tint = Color.White,
                    size = 54.dp,
                    iconSize = 36.dp,
                )
                SaturnIconButton(
                    icon = if (state.isPlaying) SaturnPlayerIcons.Pause else SaturnPlayerIcons.Play,
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    onClick = onTogglePlay,
                    tint = Color.White,
                    size = 62.dp,
                    iconSize = 42.dp,
                )
                SaturnIconButton(
                    icon = SaturnPlayerIcons.SkipNext,
                    contentDescription = "Next",
                    onClick = onNext,
                    tint = Color.White,
                    size = 54.dp,
                    iconSize = 36.dp,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 320.dp)
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SaturnIconButton(
                    icon = SaturnPlayerIcons.LyricsQuote,
                    contentDescription = "Lyrics",
                    onClick = onOpenLyrics,
                    tint = Color.White.copy(alpha = 0.68f),
                    size = 44.dp,
                    iconSize = 23.dp,
                )
                SaturnIconButton(
                    icon = SaturnPlayerIcons.AirPlay,
                    contentDescription = "Audio output",
                    onClick = onOpenOutput,
                    tint = Color.White.copy(alpha = 0.68f),
                    size = 44.dp,
                    iconSize = 24.dp,
                )
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.78f))
                        .clickable(role = Role.Button, onClick = onCloseQueue),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = SaturnPlayerIcons.Queue,
                        contentDescription = "Close queue",
                        tint = Color(0xFF1C1C22),
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AppleQueueModeButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (active) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.14f),
        animationSpec = tween(180),
        label = "aqModeBg",
    )
    val fg by animateColorAsState(
        targetValue = if (active) Color(0xFF1A1A20) else Color.White,
        animationSpec = tween(180),
        label = "aqModeFg",
    )
    Box(
        modifier = modifier
            .height(40.dp)
            .pressScale(interaction, 0.94f)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = ripple(bounded = true),
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = fg,
            modifier = Modifier.size(21.dp),
        )
    }
}

@Composable
private fun PlayerFilterChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) accent else Color.White.copy(alpha = 0.12f),
        label = "pChipBg",
    )
    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
        )
    }
}

@Composable
private fun YtLyricsView(
    song: Song,
    lyricsState: LyricsUiState,
    positionMs: Long,
    accent: Color,
    onSeek: (Long) -> Unit,
) {
    val lyrics = lyricsState.lyrics
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
    ) {
        Text(
            text = song.title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = song.artistName,
            fontSize = 13.sp,
            color = Color.White.copy(alpha = 0.65f),
            maxLines = 1,
        )
        Spacer(Modifier.height(16.dp))

        when {
            lyricsState.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = accent,
                        trackColor = Color.White.copy(alpha = 0.16f),
                        strokeWidth = 2.5.dp,
                    )
                }
            }
            lyricsState.error != null -> {
                EmptyState(
                    icon = Icons.Rounded.Lyrics,
                    title = "Couldn't load lyrics",
                    message = lyricsState.error,
                )
            }
            lyrics == null || (lyrics.synced.isEmpty() && lyrics.plain.isNullOrBlank()) -> {
                EmptyState(
                    icon = Icons.Rounded.Lyrics,
                    title = "Lyrics not available",
                    message = "No synced or plain lyrics found for this track.",
                )
            }
            lyrics.synced.isNotEmpty() -> {
                val activeIndex = lyrics.synced.indexOfLast { it.timeMs <= positionMs }
                val listState = rememberLazyListState()
                LaunchedEffect(activeIndex) {
                    if (activeIndex >= 0) {
                        runCatching {
                            listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
                        }
                    }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 36.dp),
                ) {
                    items(lyrics.synced.size) { index ->
                        val line = lyrics.synced[index]
                        val active = index == activeIndex
                        val passed = index < activeIndex
                        val lineColor by animateColorAsState(
                            targetValue = when {
                                active -> accent
                                passed -> Color.White.copy(alpha = 0.34f)
                                else -> Color.White.copy(alpha = 0.62f)
                            },
                            label = "lyricLineColor",
                        )
                        Text(
                            text = line.text.ifBlank { "♪" },
                            fontSize = if (active) 26.sp else 21.sp,
                            lineHeight = if (active) 33.sp else 28.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                            color = lineColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSeek(line.timeMs) }
                                .padding(vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = "Synced · ${lyrics.source} · Tap any line to seek",
                    fontSize = 11.5.sp,
                    color = Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.padding(vertical = 14.dp),
                )
            }
            else -> {
                val plain = lyrics.plain.orEmpty()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    plain.split("\n").forEach { line ->
                        Text(
                            text = line,
                            fontSize = 20.sp,
                            lineHeight = 28.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.9f),
                        )
                    }
                }
                Text(
                    text = "Source · ${lyrics.source}",
                    fontSize = 11.5.sp,
                    color = Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.padding(vertical = 14.dp),
                )
            }
        }
    }
}

private data class AudioOutputRoute(
    val id: String,
    val name: String,
    val subtitle: String,
    val type: Int,
    val isPrimary: Boolean,
    val isActive: Boolean,
)

private fun readConnectedAudioRoutes(audioManager: AudioManager): List<AudioOutputRoute> {
    val rawDevices = runCatching {
        audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList()
    }.getOrDefault(emptyList())

    val candidates = mutableListOf<AudioOutputRoute>()
    val seenKeys = mutableSetOf<String>()
    var hasExternalActive = false

    fun priorityOf(type: Int): Int = when (type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_SPEAKER,
        AudioDeviceInfo.TYPE_BLE_BROADCAST -> 0
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> 1
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_USB_DEVICE -> 2
        AudioDeviceInfo.TYPE_HEARING_AID -> 3
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> 5
        else -> 99
    }

    val sorted = rawDevices
        .filter { priorityOf(it.type) < 99 }
        .sortedBy { priorityOf(it.type) }

    for (device in sorted) {
        val label: String
        val subtitle: String
        val isExternal = device.type != AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
        val rawName = device.productName?.toString()?.trim().orEmpty()
        when (device.type) {
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_BLE_BROADCAST -> {
                label = rawName.takeIf { it.isNotBlank() && !it.equals(Build.MODEL, ignoreCase = true) }
                    ?: "Bluetooth Audio"
                subtitle = if (device.type == AudioDeviceInfo.TYPE_BLE_HEADSET || device.type == AudioDeviceInfo.TYPE_BLE_SPEAKER) {
                    "Bluetooth LE Audio"
                } else {
                    "Bluetooth · Connected"
                }
            }
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET -> {
                label = "Wired Headphones"
                subtitle = "3.5mm Audio Jack"
            }
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE -> {
                label = rawName.takeIf { it.isNotBlank() && !it.equals(Build.MODEL, ignoreCase = true) }
                    ?: "USB Audio"
                subtitle = "Digital USB Output"
            }
            AudioDeviceInfo.TYPE_HEARING_AID -> {
                label = rawName.takeIf { it.isNotBlank() } ?: "Hearing Aid"
                subtitle = "Connected Audio"
            }
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> {
                label = "Phone Speaker"
                subtitle = "Built-in Speaker"
            }
            else -> continue
        }

        val dedupKey = "${priorityOf(device.type)}:${label.lowercase()}"
        if (!seenKeys.add(dedupKey)) continue
        val active = if (isExternal) {
            !hasExternalActive
        } else {
            !hasExternalActive
        }
        if (isExternal) hasExternalActive = true
        candidates += AudioOutputRoute(
            id = "${device.id}:$dedupKey",
            name = label,
            subtitle = subtitle,
            type = device.type,
            isPrimary = isExternal,
            isActive = active,
        )
    }

    if (candidates.none { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }) {
        candidates += AudioOutputRoute(
            id = "speaker",
            name = "Phone Speaker",
            subtitle = "Built-in Speaker",
            type = AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
            isPrimary = false,
            isActive = !hasExternalActive,
        )
    }
    return candidates
}

private fun iconForOutputType(type: Int): ImageVector = when (type) {
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    AudioDeviceInfo.TYPE_BLE_HEADSET,
    AudioDeviceInfo.TYPE_BLE_SPEAKER,
    AudioDeviceInfo.TYPE_BLE_BROADCAST -> Icons.Rounded.BluetoothAudio
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
    AudioDeviceInfo.TYPE_WIRED_HEADSET,
    AudioDeviceInfo.TYPE_HEARING_AID -> Icons.Rounded.Headphones
    AudioDeviceInfo.TYPE_USB_HEADSET,
    AudioDeviceInfo.TYPE_USB_DEVICE -> Icons.Rounded.Usb
    else -> Icons.Rounded.Speaker
}

@Composable
private fun OutputSheetContent(
    state: PlayerState,
    quality: AudioQuality,
    accent: Color,
    onOpenOutputSwitcher: () -> Unit,
    onOpenBluetooth: () -> Unit,
) {
    val context = LocalContext.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    var routes by remember { mutableStateOf(readConnectedAudioRoutes(audioManager)) }
    val maxVolume = remember(audioManager) {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }
    var currentVolume by remember {
        mutableStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC))
    }
    var lastNonZeroVolume by remember {
        mutableStateOf(currentVolume.takeIf { it > 0 } ?: (maxVolume / 2).coerceAtLeast(1))
    }

    // Live device connect/disconnect updates + hardware volume sync.
    DisposableEffect(audioManager, context) {
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                routes = readConnectedAudioRoutes(audioManager)
            }
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                routes = readConnectedAudioRoutes(audioManager)
            }
        }
        val mainHandler = Handler(Looper.getMainLooper())
        audioManager.registerAudioDeviceCallback(callback, mainHandler)

        val volReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val vol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                currentVolume = vol
                if (vol > 0) lastNonZeroVolume = vol
            }
        }
        val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(volReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(volReceiver, filter)
        }

        onDispose {
            runCatching { audioManager.unregisterAudioDeviceCallback(callback) }
            runCatching { context.unregisterReceiver(volReceiver) }
        }
    }

    val activeRoute = routes.firstOrNull { it.isActive } ?: routes.firstOrNull()
    val volumeFraction = (currentVolume.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
    val volumePct = (volumeFraction * 100f).roundToInt()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Audio & Output",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = activeRoute?.let { "Playing on ${it.name}" } ?: "Audio routing",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.65f),
                )
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SaturnPlayerIcons.AirPlay,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Live Media Volume Control Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White.copy(alpha = 0.07f))
                .border(0.6.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "VOLUME",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                    color = Color.White.copy(alpha = 0.56f),
                )
                Text(
                    "$volumePct%",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.88f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = when {
                        currentVolume == 0 -> Icons.AutoMirrored.Rounded.VolumeOff
                        volumeFraction < 0.35f -> Icons.AutoMirrored.Rounded.VolumeMute
                        else -> Icons.AutoMirrored.Rounded.VolumeUp
                    },
                    contentDescription = if (currentVolume == 0) "Unmute" else "Mute",
                    tint = Color.White.copy(alpha = 0.86f),
                    modifier = Modifier
                        .size(22.dp)
                        .clickable(role = Role.Button) {
                            val next = if (currentVolume == 0) lastNonZeroVolume else {
                                lastNonZeroVolume = currentVolume
                                0
                            }
                            runCatching {
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                currentVolume = next
                            }
                        },
                )
                Box(modifier = Modifier.weight(1f)) {
                    BitChordThinSlider(
                        value = volumeFraction,
                        onSeekFraction = { frac ->
                            val target = (frac * maxVolume).roundToInt().coerceIn(0, maxVolume)
                            if (target != currentVolume) {
                                runCatching {
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                                    currentVolume = target
                                    if (target > 0) lastNonZeroVolume = target
                                }
                            }
                        },
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Connected Audio Devices List (real earbuds, headphones, Bluetooth, speaker)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White.copy(alpha = 0.07f))
                .border(0.6.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
                .padding(vertical = 8.dp),
        ) {
            Text(
                "CONNECTED DEVICES",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                color = Color.White.copy(alpha = 0.56f),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            routes.forEachIndexed { idx, route ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button, onClick = onOpenOutputSwitcher)
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                if (route.isActive) Color.White else Color.White.copy(alpha = 0.10f)
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = iconForOutputType(route.type),
                            contentDescription = null,
                            tint = if (route.isActive) Color(0xFF141418) else Color.White.copy(alpha = 0.86f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = route.name,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (route.isActive) "${route.subtitle} · Active" else route.subtitle,
                            fontSize = 12.sp,
                            color = if (route.isActive) Color.White.copy(alpha = 0.82f) else Color.White.copy(alpha = 0.50f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (route.isActive) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Active output",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
                if (idx < routes.lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 66.dp, end = 16.dp)
                            .height(0.6.dp)
                            .background(Color.White.copy(alpha = 0.08f)),
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(modifier = Modifier.weight(1f)) {
                SaturnCapsule(
                    text = "Switch output",
                    leadingIcon = SaturnPlayerIcons.AirPlay,
                    onClick = onOpenOutputSwitcher,
                    height = 42.dp,
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                SaturnCapsule(
                    text = "Bluetooth",
                    leadingIcon = Icons.Rounded.BluetoothAudio,
                    onClick = onOpenBluetooth,
                    height = 42.dp,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Compact Stream Diagnostics Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White.copy(alpha = 0.05f))
                .border(0.6.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            val fmt = state.format
            OutputStatRow("Quality", qualityLabel(quality))
            OutputStatRow("Codec", fmt?.codec ?: "Resolving…")
            OutputStatRow("Bitrate", fmt?.bitrateKbps?.takeIf { it > 0 }?.let { "$it kbps" } ?: "Adaptive")
            OutputStatRow("Sample rate", fmt?.sampleRateHz?.takeIf { it > 0 }?.let { "${it / 1000.0} kHz" } ?: "48.0 kHz")
        }
    }
}

@Composable
private fun OutputStatRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = Color.White.copy(alpha = 0.58f), style = MaterialTheme.typography.bodyMedium)
        Text(value, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

private fun formatSleepCountdown(millisLeft: Long): String {
    val totalSec = ((millisLeft + 999L) / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0L) "%d:%02d:%02d".format(hrs, mins, secs) else "%d:%02d".format(mins, secs)
}

@Composable
private fun TimerSheetContent(
    selectedMinutes: Int?,
    millisLeft: Long?,
    onSelect: (Int?) -> Unit,
) {
    val options = listOf(
        5 to "5 minutes",
        15 to "15 minutes",
        30 to "30 minutes",
        45 to "45 minutes",
        60 to "1 hour",
        120 to "2 hours",
    )
    val cardColor = Color(0xFF26262B)
    val dividerColor = Color.White.copy(alpha = 0.08f)
    val isActive = millisLeft != null && millisLeft > 0L

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp),
    ) {
        // Header row matching Apple Music sheet typography.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bedtime,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(13.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Sleep Timer",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                    color = Color.White,
                )
                Text(
                    text = "Fades out gently and pauses playback",
                    fontSize = 12.5.sp,
                    color = Color.White.copy(alpha = 0.58f),
                )
            }
        }

        // Live active countdown card when running.
        androidx.compose.animation.AnimatedVisibility(visible = isActive) {
            Column {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardColor)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "STOPS IN",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.8.sp,
                            color = Color.White.copy(alpha = 0.52f),
                        )
                        Text(
                            text = formatSleepCountdown(millisLeft ?: 0L),
                            fontSize = 30.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.5).sp,
                            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                            color = Color.White,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFFFF453A).copy(alpha = 0.16f))
                            .clickable(role = Role.Button) { onSelect(null) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "Turn Off",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFFF6961),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Grouped Apple Music-style duration list card.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(cardColor),
        ) {
            options.forEachIndexed { idx, (minutes, label) ->
                val selected = isActive && minutes == selectedMinutes
                val interaction = remember(minutes) { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .pressScale(interaction, 0.985f)
                        .clickable(
                            interactionSource = interaction,
                            indication = ripple(),
                            role = Role.RadioButton,
                        ) { onSelect(minutes) }
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        fontSize = 16.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        letterSpacing = (-0.2).sp,
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        Icon(
                            imageVector = SaturnPlayerIcons.Check,
                            contentDescription = "Selected",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
                if (idx != options.lastIndex) {
                    androidx.compose.material3.HorizontalDivider(
                        modifier = Modifier.padding(start = 18.dp),
                        thickness = 0.5.dp,
                        color = dividerColor,
                    )
                }
            }
        }
    }
}

private fun qualityLabel(quality: AudioQuality): String = when (quality) {
    AudioQuality.AUTO -> "Auto"
    AudioQuality.DATA_SAVER -> "Data Saver"
    AudioQuality.NORMAL -> "Normal"
    AudioQuality.HIGH -> "High"
}

private fun Color.toArgbCompat(): Int = android.graphics.Color.argb(
    (alpha * 255f).roundToInt(),
    (red * 255f).roundToInt(),
    (green * 255f).roundToInt(),
    (blue * 255f).roundToInt(),
)
