package com.music.saturn.ui.onboarding


import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.saturn.R
import com.music.saturn.backend.ConnectedAccount
import com.music.saturn.backend.UserProfile
import com.music.saturn.components.SaturnArtwork
import com.music.saturn.components.SaturnBitChordIcons
import com.music.saturn.components.pressScale
import com.music.saturn.domain.model.Artist
import kotlinx.coroutines.delay

private data class VibeOption(val label: String, val icon: ImageVector)

private val VIBE_OPTIONS = listOf(
    VibeOption("Chill", Icons.Rounded.Spa),
    VibeOption("Energetic", Icons.Rounded.Bolt),
    VibeOption("Focus", Icons.Rounded.Psychology),
    VibeOption("Workout", Icons.Rounded.FitnessCenter),
    VibeOption("Late Night", Icons.Rounded.Bedtime),
    VibeOption("Feel Good", Icons.Rounded.AutoAwesome),
    VibeOption("Party", Icons.Rounded.Celebration),
    VibeOption("Romantic", Icons.Rounded.Favorite),
    VibeOption("Driving", Icons.Rounded.DirectionsCar),
    VibeOption("Acoustic", Icons.Rounded.Headphones),
)

private val GENRE_OPTIONS = listOf(
    "Pop", "Hip-Hop", "Indie", "Rock", "R&B", "Electronic",
    "Lo-Fi", "Classical", "Jazz", "Devotional", "Soundtracks", "Afrobeats",
)

private val LANGUAGE_OPTIONS = listOf(
    "Hindi", "English", "Punjabi", "Tamil", "Telugu",
    "Marathi", "Bengali", "K-Pop", "Spanish", "Japanese",
)

private const val TOTAL_STEPS = 5

@Composable
fun OnboardingScreen(
    initialProfile: UserProfile,
    connectedAccount: ConnectedAccount,
    onSearchArtists: suspend (String) -> List<Artist>,
    onLoadStarterArtists: suspend (String) -> List<Artist>,
    onOpenSignIn: () -> Unit,
    onFinish: (
        name: String,
        moods: List<String>,
        genres: List<String>,
        languages: List<String>,
        artists: List<Artist>,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val bg = MaterialTheme.colorScheme.background
    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainer else Color(0xFFF5F5F8)
    val elevatedBg = if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh else Color(0xFFECECF1)
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current

    var step by remember { mutableIntStateOf(0) }
    var direction by remember { mutableIntStateOf(1) }

    var name by remember { mutableStateOf(initialProfile.name) }
    val selectedMoods = remember { mutableStateListOf<String>().apply { addAll(initialProfile.favoriteMoods) } }
    val selectedGenres = remember { mutableStateListOf<String>().apply { addAll(initialProfile.favoriteGenres) } }
    val selectedLanguages = remember { mutableStateListOf<String>().apply { addAll(initialProfile.favoriteLanguages) } }
    val selectedArtists = remember { mutableStateListOf<Artist>() }

    var artistQuery by remember { mutableStateOf("") }
    var artistPool by remember { mutableStateOf<List<Artist>>(emptyList()) }
    var artistsLoading by remember { mutableStateOf(false) }

    // Fetch live starter artists tailored to user's chosen language/genre when entering Step 3.
    LaunchedEffect(step, selectedLanguages.size, selectedGenres.size) {
        if (step == 3 && artistQuery.isBlank() && artistPool.isEmpty()) {
            artistsLoading = true
            val seedHint = listOfNotNull(
                selectedLanguages.firstOrNull(),
                selectedGenres.firstOrNull(),
            ).joinToString(" ").ifBlank { "popular music" }
            artistPool = runCatching { onLoadStarterArtists(seedHint) }.getOrDefault(emptyList())
            artistsLoading = false
        }
    }

    LaunchedEffect(artistQuery) {
        val trimmed = artistQuery.trim()
        if (step != 3) return@LaunchedEffect
        if (trimmed.isEmpty()) return@LaunchedEffect
        delay(260)
        artistsLoading = true
        artistPool = runCatching { onSearchArtists(trimmed) }.getOrDefault(emptyList())
        artistsLoading = false
    }

    fun goNext() {
        focusManager.clearFocus()
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (step < TOTAL_STEPS - 1) {
            direction = 1
            step++
        } else {
            onFinish(
                name,
                selectedMoods.toList(),
                selectedGenres.toList(),
                selectedLanguages.toList(),
                selectedArtists.toList(),
            )
        }
    }

    fun goBack() {
        focusManager.clearFocus()
        if (step > 0) {
            direction = -1
            step--
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        // Top header: Back button + smooth pill step indicators + Skip button.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (step > 0) {
                val backInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .pressScale(backInteraction, 0.90f)
                        .clip(CircleShape)
                        .background(elevatedBg)
                        .clickable(
                            interactionSource = backInteraction,
                            indication = ripple(bounded = true),
                            role = Role.Button,
                            onClick = ::goBack,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = ink,
                        modifier = Modifier.size(19.dp),
                    )
                }
            } else {
                Spacer(Modifier.size(38.dp))
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(TOTAL_STEPS) { idx ->
                    val active = idx == step
                    val done = idx < step
                    val w by animateDpAsState(
                        targetValue = if (active) 24.dp else 7.dp,
                        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
                        label = "onbDotW",
                    )
                    Box(
                        modifier = Modifier
                            .width(w)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    active || done -> ink
                                    else -> ink.copy(alpha = 0.16f)
                                }
                            ),
                    )
                }
            }

            if (step < TOTAL_STEPS - 1) {
                Text(
                    text = "Skip",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = muted,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { goNext() }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
            } else {
                Spacer(Modifier.width(42.dp))
            }
        }

        // Animated card deck body.
        AnimatedContent(
            targetState = step,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            transitionSpec = {
                val enterOffset = if (direction >= 0) { full: Int -> full / 5 } else { full: Int -> -full / 5 }
                val exitOffset = if (direction >= 0) { full: Int -> -full / 5 } else { full: Int -> full / 5 }
                (slideInHorizontally(tween(320), enterOffset) +
                    fadeIn(tween(240)) +
                    scaleIn(tween(320), initialScale = 0.96f)) togetherWith
                    (slideOutHorizontally(tween(260), exitOffset) + fadeOut(tween(180)))
            },
            label = "onbCardDeck",
        ) { currentStep ->
            when (currentStep) {
                0 -> WelcomeNameCard(
                    name = name,
                    isDark = isDark,
                    cardBg = cardBg,
                    elevatedBg = elevatedBg,
                    onNameChange = { name = it },
                    onDone = ::goNext,
                )

                1 -> VibesCard(
                    name = name,
                    selected = selectedMoods,
                    isDark = isDark,
                    cardBg = cardBg,
                    onToggle = { vibe ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (vibe in selectedMoods) selectedMoods.remove(vibe) else selectedMoods.add(vibe)
                    },
                )

                2 -> GenresLanguagesCard(
                    selectedGenres = selectedGenres,
                    selectedLanguages = selectedLanguages,
                    isDark = isDark,
                    cardBg = cardBg,
                    onToggleGenre = { g ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (g in selectedGenres) selectedGenres.remove(g) else selectedGenres.add(g)
                    },
                    onToggleLanguage = { l ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (l in selectedLanguages) selectedLanguages.remove(l) else selectedLanguages.add(l)
                    },
                )

                3 -> FavoriteArtistsCard(
                    query = artistQuery,
                    artists = artistPool,
                    selectedArtists = selectedArtists,
                    isLoading = artistsLoading,
                    isDark = isDark,
                    elevatedBg = elevatedBg,
                    onQueryChange = { artistQuery = it },
                    onToggleArtist = { artist ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val existing = selectedArtists.indexOfFirst { it.id == artist.id }
                        if (existing >= 0) selectedArtists.removeAt(existing) else selectedArtists.add(artist)
                    },
                )

                else -> AccountSignInCard(
                    name = name,
                    account = connectedAccount,
                    artistCount = selectedArtists.size,
                    moodCount = selectedMoods.size,
                    isDark = isDark,
                    cardBg = cardBg,
                    onOpenSignIn = onOpenSignIn,
                )
            }
        }

        // Bottom primary action pill.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val primaryLabel = when (step) {
                0 -> "Continue"
                1 -> if (selectedMoods.isEmpty()) "Continue" else "Continue (${selectedMoods.size})"
                2 -> {
                    val total = selectedGenres.size + selectedLanguages.size
                    if (total == 0) "Continue" else "Continue ($total)"
                }
                3 -> if (selectedArtists.isEmpty()) "Skip for now" else "Continue (${selectedArtists.size} selected)"
                else -> "Start Listening"
            }
            val primaryInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .pressScale(primaryInteraction, 0.96f)
                    .clip(CircleShape)
                    .background(ink)
                    .clickable(
                        interactionSource = primaryInteraction,
                        indication = ripple(),
                        role = Role.Button,
                        onClick = ::goNext,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = primaryLabel,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = bg,
                )
            }
        }
    }
}

@Composable
private fun WelcomeNameCard(
    name: String,
    isDark: Boolean,
    cardBg: Color,
    elevatedBg: Color,
    onNameChange: (String) -> Unit,
    onDone: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(cardBg)
                .border(0.8.dp, ink.copy(alpha = 0.10f), RoundedCornerShape(26.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.mipmap.ic_launcher_foreground),
                contentDescription = "Saturn",
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(ink),
                modifier = Modifier.requiredSize(148.dp),
            )
        }
        Spacer(Modifier.height(28.dp))
        Text(
            text = "Welcome to Saturn",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.8).sp,
            color = ink,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "A few quick picks help Saturn's brain craft mixes and radio made strictly for you.",
            fontSize = 15.sp,
            lineHeight = 22.sp,
            color = muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        Spacer(Modifier.height(34.dp))

        // Sleek elevated card holding the name input.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(cardBg)
                .border(0.8.dp, ink.copy(alpha = if (isDark) 0.10f else 0.06f), RoundedCornerShape(22.dp))
                .padding(20.dp),
        ) {
            Text(
                text = "WHAT SHOULD WE CALL YOU?",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                color = muted,
            )
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(elevatedBg)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                BasicTextField(
                    value = name,
                    onValueChange = { if (it.length <= 32) onNameChange(it) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        color = ink,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    cursorBrush = SolidColor(ink),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { onDone() }),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        Box {
                            if (name.isEmpty()) {
                                Text(
                                    text = "Your name",
                                    fontSize = 17.sp,
                                    color = muted.copy(alpha = 0.65f),
                                )
                            }
                            inner()
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun VibesCard(
    name: String,
    selected: List<String>,
    isDark: Boolean,
    cardBg: Color,
    onToggle: (String) -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val bg = MaterialTheme.colorScheme.background
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val greeting = if (name.isNotBlank()) "Hey ${name.trim()}, what's your vibe?" else "What's your vibe?"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Text(
            text = greeting,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
            lineHeight = 34.sp,
            color = ink,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Choose the moods you reach for most often.",
            fontSize = 14.5.sp,
            color = muted,
        )
        Spacer(Modifier.height(22.dp))

        Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
            VIBE_OPTIONS.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                    pair.forEach { option ->
                        val isSelected = option.label in selected
                        val interaction = remember { MutableInteractionSource() }
                        val fill by animateColorAsState(
                            targetValue = if (isSelected) ink else cardBg,
                            animationSpec = spring(stiffness = 460f),
                            label = "vibeFill",
                        )
                        val fg by animateColorAsState(
                            targetValue = if (isSelected) bg else ink,
                            animationSpec = spring(stiffness = 460f),
                            label = "vibeFg",
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(64.dp)
                                .pressScale(interaction, 0.94f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(fill)
                                .border(
                                    width = 0.8.dp,
                                    color = if (isSelected) Color.Transparent else ink.copy(alpha = if (isDark) 0.10f else 0.06f),
                                    shape = RoundedCornerShape(18.dp),
                                )
                                .clickable(
                                    interactionSource = interaction,
                                    indication = ripple(),
                                    role = Role.Checkbox,
                                ) { onToggle(option.label) }
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = option.icon,
                                contentDescription = null,
                                tint = fg,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = option.label,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = fg,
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GenresLanguagesCard(
    selectedGenres: List<String>,
    selectedLanguages: List<String>,
    isDark: Boolean,
    cardBg: Color,
    onToggleGenre: (String) -> Unit,
    onToggleLanguage: (String) -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Text(
            text = "Pick your sound",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
            color = ink,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Select genres and languages so your Home feed starts strong.",
            fontSize = 14.5.sp,
            color = muted,
        )
        Spacer(Modifier.height(22.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(cardBg)
                .padding(18.dp),
        ) {
            Text(
                text = "LANGUAGES",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                color = muted,
            )
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                LANGUAGE_OPTIONS.forEach { lang ->
                    OnboardingPill(
                        label = lang,
                        selected = lang in selectedLanguages,
                        isDark = isDark,
                        onClick = { onToggleLanguage(lang) },
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(cardBg)
                .padding(18.dp),
        ) {
            Text(
                text = "GENRES",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                color = muted,
            )
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                GENRE_OPTIONS.forEach { genre ->
                    OnboardingPill(
                        label = genre,
                        selected = genre in selectedGenres,
                        isDark = isDark,
                        onClick = { onToggleGenre(genre) },
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingPill(
    label: String,
    selected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val bg = MaterialTheme.colorScheme.background
    val idleBg = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
    val fill by animateColorAsState(if (selected) ink else idleBg, spring(stiffness = 460f), label = "pillFill")
    val fg by animateColorAsState(if (selected) bg else ink, spring(stiffness = 460f), label = "pillFg")
    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .height(38.dp)
            .pressScale(interaction, 0.92f)
            .clip(CircleShape)
            .background(fill)
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Checkbox,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 13.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
        )
    }
}

@Composable
private fun FavoriteArtistsCard(
    query: String,
    artists: List<Artist>,
    selectedArtists: List<Artist>,
    isLoading: Boolean,
    isDark: Boolean,
    elevatedBg: Color,
    onQueryChange: (String) -> Unit,
    onToggleArtist: (Artist) -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val bg = MaterialTheme.colorScheme.background
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Text(
            text = "Pick your artists",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
            color = ink,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Choose artists you love to immediately train your mix.",
            fontSize = 14.sp,
            color = muted,
        )
        Spacer(Modifier.height(14.dp))

        // Search input for live artist discovery.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(elevatedBg)
                .padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = SaturnBitChordIcons.SearchOutline,
                contentDescription = null,
                tint = muted,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(9.dp))
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = ink, fontSize = 15.sp),
                cursorBrush = SolidColor(ink),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box {
                        if (query.isEmpty()) {
                            Text(
                                text = "Search artists…",
                                fontSize = 15.sp,
                                color = muted.copy(alpha = 0.7f),
                            )
                        }
                        inner()
                    }
                },
            )
            if (query.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear",
                    tint = muted,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .clickable { onQueryChange("") },
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        val displayArtists = remember(artists, selectedArtists) {
            (selectedArtists + artists).distinctBy { it.id }
        }

        if (isLoading && displayArtists.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = ink, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(items = displayArtists, key = { it.id }) { artist ->
                    val isSelected = selectedArtists.any { it.id == artist.id }
                    val interaction = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .pressScale(interaction, 0.92f)
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                role = Role.Checkbox,
                            ) { onToggleArtist(artist) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            SaturnArtwork(
                                artworkRes = artist.artworkRes,
                                artworkUrl = artist.artworkUrl,
                                contentDescription = artist.name,
                                shape = CircleShape,
                                artworkPx = CARD_ART_PX,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .border(
                                        width = if (isSelected) 3.dp else 0.5.dp,
                                        color = if (isSelected) ink else ink.copy(alpha = if (isDark) 0.14f else 0.08f),
                                        shape = CircleShape,
                                    ),
                            )
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(ink)
                                        .border(2.dp, bg, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = SaturnBitChordIcons.Check,
                                        contentDescription = "Selected",
                                        tint = bg,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(7.dp))
                        Text(
                            text = artist.name,
                            fontSize = 12.5.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountSignInCard(
    name: String,
    account: ConnectedAccount,
    artistCount: Int,
    moodCount: Int,
    isDark: Boolean,
    cardBg: Color,
    onOpenSignIn: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val bg = MaterialTheme.colorScheme.background
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = if (name.isNotBlank()) "You're almost set, ${name.trim()}" else "Make Saturn even smarter",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
            color = ink,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Connect YouTube Music optionally so Saturn stays fast, light, and deeply personal.",
            fontSize = 14.5.sp,
            lineHeight = 21.sp,
            color = muted,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(24.dp))

        // Summary badge card showing what Saturn already learned.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(cardBg)
                .border(0.8.dp, ink.copy(alpha = if (isDark) 0.10f else 0.06f), RoundedCornerShape(24.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PerkRow(
                icon = Icons.Rounded.Sync,
                title = "Instant Taste Sync",
                subtitle = "Brings your likes and listening history straight into Saturn's brain.",
            )
            PerkRow(
                icon = Icons.Rounded.Speed,
                title = "Lighter & Faster",
                subtitle = "Personalized shelves load immediately with zero cold-start guessing.",
            )
            PerkRow(
                icon = Icons.Rounded.VerifiedUser,
                title = "Private on Your Device",
                subtitle = "Your session stays stored locally — sign out anytime in Settings.",
            )

            if (artistCount > 0 || moodCount > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ink.copy(alpha = 0.06f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = buildString {
                            append("Brain seeded with ")
                            val parts = mutableListOf<String>()
                            if (artistCount > 0) parts += "$artistCount artist${if (artistCount == 1) "" else "s"}"
                            if (moodCount > 0) parts += "$moodCount mood${if (moodCount == 1) "" else "s"}"
                            append(parts.joinToString(" · "))
                        },
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = ink,
                    )
                }
            }

            if (account.isSignedIn) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(ink.copy(alpha = 0.08f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!account.avatarUrl.isNullOrBlank()) {
                        SaturnArtwork(
                            artworkRes = R.drawable.art_cosmos,
                            artworkUrl = account.avatarUrl,
                            contentDescription = account.displayName,
                            shape = CircleShape,
                            modifier = Modifier.size(38.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = account.displayName.ifBlank { "Connected" },
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ink,
                        )
                        Text(
                            text = "YouTube Music connected",
                            fontSize = 12.sp,
                            color = muted,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(ink),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = SaturnBitChordIcons.Check,
                            contentDescription = "Connected",
                            tint = bg,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            } else {
                val signInInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .pressScale(signInInteraction, 0.96f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ink.copy(alpha = if (isDark) 0.14f else 0.09f))
                        .border(0.8.dp, ink.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
                        .clickable(
                            interactionSource = signInInteraction,
                            indication = ripple(),
                            role = Role.Button,
                            onClick = onOpenSignIn,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Sign in with YouTube Music",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ink,
                    )
                }
            }
        }
    }
}

@Composable
private fun PerkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ink.copy(alpha = 0.09f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = ink,
            )
            Text(
                text = subtitle,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                color = muted,
            )
        }
    }
}
