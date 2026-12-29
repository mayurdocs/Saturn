package com.music.saturn.ui.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SwitchAccount
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.data.model.AccountChannel
import com.music.saturn.R
import com.music.saturn.backend.ConnectedAccount
import com.music.saturn.components.SaturnArtwork
import com.music.saturn.components.SaturnBitChordIcons
import com.music.saturn.components.StaggeredEntrance
import com.music.saturn.components.pressScale

/**
 * Apple Music-inspired Account & Profile sheet.
 * Strictly focused on identity, saved Google account switching, adding accounts,
 * and brand/YouTube channel switching.
 */
@Composable
fun ProfileScreen(
    connectedAccount: ConnectedAccount,
    savedAccounts: List<ConnectedAccount>,
    localUserName: String,
    channels: List<AccountChannel>,
    isLoadingChannels: Boolean,
    isSwitchingChannel: Boolean,
    statusMessage: String?,
    onBack: () -> Unit,
    onSwitchAccount: (ConnectedAccount) -> Unit,
    onSwitchChannel: (AccountChannel) -> Unit,
    onAddOrSwitchAccount: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val isDynamic = com.music.saturn.ui.theme.LocalDynamicThemeActive.current
    val groupedBg = when {
        isDynamic -> Color.Transparent
        isDark -> MaterialTheme.colorScheme.background
        else -> Color(0xFFF2F2F7)
    }
    val solidButtonInkBg = if (isDark) MaterialTheme.colorScheme.background else Color(0xFFF2F2F7)
    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainer else Color(0xFFFFFFFF)
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.05f)
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    var pendingSwitchKey by remember(isSwitchingChannel) { mutableStateOf<String?>(null) }

    val displayName = when {
        connectedAccount.isSignedIn && connectedAccount.displayName.isNotBlank() -> connectedAccount.displayName
        connectedAccount.isSignedIn -> "YouTube Music Account"
        localUserName.isNotBlank() -> localUserName
        else -> "Guest Listener"
    }
    val subtitle = when {
        connectedAccount.isSignedIn && connectedAccount.handle.isNotBlank() &&
            !connectedAccount.handle.equals(connectedAccount.resolvedEmail, ignoreCase = true) ->
            connectedAccount.handle
        connectedAccount.isSignedIn && connectedAccount.resolvedEmail.isNotBlank() ->
            connectedAccount.resolvedEmail
        connectedAccount.isSignedIn -> "Connected Account"
        else -> "Not signed in"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(groupedBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Apple Music Account Header: Back · Account · Done
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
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
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = ink,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = "Account",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            if (isSwitchingChannel) {
                Box(
                    modifier = Modifier
                        .size(38.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        color = ink,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else {
                val doneInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .pressScale(doneInteraction, 0.92f)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = doneInteraction,
                            indication = ripple(bounded = true),
                            role = Role.Button,
                            onClick = onBack,
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Done",
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ink,
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
        ) {
            // Apple ID–style Hero Identity Card
            item(key = "profile-hero") {
                StaggeredEntrance(index = 0) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ProfileInsetCard(color = cardBg, borderColor = cardBorder) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 22.dp, vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(92.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = if (connectedAccount.isSignedIn) 2.dp else 1.dp,
                                            color = if (connectedAccount.isSignedIn) {
                                                ink.copy(alpha = if (isDark) 0.28f else 0.16f)
                                            } else {
                                                ink.copy(alpha = 0.10f)
                                            },
                                            shape = CircleShape,
                                        )
                                        .padding(3.dp)
                                        .clip(CircleShape)
                                        .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFE9E9EE)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (connectedAccount.isSignedIn && !connectedAccount.avatarUrl.isNullOrBlank()) {
                                        SaturnArtwork(
                                            artworkRes = R.drawable.art_cosmos,
                                            artworkUrl = connectedAccount.avatarUrl,
                                            contentDescription = displayName,
                                            shape = CircleShape,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = ink.copy(alpha = 0.88f),
                                            modifier = Modifier.size(44.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(16.dp))
                                Text(
                                    text = displayName,
                                    fontSize = 23.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.5).sp,
                                    color = ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = subtitle,
                                    fontSize = 14.sp,
                                    color = muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (connectedAccount.isSignedIn &&
                                    connectedAccount.resolvedEmail.isNotBlank() &&
                                    !subtitle.equals(connectedAccount.resolvedEmail, ignoreCase = true)
                                ) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = connectedAccount.resolvedEmail,
                                        fontSize = 12.5.sp,
                                        color = muted.copy(alpha = 0.78f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (connectedAccount.isSignedIn) {
                                                Color(0xFF30D158).copy(alpha = if (isDark) 0.16f else 0.12f)
                                            } else {
                                                ink.copy(alpha = 0.07f)
                                            },
                                        )
                                        .padding(horizontal = 12.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.5.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (connectedAccount.isSignedIn) Color(0xFF30D158) else muted.copy(alpha = 0.65f),
                                            ),
                                    )
                                    Text(
                                        text = if (connectedAccount.isSignedIn) "YouTube Music Connected" else "Guest Profile",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (connectedAccount.isSignedIn) {
                                            if (isDark) Color(0xFF6FE38B) else Color(0xFF1D8C3B)
                                        } else {
                                            muted
                                        },
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = !statusMessage.isNullOrBlank(),
                            enter = fadeIn(),
                            exit = fadeOut(),
                        ) {
                            Text(
                                text = statusMessage.orEmpty(),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = muted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp, start = 12.dp, end = 12.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(26.dp))
            }

            if (connectedAccount.isSignedIn) {
                // Brand / YouTube Channel Switcher
                item(key = "profile-channels") {
                    StaggeredEntrance(index = 1) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            ProfileSectionHeader("CHANNELS & PROFILES")
                            ProfileInsetCard(color = cardBg, borderColor = cardBorder) {
                                when {
                                    isLoadingChannels && channels.isEmpty() -> {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 20.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                        ) {
                                            CircularProgressIndicator(
                                                color = ink,
                                                trackColor = dividerColor,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Text(
                                                text = "Loading profiles…",
                                                fontSize = 14.sp,
                                                color = muted,
                                            )
                                        }
                                    }
                                    channels.isEmpty() -> {
                                        ProfileIdentityRow(
                                            avatarUrl = connectedAccount.avatarUrl,
                                            name = displayName,
                                            subtitle = connectedAccount.handle.ifBlank { "Primary profile" },
                                            isActive = true,
                                            isSwitching = false,
                                            isDark = isDark,
                                            enabled = false,
                                            onClick = {},
                                        )
                                    }
                                    else -> {
                                        val selectedKey = connectedAccount.selectedChannelKey
                                        val selectedPageId = connectedAccount.selectedChannelPageId
                                        val selectedDsid = connectedAccount.selectedChannelDataSyncId
                                        channels.forEachIndexed { idx, ch ->
                                            val isActive = when {
                                                selectedKey.isNotBlank() -> ch.key == selectedKey
                                                selectedPageId != null || selectedDsid != null ->
                                                    ch.pageId == selectedPageId && ch.dataSyncId == selectedDsid
                                                else -> ch.activeOnWeb
                                            }
                                            ProfileIdentityRow(
                                                avatarUrl = ch.thumbnailUrl,
                                                name = ch.name.ifBlank { "Channel" },
                                                subtitle = ch.subtitle.ifBlank {
                                                    if (isActive) "Active profile" else "Tap to switch profile"
                                                },
                                                isActive = isActive,
                                                isSwitching = isSwitchingChannel && pendingSwitchKey == "ch_${ch.key}",
                                                isDark = isDark,
                                                enabled = !isSwitchingChannel && !isActive,
                                                onClick = {
                                                    pendingSwitchKey = "ch_${ch.key}"
                                                    onSwitchChannel(ch)
                                                },
                                            )
                                            if (idx != channels.lastIndex) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(start = 72.dp),
                                                    thickness = 0.5.dp,
                                                    color = dividerColor,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Switch seamlessly between your primary profile and linked brand channels without signing out.",
                                fontSize = 12.sp,
                                lineHeight = 16.5.sp,
                                color = muted.copy(alpha = 0.85f),
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(26.dp))
                }

                // Multi Google Accounts Switcher (Gmail-only rows with authentic Google G badge)
                item(key = "profile-accounts") {
                    StaggeredEntrance(index = 2) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            ProfileSectionHeader("GOOGLE ACCOUNTS")
                            ProfileInsetCard(color = cardBg, borderColor = cardBorder) {
                                val displayedAccounts = if (savedAccounts.isNotEmpty()) {
                                    savedAccounts.distinctBy { it.accountKey }
                                } else {
                                    listOf(connectedAccount)
                                }
                                displayedAccounts.forEach { acc ->
                                    val isCurrent = acc.accountKey == connectedAccount.accountKey
                                    ProfileGmailRow(
                                        gmail = acc.googleAccountLabel,
                                        isActive = isCurrent,
                                        isSwitching = isSwitchingChannel && pendingSwitchKey == "acc_${acc.accountKey}",
                                        enabled = !isSwitchingChannel && !isCurrent,
                                        onClick = {
                                            pendingSwitchKey = "acc_${acc.accountKey}"
                                            onSwitchAccount(acc)
                                        },
                                    )
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 66.dp),
                                        thickness = 0.5.dp,
                                        color = dividerColor,
                                    )
                                }
                                ProfileActionRow(
                                    icon = Icons.Rounded.Add,
                                    title = "Add Google Account",
                                    subtitle = "Sign in to switch between multiple Gmails",
                                    isDark = isDark,
                                    onClick = onAddOrSwitchAccount,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                }

                // Separated iOS-style destructive Sign Out card
                item(key = "profile-signout") {
                    val displayedCount = if (savedAccounts.isNotEmpty()) savedAccounts.size else 1
                    StaggeredEntrance(index = 3) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            ProfileInsetCard(color = cardBg, borderColor = cardBorder) {
                                ProfileActionRow(
                                    icon = Icons.AutoMirrored.Rounded.Logout,
                                    title = "Sign Out",
                                    subtitle = if (displayedCount > 1) {
                                        "Remove active account & switch to another saved account"
                                    } else {
                                        "Disconnect and return to Guest profile"
                                    },
                                    titleColor = Color(0xFFFF453A),
                                    badgeBg = Color(0xFFFF453A).copy(alpha = if (isDark) 0.16f else 0.10f),
                                    isDark = isDark,
                                    showChevron = false,
                                    onClick = onSignOut,
                                )
                            }
                        }
                    }
                }
            } else {
                // Guest State: Apple Music–grade Sign In card + benefits
                item(key = "profile-guest-signin") {
                    StaggeredEntrance(index = 1) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            ProfileSectionHeader("CONNECT ACCOUNT")
                            ProfileInsetCard(color = cardBg, borderColor = cardBorder) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = 20.dp),
                                ) {
                                    Text(
                                        text = "Sign In with YouTube Music",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.3).sp,
                                        color = ink,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Personalize your Home feed, sync liked songs and playlists, and switch seamlessly between multiple accounts.",
                                        fontSize = 13.5.sp,
                                        lineHeight = 19.sp,
                                        color = muted,
                                    )
                                    Spacer(Modifier.height(18.dp))
                                    val signInInteraction = remember { MutableInteractionSource() }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .pressScale(signInInteraction, 0.97f)
                                            .clip(CircleShape)
                                            .background(ink)
                                            .clickable(
                                                interactionSource = signInInteraction,
                                                indication = ripple(),
                                                role = Role.Button,
                                                onClick = onAddOrSwitchAccount,
                                            ),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AccountCircle,
                                            contentDescription = null,
                                            tint = solidButtonInkBg,
                                            modifier = Modifier.size(19.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Sign In",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = solidButtonInkBg,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                }

                item(key = "profile-guest-benefits") {
                    StaggeredEntrance(index = 2) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            ProfileSectionHeader("WHAT YOU GET")
                            ProfileInsetCard(color = cardBg, borderColor = cardBorder) {
                                ProfileBenefitRow(
                                    icon = Icons.Rounded.AutoAwesome,
                                    title = "Personalized Recommendations",
                                    subtitle = "Your YouTube Music Home feed adapts to what you play",
                                    isDark = isDark,
                                )
                                HorizontalDivider(modifier = Modifier.padding(start = 58.dp), thickness = 0.5.dp, color = dividerColor)
                                ProfileBenefitRow(
                                    icon = Icons.Rounded.LibraryMusic,
                                    title = "Synced Library",
                                    subtitle = "Access your liked songs, playlists & listening history",
                                    isDark = isDark,
                                )
                                HorizontalDivider(modifier = Modifier.padding(start = 58.dp), thickness = 0.5.dp, color = dividerColor)
                                ProfileBenefitRow(
                                    icon = Icons.Rounded.SwitchAccount,
                                    title = "Multi-Account & Brand Channels",
                                    subtitle = "Add multiple Google accounts and switch in one tap",
                                    isDark = isDark,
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
private fun ProfileSectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.6.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun ProfileInsetCard(
    color: Color,
    borderColor: Color,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(color)
            .border(0.6.dp, borderColor, RoundedCornerShape(18.dp)),
        content = content,
    )
}

@Composable
private fun ProfileIdentityRow(
    avatarUrl: String?,
    name: String,
    subtitle: String,
    isActive: Boolean,
    isSwitching: Boolean,
    isDark: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction, 0.985f)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = ripple(),
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFE9E9EE))
                .border(
                    width = if (isActive) 1.8.dp else 0.6.dp,
                    color = if (isActive) ink else ink.copy(alpha = 0.14f),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (!avatarUrl.isNullOrBlank()) {
                SaturnArtwork(
                    artworkRes = R.drawable.art_cosmos,
                    artworkUrl = avatarUrl,
                    contentDescription = name,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = ink.copy(alpha = 0.85f),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                fontSize = 15.5.sp,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                fontSize = 12.5.sp,
                color = muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        when {
            isSwitching -> CircularProgressIndicator(
                color = ink,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp),
            )
            isActive -> Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Active",
                tint = ink,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

@Composable
private fun ProfileIconBadge(
    icon: ImageVector,
    isDark: Boolean,
    tint: Color = MaterialTheme.colorScheme.onBackground,
    backgroundColor: Color? = null,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(
                backgroundColor
                    ?: if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun ProfileActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDark: Boolean,
    titleColor: Color = MaterialTheme.colorScheme.onBackground,
    badgeBg: Color? = null,
    showChevron: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction, 0.985f)
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProfileIconBadge(icon = icon, isDark = isDark, tint = titleColor, backgroundColor = badgeBg)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                color = titleColor,
            )
            Text(
                text = subtitle,
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (showChevron) {
            Icon(
                imageVector = SaturnBitChordIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun ProfileGmailRow(
    gmail: String,
    isActive: Boolean,
    isSwitching: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction, 0.985f)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = ripple(),
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(
                    width = if (isActive) 1.5.dp else 0.5.dp,
                    color = if (isActive) ink else Color.Black.copy(alpha = 0.10f),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = GoogleGIcon,
                contentDescription = "Google",
                tint = Color.Unspecified,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Text(
            text = gmail,
            fontSize = 15.sp,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        when {
            isSwitching -> CircularProgressIndicator(
                color = ink,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp),
            )
            isActive -> Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Active Google account",
                tint = ink,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private val GoogleGIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "GoogleG",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        // Blue
        path(fill = SolidColor(Color(0xFF4285F4))) {
            moveTo(22.56f, 12.25f)
            curveTo(22.56f, 11.47f, 22.49f, 10.72f, 22.36f, 10f)
            horizontalLineTo(12f)
            verticalLineTo(14.26f)
            horizontalLineTo(17.92f)
            curveTo(17.66f, 15.63f, 16.88f, 16.79f, 15.71f, 17.57f)
            verticalLineTo(20.34f)
            horizontalLineTo(19.28f)
            curveTo(21.36f, 18.42f, 22.56f, 15.6f, 22.56f, 12.25f)
            close()
        }
        // Green
        path(fill = SolidColor(Color(0xFF34A853))) {
            moveTo(12f, 23f)
            curveTo(14.97f, 23f, 17.46f, 22.02f, 19.28f, 20.34f)
            lineTo(15.71f, 17.57f)
            curveTo(14.73f, 18.23f, 13.48f, 18.63f, 12f, 18.63f)
            curveTo(9.14f, 18.63f, 6.71f, 16.7f, 5.84f, 14.1f)
            horizontalLineTo(2.18f)
            verticalLineTo(16.94f)
            curveTo(3.99f, 20.53f, 7.7f, 23f, 12f, 23f)
            close()
        }
        // Yellow
        path(fill = SolidColor(Color(0xFFFBBC05))) {
            moveTo(5.84f, 14.09f)
            curveTo(5.62f, 13.43f, 5.49f, 12.73f, 5.49f, 12f)
            curveTo(5.49f, 11.27f, 5.62f, 10.57f, 5.84f, 9.91f)
            verticalLineTo(7.07f)
            horizontalLineTo(2.18f)
            curveTo(1.43f, 8.55f, 1f, 10.22f, 1f, 12f)
            curveTo(1f, 13.78f, 1.43f, 15.45f, 2.18f, 16.93f)
            lineTo(5.84f, 14.09f)
            close()
        }
        // Red
        path(fill = SolidColor(Color(0xFFEA4335))) {
            moveTo(12f, 5.38f)
            curveTo(13.62f, 5.38f, 15.06f, 5.94f, 16.21f, 7.02f)
            lineTo(19.36f, 3.87f)
            curveTo(17.45f, 2.09f, 14.97f, 1f, 12f, 1f)
            curveTo(7.7f, 1f, 3.99f, 3.47f, 2.18f, 7.07f)
            lineTo(5.84f, 9.91f)
            curveTo(6.71f, 7.31f, 9.14f, 5.38f, 12f, 5.38f)
            close()
        }
    }.build()
}

@Composable
private fun ProfileBenefitRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDark: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProfileIconBadge(icon = icon, isDark = isDark)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = subtitle,
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
