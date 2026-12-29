package com.music.saturn.ui.onboarding


import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.music.saturn.backend.SaturnAccountStore

private const val LOGIN_URL =
    "https://accounts.google.com/ServiceLogin?ltmpl=music&service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F"
private const val SWITCH_ACCOUNT_URL =
    "https://accounts.google.com/AccountChooser?ltmpl=music&service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F"
private const val ADD_ACCOUNT_URL =
    "https://accounts.google.com/AddSession?ltmpl=music&service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F"

/**
 * Clean in-app sign-in WebView that captures the authenticated `music.youtube.com` cookie
 * (with `SAPISID` / `__Secure-3PAPISID` / `__Secure-1PAPISID`) and hands it back to Saturn.
 *
 * When [switchAccount] is true, opens Google's Account Chooser and waits for the user to
 * actually pick/add an account instead of immediately auto-capturing the existing cookie.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeSignInScreen(
    onSignedIn: (cookieHeader: String) -> Unit,
    onDismiss: () -> Unit,
    switchAccount: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var isLoading by remember { mutableStateOf(true) }
    var captured by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var sawAuthFlow by remember { mutableStateOf(false) }
    var userNavigated by remember { mutableStateOf(false) }
    var initialCookie by remember {
        mutableStateOf(
            if (switchAccount) {
                runCatching { CookieManager.getInstance().getCookie("https://music.youtube.com") }.getOrNull()
            } else null,
        )
    }
    val startUrl = if (switchAccount) SWITCH_ACCOUNT_URL else LOGIN_URL

    fun checkCookiesForUrl(url: String?, isFinish: Boolean) {
        if (captured || url.isNullOrBlank()) return
        val lower = url.lowercase()
        if (lower.contains("accounts.google.com")) {
            sawAuthFlow = true
            return
        }
        val isMusic = lower.contains("music.youtube.com")
        if (!isMusic) return
        val cookieManager = CookieManager.getInstance()
        cookieManager.flush()
        val cookie = cookieManager.getCookie("https://music.youtube.com")
            ?: cookieManager.getCookie("https://www.youtube.com")
        if (!SaturnAccountStore.hasAuthCookie(cookie) || cookie == null) return

        // In switch/add mode, do NOT instantly dismiss on the existing session cookie!
        if (switchAccount) {
            val cookieChanged = !initialCookie.isNullOrBlank() && cookie != initialCookie
            if (!cookieChanged && !(sawAuthFlow && userNavigated && isFinish)) {
                return
            }
        }
        captured = true
        onSignedIn(cookie)
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(role = Role.Button, onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (switchAccount) "Switch or add account" else "Sign in with YouTube Music",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = if (switchAccount) {
                        "Pick an account or sign in to another"
                    } else {
                        "Syncs your taste securely on this device"
                    },
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (switchAccount) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable(role = Role.Button) {
                            userNavigated = true
                            sawAuthFlow = true
                            webViewRef?.loadUrl(ADD_ACCOUNT_URL)
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = "Add new",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        }

        if (isLoading) {
            LinearProgressIndicator(
                color = MaterialTheme.colorScheme.onBackground,
                trackColor = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
            )
        }

        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            factory = { ctx ->
                WebView(ctx).apply {
                    val cm = CookieManager.getInstance()
                    cm.setAcceptCookie(true)
                    cm.setAcceptThirdPartyCookies(this, true)
                    if (switchAccount && initialCookie.isNullOrBlank()) {
                        initialCookie = cm.getCookie("https://music.youtube.com")
                    }
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        userAgentString = settings.userAgentString.replace("; wv", "")
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            if (request?.isForMainFrame == true) {
                                val nextUrl = request.url?.toString().orEmpty()
                                if (nextUrl.contains("accounts.google.com", ignoreCase = true) ||
                                    request.hasGesture()
                                ) {
                                    userNavigated = true
                                }
                            }
                            return false
                        }

                        override fun onPageStarted(
                            view: WebView?,
                            url: String?,
                            favicon: android.graphics.Bitmap?,
                        ) {
                            isLoading = true
                            checkCookiesForUrl(url, isFinish = false)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            isLoading = false
                            checkCookiesForUrl(url, isFinish = true)
                        }
                    }
                    if (switchAccount) {
                        // Existing accounts are safely stored in SaturnAccountStore; clear only the
                        // temporary WebView jar so the new Google account gets its own clean cookie!
                        cm.removeAllCookies {
                            cm.flush()
                            post { loadUrl(LOGIN_URL) }
                        }
                    } else {
                        loadUrl(startUrl)
                    }
                    webViewRef = this
                }
            },
        )
    }
}
