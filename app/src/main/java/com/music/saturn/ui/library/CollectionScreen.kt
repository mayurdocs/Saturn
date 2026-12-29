package com.music.saturn.ui.library


import android.content.Context
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
import com.music.bitchord.data.model.artworkAt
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
import com.music.saturn.components.formatTotalDuration
import com.music.saturn.components.pressScale
import com.music.saturn.components.songClickable
import com.music.saturn.components.rememberShimmerBrush
import com.music.saturn.domain.model.Collection
import com.music.saturn.domain.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Apple Music-style Album / Playlist / Mix / Radio screen with crisp centered artwork & side-by-side Play/Shuffle buttons. */
@Composable
fun CollectionScreen(
    type: String,
    state: CollectionUiState,
    likedIds: Set<String>,
    onBack: () -> Unit,
    onSongClick: (Song, List<Song>) -> Unit,
    onToggleLike: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val collection = state.collection
    val context = LocalContext.current
    val bg = MaterialTheme.colorScheme.background
    val ink = MaterialTheme.colorScheme.onBackground
    val isDark = bg.luminance() < 0.5f
    val defaultTint = if (isDark) Color(0xFF1C1C22) else Color(0xFFE6E6EC)
    var headerTint by remember { mutableStateOf(defaultTint) }
    val smoothTint by animateColorAsState(
        targetValue = headerTint,
        animationSpec = tween(480),
        label = "appleCollectionTint",
    )

    LaunchedEffect(collection?.artworkUrl, collection?.id, defaultTint) {
        headerTint = if (collection?.id == "liked") {
            defaultTint
        } else {
            extractCollectionTint(context, collection?.artworkUrl) ?: defaultTint
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg),
    ) {
        // Subtle Apple Music cover-tinted ambient wash fading cleanly into pure background.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(420.dp)
                .background(
                    Brush.verticalGradient(
                        0.0f to smoothTint.copy(alpha = if (isDark) 0.55f else 0.35f),
                        0.6f to smoothTint.copy(alpha = 0.14f),
                        1.0f to Color.Transparent,
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val backInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .pressScale(backInteraction, 0.88f)
                        .clip(CircleShape)
                        .background(ink.copy(alpha = if (isDark) 0.12f else 0.06f))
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
                        tint = ink,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            AnimatedContent(
                targetState = Triple(state.isLoading, collection != null, state.error),
                transitionSpec = {
                    (fadeIn(tween(240)) + scaleIn(SaturnMotion.ExpressiveFloat, 0.97f)) togetherWith
                        fadeOut(tween(160))
                },
                label = "appleCollectionState",
            ) { (isLoading, hasCollection, err) ->
                when {
                    isLoading -> {
                        val brush = rememberShimmerBrush()
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            ShimmerBox(
                                modifier = Modifier.size(236.dp),
                                shape = if (type == "artist") CircleShape else RoundedCornerShape(14.dp),
                                brush = brush,
                            )
                            Spacer(Modifier.height(20.dp))
                            ShimmerBox(modifier = Modifier.width(210.dp).height(26.dp), shape = CircleShape, brush = brush)
                            Spacer(Modifier.height(8.dp))
                            ShimmerBox(modifier = Modifier.width(140.dp).height(14.dp), shape = CircleShape, brush = brush)
                            Spacer(Modifier.height(22.dp))
                            Row(
                                modifier = Modifier.padding(horizontal = 24.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                ShimmerBox(modifier = Modifier.weight(1f).height(46.dp), shape = RoundedCornerShape(12.dp), brush = brush)
                                ShimmerBox(modifier = Modifier.weight(1f).height(46.dp), shape = RoundedCornerShape(12.dp), brush = brush)
                            }
                            Spacer(Modifier.height(28.dp))
                            SongListShimmer(count = 6)
                        }
                    }
                    !hasCollection && err != null -> {
                        Column(
                            modifier = Modifier.padding(top = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            EmptyState(
                                icon = Icons.Rounded.MusicNote,
                                title = "Couldn't load this collection",
                                message = err,
                            )
                            SaturnCapsule(text = "Try again", onClick = onRetry)
                        }
                    }
                    !hasCollection -> {
                        EmptyState(
                            icon = Icons.Rounded.MusicNote,
                            title = "Not Found",
                            message = "This collection isn't available right now.",
                            modifier = Modifier.padding(top = 48.dp),
                        )
                    }
                    else -> AppleCollectionContent(
                        type = type,
                        collection = collection!!,
                        likedIds = likedIds,
                        isDark = isDark,
                        onSongClick = onSongClick,
                        onToggleLike = onToggleLike,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppleCollectionContent(
    type: String,
    collection: Collection,
    likedIds: Set<String>,
    isDark: Boolean,
    onSongClick: (Song, List<Song>) -> Unit,
    onToggleLike: (String) -> Unit,
) {
    val bg = MaterialTheme.colorScheme.background
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val totalSeconds = collection.songs.sumOf { it.durationSeconds }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val secondaryBtnBg = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
    val isAlbum = type == "album"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 120.dp + navBottom),
    ) {
        item(key = "col-header") {
            StaggeredEntrance(index = 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val artShape = if (type == "artist") CircleShape else RoundedCornerShape(14.dp)
                    if (collection.id == "liked") {
                        Box(
                            modifier = Modifier
                                .size(236.dp)
                                .shadow(
                                    elevation = 24.dp,
                                    shape = artShape,
                                    ambientColor = Color.Black.copy(alpha = 0.4f),
                                    spotColor = Color.Black.copy(alpha = 0.55f),
                                )
                                .clip(artShape)
                                .background(
                                    Brush.linearGradient(
                                        if (isDark) listOf(Color(0xFF2C2C32), Color(0xFF141418))
                                        else listOf(Color(0xFF1C1C20), Color(0xFF3A3A42))
                                    )
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = SaturnBitChordIcons.StarFilled,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(86.dp),
                            )
                        }
                    } else {
                        SaturnArtwork(
                            artworkRes = collection.artworkRes,
                            artworkUrl = collection.artworkUrl,
                            contentDescription = collection.title,
                            shape = artShape,
                            highQuality = true,
                            modifier = Modifier
                                .size(236.dp)
                                .shadow(
                                    elevation = 24.dp,
                                    shape = artShape,
                                    ambientColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.14f),
                                    spotColor = Color.Black.copy(alpha = if (isDark) 0.62f else 0.22f),
                                )
                                .border(0.5.dp, ink.copy(alpha = 0.10f), artShape),
                        )
                    }

                    Spacer(Modifier.height(22.dp))
                    Text(
                        text = collection.title,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        color = ink,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = collection.subtitle,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = muted,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (collection.description.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = collection.description,
                            fontSize = 12.5.sp,
                            color = muted.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (collection.songs.isNotEmpty()) {
                        Spacer(Modifier.height(22.dp))
                        // Signature Apple Music side-by-side equal-width Play & Shuffle pills.
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            val playInteraction = remember { MutableInteractionSource() }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .pressScale(playInteraction, 0.96f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ink)
                                    .clickable(
                                        interactionSource = playInteraction,
                                        indication = ripple(),
                                        role = Role.Button,
                                    ) { onSongClick(collection.songs.first(), collection.songs) },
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

                            val shuffleInteraction = remember { MutableInteractionSource() }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .pressScale(shuffleInteraction, 0.96f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(secondaryBtnBg)
                                    .clickable(
                                        interactionSource = shuffleInteraction,
                                        indication = ripple(),
                                        role = Role.Button,
                                    ) {
                                        val shuffled = collection.songs.shuffled()
                                        onSongClick(shuffled.first(), shuffled)
                                    },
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
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
            }
        }

        if (collection.songs.isEmpty()) {
            item(key = "col-empty") {
                EmptyState(
                    icon = if (collection.id == "liked") SaturnBitChordIcons.Star else Icons.Rounded.MusicNote,
                    title = if (collection.id == "liked") "No Favorite Songs Yet" else "No Songs Yet",
                    message = if (collection.id == "liked") {
                        "Tap the star on any song and it will appear here."
                    } else {
                        "Tracks from this collection will show up here."
                    },
                    modifier = Modifier.padding(top = 24.dp),
                )
            }
        } else {
            item(key = "col-top-divider") {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                )
            }

            itemsIndexed(
                items = collection.songs,
                key = { idx, s -> "col-song-${s.id}-$idx" },
            ) { idx, song ->
                val interaction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressScale(interaction, 0.985f)
                        .songClickable(
                            song = song,
                            interactionSource = interaction,
                        ) { onSongClick(song, collection.songs) }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isAlbum) {
                        Text(
                            text = "${idx + 1}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = muted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(28.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                    } else {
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
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val meta = if (isAlbum && song.durationSeconds > 0) {
                            formatDuration(song.durationSeconds)
                        } else {
                            song.artistName
                        }
                        Text(
                            text = meta,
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

                HorizontalDivider(
                    modifier = Modifier.padding(start = if (isAlbum) 58.dp else 82.dp, end = 20.dp),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                )
            }

            item(key = "col-footer") {
                Text(
                    text = buildString {
                        append(if (collection.songs.size == 1) "1 song" else "${collection.songs.size} songs")
                        if (totalSeconds > 0) append(" · ${formatTotalDuration(totalSeconds)}")
                    },
                    fontSize = 12.5.sp,
                    color = muted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                )
            }
        }
    }
}

private suspend fun extractCollectionTint(context: Context, url: String?): Color? {
    val target = url?.takeIf { it.isNotBlank() }?.artworkAt(CARD_ART_PX) ?: return null
    return withContext(Dispatchers.IO) {
        val request = ImageRequest.Builder(context)
            .data(target)
            .size(48)
            .allowHardware(false)
            .build()
        val result = runCatching { SingletonImageLoader.get(context).execute(request) }.getOrNull()
        val bitmap = result?.image?.toBitmap() ?: return@withContext null
        averageColor(bitmap)
    }
}

private fun averageColor(bitmap: Bitmap): Color {
    var r = 0L
    var g = 0L
    var b = 0L
    var count = 0L
    val w = bitmap.width
    val h = bitmap.height
    for (y in 0 until h step 2) {
        for (x in 0 until w step 2) {
            val px = bitmap.getPixel(x, y)
            r += (px shr 16) and 0xFF
            g += (px shr 8) and 0xFF
            b += px and 0xFF
            count++
        }
    }
    if (count == 0L) return Color(0xFF1C1C22)
    return Color((r / count).toInt(), (g / count).toInt(), (b / count).toInt())
}
