package com.music.saturn.ui.home


import android.content.Context
import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.HEADER_ART_PX
import com.music.bitchord.data.model.artworkAt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import com.music.saturn.R
import com.music.saturn.components.AlbumCard
import com.music.saturn.components.ArtistCircle
import com.music.saturn.components.EmptyState
import com.music.saturn.components.SaturnArtwork
import com.music.saturn.components.SaturnPlayerIcons
import com.music.saturn.components.SaturnCapsule
import com.music.saturn.components.songClickable
import com.music.saturn.components.SaturnMotion
import com.music.saturn.components.ShimmerBox
import com.music.saturn.components.SongListShimmer
import com.music.saturn.components.StaggeredEntrance
import com.music.saturn.components.pressScale
import com.music.saturn.components.rememberShimmerBrush
import com.music.saturn.domain.model.Album
import com.music.saturn.domain.model.Artist
import com.music.saturn.domain.model.EditorialMix
import com.music.saturn.domain.model.RadioStation
import com.music.saturn.domain.model.Song

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onSongClick: (Song, List<Song>) -> Unit,
    onVideoClick: (Song) -> Unit = { onSongClick(it, listOf(it)) },
    onStartMix: (Song) -> Unit = { onSongClick(it, listOf(it)) },
    onToggleLike: (String) -> Unit,
    onSelectMood: (String) -> Unit = {},
    onRefresh: () -> Unit = {},
    onAppResume: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenCollection: (type: String, id: String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasFeed = state.heroSongs.isNotEmpty() || state.quickPicks.isNotEmpty()
    val bgColor = if (com.music.saturn.ui.theme.LocalDynamicThemeActive.current) Color.Transparent else MaterialTheme.colorScheme.background
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val pullState = rememberPullToRefreshState()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onAppResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = modifier
            .fillMaxSize()
            .background(bgColor),
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullState,
                isRefreshing = state.isRefreshing,
                containerColor = if (isDark) MaterialTheme.colorScheme.surfaceContainer else Color.White,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 6.dp),
            )
        },
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 164.dp + navBottom),
        ) {
            item(key = "home-header") {
                AppleMusicListenNowHeader(
                    isDark = isDark,
                    avatarUrl = state.userAvatarUrl,
                    onOpenProfile = onOpenSettings,
                )
            }

            state.sourceNotice?.takeIf { it.isNotBlank() }?.let { notice ->
                item(key = "home-source-notice") {
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 10.dp),
                    )
                }
            }

        if (state.isLoading && !hasFeed) {
            item(key = "home-loading") {
                HomeShimmer()
            }
        } else if (state.error != null && !hasFeed) {
            item(key = "home-error") {
                StaggeredEntrance(index = 0) {
                    Column(
                        modifier = Modifier.padding(top = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        EmptyState(
                            icon = Icons.Rounded.Waves,
                            title = "Couldn't load Listen Now",
                            message = state.error,
                        )
                        SaturnCapsule(text = "Try again", onClick = onRetry)
                    }
                }
            }
        } else {
            // 1) Colourful Apple Music "Top Picks" cards with artwork-extracted vibrant footer tint.
            val topPicks = state.speedDialSongs.ifEmpty {
                (state.recentlyPlayed.take(6) + state.heroSongs).distinctBy { it.id }.take(12)
            }
            if (topPicks.isNotEmpty()) {
                item(key = "home-top-picks") {
                    StaggeredEntrance(index = 0) {
                        TopPicksCarousel(
                            title = "Top Picks",
                            songs = topPicks,
                            isDark = isDark,
                            onSongClick = { song -> onSongClick(song, topPicks) },
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }

            // 2) Listen Again (live YouTube Music history shelf / local recents when logged out).
            if (state.listenAgain.isNotEmpty()) {
                item(key = "home-listen-again") {
                    StaggeredEntrance(index = 1) {
                        SquareSongShelf(
                            title = "Listen Again",
                            songs = state.listenAgain,
                            onSongClick = { song -> onSongClick(song, state.listenAgain) },
                            modifier = Modifier.padding(top = 28.dp),
                        )
                    }
                }
            }

            // 3) Quick Picks 4-row horizontal paging song list with crisp hairline dividers.
            if (state.quickPicks.isNotEmpty()) {
                item(key = "home-quick-picks") {
                    StaggeredEntrance(index = 2) {
                        QuickPicksSection(
                            songs = state.quickPicks,
                            likedIds = state.likedSongIds,
                            onSongClick = { song -> onSongClick(song, state.quickPicks) },
                            onStartMix = onStartMix,
                            onPlayAll = { onSongClick(state.quickPicks.first(), state.quickPicks) },
                            onToggleLike = onToggleLike,
                            title = "Quick Picks",
                            modifier = Modifier.padding(top = 28.dp),
                        )
                    }
                }
            }

            // 4) Covers and Remixes square song carousel.
            if (state.coversAndRemixes.isNotEmpty()) {
                item(key = "home-covers-remixes") {
                    StaggeredEntrance(index = 3) {
                        SquareSongShelf(
                            title = "Covers and Remixes",
                            songs = state.coversAndRemixes,
                            onSongClick = { song -> onSongClick(song, state.coversAndRemixes) },
                            modifier = Modifier.padding(top = 28.dp),
                        )
                    }
                }
            }

            // 5) Trending Songs for You 4-row horizontal paging song list.
            if (state.trendingSongs.isNotEmpty()) {
                item(key = "home-trending-songs") {
                    StaggeredEntrance(index = 4) {
                        QuickPicksSection(
                            songs = state.trendingSongs,
                            likedIds = state.likedSongIds,
                            onSongClick = { song -> onSongClick(song, state.trendingSongs) },
                            onStartMix = onStartMix,
                            onPlayAll = { onSongClick(state.trendingSongs.first(), state.trendingSongs) },
                            onToggleLike = onToggleLike,
                            title = "Trending Songs for You",
                            modifier = Modifier.padding(top = 28.dp),
                        )
                    }
                }
            }

            // 6) Albums for You clean square album shelf.
            if (state.albumsForYou.isNotEmpty()) {
                item(key = "home-albums-for-you") {
                    StaggeredEntrance(index = 5) {
                        AlbumsShelf(
                            title = "Albums for You",
                            albums = state.albumsForYou,
                            onAlbumClick = { album -> onOpenCollection("album", album.id) },
                            modifier = Modifier.padding(top = 28.dp),
                        )
                    }
                }
            }

            // 7) Music Videos for You sleek 16:9 video carousel.
            if (state.musicVideos.isNotEmpty()) {
                item(key = "home-music-videos") {
                    StaggeredEntrance(index = 6) {
                        MusicVideosShelf(
                            title = "Music Videos for You",
                            videos = state.musicVideos,
                            onVideoClick = onVideoClick,
                            modifier = Modifier.padding(top = 28.dp),
                        )
                    }
                }
            }

            // 8) Continue Listening cards with sleek hairline progress.
            if (state.continueListening.isNotEmpty()) {
                item(key = "home-continue") {
                    StaggeredEntrance(index = 7) {
                        ContinueListeningSection(
                            items = state.continueListening,
                            onSongClick = { item ->
                                onSongClick(item.song, state.continueListening.map { it.song })
                            },
                            modifier = Modifier.padding(top = 28.dp),
                        )
                    }
                }
            }

            // 9) Made for You / Mixed for You square cards.
            if (state.madeForYou.isNotEmpty()) {
                item(key = "home-mixes") {
                    StaggeredEntrance(index = 8) {
                        MixesShelf(
                            title = "Made for You",
                            mixes = state.madeForYou,
                            onOpenMix = { mix -> onOpenCollection("mix", mix.id) },
                            modifier = Modifier.padding(top = 28.dp),
                        )
                    }
                }
            }

            // 10) Artists circular portraits.
            if (state.artistMixes.isNotEmpty()) {
                item(key = "home-artists") {
                    StaggeredEntrance(index = 9) {
                        ArtistsShelf(
                            title = "Favorite Artists",
                            artists = state.artistMixes,
                            onArtistClick = { artist -> onOpenCollection("artist", artist.id) },
                            modifier = Modifier.padding(top = 30.dp),
                        )
                    }
                }
            }

            // 11) Non-stop Radio cards.
            if (state.radio.isNotEmpty()) {
                item(key = "home-radio") {
                    StaggeredEntrance(index = 10) {
                        RadioShelf(
                            stations = state.radio,
                            onStationClick = { station -> onOpenCollection("radio", station.id) },
                            modifier = Modifier.padding(top = 30.dp),
                        )
                    }
                }
            }

            if (state.recentlyPlayed.isEmpty() && state.listenAgain.isEmpty()) {
                item(key = "home-recent-empty") {
                    RecentEmptyHint(modifier = Modifier.padding(top = 30.dp))
                }
            }
        }
    }
    }
}

@Composable
private fun AppleMusicListenNowHeader(
    isDark: Boolean,
    avatarUrl: String?,
    onOpenProfile: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val discBg = if (isDark) Color(0xFF2C2C2E) else Color(0xFFE9E9EE)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Listen Now",
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.7).sp,
            color = ink,
            modifier = Modifier.weight(1f),
        )

        // Clean circular Profile icon (opens dedicated Profile & Accounts screen).
        val profileInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(36.dp)
                .pressScale(profileInteraction, 0.90f)
                .clip(CircleShape)
                .background(discBg)
                .border(0.6.dp, ink.copy(alpha = if (isDark) 0.16f else 0.08f), CircleShape)
                .clickable(
                    interactionSource = profileInteraction,
                    indication = ripple(bounded = true),
                    role = Role.Button,
                    onClick = onOpenProfile,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (!avatarUrl.isNullOrBlank()) {
                SaturnArtwork(
                    artworkRes = R.drawable.art_cosmos,
                    artworkUrl = avatarUrl,
                    contentDescription = "Profile & Accounts",
                    shape = CircleShape,
                    artworkPx = CARD_ART_PX,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = "Profile & Accounts",
                    tint = ink.copy(alpha = 0.88f),
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}

private val TOP_PICK_EYEBROWS = listOf(
    "Just Updated",
    "Featured Release",
    "Made For You",
    "Heavy Rotation",
    "Fresh Discovery",
    "Daily Pick",
)

private val FALLBACK_PICK_COLORS = listOf(
    Color(0xFF1F7A8C),
    Color(0xFFD1495B),
    Color(0xFF3E4E88),
    Color(0xFF2B7A4B),
    Color(0xFF9C4A1A),
    Color(0xFF6B3E8C),
)

@Composable
private fun TopPicksCarousel(
    title: String,
    songs: List<Song>,
    isDark: Boolean,
    onSongClick: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        AppleSectionHeader(title = title)
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(
                items = songs,
                key = { idx, song -> "tp-$idx-${song.id}" },
            ) { idx, song ->
                AppleColourfulTopPickCard(
                    song = song,
                    eyebrow = TOP_PICK_EYEBROWS[idx % TOP_PICK_EYEBROWS.size],
                    fallbackColor = FALLBACK_PICK_COLORS[abs(song.id.hashCode()) % FALLBACK_PICK_COLORS.size],
                    isDark = isDark,
                    onClick = { onSongClick(song) },
                )
            }
        }
    }
}

@Composable
private fun AppleColourfulTopPickCard(
    song: Song,
    eyebrow: String,
    fallbackColor: Color,
    isDark: Boolean,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    var extractedColor by remember(song.id, song.artworkUrl) { mutableStateOf(fallbackColor) }
    val cardColor by animateColorAsState(
        targetValue = extractedColor,
        animationSpec = tween(420),
        label = "topPickHue",
    )

    LaunchedEffect(song.id, song.artworkUrl) {
        extractVibrantCardColor(context, song.artworkUrl)?.let { extractedColor = it }
    }

    val interaction = remember { MutableInteractionSource() }
    val cardShape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .width(256.dp)
            .pressScale(interaction, 0.96f)
            .songClickable(
                song = song,
                interactionSource = interaction,
                boundedRipple = false,
                onClick = onClick,
            ),
    ) {
        Text(
            text = eyebrow,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.1.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(7.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(322.dp)
                .shadow(
                    elevation = if (isDark) 12.dp else 10.dp,
                    shape = cardShape,
                    ambientColor = cardColor.copy(alpha = 0.28f),
                    spotColor = cardColor.copy(alpha = 0.42f),
                )
                .clip(cardShape)
                .background(cardColor),
        ) {
            // Crisp upper artwork melting cleanly into the rich colourful Apple Music footer!
            SaturnArtwork(
                artworkRes = song.artworkRes,
                artworkUrl = song.artworkUrl,
                contentDescription = song.title,
                shape = RoundedCornerShape(0.dp),
                artworkPx = HEADER_ART_PX,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(246.dp),
            )
            // Seamless vertical colour wash bridging the artwork right into the solid vibrant footer.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.00f to Color.Transparent,
                            0.50f to Color.Transparent,
                            0.73f to cardColor.copy(alpha = 0.95f),
                            1.00f to cardColor,
                        )
                    ),
            )
            // Centered bold white title + soft subtitle inside the colourful Apple Music bottom band!
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = song.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.25).sp,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                val desc = if (song.albumTitle.isNotBlank() &&
                    !song.albumTitle.equals("YouTube Music", true) &&
                    !song.albumTitle.equals("Saturn", true)
                ) {
                    "${song.artistName} · ${song.albumTitle}"
                } else {
                    "${song.artistName} · Picked for you"
                }
                Text(
                    text = desc,
                    fontSize = 12.sp,
                    lineHeight = 15.5.sp,
                    color = Color.White.copy(alpha = 0.88f),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Extracts a rich, vibrant jewel-tone color from artwork so white text always reads crisply. */
private suspend fun extractVibrantCardColor(context: Context, url: String?): Color? {
    val target = url?.takeIf { it.isNotBlank() }?.artworkAt(CARD_ART_PX) ?: return null
    return withContext(Dispatchers.IO) {
        val req = ImageRequest.Builder(context)
            .data(target)
            .size(48)
            .allowHardware(false)
            .build()
        val result = runCatching { SingletonImageLoader.get(context).execute(req) }.getOrNull()
        val bitmap: Bitmap = result?.image?.toBitmap() ?: return@withContext null

        var bestColor = 0
        var bestScore = -1f
        val hsv = FloatArray(3)
        val stepX = (bitmap.width / 12).coerceAtLeast(1)
        val stepY = (bitmap.height / 12).coerceAtLeast(1)
        // Prefer saturated colors from the lower half of the cover for natural blending!
        for (y in (bitmap.height / 3) until bitmap.height step stepY) {
            for (x in 0 until bitmap.width step stepX) {
                val px = bitmap.getPixel(x, y)
                android.graphics.Color.colorToHSV(px, hsv)
                val sat = hsv[1]
                val v = hsv[2]
                // Favor rich vibrant hues, avoiding pure black/white.
                val valueWeight = 1f - abs(v - 0.58f)
                val score = sat * 1.4f + valueWeight * 0.5f
                if (score > bestScore && v > 0.14f) {
                    bestScore = score
                    bestColor = px
                }
            }
        }
        if (bestColor == 0) return@withContext null
        android.graphics.Color.colorToHSV(bestColor, hsv)
        // Boost vibrancy & clamp brightness so white typography pops with Apple Music warmth.
        hsv[1] = (hsv[1] * 1.18f).coerceIn(0.42f, 0.88f)
        hsv[2] = hsv[2].coerceIn(0.36f, 0.62f)
        Color(android.graphics.Color.HSVToColor(hsv))
    }
}

@Composable
private fun RecentlyPlayedShelf(
    songs: List<Song>,
    onSongClick: (Song) -> Unit,
    onSeeAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        AppleSectionHeader(title = "Recently Played", onAction = onSeeAll)
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items = songs.take(12), key = { "hp-recent-${it.id}" }) { song ->
                val interaction = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .width(154.dp)
                        .pressScale(interaction, 0.96f)
                        .songClickable(
                            song = song,
                            interactionSource = interaction,
                            boundedRipple = false,
                        ) { onSongClick(song) },
                ) {
                    SaturnArtwork(
                        artworkRes = song.artworkRes,
                        artworkUrl = song.artworkUrl,
                        contentDescription = song.title,
                        shape = RoundedCornerShape(10.dp),
                        artworkPx = CARD_ART_PX,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .border(
                                0.5.dp,
                                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f),
                                RoundedCornerShape(10.dp),
                            ),
                    )
                    Spacer(Modifier.height(7.dp))
                    Text(
                        text = song.title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = song.artistName,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickPicksSection(
    songs: List<Song>,
    likedIds: Set<String>,
    onSongClick: (Song) -> Unit,
    onStartMix: (Song) -> Unit,
    onPlayAll: () -> Unit,
    onToggleLike: (String) -> Unit,
    title: String = "Quick Picks",
    modifier: Modifier = Modifier,
) {
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val cardWidth = if (screenWidth >= 600.dp) 420.dp else (screenWidth - 52.dp).coerceAtLeast(250.dp)
    val pages = remember(songs) { songs.chunked(4) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            val interaction = remember { MutableInteractionSource() }
            Text(
                text = "Play All",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .pressScale(interaction, 0.92f)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = interaction,
                        indication = ripple(),
                        role = Role.Button,
                        onClick = onPlayAll,
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(
                items = pages,
                key = { index, page -> "hp-qp-$index-${page.first().id}" },
            ) { _, pageSongs ->
                Column(modifier = Modifier.width(cardWidth)) {
                    pageSongs.forEachIndexed { rowIdx, song ->
                        AppleQuickPickRow(
                            song = song,
                            liked = song.id in likedIds,
                            onClick = { onSongClick(song) },
                            onStartMix = { onStartMix(song) },
                            onToggleLike = { onToggleLike(song.id) },
                        )
                        if (rowIdx < pageSongs.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 64.dp),
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                            )
                        }
                    }
                    repeat(4 - pageSongs.size) {
                        Spacer(Modifier.height(66.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AppleQuickPickRow(
    song: Song,
    liked: Boolean,
    onClick: () -> Unit,
    onStartMix: () -> Unit,
    onToggleLike: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .pressScale(interaction, 0.98f)
                .clip(RoundedCornerShape(10.dp))
                .songClickable(
                    song = song,
                    interactionSource = interaction,
                ) { onClick() }
                .padding(end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SaturnArtwork(
                artworkRes = song.artworkRes,
                artworkUrl = song.artworkUrl,
                contentDescription = song.title,
                shape = RoundedCornerShape(8.dp),
                artworkPx = CARD_ART_PX,
                modifier = Modifier
                    .size(52.dp)
                    .border(
                        0.5.dp,
                        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f),
                        RoundedCornerShape(8.dp),
                    ),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = song.artistName,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) { menuOpen = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SaturnPlayerIcons.MoreHoriz,
                    contentDescription = "More options",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            shape = RoundedCornerShape(14.dp),
        ) {
            DropdownMenuItem(
                text = { Text("Play Now", color = MaterialTheme.colorScheme.onBackground) },
                onClick = {
                    menuOpen = false
                    onClick()
                },
            )
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(19.dp),
                    )
                },
                text = { Text("Start Mix", color = MaterialTheme.colorScheme.onBackground) },
                onClick = {
                    menuOpen = false
                    onStartMix()
                },
            )
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(19.dp),
                    )
                },
                text = {
                    Text(
                        if (liked) "Remove from Favorites" else "Favorite",
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                },
                onClick = {
                    menuOpen = false
                    onToggleLike()
                },
            )
        }
    }
}

@Composable
private fun ContinueListeningSection(
    items: List<ContinueListeningItemUi>,
    onSongClick: (ContinueListeningItemUi) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        AppleSectionHeader(title = "Continue Listening")
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items = items, key = { "hp-cont-${it.song.id}" }) { item ->
                val interaction = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .width(156.dp)
                        .animateItem(placementSpec = SaturnMotion.ExpressiveIntOffset)
                        .pressScale(interaction, 0.96f)
                        .songClickable(
                            song = item.song,
                            interactionSource = interaction,
                            boundedRipple = false,
                        ) { onSongClick(item) },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(10.dp)),
                    ) {
                        SaturnArtwork(
                            artworkRes = item.song.artworkRes,
                            artworkUrl = item.song.artworkUrl,
                            contentDescription = item.song.title,
                            shape = RoundedCornerShape(10.dp),
                            artworkPx = HEADER_ART_PX,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .height(3.dp)
                                .background(Color.White.copy(alpha = 0.25f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(item.progress.coerceIn(0.04f, 1f))
                                    .height(3.dp)
                                    .background(Color.White),
                            )
                        }
                    }
                    Spacer(Modifier.height(7.dp))
                    Text(
                        text = item.song.title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = item.song.artistName,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun MusicVideosShelf(
    title: String,
    videos: List<Song>,
    onVideoClick: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        AppleSectionHeader(title = title)
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(
                items = videos,
                key = { "mv-${it.id}" },
            ) { video ->
                val interaction = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .width(248.dp)
                        .pressScale(interaction, 0.96f)
                        .songClickable(
                            song = video,
                            interactionSource = interaction,
                            boundedRipple = false,
                        ) { onVideoClick(video) },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                0.6.dp,
                                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.10f),
                                RoundedCornerShape(14.dp),
                            ),
                    ) {
                        SaturnArtwork(
                            artworkRes = video.artworkRes,
                            artworkUrl = video.artworkUrl,
                            contentDescription = video.title,
                            shape = RoundedCornerShape(14.dp),
                            contentScale = ContentScale.Crop,
                            artworkPx = HEADER_ART_PX,
                            largeFallback = true,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.56f))
                                .border(0.6.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play video",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        if (video.durationSeconds > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.Black.copy(alpha = 0.68f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "${video.durationSeconds / 60}:${"%02d".format(video.durationSeconds % 60)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = video.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = video.artistName,
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun SquareSongShelf(
    title: String,
    songs: List<Song>,
    onSongClick: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        AppleSectionHeader(title = title)
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items = songs, key = { "hp-rec-${it.id}" }) { song ->
                val interaction = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .width(164.dp)
                        .animateItem(placementSpec = SaturnMotion.ExpressiveIntOffset)
                        .pressScale(interaction, 0.96f)
                        .songClickable(
                            song = song,
                            interactionSource = interaction,
                            boundedRipple = false,
                        ) { onSongClick(song) },
                ) {
                    SaturnArtwork(
                        artworkRes = song.artworkRes,
                        artworkUrl = song.artworkUrl,
                        contentDescription = song.title,
                        shape = RoundedCornerShape(10.dp),
                        artworkPx = HEADER_ART_PX,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .border(
                                0.5.dp,
                                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f),
                                RoundedCornerShape(10.dp),
                            ),
                    )
                    Spacer(Modifier.height(7.dp))
                    Text(
                        text = song.title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = song.artistName,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun MixesShelf(
    title: String,
    mixes: List<EditorialMix>,
    onOpenMix: (EditorialMix) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        AppleSectionHeader(title = title)
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items = mixes, key = { "hp-mix-${it.id}" }) { mix ->
                val interaction = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .width(172.dp)
                        .animateItem(placementSpec = SaturnMotion.ExpressiveIntOffset)
                        .pressScale(interaction, 0.96f)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Button,
                        ) { onOpenMix(mix) },
                ) {
                    SaturnArtwork(
                        artworkRes = mix.artworkRes,
                        artworkUrl = mix.artworkUrl,
                        contentDescription = mix.title,
                        shape = RoundedCornerShape(12.dp),
                        artworkPx = HEADER_ART_PX,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .border(
                                0.5.dp,
                                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f),
                                RoundedCornerShape(12.dp),
                            ),
                    )
                    Spacer(Modifier.height(7.dp))
                    Text(
                        text = mix.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = mix.subtitle,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumsShelf(
    title: String,
    albums: List<Album>,
    onAlbumClick: (Album) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        AppleSectionHeader(title = title)
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items = albums, key = { "hp-alb-${it.id}" }) { album ->
                AlbumCard(
                    album = album,
                    onClick = { onAlbumClick(album) },
                    modifier = Modifier
                        .width(164.dp)
                        .animateItem(placementSpec = SaturnMotion.ExpressiveIntOffset),
                )
            }
        }
    }
}

@Composable
private fun ArtistsShelf(
    title: String,
    artists: List<Artist>,
    onArtistClick: (Artist) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        AppleSectionHeader(title = title)
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(items = artists, key = { "hp-art-${it.id}" }) { artist ->
                ArtistCircle(
                    artist = artist,
                    onClick = { onArtistClick(artist) },
                    artworkSize = 114.dp,
                    showTagline = false,
                    modifier = Modifier
                        .width(130.dp)
                        .animateItem(placementSpec = SaturnMotion.ExpressiveIntOffset),
                )
            }
        }
    }
}

@Composable
private fun RadioShelf(
    stations: List<RadioStation>,
    onStationClick: (RadioStation) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        AppleSectionHeader(title = "Radio Stations")
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items = stations, key = { "hp-rad-${it.id}" }) { station ->
                val interaction = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .width(168.dp)
                        .animateItem(placementSpec = SaturnMotion.ExpressiveIntOffset)
                        .pressScale(interaction, 0.96f)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Button,
                        ) { onStationClick(station) },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp)),
                    ) {
                        SaturnArtwork(
                            artworkRes = station.artworkRes,
                            artworkUrl = station.artworkUrl,
                            contentDescription = station.title,
                            shape = RoundedCornerShape(12.dp),
                            artworkPx = HEADER_ART_PX,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(9.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.56f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = SaturnPlayerIcons.Waveform,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(11.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "RADIO",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp,
                                color = Color.White,
                            )
                        }
                    }
                    Spacer(Modifier.height(7.dp))
                    Text(
                        text = station.title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = station.tagline,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentEmptyHint(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.History,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = "Songs you listen to will appear here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AppleSectionHeader(
    title: String,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onAction != null) {
                    Modifier.clickable(role = Role.Button, onClick = onAction)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (onAction != null) {
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = SaturnPlayerIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun HomeShimmer() {
    val brush = rememberShimmerBrush()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(26.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            ShimmerBox(modifier = Modifier.width(160.dp).height(20.dp), shape = CircleShape, brush = brush)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(2) {
                    ShimmerBox(
                        modifier = Modifier.width(210.dp).height(260.dp),
                        shape = RoundedCornerShape(14.dp),
                        brush = brush,
                    )
                }
            }
        }
        SongListShimmer(count = 4)
    }
}
