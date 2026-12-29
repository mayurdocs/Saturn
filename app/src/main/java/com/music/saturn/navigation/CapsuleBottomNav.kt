package com.music.saturn.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.music.saturn.components.SaturnBitChordIcons
import com.music.saturn.components.pressScale
import com.music.saturn.ui.theme.saturnLiquidGlass
import kotlin.math.abs

enum class MainTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    HOME(Routes.HOME, "Home", SaturnBitChordIcons.Home),
    LIBRARY(Routes.LIBRARY, "Library", SaturnBitChordIcons.TabLibrary),
    SETTINGS(Routes.SETTINGS, "Settings", SaturnBitChordIcons.Gear),
    SEARCH(Routes.SEARCH, "Search", SaturnBitChordIcons.TabSearch),
}

private val PRIMARY_PILL_TABS = listOf(MainTab.HOME, MainTab.LIBRARY, MainTab.SETTINGS)

/**
 * Icon-only floating capsule bottom navigation bar inspired by the iOS Apple Music layout:
 * - Left floating pill holds large crisp icons (`Home · Library · Settings`) with a
 *   GPU-translated, fluid spring-gliding active pill indicator.
 * - Right detached circular button holds `Search`.
 * - Uses clean neutral opaque surfaces (no heavy glass blur yet) ready for future glass styling.
 */
@Composable
fun CapsuleBottomNav(
    currentRoute: String?,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val haptic = LocalHapticFeedback.current
    val activePillBg = if (isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.10f)
    val activeInk = if (isDark) Color.White else Color.Black
    val inactiveInk = if (isDark) Color.White.copy(alpha = 0.58f) else Color.Black.copy(alpha = 0.50f)

    val selectedPillIdx = PRIMARY_PILL_TABS.indexOfFirst { it.route == currentRoute }
    val searchSelected = currentRoute == MainTab.SEARCH.route
    val barHeight = 60.dp

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Primary floating pill: Home · Library · Settings (icon-only, large & silky smooth)
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .height(barHeight)
                .saturnLiquidGlass(
                    shape = CircleShape,
                    elevation = if (isDark) 16.dp else 14.dp,
                    darkModeOverride = isDark,
                )
                .padding(4.dp),
        ) {
            val slotWidth = maxWidth / PRIMARY_PILL_TABS.size
            val slotWidthPx = with(LocalDensity.current) { slotWidth.toPx() }
            val targetIdx = selectedPillIdx.coerceAtLeast(0).toFloat()

            val indicatorAlpha by animateFloatAsState(
                targetValue = if (selectedPillIdx >= 0) 1f else 0f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                label = "pillIndicatorAlpha",
            )
            val indicatorScale by animateFloatAsState(
                targetValue = if (selectedPillIdx >= 0) 1f else 0.86f,
                animationSpec = spring(dampingRatio = 0.76f, stiffness = 320f),
                label = "pillIndicatorScale",
            )
            // Fluid GPU-only horizontal glide (zero per-frame relayout = 120Hz smooth).
            val animatedIdx by animateFloatAsState(
                targetValue = targetIdx,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f),
                label = "pillIndicatorIdx",
            )
            // Subtle elastic horizontal stretch proportional to travel distance mid-glide.
            val travelDelta = abs(animatedIdx - targetIdx).coerceIn(0f, 1f)
            val glideStretchX = 1f + (travelDelta * 0.10f)
            val glideSquishY = 1f - (travelDelta * 0.04f)

            Box(
                modifier = Modifier
                    .width(slotWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = animatedIdx * slotWidthPx
                        alpha = indicatorAlpha
                        scaleX = indicatorScale * glideStretchX
                        scaleY = indicatorScale * glideSquishY
                    }
                    .clip(CircleShape)
                    .background(activePillBg),
            )

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PRIMARY_PILL_TABS.forEach { tab ->
                    val selected = tab.route == currentRoute
                    val interaction = remember { MutableInteractionSource() }
                    val tint by animateColorAsState(
                        targetValue = if (selected) activeInk else inactiveInk,
                        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                        label = "amTabTint",
                    )
                    val popScale by animateFloatAsState(
                        targetValue = if (selected) 1.08f else 0.96f,
                        animationSpec = spring(dampingRatio = 0.68f, stiffness = 300f),
                        label = "amTabPop",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .pressScale(interaction, pressedScale = 0.90f)
                            .clip(CircleShape)
                            .selectable(
                                selected = selected,
                                interactionSource = interaction,
                                indication = null,
                                onClick = {
                                    if (!selected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onSelect(tab)
                                },
                                role = Role.Tab,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier
                                .size(26.dp)
                                .graphicsLayer {
                                    scaleX = popScale
                                    scaleY = popScale
                                },
                        )
                    }
                }
            }
        }

        // Detached circular floating Search button on the right (large icon-only).
        val searchInteraction = remember { MutableInteractionSource() }
        val searchTint by animateColorAsState(
            targetValue = if (searchSelected) activeInk else activeInk.copy(alpha = 0.85f),
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            label = "searchBtnTint",
        )
        val searchFillAlpha by animateFloatAsState(
            targetValue = if (searchSelected) 1f else 0f,
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            label = "searchBtnFillAlpha",
        )
        val searchFillScale by animateFloatAsState(
            targetValue = if (searchSelected) 1f else 0.80f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 300f),
            label = "searchBtnFillScale",
        )
        val searchPop by animateFloatAsState(
            targetValue = if (searchSelected) 1.09f else 1f,
            animationSpec = spring(dampingRatio = 0.68f, stiffness = 300f),
            label = "searchBtnPop",
        )

        Box(
            modifier = Modifier
                .size(barHeight)
                .pressScale(searchInteraction, pressedScale = 0.88f)
                .saturnLiquidGlass(
                    shape = CircleShape,
                    elevation = if (isDark) 16.dp else 14.dp,
                    darkModeOverride = isDark,
                )
                .selectable(
                    selected = searchSelected,
                    interactionSource = searchInteraction,
                    indication = null,
                    onClick = {
                        if (!searchSelected) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSelect(MainTab.SEARCH)
                    },
                    role = Role.Tab,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
                    .graphicsLayer {
                        alpha = searchFillAlpha
                        scaleX = searchFillScale
                        scaleY = searchFillScale
                    }
                    .clip(CircleShape)
                    .background(activePillBg),
            )
            Icon(
                imageVector = MainTab.SEARCH.icon,
                contentDescription = MainTab.SEARCH.label,
                tint = searchTint,
                modifier = Modifier
                    .size(26.dp)
                    .graphicsLayer {
                        scaleX = searchPop
                        scaleY = searchPop
                    },
            )
        }
    }
}
