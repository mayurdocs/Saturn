package com.music.saturn.ui.player

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Comment
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbUpOffAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.data.compactCount
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.saturn.R
import com.music.saturn.components.EmptyState
import com.music.saturn.components.SaturnArtwork
import com.music.saturn.components.SaturnCapsule
import com.music.saturn.components.pressScale
import com.music.saturn.domain.model.Song
import com.music.saturn.domain.model.SongComment
import com.music.saturn.player.CommentsUiState
import com.music.saturn.player.PlayerState
import com.music.saturn.player.SongInfoUiState
import com.music.saturn.settings.AudioQuality
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun CommentsSheetContent(
    song: Song,
    commentsState: CommentsUiState,
    accent: Color,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 260.dp, max = 560.dp)
            .padding(bottom = 24.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Comments",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            if (commentsState.comments.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${commentsState.comments.size}",
                    fontSize = 14.sp,
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Text(
            text = "${song.title} · ${song.artistName}",
            fontSize = 12.5.sp,
            color = Color.White.copy(alpha = 0.58f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.10f), thickness = 0.5.dp)

        when {
            commentsState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        color = accent,
                        trackColor = Color.White.copy(alpha = 0.16f),
                        strokeWidth = 2.5.dp,
                    )
                }
            }
            commentsState.comments.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    EmptyState(
                        icon = Icons.AutoMirrored.Rounded.Comment,
                        title = "No comments found",
                        message = "Comments may be turned off for this official release.",
                    )
                    SaturnCapsule(text = "Retry", onClick = onRetry, height = 36.dp)
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(
                        items = commentsState.comments,
                        key = { "cmt-${it.id}" },
                    ) { comment ->
                        CommentRow(comment = comment, accent = accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentRow(
    comment: SongComment,
    accent: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        SaturnArtwork(
            artworkRes = R.drawable.art_cosmos,
            artworkUrl = comment.avatarUrl,
            contentDescription = comment.author,
            shape = CircleShape,
            artworkPx = 120,
            showFallbackIcon = false,
            modifier = Modifier.size(34.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = comment.author,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (comment.timeAgo.isNotBlank()) {
                    Text(
                        text = " · ${comment.timeAgo}",
                        fontSize = 11.5.sp,
                        color = Color.White.copy(alpha = 0.45f),
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = comment.text,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
                color = Color.White.copy(alpha = 0.92f),
            )
            if (comment.likes.isNotBlank() && comment.likes != "0") {
                Spacer(Modifier.height(5.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ThumbUpOffAlt,
                        contentDescription = null,
                        tint = accent.copy(alpha = 0.85f),
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = compactCount(comment.likes),
                        fontSize = 11.5.sp,
                        color = Color.White.copy(alpha = 0.6f),
                    )
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
fun SongInfoSheetContent(
    song: Song,
    infoState: SongInfoUiState,
    state: PlayerState,
    quality: AudioQuality,
    accent: Color,
    canViewArtist: Boolean = false,
    canViewAlbum: Boolean = false,
    onShare: () -> Unit = {},
    onViewArtist: () -> Unit = {},
    onViewAlbum: () -> Unit = {},
    onOpenBluetooth: () -> Unit = {},
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardBg = if (isDark) Color(0xFF1C1C1E) else Color(0xFFFFFFFF)
    val ink = if (isDark) Color(0xFFFFFFFF) else Color(0xFF000000)
    val muted = if (isDark) Color(0xFF8E8E93) else Color(0xFF6C6C70)
    val hairline = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f)
    val actionTileBg = if (isDark) Color(0xFF1C1C1E) else Color(0xFFFFFFFF)

    val info = infoState.info
    val fmt = state.format
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1_800L)
            copied = false
        }
    }

    // ---- Real Song Metadata (hide anything genuinely unavailable) ----
    val artistsDisplay = remember(song.artists, song.artistName) {
        if (song.artists.size > 1) {
            song.artists.joinToString(", ") { it.name }
        } else {
            song.artistName.takeIf { it.isNotBlank() }
        }
    }
    val album = info?.album?.takeIf { it.isNotBlank() } ?: song.albumTitle.takeIf { it.isNotBlank() }
    val releaseDate = info?.releaseDate?.takeIf { it.isNotBlank() }
        ?: info?.releaseYear?.takeIf { it.isNotBlank() }
        ?: song.year.takeIf { it > 0 }?.toString()
    val genre = info?.genre?.takeIf { it.isNotBlank() } ?: song.genre.takeIf { it.isNotBlank() }
    val durationText = (state.durationSeconds.takeIf { it > 0 } ?: song.durationSeconds)
        .takeIf { it > 0 }
        ?.let { sec -> "%d:%02d".format(Locale.US, sec / 60, sec % 60) }
    val trackNoText = song.trackNumber.takeIf { it > 0 }?.toString()
    val albumArtist = info?.albumArtist?.takeIf { it.isNotBlank() }
    val label = info?.label?.takeIf { it.isNotBlank() }
    val copyright = info?.copyright?.takeIf { it.isNotBlank() }
    val isrc = info?.isrc?.takeIf { it.isNotBlank() }

    val songRows = buildList {
        add("Title" to song.title)
        artistsDisplay?.let { add("Artist" to it) }
        album?.let { add("Album" to it) }
        releaseDate?.let { add("Release Date" to it) }
        genre?.let { add("Genre" to it) }
        durationText?.let { add("Duration" to it) }
        trackNoText?.let { add("Track Number" to it) }
        albumArtist?.let { add("Album Artist" to it) }
        info?.credits.orEmpty()
            .filterNot {
                it.role.equals("Genre", ignoreCase = true) ||
                    it.role.equals("Album artist", ignoreCase = true) ||
                    it.role.equals("ISRC", ignoreCase = true)
            }
            .forEach { credit ->
                if (credit.role.isNotBlank() && credit.text.isNotBlank()) {
                    add(credit.role to credit.text)
                }
            }
        label?.let { add("Label" to it) }
        copyright?.let { add("Copyright" to it) }
        isrc?.let { add("ISRC" to it) }
    }

    // ---- Real Runtime Audio & Playback Telemetry ----
    val qualityPref = when (quality) {
        AudioQuality.AUTO -> "Auto (Adaptive)"
        AudioQuality.DATA_SAVER -> "Data Saver"
        AudioQuality.NORMAL -> "Normal"
        AudioQuality.HIGH -> "High"
    }
    val codec = fmt?.codec?.takeIf { it.isNotBlank() }
    val container = fmt?.container?.takeIf { it.isNotBlank() && it != "Audio" }
    val decodedBitrate = fmt?.bitrateKbps?.takeIf { it > 0 }?.let { "$it kbps" }
    val sourceBitrate = fmt?.sourceBitrateKbps?.takeIf { it > 0 }?.let { "$it kbps" }
    val sampleRate = fmt?.sampleRateHz?.takeIf { it > 0 }?.let { hz ->
        val khz = hz / 1000.0
        if (hz % 1000 == 0) "${hz / 1000} kHz" else String.format(Locale.US, "%.1f kHz", khz)
    }
    val bitDepth = fmt?.encodingLabel?.takeIf { it.isNotBlank() }
        ?: fmt?.bitDepth?.takeIf { it > 0 }?.let { "$it-bit" }
    val channels = when (fmt?.channelCount ?: 0) {
        1 -> "Mono"
        2 -> "Stereo"
        6 -> "5.1 Surround"
        8 -> "7.1 Surround"
        in 3..32 -> "${fmt?.channelCount} Channels"
        else -> null
    }
    val delivery = fmt?.let { if (it.isCached) "Cached locally" else "Network stream" }
    val sourceRows = buildList {
        add("Source" to "YouTube Music")
        if (codec != null && container != null) add("Stream Format" to "$codec / $container")
        else if (container != null) add("Container" to container)
        sourceBitrate?.let { add("Source Bitrate" to it) }
        add("Streaming Quality" to qualityPref)
        delivery?.let { add("Delivery" to it) }
    }
    val decodedRows = buildList {
        codec?.let { add("Codec" to it) }
        if (decodedBitrate != null) add("Decoded Bitrate" to decodedBitrate)
        else if (sourceBitrate != null) add("Stream Bitrate" to sourceBitrate)
        sampleRate?.let { add("Sample Rate" to it) }
        bitDepth?.let { add("Bit Depth" to it) }
        channels?.let { add("Channels" to it) }
    }

    val spatialOn = fmt?.spatialEnabled == true
    val spatialActive = fmt?.spatialActuallyActive == true
    val spatialStatusText = when {
        !spatialOn -> "Off (Bit-exact bypass)"
        spatialActive -> "Active"
        fmt.nativeSpatializerHandlingTrack -> "Bypassed (Native Spatializer)"
        fmt.channelCount != 0 && fmt.channelCount != 2 -> "Bypassed (Non-stereo)"
        !fmt.spatialIsHeadphones -> "Bypassed (Speaker output)"
        else -> "Standby"
    }
    val androidSpText = when {
        fmt == null -> "Checking…"
        !fmt.androidSpatializerAvailable -> "Unavailable on this device"
        fmt.androidSpatializerEnabled -> "Available (Enabled)"
        else -> "Available (Disabled)"
    }
    val loudnessText = when {
        fmt?.normalizeEnabled != true -> "Off"
        fmt.loudnessGainDb != null -> String.format(Locale.US, "Active (%+.1f dB)", fmt.loudnessGainDb)
        else -> "Enabled (No track gain)"
    }
    val activeEffects = buildList {
        if (spatialActive) add("Spatial Audio")
        if (fmt?.normalizeEnabled == true && fmt.loudnessGainDb != null) add("Loudness Normalizer")
    }.ifEmpty { listOf("None (Direct)") }.joinToString(", ")

    val processingRows = listOf(
        "Spatial Audio" to if (spatialOn) "ON" else "OFF",
        "Sound Check" to loudnessText,
        "Active Effects" to activeEffects,
    )

    val spatialRows = buildList {
        add("Setting" to if (spatialOn) "Enabled" else "Disabled")
        add("Processing Status" to spatialStatusText)
        sampleRate?.let { add("Output Sample Rate" to it) }
        channels?.let { add("Output Channels" to it) }
        fmt?.spatialOutputType?.takeIf { it.isNotBlank() }?.let { add("Output Device" to it) }
        add("Android Spatializer" to androidSpText)
    }

    val copySummary = buildString {
        appendLine("${song.title} — ${artistsDisplay ?: song.artistName}")
        album?.let { appendLine("Album: $it") }
        releaseDate?.let { appendLine("Release: $it") }
        genre?.let { appendLine("Genre: $it") }
        durationText?.let { appendLine("Duration: $it") }
        codec?.let { append("Codec: $it") }
        (decodedBitrate ?: sourceBitrate)?.let { append(" · $it") }
        sampleRate?.let { append(" · $it") }
        channels?.let { append(" · $it") }
        appendLine()
        appendLine("Spatial Audio: $spatialStatusText")
        isrc?.let { appendLine("ISRC: $it") }
        copyright?.let { appendLine(it) }
    }.trim()

    // Prevent inner scroll overscroll / fling momentum from leaking to ModalBottomSheet
    // and accidentally dismissing the Song Info sheet while scrolling.
    // Users can still dismiss cleanly via the top drag handle, scrim tap, or Back.
    val scrollState = rememberScrollState()
    val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * 0.86f).dp
    val sheetDismissGuard = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset = if (available.y != 0f) available.copy(x = 0f) else Offset.Zero

            override suspend fun onPostFling(
                consumed: Velocity,
                available: Velocity,
            ): Velocity = if (available.y != 0f) available.copy(x = 0f) else Velocity.Zero
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxSheetHeight)
            .nestedScroll(sheetDismissGuard)
            .verticalScroll(scrollState)
            .padding(horizontal = 18.dp)
            .padding(bottom = 32.dp),
    ) {
        // 1) Clean Apple Music-style Track Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 18.dp, start = 2.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SaturnArtwork(
                artworkRes = song.artworkRes,
                artworkUrl = song.artworkUrl,
                contentDescription = song.title,
                shape = RoundedCornerShape(12.dp),
                artworkPx = CARD_ART_PX,
                modifier = Modifier.size(68.dp),
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    color = ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!artistsDisplay.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = artistsDisplay,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Normal,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val subLine = listOfNotNull(album, releaseDate?.take(4)).joinToString(" · ")
                if (subLine.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = subLine,
                        fontSize = 12.5.sp,
                        color = muted.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // 2) Monochrome Quick Actions Row: Copy Info · Share · Artist · Album
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            InfoActionTile(
                icon = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                label = if (copied) "Copied" else "Copy Info",
                bg = actionTileBg,
                ink = ink,
                enabled = true,
                onClick = {
                    clipboard.setText(AnnotatedString(copySummary))
                    copied = true
                },
                modifier = Modifier.weight(1f),
            )
            InfoActionTile(
                icon = Icons.Rounded.Share,
                label = "Share",
                bg = actionTileBg,
                ink = ink,
                enabled = true,
                onClick = onShare,
                modifier = Modifier.weight(1f),
            )
            InfoActionTile(
                icon = Icons.Rounded.Person,
                label = "Artist",
                bg = actionTileBg,
                ink = ink,
                enabled = canViewArtist,
                onClick = onViewArtist,
                modifier = Modifier.weight(1f),
            )
            InfoActionTile(
                icon = Icons.Rounded.Album,
                label = "Album",
                bg = actionTileBg,
                ink = ink,
                enabled = canViewAlbum,
                onClick = onViewAlbum,
                modifier = Modifier.weight(1f),
            )
        }

        // 3) Song Information Section (grouped inset card)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, bottom = 7.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "SONG INFORMATION",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp,
                color = muted,
                modifier = Modifier.weight(1f),
            )
            if (infoState.isLoading && info == null) {
                CircularProgressIndicator(
                    color = muted,
                    strokeWidth = 1.6.dp,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
        InfoGroupedCard(bg = cardBg) {
            songRows.forEachIndexed { idx, (labelText, valueText) ->
                InfoMetaRow(label = labelText, value = valueText, ink = ink, muted = muted)
                if (idx < songRows.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 16.dp),
                        thickness = 0.5.dp,
                        color = hairline,
                    )
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // 4) Audio & Playback Section (honest Source vs Decoded vs Processing breakdown)
        InfoSectionLabel("AUDIO & PLAYBACK", muted)
        InfoGroupedCard(bg = cardBg) {
            InfoSubHeader("SOURCE AUDIO", muted)
            sourceRows.forEachIndexed { idx, (k, v) ->
                InfoMetaRow(label = k, value = v, ink = ink, muted = muted)
                if (idx < sourceRows.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 16.dp),
                        thickness = 0.5.dp,
                        color = hairline,
                    )
                }
            }

            if (decodedRows.isNotEmpty()) {
                HorizontalDivider(thickness = 0.5.dp, color = hairline)
                InfoSubHeader("DECODED FORMAT", muted)
                decodedRows.forEachIndexed { idx, (k, v) ->
                    InfoMetaRow(label = k, value = v, ink = ink, muted = muted)
                    if (idx < decodedRows.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 16.dp),
                            thickness = 0.5.dp,
                            color = hairline,
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = hairline)
            InfoSubHeader("ACTIVE PROCESSING", muted)
            processingRows.forEachIndexed { idx, (k, v) ->
                InfoMetaRow(label = k, value = v, ink = ink, muted = muted)
                if (idx < processingRows.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 16.dp),
                        thickness = 0.5.dp,
                        color = hairline,
                    )
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // 5) Spatial Audio Details Section
        InfoSectionLabel("SPATIAL AUDIO", muted)
        InfoGroupedCard(bg = cardBg) {
            spatialRows.forEachIndexed { idx, (k, v) ->
                InfoMetaRow(label = k, value = v, ink = ink, muted = muted)
                if (idx < spatialRows.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 16.dp),
                        thickness = 0.5.dp,
                        color = hairline,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // 6) Subtle Bluetooth & Output row
        val btInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(cardBg)
                .pressScale(btInteraction, 0.985f)
                .clickable(
                    interactionSource = btInteraction,
                    indication = ripple(),
                    role = Role.Button,
                    onClick = onOpenBluetooth,
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.BluetoothAudio,
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Bluetooth & Audio Output",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                color = ink,
            )
        }
    }
}

@Composable
private fun InfoSectionLabel(text: String, color: Color) {
    Text(
        text = text,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.6.sp,
        color = color,
        modifier = Modifier.padding(start = 14.dp, bottom = 7.dp),
    )
}

@Composable
private fun InfoSubHeader(text: String, color: Color) {
    Text(
        text = text,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.7.sp,
        color = color.copy(alpha = 0.72f),
        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
    )
}

@Composable
private fun InfoGroupedCard(
    bg: Color,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bg),
    ) {
        content()
    }
}

@Composable
private fun InfoActionTile(
    icon: ImageVector,
    label: String,
    bg: Color,
    ink: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val alpha = if (enabled) 1f else 0.36f
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .pressScale(interaction, 0.94f)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = ink.copy(alpha = alpha),
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = ink.copy(alpha = alpha),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun InfoMetaRow(
    label: String,
    value: String,
    ink: Color,
    muted: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 11.5.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            fontSize = 13.5.sp,
            color = muted,
            modifier = Modifier.weight(0.42f),
        )
        Text(
            text = value,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            color = ink,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.58f),
        )
    }
}
