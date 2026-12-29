package com.music.saturn.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.data.lyrics.CharGrowth
import com.music.bitchord.data.lyrics.GrowingWord
import com.music.bitchord.data.lyrics.LyricAlignment
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.lyrics.LyricsTranslation
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.saturn.components.EmptyState
import com.music.saturn.components.SaturnArtwork
import com.music.saturn.components.SaturnBitChordIcons
import com.music.saturn.domain.model.Song
import com.music.saturn.player.LyricsUiState
import com.music.saturn.ui.theme.PoppinsFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

// ---- Exact BitChord / Apple-Music Lyric Metrics & Curves ----
private const val UNSUNG_ALPHA = 0.40f
private const val GLOW_ALPHA = 0.65f
private val GLOW_RADIUS = 6.dp
private val GLOW_ROOM = 8.dp
private val WIPE_FEATHER = 34.dp
private val WORD_RISE = 2.2.dp
private const val GROW_HEADROOM = 3f
private val DUET_LANE = 44.dp
private const val BACKING_ALPHA = 0.72f
private const val BROWSING_ALPHA = 0.80f
private const val INACTIVE_SCALE = 0.98f
private const val PRESSED_SCALE = 0.96f
private const val PHASE_BEFORE = 0
private const val PHASE_MOVING = 1
private const val PHASE_AFTER = 2
private val LYRIC_EASING = CubicBezierEasing(0.41f, 0f, 0.12f, 0.99f)
private const val LYRIC_SETTLE_MS = 400
private val LINE_FALLOFF_ALPHA_PHONE = floatArrayOf(1f, 0.74f, 0.60f, 0.48f, 0.40f, 0.34f)
private val LINE_FALLOFF_BLUR = arrayOf(0.dp, 1.dp, 1.dp, 1.7.dp, 2.4.dp)
private const val GAP_DOTS = 3
private val GAP_DOT_SIZE = 12.dp
private val GAP_DOT_GAP = 6.dp
private const val GAP_DOT_REST = 0.25f
private const val SKELETON_PERIOD_MS = 1_400
private const val TRANSLATION_MOTION_MS = 540
private const val PARTICLES_PER_VOICE = 18
private val SKELETON_BLOCKS = listOf(
    floatArrayOf(0.96f, 0.52f),
    floatArrayOf(0.90f, 0.98f, 0.40f),
    floatArrayOf(0.68f),
    floatArrayOf(0.94f, 0.72f),
    floatArrayOf(0.88f, 0.95f, 0.36f),
)

private enum class SubMode { NONE, TRANSLATED, ROMANIZED }

private data class TranslationParticle(
    val anchor: Offset,
    val drift: Offset,
    val radius: Float,
    val delay: Float,
)

private val TRANSLATION_LANGUAGES = listOf(
    "en" to "English",
    "hi" to "Hindi",
    "es" to "Spanish",
    "fr" to "French",
    "ja" to "Japanese",
    "ko" to "Korean",
    "ar" to "Arabic",
    "pt" to "Portuguese",
    "de" to "German",
    "ru" to "Russian",
    "it" to "Italian",
    "zh-CN" to "Chinese (Simplified)",
    "zh-TW" to "Chinese (Traditional)",
)

/**
 * Full port of BitChord's Apple-Music-grade lyrics panel:
 * - 60fps frame-interpolated clock (`withFrameNanos`)
 * - Smooth letter-by-letter feathered sweep on BOTH word-synced AND line-synced songs
 * - Per-word spring lift & held-word letter-by-letter swell + blurred glow halo
 * - Duet alignment (Start/End) & answering background vocal lines
 * - Instrumental interlude pulsing 3-dot counter
 * - Built-in BitChord Lyrics Translation & Romanization (`LyricsTranslation`) with sparkle glyph particles!
 * - Distance-based depth-of-field blur, alpha falloff, and spring scale
 */
@Composable
fun BitChordLyricsPanel(
    song: Song,
    lyricsState: LyricsUiState,
    positionMs: Long,
    isPlaying: Boolean,
    accent: Color,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lyrics = lyricsState.lyrics
    val scope = rememberCoroutineScope()

    val baseLines = remember(lyrics) {
        when {
            lyrics == null -> emptyList()
            lyrics.richLines.isNotEmpty() -> lyrics.richLines
            lyrics.synced.isNotEmpty() -> lyrics.synced.map { LyricLine(timeMs = it.timeMs, text = it.text) }
            !lyrics.plain.isNullOrBlank() -> lyrics.plain.split("\n").map { LyricLine(timeMs = 0L, text = it) }
            else -> emptyList()
        }
    }
    val hasTiming = remember(baseLines) { baseLines.any { it.timeMs > 0L || it.words.isNotEmpty() } }
    val hasNonLatin = remember(baseLines) {
        baseLines.any { line -> line.text.any { it.code > 0x024F && it.isLetter() } }
    }

    // ---- BitChord Translation & Romanization State ----
    val defaultLang = remember {
        Locale.getDefault().language.takeIf { it.isNotBlank() && it != "und" } ?: "en"
    }
    var targetLang by remember { mutableStateOf(defaultLang) }
    var langMenuOpen by remember { mutableStateOf(false) }
    var subMode by remember(song.id, baseLines) { mutableStateOf(SubMode.NONE) }
    var translatedLines by remember(song.id, baseLines, targetLang) { mutableStateOf<List<LyricLine>?>(null) }
    var romanizedLines by remember(song.id, baseLines) { mutableStateOf<List<LyricLine>?>(null) }
    var translating by remember(song.id) { mutableStateOf(false) }
    var romanizing by remember(song.id) { mutableStateOf(false) }
    var notice by remember(song.id) { mutableStateOf<String?>(null) }
    var particleTrigger by remember(song.id) { mutableIntStateOf(0) }

    val particleProgress = remember { Animatable(1f) }
    LaunchedEffect(particleTrigger) {
        if (particleTrigger <= 0) return@LaunchedEffect
        particleProgress.snapTo(0f)
        particleProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = TRANSLATION_MOTION_MS, easing = LinearEasing),
        )
    }

    LaunchedEffect(notice) {
        if (notice != null) {
            delay(2_600L)
            notice = null
        }
    }

    fun requestTranslation(langCode: String) {
        targetLang = langCode
        if (baseLines.isEmpty() || translating) return
        val cached = translatedLines
        if (cached != null && subMode != SubMode.TRANSLATED && langCode == targetLang) {
            subMode = SubMode.TRANSLATED
            particleTrigger++
            return
        }
        translating = true
        notice = null
        scope.launch {
            val result = runCatching {
                LyricsTranslation.translate(song.id, baseLines, langCode)
            }.getOrDefault(LyricsTranslation.Result.Unavailable)
            translating = false
            when (result) {
                is LyricsTranslation.Result.Translated -> {
                    translatedLines = result.lines
                    subMode = SubMode.TRANSLATED
                    particleTrigger++
                }
                is LyricsTranslation.Result.SameLanguage -> {
                    val label = TRANSLATION_LANGUAGES.firstOrNull { it.first == langCode }?.second ?: langCode
                    notice = "Already in $label"
                }
                LyricsTranslation.Result.Unavailable -> {
                    notice = "Translation unavailable"
                }
            }
        }
    }

    fun toggleRomanize() {
        if (baseLines.isEmpty() || romanizing) return
        if (subMode == SubMode.ROMANIZED) {
            subMode = SubMode.NONE
            particleTrigger++
            return
        }
        romanizedLines?.let {
            subMode = SubMode.ROMANIZED
            particleTrigger++
            return
        }
        romanizing = true
        notice = null
        scope.launch {
            val result = runCatching {
                LyricsTranslation.romanize(song.id, baseLines, targetLang)
            }.getOrDefault(LyricsTranslation.RomanizationResult.Unavailable)
            romanizing = false
            when (result) {
                is LyricsTranslation.RomanizationResult.Romanized -> {
                    romanizedLines = result.lines
                    subMode = SubMode.ROMANIZED
                    particleTrigger++
                }
                LyricsTranslation.RomanizationResult.AlreadyRomanized -> {
                    notice = "Already in Latin script"
                }
                LyricsTranslation.RomanizationResult.Unavailable -> {
                    notice = "Romanization unavailable"
                }
            }
        }
    }

    val activeSubLines = when (subMode) {
        SubMode.TRANSLATED -> translatedLines
        SubMode.ROMANIZED -> romanizedLines
        SubMode.NONE -> null
    }
    val particleState = particleProgress.asState().takeIf { particleTrigger > 0 }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
        ) {
        // Apple Music-style Lyrics header: 48dp art · Title + UPPERCASE Artist · frosted ••• menu (Translate / Rom inside!).
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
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
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.artistName.uppercase(androidx.compose.ui.platform.LocalLocale.current.platformLocale),
                    fontSize = 12.5.sp,
                    letterSpacing = 0.4.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.62f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (baseLines.isNotEmpty()) {
                val isTranslated = subMode == SubMode.TRANSLATED
                val activeLangName = remember(targetLang) {
                    TRANSLATION_LANGUAGES.firstOrNull { it.first == targetLang }?.second ?: "English"
                }
                val trInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(if (isTranslated) Color.White else Color.White.copy(alpha = 0.16f))
                        .clickable(
                            interactionSource = trInteraction,
                            indication = null,
                            role = Role.Button,
                        ) {
                            if (isTranslated) {
                                subMode = SubMode.NONE
                            } else if (translatedLines != null) {
                                subMode = SubMode.TRANSLATED
                            } else {
                                requestTranslation(targetLang)
                            }
                        }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (translating) {
                        CircularProgressIndicator(
                            color = if (isTranslated) Color.Black else Color.White,
                            strokeWidth = 1.8.dp,
                            modifier = Modifier.size(14.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = "Translate lyrics",
                            tint = if (isTranslated) Color.Black else Color.White,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Text(
                        text = if (isTranslated) activeLangName else "Translate",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isTranslated) Color.Black else Color.White,
                    )
                }
            }
        }

        // Premium 1-tap frosted lyrics utility strip (Language selector & Romanize right at your thumb!).
        if (baseLines.isNotEmpty()) {
            val isTranslated = subMode == SubMode.TRANSLATED
            val isRomanized = subMode == SubMode.ROMANIZED
            val activeLangName = remember(targetLang) {
                TRANSLATION_LANGUAGES.firstOrNull { it.first == targetLang }?.second ?: "English"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Language picker chip (toggles inline pill strip below)
                Row(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(CircleShape)
                        .background(if (langMenuOpen) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.12f))
                        .clickable(role = Role.Button) { langMenuOpen = !langMenuOpen }
                        .padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.88f),
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "$activeLangName ▾",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.92f),
                    )
                }

                if (hasNonLatin) {
                    Row(
                        modifier = Modifier
                            .height(30.dp)
                            .clip(CircleShape)
                            .background(if (isRomanized) Color.White else Color.White.copy(alpha = 0.12f))
                            .clickable(role = Role.Button) { toggleRomanize() }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (romanizing) {
                            CircularProgressIndicator(
                                color = if (isRomanized) Color.Black else Color.White,
                                strokeWidth = 1.6.dp,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                        Text(
                            text = if (isRomanized) "Romanized" else "Romanize",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isRomanized) Color.Black else Color.White.copy(alpha = 0.92f),
                        )
                    }
                }

                if (isTranslated) {
                    Box(
                        modifier = Modifier
                            .height(30.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable(role = Role.Button) { subMode = SubMode.NONE }
                            .padding(horizontal = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Original",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.88f),
                        )
                    }
                }
            }

            AnimatedVisibility(visible = langMenuOpen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    TRANSLATION_LANGUAGES.forEach { (code, name) ->
                        val active = code == targetLang && isTranslated
                        Box(
                            modifier = Modifier
                                .height(30.dp)
                                .clip(CircleShape)
                                .background(if (active) Color.White else Color.White.copy(alpha = 0.14f))
                                .clickable(role = Role.Button) {
                                    langMenuOpen = false
                                    if (code != targetLang) translatedLines = null
                                    requestTranslation(code)
                                }
                                .padding(horizontal = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = name,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) Color.Black else Color.White,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))

        AnimatedVisibility(visible = notice != null) {
            Text(
                text = notice.orEmpty(),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = accent,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Spacer(Modifier.height(6.dp))

        when {
            lyricsState.isLoading -> {
                BitChordLyricsSkeleton(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                )
            }
            lyricsState.error != null -> {
                EmptyState(
                    icon = Icons.Rounded.Lyrics,
                    title = "Couldn't load lyrics",
                    message = lyricsState.error,
                )
            }
            lyrics == null || baseLines.isEmpty() -> {
                EmptyState(
                    icon = Icons.Rounded.Lyrics,
                    title = "Lyrics not available",
                    message = "No synced or plain lyrics found across providers.",
                )
            }
            hasTiming -> {
                val sourceLabel = remember(lyrics, baseLines) {
                    val hasWord = baseLines.any { it.isWordSynced }
                    if (hasWord) "Letter-synced · ${lyrics.source}" else "Synced · ${lyrics.source}"
                }
                BitChordSyncedList(
                    lines = baseLines,
                    subLines = activeSubLines,
                    particleProgress = particleState,
                    trackKey = song.id,
                    positionMs = positionMs,
                    isPlaying = isPlaying,
                    accent = accent,
                    sourceLabel = sourceLabel,
                    onSeek = onSeek,
                    modifier = Modifier.weight(1f),
                )
            }
            else -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    baseLines.forEachIndexed { idx, line ->
                        val sub = activeSubLines?.getOrNull(idx)?.text
                            ?.takeIf { it.isNotBlank() && !it.equals(line.text, true) }
                        Column {
                            Text(
                                text = line.text,
                                fontSize = 23.sp,
                                lineHeight = 31.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.90f),
                            )
                            AnimatedVisibility(visible = sub != null) {
                                Text(
                                    text = sub.orEmpty(),
                                    fontSize = 16.5.sp,
                                    lineHeight = 22.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = accent.copy(alpha = 0.92f),
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "Lyrics · ${lyrics.source}",
                    fontSize = 11.5.sp,
                    color = Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp),
                )
            }
        }
        }
    }
}

@Composable
private fun LyricsControlChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    loading: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (active) accent else Color.White.copy(alpha = 0.14f),
        label = "lyricChipBg",
    )
    Row(
        modifier = Modifier
            .height(32.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(enabled = !loading, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 1.8.dp,
                modifier = Modifier.size(13.dp),
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(15.dp),
            )
        }
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
        )
    }
}

@Composable
private fun BitChordSyncedList(
    lines: List<LyricLine>,
    subLines: List<LyricLine>?,
    particleProgress: State<Float>?,
    trackKey: String,
    positionMs: Long,
    isPlaying: Boolean,
    accent: Color,
    sourceLabel: String,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clock = rememberSmoothLyricClock(trackKey = trackKey, positionMs = positionMs, isPlaying = isPlaying)
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val hasDuet = remember(lines) { lines.any { it.alignment == LyricAlignment.End } }

    var browsing by remember(trackKey) { mutableStateOf(false) }
    var lastUserScrollMs by remember(trackKey) { mutableLongStateOf(0L) }

    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                browsing = true
                lastUserScrollMs = System.currentTimeMillis()
            } else if (interaction is DragInteraction.Stop || interaction is DragInteraction.Cancel) {
                lastUserScrollMs = System.currentTimeMillis()
            }
        }
    }
    LaunchedEffect(browsing, lastUserScrollMs) {
        if (!browsing) return@LaunchedEffect
        delay(2_800L)
        if (System.currentTimeMillis() - lastUserScrollMs >= 2_700L) {
            browsing = false
        }
    }

    val activeIndex by remember(lines, clock) {
        derivedStateOf(structuralEqualityPolicy()) {
            lines.indexOfLast { it.timeMs <= clock.longValue }
        }
    }

    LaunchedEffect(activeIndex, browsing) {
        if (browsing || activeIndex < 0) return@LaunchedEffect
        val target = (activeIndex - 1).coerceAtLeast(0)
        runCatching {
            val info = listState.layoutInfo
            val targetItem = info.visibleItemsInfo.firstOrNull { it.index == activeIndex }
            if (targetItem != null) {
                val desiredOffset = (info.viewportSize.height * 0.24f).toInt()
                if (abs(targetItem.offset - desiredOffset) > 8) {
                    listState.animateScrollToItem(index = target, scrollOffset = 0)
                }
            } else {
                listState.animateScrollToItem(target)
            }
        }
    }

    val leadStyle = remember {
        TextStyle(
            fontFamily = PoppinsFamily,
            fontSize = 31.sp,
            lineHeight = 37.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.5).sp,
        )
    }
    val subStyle = remember {
        TextStyle(
            fontFamily = PoppinsFamily,
            fontSize = 17.sp,
            lineHeight = 23.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = (-0.2).sp,
        )
    }
    val backingStyle = remember {
        TextStyle(
            fontFamily = PoppinsFamily,
            fontSize = 21.sp,
            lineHeight = 27.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.3).sp,
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.00f to Color.Transparent,
                            0.07f to Color.Black,
                            0.90f to Color.Black,
                            1.00f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
            contentPadding = PaddingValues(top = 48.dp, bottom = 220.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(
                items = lines,
                key = { index, line -> "bc-lyric-$index-${line.timeMs}" },
            ) { index, line ->
                val isActive = index == activeIndex
                val sung = activeIndex >= 0 && index < activeIndex
                val distance = if (activeIndex >= 0) abs(index - activeIndex) else index.coerceAtMost(5)
                val nextLineMs = lines.getOrNull(index + 1)?.timeMs ?: (line.timeMs + 4_500L)
                val estimatedEndMs = if (line.hasKnownEnd) line.endMs else minOf(nextLineMs, line.timeMs + 4_500L).coerceAtLeast(line.timeMs + 600L)

                if (line.isGap) {
                    AnimatedVisibility(
                        visible = isActive,
                        enter = expandVertically(tween(340, easing = LYRIC_EASING)) + fadeIn(tween(260)),
                        exit = shrinkVertically(tween(340, easing = LYRIC_EASING)) + fadeOut(tween(220)),
                    ) {
                        InterludeDots(
                            clock = clock,
                            startMs = line.timeMs,
                            endMs = nextLineMs,
                            accent = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp),
                        )
                    }
                } else {
                    val targetAlpha = when {
                        isActive -> 1f
                        browsing -> BROWSING_ALPHA
                        else -> LINE_FALLOFF_ALPHA_PHONE[distance.coerceAtMost(LINE_FALLOFF_ALPHA_PHONE.lastIndex)]
                    }
                    val targetBlur = when {
                        isActive || browsing -> 0.dp
                        else -> LINE_FALLOFF_BLUR[distance.coerceAtMost(LINE_FALLOFF_BLUR.lastIndex)]
                    }
                    val interaction = remember { MutableInteractionSource() }
                    val pressed by interaction.collectIsPressedAsState()
                    val targetScale = when {
                        pressed -> PRESSED_SCALE
                        isActive -> 1f
                        else -> INACTIVE_SCALE
                    }
                    val alpha by animateFloatAsState(targetAlpha, tween(LYRIC_SETTLE_MS, easing = LYRIC_EASING), label = "bcA")
                    val blurDp by animateDpAsState(targetBlur, tween(LYRIC_SETTLE_MS, easing = LYRIC_EASING), label = "bcB")
                    val scale by animateFloatAsState(targetScale, tween(LYRIC_SETTLE_MS, easing = LYRIC_EASING), label = "bcS")

                    val alignEnd = hasDuet && line.alignment == LyricAlignment.End
                    val laneStart = if (hasDuet && alignEnd) DUET_LANE else 0.dp
                    val laneEnd = if (hasDuet && !alignEnd) DUET_LANE else 0.dp

                    val subText = subLines?.getOrNull(index)?.text
                        ?.takeIf { it.isNotBlank() && !it.equals(line.text.trim(), ignoreCase = true) }

                    Column(
                        horizontalAlignment = if (alignEnd) AbsoluteAlignment.Right else AbsoluteAlignment.Left,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = laneStart, end = laneEnd)
                            .graphicsLayer {
                                this.alpha = alpha
                                scaleX = scale
                                scaleY = scale
                                transformOrigin = TransformOrigin(if (alignEnd) 1f else 0f, 0.5f)
                            }
                            .then(if (blurDp > 0.1.dp) Modifier.blur(blurDp, BlurredEdgeTreatment.Unbounded) else Modifier)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(interactionSource = interaction, indication = null) {
                                browsing = false
                                onSeek(line.timeMs)
                                scope.launch {
                                    runCatching { listState.animateScrollToItem((index - 1).coerceAtLeast(0)) }
                                }
                            },
                    ) {
                        val voiceSt = remember(line.text, alignEnd, hasDuet) {
                            leadStyle.copy(
                                textAlign = if (alignsRight(line.text, alignEnd, hasDuet)) TextAlign.Right else TextAlign.Left,
                                textDirection = if (isRtl(line.text)) TextDirection.Rtl else TextDirection.Ltr,
                            )
                        }
                        SweptLyricLine(
                            line = line,
                            estimatedEndMs = estimatedEndMs,
                            clock = clock,
                            style = voiceSt,
                            sung = sung,
                            glowAlpha = if (isActive) GLOW_ALPHA else 0f,
                            glowRoom = GLOW_ROOM,
                            feather = isActive,
                            rise = line.isWordSynced,
                            alignEnd = alignEnd,
                            laneLocked = hasDuet,
                            particleProgress = particleProgress,
                            color = Color.White,
                        )

                        // Translation / Romanization line hung cleanly underneath the original vocal!
                        AnimatedVisibility(
                            visible = subText != null,
                            enter = expandVertically(tween(420, easing = LYRIC_EASING)) + fadeIn(tween(300)),
                            exit = shrinkVertically(tween(260, easing = LYRIC_EASING)) + fadeOut(tween(180)),
                        ) {
                            if (subText != null) {
                                val subSt = remember(subText, alignEnd, hasDuet) {
                                    subStyle.copy(
                                        textAlign = if (alignsRight(subText, alignEnd, hasDuet)) TextAlign.Right else TextAlign.Left,
                                        textDirection = if (isRtl(subText)) TextDirection.Rtl else TextDirection.Ltr,
                                    )
                                }
                                var subLayout by remember(subText) { mutableStateOf<TextLayoutResult?>(null) }
                                Text(
                                    text = subText,
                                    style = subSt,
                                    color = if (isActive) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.62f),
                                    onTextLayout = { subLayout = it },
                                    modifier = Modifier
                                        .lyricParticles(subLayout, particleProgress, GLOW_ROOM)
                                        .padding(start = GLOW_ROOM, end = GLOW_ROOM, bottom = 4.dp),
                                )
                            }
                        }

                        // Answering background vocal line
                        line.background?.let { bg ->
                            val bgVisible by remember(bg, clock) {
                                derivedStateOf(structuralEqualityPolicy()) {
                                    val now = clock.longValue
                                    now >= bg.timeMs - 250L && now <= bg.endMs + 450L
                                }
                            }
                            AnimatedVisibility(
                                visible = bgVisible || isActive,
                                enter = expandVertically(tween(380, easing = LYRIC_EASING)) + fadeIn(tween(280)),
                                exit = shrinkVertically(tween(420, easing = LYRIC_EASING)) + fadeOut(tween(260)),
                            ) {
                                val bgSt = remember(bg.text, alignEnd, hasDuet) {
                                    backingStyle.copy(
                                        textAlign = if (alignsRight(bg.text, alignEnd, hasDuet)) TextAlign.Right else TextAlign.Left,
                                        textDirection = if (isRtl(bg.text)) TextDirection.Rtl else TextDirection.Ltr,
                                    )
                                }
                                SweptLyricLine(
                                    line = bg,
                                    estimatedEndMs = bg.endMs.coerceAtLeast(bg.timeMs + 800L),
                                    clock = clock,
                                    style = bgSt,
                                    sung = sung,
                                    glowAlpha = 0f,
                                    glowRoom = 4.dp,
                                    feather = isActive,
                                    rise = false,
                                    alignEnd = alignEnd,
                                    laneLocked = hasDuet,
                                    particleProgress = null,
                                    color = Color.White.copy(alpha = BACKING_ALPHA),
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        Text(
            text = "$sourceLabel · Tap any line to seek",
            fontSize = 11.5.sp,
            color = Color.White.copy(alpha = 0.52f),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
        )
    }
}

/** Smooth 60fps interpolated playhead clock steered by ExoPlayer readings. */
@Composable
private fun rememberSmoothLyricClock(
    trackKey: Any,
    positionMs: Long,
    isPlaying: Boolean,
): MutableLongState {
    val clock = remember(trackKey) { mutableLongStateOf(positionMs) }
    val latestReportMs by rememberUpdatedState(positionMs)
    val latestPlaying by rememberUpdatedState(isPlaying)

    LaunchedEffect(trackKey, positionMs) {
        if (!latestPlaying || abs(positionMs - clock.longValue) > 1_200L) {
            clock.longValue = positionMs
        }
    }

    LaunchedEffect(trackKey, isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var anchorNanos = System.nanoTime()
        var anchorMs = clock.longValue.toDouble()
        var lastSeenReport = latestReportMs
        while (true) {
            withFrameNanos { frameNanos ->
                val report = latestReportMs
                if (report != lastSeenReport) {
                    val delta = report - anchorMs - (frameNanos - anchorNanos) / 1_000_000.0
                    if (abs(delta) > 1_200.0) {
                        anchorMs = report.toDouble()
                        anchorNanos = frameNanos
                    } else {
                        anchorMs += delta * 0.35
                    }
                    lastSeenReport = report
                }
                val elapsedMs = ((frameNanos - anchorNanos) / 1_000_000.0).coerceAtLeast(0.0)
                clock.longValue = (anchorMs + elapsedMs).toLong().coerceAtLeast(0L)
            }
        }
    }
    return clock
}

/**
 * Draws EVERY synced lyric line with BitChord's buttery smooth letter-by-letter light sweep!
 * - Word-synced lines use exact `LyricWord` / `LyricSyllable` timing + word lift + held-word glow halo.
 * - Line-synced lines smoothly sweep letter-by-letter across `line.timeMs .. estimatedEndMs` so every
 *   song flows like BitChord!
 */
@Composable
private fun SweptLyricLine(
    line: LyricLine,
    estimatedEndMs: Long,
    clock: MutableLongState,
    style: TextStyle,
    sung: Boolean,
    glowAlpha: Float,
    glowRoom: Dp,
    feather: Boolean,
    rise: Boolean,
    alignEnd: Boolean,
    laneLocked: Boolean,
    particleProgress: State<Float>?,
    color: Color,
    modifier: Modifier = Modifier,
) {
    var layout by remember(line) { mutableStateOf<TextLayoutResult?>(null) }
    val growth = remember { CharGrowth() }
    val dimAlpha by animateFloatAsState(
        targetValue = if (sung) 1f else UNSUNG_ALPHA,
        animationSpec = tween(220),
        label = "bcTail",
    )
    val endBound = if (line.isWordSynced) line.animatesUntilMs else estimatedEndMs
    val phase = remember(line, endBound, clock) {
        derivedStateOf(structuralEqualityPolicy()) {
            val now = clock.longValue
            when {
                now < line.animatesFromMs -> PHASE_BEFORE
                now > endBound -> PHASE_AFTER
                else -> PHASE_MOVING
            }
        }
    }
    val drawnAt: () -> Long = {
        when (phase.value) {
            PHASE_MOVING -> clock.longValue
            PHASE_BEFORE -> line.animatesFromMs - 1
            else -> endBound + 1
        }
    }

    val roomMod = if (glowRoom > 0.dp) Modifier.padding(glowRoom) else Modifier
    val riseMod: (Modifier) -> Modifier = { inner ->
        if (!rise || line.words.isEmpty()) inner
        else Modifier
            .drawWithContent {
                val measured = layout
                if (measured == null) drawContent()
                else riseWith(measured, line, drawnAt(), glowRoom.toPx(), WORD_RISE.toPx(), growth)
            }
            .then(inner)
    }
    val sweepMod = Modifier.drawWithContent {
        val pos = drawnAt()
        val endMs = if (line.isWordSynced) line.endMs else estimatedEndMs
        when {
            pos >= endMs -> drawContent()
            pos <= line.timeMs -> Unit
            else -> layout?.let { measured ->
                val revealed = if (line.isWordSynced) {
                    line.revealedChars(pos)
                } else {
                    // Smooth letter-by-letter linear sweep across the line's duration!
                    val span = (estimatedEndMs - line.timeMs).coerceAtLeast(400L).toFloat()
                    val fraction = ((pos - line.timeMs) / span).coerceIn(0f, 1f)
                    fraction * line.text.length
                }
                sweepTo(measured, revealed, line.sweepSpans, feather)
            }
        }
    }
    val right = alignsRight(line.text, alignEnd, laneLocked)
    Box(
        modifier = modifier.lyricParticles(layout, particleProgress, glowRoom),
        contentAlignment = if (right) AbsoluteAlignment.TopRight else AbsoluteAlignment.TopLeft,
    ) {
        // 1) Base dim layer (unsung portion)
        Text(
            text = line.text,
            style = style,
            color = color.copy(alpha = dimAlpha),
            onTextLayout = { layout = it },
            modifier = riseMod(roomMod),
        )
        // 2) Held-word letter-by-letter blurred bloom halo (BitChord's signature glow!)
        if (glowAlpha > 0.01f && line.isWordSynced) {
            Text(
                text = line.text,
                style = style,
                color = color,
                modifier = Modifier
                    .graphicsLayer { alpha = glowAlpha }
                    .blur(GLOW_RADIUS, BlurredEdgeTreatment.Unbounded)
                    .then(roomMod)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        val measured = layout ?: return@drawWithContent
                        glowGrown(measured, line, drawnAt(), glowRoom.toPx(), WORD_RISE.toPx(), growth)
                    },
            )
        }
        // 3) Bright swept layer revealed smoothly letter-by-letter with 34dp feathered edge
        Text(
            text = line.text,
            style = style,
            color = color,
            modifier = riseMod(
                Modifier
                    .graphicsLayer {
                        compositingStrategy = if (feather) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                    }
                    .then(roomMod)
                    .then(sweepMod),
            ),
        )
    }
}

/** No-op placeholder (particles disabled). */
private fun Modifier.lyricParticles(
    layout: TextLayoutResult?,
    progress: State<Float>?,
    room: Dp,
): Modifier = this

@Composable
private fun InterludeDots(
    clock: MutableLongState,
    startMs: Long,
    endMs: Long,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val pulse by rememberInfiniteTransition(label = "gapPulse").animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1_200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "gapBreath",
    )
    val span = (endMs - startMs).coerceAtLeast(1L).toFloat()
    val progress by remember(clock, startMs, endMs) {
        derivedStateOf { ((clock.longValue - startMs) / span).coerceIn(0f, 1f) }
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(GAP_DOT_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(GAP_DOTS) { i ->
            val segStart = i.toFloat() / GAP_DOTS
            val segFill = ((progress - segStart) * GAP_DOTS).coerceIn(0f, 1f)
            val alpha = GAP_DOT_REST + segFill * (1f - GAP_DOT_REST)
            val sc = 0.78f + segFill * 0.22f * pulse
            Box(
                modifier = Modifier
                    .size(GAP_DOT_SIZE)
                    .graphicsLayer { scaleX = sc; scaleY = sc; this.alpha = alpha }
                    .clip(CircleShape)
                    .background(if (segFill > 0.05f) accent else Color.White),
            )
        }
    }
}

@Composable
private fun BitChordLyricsSkeleton(modifier: Modifier = Modifier) {
    val sweep = rememberInfiniteTransition(label = "bcSkeleton").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(SKELETON_PERIOD_MS, easing = LinearEasing)),
        label = "bcSkelSweep",
    )
    BoxWithConstraints(modifier = modifier.padding(top = 36.dp)) {
        val column = maxWidth
        Column(verticalArrangement = Arrangement.spacedBy(32.dp)) {
            SKELETON_BLOCKS.forEach { rows ->
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    rows.forEach { fraction ->
                        Box(
                            Modifier
                                .fillMaxWidth(fraction)
                                .height(25.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .drawWithCache {
                                    val full = column.toPx()
                                    val band = full * 0.45f
                                    val startX = -band + sweep.value * (full + band * 2)
                                    val brush = Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.08f),
                                            Color.White.copy(alpha = 0.24f),
                                            Color.White.copy(alpha = 0.08f),
                                        ),
                                        startX = startX,
                                        endX = startX + band,
                                    )
                                    onDrawBehind { drawRect(brush) }
                                },
                        )
                    }
                }
            }
        }
    }
}

// ---- Exact BitChord Canvas Draw Helpers ----

private fun ContentDrawScope.glowGrown(
    layout: TextLayoutResult,
    line: LyricLine,
    positionMs: Long,
    inset: Float,
    peak: Float,
    growth: CharGrowth,
) {
    if (!line.isGrowing(positionMs)) return
    val em = layout.layoutInput.style.fontSize.toPx()
    val length = layout.layoutInput.text.length
    for (word in line.growingWords) {
        if (positionMs < word.startMs || positionMs > word.restsAtMs) continue
        val span = line.wordSpans[word.index]
        val fall = line.wordFall(word.index, positionMs)
        for (char in span.first..minOf(span.last, length - 1)) {
            word.sampleInto(char - span.first, positionMs, growth)
            if (growth.bloom <= 0.01f) continue
            val visualLine = layout.getLineForOffset(char)
            val from = layout.xOn(char, visualLine, inset)
            val to = layout.xOn(char + 1, visualLine, inset)
            if (to <= from) continue
            val dx = growth.shift * em
            val dy = -growth.rise * peak * fall
            val rowTop = layout.getLineTop(visualLine) + inset
            val bottom = layout.getLineBottom(visualLine) + inset
            val overhang = (to - from) * (growth.scale - 1f) / 2f
            clipRect(
                left = from - overhang + dx,
                top = rowTop - peak * GROW_HEADROOM,
                right = to + overhang + dx,
                bottom = bottom,
            ) {
                translate(left = dx, top = dy) {
                    scale(growth.scale, growth.scale, Offset((from + to) / 2f, (rowTop + bottom) / 2f)) {
                        this@glowGrown.drawContent()
                    }
                }
                drawRect(color = Color.White.copy(alpha = growth.bloom), blendMode = BlendMode.DstIn)
            }
        }
    }
}

private fun ContentDrawScope.riseWith(
    layout: TextLayoutResult,
    line: LyricLine,
    positionMs: Long,
    inset: Float,
    peak: Float,
    growth: CharGrowth,
) {
    if (!line.isLifted(positionMs)) {
        drawContent()
        return
    }
    val em = layout.layoutInput.style.fontSize.toPx()
    for (visualLine in 0 until layout.lineCount) {
        val lineStart = layout.getLineStart(visualLine)
        val lineEnd = layout.getLineEnd(visualLine, visibleEnd = true)
        val top = layout.getLineTop(visualLine) + inset
        val bottom = layout.getLineBottom(visualLine) + inset
        var at = lineStart
        var edge = layout.getLineLeft(visualLine) + inset
        for (index in line.words.indices) {
            val span = line.wordSpans[index]
            val start = maxOf(span.first, lineStart)
            val end = minOf(span.last + 1, lineEnd)
            if (start >= end) continue
            val held = line.growingAt(index)?.takeIf { positionMs in it.startMs..it.restsAtMs }
            val lift = line.wordLift(index, positionMs)
            if (held == null && lift <= 0.01f) continue
            val from = layout.xOn(start, visualLine, inset)
            val to = layout.xOn(end, visualLine, inset)
            if (to <= from) continue
            if (start > at) sliceRisen(edge, top, from, bottom, 0f)
            if (held != null) {
                growEach(layout, held, line, positionMs, visualLine, start, end, top, bottom, inset, peak, em, growth)
            } else {
                sliceRisen(from, top - peak, to, bottom, -lift * peak)
            }
            at = end
            edge = to
        }
        if (at < lineEnd) {
            sliceRisen(edge, top, layout.getLineRight(visualLine) + inset, bottom, 0f)
        }
    }
}

private fun ContentDrawScope.growEach(
    layout: TextLayoutResult,
    word: GrowingWord,
    line: LyricLine,
    positionMs: Long,
    visualLine: Int,
    start: Int,
    end: Int,
    top: Float,
    bottom: Float,
    inset: Float,
    peak: Float,
    em: Float,
    growth: CharGrowth,
) {
    val fall = line.wordFall(word.index, positionMs)
    val first = line.wordSpans[word.index].first
    val ceiling = top - peak * GROW_HEADROOM
    val middle = (top + bottom) / 2f
    for (char in start until end) {
        word.sampleInto(char - first, positionMs, growth)
        val from = layout.xOn(char, visualLine, inset)
        val to = layout.xOn(char + 1, visualLine, inset)
        if (to <= from) continue
        val dx = growth.shift * em
        val dy = -growth.rise * peak * fall
        val overhang = (to - from) * (growth.scale - 1f) / 2f
        clipShiftedDown(from - overhang + dx, ceiling, to + overhang + dx, bottom, dy) {
            translate(left = dx) {
                scale(growth.scale, growth.scale, Offset((from + to) / 2f, middle)) {
                    this@growEach.drawContent()
                }
            }
        }
    }
}

private fun DrawScope.clipShiftedDown(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    dy: Float,
    block: DrawScope.() -> Unit,
) {
    clipRect(left = left, top = top, right = right, bottom = bottom) {
        translate(top = dy) { block() }
    }
}

private fun TextLayoutResult.xOn(offset: Int, visualLine: Int, inset: Float): Float {
    val lineStart = getLineStart(visualLine)
    val lineEndVisible = getLineEnd(visualLine, visibleEnd = true)
    val lineLeft = getLineLeft(visualLine) + inset
    val lineRight = getLineRight(visualLine) + inset
    val rtl = getParagraphDirection(lineStart.coerceIn(0, (layoutInput.text.length - 1).coerceAtLeast(0))) ==
        ResolvedTextDirection.Rtl
    return when {
        offset <= lineStart -> if (rtl) lineRight else lineLeft
        offset >= lineEndVisible -> if (rtl) lineLeft else lineRight
        else -> (getHorizontalPosition(offset, usePrimaryDirection = true) + inset).coerceIn(lineLeft, lineRight)
    }
}

private fun ContentDrawScope.sliceRisen(from: Float, top: Float, to: Float, bottom: Float, dy: Float) {
    if (to <= from) return
    clipShiftedDown(from, top, to, bottom, dy) {
        this@sliceRisen.drawContent()
    }
}

private fun horizontalAt(layout: TextLayoutResult, chars: Float, visualLine: Int, spans: List<IntRange>): Float {
    val lineStart = layout.getLineStart(visualLine)
    val lineEndVisible = layout.getLineEnd(visualLine, visibleEnd = true)
    val lineEndAll = layout.getLineEnd(visualLine, visibleEnd = false)
    val word = spans.firstOrNull { chars >= it.first && chars < it.last + 1 }
    if (word != null && word.first >= lineStart && word.last + 1 <= lineEndVisible) {
        val from = layout.xOn(word.first, visualLine, 0f)
        val to = layout.xOn(word.last + 1, visualLine, 0f)
        return from + (to - from) * (chars - word.first) / (word.last + 1 - word.first)
    }
    val index = chars.toInt().coerceIn(lineStart, lineEndAll)
    val here = layout.xOn(index, visualLine, 0f)
    val rawNext = index + 1
    val textLen = layout.layoutInput.text.length
    val spills = layout.getLineForOffset(rawNext.coerceIn(0, textLen)) != visualLine
    val next = if (spills) {
        if (rawNext > lineEndVisible) {
            val rtl = layout.getParagraphDirection(lineStart.coerceIn(0, (textLen - 1).coerceAtLeast(0))) ==
                ResolvedTextDirection.Rtl
            if (rtl) layout.getLineLeft(visualLine) else layout.getLineRight(visualLine)
        } else layout.xOn(rawNext.coerceAtMost(lineEndVisible), visualLine, 0f)
    } else layout.xOn(rawNext, visualLine, 0f)
    return here + (next - here) * (chars - index)
}

private fun ContentDrawScope.sweepTo(
    layout: TextLayoutResult,
    revealedChars: Float,
    spans: List<IntRange>,
    feather: Boolean,
) {
    if (revealedChars <= 0f) return
    val textLen = layout.layoutInput.text.length
    if (revealedChars >= textLen) {
        drawContent()
        return
    }
    val offset = layout.getLineStart(0).coerceIn(0, (textLen - 1).coerceAtLeast(0))
    val rtl = layout.getParagraphDirection(offset) == ResolvedTextDirection.Rtl

    for (visualLine in 0 until layout.lineCount) {
        val lineStart = layout.getLineStart(visualLine)
        val lineEndAll = layout.getLineEnd(visualLine, visibleEnd = false)
        if (revealedChars <= lineStart) return

        val cut = revealedChars < lineEndAll
        val charPos = if (cut) horizontalAt(layout, revealedChars, visualLine, spans)
        else if (rtl) layout.getLineLeft(visualLine) else layout.getLineRight(visualLine)

        val lineLeft = layout.getLineLeft(visualLine)
        val lineRight = layout.getLineRight(visualLine)
        val safeCharPos = charPos.coerceIn(lineLeft, lineRight)
        val featherPx = if (feather && cut) {
            minOf(WIPE_FEATHER.toPx(), if (rtl) lineRight - safeCharPos else safeCharPos - lineLeft)
        } else 0f
        val lead = if (rtl) (safeCharPos - featherPx).coerceAtLeast(lineLeft)
        else (safeCharPos + featherPx).coerceAtMost(lineRight)

        val (clipLeft, clipRight) = if (rtl) lead to lineRight else lineLeft to lead
        if (clipLeft >= clipRight) continue

        val top = layout.getLineTop(visualLine)
        val bottom = layout.getLineBottom(visualLine)
        clipRect(left = clipLeft, top = top, right = clipRight, bottom = bottom) {
            this@sweepTo.drawContent()
        }
        if (featherPx < 0.5f) continue
        clipRect(top = top, bottom = bottom) {
            drawRect(
                brush = Brush.horizontalGradient(
                    0f to Color.White,
                    1f to Color.Transparent,
                    startX = safeCharPos,
                    endX = if (rtl) safeCharPos - featherPx else safeCharPos + featherPx,
                ),
                blendMode = BlendMode.DstIn,
            )
        }
    }
}

private fun isRtl(text: String): Boolean {
    var rtlCount = 0; var ltrCount = 0
    for (ch in text) {
        if (ch.code in 0xFB1D..0xFB4F) return true
        when (Character.getDirectionality(ch)) {
            Character.DIRECTIONALITY_RIGHT_TO_LEFT, Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> rtlCount++
            Character.DIRECTIONALITY_LEFT_TO_RIGHT -> ltrCount++
        }
    }
    return rtlCount > ltrCount
}

private fun alignsRight(text: String, alignEnd: Boolean, laneLocked: Boolean): Boolean =
    if (laneLocked) alignEnd else isRtl(text)
