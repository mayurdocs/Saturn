package com.music.saturn.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import com.music.saturn.domain.model.Song

/**
 * Global long-press callback provided by SaturnApp so long-pressing ANY song anywhere
 * (Home, Search, Library, Artist, Album, Playlist, History, Replay, Queue) pops open
 * Saturn's frosted Song Options modal sheet.
 */
val LocalSongLongPress = staticCompositionLocalOf<((Song) -> Unit)?> { null }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.songClickable(
    song: Song,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    boundedRipple: Boolean = true,
    onClick: () -> Unit,
): Modifier {
    val onLongPress = LocalSongLongPress.current
    val haptic = LocalHapticFeedback.current
    return this.combinedClickable(
        interactionSource = interactionSource,
        indication = if (boundedRipple) ripple() else null,
        role = Role.Button,
        onClick = onClick,
        onLongClick = onLongPress?.let { handler ->
            {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                handler(song)
            }
        },
    )
}
