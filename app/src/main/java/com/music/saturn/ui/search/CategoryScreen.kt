package com.music.saturn.ui.search


import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.saturn.components.AlbumCard
import com.music.saturn.components.EmptyState
import com.music.saturn.components.LikeButton
import com.music.saturn.components.SaturnArtwork
import com.music.saturn.components.SaturnCapsule
import com.music.saturn.components.SongListShimmer
import com.music.saturn.components.SongRow
import com.music.saturn.components.StaggeredEntrance
import com.music.saturn.components.pressScale
import com.music.saturn.domain.model.Album
import com.music.saturn.domain.model.Playlist
import com.music.saturn.domain.model.Song
import com.music.saturn.domain.repository.MusicRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** Dedicated Apple Music-style Browse Category screen loaded outside of Search. */
@Composable
fun CategoryScreen(
    title: String,
    query: String,
    colorIndex: Int,
    repository: MusicRepository,
    likedIds: Set<String>,
    onBack: () -> Unit,
    onSongClick: (Song, List<Song>) -> Unit,
    onToggleLike: (String) -> Unit,
    onOpenCollection: (type: String, id: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = MaterialTheme.colorScheme.background
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val isDark = bg.luminance() < 0.5f
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val heroColors = appleCategoryGradient(colorIndex)

    var isLoading by remember(query) { mutableStateOf(true) }
    var error by remember(query) { mutableStateOf<String?>(null) }
    var songs by remember(query) { mutableStateOf<List<Song>>(emptyList()) }
    var albums by remember(query) { mutableStateOf<List<Album>>(emptyList()) }
    var playlists by remember(query) { mutableStateOf<List<Playlist>>(emptyList()) }
    var retryTick by remember { mutableStateOf(0) }

    LaunchedEffect(query, retryTick) {
        isLoading = true
        error = null
        try {
            coroutineScope {
                val sJob = async { repository.searchByFilter(query, "SONGS").songs }
                val aJob = async { runCatching { repository.searchByFilter(query, "ALBUMS").albums }.getOrDefault(emptyList()) }
                val pJob = async { runCatching { repository.searchByFilter(query, "PLAYLISTS").playlists }.getOrDefault(emptyList()) }
                songs = sJob.await().filter { !it.videoId.isNullOrBlank() }.distinctBy { it.id }
                albums = aJob.await().distinctBy { it.id }
                playlists = pJob.await().distinctBy { it.id }
            }
        } catch (e: Throwable) {
            error = e.message ?: "Couldn't load $title right now."
        } finally {
            isLoading = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 140.dp + navBottom),
        ) {
            // Gradient Category Hero Header
            item(key = "cat-hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    heroColors.first().copy(alpha = if (isDark) 0.72f else 0.85f),
                                    heroColors.last().copy(alpha = if (isDark) 0.35f else 0.45f),
                                    bg,
                                )
                            )
                        )
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 18.dp),
                ) {
                    Column {
                        val backInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .pressScale(backInteraction, 0.88f)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.25f))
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
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.height(22.dp))
                        Text(
                            text = "BROWSE CATEGORY",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.9.sp,
                            color = if (isDark) Color.White.copy(alpha = 0.78f) else Color.Black.copy(alpha = 0.65f),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = title,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-1.0).sp,
                            color = ink,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (songs.isNotEmpty()) {
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ink)
                                        .clickable(role = Role.Button) {
                                            onSongClick(songs.first(), songs)
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, tint = bg, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Play", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = bg)
                                }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f))
                                        .clickable(role = Role.Button) {
                                            val shuffled = songs.shuffled()
                                            onSongClick(shuffled.first(), shuffled)
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(Icons.Rounded.Shuffle, null, tint = ink, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Shuffle", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ink)
                                }
                            }
                        }
                    }
                }
            }

            when {
                isLoading -> item(key = "cat-loading") {
                    Column(modifier = Modifier.padding(top = 8.dp)) {
                        SongListShimmer(count = 7)
                    }
                }
                error != null && songs.isEmpty() -> item(key = "cat-error") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        EmptyState(
                            icon = Icons.Rounded.MusicNote,
                            title = "Couldn't load $title",
                            message = error.orEmpty(),
                        )
                        SaturnCapsule(text = "Try again", onClick = { retryTick++ })
                    }
                }
                else -> {
                    if (songs.isNotEmpty()) {
                        item(key = "cat-songs-hdr") {
                            Text(
                                text = "Top Songs",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp,
                                color = ink,
                                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
                            )
                        }
                        itemsIndexed(songs.take(25), key = { _, s -> "cat-song-${s.id}" }) { idx, song ->
                            StaggeredEntrance(index = idx.coerceAtMost(8)) {
                                SongRow(
                                    song = song,
                                    onClick = { onSongClick(song, songs) },
                                    trailing = {
                                        LikeButton(
                                            liked = song.id in likedIds,
                                            onToggle = { onToggleLike(song.id) },
                                        )
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                            }
                            if (idx < songs.take(25).lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 76.dp, end = 20.dp),
                                    thickness = 0.5.dp,
                                    color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f),
                                )
                            }
                        }
                    }

                    if (playlists.isNotEmpty()) {
                        item(key = "cat-pl-hdr") {
                            Text(
                                text = "Playlists",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp,
                                color = ink,
                                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 10.dp),
                            )
                        }
                        item(key = "cat-pl-row") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(playlists.take(12), key = { "cat-pl-${it.id}" }) { pl ->
                                    Column(
                                        modifier = Modifier
                                            .width(156.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable(role = Role.Button) { onOpenCollection("playlist", pl.id) },
                                    ) {
                                        SaturnArtwork(
                                            artworkRes = pl.artworkRes,
                                            artworkUrl = pl.artworkUrl,
                                            contentDescription = pl.title,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.size(156.dp),
                                        )
                                        Spacer(Modifier.height(7.dp))
                                        Text(
                                            text = pl.title,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = pl.curator.ifBlank { "Playlist" },
                                            fontSize = 12.sp,
                                            color = muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (albums.isNotEmpty()) {
                        item(key = "cat-alb-hdr") {
                            Text(
                                text = "Albums & Releases",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp,
                                color = ink,
                                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 10.dp),
                            )
                        }
                        item(key = "cat-alb-row") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(albums.take(12), key = { "cat-alb-${it.id}" }) { alb ->
                                    AlbumCard(
                                        album = alb,
                                        onClick = { onOpenCollection("album", alb.id) },
                                        modifier = Modifier.width(156.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (songs.isEmpty() && playlists.isEmpty() && albums.isEmpty()) {
                        item(key = "cat-empty") {
                            EmptyState(
                                icon = Icons.Rounded.MusicNote,
                                title = "No music found",
                                message = "Try exploring another category.",
                                modifier = Modifier.padding(top = 48.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
