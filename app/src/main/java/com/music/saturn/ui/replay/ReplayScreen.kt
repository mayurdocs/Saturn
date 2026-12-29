package com.music.saturn.ui.replay


import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.saturn.R
import com.music.saturn.backend.SaturnRecommendationBrain
import com.music.saturn.components.SaturnArtwork
import com.music.saturn.components.StaggeredEntrance
import com.music.saturn.components.pressScale
import com.music.saturn.domain.model.Song
import kotlin.math.roundToInt

/**
 * Apple Music-style Replay activity screen with animated circular donut graphs,
 * crisp alignment, and live listening statistics from [SaturnRecommendationBrain].
 */
@Composable
fun ReplayScreen(
    snapshot: SaturnRecommendationBrain.ReplaySnapshot,
    resolvedSongs: List<Song>,
    onBack: () -> Unit,
    onPlayTopMix: (List<Song>) -> Unit,
    onSongClick: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val groupedBg = if (isDark) MaterialTheme.colorScheme.background else Color(0xFFF2F2F7)
    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainer else Color(0xFFFFFFFF)
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val divider = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
    val trackColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)

    // Refined Apple Music-inspired tonal chart palette (clean contrast, zero neon).
    val chartPalette = remember(isDark) {
        if (isDark) {
            listOf(
                Color(0xFFFFFFFF),
                Color(0xFF98A2B3),
                Color(0xFF5E6AD2),
                Color(0xFF475467),
                Color(0xFF667085),
                Color(0xFF344054),
            )
        } else {
            listOf(
                Color(0xFF000000),
                Color(0xFF4E5969),
                Color(0xFF4F5BD5),
                Color(0xFF86909C),
                Color(0xFFA9AEB8),
                Color(0xFFC9CDD4),
            )
        }
    }

    // Trigger smooth entry sweep animation for all rings.
    var animateIn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateIn = true }
    val sweepFraction by animateFloatAsState(
        targetValue = if (animateIn) 1f else 0f,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "replayRingSweep",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(groupedBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Minimal iOS navigation bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val backInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .pressScale(backInteraction, 0.88f)
                    .clip(CircleShape)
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
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Your Replay",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = ink,
            )
        }

        val hasActivity = snapshot.totalPlays > 0 || snapshot.topSongs.isNotEmpty()

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 44.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // 1) Large Apple Music Hero Header
            item(key = "replay-header") {
                StaggeredEntrance(index = 0) {
                    Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                        Text(
                            text = "Replay",
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-1.0).sp,
                            color = ink,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Your live listening summary & insights",
                            fontSize = 14.5.sp,
                            color = muted,
                        )
                    }
                }
            }

            if (!hasActivity) {
                item(key = "replay-empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(cardBg)
                            .padding(horizontal = 28.dp, vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(trackColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.MusicNote, null, tint = ink, modifier = Modifier.size(30.dp))
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "Start Listening",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = ink,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Play a few songs and your Replay rings, top artists, and daily rhythm will appear here automatically.",
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center,
                            color = muted,
                        )
                    }
                }
            } else {
                // 2) Hero Overview Card — Animated Completion Ring + Key Stats
                item(key = "replay-hero-ring") {
                    StaggeredEntrance(index = 1) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(cardBg)
                                .padding(20.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // Animated circular completion gauge
                                val completionFrac = (snapshot.avgCompletionPercent / 100f).coerceIn(0f, 1f)
                                Box(
                                    modifier = Modifier.size(134.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val strokePx = 13.dp.toPx()
                                        val inset = strokePx / 2f
                                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                                        drawArc(
                                            color = trackColor,
                                            startAngle = 0f,
                                            sweepAngle = 360f,
                                            useCenter = false,
                                            topLeft = Offset(inset, inset),
                                            size = arcSize,
                                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                                        )
                                        if (completionFrac > 0f) {
                                            drawArc(
                                                color = ink,
                                                startAngle = -90f,
                                                sweepAngle = 360f * completionFrac * sweepFraction,
                                                useCenter = false,
                                                topLeft = Offset(inset, inset),
                                                size = arcSize,
                                                style = Stroke(width = strokePx, cap = StrokeCap.Round),
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "${(snapshot.avgCompletionPercent * sweepFraction).roundToInt()}%",
                                            fontSize = 28.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = (-0.8).sp,
                                            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                                            color = ink,
                                        )
                                        Text(
                                            text = "COMPLETION",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.7.sp,
                                            color = muted,
                                        )
                                    }
                                }

                                Spacer(Modifier.width(22.dp))

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    HeroStatLine("MINUTES", snapshot.totalListenMinutes.toString(), ink, muted)
                                    HeroStatLine("SONGS PLAYED", snapshot.totalPlays.toString(), ink, muted)
                                    HeroStatLine("PEAK TIME", snapshot.peakTimeLabel, ink, muted)
                                }
                            }

                            if (resolvedSongs.isNotEmpty()) {
                                Spacer(Modifier.height(20.dp))
                                val playInteraction = remember { MutableInteractionSource() }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .pressScale(playInteraction, 0.97f)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(ink)
                                        .clickable(
                                            interactionSource = playInteraction,
                                            indication = ripple(),
                                            role = Role.Button,
                                        ) { onPlayTopMix(resolvedSongs) },
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, tint = groupedBg, modifier = Modifier.size(21.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Play Top Mix",
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = groupedBg,
                                    )
                                }
                            }
                        }
                    }
                }

                // 3) Daily Rhythm — Animated Circular Donut Chart + Aligned Legend
                item(key = "replay-rhythm-donut") {
                    StaggeredEntrance(index = 2) {
                        val labels = listOf("Morning", "Afternoon", "Evening", "Night")
                        val segments = labels.mapIndexed { idx, label ->
                            DonutSegment(
                                label = label,
                                value = snapshot.bucketDistribution.getOrElse(idx) { 0 }.toFloat(),
                                color = chartPalette[idx % chartPalette.size],
                            )
                        }
                        val total = segments.sumOf { it.value.toDouble() }.toInt()
                        ReplayDonutCard(
                            title = "DAILY RHYTHM",
                            centerValue = if (total > 0) "$total" else "0",
                            centerLabel = "PLAYS",
                            segments = segments,
                            sweepFraction = sweepFraction,
                            cardBg = cardBg,
                            trackColor = trackColor,
                            ink = ink,
                            muted = muted,
                        )
                    }
                }

                // 4) Top Artists — Circular Share Donut Chart + Ranked Rows
                if (snapshot.topArtists.isNotEmpty()) {
                    item(key = "replay-artists-card") {
                        StaggeredEntrance(index = 3) {
                            val topChartArtists = snapshot.topArtists.take(5)
                            val segments = topChartArtists.mapIndexed { idx, (name, plays) ->
                                DonutSegment(
                                    label = name,
                                    value = plays.toFloat(),
                                    color = chartPalette[idx % chartPalette.size],
                                )
                            }
                            val totalArtistPlays = segments.sumOf { it.value.toDouble() }.coerceAtLeast(1.0)
                            val leaderPct = ((topChartArtists.first().second / totalArtistPlays) * 100).roundToInt()

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(cardBg)
                                    .padding(vertical = 18.dp),
                            ) {
                                Text(
                                    text = "TOP ARTISTS",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.7.sp,
                                    color = muted,
                                    modifier = Modifier.padding(horizontal = 20.dp),
                                )
                                Spacer(Modifier.height(14.dp))
                                DonutRowContent(
                                    centerValue = "$leaderPct%",
                                    centerLabel = "TOP #1",
                                    segments = segments,
                                    sweepFraction = sweepFraction,
                                    trackColor = trackColor,
                                    ink = ink,
                                    muted = muted,
                                    modifier = Modifier.padding(horizontal = 20.dp),
                                )
                                Spacer(Modifier.height(18.dp))
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp), thickness = 0.5.dp, color = divider)
                                Spacer(Modifier.height(6.dp))
                                snapshot.topArtists.forEachIndexed { idx, (name, plays) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = muted,
                                            modifier = Modifier.width(26.dp),
                                        )
                                        Text(
                                            text = name,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = if (plays == 1) "1 play" else "$plays plays",
                                            fontSize = 13.sp,
                                            color = muted,
                                        )
                                    }
                                    if (idx < snapshot.topArtists.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 46.dp, end = 20.dp),
                                            thickness = 0.5.dp,
                                            color = divider,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5) Top Moods — Circular Donut Chart (shown when real mood data exists)
                if (snapshot.topMoods.isNotEmpty()) {
                    item(key = "replay-moods-donut") {
                        StaggeredEntrance(index = 4) {
                            val top = snapshot.topMoods.take(5)
                            val segments = top.mapIndexed { idx, (mood, count) ->
                                DonutSegment(
                                    label = mood.replaceFirstChar { it.uppercase() },
                                    value = count.toFloat(),
                                    color = chartPalette[idx % chartPalette.size],
                                )
                            }
                            ReplayDonutCard(
                                title = "MOOD SPECTRUM",
                                centerValue = "${top.size}",
                                centerLabel = "MOODS",
                                segments = segments,
                                sweepFraction = sweepFraction,
                                cardBg = cardBg,
                                trackColor = trackColor,
                                ink = ink,
                                muted = muted,
                            )
                        }
                    }
                }

                // 6) Top Songs — Artwork + Rank + Mini Circular Completion Ring
                if (snapshot.topSongs.isNotEmpty()) {
                    item(key = "replay-songs") {
                        StaggeredEntrance(index = 5) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(cardBg)
                                    .padding(vertical = 16.dp),
                            ) {
                                Text(
                                    text = "TOP SONGS",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.7.sp,
                                    color = muted,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
                                )
                                Spacer(Modifier.height(8.dp))
                                snapshot.topSongs.forEachIndexed { idx, sig ->
                                    val matched = resolvedSongs.firstOrNull { it.id == sig.songId }
                                    val completion = sig.avgCompletion.coerceIn(0f, 1f)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = matched != null) { matched?.let(onSongClick) }
                                            .padding(horizontal = 20.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = muted,
                                            modifier = Modifier.width(24.dp),
                                        )
                                        SaturnArtwork(
                                            artworkRes = matched?.artworkRes ?: R.drawable.art_cosmos,
                                            artworkUrl = matched?.artworkUrl,
                                            contentDescription = sig.title,
                                            shape = RoundedCornerShape(9.dp),
                                            artworkPx = CARD_ART_PX,
                                            modifier = Modifier.size(46.dp),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = sig.title.ifBlank { "Track" },
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Spacer(Modifier.height(1.dp))
                                            Text(
                                                text = sig.artistName,
                                                fontSize = 12.5.sp,
                                                color = muted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        MiniCompletionRing(
                                            progress = completion * sweepFraction,
                                            percentLabel = "${(completion * 100).roundToInt()}",
                                            activeColor = ink,
                                            trackColor = trackColor,
                                        )
                                    }
                                    if (idx < snapshot.topSongs.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 102.dp, end = 20.dp),
                                            thickness = 0.5.dp,
                                            color = divider,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class DonutSegment(
    val label: String,
    val value: Float,
    val color: Color,
)

@Composable
private fun HeroStatLine(
    label: String,
    value: String,
    ink: Color,
    muted: Color,
) {
    Column {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.7.sp,
            color = muted,
        )
        Text(
            text = value,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ReplayDonutCard(
    title: String,
    centerValue: String,
    centerLabel: String,
    segments: List<DonutSegment>,
    sweepFraction: Float,
    cardBg: Color,
    trackColor: Color,
    ink: Color,
    muted: Color,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(cardBg)
            .padding(20.dp),
    ) {
        Text(
            text = title,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.7.sp,
            color = muted,
        )
        Spacer(Modifier.height(16.dp))
        DonutRowContent(
            centerValue = centerValue,
            centerLabel = centerLabel,
            segments = segments,
            sweepFraction = sweepFraction,
            trackColor = trackColor,
            ink = ink,
            muted = muted,
        )
    }
}

@Composable
private fun DonutRowContent(
    centerValue: String,
    centerLabel: String,
    segments: List<DonutSegment>,
    sweepFraction: Float,
    trackColor: Color,
    ink: Color,
    muted: Color,
    modifier: Modifier = Modifier,
) {
    val total = segments.sumOf { it.value.toDouble() }.toFloat()

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // True circular Donut Chart with clean gap spacing & rounded arcs
        Box(
            modifier = Modifier.size(132.dp),
            contentAlignment = Alignment.Center,
        ) {
            DonutRingCanvas(
                segments = segments,
                total = total,
                sweepFraction = sweepFraction,
                trackColor = trackColor,
                strokeWidth = 15.dp,
                modifier = Modifier.fillMaxSize(),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = centerValue,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                    color = ink,
                )
                Text(
                    text = centerLabel,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.7.sp,
                    color = muted,
                )
            }
        }

        Spacer(Modifier.width(20.dp))

        // Perfectly aligned legend rows
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            segments.forEach { seg ->
                val pct = if (total > 0f) ((seg.value / total) * 100f).roundToInt() else 0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(seg.color),
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = seg.label,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "$pct%",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = muted,
                    )
                }
            }
        }
    }
}

@Composable
private fun DonutRingCanvas(
    segments: List<DonutSegment>,
    total: Float,
    sweepFraction: Float,
    trackColor: Color,
    strokeWidth: Dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = strokeWidth.toPx()
        val inset = strokePx / 2f
        val arcSize = Size(size.width - strokePx, size.height - strokePx)
        drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokePx),
        )
        if (total <= 0f) return@Canvas

        val nonZero = segments.count { it.value > 0f }
        val gapDeg = if (nonZero > 1) 4f else 0f
        var cursorDeg = -90f
        segments.forEach { seg ->
            if (seg.value <= 0f) return@forEach
            val fullSweep = (seg.value / total) * 360f
            val drawSweep = ((fullSweep - gapDeg).coerceAtLeast(1.5f)) * sweepFraction
            drawArc(
                color = seg.color,
                startAngle = cursorDeg + gapDeg / 2f,
                sweepAngle = drawSweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Butt),
            )
            cursorDeg += fullSweep
        }
    }
}

@Composable
private fun MiniCompletionRing(
    progress: Float,
    percentLabel: String,
    activeColor: Color,
    trackColor: Color,
) {
    Box(
        modifier = Modifier.size(34.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 3.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx),
            )
            if (progress > 0f) {
                drawArc(
                    color = activeColor,
                    startAngle = -90f,
                    sweepAngle = 360f * progress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }
        Text(
            text = percentLabel,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = activeColor,
        )
    }
}
