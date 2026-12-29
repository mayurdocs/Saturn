package com.music.saturn.ui.library


import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.saturn.components.EmptyState
import com.music.saturn.components.SaturnArtwork
import com.music.saturn.components.SaturnBitChordIcons
import com.music.saturn.components.formatDuration
import com.music.saturn.components.pressScale
import com.music.saturn.components.songClickable
import com.music.saturn.domain.model.Song

/** Apple Music-style Listening History timeline screen. */
@Composable
fun HistoryScreen(
    songs: List<Song>,
    onBack: () -> Unit,
    onSongClick: (Song) -> Unit,
    onStartMix: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = MaterialTheme.colorScheme.background
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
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
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = ink, modifier = Modifier.size(22.dp))
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 36.dp),
        ) {
            item(key = "hist-title") {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                    Text(
                        text = "History",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                        color = ink,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (songs.isEmpty()) "No recently played tracks yet" else "${songs.size} recently played songs",
                        fontSize = 13.5.sp,
                        color = muted,
                    )
                }
                Spacer(Modifier.height(10.dp))
            }

            if (songs.isEmpty()) {
                item(key = "hist-empty") {
                    EmptyState(
                        icon = Icons.Rounded.History,
                        title = "Nothing here yet",
                        message = "Songs you play will appear in your listening timeline.",
                        modifier = Modifier.padding(top = 48.dp),
                    )
                }
            } else {
                itemsIndexed(
                    items = songs,
                    key = { idx, s -> "hist-${s.id}-$idx" },
                ) { idx, song ->
                    val interaction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressScale(interaction, 0.98f)
                            .songClickable(
                                song = song,
                                interactionSource = interaction,
                            ) { onSongClick(song) }
                            .padding(horizontal = 20.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SaturnArtwork(
                            artworkRes = song.artworkRes,
                            artworkUrl = song.artworkUrl,
                            contentDescription = song.title,
                            shape = RoundedCornerShape(8.dp),
                            artworkPx = CARD_ART_PX,
                            modifier = Modifier
                                .size(52.dp)
                                .border(0.5.dp, ink.copy(alpha = 0.08f), RoundedCornerShape(8.dp)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = song.artistName,
                                fontSize = 12.5.sp,
                                color = muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (song.durationSeconds > 0) {
                            Text(
                                text = formatDuration(song.durationSeconds),
                                fontSize = 12.sp,
                                color = muted,
                                modifier = Modifier.padding(end = 4.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button) { onStartMix(song) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = SaturnBitChordIcons.Infinity,
                                contentDescription = "Start mix",
                                tint = muted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    if (idx < songs.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 84.dp, end = 20.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        )
                    }
                }
            }
        }
    }
}
