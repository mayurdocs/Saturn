package com.music.saturn.backend

import android.content.ComponentName
import android.content.Context
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.music.bitchord.data.NerdStats
import com.music.bitchord.data.innertube.InnerTubeXResolver
import com.music.bitchord.data.innertube.StreamResolver
import com.music.bitchord.data.model.PLAYER_ART_PX
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.playback.SleepTimer
import com.music.saturn.BuildConfig
import com.music.saturn.domain.model.Song
import com.music.saturn.domain.repository.MusicRepository
import com.music.saturn.domain.repository.PersistedPlayerState
import com.music.saturn.player.PlaybackEngine
import com.music.saturn.player.PlaybackFormat
import com.music.saturn.player.PlayerState
import com.music.saturn.player.RepeatMode
import com.music.saturn.settings.AudioQuality
import com.music.saturn.settings.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

/**
 * Fast, smooth, high-quality playback engine powered by BitChord's complete backend:
 * - [StreamResolver] (InnerTubeX live-benchmarked client catalog + cipher tiers + PoTokens, NewPipe fallback)
 * - [SaturnAudioCache] + `ChunkedDataSource` (2 MB ranged reads bypass googlevideo throttling!)
 * - Real single-player Media3 gapless preloading (appends resolved next track at index 1)
 * - Generation-guarded song switching with immediate stop/clear & request deduplication
 * - [SleepTimer] (monotonic deadline + smooth 30s fade-out)
 * - [LoudnessEnhancer] driven by exact `StreamResolver.loudnessDbFor(videoId)`
 * - Endless radio via BitChord's `YtMusicRepository.radio(videoId)`
 */
@OptIn(UnstableApi::class)
class SaturnMedia3Engine(
    context: Context,
    private val repository: MusicRepository,
    private val settingsRepository: SettingsRepository,
    private val audioCache: SaturnAudioCache,
    private val brain: SaturnRecommendationBrain? = null,
    private val offlineDownloadStore: OfflineDownloadStore? = null,
) : PlaybackEngine {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val resolveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(PlayerState())
    override val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val _sleepTimerMillisLeft = MutableStateFlow<Long?>(null)
    override val sleepTimerMillisLeft: StateFlow<Long?> = _sleepTimerMillisLeft.asStateFlow()

    private val ytHistoryReporter = YouTubeHistoryReporter(
        scope = scope,
        onMeaningfulPlayReported = {
            // Keep Home feed strictly manual-refresh; history cache is already invalidated
            // inside YouTubeHistoryReporter so the next user swipe fetches fresh recommendations.
        },
    )

    fun onAccountSessionChanged() {
        ytHistoryReporter.onSessionChanged()
    }

    private val audioDataSourceFactory = audioCache.createDataSourceFactory()
    private val localDataSourceFactory = DefaultDataSource.Factory(appContext)
    private val videoDataSourceFactory = audioCache.createVideoDataSourceFactory()

    private fun isLocalUri(url: String): Boolean =
        url.startsWith("content://") || url.startsWith("file://")

    private fun buildAudioSource(song: Song, url: String): ProgressiveMediaSource {
        val factory = if (isLocalUri(url)) localDataSourceFactory else audioDataSourceFactory
        return ProgressiveMediaSource.Factory(factory, extractorsFactory)
            .createMediaSource(buildMediaItem(song, url))
    }
    private val extractorsFactory = DefaultExtractorsFactory()
        .setConstantBitrateSeekingEnabled(true)

    // Real in-pipeline stereo-to-binaural Spatial Audio DSP — each deck owns one synced instance.
    private var spatialAudioProcessor = SpatialAudioProcessor()
    private var spareSpatialProcessor: SpatialAudioProcessor? = null
    private val spatialCompat = AndroidSpatializerCompat(appContext)

    private fun createRenderersFactory(processor: SpatialAudioProcessor) =
        object : DefaultRenderersFactory(appContext) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setAudioProcessors(arrayOf(processor))
                .build()
        }

    private fun wireSpatialCallbacks(processor: SpatialAudioProcessor) {
        processor.setFormatObserver { sr, ch ->
            if (processor === spatialAudioProcessor) spatialCompat.updateTrackFormat(sr, ch)
        }
        processor.setActiveObserver {
            if (processor === spatialAudioProcessor) scope.launch { syncAudioDiagnostics() }
        }
        processor.setUserEnabled(currentSpatialUserEnabled)
        processor.updateOutputRouting(
            isHeadphoneOutput = lastSpatialStatus.isHeadphoneOutput,
            nativeHandlingCurrentTrack = lastSpatialStatus.nativeHandlingCurrentTrack,
        )
    }

    private val loadErrorPolicy = DefaultLoadErrorHandlingPolicy(/* minimumLoadableRetryCount = */ 5)

    /** Exact BitChord `farBufferingLoadControl()`: buffers up to the entire track (8 MB cap) to eliminate mid-song stalls. */
    private fun farBufferingLoadControl() = DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            DefaultLoadControl.DEFAULT_MIN_BUFFER_MS,
            /* maxBufferMs = */ FAR_BUFFER_MS,
            /* bufferForPlaybackMs = */ START_PLAYBACK_MS,
            /* bufferForPlaybackAfterRebufferMs = */ RESUME_PLAYBACK_MS,
        )
        .setTargetBufferBytes(FAR_BUFFER_BYTES)
        .setBackBuffer(/* backBufferDurationMs = */ BACK_BUFFER_MS, /* retainBackBufferFromKeyframe = */ true)
        .build()

    private val mediaAudioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    private fun buildDeckPlayer(processor: SpatialAudioProcessor, handleFocus: Boolean): ExoPlayer =
        ExoPlayer.Builder(appContext, createRenderersFactory(processor))
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(audioDataSourceFactory, extractorsFactory)
                    .setLoadErrorHandlingPolicy(loadErrorPolicy)
            )
            .setLoadControl(farBufferingLoadControl())
            .setAudioAttributes(
                mediaAudioAttributes,
                /* handleAudioFocus = */ handleFocus,
            )
            .setHandleAudioBecomingNoisy(handleFocus)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

    private var player: ExoPlayer = buildDeckPlayer(spatialAudioProcessor, handleFocus = true)

    // Lazy spare deck created only when Crossfade > 0s; swapped into `player` at end of fade!
    private var crossfadePlayer: ExoPlayer? = null
    private var crossfadeJob: Job? = null
    private var crossfadeWarmedSongId: String? = null
    private var crossfadeWarmedVideoSongId: String? = null
    private var pendingResumeSeekMs: Long = -1L
    private var pendingResumeSongId: String? = null
    @Volatile
    private var isCrossfading = false
    private var crossfadeSeconds = 0

    override val videoPlayer: Player get() = player

    var onSessionPlayerChanged: ((Player) -> Unit)? = null

    var sessionPlayer: Player = SaturnSessionPlayer(
        player = player,
        onNext = { skipNext() },
        onPrevious = { skipPrevious() },
    )
        private set

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var lastLoudnessGainDb: Float? = null
    private var lastSpatialStatus: SpatialOutputStatus = SpatialOutputStatus()
    private var currentSpatialUserEnabled: Boolean = false
    private var currentQuality: AudioQuality = AudioQuality.AUTO
    private var normalizeVolume: Boolean = false
    private var autoplaySimilar: Boolean = true
    private var streamOnWifiOnly: Boolean = false
    private var preferredVideoMode: Boolean = true
    private var gaplessEnabled: Boolean = true
    private var preloadEnabled: Boolean = true
    private var baseVolume: Float = 1f

    // Coroutine jobs & generation guard against async races.
    private var loadJob: Job? = null
    private var videoJob: Job? = null
    private var radioJob: Job? = null
    private var advanceRadioJob: Job? = null
    private var preloadJob: Job? = null
    @Volatile
    private var generation = 0
    @Volatile
    private var pendingAutoPlay = false
    private var suppressPlayerCallbacks = false

    // Active & preloaded stream metadata.
    private var currentResolvedUrl: String? = null
    private var currentVideoUrl: String? = null
    private var currentVideoSongId: String? = null
    private var preloadedSongId: String? = null
    private var preloadedUrl: String? = null
    private var preloadedFormat: PlaybackFormat? = null
    private var retryCount = 0
    private var userInteracted = false
    private var radioSeed: Song? = null
    private var bufferingSinceMs = 0L
    private var lastWatchdogPosMs = -1L
    private val radioQueuedIds = mutableSetOf<String>()

    // Stream URL TTL cache + in-flight request deduplication.
    private val resolvedStreamCache = ConcurrentHashMap<String, CachedStream>()
    private val resolvedVideoCache = ConcurrentHashMap<String, CachedVideoStream>()
    private val inFlightResolves = ConcurrentHashMap<String, Deferred<ResolvedChoice>>()

    // Debug-only performance instrumentation state.
    private var perfTapAtMs = 0L
    private var perfResolveDoneAtMs = 0L
    private var perfFirstAudioLoggedForGen = -1
    private var perfRebufferStartMs = 0L
    private var perfRebufferCount = 0

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            handleMediaItemTransition(mediaItem, reason)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (suppressPlayerCallbacks) return
            val curSong = _state.value.currentSong ?: return
            if (!mediaMatchesSong(player.currentMediaItem, curSong.id)) return
            if (isPlaying && perfFirstAudioLoggedForGen != generation) {
                perfFirstAudioLoggedForGen = generation
                val now = SystemClock.elapsedRealtime()
                val resolveToAudio = if (perfResolveDoneAtMs > 0L) now - perfResolveDoneAtMs else -1L
                val tapToAudio = if (perfTapAtMs > 0L) now - perfTapAtMs else -1L
                perfLog(
                    "first_audio song=${curSong.id} gen=$generation " +
                        "resolveToAudioMs=$resolveToAudio totalTapToAudioMs=$tapToAudio"
                )
            }
            if (isPlaying && perfRebufferStartMs > 0L) {
                val dur = SystemClock.elapsedRealtime() - perfRebufferStartMs
                perfRebufferStartMs = 0L
                perfLog("rebuffer_end song=${curSong.id} durMs=$dur count=$perfRebufferCount")
            }
            _state.update {
                it.copy(
                    isPlaying = isPlaying,
                    isBuffering = if (isPlaying) false else it.isBuffering,
                )
            }
            if (isPlaying) {
                val durMs = player.duration.takeIf { d -> d != C.TIME_UNSET && d > 0L }
                    ?: (curSong.durationSeconds * 1000L)
                ytHistoryReporter.onTrackPlaying(curSong.videoId, durMs)
            } else {
                ytHistoryReporter.onTrackPaused()
                persistStateAsync()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (suppressPlayerCallbacks) return
            val curSong = _state.value.currentSong
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    if (curSong == null || !mediaMatchesSong(player.currentMediaItem, curSong.id)) return
                    if (perfFirstAudioLoggedForGen == generation && perfRebufferStartMs == 0L) {
                        perfRebufferStartMs = SystemClock.elapsedRealtime()
                        perfRebufferCount++
                        perfLog(
                            "rebuffer_start song=${curSong.id} posMs=${player.currentPosition} " +
                                "count=$perfRebufferCount"
                        )
                    }
                    _state.update { it.copy(isBuffering = true) }
                }
                Player.STATE_READY -> {
                    if (curSong == null || !mediaMatchesSong(player.currentMediaItem, curSong.id)) return
                    // Guaranteed exact-position resume after Song <-> Video switch (prevents reset to 0:00!).
                    if (pendingResumeSeekMs > 0L && curSong.id == pendingResumeSongId) {
                        val targetMs = pendingResumeSeekMs
                        pendingResumeSeekMs = -1L
                        pendingResumeSongId = null
                        val actualMs = player.currentPosition.coerceAtLeast(0L)
                        if (kotlin.math.abs(actualMs - targetMs) > 1_200L) {
                            player.seekTo(targetMs)
                            _state.update { it.copy(positionMs = targetMs) }
                        }
                    }
                    if (perfRebufferStartMs > 0L && player.isPlaying) {
                        val dur = SystemClock.elapsedRealtime() - perfRebufferStartMs
                        perfRebufferStartMs = 0L
                        perfLog("rebuffer_end song=${curSong.id} durMs=$dur count=$perfRebufferCount")
                    }
                    _state.update { it.copy(isBuffering = false) }
                }
                Player.STATE_ENDED -> {
                    if (curSong == null || !mediaMatchesSong(player.currentMediaItem, curSong.id)) return
                    if (isCrossfading) return
                    _state.update { it.copy(isPlaying = false, isBuffering = false) }
                    onTrackEnded()
                }
                Player.STATE_IDLE -> {
                    if (loadJob?.isActive == true || isCrossfading) return
                    _state.update { it.copy(isPlaying = false, isBuffering = false) }
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (suppressPlayerCallbacks) return
            val curSong = _state.value.currentSong ?: return
            if (player.currentMediaItem != null && !mediaMatchesSong(player.currentMediaItem, curSong.id)) {
                return
            }
            handlePlayerError(error)
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            _state.update { it.copy(speed = playbackParameters.speed) }
        }
    }

    private val analyticsListener = object : AnalyticsListener {
        override fun onAudioInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: DecoderReuseEvaluation?,
        ) {
            val curSong = _state.value.currentSong ?: return
            if (!mediaMatchesSong(player.currentMediaItem, curSong.id)) return
            onDecodedFormat(format)
        }
    }

    init {
        player.addListener(playerListener)
        player.addAnalyticsListener(analyticsListener)
        wireSpatialCallbacks(spatialAudioProcessor)
        spatialCompat.start { status ->
            lastSpatialStatus = status
            spatialAudioProcessor.updateOutputRouting(
                isHeadphoneOutput = status.isHeadphoneOutput,
                nativeHandlingCurrentTrack = status.nativeHandlingCurrentTrack,
            )
            spareSpatialProcessor?.updateOutputRouting(
                isHeadphoneOutput = status.isHeadphoneOutput,
                nativeHandlingCurrentTrack = status.nativeHandlingCurrentTrack,
            )
            syncAudioDiagnostics()
        }

        scope.launch {
            runCatching {
                settingsRepository.settings.collect { s ->
                    val qualityChanged = currentQuality != s.audioQuality
                    currentQuality = s.audioQuality
                    SaturnBridge.updateQuality(s.audioQuality)
                    if (qualityChanged) {
                        resolvedStreamCache.clear()
                        cancelPreload(clearPlayerItems = true)
                    }
                    currentSpatialUserEnabled = s.spatialAudio
                    spatialAudioProcessor.setUserEnabled(s.spatialAudio)
                    spareSpatialProcessor?.setUserEnabled(s.spatialAudio)
                    val preloadChanged = preloadEnabled != s.preloadNextTrack || gaplessEnabled != s.gaplessPlayback
                    preloadEnabled = s.preloadNextTrack
                    gaplessEnabled = s.gaplessPlayback
                    val newCrossfadeSec = s.crossfade.seconds
                    if (crossfadeSeconds != newCrossfadeSec) {
                        crossfadeSeconds = newCrossfadeSec
                        if (newCrossfadeSec == 0) {
                            cancelCrossfade(releaseDeck = true)
                            if (preloadEnabled && gaplessEnabled) schedulePreload()
                        } else {
                            // Never leave an index-1 auto-transition item attached during Crossfade mode.
                            clearTrailingPlayerItems()
                        }
                    }
                    audioCache.setMaxBytes(s.cacheLimit.maxBytes)
                    val desiredSpeed = s.playbackSpeed.multiplier
                    if (kotlin.math.abs(_state.value.speed - desiredSpeed) > 0.01f) {
                        setSpeed(desiredSpeed)
                    }
                    if (preloadChanged) {
                        cancelPreload(clearPlayerItems = true)
                        if (preloadEnabled && gaplessEnabled) schedulePreload()
                    }
                    normalizeVolume = s.normalizeVolume
                    autoplaySimilar = s.autoplaySimilar
                    streamOnWifiOnly = s.streamOnWifiOnly
                    val videoPrefChanged = preferredVideoMode != s.preferVideoMode
                    preferredVideoMode = s.preferVideoMode
                    if (videoPrefChanged) {
                        val cur = _state.value
                        val curSong = cur.currentSong
                        if (curSong != null && !curSong.isLocal && !curSong.videoId.isNullOrBlank() && cur.isVideoMode != s.preferVideoMode) {
                            _state.update { it.copy(isVideoMode = s.preferVideoMode) }
                        }
                    }
                    applyLoudness(_state.value.currentSong?.videoId)
                    syncAudioDiagnostics()
                }
            }
        }
        scope.launch { restoreState() }
        scope.launch { positionLoop() }
        scope.launch { persistLoop() }
        scope.launch { sleepTimerLoop() }
        scope.launch {
            _state
                .map { it.currentSong to it.isPlaying }
                .distinctUntilChanged()
                .collect { (song, playing) ->
                    com.music.saturn.widget.SaturnNowPlayingWidget.pushUpdate(appContext, song, playing)
                }
        }
        bindSessionService()
    }

    // ---------------------------------------------------------------- transport

    override fun setQueue(songs: List<Song>, startIndex: Int) {
        userInteracted = true
        val distinct = songs.distinctBy { it.id }
        val keepRadio = _state.value.radioEnabled
        cancelAllAsyncWork(clearPlayerItems = true)
        radioJob?.cancel()
        radioQueuedIds.clear()
        radioSeed = null
        if (distinct.isEmpty()) {
            clearPlayback()
            return
        }
        val index = startIndex.coerceIn(distinct.indices)
        stopAndClearPlayerSync()
        _state.value = PlayerState(
            queue = distinct,
            currentIndex = index,
            positionMs = 0L,
            durationMs = distinct[index].durationSeconds * 1000L,
            speed = _state.value.speed,
            volume = baseVolume,
            radioEnabled = keepRadio || (distinct.size == 1 && autoplaySimilar),
            isVideoMode = preferredVideoMode,
        )
        persistStateAsync()
        // When a single track is tapped (e.g. from Search/Home), populate pure BitChord radio behind it.
        if (distinct.size == 1 && autoplaySimilar) {
            val seed = distinct.first()
            radioSeed = seed
            val myRadioSeedId = seed.id
            radioJob = scope.launch {
                val additions = fetchSmartRadio(seed, isMixMode = false, excludeIds = setOf(seed.id))
                if (radioSeed?.id != myRadioSeedId || additions.isEmpty()) return@launch
                radioQueuedIds += additions.map { it.id }
                _state.update { it.copy(queue = (it.queue + additions).distinctBy { s -> s.id }) }
                persistStateAsync()
                schedulePreload()
            }
        }
    }

    override fun play() {
        userInteracted = true
        pendingAutoPlay = true
        val snapshot = _state.value
        val song = snapshot.currentSong ?: return
        // If we are already resolving this exact track, simply let pendingAutoPlay start it on ready.
        if (loadJob?.isActive == true) {
            _state.update { it.copy(error = null) }
            return
        }
        val loaded = mediaMatchesSong(player.currentMediaItem, song.id)
        if (loaded && player.playbackState != Player.STATE_IDLE && player.playbackState != Player.STATE_ENDED) {
            _state.update { it.copy(error = null) }
            player.playWhenReady = true
            player.play()
        } else {
            val startAt = snapshot.positionMs.coerceAtLeast(0L)
            loadAndPlay(snapshot.currentIndex, seekToMs = startAt, autoPlay = true, resetRetry = true)
        }
    }

    override fun togglePlayPause() {
        if (_state.value.queue.isEmpty()) return
        userInteracted = true
        if (player.isPlaying || (loadJob?.isActive == true && pendingAutoPlay)) {
            cancelCrossfade()
            pendingAutoPlay = false
            player.playWhenReady = false
            player.pause()
            _state.update { it.copy(isPlaying = false, isBuffering = if (loadJob?.isActive == true) it.isBuffering else false) }
        } else {
            play()
        }
    }

    override fun skipNext() {
        val snapshot = _state.value
        if (snapshot.queue.isEmpty()) return
        userInteracted = true
        val prevSong = snapshot.currentSong
        flushCurrentOutcome(wasUserSkip = true)
        val next = resolveNextIndex(snapshot, includeRepeatOne = false)
        if (next != null) {
            val nextSong = snapshot.queue.getOrNull(next)
            if (nextSong != null && prevSong != null && crossfadeSeconds > 0) {
                if (tryCrossfadeOnSkip(prevSong, next, nextSong)) {
                    return
                }
            }
            if (nextSong != null && tryFastSwitchToPreloaded(prevSong, next, nextSong)) {
                return
            }
            loadAndPlay(next, autoPlay = true, resetRetry = true, fromSongId = prevSong?.id)
        } else if (snapshot.radioEnabled || autoplaySimilar) {
            advanceWithRadio(autoPlay = true)
        }
    }

    override fun skipPrevious() {
        val snapshot = _state.value
        if (snapshot.queue.isEmpty()) return
        userInteracted = true
        val prevSongId = snapshot.currentSong?.id
        if (snapshot.repeatMode == RepeatMode.ONE) {
            loadAndPlay(snapshot.currentIndex, autoPlay = true, resetRetry = true, fromSongId = prevSongId)
            return
        }
        if (snapshot.positionMs > RESTART_THRESHOLD_MS) {
            seekTo(0L)
            return
        }
        val prev = when {
            snapshot.currentIndex > 0 -> snapshot.currentIndex - 1
            snapshot.repeatMode == RepeatMode.ALL -> snapshot.queue.lastIndex
            else -> snapshot.currentIndex
        }
        loadAndPlay(prev, autoPlay = true, resetRetry = true, fromSongId = prevSongId)
    }

    override fun seekTo(positionMs: Long) {
        cancelCrossfade()
        val snapshot = _state.value
        val song = snapshot.currentSong ?: return
        val duration = snapshot.durationMs.takeIf { it > 0L } ?: (song.durationSeconds * 1000L)
        val target = positionMs.coerceIn(0L, duration.coerceAtLeast(0L))
        if (mediaMatchesSong(player.currentMediaItem, song.id) && player.mediaItemCount > 0) {
            player.seekTo(target)
        }
        _state.update { it.copy(positionMs = target) }
    }

    override fun currentPositionMs(): Long {
        val cur = _state.value
        val curSong = cur.currentSong ?: return 0L
        return runCatching {
            if (mediaMatchesSong(player.currentMediaItem, curSong.id) &&
                player.playbackState != Player.STATE_IDLE
            ) {
                player.currentPosition.coerceAtLeast(0L)
            } else {
                cur.positionMs.coerceAtLeast(0L)
            }
        }.getOrDefault(cur.positionMs.coerceAtLeast(0L))
    }

    override fun setShuffle(enabled: Boolean) {
        if (_state.value.shuffle == enabled) return
        cancelCrossfade()
        _state.update { it.copy(shuffle = enabled) }
        persistStateAsync()
        cancelPreload(clearPlayerItems = true)
        schedulePreload()
    }

    override fun cycleRepeatMode() {
        cancelCrossfade()
        _state.update {
            it.copy(
                repeatMode = when (it.repeatMode) {
                    RepeatMode.OFF -> RepeatMode.ALL
                    RepeatMode.ALL -> RepeatMode.ONE
                    RepeatMode.ONE -> RepeatMode.OFF
                }
            )
        }
        persistStateAsync()
        cancelPreload(clearPlayerItems = true)
        schedulePreload()
    }

    override fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        player.setPlaybackSpeed(clamped)
        _state.update { it.copy(speed = clamped) }
    }

    override fun setVolume(volume: Float) {
        baseVolume = volume.coerceIn(0f, 1f)
        player.volume = baseVolume
        _state.update { it.copy(volume = baseVolume) }
    }

    // ---------------------------------------------------------------- queue edits

    override fun playNext(song: Song) {
        if (song.videoId.isNullOrBlank()) return
        val snapshot = _state.value
        if (snapshot.queue.isEmpty()) {
            setQueue(listOf(song), 0)
            return
        }
        val existing = snapshot.queue.indexOfFirst { it.id == song.id }
        val mutable = snapshot.queue.toMutableList()
        var currentIndex = snapshot.currentIndex
        if (existing >= 0) {
            if (existing == currentIndex) return
            mutable.removeAt(existing)
            if (existing < currentIndex) currentIndex--
        }
        mutable.add((currentIndex + 1).coerceAtMost(mutable.size), song)
        radioQueuedIds.remove(song.id)
        _state.update { it.copy(queue = mutable, currentIndex = currentIndex) }
        persistStateAsync()
        cancelPreload(clearPlayerItems = true)
        schedulePreload()
    }

    override fun addToQueue(song: Song) {
        if (song.videoId.isNullOrBlank()) return
        val snapshot = _state.value
        if (snapshot.queue.isEmpty()) {
            setQueue(listOf(song), 0)
            return
        }
        if (snapshot.queue.any { it.id == song.id }) return
        radioQueuedIds.remove(song.id)
        _state.update { it.copy(queue = it.queue + song) }
        persistStateAsync()
        if (preloadedSongId == null) schedulePreload()
    }

    override fun removeFromQueue(index: Int) {
        val snapshot = _state.value
        if (index !in snapshot.queue.indices) return
        val mutable = snapshot.queue.toMutableList()
        val removedSong = snapshot.queue[index]
        val removedCurrent = index == snapshot.currentIndex
        val wasPlaying = snapshot.isPlaying || pendingAutoPlay
        radioQueuedIds.remove(removedSong.id)
        mutable.removeAt(index)
        if (mutable.isEmpty()) {
            clearPlayback()
            return
        }
        if (removedCurrent) {
            val newIndex = index.coerceAtMost(mutable.lastIndex)
            _state.update { it.copy(queue = mutable, currentIndex = newIndex) }
            loadAndPlay(newIndex, autoPlay = wasPlaying, resetRetry = true, fromSongId = removedSong.id)
        } else {
            val newIndex = if (index < snapshot.currentIndex) snapshot.currentIndex - 1 else snapshot.currentIndex
            _state.update { it.copy(queue = mutable, currentIndex = newIndex) }
            persistStateAsync()
            if (removedSong.id == preloadedSongId || index == snapshot.currentIndex + 1) {
                cancelPreload(clearPlayerItems = true)
                schedulePreload()
            }
        }
    }

    override fun moveInQueue(fromIndex: Int, toIndex: Int) {
        val snapshot = _state.value
        if (fromIndex !in snapshot.queue.indices || toIndex !in snapshot.queue.indices || fromIndex == toIndex) return
        val currentId = snapshot.currentSong?.id
        val mutable = snapshot.queue.toMutableList()
        mutable.add(toIndex, mutable.removeAt(fromIndex))
        val newIndex = mutable.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
        _state.update { it.copy(queue = mutable, currentIndex = newIndex) }
        persistStateAsync()
        cancelPreload(clearPlayerItems = true)
        schedulePreload()
    }

    override fun clearQueue() {
        flushCurrentOutcome(wasUserSkip = false)
        cancelAllAsyncWork(clearPlayerItems = true)
        radioJob?.cancel()
        radioQueuedIds.clear()
        radioSeed = null
        clearPlayback()
    }

    override fun jumpTo(index: Int) {
        val snapshot = _state.value
        if (index !in snapshot.queue.indices) return
        val prevSongId = snapshot.currentSong?.id
        if (index != snapshot.currentIndex) {
            flushCurrentOutcome(wasUserSkip = true)
        }
        userInteracted = true
        loadAndPlay(index, autoPlay = true, resetRetry = true, fromSongId = prevSongId)
    }

    // ---------------------------------------------------------------- pure BitChord radio

    private var activeOutcomeSong: Song? = null
    private var activeOutcomeDurationMs: Long = 0L

    private fun flushCurrentOutcome(wasUserSkip: Boolean) {
        val song = activeOutcomeSong ?: return
        val listenedMs = runCatching { player.currentPosition }
            .getOrDefault(_state.value.positionMs)
            .coerceAtLeast(0L)
        val durationMs = activeOutcomeDurationMs.takeIf { it > 0L } ?: _state.value.durationMs
        activeOutcomeSong = null
        ytHistoryReporter.onTrackEndedOrChanged(
            videoId = song.videoId,
            completed = !wasUserSkip && (durationMs <= 0L || listenedMs >= (durationMs * 0.80f).toLong()),
        )
        brain?.recordPlaybackOutcome(
            song = song,
            listenedMs = listenedMs,
            durationMs = durationMs,
            wasUserSkip = wasUserSkip,
        )
    }

    private suspend fun fetchSmartRadio(
        seed: Song,
        isMixMode: Boolean,
        excludeIds: Set<String> = emptySet(),
    ): List<Song> {
        // Pure BitChord radio straight from YtMusicRepository.radio(videoId).
        // SaturnRecommendationBrain is strictly reserved for Home recommendations.
        val results = runCatching { repository.radioPage(seed).songs }.getOrDefault(emptyList())
        return results
            .filter { it.id != seed.id && it.id !in excludeIds && !it.videoId.isNullOrBlank() }
            .distinctBy { it.id }
    }

    override fun startMix(song: Song) {
        launchSmartRadio(song, isMixMode = true, requestedVideoMode = preferredVideoMode)
    }

    override fun startRadio(song: Song, queue: List<Song>) {
        launchSmartRadio(song, isMixMode = false, requestedVideoMode = preferredVideoMode)
    }

    override fun startRadioWithMode(song: Song, videoMode: Boolean) {
        preferredVideoMode = videoMode
        scope.launch { runCatching { settingsRepository.setPreferVideoMode(videoMode) } }
        launchSmartRadio(song, isMixMode = false, requestedVideoMode = videoMode)
    }

    private fun launchSmartRadio(
        song: Song,
        isMixMode: Boolean,
        requestedVideoMode: Boolean,
    ) {
        val prevSong = _state.value.currentSong
        if (prevSong?.id != song.id) {
            flushCurrentOutcome(wasUserSkip = true)
        }
        userInteracted = true
        advanceRadioJob?.cancel()
        advanceRadioJob = null
        radioJob?.cancel()
        radioQueuedIds.clear()
        radioSeed = song

        val alreadyLoaded = prevSong?.id == song.id &&
            mediaMatchesSong(player.currentMediaItem, song.id) &&
            _state.value.isVideoMode == requestedVideoMode &&
            player.playbackState != Player.STATE_IDLE &&
            player.playbackState != Player.STATE_ENDED

        if (alreadyLoaded) {
            _state.update {
                it.copy(
                    queue = listOf(song),
                    currentIndex = 0,
                    shuffle = false,
                    radioEnabled = true,
                    error = null,
                    isVideoMode = requestedVideoMode,
                )
            }
            cancelPreload(clearPlayerItems = true)
            pendingAutoPlay = true
            player.playWhenReady = true
            player.play()
        } else {
            cancelAllAsyncWork(clearPlayerItems = true)
            stopAndClearPlayerSync()
            _state.value = _state.value.copy(
                queue = listOf(song),
                currentIndex = 0,
                shuffle = false,
                radioEnabled = true,
                error = null,
                positionMs = 0L,
                durationMs = song.durationSeconds * 1000L,
                format = null,
                isPlaying = false,
                isBuffering = true,
                isVideoMode = requestedVideoMode,
                isVideoLoading = requestedVideoMode,
                videoError = null,
                crossfadeProgress = 0f,
                crossfadeTargetSong = null,
                lastCrossfadedSongId = null,
            )
            loadAndPlay(0, autoPlay = true, resetRetry = true, fromSongId = prevSong?.id)
        }

        val myRadioSeedId = song.id
        radioJob = scope.launch {
            val additions = fetchSmartRadio(song, isMixMode = isMixMode, excludeIds = setOf(song.id))
            if (!_state.value.radioEnabled || radioSeed?.id != myRadioSeedId || additions.isEmpty()) {
                return@launch
            }
            radioQueuedIds += additions.map { it.id }
            _state.update { it.copy(queue = (it.queue + additions).distinctBy { s -> s.id }) }
            persistStateAsync()
            schedulePreload()
        }
    }

    private fun refillRadioIfNeeded(currentIndex: Int) {
        val snap = _state.value
        if (!snap.radioEnabled || snap.queue.size - currentIndex > 3 || radioJob?.isActive == true) return
        val tailSeed = snap.queue.lastOrNull() ?: return
        if (tailSeed.isLocal) return
        val existingIds = snap.queue.map { it.id }.toSet()
        radioJob = scope.launch {
            val additions = fetchSmartRadio(tailSeed, isMixMode = false, excludeIds = existingIds)
            if (!_state.value.radioEnabled || additions.isEmpty()) return@launch
            radioQueuedIds += additions.map { it.id }
            _state.update { it.copy(queue = (it.queue + additions).distinctBy { s -> s.id }) }
            persistStateAsync()
            schedulePreload()
        }
    }

    override fun setRadioEnabled(enabled: Boolean) {
        if (enabled == _state.value.radioEnabled) return
        if (enabled) {
            _state.value.currentSong?.let { startRadio(it) }
            return
        }
        radioJob?.cancel()
        advanceRadioJob?.cancel()
        radioQueuedIds.clear()
        radioSeed = null
        _state.update { it.copy(radioEnabled = false) }
        persistStateAsync()
    }

    override fun updateQuality(quality: AudioQuality) {
        val changed = currentQuality != quality
        currentQuality = quality
        SaturnBridge.updateQuality(quality)
        if (changed) {
            resolvedStreamCache.clear()
            cancelPreload(clearPlayerItems = true)
            schedulePreload()
        }
    }

    override fun setVideoMode(enabled: Boolean) {
        preferredVideoMode = enabled
        scope.launch { runCatching { settingsRepository.setPreferVideoMode(enabled) } }
        val current = _state.value
        val song = current.currentSong ?: run {
            _state.update { it.copy(isVideoMode = enabled, isVideoLoading = false, videoError = null) }
            return
        }
        val needsReload = current.isVideoMode != enabled ||
            (enabled && (currentVideoSongId != song.id || current.videoError != null))
        if (!needsReload && !current.isVideoLoading) return
        if (enabled) cancelCrossfade()
        videoJob?.cancel()
        cancelPreload(clearPlayerItems = true)

        val livePosAtTap = maxOf(
            if (mediaMatchesSong(player.currentMediaItem, song.id)) player.currentPosition.coerceAtLeast(0L) else 0L,
            current.positionMs.coerceAtLeast(0L),
        )
        val wasPlayingAtTap = player.playWhenReady || current.isPlaying || pendingAutoPlay

        if (!enabled) {
            currentVideoUrl?.let { audioCache.clearVideoHeaders(it) }
            currentVideoUrl = null
            currentVideoSongId = null
            _state.update { it.copy(isVideoMode = false, isVideoLoading = false, videoError = null, positionMs = livePosAtTap) }
            val audioUrl = currentResolvedUrl ?: return
            pendingResumeSeekMs = livePosAtTap
            pendingResumeSongId = song.id
            player.setMediaSource(
                ProgressiveMediaSource.Factory(audioDataSourceFactory, extractorsFactory)
                    .createMediaSource(buildMediaItem(song, audioUrl)),
                livePosAtTap,
            )
            player.prepare()
            player.playWhenReady = wasPlayingAtTap
            schedulePreload()
            return
        }

        val videoId = song.videoId?.takeIf { it.isNotBlank() }
        if (videoId == null) {
            _state.update { it.copy(isVideoMode = false, isVideoLoading = false, videoError = "Video unavailable") }
            return
        }

        _state.update { it.copy(isVideoMode = true, isVideoLoading = true, videoError = null) }
        val myGen = generation
        videoJob = scope.launch {
            try {
                val video = resolveBestVideo(song, videoId)
                if (myGen != generation || !_state.value.isVideoMode) return@launch
                if (video == null) {
                    currentVideoSongId = null
                    _state.update {
                        it.copy(isVideoLoading = false, videoError = "No music video found for this track")
                    }
                    return@launch
                }
                val audioUrl = currentResolvedUrl ?: withContext(Dispatchers.IO) {
                    withTimeout(15_000) { resolveBestStream(song, videoId, isPreload = false).choice.url }
                }.also { currentResolvedUrl = it }

                if (myGen != generation || !_state.value.isVideoMode) return@launch
                currentVideoUrl?.let { audioCache.clearVideoHeaders(it) }
                currentVideoUrl = video.url
                currentVideoSongId = song.id
                audioCache.registerVideoHeaders(video.url, video.headers)
                Log.d(TAG, "Video stream ready: ${video.width}x${video.height} ${video.mimeType} via ${video.profileId}")

                val resumeMs = maxOf(
                    if (mediaMatchesSong(player.currentMediaItem, song.id)) player.currentPosition.coerceAtLeast(0L) else 0L,
                    _state.value.positionMs.coerceAtLeast(0L),
                    livePosAtTap,
                )
                val wasPlaying = player.playWhenReady || _state.value.isPlaying || pendingAutoPlay || wasPlayingAtTap
                pendingResumeSeekMs = resumeMs
                pendingResumeSongId = song.id

                val cleanVideoMime = video.mimeType.substringBefore(';').trim().takeIf { it.isNotBlank() }
                val videoSource = ProgressiveMediaSource.Factory(videoDataSourceFactory, extractorsFactory)
                    .createMediaSource(
                        MediaItem.Builder()
                            .setMediaId("${song.id}#video")
                            .setUri(video.url)
                            .apply { if (cleanVideoMime != null) setMimeType(cleanVideoMime) }
                            .build()
                    )
                val audioSource = ProgressiveMediaSource.Factory(audioDataSourceFactory, extractorsFactory)
                    .createMediaSource(buildMediaItem(song, audioUrl))
                player.setMediaSource(MergingMediaSource(true, videoSource, audioSource), resumeMs)
                player.prepare()
                player.playWhenReady = wasPlaying
                _state.update { it.copy(isVideoLoading = false, videoError = null, positionMs = resumeMs) }
                schedulePreload()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Log.w(TAG, "Video switch failed for ${song.title}: ${e.message}")
                if (myGen == generation) {
                    currentVideoSongId = null
                    _state.update {
                        it.copy(isVideoLoading = false, videoError = "Couldn't load video stream")
                    }
                }
            }
        }
    }

    private suspend fun extractVideoForId(targetVideoId: String): InnerTubeXResolver.VideoStream? =
        withContext(Dispatchers.IO) {
            val now = SystemClock.elapsedRealtime()
            resolvedVideoCache[targetVideoId]?.let { cached ->
                if (now - cached.resolvedAtMs < STREAM_URL_TTL_MS) {
                    return@withContext cached.stream
                } else {
                    resolvedVideoCache.remove(targetVideoId)
                }
            }

            val vision = withTimeoutOrNull(7_000) {
                runCatching {
                    InnerTubeXResolver.extractVideo(
                        videoId = targetVideoId,
                        maxHeight = 720,
                        client = InnerTubeXResolver.VISIONOS_CLIENT,
                    )
                }.onFailure {
                    Log.w(TAG, "VISIONOS video failed for $targetVideoId: ${it.message}")
                }.getOrNull()
            }
            if (vision != null) {
                resolvedVideoCache[targetVideoId] = CachedVideoStream(vision, SystemClock.elapsedRealtime())
                return@withContext vision
            }

            val defaultItx = withTimeoutOrNull(8_000) {
                runCatching {
                    InnerTubeXResolver.extractVideo(videoId = targetVideoId, maxHeight = 720)
                }.onFailure {
                    Log.w(TAG, "InnerTubeX default video failed for $targetVideoId: ${it.message}")
                }.getOrNull()
            }
            if (defaultItx != null) {
                resolvedVideoCache[targetVideoId] = CachedVideoStream(defaultItx, SystemClock.elapsedRealtime())
                return@withContext defaultItx
            }

            val fallback = withTimeoutOrNull(10_000) {
                runCatching {
                    StreamResolver.newPipeVideo(videoId = targetVideoId, maxHeight = 720)
                }.onFailure {
                    Log.w(TAG, "NewPipe video failed for $targetVideoId: ${it.message}")
                }.getOrNull()
            }
            if (fallback != null) {
                resolvedVideoCache[targetVideoId] = CachedVideoStream(fallback, SystemClock.elapsedRealtime())
            }
            fallback
        }

    /**
     * Resolves the best playable video stream for ANY song — including official album/Topic tracks:
     * 1. Checks cached video stream first (0ms).
     * 2. Uses [com.music.bitchord.data.YtMusicRepository.resolveVideo] (YouTube Music official
     *    pairing + `SearchFilter.VIDEOS` TrackMatcher) to locate the real Official Music Video!
     * 3. Gracefully falls back to extracting [videoId] directly (handles direct video uploads & live clips).
     * Returns null when genuinely no music video exists so the UI falls back smoothly to artwork.
     */
    private suspend fun resolveBestVideo(song: Song, videoId: String): InnerTubeXResolver.VideoStream? =
        withContext(Dispatchers.IO) {
            val now = SystemClock.elapsedRealtime()
            resolvedVideoCache[videoId]?.let { cached ->
                if (now - cached.resolvedAtMs < STREAM_URL_TTL_MS) {
                    return@withContext cached.stream
                } else {
                    resolvedVideoCache.remove(videoId)
                }
            }

            // Try matching official audio/Topic track to its real official Music Video first.
            val matchedVideo = withTimeoutOrNull(4_500) {
                runCatching {
                    val durText = song.durationSeconds.takeIf { it > 0 }?.let { secs ->
                        "%d:%02d".format(secs / 60, secs % 60)
                    }
                    val btSong = com.music.bitchord.data.model.Song(
                        videoId = videoId,
                        title = song.title,
                        artist = song.artistName,
                        thumbnailUrl = song.artworkUrl,
                        durationText = durText,
                        artistId = song.artistId.takeIf { it.isNotBlank() },
                        isVideo = false,
                    )
                    com.music.bitchord.data.YtMusicRepository.resolveVideo(btSong)
                }.onFailure {
                    Log.w(TAG, "Official video lookup failed for '${song.title}': ${it.message}")
                }.getOrNull()
            }

            if (matchedVideo != null && matchedVideo.videoId.isNotBlank() && matchedVideo.videoId != videoId) {
                val officialStream = extractVideoForId(matchedVideo.videoId)
                if (officialStream != null) {
                    resolvedVideoCache[videoId] = CachedVideoStream(officialStream, SystemClock.elapsedRealtime())
                    Log.d(
                        TAG,
                        "Matched official music video for '${song.title}' -> ${matchedVideo.videoId} " +
                            "(${officialStream.width}x${officialStream.height})"
                    )
                    return@withContext officialStream
                }
            }

            extractVideoForId(videoId)
        }

    override fun setSleepTimer(minutes: Int?) {
        if (minutes == null || minutes <= 0) {
            SleepTimer.cancel()
            player.volume = baseVolume
            _sleepTimerMillisLeft.value = null
        } else {
            SleepTimer.start(minutes)
            _sleepTimerMillisLeft.value = SleepTimer.remainingMs()
        }
    }

    // ---------------------------------------------------------------- stream loading & gapless preload

    private fun tryFastSwitchToPreloaded(prevSong: Song?, targetIndex: Int, targetSong: Song): Boolean {
        if (_state.value.isVideoMode) return false
        val curItemIdx = player.currentMediaItemIndex
        val nextItemIdx = curItemIdx + 1
        if (player.playbackState == Player.STATE_IDLE || player.playerError != null) return false
        if (nextItemIdx >= player.mediaItemCount) return false
        val nextItem = player.getMediaItemAt(nextItemIdx)
        if (!mediaMatchesSong(nextItem, targetSong.id)) return false
        val url = preloadedUrl ?: return false

        val switchStart = SystemClock.elapsedRealtime()
        cancelAllAsyncWork(clearPlayerItems = false)
        val myGen = ++generation
        pendingAutoPlay = true
        retryCount = 0
        perfTapAtMs = switchStart
        perfResolveDoneAtMs = switchStart
        perfFirstAudioLoggedForGen = -1
        perfRebufferStartMs = 0L

        val fmt = preloadedFormat ?: initialFormatFor(url)
        currentResolvedUrl = url
        preloadedSongId = null
        preloadedUrl = null
        preloadedFormat = null
        currentVideoUrl?.let { audioCache.clearVideoHeaders(it) }
        currentVideoUrl = null
        currentVideoSongId = null
        activeOutcomeSong = targetSong
        activeOutcomeDurationMs = targetSong.durationSeconds * 1000L
        bufferingSinceMs = switchStart
        lastWatchdogPosMs = -1L

        _state.update {
            it.copy(
                currentIndex = targetIndex,
                positionMs = 0L,
                durationMs = targetSong.durationSeconds * 1000L,
                format = fmt,
                error = null,
                isPlaying = true,
                isBuffering = false,
                isVideoLoading = false,
                videoError = null,
            )
        }

        player.seekTo(nextItemIdx, 0L)
        player.playWhenReady = true
        player.play()

        perfLog(
            "switch_latency from=${prevSong?.id ?: "-"} to=${targetSong.id} " +
                "ms=${SystemClock.elapsedRealtime() - switchStart} fastPreload=true gen=$myGen"
        )

        targetSong.videoId?.let { applyLoudness(it) }
        scope.launch {
            trimPlayedPlayerItems()
            runCatching { repository.recordPlayed(targetSong, 0L) }
        }
        persistStateAsync()
        refillRadioIfNeeded(targetIndex)
        topUpRadioIfNeeded()
        schedulePreload()
        return true
    }

    private fun handleMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        if (suppressPlayerCallbacks || mediaItem == null) return
        if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) return

        val snap = _state.value
        val curSong = snap.currentSong
        if (curSong != null && mediaMatchesSong(mediaItem, curSong.id)) return

        val matchedIdx = snap.queue.indexOfFirst { mediaMatchesSong(mediaItem, it.id) }
        if (matchedIdx < 0) return
        val nextSong = snap.queue[matchedIdx]

        // Auto gapless transition!
        flushCurrentOutcome(wasUserSkip = false)
        val newGen = ++generation
        val url = preloadedUrl?.takeIf { preloadedSongId == nextSong.id }
            ?: resolvedStreamCache[nextSong.videoId]?.choice?.url
        val fmt = preloadedFormat?.takeIf { preloadedSongId == nextSong.id }
            ?: url?.let { initialFormatFor(it) }

        currentResolvedUrl = url
        preloadedSongId = null
        preloadedUrl = null
        preloadedFormat = null
        retryCount = 0
        pendingAutoPlay = true
        activeOutcomeSong = nextSong
        activeOutcomeDurationMs = nextSong.durationSeconds * 1000L
        perfTapAtMs = SystemClock.elapsedRealtime()
        perfResolveDoneAtMs = perfTapAtMs
        perfFirstAudioLoggedForGen = newGen
        perfRebufferStartMs = 0L

        perfLog("auto_transition from=${curSong?.id ?: "-"} to=${nextSong.id} gen=$newGen")

        _state.update {
            it.copy(
                currentIndex = matchedIdx,
                positionMs = 0L,
                durationMs = nextSong.durationSeconds * 1000L,
                format = fmt ?: it.format,
                error = null,
                isPlaying = player.isPlaying,
                isBuffering = player.playbackState == Player.STATE_BUFFERING,
                isVideoLoading = false,
                videoError = null,
            )
        }

        nextSong.videoId?.let { applyLoudness(it) }
        persistStateAsync()
        scope.launch {
            trimPlayedPlayerItems()
            runCatching { repository.recordPlayed(nextSong, 0L) }
        }
        refillRadioIfNeeded(matchedIdx)
        topUpRadioIfNeeded()
        schedulePreload()
    }

    private fun loadAndPlay(
        index: Int,
        seekToMs: Long = 0L,
        autoPlay: Boolean = true,
        resetRetry: Boolean = true,
        fromSongId: String? = null,
    ) {
        val song = _state.value.queue.getOrNull(index) ?: return
        val tapStart = SystemClock.elapsedRealtime()
        cancelAllAsyncWork(clearPlayerItems = true)
        val myGen = ++generation
        pendingAutoPlay = autoPlay
        if (resetRetry) retryCount = 0

        perfTapAtMs = tapStart
        perfResolveDoneAtMs = 0L
        perfFirstAudioLoggedForGen = -1
        perfRebufferStartMs = 0L
        if (fromSongId != null && fromSongId != song.id) {
            perfLog("switch_start from=$fromSongId to=${song.id} gen=$myGen")
        }

        val keepVideo = preferredVideoMode
        activeOutcomeSong = song
        activeOutcomeDurationMs = song.durationSeconds * 1000L
        currentVideoUrl?.let { audioCache.clearVideoHeaders(it) }
        currentVideoUrl = null
        currentVideoSongId = null
        currentResolvedUrl = null

        // CRITICAL FIX: stop & clear previous media item SYNCHRONOUSLY before resolving the new track.
        // Prevents the old song from continuing to play or receiving Play/Pause/Error events!
        pendingResumeSeekMs = -1L
        pendingResumeSongId = null
        stopAndClearPlayerSync()

        _state.update {
            it.copy(
                currentIndex = index,
                positionMs = seekToMs.coerceAtLeast(0L),
                durationMs = song.durationSeconds * 1000L,
                format = null,
                error = null,
                isPlaying = false,
                isBuffering = true,
                isVideoMode = keepVideo,
                isVideoLoading = keepVideo,
                videoError = null,
                crossfadeProgress = 0f,
                crossfadeTargetSong = null,
                lastCrossfadedSongId = null,
            )
        }
        persistStateAsync()
        refillRadioIfNeeded(index)

        val cachedAtTap = audioCache.isCached(song.id)
        perfLog("tap_start song=${song.id} gen=$myGen cached=$cachedAtTap video=$keepVideo")

        loadJob = scope.launch {
            // Fast-path for offline-downloaded songs & device-stored local audio files (zero internet needed!).
            val offlineUri = offlineDownloadStore?.localUriFor(song.id)
            val localUri = offlineUri ?: song.localUri?.takeIf { it.isNotBlank() }
            if (localUri != null) {
                val isOfflineDl = offlineUri != null
                currentResolvedUrl = localUri
                bufferingSinceMs = SystemClock.elapsedRealtime()
                lastWatchdogPosMs = -1L
                val dlEntry = if (isOfflineDl) offlineDownloadStore.entryFor(song.id) else null
                _state.update {
                    it.copy(
                        isVideoMode = false,
                        isVideoLoading = false,
                        videoError = null,
                        format = PlaybackFormat(
                            codec = if (isOfflineDl) {
                                if (dlEntry?.mimeType?.contains("opus") == true) "Opus" else "AAC"
                            } else "Local",
                            mimeType = dlEntry?.mimeType ?: "audio/*",
                            container = if (isOfflineDl) "Offline" else "Device",
                            bitrateKbps = dlEntry?.bitrateKbps ?: 0,
                            sampleRateHz = 0,
                            isCached = true,
                            sourceLabel = if (isOfflineDl) "Offline Download" else "Local Device",
                        ),
                    )
                }
                player.setMediaSource(buildAudioSource(song, localUri), seekToMs.coerceAtLeast(0L))
                player.prepare()
                player.playWhenReady = pendingAutoPlay
                lastLoudnessGainDb = null
                return@launch
            }

            val videoId = song.videoId?.takeIf { it.isNotBlank() }
            if (videoId == null) {
                if (myGen == generation) {
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            isPlaying = false,
                            isVideoLoading = false,
                            error = "This track isn't available for streaming.",
                        )
                    }
                }
                return@launch
            }

            if (streamOnWifiOnly && SaturnBridge.isMetered() && !cachedAtTap) {
                if (myGen == generation) {
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            isPlaying = false,
                            isVideoLoading = false,
                            error = "Wi-Fi only streaming is enabled. Connect to Wi-Fi or turn it off in Settings.",
                        )
                    }
                }
                return@launch
            }

            val parallelVideoJob = if (keepVideo) {
                async(Dispatchers.IO) { resolveBestVideo(song, videoId) }
            } else null

            val resolved: ResolveOutcome
            try {
                resolved = withContext(Dispatchers.IO) {
                    withTimeout(15_000) {
                        resolveBestStream(song, videoId, isPreload = false)
                    }
                }
            } catch (e: CancellationException) {
                parallelVideoJob?.cancel()
                throw e
            } catch (e: StreamResolver.PermanentlyUnplayableException) {
                parallelVideoJob?.cancel()
                perfLog("error song=${song.id} gen=$myGen code=unplayable msg=${e.message}")
                if (myGen == generation) {
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            isPlaying = false,
                            isVideoLoading = false,
                            error = e.message?.takeIf { m -> m.isNotBlank() } ?: "This track isn't playable.",
                        )
                    }
                }
                return@launch
            } catch (e: Throwable) {
                parallelVideoJob?.cancel()
                Log.e(TAG, "Stream resolution failed for ${song.title}: ${e.message}", e)
                if (myGen != generation) return@launch
                if (retryCount < MAX_AUTO_RETRIES) {
                    retryCount++
                    perfLog("retry song=${song.id} gen=$myGen attempt=$retryCount reason=resolve_failed")
                    forgetStream(videoId, wipeAll = retryCount >= MAX_AUTO_RETRIES)
                    loadAndPlay(index, seekToMs = seekToMs, autoPlay = pendingAutoPlay, resetRetry = false)
                    return@launch
                }
                perfLog("error song=${song.id} gen=$myGen code=resolve_exhausted msg=${e.message}")
                _state.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        isVideoLoading = false,
                        error = e.message?.takeIf { m -> m.isNotBlank() }
                            ?: "Couldn't stream this track right now. Tap play to retry.",
                    )
                }
                return@launch
            }

            if (myGen != generation) {
                parallelVideoJob?.cancel()
                return@launch
            }

            val choice = resolved.choice
            perfResolveDoneAtMs = SystemClock.elapsedRealtime()
            perfLog(
                "resolve_done song=${song.id} gen=$myGen ms=${resolved.elapsedMs} " +
                    "cacheHit=${resolved.cacheHit} deduped=${resolved.deduped} codec=${choice.codec}"
            )

            currentResolvedUrl = choice.url
            bufferingSinceMs = perfResolveDoneAtMs
            lastWatchdogPosMs = -1L

            _state.update {
                it.copy(
                    format = PlaybackFormat(
                        codec = choice.codec,
                        mimeType = if (choice.codec == "AAC") "audio/mp4" else "audio/webm",
                        container = choice.container,
                        bitrateKbps = choice.bitrateKbps,
                        sampleRateHz = 0,
                    ),
                )
            }

            val video = if (keepVideo && _state.value.isVideoMode) {
                runCatching { withTimeoutOrNull(4_000) { parallelVideoJob?.await() } }.getOrNull()
            } else {
                parallelVideoJob?.cancel()
                null
            }
            if (myGen != generation) return@launch

            if (video != null && _state.value.isVideoMode) {
                currentVideoUrl = video.url
                currentVideoSongId = song.id
                audioCache.registerVideoHeaders(video.url, video.headers)
                Log.d(TAG, "Auto-loaded video: ${video.width}x${video.height} ${video.mimeType} via ${video.profileId}")
                val cleanVideoMime = video.mimeType.substringBefore(';').trim().takeIf { it.isNotBlank() }
                val videoSource = ProgressiveMediaSource.Factory(videoDataSourceFactory, extractorsFactory)
                    .createMediaSource(
                        MediaItem.Builder()
                            .setMediaId("${song.id}#video")
                            .setUri(video.url)
                            .apply { if (cleanVideoMime != null) setMimeType(cleanVideoMime) }
                            .build()
                    )
                val audioSource = ProgressiveMediaSource.Factory(audioDataSourceFactory, extractorsFactory)
                    .createMediaSource(buildMediaItem(song, choice.url))
                player.setMediaSource(MergingMediaSource(true, videoSource, audioSource), seekToMs.coerceAtLeast(0L))
                _state.update { it.copy(isVideoLoading = false, videoError = null) }
            } else {
                player.setMediaItem(buildMediaItem(song, choice.url), seekToMs.coerceAtLeast(0L))
                _state.update {
                    it.copy(
                        isVideoLoading = false,
                        videoError = if (keepVideo && _state.value.isVideoMode) "No music video for this track" else null,
                    )
                }
            }

            player.prepare()
            // Respect live pendingAutoPlay so rapid Pause during resolve is never ignored!
            player.playWhenReady = pendingAutoPlay
            applyLoudness(videoId)

            if (fromSongId != null && fromSongId != song.id) {
                perfLog(
                    "switch_latency from=$fromSongId to=${song.id} " +
                        "ms=${SystemClock.elapsedRealtime() - tapStart} fastPreload=false gen=$myGen"
                )
            }

            if (pendingAutoPlay) {
                scope.launch { runCatching { repository.recordPlayed(song, seekToMs) } }
            }
            schedulePreload()
            topUpRadioIfNeeded()
        }
    }

    private data class ResolvedChoice(
        val url: String,
        val codec: String,
        val container: String,
        val bitrateKbps: Int,
    )

    private data class CachedStream(
        val choice: ResolvedChoice,
        val resolvedAtMs: Long,
    )

    private data class CachedVideoStream(
        val stream: InnerTubeXResolver.VideoStream,
        val resolvedAtMs: Long,
    )

    private data class ResolveOutcome(
        val choice: ResolvedChoice,
        val elapsedMs: Long,
        val cacheHit: Boolean,
        val deduped: Boolean,
    )

    private fun forgetStream(videoId: String, wipeAll: Boolean = false) {
        resolvedStreamCache.remove(videoId)
        resolvedVideoCache.remove(videoId)
        if (wipeAll) {
            resolvedStreamCache.clear()
            resolvedVideoCache.clear()
            StreamResolver.forgetResolved()
        } else {
            StreamResolver.forget(videoId)
        }
    }

    /**
     * Resolves via BitChord's [StreamResolver] with:
     * - 15-minute engine TTL cache
     * - In-flight request deduplication (preload & tap share 1 request!)
     * - Safe `resolveScope` so cancelling a preload waiter never kills an active foreground resolve.
     */
    private suspend fun resolveBestStream(
        song: Song,
        videoId: String,
        isPreload: Boolean,
    ): ResolveOutcome {
        val startMs = SystemClock.elapsedRealtime()
        val now = startMs

        resolvedStreamCache[videoId]?.let { cached ->
            if (now - cached.resolvedAtMs < STREAM_URL_TTL_MS) {
                return ResolveOutcome(
                    choice = cached.choice,
                    elapsedMs = SystemClock.elapsedRealtime() - startMs,
                    cacheHit = true,
                    deduped = false,
                )
            } else {
                resolvedStreamCache.remove(videoId)
            }
        }

        val existing = inFlightResolves[videoId]
        if (existing != null) {
            val choice = existing.await()
            return ResolveOutcome(
                choice = choice,
                elapsedMs = SystemClock.elapsedRealtime() - startMs,
                cacheHit = false,
                deduped = true,
            )
        }

        val deferred = CompletableDeferred<ResolvedChoice>()
        val raced = inFlightResolves.putIfAbsent(videoId, deferred)
        if (raced != null) {
            val choice = raced.await()
            return ResolveOutcome(
                choice = choice,
                elapsedMs = SystemClock.elapsedRealtime() - startMs,
                cacheHit = false,
                deduped = true,
            )
        }

        resolveScope.launch {
            try {
                val url = StreamResolver.resolve(videoId)
                val fmt = initialFormatFor(url)
                val choice = ResolvedChoice(
                    url = url,
                    codec = fmt.codec,
                    container = fmt.container,
                    bitrateKbps = 0,
                )
                resolvedStreamCache[videoId] = CachedStream(choice, SystemClock.elapsedRealtime())
                deferred.complete(choice)
            } catch (e: Throwable) {
                deferred.completeExceptionally(e)
            } finally {
                inFlightResolves.remove(videoId, deferred)
            }
        }

        val choice = deferred.await()
        return ResolveOutcome(
            choice = choice,
            elapsedMs = SystemClock.elapsedRealtime() - startMs,
            cacheHit = false,
            deduped = false,
        )
    }

    private fun initialFormatFor(url: String): PlaybackFormat {
        val mime = Uri.parse(url).getQueryParameter("mime").orEmpty().lowercase()
        val isMp4 = mime.contains("mp4") || mime.contains("m4a")
        return PlaybackFormat(
            codec = if (isMp4) "AAC" else "Opus",
            mimeType = if (isMp4) "audio/mp4" else "audio/webm",
            container = if (isMp4) "M4A" else "WebM",
            bitrateKbps = 0,
            sampleRateHz = 0,
        )
    }

    private fun buildMediaItem(song: Song, url: String): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artistName)
            .setAlbumTitle(song.albumTitle)
            .apply {
                song.artworkUrl?.let { art ->
                    setArtworkUri(Uri.parse(art.artworkAt(PLAYER_ART_PX) ?: art))
                }
            }
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .build()
        return MediaItem.Builder()
            .setMediaId(song.id)
            .setCustomCacheKey(song.id)
            .setUri(url)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun applyLoudness(videoId: String?) {
        val sessionId = player.audioSessionId
        if (!normalizeVolume) {
            lastLoudnessGainDb = null
            runCatching { loudnessEnhancer?.enabled = false }
            runCatching { loudnessEnhancer?.release() }
            loudnessEnhancer = null
            return
        }
        if (sessionId == 0) return
        if (loudnessEnhancer == null) {
            loudnessEnhancer = runCatching { LoudnessEnhancer(sessionId) }.getOrNull()
        }
        val db = videoId?.let { StreamResolver.loudnessDbFor(it) } ?: run {
            lastLoudnessGainDb = null
            return
        }
        runCatching {
            val gainMb = (-(db * 100.0).toInt() + 200).coerceIn(-600, 900)
            lastLoudnessGainDb = gainMb / 100f
            loudnessEnhancer?.setTargetGain(gainMb)
            loudnessEnhancer?.enabled = true
        }
    }

    private fun syncAudioDiagnostics() {
        val song = _state.value.currentSong ?: return
        val cached = audioCache.isCached(song.id)
        val sp = lastSpatialStatus
        val active = spatialAudioProcessor.isActivelyProcessing()
        _state.update { current ->
            val existing = current.format ?: return@update current
            current.copy(
                format = existing.copy(
                    isCached = cached,
                    loudnessGainDb = if (normalizeVolume) lastLoudnessGainDb else null,
                    normalizeEnabled = normalizeVolume,
                    spatialEnabled = currentSpatialUserEnabled,
                    spatialActuallyActive = active,
                    spatialOutputType = formatOutputType(sp.outputType),
                    spatialIsHeadphones = sp.isHeadphoneOutput,
                    androidSpatializerAvailable = sp.androidSpatializerAvailable,
                    androidSpatializerEnabled = sp.androidSpatializerEnabled,
                    nativeSpatializerHandlingTrack = sp.nativeHandlingCurrentTrack,
                )
            )
        }
    }

    private fun formatOutputType(raw: String): String = when (raw) {
        "bluetooth_a2dp" -> "Bluetooth A2DP"
        "ble_headset" -> "Bluetooth LE Audio"
        "wired_headphones" -> "Wired Headphones"
        "wired_headset" -> "Wired Headset"
        "usb_headset" -> "USB Audio"
        "hearing_aid" -> "Hearing Aid"
        "speaker" -> "Built-in Speaker"
        else -> raw.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }

    /**
     * Real single-player gapless preloading:
     * 1. Cancels stale preloads & keeps only current + next track prefetches alive.
     * 2. Resolves next track's URL via the deduplicated cache/resolver.
     * 3. Warms opening bytes into [SaturnAudioCache] (adaptive Wi-Fi/metered/Data Saver).
     * 4. Appends the resolved [MediaItem] at `currentMediaItemIndex + 1` in [player] for instant transition!
     */
    private fun schedulePreload() {
        val snapshot = _state.value
        val curSong = snapshot.currentSong ?: return
        val inVideoMode = snapshot.isVideoMode
        if (!preloadEnabled || (!inVideoMode && !gaplessEnabled) || snapshot.repeatMode == RepeatMode.ONE || snapshot.queue.size <= 1) {
            cancelPreload(clearPlayerItems = true)
            return
        }
        val nextIdx = resolveNextIndex(snapshot, includeRepeatOne = false) ?: run {
            cancelPreload(clearPlayerItems = true)
            return
        }
        val nextSong = snapshot.queue.getOrNull(nextIdx) ?: return
        if (nextSong.id == curSong.id) return
        val nextVideoId = nextSong.videoId?.takeIf { it.isNotBlank() } ?: return

        // Already preloaded (and attached when gapless-only audio mode) for this exact next song.
        val needsAttach = !inVideoMode && crossfadeSeconds == 0
        if (preloadedSongId == nextSong.id && (!needsAttach || hasTrailingPlayerItem(nextSong.id))) return

        preloadJob?.cancel()
        audioCache.cancelPrefetchesExcept(setOf(curSong.id, nextSong.id))
        val myGen = generation

        preloadJob = scope.launch {
            val currentCached = audioCache.isCached(curSong.id)
            val delayMs = when {
                currentCached -> 180L
                SaturnBridge.isMetered() -> 2_000L
                else -> 900L
            }
            delay(delayMs)
            if (myGen != generation || _state.value.repeatMode == RepeatMode.ONE) {
                return@launch
            }
            // Re-verify target is still the live next track.
            val liveSnap = _state.value
            val liveNextIdx = resolveNextIndex(liveSnap, includeRepeatOne = false) ?: return@launch
            val liveNext = liveSnap.queue.getOrNull(liveNextIdx) ?: return@launch
            if (liveNext.id != nextSong.id) return@launch

            val resolved = try {
                withContext(Dispatchers.IO) {
                    withTimeout(15_000) {
                        resolveBestStream(liveNext, nextVideoId, isPreload = true)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                perfLog("preload_failed song=${liveNext.id} err=${e.message}")
                return@launch
            }

            if (myGen != generation || _state.value.repeatMode == RepeatMode.ONE) {
                return@launch
            }
            val verifyIdx = resolveNextIndex(_state.value, includeRepeatOne = false) ?: return@launch
            if (_state.value.queue.getOrNull(verifyIdx)?.id != liveNext.id) return@launch

            val url = resolved.choice.url
            val fmt = initialFormatFor(url)
            preloadedSongId = liveNext.id
            preloadedUrl = url
            preloadedFormat = fmt

            val stillVideoMode = _state.value.isVideoMode
            // In Crossfade or Video mode, keep active deck strictly single-item so ExoPlayer
            // NEVER attaches an audio-only item onto a MergingMediaSource or replays twice.
            if (stillVideoMode || crossfadeSeconds > 0) {
                clearTrailingPlayerItems()
            } else if (player.playbackState != Player.STATE_IDLE &&
                mediaMatchesSong(player.currentMediaItem, curSong.id)
            ) {
                clearTrailingPlayerItems()
                player.addMediaItem(buildMediaItem(liveNext, url))
            }

            // Warm opening audio bytes without re-resolving the URL (in both audio & video mode!).
            audioCache.warmOpeningBytes(liveNext, url, delayMs = 0L) { warmedBytes ->
                perfLog(
                    "preload_done song=${liveNext.id} gen=$myGen videoMode=$stillVideoMode " +
                        "resolveMs=${resolved.elapsedMs} cacheHit=${resolved.cacheHit} warmBytes=$warmedBytes"
                )
            }

            // While watching in Video mode, also pre-resolve the next track's video stream URL
            // so skipping forward starts both audio & video near-instantly.
            if (stillVideoMode && !SaturnBridge.isDataSaver()) {
                launch(Dispatchers.IO) {
                    runCatching {
                        withTimeoutOrNull(12_000) { resolveBestVideo(liveNext, nextVideoId) }
                    }
                }
            }
        }
    }

    private fun cancelPreload(clearPlayerItems: Boolean) {
        preloadJob?.cancel()
        preloadJob = null
        preloadedSongId = null
        preloadedUrl = null
        preloadedFormat = null
        if (clearPlayerItems) {
            clearTrailingPlayerItems()
        }
        val keep = _state.value.currentSong?.id?.let { setOf(it) } ?: emptySet()
        audioCache.cancelPrefetchesExcept(keep)
    }

    private fun hasTrailingPlayerItem(songId: String): Boolean {
        val nextIdx = player.currentMediaItemIndex + 1
        return nextIdx < player.mediaItemCount && mediaMatchesSong(player.getMediaItemAt(nextIdx), songId)
    }

    private fun clearTrailingPlayerItems() {
        val keepThrough = player.currentMediaItemIndex
        if (keepThrough >= 0 && player.mediaItemCount > keepThrough + 1) {
            player.removeMediaItems(keepThrough + 1, player.mediaItemCount)
        }
    }

    private fun trimPlayedPlayerItems() {
        val curIdx = player.currentMediaItemIndex
        if (curIdx > 0 && curIdx < player.mediaItemCount) {
            player.removeMediaItems(0, curIdx)
        }
    }

    private fun topUpRadioIfNeeded() {
        val snapshot = _state.value
        if (!snapshot.radioEnabled) return
        if (snapshot.queue.size - snapshot.currentIndex > 4) return
        if (radioJob?.isActive == true) return
        val seed = snapshot.queue.lastOrNull() ?: snapshot.currentSong ?: return
        radioJob = scope.launch {
            val existing = _state.value.queue.mapTo(HashSet()) { it.id }
            val more = fetchSmartRadio(seed, isMixMode = false, excludeIds = existing)
            if (more.isNotEmpty() && _state.value.radioEnabled) {
                radioQueuedIds += more.map { it.id }
                _state.update { it.copy(queue = (it.queue + more).distinctBy { s -> s.id }) }
                persistStateAsync()
                schedulePreload()
            }
        }
    }

    private fun advanceWithRadio(autoPlay: Boolean) {
        val seed = _state.value.currentSong ?: return
        val myGen = generation
        advanceRadioJob?.cancel()
        advanceRadioJob = scope.launch {
            val existing = _state.value.queue.mapTo(HashSet()) { it.id }
            val more = fetchSmartRadio(seed, isMixMode = false, excludeIds = existing)
            if (myGen != generation) return@launch
            if (more.isNotEmpty()) {
                radioQueuedIds += more.map { it.id }
                _state.update { it.copy(queue = (it.queue + more).distinctBy { s -> s.id }) }
                persistStateAsync()
                val next = resolveNextIndex(_state.value, includeRepeatOne = false)
                if (next != null) {
                    loadAndPlay(next, autoPlay = autoPlay, resetRetry = true, fromSongId = seed.id)
                }
            } else {
                _state.update { it.copy(isPlaying = false, isBuffering = false) }
            }
        }
    }

    private fun resolveNextIndex(snapshot: PlayerState, includeRepeatOne: Boolean): Int? {
        val size = snapshot.queue.size
        if (size == 0) return null
        if (includeRepeatOne && snapshot.repeatMode == RepeatMode.ONE) return snapshot.currentIndex
        if (snapshot.shuffle && size > 1) {
            // Deterministic per-position shuffle selection during preload by hashing current song ID.
            val seed = snapshot.currentSong?.id?.hashCode()?.toLong() ?: snapshot.currentIndex.toLong()
            val rng = Random(seed)
            repeat(8) {
                val roll = rng.nextInt(size)
                if (roll != snapshot.currentIndex) return roll
            }
            return (snapshot.currentIndex + 1) % size
        }
        if (snapshot.currentIndex < size - 1) return snapshot.currentIndex + 1
        return if (snapshot.repeatMode == RepeatMode.ALL) 0 else null
    }

    private fun onTrackEnded() {
        flushCurrentOutcome(wasUserSkip = false)
        val snapshot = _state.value
        val curSongId = snapshot.currentSong?.id
        val next = resolveNextIndex(snapshot, includeRepeatOne = true)
        if (next != null) {
            loadAndPlay(next, autoPlay = true, resetRetry = true, fromSongId = curSongId)
        } else if (snapshot.radioEnabled || autoplaySimilar) {
            advanceWithRadio(autoPlay = true)
        }
    }

    private fun onDecodedFormat(format: Format) {
        val mime = format.sampleMimeType.orEmpty()
        val song = _state.value.currentSong
        val cached = song?.let { audioCache.isCached(it.id) } ?: false
        val sp = lastSpatialStatus
        val itag = currentResolvedUrl?.let { runCatching { Uri.parse(it).getQueryParameter("itag")?.toIntOrNull() }.getOrNull() } ?: 0
        val bitDepth = when (format.pcmEncoding) {
            C.ENCODING_PCM_16BIT -> 16
            C.ENCODING_PCM_24BIT -> 24
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 32
            else -> 0
        }
        val encodingLabel = when (format.pcmEncoding) {
            C.ENCODING_PCM_16BIT -> "16-bit PCM"
            C.ENCODING_PCM_24BIT -> "24-bit PCM"
            C.ENCODING_PCM_32BIT -> "32-bit PCM"
            C.ENCODING_PCM_FLOAT -> "32-bit Float"
            else -> ""
        }
        val realBitrateKbps = format.bitrate.takeIf { it > 0 }?.div(1000)
            ?: format.averageBitrate.takeIf { it > 0 }?.div(1000)
            ?: format.peakBitrate.takeIf { it > 0 }?.div(1000)
            ?: 0
        val sourceBitrateKbps = song?.videoId?.let { NerdStats.pickedBitrateKbps(it) } ?: 0

        _state.update { current ->
            val existing = current.format
            val codec = when {
                format.codecs?.contains("opus", ignoreCase = true) == true || mime.contains("opus") -> "Opus"
                format.codecs?.contains("mp4a", ignoreCase = true) == true || mime.contains("mp4a") -> "AAC"
                mime.contains("flac") -> "FLAC"
                mime.contains("mpeg") -> "MP3"
                else -> existing?.codec ?: "Audio"
            }
            val container = when {
                mime.contains("webm") -> "WebM"
                mime.contains("mp4") -> "M4A"
                mime.contains("ogg") -> "Ogg"
                else -> existing?.container ?: "Audio"
            }
            val srcLabel = "YouTube Music · $codec/$container"
            current.copy(
                format = PlaybackFormat(
                    codec = codec,
                    mimeType = mime.ifBlank { existing?.mimeType.orEmpty() },
                    container = container,
                    bitrateKbps = realBitrateKbps.takeIf { it > 0 } ?: existing?.bitrateKbps ?: 0,
                    sampleRateHz = format.sampleRate.takeIf { it > 0 } ?: existing?.sampleRateHz ?: 0,
                    itag = itag.takeIf { it > 0 } ?: existing?.itag ?: 0,
                    channelCount = format.channelCount.takeIf { it > 0 } ?: existing?.channelCount ?: 0,
                    bitDepth = bitDepth.takeIf { it > 0 } ?: existing?.bitDepth ?: 0,
                    encodingLabel = encodingLabel.ifBlank { existing?.encodingLabel.orEmpty() },
                    isCached = cached,
                    sourceLabel = srcLabel,
                    sourceBitrateKbps = sourceBitrateKbps.takeIf { it > 0 } ?: existing?.sourceBitrateKbps ?: 0,
                    loudnessGainDb = if (normalizeVolume) lastLoudnessGainDb else null,
                    normalizeEnabled = normalizeVolume,
                    spatialEnabled = currentSpatialUserEnabled,
                    spatialActuallyActive = spatialAudioProcessor.isActivelyProcessing(),
                    spatialOutputType = formatOutputType(sp.outputType),
                    spatialIsHeadphones = sp.isHeadphoneOutput,
                    androidSpatializerAvailable = sp.androidSpatializerAvailable,
                    androidSpatializerEnabled = sp.androidSpatializerEnabled,
                    nativeSpatializerHandlingTrack = sp.nativeHandlingCurrentTrack,
                )
            )
        }
    }

    private fun handlePlayerError(error: PlaybackException) {
        Log.e(TAG, "Playback error ${error.errorCodeName}: ${error.message}", error)
        val snapshot = _state.value
        val song = snapshot.currentSong
        val httpCode = (error.cause as? HttpDataSource.InvalidResponseCodeException)?.responseCode
            ?: (error.cause?.cause as? HttpDataSource.InvalidResponseCodeException)?.responseCode
        val resumePos = runCatching { player.currentPosition }
            .getOrDefault(snapshot.positionMs)
            .coerceAtLeast(0L)

        perfLog("error song=${song?.id ?: "-"} code=${error.errorCodeName} http=$httpCode posMs=$resumePos")

        if (httpCode != null) {
            currentResolvedUrl?.let { StreamResolver.onPlaybackRefused(it, httpCode) }
        }
        val videoId = song?.videoId
        if (videoId != null && retryCount < MAX_AUTO_RETRIES) {
            retryCount++
            perfLog("retry song=${song.id} attempt=$retryCount reason=player_error_${error.errorCodeName}")
            if (httpCode != null || error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED) {
                audioCache.remove(song.id)
            }
            forgetStream(videoId, wipeAll = retryCount >= MAX_AUTO_RETRIES)
            loadAndPlay(
                index = snapshot.currentIndex,
                seekToMs = resumePos,
                autoPlay = pendingAutoPlay,
                resetRetry = false,
            )
            return
        }
        pendingAutoPlay = false
        _state.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                error = "Playback failed. Tap play to retry.",
            )
        }
    }

    // ---------------------------------------------------------------- loops & persistence

    private suspend fun restoreState() {
        val saved = runCatching { repository.loadPlayerState() }.getOrNull() ?: return
        if (userInteracted || _state.value.queue.isNotEmpty()) return
        val songs = runCatching { repository.songsByIds(saved.queueIds) }.getOrDefault(emptyList())
        if (songs.isEmpty() || userInteracted || _state.value.queue.isNotEmpty()) return
        val currentId = saved.queueIds.getOrNull(saved.currentIndex)
        val idx = songs.indexOfFirst { it.id == currentId }
            .let { if (it >= 0) it else saved.currentIndex.coerceIn(0, songs.lastIndex) }
        _state.update {
            it.copy(
                queue = songs,
                currentIndex = idx,
                positionMs = saved.positionMs.coerceAtLeast(0L),
                durationMs = songs[idx].durationSeconds * 1000L,
                shuffle = saved.shuffle,
                repeatMode = saved.repeatMode,
                radioEnabled = saved.radioEnabled,
                isVideoMode = preferredVideoMode,
                isPlaying = false,
                isBuffering = false,
            )
        }
    }

    private fun persistStateAsync() {
        val s = _state.value
        val persisted = PersistedPlayerState(
            queueIds = s.queue.map { it.id },
            currentIndex = s.currentIndex,
            positionMs = s.positionMs,
            shuffle = s.shuffle,
            repeatMode = s.repeatMode,
            radioEnabled = s.radioEnabled,
            radioSeedId = radioSeed?.id,
        )
        scope.launch { runCatching { repository.savePlayerState(persisted) } }
    }

    private suspend fun positionLoop() {
        while (currentCoroutineContext().isActive) {
            val s = _state.value
            val now = SystemClock.elapsedRealtime()
            val curSong = s.currentSong
            if (curSong != null && player.mediaItemCount > 0 && mediaMatchesSong(player.currentMediaItem, curSong.id)) {
                val st = player.playbackState
                val pos = player.currentPosition.coerceAtLeast(0L)
                val dur = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: s.durationMs

                // Buffering watchdog: recover cleanly at the exact playback position after >9s stall.
                // Check live `player.isPlaying` (not stale UI flag) so stuck tracks never spin forever.
                if (st == Player.STATE_BUFFERING && !player.isPlaying && player.playWhenReady) {
                    if (lastWatchdogPosMs != pos) {
                        lastWatchdogPosMs = pos
                        bufferingSinceMs = now
                    } else if (bufferingSinceMs > 0L && now - bufferingSinceMs > 9_000L) {
                        bufferingSinceMs = now
                        val videoId = curSong.videoId
                        if (videoId != null && retryCount < MAX_AUTO_RETRIES) {
                            Log.w(TAG, "Buffering watchdog triggered for '${curSong.title}' at ${pos}ms")
                            retryCount++
                            perfLog("retry song=${curSong.id} attempt=$retryCount reason=watchdog_stall posMs=$pos")
                            forgetStream(videoId, wipeAll = retryCount >= MAX_AUTO_RETRIES)
                            currentVideoUrl = null
                            loadAndPlay(s.currentIndex, seekToMs = pos, autoPlay = pendingAutoPlay, resetRetry = false)
                        } else {
                            pendingAutoPlay = false
                            _state.update {
                                it.copy(
                                    isBuffering = false,
                                    isPlaying = false,
                                    error = "Stream timed out. Tap play to retry.",
                                )
                            }
                        }
                    }
                } else {
                    bufferingSinceMs = 0L
                    lastWatchdogPosMs = pos
                }

                // Throttle state updates to reduce unnecessary Compose recompositions.
                if (st == Player.STATE_READY || st == Player.STATE_BUFFERING) {
                    if (kotlin.math.abs(pos - s.positionMs) >= 250L || dur != s.durationMs) {
                        _state.update { it.copy(positionMs = pos, durationMs = dur) }
                    }

                    // Trigger smooth equal-power crossfade near end of track when ready.
                    maybeStartCrossfade(curSong, pos, dur)
                }
            }
            delay(
                when {
                    s.isPlaying && crossfadeSeconds > 0 -> 200L
                    s.isPlaying -> 400L
                    s.isBuffering -> 500L
                    else -> 1_800L
                }
            )
        }
    }

    private fun ensureCrossfadePlayer(): ExoPlayer {
        crossfadePlayer?.let { return it }
        val sp = SpatialAudioProcessor().also { wireSpatialCallbacks(it) }
        spareSpatialProcessor = sp
        return buildDeckPlayer(sp, handleFocus = false).also {
            it.volume = 0f
            crossfadePlayer = it
        }
    }

    private fun buildCrossfadeSource(nextSong: Song, nextUrl: String): androidx.media3.exoplayer.source.MediaSource {
        val audioSource = buildAudioSource(nextSong, nextUrl)
        if (!preferredVideoMode || nextSong.isLocal) {
            crossfadeWarmedVideoSongId = null
            return audioSource
        }
        val videoId = nextSong.videoId?.takeIf { it.isNotBlank() } ?: run {
            crossfadeWarmedVideoSongId = null
            return audioSource
        }
        val cachedVideo = resolvedVideoCache[videoId]?.takeIf {
            SystemClock.elapsedRealtime() - it.resolvedAtMs < STREAM_URL_TTL_MS
        }?.stream ?: run {
            crossfadeWarmedVideoSongId = null
            return audioSource
        }
        audioCache.registerVideoHeaders(cachedVideo.url, cachedVideo.headers)
        val cleanMime = cachedVideo.mimeType.substringBefore(';').trim().takeIf { it.isNotBlank() }
        val videoSource = ProgressiveMediaSource.Factory(videoDataSourceFactory, extractorsFactory)
            .createMediaSource(
                MediaItem.Builder()
                    .setMediaId("${nextSong.id}#video")
                    .setUri(cachedVideo.url)
                    .apply { if (cleanMime != null) setMimeType(cleanMime) }
                    .build()
            )
        crossfadeWarmedVideoSongId = nextSong.id
        return MergingMediaSource(true, videoSource, audioSource)
    }

    private fun maybeStartCrossfade(curSong: Song, posMs: Long, durMs: Long) {
        if (isCrossfading || crossfadeSeconds <= 0) return
        val snap = _state.value
        if (snap.repeatMode == RepeatMode.ONE || snap.queue.size <= 1) return
        if (!player.isPlaying || player.playbackState != Player.STATE_READY) return
        val fadeMs = crossfadeSeconds * 1_000L
        if (durMs < fadeMs * 2L + 4_000L) return
        val remainingMs = durMs - posMs

        val nextIdx = resolveNextIndex(snap, includeRepeatOne = false) ?: return
        val nextSong = snap.queue.getOrNull(nextIdx) ?: return
        if (nextSong.id == curSong.id) return
        val nextUrl = nextSong.localUri?.takeIf { it.isNotBlank() }
            ?: preloadedUrl?.takeIf { preloadedSongId == nextSong.id }
            ?: return

        // BitChord-style pre-warming: load incoming track onto standby deck BEFORE the fade starts
        // so the volume ramp starts on the exact millisecond with zero buffering silence!
        val warmLeadMs = fadeMs + 4_000L
        if (remainingMs in (fadeMs + 150L)..warmLeadMs && crossfadeWarmedSongId != nextSong.id) {
            crossfadeWarmedSongId = nextSong.id
            val deck = ensureCrossfadePlayer()
            deck.setPlaybackSpeed(_state.value.speed)
            deck.volume = 0f
            deck.playWhenReady = false
            deck.setMediaSource(buildCrossfadeSource(nextSong, nextUrl), 0L)
            deck.prepare()
            perfLog("crossfade_prewarm song=${nextSong.id} remainingMs=$remainingMs video=${crossfadeWarmedVideoSongId == nextSong.id}")
            return
        }

        if (remainingMs > fadeMs || remainingMs < 900L) return

        val effectiveFadeMs = remainingMs.coerceIn(900L, fadeMs)
        startDeckCrossfade(
            curSong = curSong,
            nextIdx = nextIdx,
            nextSong = nextSong,
            nextUrl = nextUrl,
            effectiveFadeMs = effectiveFadeMs,
            reason = "auto",
        )
    }

    /**
     * Smooth crossfade when the user taps Next while Crossfade is ON:
     * Keeps the outgoing track playing (no hard stop / fresh restart!), resolves the incoming track
     * if not already preloaded, fades out outgoing while fading in incoming on the spare deck,
     * and swaps live decks with zero restart.
     */
    private fun tryCrossfadeOnSkip(prevSong: Song, nextIdx: Int, nextSong: Song): Boolean {
        if (nextSong.id == prevSong.id) return false
        val videoId = nextSong.videoId?.takeIf { it.isNotBlank() } ?: return false
        // Only crossfade on manual Next while the outgoing track is actively playing.
        if (!player.isPlaying || player.playbackState != Player.STATE_READY) return false

        // If an earlier crossfade is already running, cancel it cleanly before starting the new fade.
        if (isCrossfading) {
            cancelCrossfade()
        }

        val cachedUrl = preloadedUrl?.takeIf { preloadedSongId == nextSong.id }
            ?: resolvedStreamCache[videoId]?.takeIf {
                SystemClock.elapsedRealtime() - it.resolvedAtMs < STREAM_URL_TTL_MS
            }?.choice?.url

        val durMs = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: _state.value.durationMs
        val posMs = player.currentPosition.coerceAtLeast(0L)
        val remainingMs = if (durMs > 0L) (durMs - posMs).coerceAtLeast(400L) else 2_000L
        val targetFadeMs = minOf(crossfadeSeconds * 1_000L, 2_000L)
        val effectiveFadeMs = minOf(targetFadeMs, remainingMs).coerceAtLeast(350L)

        if (cachedUrl != null) {
            startDeckCrossfade(
                curSong = prevSong,
                nextIdx = nextIdx,
                nextSong = nextSong,
                nextUrl = cachedUrl,
                effectiveFadeMs = effectiveFadeMs,
                reason = "skip",
            )
            return true
        }

        // Not preloaded yet: keep outgoing track playing smoothly while resolving incoming URL!
        val myGen = generation
        loadJob?.cancel()
        loadJob = scope.launch {
            val resolved = try {
                withContext(Dispatchers.IO) {
                    withTimeout(12_000) {
                        resolveBestStream(nextSong, videoId, isPreload = false)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (myGen == generation) {
                    loadAndPlay(nextIdx, autoPlay = true, resetRetry = true, fromSongId = prevSong.id)
                }
                return@launch
            }
            if (myGen != generation) return@launch
            if (!player.playWhenReady) {
                loadAndPlay(nextIdx, autoPlay = pendingAutoPlay, resetRetry = true, fromSongId = prevSong.id)
                return@launch
            }
            val liveDur = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: _state.value.durationMs
            val livePos = player.currentPosition.coerceAtLeast(0L)
            val liveRem = if (liveDur > 0L) (liveDur - livePos).coerceAtLeast(400L) else 2_000L
            val liveFadeMs = minOf(targetFadeMs, liveRem).coerceAtLeast(350L)
            startDeckCrossfade(
                curSong = prevSong,
                nextIdx = nextIdx,
                nextSong = nextSong,
                nextUrl = resolved.choice.url,
                effectiveFadeMs = liveFadeMs,
                reason = "skip_resolved",
            )
        }
        return true
    }

    private fun startDeckCrossfade(
        curSong: Song,
        nextIdx: Int,
        nextSong: Song,
        nextUrl: String,
        effectiveFadeMs: Long,
        reason: String,
    ) {
        if (isCrossfading) return
        isCrossfading = true
        val myGen = generation
        perfLog("crossfade_start reason=$reason from=${curSong.id} to=${nextSong.id} durMs=$effectiveFadeMs")

        crossfadeJob?.cancel()
        crossfadeJob = scope.launch {
            try {
                val deck = ensureCrossfadePlayer()
                if (crossfadeWarmedSongId != nextSong.id) {
                    crossfadeWarmedSongId = nextSong.id
                    deck.setPlaybackSpeed(_state.value.speed)
                    deck.volume = 0f
                    deck.setMediaSource(buildCrossfadeSource(nextSong, nextUrl), 0L)
                    deck.prepare()
                }
                deck.playWhenReady = true

                val waitStart = SystemClock.elapsedRealtime()
                while (deck.playbackState != Player.STATE_READY &&
                    deck.playerError == null &&
                    SystemClock.elapsedRealtime() - waitStart < 3_500L
                ) {
                    val userPaused = !player.playWhenReady && player.playbackState != Player.STATE_ENDED
                    if (myGen != generation || userPaused) {
                        cancelCrossfade()
                        return@launch
                    }
                    delay(20L)
                }
                if (deck.playerError != null || deck.playbackState != Player.STATE_READY) {
                    perfLog("crossfade_abort reason=incoming_not_ready song=${nextSong.id}")
                    val outgoingEnded = player.playbackState == Player.STATE_ENDED
                    cancelCrossfade()
                    if (outgoingEnded && myGen == generation) {
                        loadAndPlay(nextIdx, autoPlay = true, resetRetry = true, fromSongId = curSong.id)
                    }
                    return@launch
                }

                // Equal-power sine/cosine volume automation + synced artwork crossfade progress!
                val fadeStart = SystemClock.elapsedRealtime()
                var lastUiPush = 0L
                while (true) {
                    val userPaused = !player.playWhenReady && player.playbackState != Player.STATE_ENDED
                    if (myGen != generation || userPaused) {
                        cancelCrossfade()
                        return@launch
                    }
                    val outgoingEnded = player.playbackState == Player.STATE_ENDED
                    val now = SystemClock.elapsedRealtime()
                    val p = if (outgoingEnded) {
                        1f
                    } else {
                        ((now - fadeStart).toFloat() / effectiveFadeMs.toFloat()).coerceIn(0f, 1f)
                    }
                    val angle = p * (Math.PI.toFloat() * 0.5f)
                    player.volume = baseVolume * kotlin.math.cos(angle)
                    deck.volume = baseVolume * kotlin.math.sin(angle)
                    if (now - lastUiPush >= 48L || p >= 1f) {
                        lastUiPush = now
                        _state.update { it.copy(crossfadeProgress = p, crossfadeTargetSong = nextSong) }
                    }
                    if (p >= 1f) break
                    delay(24L)
                }

                if (myGen != generation) {
                    cancelCrossfade()
                    return@launch
                }

                // TRUE ZERO-RESTART BITCHORD DECK SWAP:
                // The incoming deck (`deck`) is ALREADY smoothly playing Track B at 100% volume!
                // Promote it straight to `player` — NO re-prepare, NO seek, NO restart, NO double play!
                val outgoing = player
                val incoming = deck
                val outgoingSpatial = spatialAudioProcessor
                val incomingSpatial = spareSpatialProcessor ?: SpatialAudioProcessor().also { wireSpatialCallbacks(it) }

                outgoing.removeListener(playerListener)
                outgoing.removeAnalyticsListener(analyticsListener)
                // Release outgoing focus and stop outgoing FIRST so requesting focus on incoming
                // never races with an active outgoing deck on OEM AudioFocusManager implementations!
                outgoing.setAudioAttributes(mediaAudioAttributes, /* handleAudioFocus = */ false)
                suppressPlayerCallbacks = true
                try {
                    outgoing.playWhenReady = false
                    outgoing.stop()
                    outgoing.clearMediaItems()
                    outgoing.volume = 0f
                } finally {
                    suppressPlayerCallbacks = false
                }

                // Swap decks & Spatial Audio processors atomically on Main thread.
                player = incoming
                crossfadePlayer = outgoing
                spatialAudioProcessor = incomingSpatial
                spareSpatialProcessor = outgoingSpatial
                wireSpatialCallbacks(incomingSpatial)
                player.setAudioAttributes(mediaAudioAttributes, /* handleAudioFocus = */ true)
                player.volume = baseVolume
                player.playWhenReady = true
                player.play()
                player.addListener(playerListener)
                player.addAnalyticsListener(analyticsListener)

                // Rebind MediaSession onto the live active deck seamlessly.
                sessionPlayer = SaturnSessionPlayer(
                    player = player,
                    onNext = { skipNext() },
                    onPrevious = { skipPrevious() },
                )
                onSessionPlayerChanged?.invoke(sessionPlayer)

                // Reset loudness enhancer for the new deck's audioSessionId.
                runCatching { loudnessEnhancer?.release() }
                loudnessEnhancer = null

                flushCurrentOutcome(wasUserSkip = false)
                val newGen = ++generation
                currentResolvedUrl = nextUrl
                preloadedSongId = null
                preloadedUrl = null
                preloadedFormat = null
                crossfadeWarmedSongId = null
                retryCount = 0
                pendingAutoPlay = true
                isCrossfading = false
                activeOutcomeSong = nextSong
                activeOutcomeDurationMs = nextSong.durationSeconds * 1000L
                bufferingSinceMs = SystemClock.elapsedRealtime()
                lastWatchdogPosMs = -1L

                val swappedWithVideo = crossfadeWarmedVideoSongId == nextSong.id
                val cachedVidForNext = nextSong.videoId?.let { vid ->
                    resolvedVideoCache[vid]?.takeIf {
                        SystemClock.elapsedRealtime() - it.resolvedAtMs < STREAM_URL_TTL_MS
                    }?.stream
                }
                if (swappedWithVideo && cachedVidForNext != null) {
                    currentVideoUrl = cachedVidForNext.url
                    currentVideoSongId = nextSong.id
                } else {
                    currentVideoUrl?.let { audioCache.clearVideoHeaders(it) }
                    currentVideoUrl = null
                    currentVideoSongId = null
                }
                crossfadeWarmedVideoSongId = null
                val nextWantsVideo = preferredVideoMode && !nextSong.isLocal && !nextSong.videoId.isNullOrBlank()
                val livePlaying = player.isPlaying || (player.playWhenReady && player.playbackState == Player.STATE_READY)
                val fmt = initialFormatFor(nextUrl)
                _state.update {
                    it.copy(
                        currentIndex = nextIdx,
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                        durationMs = player.duration.takeIf { d -> d != C.TIME_UNSET && d > 0L }
                            ?: (nextSong.durationSeconds * 1000L),
                        format = fmt,
                        error = null,
                        isPlaying = livePlaying,
                        isBuffering = player.playbackState == Player.STATE_BUFFERING,
                        isVideoMode = nextWantsVideo,
                        isVideoLoading = nextWantsVideo && !swappedWithVideo,
                        videoError = null,
                        crossfadeProgress = 0f,
                        crossfadeTargetSong = null,
                        lastCrossfadedSongId = nextSong.id,
                    )
                }
                // If incoming deck only warmed audio (video wasn't cached yet), attach video smoothly
                // right at the current playback millisecond without resetting audio!
                if (nextWantsVideo && !swappedWithVideo) {
                    setVideoMode(true)
                }
                if (livePlaying) {
                    val nextDurMs = player.duration.takeIf { d -> d != C.TIME_UNSET && d > 0L }
                        ?: (nextSong.durationSeconds * 1000L)
                    ytHistoryReporter.onTrackPlaying(nextSong.videoId, nextDurMs)
                }

                // Post-swap guard: if an OEM focus handoff briefly pauses the promoted deck, resume immediately!
                scope.launch {
                    for (waitMs in longArrayOf(120L, 350L)) {
                        delay(waitMs)
                        if (newGen != generation || !pendingAutoPlay) return@launch
                        if (!player.isPlaying && player.playbackState == Player.STATE_READY && player.playerError == null) {
                            perfLog("crossfade_postswap_resume song=${nextSong.id} waitMs=$waitMs")
                            player.volume = baseVolume
                            player.playWhenReady = true
                            player.play()
                            _state.update { it.copy(isPlaying = true, isBuffering = false) }
                        }
                    }
                }
                perfLog("crossfade_done_swap reason=$reason song=${nextSong.id} gen=$newGen posMs=${player.currentPosition}")
                nextSong.videoId?.let { applyLoudness(it) }
                syncAudioDiagnostics()
                persistStateAsync()
                scope.launch { runCatching { repository.recordPlayed(nextSong, 0L) } }
                refillRadioIfNeeded(nextIdx)
                topUpRadioIfNeeded()
                schedulePreload()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                perfLog("crossfade_error err=${e.message}")
                cancelCrossfade()
            }
        }
    }

    private fun cancelCrossfade(releaseDeck: Boolean = false) {
        crossfadeJob?.cancel()
        crossfadeJob = null
        crossfadeWarmedSongId = null
        if (isCrossfading) {
            isCrossfading = false
            player.volume = baseVolume
        }
        if (_state.value.crossfadeProgress != 0f || _state.value.crossfadeTargetSong != null) {
            _state.update { it.copy(crossfadeProgress = 0f, crossfadeTargetSong = null) }
        }
        crossfadePlayer?.let { deck ->
            runCatching {
                deck.stop()
                deck.clearMediaItems()
                deck.volume = 0f
            }
            if (releaseDeck) {
                runCatching { deck.release() }
                crossfadePlayer = null
                spareSpatialProcessor = null
            }
        }
    }

    private suspend fun persistLoop() {
        while (currentCoroutineContext().isActive) {
            delay(5_000L)
            val s = _state.value
            if (s.queue.isNotEmpty() && s.isPlaying) {
                persistStateAsync()
                s.currentSong?.let { song ->
                    runCatching { repository.updatePlaybackProgress(song.id, s.positionMs) }
                }
            }
        }
    }

    private suspend fun sleepTimerLoop() {
        while (currentCoroutineContext().isActive) {
            val rem = SleepTimer.remainingMs()
            if (rem != null) {
                if (rem <= 0L) {
                    SleepTimer.cancel()
                    pendingAutoPlay = false
                    player.pause()
                    player.volume = baseVolume
                    _sleepTimerMillisLeft.value = null
                } else {
                    _sleepTimerMillisLeft.value = rem
                    if (!isCrossfading) {
                        val fade = SleepTimer.calculateFadeVolume(rem)
                        player.volume = baseVolume * fade
                    }
                }
            } else if (_sleepTimerMillisLeft.value != null) {
                _sleepTimerMillisLeft.value = null
                if (!isCrossfading) player.volume = baseVolume
            }
            delay(1_000L)
        }
    }

    private fun mediaMatchesSong(mediaItem: MediaItem?, songId: String): Boolean {
        val id = mediaItem?.mediaId ?: return false
        return id == songId || id == "$songId#video"
    }

    private fun stopAndClearPlayerSync() {
        suppressPlayerCallbacks = true
        try {
            player.playWhenReady = false
            player.stop()
            player.clearMediaItems()
        } finally {
            suppressPlayerCallbacks = false
        }
    }

    private fun cancelAllAsyncWork(clearPlayerItems: Boolean) {
        cancelCrossfade()
        loadJob?.cancel()
        loadJob = null
        videoJob?.cancel()
        videoJob = null
        advanceRadioJob?.cancel()
        advanceRadioJob = null
        cancelPreload(clearPlayerItems = clearPlayerItems)
    }

    private fun clearPlayback() {
        cancelAllAsyncWork(clearPlayerItems = true)
        radioJob?.cancel()
        radioQueuedIds.clear()
        radioSeed = null
        currentResolvedUrl = null
        currentVideoUrl?.let { audioCache.clearVideoHeaders(it) }
        currentVideoUrl = null
        currentVideoSongId = null
        pendingAutoPlay = false
        stopAndClearPlayerSync()
        _state.value = PlayerState(speed = _state.value.speed, volume = baseVolume)
        persistStateAsync()
    }

    private fun bindSessionService() {
        runCatching {
            val token = SessionToken(appContext, ComponentName(appContext, com.music.saturn.player.PlaybackService::class.java))
            val future = MediaController.Builder(appContext, token).buildAsync()
            controllerFuture = future
            future.addListener({ runCatching { future.get() } }, MoreExecutors.directExecutor())
        }
    }

    private fun perfLog(message: String) {
        if (BuildConfig.DEBUG) {
            Log.d(PERF_TAG, message)
        }
    }

    override fun release() {
        SleepTimer.cancel()
        cancelAllAsyncWork(clearPlayerItems = false)
        audioCache.cancelAllPrefetches()
        controllerFuture?.let { runCatching { MediaController.releaseFuture(it) } }
        controllerFuture = null
        resolvedStreamCache.clear()
        inFlightResolves.clear()
        spatialCompat.release()
        cancelCrossfade(releaseDeck = true)
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
        audioCache.release()
        resolveScope.cancel()
        scope.cancel()
        player.release()
    }

    companion object {
        private const val TAG = "BitChord-Player"
        private const val PERF_TAG = "SaturnPerf"
        private const val RESTART_THRESHOLD_MS = 3_000L
        private const val MAX_AUTO_RETRIES = 2
        private const val STREAM_URL_TTL_MS = 15L * 60L * 1000L
        // Exact BitChord farBufferingLoadControl() constants:
        private const val FAR_BUFFER_MS = 15 * 60 * 1000
        private const val FAR_BUFFER_BYTES = 8 * 1024 * 1024
        private const val BACK_BUFFER_MS = 30 * 1000
        private const val START_PLAYBACK_MS = 500
        private const val RESUME_PLAYBACK_MS = 2_000
    }
}

@OptIn(UnstableApi::class)
internal class SaturnSessionPlayer(
    player: Player,
    private val onNext: () -> Unit,
    private val onPrevious: () -> Unit,
) : ForwardingPlayer(player) {

    private val commands: Player.Commands = super.getAvailableCommands().buildUpon()
        .addAll(
            Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
            Player.COMMAND_SEEK_BACK,
            Player.COMMAND_SEEK_FORWARD,
        )
        .build()

    override fun getAvailableCommands(): Player.Commands = commands
    override fun isCommandAvailable(command: Int): Boolean = commands.contains(command)
    override fun seekToNext() = onNext()
    override fun seekToNextMediaItem() = onNext()
    override fun seekToPrevious() = onPrevious()
    override fun seekToPreviousMediaItem() = onPrevious()
}
