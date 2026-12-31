package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import android.view.View
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.remote.MediaStreamResolver
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Detached off-screen WebView stream extractor used strictly as a last-resort backup on real
 * Android devices (never on no-GPU cloud emulators where [isWebViewRendererSafeToLaunch] is false)
 * so BOTH ExoPlayer playback AND background Downloads can recover if direct InnerTube calls are
 * temporarily rate-limited or bot-challenged on the user's network.
 */
object HeadlessWebStreamExtractor {

    private const val TAG = "HeadlessWebExtractor"
    private val extractionMutex = Mutex()

    data class ExtractedWebStreams(
        val streamingDataJson: String? = null,
        val directMuxedOrHlsUrl: String? = null,
        val adaptiveVideoUrl: String? = null,
        val adaptiveAudioUrl: String? = null,
        val requestHeaders: Map<String, String> = emptyMap()
    )

    private fun emptyResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

    internal fun isYouTubeSabrUmpUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("googlevideo.com/videoplayback") &&
            (lower.contains("ump=1") || lower.contains("srfvp=1"))
    }

    internal fun stripRangeQueryParams(url: String): String {
        val clean = url.trim().replace("&amp;", "&")
        val lower = clean.lowercase()
        if (lower.contains("googlevideo.com/videoplayback")) {
            return clean
                .replace(Regex("""([?&])(range|rn|rbuf)=[^&]*&?""", RegexOption.IGNORE_CASE), "$1")
                .replace("?&", "?")
                .replace("&&", "&")
                .trimEnd('&', '?')
        }
        return clean
    }

    @Volatile
    private var webViewCookieStoreActive: Boolean = false

    fun markCookieStoreActive(active: Boolean = true) {
        webViewCookieStoreActive = active
    }

    /**
     * Reads any genuine YouTube browser cookies stored in Android's [CookieManager].
     * Lazily avoids touching [CookieManager.getInstance] (which cold-boots Chromium WebView)
     * unless WebView is safe to launch AND either a session has been activated or [allowColdInit] is true.
     */
    fun getYouTubeWebCookies(allowColdInit: Boolean = false): String? {
        if (!isWebViewRendererSafeToLaunch()) return null
        if (!allowColdInit && !webViewCookieStoreActive) return null
        return runCatching {
            val cm = CookieManager.getInstance()
            val www = cm.getCookie("https://www.youtube.com").orEmpty().trim()
            val mob = cm.getCookie("https://m.youtube.com").orEmpty().trim()
            val chosen = if (www.length >= mob.length) www else mob
            chosen.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    /**
     * Returns true when Android's WebView CookieManager holds an authenticated YouTube session
     * (SAPISID / __Secure-3PAPISID / SID) so InnerTube & WebView fallback can bypass IP bot checks.
     */
    fun hasSignedInYouTubeSession(allowColdInit: Boolean = false): Boolean {
        val cookies = getYouTubeWebCookies(allowColdInit = allowColdInit).orEmpty()
        if (cookies.isBlank()) return false
        val signedIn = cookies.contains("SAPISID=") ||
            cookies.contains("__Secure-3PAPISID=") ||
            cookies.contains("LOGIN_INFO=")
        if (signedIn) {
            webViewCookieStoreActive = true
        }
        return signedIn
    }

    /**
     * Clears stored YouTube session cookies and resets stream cache/cooldowns.
     */
    fun clearYouTubeSessionCookies(onCleared: () -> Unit = {}) {
        webViewCookieStoreActive = false
        if (!isWebViewRendererSafeToLaunch()) {
            onCleared()
            return
        }
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies {
                runCatching { cm.flush() }
                onCleared()
            }
        }.onFailure {
            onCleared()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun extractYouTubeStreams(
        context: Context,
        videoId: String,
        timeoutMs: Long = 8_500L
    ): ExtractedWebStreams? {
        val cleanId = videoId.trim()
        if (cleanId.isBlank()) return null
        if (!isWebViewRendererSafeToLaunch()) return null

        val appCtx = context.applicationContext ?: context
        val targetUrl = "https://m.youtube.com/watch?v=$cleanId"

        return extractionMutex.withLock {
            withTimeoutOrNull(timeoutMs) {
                withContext(Dispatchers.Main) {
                    val resultDeferred = CompletableDeferred<ExtractedWebStreams?>()
                    val isDestroyed = AtomicBoolean(false)
                    val capturedVideo = AtomicReference<String?>(null)
                    val capturedAudio = AtomicReference<String?>(null)
                    var webView: WebView? = null

                    try {
                        val wv = WebView(appCtx).apply {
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
                                setGeolocationEnabled(false)
                                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    safeBrowsingEnabled = false
                                }
                                // Keep the genuine Android Chromium WebView UA (strips "; wv" token) so
                                // BotGuard JS fingerprints match the real engine instead of mismatching iPhone Safari.
                                val nativeUa = userAgentString.orEmpty()
                                if (nativeUa.contains("; wv)")) {
                                    userAgentString = nativeUa.replace("; wv)", ")")
                                }
                            }
                            webChromeClient = WebChromeClient()
                        }
                        webView = wv

                        fun buildHeaders(urlForCookie: String): Map<String, String> {
                            val map = LinkedHashMap<String, String>(4)
                            val ua = wv.settings.userAgentString.orEmpty()
                            if (ua.isNotBlank()) map["User-Agent"] = ua
                            map["Referer"] = targetUrl
                            val cookie = runCatching {
                                CookieManager.getInstance().getCookie(urlForCookie)
                                    ?: CookieManager.getInstance().getCookie(targetUrl)
                            }.getOrNull()?.takeIf { it.isNotBlank() }
                            if (cookie != null) map["Cookie"] = cookie
                            return map
                        }

                        val hookJs = """
                            (function() {
                                try {
                                    if (window.__mrtubiHeadlessHook) return;
                                    window.__mrtubiHeadlessHook = true;
                                    window.__mrtubiSniffedSD = null;
                                    function cap(txt) {
                                        try {
                                            if (!txt || txt.indexOf('streamingData') === -1) return;
                                            var p = JSON.parse(txt);
                                            if (p && p.streamingData) {
                                                window.__mrtubiSniffedSD = p.streamingData;
                                            }
                                        } catch(e) {}
                                    }
                                    if (window.fetch) {
                                        var of = window.fetch;
                                        window.fetch = function() {
                                            var u = (arguments[0] && arguments[0].url) ? arguments[0].url : String(arguments[0] || '');
                                            var pr = of.apply(this, arguments);
                                            if (u.indexOf('/youtubei/v1/player') !== -1) {
                                                pr.then(function(r){ try { r.clone().text().then(cap); } catch(e){} }).catch(function(){});
                                            }
                                            return pr;
                                        };
                                    }
                                    if (window.XMLHttpRequest) {
                                        var oo = XMLHttpRequest.prototype.open;
                                        var os = XMLHttpRequest.prototype.send;
                                        XMLHttpRequest.prototype.open = function(m, u) {
                                            this.__mtUrl = String(u || '');
                                            return oo.apply(this, arguments);
                                        };
                                        XMLHttpRequest.prototype.send = function() {
                                            if (this.__mtUrl && this.__mtUrl.indexOf('/youtubei/v1/player') !== -1) {
                                                this.addEventListener('load', function() {
                                                    try { cap(this.responseText); } catch(e) {}
                                                });
                                            }
                                            return os.apply(this, arguments);
                                        };
                                    }
                                } catch(e) {}
                            })();
                        """.trimIndent()

                        val probeJs = """
                            (function() {
                                try {
                                    var sd = window.__mrtubiSniffedSD
                                        || (window.ytInitialPlayerResponse && window.ytInitialPlayerResponse.streamingData)
                                        || null;
                                    var sdJson = '';
                                    if (sd && ((sd.formats && sd.formats.length) || (sd.adaptiveFormats && sd.adaptiveFormats.length) || sd.hlsManifestUrl)) {
                                        try { sdJson = JSON.stringify(sd); } catch(e) {}
                                    }
                                    var vids = document.querySelectorAll('video');
                                    var direct = '';
                                    for (var i = 0; i < vids.length; i++) {
                                        try { vids[i].muted = true; vids[i].playsInline = true; vids[i].play().catch(function(){}); } catch(e){}
                                        var s = vids[i].currentSrc || vids[i].src || '';
                                        if (s && s.indexOf('http') === 0) { direct = s; break; }
                                    }
                                    var btn = document.querySelector('.ytp-large-play-button, .ytp-play-button, button[aria-label="Play"], button[aria-label="تشغيل"]');
                                    if (btn) { try { btn.click(); } catch(e){} }
                                    return JSON.stringify({ sdJson: sdJson, direct: direct });
                                } catch(e) { return '{}'; }
                            })();
                        """.trimIndent()

                        fun finishWith(res: ExtractedWebStreams?) {
                            if (!resultDeferred.isCompleted) {
                                resultDeferred.complete(res)
                            }
                        }

                        wv.webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val scheme = request?.url?.scheme?.lowercase().orEmpty()
                                return scheme != "http" && scheme != "https"
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                if (!isDestroyed.get() && !resultDeferred.isCompleted) {
                                    view?.evaluateJavascript(hookJs, null)
                                }
                            }

                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): WebResourceResponse? {
                                if (isDestroyed.get() || resultDeferred.isCompleted) {
                                    return emptyResponse()
                                }
                                val reqUrl = request?.url?.toString().orEmpty()
                                if (reqUrl.isNotBlank() &&
                                    MediaStreamResolver.isDirectMediaUri(reqUrl) &&
                                    !isYouTubeSabrUmpUrl(reqUrl)
                                ) {
                                    val clean = stripRangeQueryParams(reqUrl)
                                    val lower = clean.lowercase()
                                    val headers = buildHeaders(clean)
                                    if (MediaStreamResolver.isHlsStreamUrl(clean)) {
                                        finishWith(ExtractedWebStreams(directMuxedOrHlsUrl = clean, requestHeaders = headers))
                                        return emptyResponse()
                                    } else if (lower.contains("googlevideo.com/videoplayback")) {
                                        val isAudio = lower.contains("mime=audio")
                                        val isMuxed = (lower.contains("mime=video%2fmp4") || lower.contains("mime=video/mp4")) &&
                                            (lower.contains("itag=18") || lower.contains("itag=22") || !lower.contains("aitags="))
                                        if (isMuxed) {
                                            finishWith(ExtractedWebStreams(directMuxedOrHlsUrl = clean, requestHeaders = headers))
                                            return emptyResponse()
                                        } else if (isAudio) {
                                            capturedAudio.compareAndSet(null, clean)
                                        } else if (lower.contains("mime=video")) {
                                            if (lower.contains("mime=video%2fmp4") || lower.contains("mime=video/mp4")) {
                                                capturedVideo.set(clean)
                                            } else {
                                                capturedVideo.compareAndSet(null, clean)
                                            }
                                        }
                                        val v = capturedVideo.get()
                                        val a = capturedAudio.get()
                                        if (v != null && a != null) {
                                            finishWith(
                                                ExtractedWebStreams(
                                                    adaptiveVideoUrl = v,
                                                    adaptiveAudioUrl = a,
                                                    requestHeaders = headers
                                                )
                                            )
                                            return emptyResponse()
                                        }
                                    }
                                }
                                if (shouldBlockSnifferSubresource(reqUrl)) {
                                    return emptyResponse()
                                }
                                return super.shouldInterceptRequest(view, request)
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                super.onReceivedError(view, request, error)
                                if (request?.isForMainFrame == true) {
                                    finishWith(null)
                                }
                            }

                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?
                            ): Boolean {
                                markWebViewRendererCrashed()
                                safelyDestroyWebView(view, isDestroyed, fromRenderProcessGone = true)
                                finishWith(null)
                                return true
                            }
                        }

                        runCatching {
                            val cm = CookieManager.getInstance()
                            cm.setAcceptCookie(true)
                            cm.setCookie("https://m.youtube.com", "CONSENT=YES+cb.20210328-17-p0.en+FX+999; path=/")
                            cm.setCookie("https://m.youtube.com", "SOCS=CAI; path=/")
                        }
                        wv.onResume()
                        wv.loadUrl(targetUrl)

                        val pollJob = launch {
                            var waited = 0L
                            while (waited < timeoutMs - 500L && !resultDeferred.isCompleted && !isDestroyed.get()) {
                                delay(700L)
                                waited += 700L
                                if (resultDeferred.isCompleted || isDestroyed.get()) break
                                wv.evaluateJavascript(hookJs, null)
                                wv.evaluateJavascript(probeJs) { raw ->
                                    if (resultDeferred.isCompleted || isDestroyed.get() || raw.isNullOrBlank()) return@evaluateJavascript
                                    runCatching {
                                        val unwrapped = raw.trim().let {
                                            if (it.startsWith("\"") && it.endsWith("\"")) {
                                                org.json.JSONTokener(it).nextValue().toString()
                                            } else it
                                        }
                                        val obj = JSONObject(unwrapped)
                                        val sdJson = obj.optString("sdJson").takeIf { it.isNotBlank() }
                                        val direct = obj.optString("direct").takeIf {
                                            it.startsWith("http") &&
                                                MediaStreamResolver.isDirectMediaUri(it) &&
                                                !isYouTubeSabrUmpUrl(it)
                                        }
                                        val headers = buildHeaders(direct ?: targetUrl)
                                        if (sdJson != null) {
                                            MediaStreamResolver.cacheSniffedStreamingData(
                                                videoId = cleanId,
                                                streamingDataJson = sdJson,
                                                requestHeaders = headers
                                            )
                                            // Only complete early on sdJson if it actually contains playable plain URLs or HLS
                                            if (sdJson.contains("\"url\":\"http") || sdJson.contains("\"hlsManifestUrl\":\"http")) {
                                                finishWith(
                                                    ExtractedWebStreams(
                                                        streamingDataJson = sdJson,
                                                        directMuxedOrHlsUrl = direct,
                                                        requestHeaders = headers
                                                    )
                                                )
                                            }
                                        } else if (direct != null) {
                                            finishWith(
                                                ExtractedWebStreams(
                                                    directMuxedOrHlsUrl = stripRangeQueryParams(direct),
                                                    requestHeaders = headers
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                            if (!resultDeferred.isCompleted) {
                                val v = capturedVideo.get()
                                val a = capturedAudio.get()
                                if (v != null || a != null) {
                                    finishWith(
                                        ExtractedWebStreams(
                                            adaptiveVideoUrl = v,
                                            adaptiveAudioUrl = a,
                                            requestHeaders = buildHeaders(v ?: a ?: targetUrl)
                                        )
                                    )
                                } else {
                                    finishWith(null)
                                }
                            }
                        }

                        val extracted = resultDeferred.await()
                        pollJob.cancel()
                        extracted
                    } catch (e: Exception) {
                        Log.w(TAG, "Headless extraction skipped: ${e.message}")
                        null
                    } finally {
                        safelyDestroyWebView(webView, isDestroyed)
                    }
                }
            }
        }
    }
}
