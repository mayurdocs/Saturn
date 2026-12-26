package com.music.saturn.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.saturn.components.SaturnBitChordIcons
import com.music.saturn.components.pressScale

enum class MainTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    HOME(Routes.HOME, "Listen Now", SaturnBitChordIcons.Play),
    LIBRARY(Routes.LIBRARY, "Library", SaturnBitChordIcons.TabLibrary),
    SEARCH(Routes.SEARCH, "Search", SaturnBitChordIcons.TabSearch),
}

/**
 * Clean Apple Music-style flush translucent bottom tab bar matching the Listen Now screenshot:
 * - Seamless translucent frosted surface extending cleanly behind the system gesture bar
 * - Crisp rounded icons above 10.sp labels with subtle tap spring scale
 */
@Composable
fun CapsuleBottomNav(
    currentRoute: String?,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val barBg = if (isDark) com.music.saturn.ui.theme.AppleDarkBar else com.music.saturn.ui.theme.AppleLightBar
    val dividerColor = if (isDark) com.music.saturn.ui.theme.AppleDarkDivider else com.music.saturn.ui.theme.AppleLightDivider
    val activeInk = if (isDark) Color.White else Color.Black
    val inactiveInk = if (isDark) com.music.saturn.ui.theme.AppleDarkMuted else com.music.saturn.ui.theme.AppleLightMuted

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(barBg)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MainTab.entries.forEach { tab ->
                val selected = tab.route == currentRoute
                val interaction = remember { MutableInteractionSource() }
                val tint by animateColorAsState(
                    targetValue = if (selected) activeInk else inactiveInk,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "amTabTint",
                )
                val popScale by animateFloatAsState(
                    targetValue = if (selected) 1.05f else 1f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                    label = "amTabPop",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .pressScale(interaction, pressedScale = 0.92f)
                        .selectable(
                            selected = selected,
                            interactionSource = interaction,
                            indication = null,
                            onClick = { onSelect(tab) },
                            role = Role.Tab,
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = tint,
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer {
                                scaleX = popScale
                                scaleY = popScale
                            },
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        fontSize = 10.sp,
                        letterSpacing = 0.1.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = tint,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
