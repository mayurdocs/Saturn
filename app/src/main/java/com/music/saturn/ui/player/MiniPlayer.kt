package com.music.saturn.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.saturn.components.SaturnArtwork
import com.music.saturn.components.SaturnBitChordIcons
import com.music.saturn.components.SaturnMotion
import com.music.saturn.components.pressScale
import com.music.saturn.domain.model.Song
import com.music.saturn.ui.theme.saturnLiquidGlass
import kotlin.math.roundToInt

/**
 * Floating full-pill Apple Music-inspired mini player docked above the floating navigation bar.
 * Keeps clean neutral opaque surfaces (no heavy glass blur) with crisp typography, rounded
 * artwork, subtle drop shadow, swipe-to-skip gestures, and hairline progress along the bottom edge.
 */
@Composable
fun MiniPlayer(
    song: Song,
    isPlaying: Boolean,
    isBuffering: Boolean = false,
    progress: Float = 0f,
    onExpand: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val haptic = LocalHapticFeedback.current
    val rowInteraction = remember { MutableInteractionSource() }
    val playInteraction = remember { MutableInteractionSource() }
    val nextInteraction = remember { MutableInteractionSource() }

    val primaryInk = if (isDark) Color.White else Color.Black
    val secondaryInk = if (isDark) Color.White.copy(alpha = 0.68f) else Color.Black.copy(alpha = 0.62f)
    val artBorder = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)

    var rawDragX by remember { mutableFloatStateOf(0f) }
    val animatedDragX by animateFloatAsState(
        targetValue = rawDragX,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 480f),
        label = "saturnMiniDragX",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .saturnLiquidGlass(
                shape = CircleShape,
                elevation = if (isDark) 16.dp else 14.dp,
                darkModeOverride = isDark,
            )
            .pointerInput(song.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        when {
                            rawDragX < -96f -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onNext()
                            }
                            rawDragX > 96f -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPrevious()
                            }
                        }
                        rawDragX = 0f
                    },
                    onDragCancel = { rawDragX = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        rawDragX = (rawDragX + dragAmount * 0.62f).coerceIn(-120f, 120f)
                    },
                )
            }
            .clickable(
                interactionSource = rowInteraction,
                indication = ripple(),
                role = Role.Button,
                onClick = onExpand,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .offset { IntOffset(animatedDragX.roundToInt(), 0) }
                .padding(start = 10.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedContent(
                targetState = song,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(SaturnMotion.ExpressiveFloat, 0.92f)) togetherWith
                        (fadeOut(tween(120)) + scaleOut(SaturnMotion.SnappyFloat, 0.92f))
                },
                label = "saturnMiniArt",
            ) { displayed ->
                SaturnArtwork(
                    artworkRes = displayed.artworkRes,
                    artworkUrl = displayed.artworkUrl,
                    contentDescription = "Artwork for ${displayed.title}",
                    shape = RoundedCornerShape(10.dp),
                    artworkPx = CARD_ART_PX,
                    modifier = Modifier
                        .size(40.dp)
                        .border(0.5.dp, artBorder, RoundedCornerShape(10.dp)),
                )
            }

            Spacer(Modifier.width(12.dp))

            AnimatedContent(
                targetState = song,
                transitionSpec = {
                    (slideInVertically(SaturnMotion.ExpressiveIntOffset) { it / 2 } + fadeIn(tween(160))) togetherWith
                        (slideOutVertically(SaturnMotion.ExpressiveIntOffset) { -it / 2 } + fadeOut(tween(110)))
                },
                modifier = Modifier.weight(1f),
                label = "saturnMiniMeta",
            ) { displayed ->
                Column {
                    Text(
                        text = displayed.title,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp,
                        color = primaryInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (displayed.artistName.isNotBlank()) {
                        Text(
                            text = displayed.artistName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = (-0.1).sp,
                            color = secondaryInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(Modifier.width(6.dp))

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .pressScale(playInteraction, pressedScale = 0.86f)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = playInteraction,
                        indication = ripple(bounded = true),
                        role = Role.Button,
                        onClick = onTogglePlay,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (isBuffering && !isPlaying) {
                    CircularProgressIndicator(
                        color = primaryInk,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(19.dp),
                    )
                } else {
                    AnimatedContent(
                        targetState = isPlaying,
                        transitionSpec = {
                            (scaleIn(SaturnMotion.ExpressiveFloat, 0.65f) + fadeIn()) togetherWith
                                (scaleOut(SaturnMotion.SnappyFloat, 0.65f) + fadeOut())
                        },
                        label = "saturnMiniPlayIcon",
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) SaturnBitChordIcons.Pause else SaturnBitChordIcons.Play,
                            contentDescription = if (playing) "Pause" else "Play",
                            tint = primaryInk,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.width(2.dp))

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .pressScale(nextInteraction, pressedScale = 0.86f)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = nextInteraction,
                        indication = ripple(bounded = true),
                        role = Role.Button,
                        onClick = onNext,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SaturnBitChordIcons.SkipNext,
                    contentDescription = "Next track",
                    tint = primaryInk.copy(alpha = 0.92f),
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}
