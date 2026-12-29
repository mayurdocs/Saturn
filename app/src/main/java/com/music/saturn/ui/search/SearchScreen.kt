package com.music.saturn.ui.search


import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.data.model.HEADER_ART_PX
import com.music.saturn.components.AlbumCard
import com.music.saturn.components.ArtistCircle
import com.music.saturn.components.EmptyState
import com.music.saturn.components.LikeButton
import com.music.saturn.components.SaturnArtwork
import com.music.saturn.components.SaturnBitChordIcons
import com.music.saturn.components.SaturnCapsule
import com.music.saturn.components.SaturnMotion
import com.music.saturn.components.SongListShimmer
import com.music.saturn.components.SongRow
import com.music.saturn.components.StaggeredEntrance
import com.music.saturn.components.formatDuration
import com.music.saturn.components.pressScale
import com.music.saturn.components.songClickable
import com.music.saturn.domain.model.Artist
import com.music.saturn.domain.model.Playlist
import com.music.saturn.domain.model.SearchCategory
import com.music.saturn.domain.model.Song
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter

@Composable
fun SearchScreen(
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onFilterChange: (SearchFilter) -> Unit,
    onSubmit: () -> Unit,
    onSuggestionClick: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
    onCategoryClick: (String) -> Unit,
    onOpenCategory: (title: String, query: String, colorIndex: Int) -> Unit = { _, q, _ -> onCategoryClick(q) },
    onSongClick: (Song, List<Song>) -> Unit,
    onVideoClick: (Song) -> Unit = { onSongClick(it, listOf(it)) },
    onToggleLike: (String) -> Unit,
    onLoadMore: () -> Unit,
    onOpenCollection: (type: String, id: String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val queryBlank = state.query.isBlank()
    val listState = rememberLazyListState()
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var isSearchActive by rememberSaveable { mutableStateOf(state.query.isNotBlank()) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(state.query) {
        if (state.query.isNotBlank() && !isSearchActive) isSearchActive = true
    }

    LaunchedEffect(isSearchActive) {
        if (isSearchActive && state.query.isBlank()) {
            kotlinx.coroutines.delay(90)
            runCatching { focusRequester.requestFocus() }
            keyboard?.show()
        }
    }

    fun dismissKeyboard() {
        keyboard?.hide()
        focusManager.clearFocus()
    }

    fun closeSearchScreen() {
        onQueryChange("")
        dismissKeyboard()
        isSearchActive = false
    }

    fun chooseSuggestion(value: String) {
        isSearchActive = true
        onSuggestionClick(value)
        dismissKeyboard()
    }

    BackHandler(enabled = isSearchActive) {
        closeSearchScreen()
    }

    LaunchedEffect(listState, queryBlank, state.filter, state.hasMoreSongs, state.isLoadingMore, state.isLoading) {
        if (queryBlank || state.filter != SearchFilter.SONGS || !state.hasMoreSongs || state.isLoadingMore || state.isLoading) {
            return@LaunchedEffect
        }
        snapshotFlow {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 5
        }
            .distinctUntilChanged()
            .filter { it }
            .collect { onLoadMore() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                if (com.music.saturn.ui.theme.LocalDynamicThemeActive.current) Color.Transparent
                else MaterialTheme.colorScheme.background
            )
            .statusBarsPadding(),
    ) {
        if (!isSearchActive) {
            // === APPLE MUSIC IDLE SEARCH SCREEN: Title + Search trigger + Gradient Browse Categories ONLY ===
            Text(
                text = "Search",
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.7).sp,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 10.dp),
            )

            // Tap-to-open search bar trigger (opens the dedicated Search screen with Recent Searches!)
            val barBg = if (isDark) MaterialTheme.colorScheme.surfaceContainer else Color(0xFFEEEEF3)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(barBg)
                    .clickable(role = Role.Button) { isSearchActive = true }
                    .padding(horizontal = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = SaturnBitChordIcons.SearchOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = "Artists, Songs, Lyrics, and More",
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 20.dp,
                    bottom = 148.dp + navBottom,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "sr-browse-heading") {
                    Text(
                        text = "Browse Categories",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }
                items(
                    items = state.categories.chunked(2).mapIndexed { i, row -> i to row },
                    key = { (i, _) -> "cat-row-$i" },
                ) { (rowIdx, rowCats) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        rowCats.forEachIndexed { colIdx, cat ->
                            val idx = rowIdx * 2 + colIdx
                            AppleBrowseCategoryCard(
                                category = cat,
                                gradient = appleCategoryGradient(idx),
                                decorativeIcon = appleCategoryIcon(idx),
                                onClick = { onOpenCategory(cat.title, cat.query, idx) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (rowCats.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        } else {
            // === DEDICATED ACTIVE SEARCH SCREEN: Search input + Cancel; Recent Searches when blank, Results when typing ===
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 14.dp, top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppleSearchBar(
                    query = state.query,
                    isDark = isDark,
                    onQueryChange = onQueryChange,
                    onClear = { onQueryChange("") },
                    onSubmit = {
                        onSubmit()
                        dismissKeyboard()
                    },
                    focusRequester = focusRequester,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Cancel",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { closeSearchScreen() }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 148.dp + navBottom),
            ) {
                if (queryBlank) {
                    if (state.recentSearches.isNotEmpty()) {
                        item(key = "sr-recent-header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 20.dp, end = 16.dp, top = 6.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Recently Searched",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.3).sp,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "Clear",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable(role = Role.Button, onClick = onClearRecent)
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                        items(
                            items = state.recentSearches.take(10),
                            key = { "sr-rec-q-$it" },
                        ) { recent ->
                            SearchHistoryRow(
                                text = recent,
                                onSelect = { chooseSuggestion(recent) },
                                onRemove = { onRemoveRecent(recent) },
                                modifier = Modifier.animateItem(placementSpec = SaturnMotion.ExpressiveIntOffset),
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 56.dp, end = 20.dp),
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                            )
                        }
                    } else {
                        item(key = "sr-recent-empty") {
                            EmptyState(
                                icon = Icons.Rounded.Search,
                                title = "Search Saturn",
                                message = "Find songs, albums, playlists, artists, and videos.",
                                modifier = Modifier.padding(top = 64.dp),
                            )
                        }
                    }
                } else {
                // Clean Apple Music capsule filter row: Songs · Albums · Playlists · Artists · Videos
                item(key = "sr-filters") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(SearchFilter.entries, key = { "sf-${it.name}" }) { chip ->
                            AppleSearchFilterPill(
                                label = chip.label,
                                selected = state.filter == chip,
                                isDark = isDark,
                                onClick = {
                                    dismissKeyboard()
                                    onFilterChange(chip)
                                },
                            )
                        }
                    }
                }

                // Live autocomplete suggestions (Songs tab).
                item(key = "sr-live-sug") {
                    AnimatedVisibility(
                        visible = state.filter == SearchFilter.SONGS && state.suggestions.isNotEmpty(),
                        enter = fadeIn(tween(150)) + expandVertically(SaturnMotion.ExpressiveIntSize),
                        exit = fadeOut(tween(120)) + shrinkVertically(),
                    ) {
                        Column(modifier = Modifier.padding(top = 4.dp)) {
                            state.suggestions.take(4).forEach { suggestion ->
                                SearchSuggestionRow(
                                    text = suggestion,
                                    onSelect = { chooseSuggestion(suggestion) },
                                    onFill = { onQueryChange(suggestion) },
                                )
                            }
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                }

                val hasActiveItems = state.results.hasItemsFor(state.filter)
                if (state.isLoading && hasActiveItems) {
                    item(key = "sr-refresh") {
                        LinearProgressIndicator(
                            color = MaterialTheme.colorScheme.onBackground,
                            trackColor = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp),
                        )
                    }
                }

                if (state.isLoading && !hasActiveItems) {
                    item(key = "sr-shimmer") {
                        Column(modifier = Modifier.padding(top = 12.dp)) {
                            Text(
                                text = state.filter.label,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                            )
                            SongListShimmer(count = 8)
                        }
                    }
                } else if (state.error != null && !hasActiveItems) {
                    item(key = "sr-error") {
                        StaggeredEntrance(index = 0) {
                            Column(
                                modifier = Modifier.padding(top = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                EmptyState(
                                    icon = Icons.Rounded.Search,
                                    title = "Search failed",
                                    message = state.error,
                                )
                                SaturnCapsule(text = "Try again", onClick = onRetry)
                            }
                        }
                    }
                } else if (!hasActiveItems) {
                    item(key = "sr-empty") {
                        StaggeredEntrance(index = 0) {
                            val icon = when (state.filter) {
                                SearchFilter.SONGS -> Icons.Rounded.Search
                                SearchFilter.ALBUMS -> Icons.Rounded.Album
                                SearchFilter.PLAYLISTS -> Icons.AutoMirrored.Rounded.QueueMusic
                                SearchFilter.ARTISTS -> Icons.Rounded.Person
                                SearchFilter.VIDEOS -> Icons.Rounded.VideoLibrary
                            }
                            EmptyState(
                                icon = icon,
                                title = "No Results for “${state.query.trim()}”",
                                message = "Try another keyword or switch filters above.",
                                modifier = Modifier.padding(top = 28.dp),
                            )
                        }
                    }
                } else when (state.filter) {
                    SearchFilter.SONGS -> {
                        val songs = state.results.songs
                        item(key = "sr-songs-header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Songs",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.3).sp,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Spacer(Modifier.width(8.dp))
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Verified,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.size(11.dp),
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = "OFFICIAL",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.4.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                AnimatedContent(
                                    targetState = songs.size,
                                    transitionSpec = {
                                        (scaleIn(SaturnMotion.ExpressiveFloat, 0.8f) + fadeIn()) togetherWith
                                            (scaleOut(SaturnMotion.SnappyFloat, 0.8f) + fadeOut())
                                    },
                                    label = "searchCount",
                                ) { count ->
                                    Text(
                                        text = "$count songs",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        items(
                            items = songs,
                            key = { song -> "sr-song-${song.id}" },
                        ) { song ->
                            SongRow(
                                song = song,
                                onClick = {
                                    onSubmit()
                                    onSongClick(song, songs)
                                },
                                subtitle = if (song.albumTitle.isNotBlank() &&
                                    !song.albumTitle.equals("YouTube Music", true) &&
                                    !song.albumTitle.equals("Saturn", true)
                                ) {
                                    "${song.artistName} · ${song.albumTitle}"
                                } else {
                                    song.artistName
                                },
                                trailing = {
                                    LikeButton(
                                        liked = song.id in state.likedSongIds,
                                        onToggle = { onToggleLike(song.id) },
                                        size = 38.dp,
                                        iconSize = 20.dp,
                                    )
                                },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = tween(220),
                                    placementSpec = SaturnMotion.ExpressiveIntOffset,
                                ),
                            )
                        }

                        item(key = "sr-footer") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateContentSize(SaturnMotion.ExpressiveIntSize)
                                    .padding(vertical = 20.dp, horizontal = 20.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                when {
                                    state.isLoadingMore -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            CircularProgressIndicator(
                                                color = MaterialTheme.colorScheme.onBackground,
                                                trackColor = MaterialTheme.colorScheme.outlineVariant,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = "Loading more songs…",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    state.loadMoreError != null -> {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = state.loadMoreError,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            SaturnCapsule(text = "Retry", onClick = onLoadMore, height = 34.dp)
                                        }
                                    }
                                    state.hasMoreSongs -> {
                                        SaturnCapsule(text = "Load more songs", onClick = onLoadMore, height = 36.dp)
                                    }
                                    else -> {
                                        Text(
                                            text = "All official songs loaded",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    SearchFilter.ALBUMS -> {
                        val rows = state.results.albums.chunked(2)
                        item(key = "sr-albums-header") {
                            Text(
                                text = "Albums",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.3).sp,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 10.dp),
                            )
                        }
                        items(
                            items = rows,
                            key = { pair -> "sr-alb-row-${pair.first().id}" },
                        ) { pair ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                pair.forEach { album ->
                                    AlbumCard(
                                        album = album,
                                        onClick = {
                                            onSubmit()
                                            onOpenCollection("album", album.id)
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }

                    SearchFilter.PLAYLISTS -> {
                        item(key = "sr-playlists-header") {
                            Text(
                                text = "Playlists",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.3).sp,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp),
                            )
                        }
                        items(
                            items = state.results.playlists,
                            key = { pl -> "sr-pl-${pl.id}" },
                        ) { pl ->
                            PlaylistResultRow(
                                playlist = pl,
                                onClick = {
                                    onSubmit()
                                    onOpenCollection("playlist", pl.id)
                                },
                                modifier = Modifier.animateItem(placementSpec = SaturnMotion.ExpressiveIntOffset),
                            )
                        }
                    }

                    SearchFilter.ARTISTS -> {
                        item(key = "sr-artists-header") {
                            Text(
                                text = "Artists",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.3).sp,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp),
                            )
                        }
                        items(
                            items = state.results.artists,
                            key = { art -> "sr-art-${art.id}" },
                        ) { artist ->
                            ArtistResultRow(
                                artist = artist,
                                onClick = {
                                    onSubmit()
                                    onOpenCollection("artist", artist.id)
                                },
                                modifier = Modifier.animateItem(placementSpec = SaturnMotion.ExpressiveIntOffset),
                            )
                        }
                    }

                    SearchFilter.VIDEOS -> {
                        val videos = state.results.videos
                        item(key = "sr-videos-header") {
                            Text(
                                text = "Videos",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.3).sp,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 8.dp),
                            )
                        }
                        items(
                            items = videos,
                            key = { v -> "sr-vid-${v.id}" },
                        ) { video ->
                            VideoResultCard(
                                video = video,
                                onClick = {
                                    onSubmit()
                                    onVideoClick(video)
                                },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = tween(220),
                                    placementSpec = SaturnMotion.ExpressiveIntOffset,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}
}

@Composable
private fun AppleSearchBar(
    query: String,
    isDark: Boolean,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onSubmit: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val barBg = if (isDark) MaterialTheme.colorScheme.surfaceContainer else Color(0xFFEEEEF3)
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(barBg)
            .padding(start = 13.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = SaturnBitChordIcons.SearchOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(9.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Normal,
                fontSize = 15.5.sp,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.onBackground),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .padding(vertical = 8.dp),
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Artists, Songs, Lyrics, and More",
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
            },
        )
        AnimatedVisibility(
            visible = query.isNotEmpty(),
            enter = scaleIn(SaturnMotion.ExpressiveFloat, 0.5f) + fadeIn(),
            exit = scaleOut(SaturnMotion.SnappyFloat, 0.5f) + fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f))
                    .clickable(role = Role.Button, onClick = onClear),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
        if (query.isEmpty()) Spacer(Modifier.width(8.dp))
    }
}

@Composable
private fun AppleBrowseCategoryCard(
    category: SearchCategory,
    gradient: List<Color>,
    decorativeIcon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = modifier
            .height(108.dp)
            .pressScale(interaction, 0.95f)
            .clip(shape)
            .background(Brush.linearGradient(gradient))
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        // Soft multi-layered radial light orb for Apple Music editorial depth!
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.16f),
                    radius = size.maxDimension * 0.65f,
                ),
                center = Offset(size.width * 0.88f, size.height * 0.16f),
                radius = size.maxDimension * 0.65f,
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.10f),
                center = Offset(size.width * 0.94f, size.height * 0.92f),
                radius = size.height * 0.56f,
            )
        }
        // Subtle tilted decorative music glyph badge in the right corner (like Apple Music browse tiles).
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 10.dp, end = 10.dp)
                .size(48.dp)
                .graphicsLayer {
                    rotationZ = 14f
                }
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = decorativeIcon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.88f),
                modifier = Modifier.size(26.dp),
            )
        }
        Text(
            text = category.title,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 13.dp, end = 12.dp, bottom = 12.dp),
        )
    }
}

private fun appleCategoryIcon(index: Int): ImageVector = when (index % 8) {
    0 -> Icons.Rounded.MusicNote
    1 -> Icons.Rounded.Bolt
    2 -> Icons.Rounded.NightlightRound
    3 -> Icons.Rounded.Headphones
    4 -> Icons.Rounded.AutoAwesome
    5 -> Icons.Rounded.GraphicEq
    6 -> Icons.Rounded.VideoLibrary
    else -> Icons.Rounded.Album
}

internal fun appleCategoryGradient(index: Int): List<Color> = when (index % 8) {
    0 -> listOf(Color(0xFFFF416C), Color(0xFFFF4B2B))
    1 -> listOf(Color(0xFF667EEA), Color(0xFF764BA2))
    2 -> listOf(Color(0xFF00B4DB), Color(0xFF0083B0))
    3 -> listOf(Color(0xFF11998E), Color(0xFF38EF7D))
    4 -> listOf(Color(0xFFF7971E), Color(0xFFFF5F6D))
    5 -> listOf(Color(0xFFB721FF), Color(0xFF21D4FD))
    6 -> listOf(Color(0xFFFA709A), Color(0xFFFEE140))
    else -> listOf(Color(0xFF434343), Color(0xFF1F1F24))
}

@Composable
private fun AppleSearchFilterPill(
    label: String,
    selected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val unselectedBg = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onBackground else unselectedBg,
        animationSpec = tween(180),
        label = "srFilterBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground,
        animationSpec = tween(180),
        label = "srFilterFg",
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
                onClick = onClick,
            )
            .padding(horizontal = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
private fun SearchHistoryRow(
    text: String,
    onSelect: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClick = onSelect,
            )
            .padding(start = 20.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.History,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove $text",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@Composable
private fun SearchSuggestionRow(
    text: String,
    onSelect: () -> Unit,
    onFill: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(role = Role.Button, onClick = onSelect)
            .padding(start = 20.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = SaturnBitChordIcons.SearchOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = text,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onFill),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.NorthWest,
                contentDescription = "Fill query",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@Composable
private fun PlaylistResultRow(
    playlist: Playlist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction, 0.975f)
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SaturnArtwork(
            artworkRes = playlist.artworkRes,
            artworkUrl = playlist.artworkUrl,
            contentDescription = playlist.title,
            shape = RoundedCornerShape(10.dp),
            artworkPx = HEADER_ART_PX,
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
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            val meta = listOfNotNull(
                playlist.curator.takeIf { it.isNotBlank() },
                playlist.trackCount.takeIf { it > 0 }?.let { "$it tracks" },
            ).joinToString(" · ").ifBlank { playlist.description.ifBlank { "Playlist" } }
            Text(
                text = meta,
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = SaturnBitChordIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun ArtistResultRow(
    artist: Artist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction, 0.975f)
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SaturnArtwork(
            artworkRes = artist.artworkRes,
            artworkUrl = artist.artworkUrl,
            contentDescription = artist.name,
            shape = CircleShape,
            artworkPx = HEADER_ART_PX,
            modifier = Modifier.size(56.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.name,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = artist.genre.ifBlank { artist.tagline.ifBlank { "Artist" } },
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = SaturnBitChordIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun VideoResultCard(
    video: Song,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction, 0.975f)
            .songClickable(
                song = video,
                interactionSource = interaction,
            ) { onClick() }
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp)),
        ) {
            SaturnArtwork(
                artworkRes = video.artworkRes,
                artworkUrl = video.artworkUrl,
                contentDescription = video.title,
                shape = RoundedCornerShape(12.dp),
                contentScale = ContentScale.Crop,
                artworkPx = HEADER_ART_PX,
                largeFallback = true,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.54f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play video",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp),
                )
            }
            if (video.durationSeconds > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(9.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = formatDuration(video.durationSeconds),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = video.title,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "${video.artistName} · Music Video",
            fontSize = 12.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
