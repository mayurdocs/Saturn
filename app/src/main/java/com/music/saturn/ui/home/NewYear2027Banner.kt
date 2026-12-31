package com.music.saturn.ui.home

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.saturn.ui.theme.PoppinsFamily
import kotlinx.coroutines.delay
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.sin

/**
 * Strictly active ONLY on January 1, 2027 (tomorrow).
 * Zero timers, zero animations, zero memory overhead on every other date.
 */
internal fun isNewYearDay2027(today: LocalDate = LocalDate.now()): Boolean =
    today == LocalDate.of(2027, 1, 1)

private data class WelcomeMote(
    val xFrac: Float,
    val phaseOffset: Float,
    val speed: Float,
    val radiusDp: Float,
    val baseAlpha: Float,
    val drift: Float,
)

private val WelcomeMotes = listOf(
    WelcomeMote(0.08f, 0.05f, 0.90f, 1.8f, 0.34f, 0.018f),
    WelcomeMote(0.16f, 0.42f, 0.75f, 2.8f, 0.22f, -0.020f),
    WelcomeMote(0.24f, 0.78f, 1.08f, 1.4f, 0.36f, 0.014f),
    WelcomeMote(0.35f, 0.19f, 0.85f, 2.4f, 0.24f, -0.015f),
    WelcomeMote(0.47f, 0.61f, 1.12f, 1.6f, 0.30f, 0.017f),
    WelcomeMote(0.58f, 0.32f, 0.72f, 3.0f, 0.18f, -0.016f),
    WelcomeMote(0.68f, 0.86f, 0.98f, 1.8f, 0.34f, 0.013f),
    WelcomeMote(0.77f, 0.14f, 0.82f, 2.5f, 0.25f, -0.018f),
    WelcomeMote(0.86f, 0.50f, 1.08f, 1.5f, 0.36f, 0.014f),
    WelcomeMote(0.93f, 0.68f, 0.88f, 2.2f, 0.26f, -0.015f),
)

/**
 * One-time Apple Keynote-style New Year welcome animation — shown ONLY on January 1, 2027.
 * Tap anywhere to dismiss immediately; auto-dissolves after 2.8s and never repeats.
 */
@Composable
fun NewYearWelcomeMoment(
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!remember { isNewYearDay2027() }) return
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("saturn_new_year_2027", Context.MODE_PRIVATE)
    }
    val key = "shown_jan1_2027"
    var visible by remember { mutableStateOf(!prefs.getBoolean(key, false)) }
    if (!visible) return

    var entered by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.90f,
        animationSpec = tween(durationMillis = 900, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)),
        label = "nyMomentScale",
    )
    val drift by rememberInfiniteTransition(label = "nyMomentDrift").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4_800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "nyMomentParticles",
    )

    LaunchedEffect(Unit) {
        prefs.edit().putBoolean(key, true).apply()
        entered = true
        delay(2_800L)
        visible = false
    }

    val champagne = if (isDark) Color(0xFFF5DCA6) else Color(0xFF8A6B33)
    val veilColor = if (isDark) Color(0xEA070709) else Color(0xF2FAF7F0)
    val subtitleColor = if (isDark) Color.White.copy(alpha = 0.72f) else Color(0xFF4A4236)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(420)),
        exit = fadeOut(tween(680, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))),
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(veilColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { visible = false },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(champagne.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.46f),
                        radius = w * 0.72f,
                    ),
                    center = Offset(w * 0.5f, h * 0.46f),
                    radius = w * 0.72f,
                )
                for (mote in WelcomeMotes) {
                    val t = (drift * mote.speed + mote.phaseOffset) % 1f
                    val y = h * (0.95f - t * 0.90f)
                    val x = (w * mote.xFrac + sin(t * 2f * PI.toFloat()) * w * mote.drift).coerceIn(0f, w)
                    val env = sin(t * PI.toFloat()).coerceIn(0f, 1f)
                    val a = mote.baseAlpha * env * 1.2f
                    if (a > 0.01f) {
                        drawCircle(
                            color = champagne.copy(alpha = a.coerceAtMost(0.55f)),
                            radius = mote.radiusDp.dp.toPx(),
                            center = Offset(x, y),
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .padding(horizontal = 36.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    },
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = champagne,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "2027",
                    style = TextStyle(
                        fontFamily = PoppinsFamily,
                        fontSize = 78.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-2.5).sp,
                        brush = Brush.linearGradient(
                            colors = if (isDark) listOf(
                                Color(0xFFFFF4D8),
                                Color(0xFFEAC880),
                                Color(0xFFFFF8E8),
                            ) else listOf(
                                Color(0xFF6B5022),
                                Color(0xFFA07C3E),
                                Color(0xFF5E451B),
                            ),
                        ),
                    ),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Happy New Year",
                    fontFamily = PoppinsFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.2.sp,
                    color = subtitleColor,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
