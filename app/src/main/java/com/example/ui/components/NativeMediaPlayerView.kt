package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import coil.compose.AsyncImage
import com.example.R
import com.example.data.remote.MediaStreamResolver
import com.example.media.PairedAudioRegistry
import com.example.media.PlaybackHeaderRegistry
import com.example.ui.theme.YouTubeGold
import com.example.ui.theme.YouTubeRed
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

private const val PLAYER_TAG = "NativeMediaPlayerView"
private const val SNIFFER_TIMEOUT_MS = 9_500L

private fun emptySnifferResponse(): WebResourceResponse =
    WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

internal fun shouldBlockSnifferSubresource(url: String): Boolean {
    val lower = url.trim().lowercase()
    if (lower.isBlank() || MediaStreamResolver.isDirectMediaUri(lower)) return false
    if (lower.contains("doubleclick.net") ||
        lower.contains("googlesyndication.com") ||
        lower.contains("google-analytics.com") ||
        lower.contains("googletagmanager.com") ||
        lower.contains("googleadservices.com") ||
        lower.contains("play.google.com/log") ||
        lower.contains("/youtubei/v1/log_event") ||
        lower.contains("youtube.com/ptracking") ||
        lower.contains("youtube.com/api/stats/")
    ) {
        return true
    }
    val path = lower.substringBefore("?").substringBefore("#")
    return path.endsWith(".png") ||
        path.endsWith(".jpg") ||
        path.endsWith(".jpeg") ||
        path.endsWith(".webp") ||
        path.endsWith(".gif") ||
        path.endsWith(".svg") ||
        path.endsWith(".ico") ||
        path.endsWith(".woff") ||
        path.endsWith(".woff2") ||
        path.endsWith(".ttf") ||
        path.endsWith(".otf") ||
        path.endsWith(".eot")
}

private val webViewRendererCrashed = AtomicBoolean(false)

internal fun markWebViewRendererCrashed() {
    webViewRendererCrashed.set(true)
}

internal fun resetWebViewRendererHealthForTest() {
    webViewRendererCrashed.set(false)
}

/**
 * Returns false when Chromium's WebView renderer process is unsafe to launch:
 * - Any session where `onRenderProcessGone` already triggered once (circuit breaker).
 * - Virtualized/streaming emulators without a DRM render node (`/dev/dri/renderD*`), where
 *   Chromium's renderer crashes with `aw_browser_terminator.cc: Renderer process crash detected (code -1)`.
 */
internal fun isWebViewRendererSafeToLaunch(): Boolean {
    if (webViewRendererCrashed.get()) return false
    if (com.example.data.cache.AppCacheManager.shouldAvoidHardwareGpuBuffers()) return false
    return true
}

internal fun isRunningOnEmulator(): Boolean {
    return com.example.data.cache.AppCacheManager.isLikelyEmulator() ||
        com.example.data.cache.AppCacheManager.shouldAvoidHardwareGpuBuffers()
}

internal fun safelyDestroyWebView(
    webView: WebView?,
    destroyedFlag: AtomicBoolean? = null,
    fromRenderProcessGone: Boolean = false
) {
    if (webView == null) return
    if (destroyedFlag != null && !destroyedFlag.compareAndSet(false, true)) return
    runCatching {
        (webView.parent as? ViewGroup)?.removeView(webView)
        if (!fromRenderProcessGone) {
            runCatching { webView.stopLoading() }
            runCatching { webView.onPause() }
            runCatching { webView.clearHistory() }
            runCatching { webView.webViewClient = WebViewClient() }
        }
        webView.webChromeClient = null
        webView.removeAllViews()
        if (Looper.myLooper() == Looper.getMainLooper()) {
            runCatching { webView.destroy() }
        } else {
            Handler(Looper.getMainLooper()).post {
                runCatching { webView.destroy() }
            }
        }
    }.onFailure { err ->
        Log.w(PLAYER_TAG, "WebView cleanup ignored: ${err.message}")
    }
}

@OptIn(UnstableApi::class)
internal fun resolvePreferredVideoSurfaceType(
    preferTextureView: Boolean = false,
    runningOnEmulator: Boolean = isRunningOnEmulator()
): Int {
    return if (preferTextureView || runningOnEmulator) {
        SURFACE_TYPE_TEXTURE_VIEW
    } else {
        SURFACE_TYPE_SURFACE_VIEW
    }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@OptIn(UnstableApi::class)
@Composable
fun NativeMediaPlayerView(
    player: Player?,
    isResolvingStream: Boolean,
    isBuffering: Boolean,
    errorMessage: String?,
    recoveryStatusMessage: String? = null,
    fallbackEmbedUrl: String? = null,
    useWebFallback: Boolean = false,
    snifferTargetUrl: String? = null,
    thumbnailUrl: String? = null,
    contentScale: ContentScale = ContentScale.Fit,
    onRetry: () -> Unit = {},
    onLowerQuality: (() -> Unit)? = null,
    lowerQualityLabel: String? = null,
    onStreamCaptured: ((String, Map<String, String>) -> Unit)? = null,
    onSnifferFailed: (() -> Unit)? = null,
    preferTextureView: Boolean = false,
    modifier: Modifier = Modifier
) {
    val resolvedSurfaceType = remember(preferTextureView) {
        resolvePreferredVideoSurfaceType(preferTextureView = preferTextureView)
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        // Always render inside the app's built-in ExoPlayer video player (never switch to an external web page)
        if (player != null && errorMessage == null) {
            ContentFrame(
                player = player,
                modifier = Modifier.fillMaxSize(),
                surfaceType = resolvedSurfaceType,
                contentScale = contentScale,
                shutter = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                    )
                }
            )
        }

        // Hidden headless WebView stream-capture backup (captures real .mp4 / .m3u8 / DASH video+audio for built-in ExoPlayer)
        if (!snifferTargetUrl.isNullOrBlank() && errorMessage == null && onStreamCaptured != null) {
            HiddenWebStreamSniffer(
                targetUrl = snifferTargetUrl,
                onStreamCaptured = onStreamCaptured,
                onCaptureFailed = { onSnifferFailed?.invoke() }
            )
        }

        if ((isResolvingStream || isBuffering || !recoveryStatusMessage.isNullOrBlank()) && errorMessage == null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .background(Color(0xAA000000), CircleShape)
                    .padding(6.dp)
                    .testTag("player_loading_indicator")
            ) {
                MisterModernLoadingIndicator(
                    size = 86.dp,
                    accentColor = YouTubeGold,
                    textColor = Color.White,
                    surfaceColor = Color(0xCC0D1016),
                    testTag = "player_mister_spinner"
                )
            }
        }

        if (errorMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0E0E12))
            ) {
                if (!thumbnailUrl.isNullOrBlank()) {
                    val sizedBackdrop = com.example.data.cache.AppCacheManager.rememberSizedImageModel(
                        rawUrl = thumbnailUrl,
                        widthDp = 360,
                        heightDp = 202,
                        compactCard = true
                    )
                    AsyncImage(
                        model = sizedBackdrop ?: thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        alpha = 0.22f
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = YouTubeRed,
                        modifier = Modifier.size(38.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("player_error_message_text")
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "يمكنك إعادة المحاولة أو خفض الجودة للمتابعة",
                        color = YouTubeGold,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("player_error_retry_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("إعادة المحاولة", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        if (onLowerQuality != null) {
                            OutlinedButton(
                                onClick = onLowerQuality,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, YouTubeGold.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("player_error_lower_quality_button")
                            ) {
                                Icon(Icons.Default.HighQuality, contentDescription = null, tint = YouTubeGold, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(lowerQualityLabel ?: "جودة أقل (360p)", color = YouTubeGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Hidden off-UI WebView stream sniffer used purely as a backup extractor to intercept real
 * .mp4 / .m3u8 / videoplayback network requests or DOM <video> sources and hand them back
 * to the native built-in ExoPlayer within a hard 6-second cap.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HiddenWebStreamSniffer(
    targetUrl: String,
    onStreamCaptured: (String, Map<String, String>) -> Unit,
    onCaptureFailed: () -> Unit
) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val latestCaptured by rememberUpdatedState(onStreamCaptured)
    val latestFailed by rememberUpdatedState(onCaptureFailed)
    val delivered = remember(targetUrl) { AtomicBoolean(false) }
    val isDestroyed = remember(targetUrl) { AtomicBoolean(false) }

    val isYouTubeWatch = remember(targetUrl) {
        targetUrl.contains("youtube.com/", ignoreCase = true) ||
            targetUrl.contains("youtube-nocookie.com/", ignoreCase = true) ||
            targetUrl.contains("youtu.be/", ignoreCase = true)
    }

    val allowRenderer = remember(targetUrl) { isWebViewRendererSafeToLaunch() }
    if (!allowRenderer) {
        LaunchedEffect(targetUrl) {
            if (delivered.compareAndSet(false, true)) {
                latestFailed()
            }
        }
        return
    }

    val snifferWebView = remember(context, targetUrl) {
        runCatching {
            WebView(context).apply {
                // Hidden 1dp sniffer never renders to screen; software layer avoids missing-rendernode GPU crashes
                setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, true)
                }
                settings.apply {
                    javaScriptEnabled = true
                    javaScriptCanOpenWindowsAutomatically = false
                    domStorageEnabled = true
                    loadsImagesAutomatically = false
                    blockNetworkImage = true
                    mediaPlaybackRequiresUserGesture = false
                    cacheMode = WebSettings.LOAD_NO_CACHE
                    allowFileAccess = false
                    allowContentAccess = false
                    setSupportZoom(false)
                    builtInZoomControls = false
                    displayZoomControls = false
                    setGeolocationEnabled(false)
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        safeBrowsingEnabled = false
                    }
                    val nativeUa = userAgentString.orEmpty()
                    userAgentString = if (isYouTubeWatch) {
                        if (nativeUa.contains("; wv)")) nativeUa.replace("; wv)", ")") else nativeUa.ifBlank {
                            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                        }
                    } else {
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                    }
                }
                webChromeClient = WebChromeClient()
            }
        }.onFailure { err ->
            Log.w(PLAYER_TAG, "Hidden sniffer WebView creation failed: ${err.message}")
        }.getOrNull()
    }

    if (snifferWebView == null) {
        LaunchedEffect(targetUrl) {
            if (delivered.compareAndSet(false, true)) {
                latestFailed()
            }
        }
        return
    }

    LaunchedEffect(snifferWebView, targetUrl) {
        if (isDestroyed.get()) return@LaunchedEffect
        val targetVideoId = MediaStreamResolver.extractYouTubeId(targetUrl)

        fun buildHeadersWithCookies(baseHeaders: Map<String, String>, urlForCookie: String): Map<String, String> {
            val merged = LinkedHashMap<String, String>(baseHeaders.size + 3)
            merged.putAll(baseHeaders)
            if (merged.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
                val ua = snifferWebView.settings.userAgentString.orEmpty()
                if (ua.isNotBlank()) merged["User-Agent"] = ua
            }
            if (merged.keys.none { it.equals("Referer", ignoreCase = true) }) {
                merged["Referer"] = targetUrl
            }
            if (merged.keys.none { it.equals("Cookie", ignoreCase = true) }) {
                val cookie = runCatching {
                    CookieManager.getInstance().getCookie(urlForCookie)
                        ?: CookieManager.getInstance().getCookie(targetUrl)
                }.getOrNull()?.takeIf { it.isNotBlank() }
                if (cookie != null) {
                    merged["Cookie"] = cookie
                }
            }
            return merged
        }

        val defaultHeaders = buildHeadersWithCookies(
            mapOf(
                "User-Agent" to (snifferWebView.settings.userAgentString ?: ""),
                "Referer" to targetUrl
            ),
            targetUrl
        )

        val capturedAdaptiveVideo = AtomicReference<Pair<String, Map<String, String>>?>(null)
        val capturedAdaptiveAudio = AtomicReference<Pair<String, Map<String, String>>?>(null)

        fun normalizePlaybackStreamUrl(candidateUrl: String): String {
            return HeadlessWebStreamExtractor.stripRangeQueryParams(candidateUrl)
        }

        fun isAudioOnlyStreamUrl(url: String): Boolean {
            val lower = url.lowercase()
            return lower.contains("mime=audio") ||
                lower.endsWith(".m4a") ||
                lower.endsWith(".mp3") ||
                lower.endsWith(".aac") ||
                lower.endsWith(".ogg")
        }

        fun isMuxedOrHlsCapture(candidateUrl: String): Boolean {
            if (!MediaStreamResolver.isDirectMediaUri(candidateUrl)) return false
            if (HeadlessWebStreamExtractor.isYouTubeSabrUmpUrl(candidateUrl)) return false
            val lower = candidateUrl.lowercase()
            if (MediaStreamResolver.isHlsStreamUrl(candidateUrl)) return true
            if (isAudioOnlyStreamUrl(lower)) return false
            if (lower.contains("googlevideo.com/videoplayback")) {
                val isProgressiveMp4 = (lower.contains("mime=video%2fmp4") || lower.contains("mime=video/mp4")) &&
                    (lower.contains("itag=18") || lower.contains("itag=22") || !lower.contains("aitags="))
                return isProgressiveMp4
            }
            return true
        }

        fun deliverDirectToExoPlayer(videoUrl: String, headers: Map<String, String>, pairedAudioUrl: String? = null) {
            if (delivered.compareAndSet(false, true)) {
                val enrichedHeaders = buildHeadersWithCookies(headers, videoUrl)
                PlaybackHeaderRegistry.registerHeaders(videoUrl, enrichedHeaders)
                if (!pairedAudioUrl.isNullOrBlank()) {
                    PlaybackHeaderRegistry.registerHeaders(pairedAudioUrl, enrichedHeaders)
                    PairedAudioRegistry.register(videoUrl, pairedAudioUrl)
                }
                mainHandler.post {
                    if (!isDestroyed.get()) {
                        runCatching { snifferWebView.stopLoading() }
                    }
                    latestCaptured(videoUrl, enrichedHeaders)
                }
            }
        }

        fun tryDeliverCaptured(candidate: String?, headers: Map<String, String>) {
            val raw = candidate?.trim()?.replace("&amp;", "&").orEmpty()
            if (raw.isBlank() || !MediaStreamResolver.isDirectMediaUri(raw)) return
            // Never hand YouTube UMP/SABR protobuf URLs to ExoPlayer (returns HTTP 403 / UnrecognizedInputFormatException)
            if (HeadlessWebStreamExtractor.isYouTubeSabrUmpUrl(raw)) return
            val clean = normalizePlaybackStreamUrl(raw)
            val enrichedHeaders = buildHeadersWithCookies(headers, clean)
            if (isMuxedOrHlsCapture(clean)) {
                deliverDirectToExoPlayer(clean, enrichedHeaders, pairedAudioUrl = null)
                return
            }
            val lower = clean.lowercase()
            if (lower.contains("googlevideo.com/videoplayback")) {
                if (isAudioOnlyStreamUrl(lower)) {
                    capturedAdaptiveAudio.compareAndSet(null, clean to enrichedHeaders)
                } else if (lower.contains("mime=video")) {
                    val preferMp4 = lower.contains("mime=video%2fmp4") || lower.contains("mime=video/mp4")
                    if (preferMp4) {
                        capturedAdaptiveVideo.set(clean to enrichedHeaders)
                    } else {
                        capturedAdaptiveVideo.compareAndSet(null, clean to enrichedHeaders)
                    }
                }
                val vPair = capturedAdaptiveVideo.get()
                val aPair = capturedAdaptiveAudio.get()
                if (vPair != null && aPair != null) {
                    deliverDirectToExoPlayer(vPair.first, vPair.second, pairedAudioUrl = aPair.first)
                }
            }
        }

        val hookJs = """
            (function() {
                try {
                    if (window.__rahmaHookInstalled) return;
                    window.__rahmaHookInstalled = true;
                    window.__rahmaSniffedStreamingData = null;
                    function capturePlayerJson(text) {
                        try {
                            if (!text || text.indexOf('streamingData') === -1) return;
                            var parsed = JSON.parse(text);
                            if (parsed && parsed.streamingData) {
                                window.__rahmaSniffedStreamingData = parsed.streamingData;
                            }
                        } catch(e) {}
                    }
                    if (window.fetch) {
                        var origFetch = window.fetch;
                        window.fetch = function() {
                            var url = (arguments[0] && arguments[0].url) ? arguments[0].url : String(arguments[0] || '');
                            var promise = origFetch.apply(this, arguments);
                            if (url.indexOf('/youtubei/v1/player') !== -1) {
                                promise.then(function(resp) {
                                    try { resp.clone().text().then(capturePlayerJson); } catch(e) {}
                                }).catch(function(){});
                            }
                            return promise;
                        };
                    }
                    if (window.XMLHttpRequest) {
                        var origOpen = XMLHttpRequest.prototype.open;
                        var origSend = XMLHttpRequest.prototype.send;
                        XMLHttpRequest.prototype.open = function(method, url) {
                            this.__rahmaUrl = String(url || '');
                            return origOpen.apply(this, arguments);
                        };
                        XMLHttpRequest.prototype.send = function() {
                            if (this.__rahmaUrl && this.__rahmaUrl.indexOf('/youtubei/v1/player') !== -1) {
                                this.addEventListener('load', function() {
                                    try { capturePlayerJson(this.responseText); } catch(e) {}
                                });
                            }
                            return origSend.apply(this, arguments);
                        };
                    }
                } catch(e) {}
            })();
        """.trimIndent()

        val probeJs = """
            (function() {
                try {
                    var direct = [];
                    var adaptVideo = [];
                    var adaptAudio = [];
                    var sd = window.__rahmaSniffedStreamingData
                        || (window.ytInitialPlayerResponse && window.ytInitialPlayerResponse.streamingData)
                        || null;
                    var sdJson = '';
                    if (sd) {
                        try { sdJson = JSON.stringify(sd); } catch(e) {}
                        if (sd.hlsManifestUrl) direct.push(sd.hlsManifestUrl);
                        if (sd.formats) {
                            for (var f = 0; f < sd.formats.length; f++) {
                                if (sd.formats[f] && sd.formats[f].url) direct.push(sd.formats[f].url);
                            }
                        }
                        if (sd.adaptiveFormats) {
                            for (var a = 0; a < sd.adaptiveFormats.length; a++) {
                                var af = sd.adaptiveFormats[a];
                                if (!af || !af.url) continue;
                                var mt = (af.mimeType || '').toLowerCase();
                                if (mt.indexOf('video/') === 0) adaptVideo.push(af.url);
                                else if (mt.indexOf('audio/') === 0) adaptAudio.push(af.url);
                            }
                        }
                    }
                    var vids = document.querySelectorAll('video, source');
                    for (var i = 0; i < vids.length; i++) {
                        var v = vids[i];
                        if (v.play) { try { v.muted = true; v.playsInline = true; v.play().catch(function(){}); } catch(e){} }
                        var s = v.currentSrc || v.src || v.getAttribute('src');
                        if (s && s.indexOf('http') === 0) direct.push(s);
                    }
                    var playBtn = document.querySelector('.ytp-large-play-button, .ytp-play-button, button[aria-label="Play"], button[aria-label="تشغيل"]');
                    if (playBtn) { try { playBtn.click(); } catch(e){} }
                    if (window.performance && window.performance.getEntriesByType) {
                        var res = window.performance.getEntriesByType('resource');
                        for (var j = 0; j < res.length; j++) {
                            var name = res[j].name || '';
                            if (name.indexOf('.mp4') !== -1 || name.indexOf('.m3u8') !== -1 || name.indexOf('videoplayback') !== -1) {
                                direct.push(name);
                            }
                        }
                    }
                    return JSON.stringify({ direct: direct, adaptVideo: adaptVideo, adaptAudio: adaptAudio, sdJson: sdJson });
                } catch(e) { return '{}'; }
            })();
        """.trimIndent()

        fun runDomStreamProbe(webView: WebView?) {
            if (delivered.get() || isDestroyed.get() || webView == null) return
            webView.evaluateJavascript(hookJs, null)
            webView.evaluateJavascript(probeJs) { rawJson ->
                if (delivered.get() || isDestroyed.get() || rawJson.isNullOrBlank()) return@evaluateJavascript
                runCatching {
                    val unwrapped = rawJson.trim().let {
                        if (it.startsWith("\"") && it.endsWith("\"")) {
                            org.json.JSONTokener(it).nextValue().toString()
                        } else it
                    }
                    val obj = JSONObject(unwrapped)
                    val sdJson = obj.optString("sdJson").takeIf { it.isNotBlank() }
                    if (sdJson != null && targetVideoId.isNotBlank()) {
                        MediaStreamResolver.cacheSniffedStreamingData(
                            videoId = targetVideoId,
                            streamingDataJson = sdJson,
                            requestHeaders = buildHeadersWithCookies(defaultHeaders, targetUrl)
                        )
                    }
                    val directArr = obj.optJSONArray("direct")
                    if (directArr != null) {
                        for (i in 0 until directArr.length()) {
                            if (delivered.get()) return@runCatching
                            tryDeliverCaptured(directArr.optString(i), defaultHeaders)
                        }
                    }
                    val vArr = obj.optJSONArray("adaptVideo")
                    val aArr = obj.optJSONArray("adaptAudio")
                    if (!delivered.get() && vArr != null && aArr != null && vArr.length() > 0 && aArr.length() > 0) {
                        for (i in 0 until aArr.length()) {
                            tryDeliverCaptured(aArr.optString(i), defaultHeaders)
                        }
                        for (i in 0 until vArr.length()) {
                            if (delivered.get()) break
                            tryDeliverCaptured(vArr.optString(i), defaultHeaders)
                        }
                    }
                }
            }
        }

        snifferWebView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val scheme = request?.url?.scheme?.lowercase().orEmpty()
                return scheme != "http" && scheme != "https"
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(view, url, favicon)
                if (!delivered.get() && !isDestroyed.get()) {
                    view?.evaluateJavascript(hookJs, null)
                }
            }

            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                if (isDestroyed.get() || delivered.get()) {
                    return emptySnifferResponse()
                }
                val reqUrl = request?.url?.toString().orEmpty()
                if (reqUrl.isNotBlank() && MediaStreamResolver.isDirectMediaUri(reqUrl)) {
                    val reqHeaders = buildHeadersWithCookies(request?.requestHeaders ?: defaultHeaders, reqUrl)
                    tryDeliverCaptured(reqUrl, reqHeaders)
                    if (delivered.get()) {
                        return emptySnifferResponse()
                    }
                }
                if (shouldBlockSnifferSubresource(reqUrl)) {
                    return emptySnifferResponse()
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                runDomStreamProbe(view)
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (isDestroyed.get()) return
                if (request?.isForMainFrame == true && delivered.compareAndSet(false, true)) {
                    latestFailed()
                }
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: RenderProcessGoneDetail?
            ): Boolean {
                val didCrash = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    detail?.didCrash() == true
                } else {
                    true
                }
                Log.w(PLAYER_TAG, "Hidden sniffer renderer gone (didCrash=$didCrash)")
                markWebViewRendererCrashed()
                safelyDestroyWebView(view, isDestroyed, fromRenderProcessGone = true)
                if (delivered.compareAndSet(false, true)) {
                    mainHandler.post { latestFailed() }
                }
                return true
            }
        }

        if (isYouTubeWatch) {
            runCatching {
                val cm = CookieManager.getInstance()
                cm.setAcceptCookie(true)
                cm.setCookie("https://m.youtube.com", "CONSENT=YES+cb.20210328-17-p0.en+FX+999; path=/")
                cm.setCookie("https://m.youtube.com", "SOCS=CAI; path=/")
                cm.setCookie("https://www.youtube.com", "CONSENT=YES+cb.20210328-17-p0.en+FX+999; path=/")
                cm.setCookie("https://www.youtube.com", "SOCS=CAI; path=/")
            }
        }
        snifferWebView.onResume()
        snifferWebView.loadUrl(targetUrl)

        val pollIntervalMs = 750L
        var elapsedMs = 0L
        while (elapsedMs < SNIFFER_TIMEOUT_MS && !delivered.get() && !isDestroyed.get()) {
            delay(pollIntervalMs)
            elapsedMs += pollIntervalMs
            if (!delivered.get() && !isDestroyed.get()) {
                runDomStreamProbe(snifferWebView)
            }
        }
        // If only a video stream was captured before timeout, still deliver it to ExoPlayer rather than failing
        if (!delivered.get() && !isDestroyed.get()) {
            val fallbackVideo = capturedAdaptiveVideo.get()
            if (fallbackVideo != null) {
                deliverDirectToExoPlayer(
                    videoUrl = fallbackVideo.first,
                    headers = fallbackVideo.second,
                    pairedAudioUrl = capturedAdaptiveAudio.get()?.first
                )
            }
        }
        if (delivered.compareAndSet(false, true)) {
            if (!isDestroyed.get()) {
                runCatching { snifferWebView.stopLoading() }
            }
            latestFailed()
        }
    }

    key(snifferWebView) {
        AndroidView(
            factory = { snifferWebView },
            onRelease = { safelyDestroyWebView(it, isDestroyed) },
            modifier = Modifier
                .size(1.dp)
                .alpha(0f)
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SilentEmbeddedWebPlayer(
    embedUrl: String,
    thumbnailUrl: String? = null,
    onRetryNativeStream: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isPageLoading by remember(embedUrl) { mutableStateOf(true) }
    var hasRenderCrash by remember(embedUrl) { mutableStateOf(!isWebViewRendererSafeToLaunch()) }
    var renderAttempt by remember(embedUrl) { mutableIntStateOf(0) }
    var forceSoftwareLayer by remember(embedUrl) { mutableStateOf(isRunningOnEmulator()) }

    if (hasRenderCrash || !isWebViewRendererSafeToLaunch()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xFF0E0E12)),
            contentAlignment = Alignment.Center
        ) {
            if (!thumbnailUrl.isNullOrBlank()) {
                val sizedBackdrop = com.example.data.cache.AppCacheManager.rememberSizedImageModel(
                    rawUrl = thumbnailUrl,
                    widthDp = 360,
                    heightDp = 202,
                    compactCard = true
                )
                AsyncImage(
                    model = sizedBackdrop ?: thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    alpha = 0.28f
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(20.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayCircleOutline,
                    contentDescription = null,
                    tint = YouTubeGold,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "تعذر تشغيل الفيديو، اضغط لإعادة المحاولة",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onRetryNativeStream,
                    colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("إعادة المحاولة", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    val isDestroyed = remember(embedUrl, renderAttempt) { AtomicBoolean(false) }
    val webView = remember(context, embedUrl, renderAttempt) {
        runCatching {
            WebView(context).apply {
                setBackgroundColor(AndroidColor.BLACK)
                if (forceSoftwareLayer) {
                    setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, true)
                }
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                settings.apply {
                    javaScriptEnabled = true
                    javaScriptCanOpenWindowsAutomatically = false
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    cacheMode = WebSettings.LOAD_DEFAULT
                    allowFileAccess = false
                    allowContentAccess = false
                    setGeolocationEnabled(false)
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        safeBrowsingEnabled = false
                    }
                    userAgentString =
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                }
                webChromeClient = WebChromeClient()
            }
        }.onFailure { err ->
            Log.w(PLAYER_TAG, "WebView creation failed: ${err.message}")
        }.getOrNull()
    }

    if (webView == null) {
        LaunchedEffect(embedUrl, renderAttempt) {
            hasRenderCrash = true
            isPageLoading = false
        }
        return
    }

    LaunchedEffect(webView, embedUrl, renderAttempt) {
        if (isDestroyed.get()) return@LaunchedEffect
        isPageLoading = true
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return true
                val scheme = uri.scheme?.lowercase().orEmpty()
                if (scheme != "http" && scheme != "https") return true
                val target = uri.toString().lowercase()
                val baseHost = runCatching { android.net.Uri.parse(embedUrl).host?.lowercase().orEmpty() }.getOrDefault("")
                val isAllowedEmbed = target.contains("/embed") ||
                    target.contains("youtube-nocookie.com/embed") ||
                    target.contains("m.youtube.com/watch") ||
                    target.contains("www.youtube.com/watch") ||
                    target.contains("youtube.com/shorts/") ||
                    target.contains("consent.youtube.com") ||
                    target.contains("consent.google.com") ||
                    target.contains("instagram.com/reel") ||
                    target.contains("instagram.com/p/") ||
                    target.contains("cdninstagram.com") ||
                    target.contains("tiktok.com/embed") ||
                    target.contains("facebook.com/plugins/video.php") ||
                    target.contains("open.spotify.com/embed") ||
                    target.contains("w.soundcloud.com/player") ||
                    (baseHost.isNotBlank() && target.contains(baseHost))
                return !isAllowedEmbed
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                isPageLoading = false
                if (isDestroyed.get()) return
                val isMobileWatch = (url ?: embedUrl).contains("m.youtube.com/watch", ignoreCase = true) ||
                    (url ?: embedUrl).contains("youtube.com/shorts/", ignoreCase = true)
                val cssToInject = if (isMobileWatch) {
                    "ytm-mobile-topbar-renderer, ytm-pivot-bar-renderer, ytm-watch-metadata, ytm-single-column-watch-next-results-renderer, ytm-item-section-renderer, ytm-promoted-sparkles-web-renderer, .mobile-topbar-header, .watch-below-the-player, .ytm-autonav-bar, .open-app-button { display: none !important; } " +
                        "html, body { background: #000 !important; margin: 0 !important; padding: 0 !important; overflow: hidden !important; width: 100vw !important; height: 100vh !important; } " +
                        "#player-container-id, .player-container, #movie_player, .html5-video-player, video.html5-main-video { position: fixed !important; inset: 0 !important; top: 0 !important; left: 0 !important; width: 100vw !important; height: 100vh !important; max-height: 100vh !important; z-index: 9999 !important; background: #000 !important; object-fit: contain !important; }"
                } else {
                    ".ytp-chrome-top, .ytp-youtube-button, .ytp-watermark, .ytp-pause-overlay { display: none !important; opacity: 0 !important; pointer-events: none !important; } body, html { background: #000 !important; margin: 0 !important; overflow: hidden !important; }"
                }
                val escapedCss = cssToInject.replace("'", "\\'")
                view?.evaluateJavascript(
                    """
                    (function() {
                        try {
                            var existing = document.getElementById('mrtubi-inline-style');
                            if (!existing) {
                                var style = document.createElement('style');
                                style.id = 'mrtubi-inline-style';
                                style.innerHTML = '$escapedCss';
                                document.head.appendChild(style);
                            }
                            var attempts = 0;
                            function tryPlay() {
                                attempts++;
                                var v = document.querySelector('video');
                                if (v) {
                                    v.playsInline = true;
                                    v.muted = false;
                                    var p = v.play();
                                    if (p && p.catch) {
                                        p.catch(function() {
                                            try {
                                                v.muted = true;
                                                v.play().catch(function(){});
                                            } catch(e){}
                                        });
                                    }
                                }
                                if (!v || v.paused) {
                                    var playBtn = document.querySelector('.ytp-large-play-button, button[aria-label="Play"], .icon-button.player-control-play-pause-icon');
                                    if (playBtn) { try { playBtn.click(); } catch(e){} }
                                }
                                if (attempts < 10 && (!v || v.paused)) {
                                    setTimeout(tryPlay, 400);
                                }
                            }
                            tryPlay();
                        } catch(e) {}
                    })();
                    """.trimIndent(),
                    null
                )
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (isDestroyed.get()) return
                if (request?.isForMainFrame == true) {
                    isPageLoading = false
                }
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: RenderProcessGoneDetail?
            ): Boolean {
                val didCrash = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    detail?.didCrash() == true
                } else {
                    true
                }
                Log.w(PLAYER_TAG, "WebView render process gone (didCrash=$didCrash, attempt=$renderAttempt)")
                markWebViewRendererCrashed()
                safelyDestroyWebView(view, isDestroyed, fromRenderProcessGone = true)
                isPageLoading = false
                hasRenderCrash = true
                return true
            }
        }
        if (embedUrl.contains("youtube.com", ignoreCase = true)) {
            runCatching {
                val cm = CookieManager.getInstance()
                cm.setAcceptCookie(true)
                cm.setCookie("https://m.youtube.com", "CONSENT=YES+cb.20210328-17-p0.en+FX+999; path=/")
                cm.setCookie("https://m.youtube.com", "SOCS=CAI; path=/")
                cm.setCookie("https://www.youtube.com", "CONSENT=YES+cb.20210328-17-p0.en+FX+999; path=/")
                cm.setCookie("https://www.youtube.com", "SOCS=CAI; path=/")
            }
        }
        webView.onResume()
        webView.loadUrl(embedUrl)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        key(webView) {
            AndroidView(
                factory = { webView },
                onRelease = { released ->
                    safelyDestroyWebView(released, isDestroyed)
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        if (isPageLoading) {
            CircularProgressIndicator(
                color = YouTubeGold,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(32.dp)
            )
        }
    }
}
