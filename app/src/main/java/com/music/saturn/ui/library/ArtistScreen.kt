package com.music.saturn.ui.library


import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.PLAYER_ART_PX
import com.music.saturn.SaturnApplication
import com.music.saturn.backend.BitChordMappers
import com.music.saturn.backend.SaturnRecommendationBrain
import com.music.saturn.backend.SubscribedArtistsStore
import com.music.saturn.components.AlbumCard
import com.music.saturn.components.ArtistCircle
import com.music.saturn.components.EmptyState
import com.music.saturn.components.LikeButton
import com.music.saturn.components.SaturnArtwork
import com.music.saturn.components.SaturnBitChordIcons
import com.music.saturn.components.SaturnCapsule
import com.music.saturn.components.SaturnMotion
import com.music.saturn.components.ShimmerBox
import com.music.saturn.components.SongListShimmer
import com.music.saturn.components.StaggeredEntrance
import com.music.saturn.components.formatDuration
import com.music.saturn.components.pressScale
import com.music.saturn.components.songClickable
import com.music.saturn.components.rememberShimmerBrush
import com.music.saturn.domain.model.Artist
import com.music.saturn.domain.model.ArtistDetail
import com.music.saturn.domain.model.Song
import com.music.saturn.domain.repository.MusicRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ArtistUiState(
    val detail: ArtistDetail? = null,
    val isSubscribed: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null,
)

class ArtistViewModel(
    private val repository: MusicRepository,
    private val subscribedStore: SubscribedArtistsStore,
    private val artistId: String,
    private val brain: SaturnRecommendationBrain? = null,
) : ViewModel() {

    private val loadState = MutableStateFlow(Triple<ArtistDetail?, Boolean, String?>(null, true, null))

    val uiState: StateFlow<ArtistUiState> = combine(
        loadState,
        subscribedStore.artists,
    ) { (detail, loading, err), subs ->
        val isSub = if (detail != null) {
            subs.any { it.id == detail.id || it.name.equals(detail.name, ignoreCase = true) }
        } else {
            subs.any { it.id == artistId }
        }
        ArtistUiState(
            detail = detail,
            isSubscribed = isSub,
            isLoading = loading,
            error = err,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        ArtistUiState(),
    )

    val likedIds: StateFlow<Set<String>> = repository.likedSongs()
        .map { songs -> songs.map { it.id }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    init {
        load()
    }

    fun retry() = load()

    private fun load() {
        viewModelScope.launch {
            loadState.value = Triple(null, true, null)
            loadState.value = try {
                val detail = repository.artistDetail(artistId)
                if (detail == null) {
                    Triple(null, false, "Artist details aren't available right now.")
                } else {
                    Triple(detail, false, null)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Triple(null, false, e.message ?: "Couldn't load artist page.")
            }
        }
    }

    fun toggleSubscribe() {
        val detail = loadState.value.first ?: return
        viewModelScope.launch {
            val nowSubscribed = subscribedStore.toggle(
                Artist(
                    id = detail.id,
                    name = detail.name,
                    artworkRes = BitChordMappers.FALLBACK_ART,
                    genre = detail.monthlyListeners ?: detail.subscriberCount ?: "Artist",
                    tagline = "Subscribed",
                    songIds = detail.topSongs.map { it.id },
                    artworkUrl = detail.bannerUrl,
                )
            )
            brain?.recordArtistSubscription(detail.name, nowSubscribed)
        }
    }

    fun toggleLike(songId: String) {
        viewModelScope.launch { repository.toggleLike(songId) }
    }

    companion object {
        fun factory(artistId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SaturnApplication
                ArtistViewModel(
                    repository = app.container.musicRepository,
                    subscribedStore = app.container.subscribedArtistsStore,
                    artistId = artistId,
                    brain = app.container.recommendationBrain,
                )
            }
        }
    }
}

/** Apple Music-style Artist screen: full-bleed portrait hero, Play & Shuffle pills, Star/Follow, clean hairlined sections. */
@Composable
fun ArtistScreen(
    state: ArtistUiState,
    likedIds: Set<String>,
    onBack: () -> Unit,
    onToggleSubscribe: () -> Unit,
    onSongClick: (Song, List<Song>) -> Unit,
    onShufflePlay: (List<Song>) -> Unit,
    onStartRadio: (Song) -> Unit,
    onToggleLike: (String) -> Unit,
    onOpenCollection: (type: String, id: String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = MaterialTheme.colorScheme.background
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val isDark = bg.luminance() < 0.5f
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val glassBg = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg),
    ) {
        AnimatedContent(
            targetState = Triple(state.isLoading, state.detail != null, state.error),
            transitionSpec = {
                (fadeIn(tween(240)) + scaleIn(SaturnMotion.ExpressiveFloat, 0.98f)) togetherWith
                    fadeOut(tween(160))
            },
            modifier = Modifier.fillMaxSize(),
            label = "appleArtistState",
        ) { (isLoading, hasDetail, error) ->
            when {
                isLoading -> ArtistLoadingSkeleton()
                !hasDetail -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(top = 80.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        EmptyState(
                            icon = Icons.Rounded.Person,
                            title = "Couldn't load artist",
                            message = error ?: "This artist isn't available right now.",
                        )
                        SaturnCapsule(text = "Try again", onClick = onRetry)
                    }
                }
                else -> {
                    val detail = state.detail!!
                    var showAllSongs by remember(detail.id) { mutableStateOf(false) }
                    var bioExpanded by remember(detail.id) { mutableStateOf(false) }
                    val displayedSongs = if (showAllSongs) detail.topSongs else detail.topSongs.take(6)

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 120.dp + navBottom),
                    ) {
                        // Full-bleed Apple Music portrait hero melting cleanly into page background.
                        item(key = "artist-hero") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(380.dp),
                            ) {
                                SaturnArtwork(
                                    artworkRes = BitChordMappers.FALLBACK_ART,
                                    artworkUrl = detail.bannerUrl,
                                    contentDescription = detail.name,
                                    shape = RoundedCornerShape(0.dp),
                                    contentScale = ContentScale.Crop,
                                    artworkPx = PLAYER_ART_PX,
                                    showFallbackIcon = false,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(110.dp)
                                        .background(
                                            Brush.verticalGradient(
                                                0.0f to Color.Black.copy(alpha = 0.48f),
                                                1.0f to Color.Transparent,
                                            )
                                        ),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0.00f to Color.Transparent,
                                                0.45f to bg.copy(alpha = 0.14f),
                                                0.78f to bg.copy(alpha = 0.78f),
                                                1.00f to bg,
                                            )
                                        ),
                                )
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 12.dp),
                                ) {
                                    Text(
                                        text = detail.name,
                                        fontSize = 36.sp,
                                        lineHeight = 40.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.9).sp,
                                        color = ink,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val stats = listOfNotNull(
                                        detail.monthlyListeners?.takeIf { it.isNotBlank() },
                                        detail.subscriberCount?.takeIf { it.isNotBlank() }?.let { "$it followers" },
                                    ).joinToString(" · ")
                                    if (stats.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = stats,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }

                        // Apple Music Play / Shuffle side-by-side pills + Radio & Follow controls.
                        item(key = "artist-actions") {
                            StaggeredEntrance(index = 0) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (detail.topSongs.isNotEmpty()) {
                                        val playInteraction = remember { MutableInteractionSource() }
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(46.dp)
                                                .pressScale(playInteraction, 0.96f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(ink)
                                                .clickable(
                                                    interactionSource = playInteraction,
                                                    indication = ripple(),
                                                    role = Role.Button,
                                                ) { onSongClick(detail.topSongs.first(), detail.topSongs) },
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = null,
                                                tint = bg,
                                                modifier = Modifier.size(22.dp),
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text("Play", fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = bg)
                                        }

                                        val shufInteraction = remember { MutableInteractionSource() }
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(46.dp)
                                                .pressScale(shufInteraction, 0.96f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(glassBg)
                                                .clickable(
                                                    interactionSource = shufInteraction,
                                                    indication = ripple(),
                                                    role = Role.Button,
                                                ) { onShufflePlay(detail.topSongs.shuffled()) },
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Shuffle,
                                                contentDescription = null,
                                                tint = ink,
                                                modifier = Modifier.size(19.dp),
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("Shuffle", fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = ink)
                                        }

                                        val radioInteraction = remember { MutableInteractionSource() }
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .pressScale(radioInteraction, 0.90f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(glassBg)
                                                .clickable(
                                                    interactionSource = radioInteraction,
                                                    indication = ripple(),
                                                    role = Role.Button,
                                                ) { onStartRadio(detail.topSongs.first()) },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = SaturnBitChordIcons.Infinity,
                                                contentDescription = "Start radio",
                                                tint = ink,
                                                modifier = Modifier.size(21.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Top Songs (clean Apple Music rows with artwork, hairline dividers & favorite button).
                        if (detail.topSongs.isNotEmpty()) {
                            item(key = "artist-songs-header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Top Songs",
                                        fontSize = 21.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.4).sp,
                                        color = ink,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (detail.topSongs.size > 6) {
                                        Text(
                                            text = if (showAllSongs) "Show Less" else "See All",
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = muted,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable(role = Role.Button) { showAllSongs = !showAllSongs }
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                            itemsIndexed(
                                items = displayedSongs,
                                key = { idx, s -> "artist-song-${s.id}-$idx" },
                            ) { idx, song ->
                                val interaction = remember { MutableInteractionSource() }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .pressScale(interaction, 0.98f)
                                        .songClickable(
                                            song = song,
                                            interactionSource = interaction,
                                        ) { onSongClick(song, detail.topSongs) }
                                        .padding(horizontal = 20.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SaturnArtwork(
                                        artworkRes = song.artworkRes,
                                        artworkUrl = song.artworkUrl,
                                        contentDescription = song.title,
                                        shape = RoundedCornerShape(8.dp),
                                        artworkPx = CARD_ART_PX,
                                        modifier = Modifier
                                            .size(50.dp)
                                            .border(0.5.dp, ink.copy(alpha = 0.08f), RoundedCornerShape(8.dp)),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = song.title,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val sub = if (song.albumTitle.isNotBlank() &&
                                            !song.albumTitle.equals("YouTube Music", true) &&
                                            !song.albumTitle.equals("Saturn", true)
                                        ) {
                                            song.albumTitle
                                        } else {
                                            detail.name
                                        }
                                        Text(
                                            text = if (song.durationSeconds > 0) "$sub · ${formatDuration(song.durationSeconds)}" else sub,
                                            fontSize = 12.5.sp,
                                            color = muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    LikeButton(
                                        liked = song.id in likedIds,
                                        onToggle = { onToggleLike(song.id) },
                                        size = 38.dp,
                                        iconSize = 19.dp,
                                    )
                                }
                                if (idx < displayedSongs.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 82.dp, end = 20.dp),
                                        thickness = 0.5.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                    )
                                }
                            }
                        }

                        // Albums shelf.
                        if (detail.albums.isNotEmpty()) {
                            item(key = "artist-albums") {
                                Column(modifier = Modifier.padding(top = 28.dp)) {
                                    Text(
                                        text = "Albums",
                                        fontSize = 21.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.4).sp,
                                        color = ink,
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 20.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        items(items = detail.albums, key = { "art-alb-${it.id}" }) { album ->
                                            AlbumCard(
                                                album = album,
                                                onClick = { onOpenCollection("album", album.id) },
                                                modifier = Modifier.width(156.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Singles & EPs shelf.
                        if (detail.singles.isNotEmpty()) {
                            item(key = "artist-singles") {
                                Column(modifier = Modifier.padding(top = 28.dp)) {
                                    Text(
                                        text = "Singles & EPs",
                                        fontSize = 21.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.4).sp,
                                        color = ink,
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 20.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        items(items = detail.singles, key = { "art-sng-${it.id}" }) { single ->
                                            AlbumCard(
                                                album = single,
                                                onClick = { onOpenCollection("album", single.id) },
                                                modifier = Modifier.width(156.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Similar Artists circular portraits.
                        if (detail.relatedArtists.isNotEmpty()) {
                            item(key = "artist-related") {
                                Column(modifier = Modifier.padding(top = 28.dp)) {
                                    Text(
                                        text = "Similar Artists",
                                        fontSize = 21.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.4).sp,
                                        color = ink,
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        items(items = detail.relatedArtists, key = { "art-rel-${it.id}" }) { rel ->
                                            ArtistCircle(
                                                artist = rel,
                                                onClick = { onOpenCollection("artist", rel.id) },
                                                artworkSize = 108.dp,
                                                showTagline = false,
                                                modifier = Modifier.width(124.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Expandable About bio card.
                        val bio = detail.description
                        if (!bio.isNullOrBlank()) {
                            item(key = "artist-bio") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 28.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(if (isDark) MaterialTheme.colorScheme.surfaceContainer else Color(0xFFF2F2F7))
                                        .clickable(role = Role.Button) { bioExpanded = !bioExpanded }
                                        .padding(18.dp),
                                ) {
                                    Text(
                                        text = "About ${detail.name}",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ink,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = bio,
                                        fontSize = 13.5.sp,
                                        lineHeight = 20.sp,
                                        color = muted,
                                        maxLines = if (bioExpanded) Int.MAX_VALUE else 4,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = if (bioExpanded) "Show Less" else "Read More",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ink,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top floating glass bar: Back on left, Star/Subscribe pill on right (matching Apple Music).
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val backInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .pressScale(backInteraction, 0.88f)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.42f))
                    .clickable(
                        interactionSource = backInteraction,
                        indication = ripple(bounded = true),
                        role = Role.Button,
                        onClick = onBack,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            if (state.detail != null) {
                val subBg by animateColorAsState(
                    targetValue = if (state.isSubscribed) Color.White else Color.Black.copy(alpha = 0.42f),
                    animationSpec = spring(stiffness = 460f),
                    label = "artSubBg",
                )
                val subFg by animateColorAsState(
                    targetValue = if (state.isSubscribed) Color.Black else Color.White,
                    animationSpec = spring(stiffness = 460f),
                    label = "artSubFg",
                )
                val subInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .height(36.dp)
                        .pressScale(subInteraction, 0.92f)
                        .clip(CircleShape)
                        .background(subBg)
                        .clickable(
                            interactionSource = subInteraction,
                            indication = ripple(),
                            role = Role.Button,
                            onClick = onToggleSubscribe,
                        )
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (state.isSubscribed) SaturnBitChordIcons.StarFilled else SaturnBitChordIcons.Star,
                        contentDescription = null,
                        tint = subFg,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (state.isSubscribed) "Following" else "Follow",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = subFg,
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistLoadingSkeleton() {
    val brush = rememberShimmerBrush()
    Column(modifier = Modifier.fillMaxSize()) {
        ShimmerBox(modifier = Modifier.fillMaxWidth().height(360.dp), shape = RoundedCornerShape(0.dp), brush = brush)
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ShimmerBox(modifier = Modifier.weight(1f).height(46.dp), shape = RoundedCornerShape(12.dp), brush = brush)
            ShimmerBox(modifier = Modifier.weight(1f).height(46.dp), shape = RoundedCornerShape(12.dp), brush = brush)
        }
        Spacer(Modifier.height(24.dp))
        SongListShimmer(count = 6)
    }
}
