package com.music.saturn.ui.library


import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.saturn.backend.LocalMusicStore
import com.music.saturn.backend.OfflineDownloadStore
import com.music.saturn.components.AlbumCard
import com.music.saturn.components.EmptyState
import com.music.saturn.components.SaturnArtwork
import com.music.saturn.components.SaturnPlayerIcons
import com.music.saturn.components.SaturnCapsule
import com.music.saturn.components.SaturnMotion
import com.music.saturn.components.SongRow
import com.music.saturn.components.StaggeredEntrance
import com.music.saturn.components.pressScale
import com.music.saturn.components.songClickable
import com.music.saturn.domain.model.Artist
import com.music.saturn.domain.model.Playlist
import com.music.saturn.domain.model.Song

/** Apple Music-style Library: large title, clean category rows with chevrons & hairlines, 2-column Recently Added grid. */
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    onFilterChange: (LibraryFilter) -> Unit,
    onSortChange: (LibrarySort) -> Unit,
    onOpenCollection: (type: String, id: String) -> Unit,
    onOpenHistory: () -> Unit = {},
    onOpenReplay: () -> Unit = {},
    onRescanLocal: () -> Unit = {},
    onSyncAccount: () -> Unit = {},
    onRemoveDownload: (String) -> Unit = {},
    onClearDownloads: () -> Unit = {},
    onSetDownloadLimit: (Long) -> Unit = {},
    onCreatePlaylist: (title: String, description: String) -> Unit = { _, _ -> },
    onSongClick: (Song, List<Song>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var sortExpanded by rememberSaveable { mutableStateOf(false) }
    var showCreatePlaylist by rememberSaveable { mutableStateOf(false) }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val unselectedBg = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onRescanLocal()
        }
    }

    if (showCreatePlaylist) {
        var titleDraft by remember { mutableStateOf("") }
        var descDraft by remember { mutableStateOf("") }
        val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainer else Color(0xFFFFFFFF)
        val ink = MaterialTheme.colorScheme.onBackground
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false },
            containerColor = cardBg,
            title = { Text("New Playlist", fontWeight = FontWeight.SemiBold, color = ink) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = titleDraft,
                        onValueChange = { titleDraft = it },
                        label = { Text("Playlist Name") },
                        placeholder = { Text("Late Night Drives") },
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
                        val name = titleDraft.trim()
                        val desc = descDraft.trim()
                        showCreatePlaylist = false
                        onCreatePlaylist(name, desc)
                    },
                ) {
                    Text("Create", fontWeight = FontWeight.SemiBold, color = ink)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylist = false }) {
                    Text("Cancel", color = muted)
                }
            },
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(
                if (com.music.saturn.ui.theme.LocalDynamicThemeActive.current) Color.Transparent
                else MaterialTheme.colorScheme.background
            )
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 164.dp + navBottom),
    ) {
        item(key = "lib-header") {
            StaggeredEntrance(index = 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Library",
                        fontSize = 31.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    val syncInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .pressScale(syncInteraction, 0.90f)
                            .clip(CircleShape)
                            .background(unselectedBg)
                            .clickable(
                                enabled = !state.isSyncingAccount,
                                interactionSource = syncInteraction,
                                indication = ripple(bounded = true),
                                role = Role.Button,
                                onClick = onSyncAccount,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (state.isSyncingAccount) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onBackground,
                                strokeWidth = 1.8.dp,
                                modifier = Modifier.size(15.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = "Sync YouTube Music library",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    val addInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .pressScale(addInteraction, 0.90f)
                            .clip(CircleShape)
                            .background(unselectedBg)
                            .clickable(
                                interactionSource = addInteraction,
                                indication = ripple(bounded = true),
                                role = Role.Button,
                            ) { showCreatePlaylist = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "New Playlist",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Box {
                        val interaction = remember { MutableInteractionSource() }
                        val shortSortLabel = when (state.sort) {
                            LibrarySort.RECENT -> "Recent"
                            LibrarySort.TITLE_ASC -> "A–Z"
                            LibrarySort.TITLE_DESC -> "Z–A"
                        }
                        Row(
                            modifier = Modifier
                                .pressScale(interaction, 0.93f)
                                .clip(CircleShape)
                                .background(unselectedBg)
                                .clickable(
                                    interactionSource = interaction,
                                    indication = ripple(),
                                    role = Role.Button,
                                ) { sortExpanded = true }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = shortSortLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Sort",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = sortExpanded,
                            onDismissRequest = { sortExpanded = false },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            LibrarySort.entries.forEach { sort ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = sort.label,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            fontWeight = if (sort == state.sort) FontWeight.SemiBold else FontWeight.Normal,
                                        )
                                    },
                                    trailingIcon = {
                                        if (sort == state.sort) {
                                            Icon(
                                                imageVector = SaturnPlayerIcons.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onBackground,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    },
                                    onClick = {
                                        sortExpanded = false
                                        onSortChange(sort)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!state.syncMessage.isNullOrBlank()) {
            item(key = "lib-sync-status") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudDone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = state.syncMessage,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Clean Apple Music capsule filter chips when jumping between views.
        item(key = "lib-filters") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 6.dp, bottom = 10.dp),
            ) {
                items(items = LibraryFilter.entries, key = { it.name }) { filter ->
                    val selected = filter == state.filter
                    val interaction = remember { MutableInteractionSource() }
                    val bg by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.onBackground else unselectedBg,
                        animationSpec = spring(stiffness = 460f),
                        label = "libChipBg",
                    )
                    val fg by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground,
                        animationSpec = spring(stiffness = 460f),
                        label = "libChipFg",
                    )
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .pressScale(interaction, 0.93f)
                            .clip(CircleShape)
                            .background(bg)
                            .clickable(
                                interactionSource = interaction,
                                indication = ripple(),
                                role = Role.Tab,
                            ) { onFilterChange(filter) }
                            .padding(horizontal = 15.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = filter.label,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = fg,
                        )
                    }
                }
            }
        }

        val showAll = state.filter == LibraryFilter.ALL

        // Signature Apple Music vertical category rows with monochrome SF icons, chevrons & hairlines.
        if (showAll) {
            item(key = "lib-categories") {
                Column(modifier = Modifier.padding(top = 4.dp)) {
                    AppleLibraryCategoryRow(
                        icon = SaturnPlayerIcons.StarFilled,
                        label = "Favorite Songs",
                        count = state.likedSongs.size,
                        onClick = { onOpenCollection("liked", "liked") },
                    )
                    LibDivider()
                    AppleLibraryCategoryRow(
                        icon = SaturnPlayerIcons.Playlists,
                        label = "Playlists",
                        count = state.playlists.size,
                        onClick = { onFilterChange(LibraryFilter.PLAYLISTS) },
                    )
                    LibDivider()
                    AppleLibraryCategoryRow(
                        icon = SaturnPlayerIcons.ArtistMic,
                        label = "Artists",
                        count = state.artists.size,
                        onClick = { onFilterChange(LibraryFilter.ARTISTS) },
                    )
                    LibDivider()
                    AppleLibraryCategoryRow(
                        icon = SaturnPlayerIcons.AlbumsStack,
                        label = "Albums",
                        count = state.albums.size,
                        onClick = { onFilterChange(LibraryFilter.ALBUMS) },
                    )
                    LibDivider()
                    AppleLibraryCategoryRow(
                        icon = SaturnPlayerIcons.Waveform,
                        label = "Replay",
                        count = 0,
                        onClick = onOpenReplay,
                    )
                    LibDivider()
                    AppleLibraryCategoryRow(
                        icon = SaturnPlayerIcons.Queue,
                        label = "History",
                        count = state.recentlyPlayed.size,
                        onClick = onOpenHistory,
                    )
                    LibDivider()
                    AppleLibraryCategoryRow(
                        icon = Icons.Rounded.DownloadDone,
                        label = "Downloads",
                        count = state.downloadedSongs.size,
                        onClick = { onFilterChange(LibraryFilter.DOWNLOADS) },
                    )
                    LibDivider()
                    AppleLibraryCategoryRow(
                        icon = Icons.Rounded.FolderOpen,
                        label = "Local Songs",
                        count = state.localSongs.size,
                        onClick = { onFilterChange(LibraryFilter.LOCAL) },
                    )
                    LibDivider()
                }
            }

            // Signature Apple Music 2-column "Recently Added" square artwork grid.
            if (state.recentlyPlayed.isNotEmpty()) {
                item(key = "lib-recent-header") {
                    Text(
                        text = "Recently Played",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 10.dp),
                    )
                }
                itemsIndexed(
                    items = state.recentlyPlayed.take(12).chunked(2),
                    key = { index, pair -> "lib-rec-row-$index-${pair.first().id}" },
                ) { _, pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        pair.forEach { song ->
                            val interaction = remember { MutableInteractionSource() }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .pressScale(interaction, 0.96f)
                                    .songClickable(
                                        song = song,
                                        interactionSource = interaction,
                                        boundedRipple = false,
                                    ) { onSongClick(song, state.recentlyPlayed) },
                            ) {
                                SaturnArtwork(
                                    artworkRes = song.artworkRes,
                                    artworkUrl = song.artworkUrl,
                                    contentDescription = song.title,
                                    shape = RoundedCornerShape(12.dp),
                                    artworkPx = CARD_ART_PX,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .border(
                                            0.5.dp,
                                            MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f),
                                            RoundedCornerShape(12.dp),
                                        ),
                                )
                                Spacer(Modifier.height(7.dp))
                                Text(
                                    text = song.title,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = song.artistName,
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        if (state.filter == LibraryFilter.PLAYLISTS) {
            if (state.playlists.isEmpty()) {
                item(key = "lib-playlists-empty") {
                    EmptyState(
                        icon = Icons.AutoMirrored.Rounded.QueueMusic,
                        title = "No Playlists Yet",
                        message = "Playlists you open or save will appear here.",
                    )
                }
            } else {
                itemsIndexed(
                    items = state.playlists,
                    key = { _, p -> "lib-pl-${p.id}" },
                ) { idx, playlist ->
                    LibraryPlaylistRow(
                        playlist = playlist,
                        onClick = { onOpenCollection("playlist", playlist.id) },
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(220),
                            placementSpec = SaturnMotion.ExpressiveIntOffset,
                        ),
                    )
                    if (idx < state.playlists.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 88.dp, end = 20.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                        )
                    }
                }
            }
        }

        if (state.filter == LibraryFilter.ALBUMS) {
            if (state.albums.isEmpty()) {
                item(key = "lib-albums-empty") {
                    EmptyState(
                        icon = Icons.Rounded.Album,
                        title = "No Albums Yet",
                        message = "Albums you open or save will appear here.",
                    )
                }
            } else {
                itemsIndexed(
                    items = state.albums.chunked(2),
                    key = { index, _ -> "lib-alb-row-$index" },
                ) { _, rowAlbums ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        rowAlbums.forEach { album ->
                            AlbumCard(
                                album = album,
                                onClick = { onOpenCollection("album", album.id) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (rowAlbums.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        if (state.filter == LibraryFilter.ARTISTS) {
            if (state.artists.isEmpty()) {
                item(key = "lib-artists-empty") {
                    EmptyState(
                        icon = Icons.Rounded.Person,
                        title = "No Artists Yet",
                        message = "Artists you subscribe to or explore will appear here.",
                    )
                }
            } else {
                itemsIndexed(
                    items = state.artists,
                    key = { _, a -> "lib-art-${a.id}" },
                ) { idx, artist ->
                    LibraryArtistRow(
                        artist = artist,
                        onClick = { onOpenCollection("artist", artist.id) },
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(220),
                            placementSpec = SaturnMotion.ExpressiveIntOffset,
                        ),
                    )
                    if (idx < state.artists.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 88.dp, end = 20.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                        )
                    }
                }
            }
        }

        if (state.filter == LibraryFilter.DOWNLOADS) {
            item(key = "lib-downloads-storage") {
                val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainer else Color.White
                val cardBorder = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f)
                val usedFraction = if (state.downloadMaxBytes > 0L) {
                    (state.downloadedBytes.toFloat() / state.downloadMaxBytes.toFloat()).coerceIn(0f, 1f)
                } else 0f
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(cardBg)
                        .border(0.6.dp, cardBorder, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Offline Storage",
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "${OfflineDownloadStore.formatBytes(state.downloadedBytes)} of ${OfflineDownloadStore.formatBytes(state.downloadMaxBytes)} used",
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (state.downloadedSongs.isNotEmpty()) {
                            TextButton(onClick = onClearDownloads) {
                                Text(
                                    text = "Clear All",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                        }
                    }
                    LinearProgressIndicator(
                        progress = { usedFraction },
                        color = MaterialTheme.colorScheme.onBackground,
                        trackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(OfflineDownloadStore.STORAGE_PRESETS) { (label, bytes) ->
                            val selected = bytes == state.downloadMaxBytes
                            Box(
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) MaterialTheme.colorScheme.onBackground else unselectedBg)
                                    .clickable(role = Role.RadioButton) { onSetDownloadLimit(bytes) }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground,
                                )
                            }
                        }
                    }
                }
            }

            if (state.downloadedSongs.isEmpty()) {
                item(key = "lib-downloads-empty") {
                    EmptyState(
                        icon = Icons.Rounded.DownloadDone,
                        title = "No Offline Songs Yet",
                        message = "Long-press any song and tap Download for Offline to listen without internet.",
                    )
                }
            } else {
                item(key = "lib-downloads-actions") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SaturnCapsule(
                            text = "Play",
                            leadingIcon = Icons.Rounded.PlayArrow,
                            selected = true,
                            onClick = {
                                state.downloadedSongs.firstOrNull()?.let { first ->
                                    onSongClick(first, state.downloadedSongs)
                                }
                            },
                            height = 38.dp,
                            modifier = Modifier.weight(1f),
                        )
                        SaturnCapsule(
                            text = "Shuffle",
                            leadingIcon = Icons.Rounded.Shuffle,
                            onClick = {
                                val shuffled = state.downloadedSongs.shuffled()
                                shuffled.firstOrNull()?.let { first ->
                                    onSongClick(first, shuffled)
                                }
                            },
                            height = 38.dp,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                itemsIndexed(
                    items = state.downloadedSongs,
                    key = { _, s -> "lib-dl-${s.id}" },
                ) { idx, song ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = tween(180),
                                placementSpec = SaturnMotion.ExpressiveIntOffset,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SongRow(
                            song = song,
                            subtitle = "${song.artistName} · Offline",
                            onClick = { onSongClick(song, state.downloadedSongs) },
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button) { onRemoveDownload(song.id) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove download",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    if (idx < state.downloadedSongs.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 84.dp, end = 20.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        )
                    }
                }
            }
        }

        if (state.filter == LibraryFilter.LOCAL) {
            when {
                !state.hasLocalPermission -> {
                    item(key = "lib-local-permission") {
                        val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainer else Color.White
                        val cardBorder = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 18.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(cardBg)
                                .border(0.6.dp, cardBorder, RoundedCornerShape(20.dp))
                                .padding(horizontal = 22.dp, vertical = 26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(unselectedBg),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LibraryMusic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "Play Local Songs",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Allow audio access so Saturn can automatically scan and play MP3, M4A, FLAC, and other songs stored on your phone.",
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                            Spacer(Modifier.height(18.dp))
                            SaturnCapsule(
                                text = "Allow Access",
                                selected = true,
                                onClick = {
                                    permissionLauncher.launch(LocalMusicStore.requiredPermission())
                                },
                                height = 40.dp,
                            )
                        }
                    }
                }
                state.isScanningLocal && state.localSongs.isEmpty() -> {
                    item(key = "lib-local-scanning") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onBackground,
                                strokeWidth = 2.2.dp,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "Scanning device audio…",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                state.localSongs.isEmpty() -> {
                    item(key = "lib-local-empty") {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            EmptyState(
                                icon = Icons.Rounded.FolderOpen,
                                title = "No Local Songs Found",
                                message = "Audio files downloaded to your device will show up here automatically.",
                            )
                            SaturnCapsule(
                                text = "Rescan",
                                leadingIcon = Icons.Rounded.Refresh,
                                onClick = onRescanLocal,
                                height = 38.dp,
                            )
                        }
                    }
                }
                else -> {
                    item(key = "lib-local-actions") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SaturnCapsule(
                                text = "Play",
                                leadingIcon = Icons.Rounded.PlayArrow,
                                selected = true,
                                onClick = {
                                    state.localSongs.firstOrNull()?.let { first ->
                                        onSongClick(first, state.localSongs)
                                    }
                                },
                                height = 38.dp,
                                modifier = Modifier.weight(1f),
                            )
                            SaturnCapsule(
                                text = "Shuffle",
                                leadingIcon = Icons.Rounded.Shuffle,
                                onClick = {
                                    val shuffled = state.localSongs.shuffled()
                                    shuffled.firstOrNull()?.let { first ->
                                        onSongClick(first, shuffled)
                                    }
                                },
                                height = 38.dp,
                                modifier = Modifier.weight(1f),
                            )
                            val refreshInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .pressScale(refreshInteraction, 0.90f)
                                    .clip(CircleShape)
                                    .background(unselectedBg)
                                    .clickable(
                                        enabled = !state.isScanningLocal,
                                        interactionSource = refreshInteraction,
                                        indication = ripple(bounded = true),
                                        role = Role.Button,
                                        onClick = onRescanLocal,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (state.isScanningLocal) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.onBackground,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Rescan local songs",
                                        tint = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${state.localSongs.size} local ${if (state.localSongs.size == 1) "song" else "songs"} on this device",
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 22.dp, end = 22.dp, bottom = 6.dp),
                        )
                    }
                    itemsIndexed(
                        items = state.localSongs,
                        key = { _, s -> "lib-local-${s.id}" },
                    ) { idx, song ->
                        SongRow(
                            song = song,
                            subtitle = listOfNotNull(
                                song.artistName.takeIf { it.isNotBlank() },
                                song.albumTitle.takeIf { it.isNotBlank() && it != "Local Audio" },
                            ).joinToString(" · "),
                            onClick = { onSongClick(song, state.localSongs) },
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(180),
                                placementSpec = SaturnMotion.ExpressiveIntOffset,
                            ),
                        )
                        if (idx < state.localSongs.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 84.dp, end = 20.dp),
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppleLibraryCategoryRow(
    icon: ImageVector,
    label: String,
    count: Int,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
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
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(23.dp),
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = label,
            fontSize = 18.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = (-0.2).sp,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        if (count > 0) {
            AnimatedContent(
                targetState = count,
                transitionSpec = {
                    (scaleIn(SaturnMotion.ExpressiveFloat, 0.8f) + fadeIn()) togetherWith
                        (scaleOut(SaturnMotion.SnappyFloat, 0.8f) + fadeOut())
                },
                label = "libCatCount",
            ) { c ->
                Text(
                    text = c.toString(),
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
        }
        Icon(
            imageVector = SaturnPlayerIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun LibDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 59.dp, end = 20.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
    )
}

@Composable
private fun LibraryPlaylistRow(
    playlist: Playlist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction, 0.98f)
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 20.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SaturnArtwork(
            artworkRes = playlist.artworkRes,
            artworkUrl = playlist.artworkUrl,
            contentDescription = playlist.title,
            shape = RoundedCornerShape(10.dp),
            artworkPx = CARD_ART_PX,
            modifier = Modifier
                .size(56.dp)
                .border(
                    0.5.dp,
                    MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f),
                    RoundedCornerShape(10.dp),
                ),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.title,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = playlist.curator.ifBlank { playlist.description.ifBlank { "Playlist" } },
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = SaturnPlayerIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun LibraryArtistRow(
    artist: Artist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction, 0.98f)
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 20.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SaturnArtwork(
            artworkRes = artist.artworkRes,
            artworkUrl = artist.artworkUrl,
            contentDescription = artist.name,
            shape = CircleShape,
            artworkPx = CARD_ART_PX,
            modifier = Modifier.size(56.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.name,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = artist.genre.ifBlank { "Artist" },
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = SaturnPlayerIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(16.dp),
        )
    }
}
