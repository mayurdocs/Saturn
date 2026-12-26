package com.music.saturn.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowRgb565
import coil3.request.crossfade
import coil3.size.Precision
import coil3.size.Scale
import coil3.size.Size
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.HEADER_ART_PX
import com.music.bitchord.data.model.PLAYER_ART_PX
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.model.youTubeThumbnailFallback
import com.music.saturn.R

/**
 * High-resolution cached remote artwork via Coil, using BitChord's size ladder
 * (`CARD_ART_PX` = 480, `HEADER_ART_PX` = 720, `PLAYER_ART_PX` = 1200) and
 * automatic YouTube thumbnail fallback (`maxresdefault` -> `hqdefault`).
 */
@Composable
fun SaturnArtwork(
    artworkRes: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    artworkUrl: String? = null,
    shape: Shape = RoundedCornerShape(0.dp),
    contentScale: ContentScale = ContentScale.Crop,
    alpha: Float = 1f,
    largeFallback: Boolean = false,
    highQuality: Boolean = false,
    artworkPx: Int = if (highQuality) PLAYER_ART_PX else CARD_ART_PX,
    showFallbackIcon: Boolean = true,
    crossfadeMillis: Int = 140,
) {
    val context = LocalContext.current
    val fallbackRes = rememberSafeArtworkRes(artworkRes)
    val fallbackPainter = painterResource(fallbackRes)
    val resolvedUrl = remember(artworkUrl, artworkPx) {
        artworkUrl?.takeIf { it.isNotBlank() }?.let { it.artworkAt(artworkPx) ?: it }
    }
    val secondaryFallbackUrl = remember(resolvedUrl, largeFallback) {
        resolvedUrl?.let { url ->
            youTubeThumbnailFallback(url) ?: artworkFallbackUrl(url, largeFallback)
        }
    }
    var useFallbackUrl by remember(resolvedUrl) { mutableStateOf(false) }
    val model: Any = when {
        resolvedUrl != null && !useFallbackUrl -> resolvedUrl
        secondaryFallbackUrl != null -> secondaryFallbackUrl
        else -> fallbackRes
    }
    val request = remember(context, model, artworkPx, crossfadeMillis) {
        ImageRequest.Builder(context)
            .data(model)
            .size(Size(artworkPx, artworkPx))
            .scale(Scale.FILL)
            .precision(if (artworkPx >= HEADER_ART_PX) Precision.EXACT else Precision.INEXACT)
            .allowRgb565(false)
            .crossfade(crossfadeMillis)
            .build()
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (showFallbackIcon) {
            ArtworkFallback(modifier = Modifier.fillMaxSize())
        }
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = Modifier.matchParentSize(),
            alpha = alpha,
            error = fallbackPainter,
            onError = {
                if (resolvedUrl != null && !useFallbackUrl && secondaryFallbackUrl != null) {
                    useFallbackUrl = true
                }
            },
        )
    }
}

@Composable
fun rememberSafeArtworkRes(artworkRes: Int): Int {
    val context = LocalContext.current
    return remember(artworkRes) {
        if (artworkRes != 0 && runCatching { context.resources.getResourceName(artworkRes) }.isSuccess) {
            artworkRes
        } else {
            R.drawable.art_cosmos
        }
    }
}

/**
 * YouTube maxres/hq720 thumbs 404 on older uploads. Small thumbnails fall back to clean 16:9
 * mqdefault; large covers fall back to hqdefault (480x360, blends into the black player scrim).
 */
fun artworkFallbackUrl(url: String?, large: Boolean = false): String? {
    if (url == null) return null
    val isYt = url.contains("i.ytimg.com/vi/")
    if (!isYt) return null
    val replacement = if (large) "hqdefault.jpg" else "mqdefault.jpg"
    return url
        .replace("maxresdefault.jpg", replacement)
        .replace("hq720.jpg", replacement)
        .replace("sddefault.jpg", replacement)
        .takeIf { it != url }
}

/** Monochrome fallback shown while artwork loads or if a remote image fails. */
@Composable
fun ArtworkFallback(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.size(28.dp),
        )
    }
}

val ArtworkTransparent = Color.Transparent
