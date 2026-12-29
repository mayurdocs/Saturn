package com.music.saturn.ui.library


import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.saturn.backend.UserPlaylist
import com.music.saturn.backend.UserPlaylistStore
import com.music.saturn.components.SaturnArtwork
import com.music.saturn.components.formatDuration
import com.music.saturn.components.formatTotalDuration
import com.music.saturn.components.pressScale
import com.music.saturn.domain.model.Song
import com.music.saturn.domain.repository.MusicRepository
import kotlinx.coroutines.launch

/**
 * Apple Music-style User Playlist screen with:
 * - Rename, Edit description, Delete playlist, Remove songs, Play & Shuffle
 * - Smart **Recommended Songs** directly inside the playlist with 1-tap `+` add!
 */
@Composable
fun UserPlaylistScreen(
    playlistId: String,
    playlistStore: UserPlaylistStore,
    repository: MusicRepository,
    currentPlayingSong: Song?,
    onBack: () -> Unit,
    onSongClick: (Song, List<Song>) -> Unit,
    onPlaylistDeleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val allPlaylists by playlistStore.playlists.collectAsStateWithLifecycle()
    val playlist: UserPlaylist? = allPlaylists.firstOrNull { it.id == playlistId }
    val scope = rememberCoroutineScope()

    val bg = MaterialTheme.colorScheme.background
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val isDark = bg.luminance() < 0.5f
    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainer else Color(0xFFFFFFFF)
    val secondaryBtnBg = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
    val divider = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var songs by remember(playlistId) { mutableStateOf<List<Song>>(emptyList()) }
    var loadingSongs by remember(playlistId) { mutableStateOf(true) }
    var recommendations by remember(playlistId) { mutableStateOf<List<Song>>(emptyList()) }
    var loadingRecs by remember(playlistId) { mutableStateOf(false) }
    var recRefreshTick by remember { mutableStateOf(0) }

    var menuOpen by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    // Keep playlist songs synchronized with playlistStore.
    LaunchedEffect(playlist?.songIds) {
        val ids = playlist?.songIds.orEmpty()
        if (ids.isEmpty()) {
            songs = emptyList()
            loadingSongs = false
            return@LaunchedEffect
        }
        loadingSongs = songs.isEmpty()
        val resolved = runCatching { repository.songsByIds(ids) }.getOrDefault(emptyList())
        val map = resolved.associateBy { it.id }
        songs = ids.mapNotNull { map[it] }
        loadingSongs = false
    }

    // Smart Apple Music-style related song recommendations inside the playlist!
    LaunchedEffect(playlist?.id, playlist?.title, songs.size, recRefreshTick) {
        val pl = playlist ?: return@LaunchedEffect
        loadingRecs = true
        val existingIds = pl.songIds.toSet()
        val fetched = runCatching {
            val seedSong = songs.lastOrNull() ?: currentPlayingSong
            val fromRadio = if (seedSong?.videoId != null && songs.isNotEmpty()) {
                repository.radioPage(seedSong).songs
            } else {
                emptyList()
            }
            val fromTitle = if (fromRadio.size < 8) {
                val query = pl.title.takeIf { it.isNotBlank() && !it.equals("New Playlist", ignoreCase = true) }
                    ?: seedSong?.artistName
                    ?: "top songs"
                repository.searchByFilter(query, "SONGS").songs
            } else {
                emptyList()
            }
            (fromRadio + fromTitle)
                .filter { !it.videoId.isNullOrBlank() && it.id !in existingIds }
                .distinctBy { it.id }
                .let { list -> if (recRefreshTick > 0) list.shuffled() else list }
                .take(12)
        }.getOrDefault(emptyList())
        recommendations = fetched
        loadingRecs = false
    }

    if (playlist == null) {
        LaunchedEffect(Unit) { onPlaylistDeleted() }
        return
    }

    if (showRenameDialog) {
        var titleDraft by remember(playlist.title) { mutableStateOf(playlist.title) }
        var descDraft by remember(playlist.description) { mutableStateOf(playlist.description) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = cardBg,
            title = { Text("Edit Playlist", fontWeight = FontWeight.SemiBold, color = ink) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = titleDraft,
                        onValueChange = { titleDraft = it },
                        label = { Text("Playlist Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = descDraft,
                        onValueChange = { descDraft = it },
                        label = { Text("Description (Optional)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = titleDraft.isNotBlank(),
                    onClick = {
                        showRenameDialog = false
                        scope.launch { playlistStore.renamePlaylist(playlist.id, titleDraft, descDraft) }
                    },
                ) {
                    Text("Save", fontWeight = FontWeight.SemiBold, color = ink)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancel", color = muted)
                }
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = cardBg,
            title = { Text("Delete Playlist?", fontWeight = FontWeight.SemiBold, color = ink) },
            text = {
                Text(
                    "\"${playlist.title}\" will be permanently removed from your Library.",
                    color = muted,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        scope.launch {
                            playlistStore.deletePlaylist(playlist.id)
                            onPlaylistDeleted()
                        }
                    },
                ) {
                    Text("Delete", color = Color(0xFFFF453A), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = ink)
                }
            },
        )
    }

    val totalSeconds = songs.sumOf { it.durationSeconds }
    val artUrl = songs.firstOrNull()?.artworkUrl ?: playlist.artworkUrl

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .statusBarsPadding(),
    ) {
        // Minimal Apple Music top bar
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
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = ink, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.weight(1f))
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Rounded.MoreVert, "Playlist Options", tint = ink)
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = RoundedCornerShape(14.dp),
                ) {
                    DropdownMenuItem(
                        text = { Text("Edit / Rename", color = ink) },
                        leadingIcon = { Icon(Icons.Rounded.Edit, null, tint = ink, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            menuOpen = false
                            showRenameDialog = true
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Refresh Suggestions", color = ink) },
                        leadingIcon = { Icon(Icons.Rounded.Refresh, null, tint = ink, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            menuOpen = false
                            recRefreshTick++
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete Playlist", color = Color(0xFFFF453A)) },
                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = Color(0xFFFF453A), modifier = Modifier.size(18.dp)) },
                        onClick = {
                            menuOpen = false
                            showDeleteConfirm = true
                        },
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 148.dp + navBottom),
        ) {
            // Centered Apple Music Playlist Hero
            item(key = "upl-header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (!artUrl.isNullOrBlank()) {
                        SaturnArtwork(
                            artworkRes = com.music.saturn.R.drawable.art_cosmos,
                            artworkUrl = artUrl,
                            contentDescription = playlist.title,
                            shape = RoundedCornerShape(16.dp),
                            artworkPx = CARD_ART_PX,
                            modifier = Modifier
                                .size(220.dp)
                                .shadow(20.dp, RoundedCornerShape(16.dp)),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(220.dp)
                                .shadow(18.dp, RoundedCornerShape(16.dp))
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.linearGradient(
                                        if (isDark) listOf(Color(0xFF2C2C32), Color(0xFF141418))
                                        else listOf(Color(0xFFE8E8EE), Color(0xFFD0D0DA))
                                    )
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                contentDescription = null,
                                tint = ink.copy(alpha = 0.55f),
                                modifier = Modifier.size(72.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = playlist.title,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        color = ink,
                        textAlign = TextAlign.Center,
                    )
                    if (playlist.description.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = playlist.description,
                            fontSize = 13.5.sp,
                            color = muted,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            append(if (songs.size == 1) "1 Song" else "${songs.size} Songs")
                            if (totalSeconds > 0) append(" · ${formatTotalDuration(totalSeconds)}")
                        },
                        fontSize = 13.sp,
                        color = muted,
                    )

                    if (songs.isNotEmpty()) {
                        Spacer(Modifier.height(18.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ink)
                                    .clickable(role = Role.Button) {
                                        onSongClick(songs.first(), songs)
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, tint = bg, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Play", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = bg)
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(secondaryBtnBg)
                                    .clickable(role = Role.Button) {
                                        val shuffled = songs.shuffled()
                                        onSongClick(shuffled.first(), shuffled)
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(Icons.Rounded.Shuffle, null, tint = ink, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Shuffle", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ink)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            // Playlist Tracklist
            if (loadingSongs && songs.isEmpty()) {
                item(key = "upl-loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = ink, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                    }
                }
            } else if (songs.isEmpty()) {
                item(key = "upl-empty") {
                    Text(
                        text = "Your playlist is empty. Tap + on any suggestion below to start adding music.",
                        fontSize = 13.5.sp,
                        color = muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 14.dp),
                    )
                }
            } else {
                itemsIndexed(songs, key = { _, s -> "upl-song-${s.id}" }) { idx, song ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { onSongClick(song, songs) }
                            .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SaturnArtwork(
                            artworkRes = song.artworkRes,
                            artworkUrl = song.artworkUrl,
                            contentDescription = song.title,
                            shape = RoundedCornerShape(8.dp),
                            artworkPx = CARD_ART_PX,
                            modifier = Modifier.size(48.dp),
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
                                text = listOfNotNull(
                                    song.artistName.takeIf { it.isNotBlank() },
                                    song.durationSeconds.takeIf { it > 0 }?.let { formatDuration(it) },
                                ).joinToString(" · "),
                                fontSize = 12.5.sp,
                                color = muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { scope.launch { playlistStore.removeSong(playlist.id, song.id) } },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RemoveCircleOutline,
                                contentDescription = "Remove from playlist",
                                tint = muted,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    if (idx < songs.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 80.dp, end = 20.dp),
                            thickness = 0.5.dp,
                            color = divider,
                        )
                    }
                }
            }

            // Smart Apple Music-style Recommended Songs section
            item(key = "upl-rec-hdr") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 28.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Recommended Songs",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp,
                            color = ink,
                        )
                        Text(
                            text = if (songs.isNotEmpty()) {
                                "Based on what's in this playlist"
                            } else {
                                "Suggested tracks to kick off \"${playlist.title}\""
                            },
                            fontSize = 12.5.sp,
                            color = muted,
                        )
                    }
                    IconButton(onClick = { recRefreshTick++ }) {
                        if (loadingRecs) {
                            CircularProgressIndicator(color = muted, strokeWidth = 1.8.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Icon(Icons.Rounded.Refresh, "Refresh recommendations", tint = ink, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            itemsIndexed(recommendations, key = { _, s -> "upl-rec-${s.id}" }) { idx, rec ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { onSongClick(rec, listOf(rec)) }
                        .padding(start = 20.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SaturnArtwork(
                        artworkRes = rec.artworkRes,
                        artworkUrl = rec.artworkUrl,
                        contentDescription = rec.title,
                        shape = RoundedCornerShape(8.dp),
                        artworkPx = CARD_ART_PX,
                        modifier = Modifier.size(48.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = rec.title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = listOfNotNull(
                                rec.artistName.takeIf { it.isNotBlank() },
                                rec.durationSeconds.takeIf { it > 0 }?.let { formatDuration(it) },
                            ).joinToString(" · "),
                            fontSize = 12.5.sp,
                            color = muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    val addInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .pressScale(addInteraction, 0.88f)
                            .clip(CircleShape)
                            .background(secondaryBtnBg)
                            .clickable(
                                interactionSource = addInteraction,
                                indication = ripple(bounded = true),
                                role = Role.Button,
                            ) {
                                scope.launch {
                                    repository.songsByIds(listOf(rec.id))
                                    val added = playlistStore.addSong(playlist.id, rec)
                                    if (added) {
                                        recommendations = recommendations.filterNot { it.id == rec.id }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Add, "Add to playlist", tint = ink, modifier = Modifier.size(20.dp))
                    }
                }
                if (idx < recommendations.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 80.dp, end = 20.dp),
                        thickness = 0.5.dp,
                        color = divider,
                    )
                }
            }
        }
    }
}
