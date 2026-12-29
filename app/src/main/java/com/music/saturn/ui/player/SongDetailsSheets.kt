package com.music.saturn.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Copyright
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Numbers
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SpatialAudio
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stream
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.ThumbUpOffAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Waves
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.data.compactCount
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.saturn.R
import com.music.saturn.components.EmptyState
import com.music.saturn.components.SaturnArtwork
import com.music.saturn.components.SaturnCapsule
import com.music.saturn.components.SaturnMotion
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

private data class InfoRowItem(
    val icon: ImageVector,
    val label: String,
    val value: String,
)

private data class InfoSpecBadge(
    val icon: ImageVector,
    val label: String,
    val highlighted: Boolean = false,
)

/**
 * Apple Music-inspired Song Info sheet built strictly from live runtime playback telemetry
 * and real track metadata. Every row uses a consistent monochrome icon badge, hairline-rimmed
 * inset cards, and a nested-scroll dismiss guard so scrolling never accidentally closes the sheet.
 */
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
    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainer else Color(0xFFFFFFFF)
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f)
    val badgeBg = if (isDark) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.06f)
    val ink = if (isDark) Color.White else Color.Black
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val hairline = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)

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

    // ---- Real Song Metadata (hide unavailable fields) ----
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
        add(InfoRowItem(Icons.Rounded.MusicNote, "Title", song.title))
        artistsDisplay?.let { add(InfoRowItem(Icons.Rounded.Person, "Artist", it)) }
        album?.let { add(InfoRowItem(Icons.Rounded.Album, "Album", it)) }
        releaseDate?.let { add(InfoRowItem(Icons.Rounded.CalendarToday, "Release", it)) }
        genre?.let { add(InfoRowItem(Icons.Rounded.Category, "Genre", it)) }
        durationText?.let { add(InfoRowItem(Icons.Rounded.Schedule, "Duration", it)) }
        trackNoText?.let { add(InfoRowItem(Icons.Rounded.Numbers, "Track", it)) }
        albumArtist?.let { add(InfoRowItem(Icons.Rounded.RecordVoiceOver, "Album Artist", it)) }
        info?.credits.orEmpty()
            .filterNot {
                it.role.equals("Genre", ignoreCase = true) ||
                    it.role.equals("Album artist", ignoreCase = true) ||
                    it.role.equals("ISRC", ignoreCase = true)
            }
            .forEach { credit ->
                if (credit.role.isNotBlank() && credit.text.isNotBlank()) {
                    add(InfoRowItem(Icons.Rounded.AutoAwesome, credit.role, credit.text))
                }
            }
        label?.let { add(InfoRowItem(Icons.Rounded.HighQuality, "Label", it)) }
        copyright?.let { add(InfoRowItem(Icons.Rounded.Copyright, "Copyright", it)) }
        isrc?.let { add(InfoRowItem(Icons.Rounded.Tag, "ISRC", it)) }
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
    val isCached = fmt?.isCached == true
    val delivery = fmt?.let { if (it.isCached) "Cached locally" else "Network stream" }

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
        !fmt.androidSpatializerAvailable -> "Unavailable"
        fmt.androidSpatializerEnabled -> "Available · On"
        else -> "Available · Off"
    }
    val loudnessText = when {
        fmt?.normalizeEnabled != true -> "Off"
        fmt.loudnessGainDb != null -> String.format(Locale.US, "Active (%+.1f dB)", fmt.loudnessGainDb)
        else -> "Enabled"
    }
    val activeEffects = buildList {
        if (spatialActive) add("Spatial Audio")
        if (fmt?.normalizeEnabled == true && fmt.loudnessGainDb != null) add("Sound Check")
    }.ifEmpty { listOf("None (Direct)") }.joinToString(", ")

    // Verified technical badges displayed beneath the hero artwork (real facts only!)
    val specBadges = buildList {
        codec?.let { add(InfoSpecBadge(Icons.Rounded.GraphicEq, it.uppercase(Locale.US), highlighted = true)) }
        (decodedBitrate ?: sourceBitrate)?.let { add(InfoSpecBadge(Icons.Rounded.Speed, it)) }
        sampleRate?.let { add(InfoSpecBadge(Icons.Rounded.Waves, it)) }
        channels?.let { add(InfoSpecBadge(Icons.Rounded.Headphones, it)) }
        if (fmt != null) {
            add(
                InfoSpecBadge(
                    icon = if (isCached) Icons.Rounded.CloudDone else Icons.Rounded.CloudQueue,
                    label = if (isCached) "Cached" else "Streaming",
                ),
            )
        }
        if (spatialActive) {
            add(InfoSpecBadge(Icons.Rounded.SpatialAudio, "Spatial", highlighted = true))
        }
    }

    val audioRows = buildList {
        add(
            InfoRowItem(
                icon = if (song.isLocal) Icons.Rounded.Headphones else Icons.Rounded.Stream,
                label = "Source",
                value = if (song.isLocal) "On Device (Local)" else "YouTube Music",
            ),
        )
        if (codec != null && container != null) add(InfoRowItem(Icons.Rounded.GraphicEq, "Stream Format", "$codec / $container"))
        else if (container != null) add(InfoRowItem(Icons.Rounded.GraphicEq, "Container", container))
        sourceBitrate?.let { add(InfoRowItem(Icons.Rounded.Speed, "Source Bitrate", it)) }
        decodedBitrate?.takeIf { it != sourceBitrate }?.let { add(InfoRowItem(Icons.Rounded.HighQuality, "Decoded Bitrate", it)) }
        sampleRate?.let { add(InfoRowItem(Icons.Rounded.Waves, "Sample Rate", it)) }
        bitDepth?.let { add(InfoRowItem(Icons.Rounded.Tune, "Bit Depth", it)) }
        channels?.let { add(InfoRowItem(Icons.Rounded.Headphones, "Channels", it)) }
        if (!song.isLocal) add(InfoRowItem(Icons.Rounded.Equalizer, "Quality Mode", qualityPref))
        delivery?.let { add(InfoRowItem(if (isCached) Icons.Rounded.CloudDone else Icons.Rounded.CloudQueue, "Delivery", if (song.isLocal) "Local file" else it)) }
        add(InfoRowItem(Icons.Rounded.Tune, "Sound Check", loudnessText))
        add(InfoRowItem(Icons.Rounded.AutoAwesome, "Active Effects", activeEffects))
    }

    val spatialRows = buildList {
        add(InfoRowItem(Icons.Rounded.SurroundSound, "Setting", if (spatialOn) "On" else "Off"))
        add(InfoRowItem(Icons.Rounded.SpatialAudio, "Status", spatialStatusText))
        sampleRate?.let { add(InfoRowItem(Icons.Rounded.Waves, "Output Rate", it)) }
        channels?.let { add(InfoRowItem(Icons.Rounded.Headphones, "Output Channels", it)) }
        fmt?.spatialOutputType?.takeIf { it.isNotBlank() }?.let { add(InfoRowItem(Icons.Rounded.BluetoothAudio, "Output Device", it)) }
        add(InfoRowItem(Icons.Rounded.GraphicEq, "Android Spatializer", androidSpText))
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

    // Guard inner scroll overscroll / fling momentum so scrolling never dismisses ModalBottomSheet.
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
            .padding(horizontal = 16.dp)
            .padding(bottom = 34.dp),
    ) {
        // Sheet title row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Song Info",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                color = ink,
                modifier = Modifier.weight(1f),
            )
            if (infoState.isLoading && info == null) {
                CircularProgressIndicator(
                    color = muted,
                    strokeWidth = 1.8.dp,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // 1) Hero Track Card with artwork + title/artist/album + live technical badges
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(cardBg)
                .border(0.6.dp, cardBorder, RoundedCornerShape(20.dp))
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SaturnArtwork(
                    artworkRes = song.artworkRes,
                    artworkUrl = song.artworkUrl,
                    contentDescription = song.title,
                    shape = RoundedCornerShape(14.dp),
                    artworkPx = CARD_ART_PX,
                    modifier = Modifier
                        .size(76.dp)
                        .shadow(12.dp, RoundedCornerShape(14.dp), ambientColor = Color.Black.copy(alpha = 0.45f))
                        .border(0.6.dp, Color.White.copy(alpha = if (isDark) 0.14f else 0.08f), RoundedCornerShape(14.dp)),
                )
                Spacer(Modifier.width(15.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        fontSize = 18.5.sp,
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
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val subLine = listOfNotNull(album, releaseDate?.take(4)).joinToString(" · ")
                    if (subLine.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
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

            if (specBadges.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(thickness = 0.5.dp, color = hairline)
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    specBadges.forEach { badge ->
                        val chipBg = if (badge.highlighted) {
                            ink.copy(alpha = if (isDark) 0.16f else 0.10f)
                        } else {
                            badgeBg
                        }
                        val chipFg = if (badge.highlighted) ink else muted
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(chipBg)
                                .border(
                                    0.5.dp,
                                    if (badge.highlighted) ink.copy(alpha = 0.18f) else Color.Transparent,
                                    RoundedCornerShape(8.dp),
                                )
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = badge.icon,
                                contentDescription = null,
                                tint = chipFg,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = badge.label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.3.sp,
                                color = chipFg,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 2) Apple Music Quick Actions Row: Copy · Share · Artist · Album
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            InfoActionTile(
                icon = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                label = if (copied) "Copied" else "Copy",
                bg = cardBg,
                border = cardBorder,
                ink = ink,
                enabled = true,
                animateIcon = true,
                onClick = {
                    clipboard.setText(AnnotatedString(copySummary))
                    copied = true
                },
                modifier = Modifier.weight(1f),
            )
            InfoActionTile(
                icon = Icons.Rounded.Share,
                label = "Share",
                bg = cardBg,
                border = cardBorder,
                ink = ink,
                enabled = true,
                onClick = onShare,
                modifier = Modifier.weight(1f),
            )
            InfoActionTile(
                icon = Icons.Rounded.Person,
                label = "Artist",
                bg = cardBg,
                border = cardBorder,
                ink = ink,
                enabled = canViewArtist,
                onClick = onViewArtist,
                modifier = Modifier.weight(1f),
            )
            InfoActionTile(
                icon = Icons.Rounded.Album,
                label = "Album",
                bg = cardBg,
                border = cardBorder,
                ink = ink,
                enabled = canViewAlbum,
                onClick = onViewAlbum,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(22.dp))

        // 3) Song Information Card
        InfoSectionLabel("SONG INFORMATION", muted)
        InfoGroupedCard(bg = cardBg, border = cardBorder) {
            songRows.forEachIndexed { idx, row ->
                InfoIconMetaRow(item = row, badgeBg = badgeBg, ink = ink, muted = muted)
                if (idx < songRows.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(start = 56.dp), thickness = 0.5.dp, color = hairline)
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // 4) Audio & Streaming Pipeline Card
        InfoSectionLabel("AUDIO & STREAMING", muted)
        InfoGroupedCard(bg = cardBg, border = cardBorder) {
            audioRows.forEachIndexed { idx, row ->
                InfoIconMetaRow(item = row, badgeBg = badgeBg, ink = ink, muted = muted)
                if (idx < audioRows.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(start = 56.dp), thickness = 0.5.dp, color = hairline)
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // 5) Spatial Audio Card with live status indicator
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 10.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "SPATIAL AUDIO",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp,
                color = muted,
                modifier = Modifier.weight(1f),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                spatialActive -> Color(0xFF30D158)
                                spatialOn -> Color(0xFFFFD60A)
                                else -> muted.copy(alpha = 0.5f)
                            },
                        ),
                )
                Text(
                    text = when {
                        spatialActive -> "Active"
                        spatialOn -> "Standby"
                        else -> "Off"
                    },
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (spatialActive) {
                        if (isDark) Color(0xFF6FE38B) else Color(0xFF1D8C3B)
                    } else {
                        muted
                    },
                )
            }
        }
        InfoGroupedCard(bg = cardBg, border = cardBorder) {
            spatialRows.forEachIndexed { idx, row ->
                InfoIconMetaRow(item = row, badgeBg = badgeBg, ink = ink, muted = muted)
                if (idx < spatialRows.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(start = 56.dp), thickness = 0.5.dp, color = hairline)
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // 6) Audio Output Shortcut Card
        val btInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pressScale(btInteraction, 0.985f)
                .clip(RoundedCornerShape(16.dp))
                .background(cardBg)
                .border(0.6.dp, cardBorder, RoundedCornerShape(16.dp))
                .clickable(
                    interactionSource = btInteraction,
                    indication = ripple(),
                    role = Role.Button,
                    onClick = onOpenBluetooth,
                )
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.BluetoothAudio,
                    contentDescription = null,
                    tint = ink,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Bluetooth & Audio Output",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = ink,
                )
                Text(
                    text = "Open system audio output settings",
                    fontSize = 12.sp,
                    color = muted,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = muted.copy(alpha = 0.65f),
                modifier = Modifier.size(18.dp),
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
private fun InfoGroupedCard(
    bg: Color,
    border: Color,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(0.6.dp, border, RoundedCornerShape(16.dp)),
    ) {
        content()
    }
}

@Composable
private fun InfoActionTile(
    icon: ImageVector,
    label: String,
    bg: Color,
    border: Color,
    ink: Color,
    enabled: Boolean,
    animateIcon: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val alpha = if (enabled) 1f else 0.36f
    Column(
        modifier = modifier
            .pressScale(interaction, 0.94f)
            .clip(RoundedCornerShape(15.dp))
            .background(bg)
            .border(0.6.dp, border, RoundedCornerShape(15.dp))
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (animateIcon) {
            AnimatedContent(
                targetState = icon,
                transitionSpec = {
                    (scaleIn(SaturnMotion.ExpressiveFloat, 0.7f) + fadeIn()) togetherWith
                        (scaleOut(SaturnMotion.SnappyFloat, 0.7f) + fadeOut())
                },
                label = "infoActionIcon",
            ) { vec ->
                Icon(
                    imageVector = vec,
                    contentDescription = label,
                    tint = ink.copy(alpha = alpha),
                    modifier = Modifier.size(19.dp),
                )
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = ink.copy(alpha = alpha),
                modifier = Modifier.size(19.dp),
            )
        }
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
private fun InfoIconMetaRow(
    item: InfoRowItem,
    badgeBg: Color,
    ink: Color,
    muted: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(7.5.dp))
                .background(badgeBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = ink.copy(alpha = 0.88f),
                modifier = Modifier.size(15.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = item.label,
            fontSize = 13.5.sp,
            color = muted,
            maxLines = 1,
            softWrap = false,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = item.value,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            color = ink,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}
