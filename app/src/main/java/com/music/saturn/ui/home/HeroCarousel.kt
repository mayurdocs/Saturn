package com.music.saturn.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.music.saturn.components.SaturnArtwork
import com.music.saturn.domain.model.Song
import kotlinx.coroutines.launch
import kotlin.math.abs

private val PillWidth = 54.dp
private val SlotGap = 10.dp
private val ActiveCorner = 28.dp

/**
 * Center-aligned hero carousel. The item nearest the viewport center expands into a wide
 * artwork-forward card while the neighbours collapse into narrow capsule previews. Width,
 * height and corner radius are interpolated from the live scroll offset, so the morph tracks
 * the finger and settles under the snap fling behaviour.
 */
@Composable
fun HeroCarousel(
    songs: List<Song>,
    onSongClick: (Song, List<Song>) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (songs.isEmpty()) return
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val activeWidth = (screenWidth * 0.72f).coerceIn(244.dp, 344.dp)
    val slotWidth = activeWidth / 2 + PillWidth / 2 + SlotGap
    val activeHeight = (activeWidth * 1.36f).coerceIn(312.dp, 440.dp)
    val pillHeight = activeHeight * 0.82f
    val horizontalPadding = ((screenWidth - slotWidth) / 2).coerceAtLeast(0.dp)

    val density = LocalDensity.current
    val metrics = remember(activeWidth, activeHeight, pillHeight, slotWidth, density) {
        HeroMetrics(
            slotWidth = slotWidth,
            activeWidthPx = with(density) { activeWidth.toPx() },
            pillWidthPx = with(density) { PillWidth.toPx() },
            activeHeightPx = with(density) { activeHeight.toPx() },
            pillHeightPx = with(density) { pillHeight.toPx() },
            slotWidthPx = with(density) { slotWidth.toPx() },
            footerHeight = 92.dp,
            activeCornerPx = with(density) { ActiveCorner.toPx() },
            pillCornerPx = with(density) { PillWidth.toPx() / 2f },
        )
    }

    val listState = rememberLazyListState()
    val flingBehavior = rememberSnapFlingBehavior(
        lazyListState = listState,
        snapPosition = SnapPosition.Center,
    )

    LazyRow(
        state = listState,
        flingBehavior = flingBehavior,
        contentPadding = PaddingValues(horizontal = horizontalPadding),
        modifier = modifier
            .fillMaxWidth()
            .height(activeHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        itemsIndexed(
            items = songs,
            key = { _, song -> song.id },
        ) { index, song ->
            HeroCarouselItem(
                index = index,
                song = song,
                songs = songs,
                listState = listState,
                metrics = metrics,
                activeWidth = activeWidth,
                onSongClick = onSongClick,
            )
        }
    }
}

private data class HeroMetrics(
    val slotWidth: Dp,
    val activeWidthPx: Float,
    val pillWidthPx: Float,
    val activeHeightPx: Float,
    val pillHeightPx: Float,
    val slotWidthPx: Float,
    val footerHeight: Dp,
    val activeCornerPx: Float,
    val pillCornerPx: Float,
)

@Composable
private fun HeroCarouselItem(
    index: Int,
    song: Song,
    songs: List<Song>,
    listState: androidx.compose.foundation.lazy.LazyListState,
    metrics: HeroMetrics,
    activeWidth: Dp,
    onSongClick: (Song, List<Song>) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val fraction by remember(listState, index, metrics.slotWidthPx) {
        derivedStateOf {
            val info = listState.layoutInfo
            val item = info.visibleItemsInfo.firstOrNull { it.index == index }
            if (item == null) {
                1f
            } else {
                val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                val itemCenter = item.offset + item.size / 2f
                (abs(itemCenter - viewportCenter) / metrics.slotWidthPx).coerceIn(0f, 1f)
            }
        }
    }
    // Smoothstep keeps the width morph gentle near the snapped center and near the pill state.
    val eased = fraction * fraction * (3f - 2f * fraction)
    val density = LocalDensity.current
    val width = with(density) { lerp(metrics.activeWidthPx, metrics.pillWidthPx, eased).toDp() }
    val height = with(density) { lerp(metrics.activeHeightPx, metrics.pillHeightPx, eased).toDp() }
    val corner = with(density) { lerp(metrics.activeCornerPx, metrics.pillCornerPx, eased).toDp() }
    val infoAlpha = (1f - fraction * 2.4f).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .width(metrics.slotWidth)
            .fillMaxHeight()
            // The item only reserves its pill-width slot; the active card is allowed to measure
            // wider and is centred, overflowing its neighbours while it is the focused one.
            .wrapContentSize(Alignment.Center, unbounded = true)
            .zIndex(1f - fraction),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(width)
                .height(height)
                .clip(RoundedCornerShape(corner))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 1f - eased),
                    shape = RoundedCornerShape(corner),
                )
                .clickable(role = Role.Button) {
                    if (fraction < 0.5f) {
                        onSongClick(song, songs)
                    } else {
                        scope.launch { listState.animateScrollToItem(index) }
                    }
                },
        ) {
            SaturnArtwork(
                artworkRes = song.artworkRes,
                artworkUrl = song.artworkUrl,
                contentDescription = "${song.title} by ${song.artistName}",
                shape = RoundedCornerShape(corner),
                highQuality = true,
                modifier = Modifier.fillMaxSize(),
            )

            // Fixed-width footer: no text reflow while the card is morphing, just clipped + faded.
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .width(activeWidth)
                    .height(metrics.footerHeight)
                    .graphicsLayer { alpha = infoAlpha }
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${song.artistName} · ${song.albumTitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onBackground),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.background,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

private fun lerp(start: Float, end: Float, fraction: Float): Float =
    start + (end - start) * fraction
