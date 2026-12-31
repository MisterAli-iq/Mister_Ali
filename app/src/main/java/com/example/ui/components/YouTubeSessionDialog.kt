package com.example.ui.components

import android.annotation.SuppressLint
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.remote.MediaStreamResolver
import com.example.data.remote.YouTubeCaptionsRepository
import kotlinx.coroutines.delay

private const val YOUTUBE_SIGNIN_URL =
    "https://accounts.google.com/ServiceLogin?service=youtube&uilel=3&passive=true&continue=https%3A%2F%2Fm.youtube.com%2Fsignin%3Faction_handle_signin%3Dtrue%26app%3Dm%26hl%3Dar%26next%3Dhttps%253A%252F%252Fm.youtube.com%252F&hl=ar"

/**
 * Optional in-app YouTube session login dialog.
 * Stores standard Android WebView session cookies so [MediaStreamResolver] and
 * [HeadlessWebStreamExtractor] automatically attach authenticated headers (`Cookie` + `SAPISIDHASH`)
 * on restricted, age-gated, or VPN/anti-bot flagged networks.
 *
 * Strictly guarded by [isWebViewRendererSafeToLaunch] so headless/emulator test environments never
 * instantiate a native Chromium WebView renderer.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeSessionSignInDialog(
    onSessionChanged: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val webViewAllowed = remember { isWebViewRendererSafeToLaunch() }
    var isConnected by remember {
        mutableStateOf(
            if (webViewAllowed) {
                HeadlessWebStreamExtractor.markCookieStoreActive(true)
                HeadlessWebStreamExtractor.hasSignedInYouTubeSession(allowColdInit = true)
            } else false
        )
    }
    var loadProgress by remember { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    // Poll cookie state while dialog is open so connection flips to "متصل" immediately after login
    LaunchedEffect(webViewAllowed) {
        if (!webViewAllowed) return@LaunchedEffect
        while (true) {
            val signedIn = HeadlessWebStreamExtractor.hasSignedInYouTubeSession(allowColdInit = true)
            if (signedIn != isConnected) {
                isConnected = signedIn
                if (signedIn) {
                    runCatching { CookieManager.getInstance().flush() }
                    MediaStreamResolver.clearStreamCache()
                    YouTubeCaptionsRepository.clearCache()
                    onSessionChanged(true)
                }
            }
            delay(1_200L)
        }
    }

    DisposableEffect(webViewAllowed) {
        onDispose {
            if (webViewAllowed) {
                runCatching { CookieManager.getInstance().flush() }
            }
            runCatching {
                webViewRef?.apply {
                    stopLoading()
                    destroy()
                }
            }
            webViewRef = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .testTag("youtube_session_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (isConnected) Icons.Rounded.CheckCircle else Icons.Rounded.Security,
                            contentDescription = null,
                            tint = if (isConnected) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(26.dp)
                        )
                        Column {
                            Text(
                                text = "جلسة يوتيوب (اختياري)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = if (isConnected) {
                                    "الجلسة متصلة ونشطة — تحسين التشغيل والتنزيل مفعّل"
                                } else {
                                    "سجّل الدخول لتجاوز قيود العمر أو حظر الـ VPN والشبكة"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("youtube_session_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "إغلاق"
                        )
                    }
                }

                if (webViewAllowed && loadProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    HorizontalDivider()
                }

                // Body
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (!webViewAllowed) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "متصفح تسجيل الدخول غير متاح على هذا المحاكي",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "على هاتفك الفعلي، تتيح هذه النافذة تسجيل الدخول الآمن ليوتيوب لحفظ الجلسة محلياً وتحسين التشغيل والتنزيل عند استخدام VPN أو مقاطع مقيّدة.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    setLayerType(View.LAYER_TYPE_HARDWARE, null)
                                    val cm = CookieManager.getInstance()
                                    cm.setAcceptCookie(true)
                                    cm.setAcceptThirdPartyCookies(this, true)
                                    settings.apply {
                                        javaScriptEnabled = true
                                        domStorageEnabled = true
                                        databaseEnabled = true
                                        useWideViewPort = true
                                        loadWithOverviewMode = true
                                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                        // Strip Android WebView "; wv" token so Google Sign-In allows login cleanly
                                        val ua = userAgentString.orEmpty()
                                        if (ua.contains("; wv)")) {
                                            userAgentString = ua.replace("; wv)", ")")
                                        }
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            safeBrowsingEnabled = true
                                        }
                                    }
                                    webChromeClient = object : WebChromeClient() {
                                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                            loadProgress = newProgress
                                        }
                                    }
                                    webViewClient = object : WebViewClient() {
                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            super.onPageFinished(view, url)
                                            runCatching { CookieManager.getInstance().flush() }
                                            val signedIn = HeadlessWebStreamExtractor.hasSignedInYouTubeSession()
                                            if (signedIn != isConnected) {
                                                isConnected = signedIn
                                                if (signedIn) {
                                                    MediaStreamResolver.clearStreamCache()
                                                    YouTubeCaptionsRepository.clearCache()
                                                    onSessionChanged(true)
                                                }
                                            }
                                        }
                                    }
                                    webViewRef = this
                                    loadUrl(if (isConnected) "https://m.youtube.com/" else YOUTUBE_SIGNIN_URL)
                                }
                            }
                        )
                    }
                }

                HorizontalDivider()

                // Footer actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            HeadlessWebStreamExtractor.clearYouTubeSessionCookies {
                                isConnected = false
                                MediaStreamResolver.clearStreamCache()
                                YouTubeCaptionsRepository.clearCache()
                                onSessionChanged(false)
                            }
                        },
                        enabled = isConnected,
                        modifier = Modifier.testTag("youtube_session_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("مسح الجلسة")
                    }

                    Button(
                        onClick = {
                            if (webViewAllowed) {
                                runCatching { CookieManager.getInstance().flush() }
                            }
                            val signedIn = HeadlessWebStreamExtractor.hasSignedInYouTubeSession(allowColdInit = webViewAllowed)
                            onSessionChanged(signedIn)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("youtube_session_done_button")
                    ) {
                        Text(if (isConnected) "تم الاتصال" else "إغلاق", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
