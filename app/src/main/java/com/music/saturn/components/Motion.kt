package com.music.saturn.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Shared Material 3 expressive motion specs used across Saturn. */
object SaturnMotion {
    val ExpressiveFloat = spring<Float>(dampingRatio = 0.68f, stiffness = 360f)
    val ExpressiveDp = spring<Dp>(dampingRatio = 0.72f, stiffness = 380f)
    val ExpressiveIntOffset = spring<IntOffset>(dampingRatio = 0.74f, stiffness = 340f)
    val ExpressiveIntSize = spring<IntSize>(dampingRatio = 0.74f, stiffness = 340f)
    val SnappyFloat = spring<Float>(dampingRatio = 0.78f, stiffness = 540f)
    val GentleFloat = spring<Float>(dampingRatio = 0.9f, stiffness = 260f)
}

/** Tactile spring scale-down while the given [interactionSource] is pressed. */
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = SaturnMotion.SnappyFloat,
        label = "pressScale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** Staggered entrance combining vertical glide, subtle scale, and fade. */
@Composable
fun StaggeredEntrance(
    index: Int,
    modifier: Modifier = Modifier,
    stepDelayMs: Int = 45,
    maxDelayMs: Int = 360,
    offsetYDp: Dp = 20.dp,
    content: @Composable () -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    val delayMs = (index.coerceAtLeast(0) * stepDelayMs).coerceAtMost(maxDelayMs)
    LaunchedEffect(Unit) {
        if (delayMs > 0) delay(delayMs.toLong())
        visible = true
    }
    val density = LocalDensity.current
    val offsetPx = with(density) { offsetYDp.toPx() }

    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "entranceAlpha",
    )
    val translationY by animateFloatAsState(
        targetValue = if (visible) 0f else offsetPx,
        animationSpec = SaturnMotion.ExpressiveFloat,
        label = "entranceOffsetY",
    )
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.97f,
        animationSpec = SaturnMotion.ExpressiveFloat,
        label = "entranceScale",
    )
    Box(
        modifier = modifier.graphicsLayer {
            this.alpha = alpha
            this.translationY = translationY
            scaleX = scale
            scaleY = scale
        },
    ) {
        content()
    }
}

/** Animated Material 3 shimmer brush shared by skeleton placeholders. */
@Composable
fun rememberShimmerBrush(): Brush {
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)
    val transition = rememberInfiniteTransition(label = "saturnShimmer")
    val shift by transition.animateFloat(
        initialValue = -300f,
        targetValue = 1100f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerShift",
    )
    return Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(shift, shift * 0.25f),
        end = Offset(shift + 380f, shift * 0.25f + 160f),
    )
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    brush: Brush = rememberShimmerBrush(),
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(brush),
    )
}

@Composable
fun SongListShimmer(
    count: Int = 7,
    modifier: Modifier = Modifier,
) {
    val brush = rememberShimmerBrush()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        repeat(count) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ShimmerBox(
                    modifier = Modifier.size(52.dp),
                    shape = RoundedCornerShape(13.dp),
                    brush = brush,
                )
                Spacer(Modifier.width(13.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(if (it % 2 == 0) 0.62f else 0.74f)
                            .height(14.dp),
                        shape = CircleShape,
                        brush = brush,
                    )
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(if (it % 2 == 0) 0.40f else 0.48f)
                            .height(11.dp),
                        shape = CircleShape,
                        brush = brush,
                    )
                }
                Spacer(Modifier.width(12.dp))
                ShimmerBox(
                    modifier = Modifier
                        .width(34.dp)
                        .height(12.dp),
                    shape = CircleShape,
                    brush = brush,
                )
            }
        }
    }
}

/** Smooth 3-bar dancing equalizer indicator for active playback. */
@Composable
fun MiniEqualizerBars(
    isPlaying: Boolean,
    color: Color = MaterialTheme.colorScheme.onBackground,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "miniEq")
    val bar1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eq1",
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(360, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eq2",
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(480, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eq3",
    )
    val h1 by animateFloatAsState(if (isPlaying) bar1 else 0.28f, SaturnMotion.GentleFloat, label = "h1")
    val h2 by animateFloatAsState(if (isPlaying) bar2 else 0.46f, SaturnMotion.GentleFloat, label = "h2")
    val h3 by animateFloatAsState(if (isPlaying) bar3 else 0.24f, SaturnMotion.GentleFloat, label = "h3")

    Row(
        modifier = modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        listOf(h1, h2, h3).forEach { fraction ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((14f * fraction.coerceIn(0.2f, 1f)).dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}
