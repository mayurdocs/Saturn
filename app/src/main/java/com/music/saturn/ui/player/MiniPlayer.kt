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
import androidx.compose.material3.HorizontalDivider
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
import kotlin.math.roundToInt

/**
 * Clean Apple Music-style translucent frosted mini player matching the Listen Now reference:
 * - Full-width flush translucent frosted dock right above the tab bar
 * - 44.dp rounded-corner artwork, clean bold title, crisp Play/Pause + SkipNext controls
 * - Subtle hairline top & progress divider; swipe left/right to skip tracks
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

    val barBg = if (isDark) com.music.saturn.ui.theme.AppleDarkBar else com.music.saturn.ui.theme.AppleLightBar
    val dividerColor = if (isDark) com.music.saturn.ui.theme.AppleDarkDivider else com.music.saturn.ui.theme.AppleLightDivider
    val primaryInk = if (isDark) Color.White else Color.Black
    val artBorder = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.10f)
    val smoothProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = SaturnMotion.GentleFloat,
        label = "saturnMiniProgress",
    )

    var rawDragX by remember { mutableFloatStateOf(0f) }
    val animatedDragX by animateFloatAsState(
        targetValue = rawDragX,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 480f),
        label = "saturnMiniDragX",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(barBg)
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
        HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .offset { IntOffset(animatedDragX.roundToInt(), 0) }
                .padding(start = 18.dp, end = 12.dp),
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
                    shape = RoundedCornerShape(7.dp),
                    artworkPx = CARD_ART_PX,
                    modifier = Modifier
                        .size(44.dp)
                        .border(0.6.dp, artBorder, RoundedCornerShape(7.dp)),
                )
            }

            Spacer(Modifier.width(14.dp))

            AnimatedContent(
                targetState = song,
                transitionSpec = {
                    (slideInVertically(SaturnMotion.ExpressiveIntOffset) { it / 2 } + fadeIn(tween(160))) togetherWith
                        (slideOutVertically(SaturnMotion.ExpressiveIntOffset) { -it / 2 } + fadeOut(tween(110)))
                },
                modifier = Modifier.weight(1f),
                label = "saturnMiniMeta",
            ) { displayed ->
                Text(
                    text = displayed.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp,
                    color = primaryInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(8.dp))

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
                        modifier = Modifier.size(20.dp),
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
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.width(4.dp))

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
                    tint = primaryInk.copy(alpha = 0.90f),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        // Subtle hairline playback progress along the divider between mini player & tab bar.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(dividerColor),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(smoothProgress)
                    .height(1.dp)
                    .background(primaryInk.copy(alpha = 0.55f)),
            )
        }
    }
}
