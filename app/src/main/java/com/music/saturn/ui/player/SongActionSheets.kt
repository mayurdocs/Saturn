package com.music.saturn.ui.player


import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.ThumbUpOffAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.saturn.backend.UserPlaylist
import com.music.saturn.components.SaturnArtwork
import com.music.saturn.components.SaturnPlayerIcons
import com.music.saturn.components.SaturnIconButton
import com.music.saturn.components.formatDuration
import com.music.saturn.components.pressScale
import com.music.saturn.components.SaturnSegmentedRow
import com.music.saturn.domain.model.Song
import com.music.saturn.settings.PlaybackSpeedOption

/**
 * Apple Music-style Song Context Sheet (long-press menu & ••• options):
 * - Header card: rounded artwork, bold title, muted artist · duration, frosted Star & Close discs
 * - 3 equal rounded-rect quick tiles: Play Next · Playlist · Share
 * - Grouped inset card with crisp hairlines: Start Radio · Add to Queue · Spatial Audio · Go to Album · Go to Artist
 * - Separate Queue actions card (Remove / Clear Queue)
 */
@Composable
fun SongActionsSheetContent(
    song: Song,
    isLiked: Boolean,
    accent: Color,
    canGoToAlbum: Boolean,
    canGoToArtist: Boolean,
    showRemoveFromQueue: Boolean,
    onDismiss: () -> Unit,
    onToggleLike: () -> Unit,
    onPlayNext: () -> Unit,
    onOpenSaveToPlaylist: () -> Unit,
    onShare: () -> Unit,
    onStartMix: () -> Unit,
    onAddToQueue: () -> Unit,
    onGoToAlbum: () -> Unit,
    onGoToArtist: () -> Unit,
    onOpenOutput: () -> Unit,
    onRemoveFromQueue: () -> Unit,
    onDismissQueue: () -> Unit,
    sleepTimerMinutes: Int? = null,
    sleepTimerMillisLeft: Long? = null,
    onOpenSleepTimer: (() -> Unit)? = null,
    playbackSpeed: PlaybackSpeedOption? = null,
    onPlaybackSpeedChange: ((PlaybackSpeedOption) -> Unit)? = null,
    isDownloaded: Boolean = false,
    downloadProgress: Float? = null,
    onDownloadToggle: (() -> Unit)? = null,
) {
    val cardColor = Color.White.copy(alpha = 0.09f)
    val dividerColor = Color.White.copy(alpha = 0.08f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp),
    ) {
        // Header row: Artwork + Title + Artist · duration + Star disc + Close disc
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SaturnArtwork(
                artworkRes = song.artworkRes,
                artworkUrl = song.artworkUrl,
                contentDescription = song.title,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(56.dp),
            )
            Spacer(Modifier.width(13.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                val meta = buildString {
                    append(song.artistName)
                    if (song.durationSeconds > 0) {
                        append(" · ")
                        append(formatDuration(song.durationSeconds))
                    }
                }
                Text(
                    text = meta,
                    fontSize = 13.5.sp,
                    color = Color.White.copy(alpha = 0.62f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            val starInt = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .pressScale(starInt, 0.86f)
                    .clip(CircleShape)
                    .background(if (isLiked) Color.White else Color.White.copy(alpha = 0.14f))
                    .clickable(interactionSource = starInt, indication = ripple(bounded = true), role = Role.Button, onClick = onToggleLike),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isLiked) SaturnPlayerIcons.StarFilled else SaturnPlayerIcons.Star,
                    contentDescription = if (isLiked) "Remove favorite" else "Favorite",
                    tint = if (isLiked) Color(0xFF1A1A1E) else Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            val closeInt = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .pressScale(closeInt, 0.86f)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable(interactionSource = closeInt, indication = ripple(bounded = true), role = Role.Button, onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Signature Apple Music 3-tile quick action strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QuickActionTile(
                icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                label = "Play Next",
                onClick = onPlayNext,
                modifier = Modifier.weight(1f),
            )
            QuickActionTile(
                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                label = "Playlist",
                onClick = onOpenSaveToPlaylist,
                modifier = Modifier.weight(1f),
            )
            QuickActionTile(
                icon = SaturnPlayerIcons.Share,
                label = "Share",
                onClick = onShare,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(14.dp))

        // Grouped inset card (iOS / Apple Music style with trailing icons & hairlines)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(cardColor),
        ) {
            AppleSheetRow(
                label = "Create Station",
                icon = SaturnPlayerIcons.Infinity,
                onClick = onStartMix,
            )
            HorizontalDivider(modifier = Modifier.padding(start = 18.dp), thickness = 0.5.dp, color = dividerColor)
            AppleSheetRow(
                label = "Add to Queue",
                icon = SaturnPlayerIcons.Queue,
                onClick = onAddToQueue,
            )
            HorizontalDivider(modifier = Modifier.padding(start = 18.dp), thickness = 0.5.dp, color = dividerColor)
            AppleSheetRow(
                label = if (isLiked) "Remove Favorite" else "Favorite",
                icon = if (isLiked) SaturnPlayerIcons.StarFilled else SaturnPlayerIcons.Star,
                onClick = onToggleLike,
            )
            if (onDownloadToggle != null && !song.isLocal) {
                HorizontalDivider(modifier = Modifier.padding(start = 18.dp), thickness = 0.5.dp, color = dividerColor)
                val dlLabel = when {
                    downloadProgress != null -> "Downloading ${(downloadProgress * 100).toInt()}%…"
                    isDownloaded -> "Remove Download"
                    else -> "Download for Offline"
                }
                val dlIcon = if (isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download
                AppleSheetRow(
                    label = dlLabel,
                    icon = dlIcon,
                    onClick = onDownloadToggle,
                )
            }
            HorizontalDivider(modifier = Modifier.padding(start = 18.dp), thickness = 0.5.dp, color = dividerColor)
            AppleSheetRow(
                label = "Spatial Audio",
                icon = SaturnPlayerIcons.Waveform,
                onClick = onOpenOutput,
            )
            if (canGoToAlbum) {
                HorizontalDivider(modifier = Modifier.padding(start = 18.dp), thickness = 0.5.dp, color = dividerColor)
                AppleSheetRow(
                    label = "Go to Album",
                    icon = SaturnPlayerIcons.AlbumsStack,
                    onClick = onGoToAlbum,
                )
            }
            if (canGoToArtist) {
                HorizontalDivider(modifier = Modifier.padding(start = 18.dp), thickness = 0.5.dp, color = dividerColor)
                AppleSheetRow(
                    label = "Go to Artist",
                    icon = SaturnPlayerIcons.ArtistMic,
                    onClick = onGoToArtist,
                )
            }
        }

        // Playback controls card: Sleep Timer & Playback Speed.
        if (onOpenSleepTimer != null || (playbackSpeed != null && onPlaybackSpeedChange != null)) {
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardColor),
            ) {
                if (onOpenSleepTimer != null) {
                    val timerLabel = sleepTimerMillisLeft?.takeIf { it > 0L }?.let { formatTimerBadge(it) }
                        ?: sleepTimerMinutes?.let { "${it}m" }
                        ?: "Off"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clickable(role = Role.Button, onClick = onOpenSleepTimer)
                            .padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Sleep Timer",
                            fontSize = 15.5.sp,
                            color = Color.White,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = timerLabel,
                            fontSize = 14.sp,
                            fontWeight = if (sleepTimerMillisLeft != null && sleepTimerMillisLeft > 0L) FontWeight.SemiBold else FontWeight.Normal,
                            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                            color = if (sleepTimerMillisLeft != null && sleepTimerMillisLeft > 0L) Color.White else Color.White.copy(alpha = 0.58f),
                        )
                    }
                    if (playbackSpeed != null && onPlaybackSpeedChange != null) {
                        HorizontalDivider(modifier = Modifier.padding(start = 18.dp), thickness = 0.5.dp, color = dividerColor)
                    }
                }
                if (playbackSpeed != null && onPlaybackSpeedChange != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Speed,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.88f),
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "Playback Speed",
                                fontSize = 15.5.sp,
                                color = Color.White,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = playbackSpeed.label,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.65f),
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        SaturnSegmentedRow(
                            options = PlaybackSpeedOption.entries,
                            selected = playbackSpeed,
                            onSelect = onPlaybackSpeedChange,
                            label = { it.label },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Separate Queue actions card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(cardColor),
        ) {
            if (showRemoveFromQueue) {
                AppleSheetRow(
                    label = "Remove from Queue",
                    icon = Icons.Rounded.DeleteOutline,
                    tint = Color(0xFFFF6961),
                    onClick = onRemoveFromQueue,
                )
                HorizontalDivider(modifier = Modifier.padding(start = 18.dp), thickness = 0.5.dp, color = dividerColor)
            }
            AppleSheetRow(
                label = "Clear Queue",
                icon = Icons.Rounded.ClearAll,
                tint = Color(0xFFFF6961),
                onClick = onDismissQueue,
            )
        }
    }
}

private fun formatTimerBadge(millisLeft: Long): String {
    val totalSec = ((millisLeft + 999L) / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0L) "%d:%02d:%02d".format(hrs, mins, secs) else "%d:%02d".format(mins, secs)
}

@Composable
private fun AppleSheetRow(
    label: String,
    icon: ImageVector,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .pressScale(interaction, 0.985f)
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 16.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.2).sp,
            color = tint,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint.copy(alpha = 0.88f),
            modifier = Modifier.size(21.dp),
        )
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .height(74.dp)
            .pressScale(interaction, 0.94f)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF26262B))
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun ActionListRow(
    icon: ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .pressScale(interaction, 0.985f)
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(23.dp),
        )
        Spacer(Modifier.width(18.dp))
        Text(
            text = label,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White,
        )
    }
}

/**
 * YouTube Music-style "Save 1 song to playlist" sheet matching the right panel of the screenshot:
 * - Header: "Save 1 song to playlist" + Close
 * - Recent horizontal square playlist strip
 * - All playlists list (including Liked music + user-created playlists with live checkmarks)
 * - Bottom-right "+ New playlist" pill button with inline Create Playlist dialog
 */
@Composable
fun SaveToPlaylistSheetContent(
    song: Song,
    isLiked: Boolean,
    likedCount: Int,
    playlists: List<UserPlaylist>,
    accent: Color,
    ambient: Color,
    onDismiss: () -> Unit,
    onToggleLike: () -> Unit,
    onTogglePlaylist: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
) {
    var createOpen by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 84.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 4.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Save 1 song to playlist",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                )
                SaturnIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close",
                    onClick = onDismiss,
                    tint = Color.White.copy(alpha = 0.85f),
                    size = 40.dp,
                )
            }
            HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.10f))

            if (playlists.isNotEmpty()) {
                Text(
                    text = "Recent",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp),
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(items = playlists.take(6), key = { "recent-pl-${it.id}" }) { playlist ->
                        Column(
                            modifier = Modifier
                                .width(78.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(role = Role.Button) { onTogglePlaylist(playlist.id) },
                        ) {
                            SaturnArtwork(
                                artworkRes = song.artworkRes,
                                artworkUrl = playlist.artworkUrl,
                                contentDescription = playlist.title,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.size(78.dp),
                            )
                            Spacer(Modifier.height(5.dp))
                            Text(
                                text = playlist.title,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${playlist.songIds.size} tracks",
                                fontSize = 10.5.sp,
                                color = Color.White.copy(alpha = 0.55f),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Text(
                text = "All playlists",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 340.dp),
            ) {
                item(key = "save-pl-liked") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button, onClick = onToggleLike)
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Brush.linearGradient(listOf(ambient, accent))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ThumbUp,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Liked music",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )
                            Text(
                                text = if (likedCount == 1) "1 song" else "$likedCount songs",
                                fontSize = 12.5.sp,
                                color = Color.White.copy(alpha = 0.6f),
                            )
                        }
                        if (isLiked) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Saved",
                                tint = accent,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                items(items = playlists, key = { "save-pl-${it.id}" }) { playlist ->
                    val contains = song.id in playlist.songIds
                    val rowBg by animateColorAsState(
                        targetValue = if (contains) accent.copy(alpha = 0.12f) else Color.Transparent,
                        label = "plContainsBg",
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(rowBg)
                            .clickable(role = Role.Button) { onTogglePlaylist(playlist.id) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SaturnArtwork(
                            artworkRes = song.artworkRes,
                            artworkUrl = playlist.artworkUrl,
                            contentDescription = playlist.title,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.size(50.dp),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playlist.title,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (playlist.songIds.size == 1) "1 track" else "${playlist.songIds.size} tracks",
                                fontSize = 12.5.sp,
                                color = Color.White.copy(alpha = 0.6f),
                            )
                        }
                        if (contains) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "In playlist",
                                tint = accent,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }

        // Bottom-right "+ New playlist" pill button matching reference screenshot!
        val newInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 24.dp)
                .height(48.dp)
                .pressScale(newInteraction, 0.93f)
                .clip(CircleShape)
                .background(Color.White)
                .clickable(
                    interactionSource = newInteraction,
                    indication = ripple(),
                    role = Role.Button,
                ) { createOpen = true }
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "New playlist",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.Black,
            )
        }
    }

    if (createOpen) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { createOpen = false },
            containerColor = Color(0xFF1F2026),
            titleContentColor = Color.White,
            title = { Text("New playlist", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("Playlist name", color = Color.White.copy(alpha = 0.45f)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = accent,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                        cursorColor = accent,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = name.trim()
                        if (trimmed.isNotEmpty()) {
                            onCreatePlaylist(trimmed)
                            createOpen = false
                        }
                    },
                ) {
                    Text("Create", color = accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { createOpen = false }) {
                    Text("Cancel", color = Color.White.copy(alpha = 0.7f))
                }
            },
        )
    }
}
