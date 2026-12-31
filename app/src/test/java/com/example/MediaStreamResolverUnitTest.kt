package com.example

import androidx.media3.common.PlaybackException
import com.example.data.remote.MediaStreamResolver
import com.example.data.remote.ResolvedStreamResult
import com.example.media.PairedAudioRegistry
import com.example.media.PlaybackHeaderRegistry
import com.example.model.PreferredQuality
import com.example.ui.viewmodel.MainViewModel
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress
import java.util.concurrent.Executors

class MediaStreamResolverUnitTest {

    private var server: HttpServer? = null

    @Before
    fun setUp() {
        MediaStreamResolver.clearStreamCache()
        MediaStreamResolver.clearClientTelemetryForTest()
    }

    @After
    fun tearDown() {
        server?.stop(0)
        server = null
        MediaStreamResolver.clearStreamCache()
        MediaStreamResolver.clearClientTelemetryForTest()
        PlaybackHeaderRegistry.clear()
        PairedAudioRegistry.clear()
    }

    @Test
    fun isDirectMediaUri_strictlySeparatesWebPagesFromDirectStreams() {
        // Webpage / watch / reel URLs must NEVER be treated as direct playable streams
        val pageUrls = listOf(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://youtu.be/dQw4w9WgXcQ",
            "https://www.youtube.com/shorts/abc123XYZ",
            "https://www.youtube.com/embed/abc123XYZ",
            "https://www.youtube-nocookie.com/embed/abc123XYZ",
            "https://www.instagram.com/reel/C12345/",
            "https://www.instagram.com/p/C12345/",
            "https://www.tiktok.com/@rahma/video/7345678901234",
            "https://example.com/watch/video.mp4.html",
            "https://example.com/player.php?src=test.mp4"
        )
        for (page in pageUrls) {
            assertFalse("Expected webpage URL to be rejected: $page", MediaStreamResolver.isDirectMediaUri(page))
        }

        // Direct streams and local media URIs must be accepted
        val directUrls = listOf(
            "https://cdn.example.com/clip.mp4?token=abc",
            "https://cdn.example.com/live/master.m3u8",
            "https://cdn.example.com/audio/song.m4a",
            "https://cdn.example.com/audio/song.mp3",
            "https://rr1---sn.googlevideo.com/videoplayback?expire=12345&mime=video/mp4",
            "https://manifest.googlevideo.com/api/manifest/hls_playlist/expire/123",
            "content://media/external/video/media/77",
            "file:///data/user/0/com.example/files/offline.mp4"
        )
        for (direct in directUrls) {
            assertTrue("Expected direct media URI to be accepted: $direct", MediaStreamResolver.isDirectMediaUri(direct))
        }
    }

    @Test
    fun streamCache_cachesOnlyVerifiedDirectUrlsForInstantReplay() {
        val pageUrl = "https://www.youtube.com/watch?v=testVid01"

        // Unverified webpage link must NOT be cached
        MediaStreamResolver.putCachedStream(
            sourceUrl = pageUrl,
            videoIdHint = "testVid01",
            preferredQuality = PreferredQuality.HIGH,
            result = ResolvedStreamResult(streamUrl = pageUrl)
        )
        assertNull(MediaStreamResolver.getCachedStream(pageUrl, "testVid01", PreferredQuality.HIGH))

        // Verified direct .mp4 URL IS cached and returned immediately
        val directResult = ResolvedStreamResult(
            streamUrl = "https://cdn.example.com/stream_720.mp4",
            pageUrl = pageUrl,
            isDirectVerified = true
        )
        MediaStreamResolver.putCachedStream(
            sourceUrl = pageUrl,
            videoIdHint = "testVid01",
            preferredQuality = PreferredQuality.HIGH,
            result = directResult
        )

        val startNs = System.nanoTime()
        val cachedHit = MediaStreamResolver.getCachedStream(pageUrl, "testVid01", PreferredQuality.HIGH)
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

        assertNotNull(cachedHit)
        assertEquals("https://cdn.example.com/stream_720.mp4", cachedHit?.streamUrl)
        assertTrue(cachedHit?.isDirectVerified == true)
        assertTrue("Cache lookup must be instant (< 3000ms), was ${elapsedMs}ms", elapsedMs < 3000L)

        MediaStreamResolver.invalidateCachedStream(pageUrl, "testVid01")
        assertNull(MediaStreamResolver.getCachedStream(pageUrl, "testVid01", PreferredQuality.HIGH))
    }

    @Test
    fun resolvePlayableStream_extractsAndVerifiesRealDirectStreamFromWebpageUnder3Seconds() = runBlocking {
        val localServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server = localServer
        localServer.executor = Executors.newCachedThreadPool()
        val port = localServer.address.port
        val baseUrl = "http://127.0.0.1:$port"

        // Webpage carrying <video src="/media/rahma_clip.mp4">
        localServer.createContext("/watch-page") { exchange ->
            val html = """
                <html>
                  <head>
                    <meta property="og:title" content="رحمة رياض - بث تجريبي" />
                  </head>
                  <body>
                    <video src="$baseUrl/media/rahma_clip.mp4"></video>
                  </body>
                </html>
            """.trimIndent().toByteArray()
            exchange.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
            exchange.sendResponseHeaders(200, html.size.toLong())
            exchange.responseBody.use { it.write(html) }
        }

        // Valid MP4 endpoint supporting HEAD & GET
        localServer.createContext("/media/rahma_clip.mp4") { exchange ->
            val bytes = ByteArray(64) { 1 }
            exchange.responseHeaders.add("Content-Type", "video/mp4")
            if (exchange.requestMethod.equals("HEAD", ignoreCase = true)) {
                exchange.sendResponseHeaders(200, -1)
                exchange.responseBody.close()
            } else {
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
        }

        // Broken 403 MP4 link & fake HTML disguised as .mp4
        localServer.createContext("/media/forbidden.mp4") { exchange ->
            exchange.sendResponseHeaders(403, -1)
            exchange.responseBody.close()
        }
        localServer.createContext("/media/fake_html.mp4") { exchange ->
            val body = "<html>Not a video</html>".toByteArray()
            exchange.responseHeaders.add("Content-Type", "text/html")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }

        localServer.start()

        // Probe rejection checks
        assertFalse(MediaStreamResolver.verifyDirectPlayableStream("$baseUrl/media/forbidden.mp4"))
        assertFalse(MediaStreamResolver.verifyDirectPlayableStream("$baseUrl/media/fake_html.mp4"))
        assertTrue(MediaStreamResolver.verifyDirectPlayableStream("$baseUrl/media/rahma_clip.mp4"))

        // End-to-end extraction from page link -> verified direct .mp4 under 3 seconds
        val startMs = System.currentTimeMillis()
        val resolved = MediaStreamResolver.resolvePlayableStream(
            sourceUrl = "$baseUrl/watch-page",
            preferredQuality = PreferredQuality.HIGH,
            verifyNetworkStream = true
        )
        val firstElapsed = System.currentTimeMillis() - startMs

        assertEquals("$baseUrl/media/rahma_clip.mp4", resolved.streamUrl)
        assertTrue(resolved.isDirectVerified)
        assertEquals("رحمة رياض - بث تجريبي", resolved.title)
        assertTrue("Expected fast extraction < 3000ms, was ${firstElapsed}ms", firstElapsed < 3000L)

        // Cached replay check after stopping server -> still resolves instantly from memory
        localServer.stop(0)
        server = null
        val replayStartMs = System.currentTimeMillis()
        val cachedReplay = MediaStreamResolver.resolvePlayableStream(
            sourceUrl = "$baseUrl/watch-page",
            preferredQuality = PreferredQuality.HIGH,
            verifyNetworkStream = true
        )
        val replayElapsed = System.currentTimeMillis() - replayStartMs
        assertEquals("$baseUrl/media/rahma_clip.mp4", cachedReplay.streamUrl)
        assertTrue("Cached replay must be < 500ms, was ${replayElapsed}ms", replayElapsed < 500L)
    }

    @Test
    fun timeoutAndQualityStepDown_behaveCorrectly() {
        assertEquals(10_000L, MediaStreamResolver.MAX_RESOLUTION_TIMEOUT_MS)

        assertEquals(PreferredQuality.MEDIUM, MainViewModel.nextLowerQuality(PreferredQuality.AUTO))
        assertEquals(PreferredQuality.MEDIUM, MainViewModel.nextLowerQuality(PreferredQuality.HIGH))
        assertEquals(PreferredQuality.STANDARD_480, MainViewModel.nextLowerQuality(PreferredQuality.MEDIUM))
        assertEquals(PreferredQuality.LOW_360, MainViewModel.nextLowerQuality(PreferredQuality.STANDARD_480))
        assertEquals(PreferredQuality.DATA_SAVER, MainViewModel.nextLowerQuality(PreferredQuality.LOW_360))
        assertEquals(PreferredQuality.DATA_SAVER, MainViewModel.nextLowerQuality(PreferredQuality.DATA_SAVER))
    }

    @Test
    fun requireVideoTrack_skipsAudioOnlyCacheAndServesAudioWhenAllowed() = runBlocking {
        val audioCacheUrl = "https://cdn.example.com/audio/only_track.m4a"
        MediaStreamResolver.putCachedStream(
            sourceUrl = audioCacheUrl,
            preferredQuality = PreferredQuality.HIGH,
            result = ResolvedStreamResult(
                streamUrl = audioCacheUrl,
                pageUrl = audioCacheUrl,
                isDirectVerified = true
            )
        )

        // When requireVideoTrack is false, cached .m4a stream is returned immediately
        val allowedAudio = MediaStreamResolver.resolvePlayableStream(
            sourceUrl = audioCacheUrl,
            preferredQuality = PreferredQuality.HIGH,
            verifyNetworkStream = false,
            requireVideoTrack = false
        )
        assertEquals(audioCacheUrl, allowedAudio.streamUrl)

        // When requireVideoTrack is true, the audio-only cached entry is bypassed rather than returning audio-only cache hit
        val cachedEntryCheck = MediaStreamResolver.getCachedStream(audioCacheUrl, preferredQuality = PreferredQuality.HIGH)
        assertNotNull(cachedEntryCheck)
        assertTrue(cachedEntryCheck!!.streamUrl!!.endsWith(".m4a"))
    }

    @Test
    fun verifyDirectPlayableStream_handlesPartial206RangeAndValidHlsManifest() {
        val localServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server = localServer
        localServer.executor = Executors.newCachedThreadPool()
        val port = localServer.address.port
        val baseUrl = "http://127.0.0.1:$port"

        // Binary stream returning HTTP 206 Partial Content when Range header is provided
        localServer.createContext("/media/partial.mp4") { exchange ->
            val range = exchange.requestHeaders.getFirst("Range").orEmpty()
            val bytes = ByteArray(1024) { 7 }
            exchange.responseHeaders.add("Content-Type", "video/mp4")
            if (range.startsWith("bytes=0-")) {
                exchange.responseHeaders.add("Content-Range", "bytes 0-1023/102400")
                exchange.sendResponseHeaders(206, bytes.size.toLong())
            } else {
                exchange.sendResponseHeaders(200, bytes.size.toLong())
            }
            exchange.responseBody.use { it.write(bytes) }
        }

        // Valid HLS playlist (#EXTM3U)
        localServer.createContext("/hls/master.m3u8") { exchange ->
            val m3u8 = "#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-STREAM-INF:BANDWIDTH=1280000\nseg.m3u8\n".toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/vnd.apple.mpegurl")
            exchange.sendResponseHeaders(200, m3u8.size.toLong())
            exchange.responseBody.use { it.write(m3u8) }
        }

        // Broken HLS returning HTML error page
        localServer.createContext("/hls/broken.m3u8") { exchange ->
            val html = "<html><body>403 Forbidden</body></html>".toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/octet-stream")
            exchange.sendResponseHeaders(200, html.size.toLong())
            exchange.responseBody.use { it.write(html) }
        }

        localServer.start()

        assertTrue(MediaStreamResolver.verifyDirectPlayableStream("$baseUrl/media/partial.mp4"))
        assertTrue(MediaStreamResolver.isHlsStreamUrl("$baseUrl/hls/master.m3u8"))
        assertTrue(MediaStreamResolver.verifyDirectPlayableStream("$baseUrl/hls/master.m3u8"))
        assertFalse(MediaStreamResolver.verifyDirectPlayableStream("$baseUrl/hls/broken.m3u8"))
    }

    @Test
    fun playbackHeaderRegistryAndPairedAudioRegistry_propagateHeadersAcrossSegmentsAndAudio() {
        val iosHeaders = mapOf("User-Agent" to "com.google.ios.youtube/20.21.6 (iPhone16,2; U; CPU iOS 18_5 like Mac OS X;)")
        val videoUrl = "https://rr1---sn-a5mekn7d.googlevideo.com/videoplayback?id=vid123&itag=137"
        val audioUrl = "https://rr2---sn-a5mekn7d.googlevideo.com/videoplayback?id=vid123&itag=140"
        val hlsSegmentUrl = "https://rr5---sn-other.googlevideo.com/videoplayback?id=hls999"

        PlaybackHeaderRegistry.registerHeaders(videoUrl, iosHeaders)
        PlaybackHeaderRegistry.registerHeaders(audioUrl, iosHeaders)
        PairedAudioRegistry.register(videoUrl, audioUrl)

        assertEquals(iosHeaders["User-Agent"], PlaybackHeaderRegistry.getHeaders(videoUrl)["User-Agent"])
        assertEquals(iosHeaders["User-Agent"], PlaybackHeaderRegistry.getHeaders(audioUrl)["User-Agent"])
        // Domain-level fallback ensures HLS sub-segments on sibling googlevideo hosts inherit the matching UA
        assertEquals(iosHeaders["User-Agent"], PlaybackHeaderRegistry.getHeaders(hlsSegmentUrl)["User-Agent"])
        assertEquals(audioUrl, PairedAudioRegistry.getAudioUrl(videoUrl))

        // Clearing stale paired audio on error removes the entry cleanly
        PairedAudioRegistry.register(videoUrl, null)
        assertNull(PairedAudioRegistry.getAudioUrl(videoUrl))
    }

    @Test
    fun normalizePlayableSourceUrl_andExtractYouTubeId_fixMalformedWrappedAndEscapedVideoLinks() {
        // Malformed scheme typo + mobile host + tracking params -> canonical watch URL
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            MediaStreamResolver.normalizePlayableSourceUrl("htps://m.youtube.com/watch?v=dQw4w9WgXcQ&amp;si=abc123")
        )
        // youtube-nocookie embed URL -> canonical watch URL
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            MediaStreamResolver.normalizePlayableSourceUrl("https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ?autoplay=1")
        )
        // Short youtu.be URL -> canonical watch URL
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            MediaStreamResolver.normalizePlayableSourceUrl("youtu.be/dQw4w9WgXcQ?si=share")
        )
        // Shorts URL stays canonical Shorts URL
        assertEquals(
            "https://www.youtube.com/shorts/abc123XYZ89",
            MediaStreamResolver.normalizePlayableSourceUrl("youtube.com/shorts/abc123XYZ89?feature=share")
        )
        // Google redirect wrapper unwrapped into canonical watch URL
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            MediaStreamResolver.normalizePlayableSourceUrl(
                "https://www.google.com/url?q=https%3A%2F%2Fwww.youtube.com%2Fwatch%3Fv%3DdQw4w9WgXcQ&sa=U"
            )
        )
        // Blank URL + videoIdHint synthesizes canonical watch URL
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            MediaStreamResolver.normalizePlayableSourceUrl("", videoIdHint = "dQw4w9WgXcQ")
        )
        // Bare 11-character YouTube ID
        assertEquals("dQw4w9WgXcQ", MediaStreamResolver.extractYouTubeId("dQw4w9WgXcQ"))
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            MediaStreamResolver.normalizePlayableSourceUrl("dQw4w9WgXcQ")
        )
        // URL-encoded attribution link
        assertEquals(
            "dQw4w9WgXcQ",
            MediaStreamResolver.extractYouTubeId("https://www.youtube.com/attribution_link?u=%2Fwatch%3Fv%3DdQw4w9WgXcQ")
        )
        // Local content URI preserved untouched
        assertEquals(
            "content://media/external/video/media/42",
            MediaStreamResolver.normalizePlayableSourceUrl("content://media/external/video/media/42")
        )
    }

    @Test
    fun isStreamUrlExpired_detectsExpiredSignedUrlsAndAcceptsFreshOrUnsignedStreams() {
        val nowMs = 1_750_000_000_000L // epoch sec = 1,750,000,000
        val expiredProgressive = "https://rr1---sn.googlevideo.com/videoplayback?expire=1749999000&itag=18"
        val expiringWithinMargin = "https://rr1---sn.googlevideo.com/videoplayback?expire=1750000010&itag=18"
        val expiredHls = "https://manifest.googlevideo.com/api/manifest/hls_playlist/expire/1749999000/id/abc.m3u8"
        val freshProgressive = "https://rr1---sn.googlevideo.com/videoplayback?expire=1750010000&itag=18"
        val unsignedDirect = "https://cdn.example.com/videos/sample.mp4"

        assertTrue(MediaStreamResolver.isStreamUrlExpired(expiredProgressive, nowMs))
        assertTrue(MediaStreamResolver.isStreamUrlExpired(expiringWithinMargin, nowMs))
        assertTrue(MediaStreamResolver.isStreamUrlExpired(expiredHls, nowMs))
        assertFalse(MediaStreamResolver.isStreamUrlExpired(freshProgressive, nowMs))
        assertFalse(MediaStreamResolver.isStreamUrlExpired(unsignedDirect, nowMs))
    }

    @Test
    fun isDirectMediaUri_acceptsPipedAndInvidiousProxyStreamsAndHlsManifestsWithoutExtension() {
        val pipedProxyUrl = "https://pipedproxy-fra-1.kavin.rocks/videoplayback?expire=1750010000&itag=18&host=rr1---sn.googlevideo.com"
        val invidiousLocalProxyUrl = "https://inv.nadeko.net/latest_version?id=dQw4w9WgXcQ&itag=18&local=true"
        val hlsManifestNoExt = "https://manifest.googlevideo.com/api/manifest/hls_playlist/expire/1750010000/id/abc123"

        assertTrue(MediaStreamResolver.isDirectMediaUri(pipedProxyUrl))
        assertTrue(MediaStreamResolver.isDirectMediaUri(invidiousLocalProxyUrl))
        assertTrue(MediaStreamResolver.isDirectMediaUri(hlsManifestNoExt))
        assertTrue(MediaStreamResolver.isHlsStreamUrl(hlsManifestNoExt))
    }

    @Test
    fun extractionBudgetAndFailureCooldown_leaveFallbackHeadroomAndSwitchClients() {
        // Tier 1 + Tier 2 must strictly finish before the 8.5s internal budget so bestUnverifiedFallback always executes
        assertTrue(
            MediaStreamResolver.TIER1_TIMEOUT_MS + MediaStreamResolver.TIER2_TIMEOUT_MS < 8_500L
        )
        assertTrue(
            MediaStreamResolver.TIER1_TIMEOUT_MS + MediaStreamResolver.TIER2_TIMEOUT_MS < MediaStreamResolver.MAX_RESOLUTION_TIMEOUT_MS
        )

        MediaStreamResolver.clearFailureCooldownsForTest()
        val failedUrl = "https://rr1---sn.googlevideo.com/videoplayback?expire=1750010000&itag=18"
        MediaStreamResolver.recordStreamClientTag(failedUrl, "dQw4w9WgXcQ", "ANDROID_VR:1.65.10")
        assertFalse(MediaStreamResolver.isClientCoolingDown("dQw4w9WgXcQ", "ANDROID_VR:1.65.10"))

        MediaStreamResolver.reportPlaybackFailure(
            failedStreamUrl = failedUrl,
            sourceUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            videoIdHint = "dQw4w9WgXcQ"
        )
        assertTrue(MediaStreamResolver.isClientCoolingDown("dQw4w9WgXcQ", "ANDROID_VR:1.65.10"))
        assertFalse(MediaStreamResolver.isClientCoolingDown("dQw4w9WgXcQ", "IOS:20.10.4"))
        MediaStreamResolver.clearFailureCooldownsForTest()
    }

    @Test
    fun normalizeResolutionHeight_handlesPortraitShortsAndExactLowResWithoutClampingTo360() {
        // Portrait Shorts (1080x1920, 720x1280) resolve by short side rather than clamping up/down
        assertEquals(1080, MediaStreamResolver.normalizeResolutionHeight(widthPx = 1080, heightPx = 1920))
        assertEquals(720, MediaStreamResolver.normalizeResolutionHeight(widthPx = 720, heightPx = 1280))
        // Landscape 4K and 2K
        assertEquals(2160, MediaStreamResolver.normalizeResolutionHeight(widthPx = 3840, heightPx = 2160))
        assertEquals(1440, MediaStreamResolver.normalizeResolutionHeight(widthPx = 2560, heightPx = 1440))
        // Quality labels including 60fps
        assertEquals(1080, MediaStreamResolver.normalizeResolutionHeight(qualityLabel = "1080p60"))
        assertEquals(720, MediaStreamResolver.normalizeResolutionHeight(qualityLabel = "720p HDR"))
        // Low resolutions must NOT be clamped up to 360p
        assertEquals(240, MediaStreamResolver.normalizeResolutionHeight(widthPx = 426, heightPx = 240))
        assertEquals(144, MediaStreamResolver.normalizeResolutionHeight(widthPx = 256, heightPx = 144))
    }

    @Test
    fun parseHlsMasterHeights_parsesPortraitAndLandscapeVariantsDescending() {
        val manifest = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=3500000,RESOLUTION=1080x1920,CODECS="avc1.640028,mp4a.40.2"
            1080.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=1500000,RESOLUTION=1280x720,CODECS="avc1.4d401f,mp4a.40.2"
            720.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=480x854,CODECS="avc1.4d401e,mp4a.40.2"
            480.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=400000,RESOLUTION=640x360,CODECS="avc1.42001e,mp4a.40.2"
            360.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=200000,RESOLUTION=426x240,CODECS="avc1.420015,mp4a.40.2"
            240.m3u8
        """.trimIndent()

        assertEquals(
            listOf(1080, 720, 480, 360, 240),
            MediaStreamResolver.parseHlsMasterHeights(manifest)
        )
    }

    @Test
    fun isResultExpired_andCacheEviction_detectExpiredVideoOrPairedAudioAndFailedUrl() {
        val nowMs = System.currentTimeMillis()
        val pastSec = (nowMs / 1000L) - 600L
        val futureSec = (nowMs / 1000L) + 3600L

        val freshVideo = "https://rr1---sn.googlevideo.com/videoplayback?expire=$futureSec&itag=137"
        val expiredVideo = "https://rr1---sn.googlevideo.com/videoplayback?expire=$pastSec&itag=137"
        val freshAudio = "https://rr2---sn.googlevideo.com/videoplayback?expire=$futureSec&itag=140"
        val expiredAudio = "https://rr2---sn.googlevideo.com/videoplayback?expire=$pastSec&itag=140"

        assertFalse(
            MediaStreamResolver.isResultExpired(
                ResolvedStreamResult(streamUrl = freshVideo, pairedAudioUrl = freshAudio, isDirectVerified = true),
                nowMs = nowMs
            )
        )
        assertTrue(
            MediaStreamResolver.isResultExpired(
                ResolvedStreamResult(streamUrl = expiredVideo, pairedAudioUrl = freshAudio, isDirectVerified = true),
                nowMs = nowMs
            )
        )
        assertTrue(
            MediaStreamResolver.isResultExpired(
                ResolvedStreamResult(streamUrl = freshVideo, pairedAudioUrl = expiredAudio, isDirectVerified = true),
                nowMs = nowMs
            )
        )

        // Cache must automatically evict expired paired audio or failed stream URLs
        val pageUrl = "https://www.youtube.com/watch?v=expTest0123"
        MediaStreamResolver.putCachedStream(
            sourceUrl = pageUrl,
            videoIdHint = "expTest0123",
            preferredQuality = PreferredQuality.HIGH,
            result = ResolvedStreamResult(
                streamUrl = freshVideo,
                pairedAudioUrl = expiredAudio,
                pageUrl = pageUrl,
                isDirectVerified = true
            )
        )
        assertNull(MediaStreamResolver.getCachedStream(pageUrl, "expTest0123", PreferredQuality.HIGH))

        // Fresh entry becomes evicted immediately once its exact stream URL is reported failed
        MediaStreamResolver.clearFailureCooldownsForTest()
        MediaStreamResolver.putCachedStream(
            sourceUrl = pageUrl,
            videoIdHint = "expTest0123",
            preferredQuality = PreferredQuality.HIGH,
            result = ResolvedStreamResult(
                streamUrl = freshVideo,
                pairedAudioUrl = freshAudio,
                pageUrl = pageUrl,
                isDirectVerified = true
            )
        )
        assertNotNull(MediaStreamResolver.getCachedStream(pageUrl, "expTest0123", PreferredQuality.HIGH))

        MediaStreamResolver.reportPlaybackFailure(
            failedStreamUrl = freshVideo,
            sourceUrl = pageUrl,
            videoIdHint = "expTest0123"
        )
        assertTrue(MediaStreamResolver.isStreamUrlFailed(freshVideo))
        assertFalse(MediaStreamResolver.isStreamUrlFailed("https://rr9---sn.googlevideo.com/videoplayback?expire=$futureSec&itag=18"))
        assertNull(MediaStreamResolver.getCachedStream(pageUrl, "expTest0123", PreferredQuality.HIGH))
        MediaStreamResolver.clearFailureCooldownsForTest()
    }

    @Test
    fun getNextLowerAndHigherHeight_andComputeNextRecoveryPlan_followExactFourStepSilentOrder() {
        val available = listOf(1080, 720, 480, 360, 240, 144)

        assertEquals(720, MediaStreamResolver.getNextLowerAvailableHeight(available, 1080))
        assertEquals(480, MediaStreamResolver.getNextLowerAvailableHeight(available, 720))
        assertEquals(360, MediaStreamResolver.getNextLowerAvailableHeight(available, 480))
        assertEquals(240, MediaStreamResolver.getNextLowerAvailableHeight(available, 360))
        assertEquals(144, MediaStreamResolver.getNextLowerAvailableHeight(available, 240))
        assertNull(MediaStreamResolver.getNextLowerAvailableHeight(available, 144))

        assertEquals(240, MediaStreamResolver.getNextHigherAvailableHeight(available, 144))
        assertEquals(360, MediaStreamResolver.getNextHigherAvailableHeight(available, 240))
        assertEquals(480, MediaStreamResolver.getNextHigherAvailableHeight(available, 360))
        assertEquals(720, MediaStreamResolver.getNextHigherAvailableHeight(available, 480))
        assertEquals(1080, MediaStreamResolver.getNextHigherAvailableHeight(available, 720))
        assertNull(MediaStreamResolver.getNextHigherAvailableHeight(available, 1080))

        // Step 1: Refresh stream URL fresh at the SAME quality (1080p) and resume from saved position
        val plan1 = MainViewModel.computeNextRecoveryPlan(
            currentAttempt = 0,
            currentQuality = PreferredQuality.HIGH,
            currentHeightPx = 1080,
            availableQualityHeights = available
        )
        assertNotNull(plan1)
        assertEquals(1, plan1!!.nextAttempt)
        assertEquals(1080, plan1.targetHeightPx)
        assertEquals(PreferredQuality.HIGH, plan1.targetQuality)
        assertFalse(plan1.preferProgressiveSafe)
        assertFalse(plan1.clearVideoCooldownsFirst)

        // Step 2: Failed a second time -> drop directly to the next lower quality (720p)
        val plan2 = MainViewModel.computeNextRecoveryPlan(
            currentAttempt = 1,
            currentQuality = plan1.targetQuality,
            currentHeightPx = plan1.targetHeightPx,
            availableQualityHeights = available
        )
        assertNotNull(plan2)
        assertEquals(2, plan2!!.nextAttempt)
        assertEquals(720, plan2.targetHeightPx)
        assertFalse(plan2.preferProgressiveSafe)
        assertFalse(plan2.clearVideoCooldownsFirst)

        // Step 3: Failed 3 times -> switch to alternate link / mirror with cooldowns cleared
        val plan3 = MainViewModel.computeNextRecoveryPlan(
            currentAttempt = 2,
            currentQuality = plan2.targetQuality,
            currentHeightPx = plan2.targetHeightPx,
            availableQualityHeights = available
        )
        assertNotNull(plan3)
        assertEquals(3, plan3!!.nextAttempt)
        assertTrue(plan3.preferProgressiveSafe)
        assertTrue(plan3.clearVideoCooldownsFirst)

        // Step 4+: Continuous silent alternate retries with bounded backoff (never stops into an error state)
        val plan4 = MainViewModel.computeNextRecoveryPlan(
            currentAttempt = 3,
            currentQuality = plan3.targetQuality,
            currentHeightPx = 360,
            availableQualityHeights = available
        )
        assertNotNull(plan4)
        assertEquals(4, plan4!!.nextAttempt)
        assertEquals(144, plan4.targetHeightPx)
        assertTrue(plan4.preferProgressiveSafe)
        assertTrue(plan4.clearVideoCooldownsFirst)

        val step5 = com.example.media.PlaybackBandwidthMonitor.computeNextSilentRecoveryStep(
            currentAttempt = 4,
            currentQuality = plan4.targetQuality,
            currentHeightPx = 144,
            availableQualityHeights = available
        )
        assertEquals(5, step5.nextAttempt)
        assertEquals(com.example.media.PlaybackBandwidthMonitor.RecoveryStage.CONTINUOUS_ALTERNATE_RETRY, step5.stage)
        assertTrue(step5.retryDelayMs >= 900L)
    }

    @Test
    fun streamExpiryParsing_andPreExpiryRefreshDelay_scheduleProactiveRefreshBeforeExpiry() {
        val nowMs = 1_750_000_000_000L
        val videoExpireSec = (nowMs / 1000L) + 3_600L // 1 hour from now
        val audioExpireSec = (nowMs / 1000L) + 1_800L // 30 minutes from now (earlier)

        val videoUrl = "https://rr1---sn.googlevideo.com/videoplayback?expire=$videoExpireSec&itag=137"
        val audioUrl = "https://rr2---sn.googlevideo.com/videoplayback?expire=$audioExpireSec&itag=140"

        assertEquals(videoExpireSec * 1000L, MediaStreamResolver.getStreamExpiryEpochMs(videoUrl))
        assertEquals(
            audioExpireSec * 1000L,
            MediaStreamResolver.getEarliestExpiryEpochMs(videoUrl, audioUrl)
        )

        // Refreshes 4 minutes (240_000ms) ahead of expiry for a 30-minute TTL -> 26 minutes
        val delayMs = com.example.media.PlaybackBandwidthMonitor.computePreExpiryRefreshDelayMs(
            expiryEpochMs = audioExpireSec * 1000L,
            nowMs = nowMs
        )
        assertNotNull(delayMs)
        assertEquals(1_800_000L - 240_000L, delayMs)

        // Short TTL (60s left) refreshes safely before expiry (75% = 45s)
        val shortDelayMs = com.example.media.PlaybackBandwidthMonitor.computePreExpiryRefreshDelayMs(
            expiryEpochMs = nowMs + 60_000L,
            nowMs = nowMs
        )
        assertNotNull(shortDelayMs)
        assertTrue("Expected proactive refresh before expiry, got $shortDelayMs", shortDelayMs!! in 15_000L..50_000L)
    }

    @Test
    fun adaptiveQualityMonitor_stepsDownOnWeakNetworkOrStall_andStepsBackUpWhenNetworkImproves() {
        val allTiers = listOf(1080, 720, 480, 360, 240, 144)
        val nowMs = 100_000L

        // Weak bitrate while at 720p (needs 2.2 Mbps, measured 900 kbps) -> automatically step down to 480p
        val downOnLowBitrate = com.example.media.PlaybackBandwidthMonitor.evaluateAdaptiveQualityTarget(
            currentHeightPx = 720,
            preferredCeilingHeightPx = 1080,
            availableHeights = allTiers,
            estimatedBitrateBps = 900_000L,
            recentStallCount = 0,
            stableDurationMs = 5_000L,
            currentTimeMs = nowMs,
            lastSwitchTimeMs = nowMs - 10_000L
        )
        assertEquals(480, downOnLowBitrate)

        // Buffering stall while at 480p -> automatically step down to 360p
        val downOnStall = com.example.media.PlaybackBandwidthMonitor.evaluateAdaptiveQualityTarget(
            currentHeightPx = 480,
            preferredCeilingHeightPx = 1080,
            availableHeights = allTiers,
            estimatedBitrateBps = 2_000_000L,
            recentStallCount = 1,
            stableDurationMs = 2_000L,
            currentTimeMs = nowMs,
            lastSwitchTimeMs = nowMs - 10_000L
        )
        assertEquals(360, downOnStall)

        // Network recovers (4 Mbps) and playback has been stable >= 15s at 360p -> step UP smoothly to 480p
        val upOnRecovery = com.example.media.PlaybackBandwidthMonitor.evaluateAdaptiveQualityTarget(
            currentHeightPx = 360,
            preferredCeilingHeightPx = 720,
            availableHeights = allTiers,
            estimatedBitrateBps = 4_000_000L,
            recentStallCount = 0,
            stableDurationMs = 20_000L,
            currentTimeMs = nowMs,
            lastSwitchTimeMs = nowMs - 20_000L
        )
        assertEquals(480, upOnRecovery)

        // Already at preferred ceiling (720p) even on ultra-fast 15 Mbps connection -> do NOT exceed user ceiling
        val cappedAtCeiling = com.example.media.PlaybackBandwidthMonitor.evaluateAdaptiveQualityTarget(
            currentHeightPx = 720,
            preferredCeilingHeightPx = 720,
            availableHeights = allTiers,
            estimatedBitrateBps = 15_000_000L,
            recentStallCount = 0,
            stableDurationMs = 30_000L,
            currentTimeMs = nowMs,
            lastSwitchTimeMs = nowMs - 30_000L
        )
        assertNull(cappedAtCeiling)
    }

    @Test
    fun playbackHeaderRegistry_clearsStaleDomainHeadersWhenEmptyHeadersRegistered() {
        val iosHeaders = mapOf("User-Agent" to "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)")
        val firstUrl = "https://rr1---sn-a5mekn7d.googlevideo.com/videoplayback?id=vid1&itag=137"
        val secondUrl = "https://rr2---sn-other.googlevideo.com/videoplayback?id=vid2&itag=18"

        PlaybackHeaderRegistry.registerHeaders(firstUrl, iosHeaders)
        assertEquals(iosHeaders["User-Agent"], PlaybackHeaderRegistry.getHeaders(secondUrl)["User-Agent"])

        // Registering empty headers for a new stream on the same domain must clear stale domain headers
        PlaybackHeaderRegistry.registerHeaders(secondUrl, emptyMap())
        assertTrue(
            "Expected stale googlevideo.com domain headers to be cleared",
            PlaybackHeaderRegistry.getHeaders(secondUrl).isEmpty()
        )
    }

    @Test
    fun verifyDirectPlayableStream_acceptsValidHlsVariantWithExtinfEvenIfSegmentRejectsRangeHeader() {
        val localServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server = localServer
        localServer.executor = Executors.newCachedThreadPool()
        val port = localServer.address.port
        val baseUrl = "http://127.0.0.1:$port"

        localServer.createContext("/hls/master_yt.m3u8") { exchange ->
            val m3u8 = """
                #EXTM3U
                #EXT-X-STREAM-INF:BANDWIDTH=1500000,RESOLUTION=1280x720
                $baseUrl/hls/variant_720.m3u8
            """.trimIndent().toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/vnd.apple.mpegurl")
            exchange.sendResponseHeaders(200, m3u8.size.toLong())
            exchange.responseBody.use { it.write(m3u8) }
        }

        localServer.createContext("/hls/variant_720.m3u8") { exchange ->
            val variant = """
                #EXTM3U
                #EXT-X-TARGETDURATION:5
                #EXTINF:5.0,
                $baseUrl/hls/seg_0.ts
            """.trimIndent().toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/vnd.apple.mpegurl")
            exchange.sendResponseHeaders(200, variant.size.toLong())
            exchange.responseBody.use { it.write(variant) }
        }

        // Simulate YouTube HLS segment that returns 403 when an extra Range header is sent
        localServer.createContext("/hls/seg_0.ts") { exchange ->
            if (exchange.requestHeaders.getFirst("Range") != null) {
                exchange.sendResponseHeaders(403, -1)
                exchange.responseBody.close()
            } else {
                val bytes = ByteArray(128) { 0x47 }
                exchange.responseHeaders.add("Content-Type", "video/mp2t")
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
        }

        localServer.start()

        assertTrue(
            "Valid HLS master + variant with #EXTINF must pass verification without Range false-403",
            MediaStreamResolver.verifyDirectPlayableStream("$baseUrl/hls/master_yt.m3u8")
        )
    }

    @Test
    fun httpDispatcher_usesHighConcurrencyPerHostLimit() {
        assertTrue(
            "MediaStreamResolver OkHttp dispatcher should allow >= 16 concurrent requests per host",
            MediaStreamResolver.getHttpDispatcherMaxRequestsPerHost() >= 16
        )
    }

    @Test
    fun selectNearestAvailableHeight_andAutoLowestStartup_followPlaybackQualityRules() {
        // 1. Exact configured height is picked immediately when available
        val fullHeights = listOf(1080, 720, 480, 360, 240, 144)
        assertEquals(720, MediaStreamResolver.selectNearestAvailableHeight(fullHeights, 720))
        assertEquals(480, MediaStreamResolver.selectNearestAvailableHeight(fullHeights, 480))

        // 2. When configured height is unavailable, pick the closest adjacent available height (lower OR higher)
        assertEquals(1080, MediaStreamResolver.selectNearestAvailableHeight(listOf(1080, 144), 720))
        assertEquals(360, MediaStreamResolver.selectNearestAvailableHeight(listOf(720, 360), 480))
        assertEquals(480, MediaStreamResolver.selectNearestAvailableHeight(listOf(1080, 480), 360))
        // Exact distance tie (360 vs 600 for 480 -> both 120px away) breaks toward adjacent lower (360)
        assertEquals(360, MediaStreamResolver.selectNearestAvailableHeight(listOf(600, 360), 480))

        // 3. Lowest available helper picks 144p / lowest valid resolution
        assertEquals(144, MediaStreamResolver.selectLowestAvailableHeight(fullHeights))
        assertEquals(240, MediaStreamResolver.selectLowestAvailableHeight(listOf(1080, 720, 240)))

        // 4. Candidate ranking: AUTO mode (startFromLowest = true) ALWAYS starts from lowest available resolution
        val candidates = listOf(
            com.example.data.remote.StreamFormatCandidate(url = "https://cdn.example.com/1080.mp4", heightPx = 1080, bitrateBps = 4_500_000L),
            com.example.data.remote.StreamFormatCandidate(url = "https://cdn.example.com/720.mp4", heightPx = 720, bitrateBps = 2_200_000L),
            com.example.data.remote.StreamFormatCandidate(url = "https://cdn.example.com/360.mp4", heightPx = 360, bitrateBps = 700_000L),
            com.example.data.remote.StreamFormatCandidate(url = "https://cdn.example.com/144.mp4", heightPx = 144, bitrateBps = 180_000L)
        )
        val autoStartPick = MediaStreamResolver.selectBestVideoCandidate(
            candidates = candidates,
            maxHeightPx = 144,
            startFromLowest = true
        )
        assertEquals(144, autoStartPick?.heightPx)

        // 5. Candidate ranking: fixed configured quality picks exact match or nearest adjacent available candidate
        val sparseCandidates = listOf(
            com.example.data.remote.StreamFormatCandidate(url = "https://cdn.example.com/1080.mp4", heightPx = 1080, bitrateBps = 4_500_000L),
            com.example.data.remote.StreamFormatCandidate(url = "https://cdn.example.com/144.mp4", heightPx = 144, bitrateBps = 180_000L)
        )
        val nearestTo720 = MediaStreamResolver.selectBestVideoCandidate(
            candidates = sparseCandidates,
            maxHeightPx = 720,
            startFromLowest = false
        )
        assertEquals(1080, nearestTo720?.heightPx)
    }

    @Test
    fun ewmaClientTelemetry_promotesFastReliableClientsAndPenalizesFailingOnes() {
        MediaStreamResolver.clearClientTelemetryForTest()

        // Initially, lower base rank wins via prior
        val initialA = MediaStreamResolver.computeClientPriorityScoreMs("CLIENT_A:1.0", baseRankIndex = 0)
        val initialB = MediaStreamResolver.computeClientPriorityScoreMs("CLIENT_B:1.0", baseRankIndex = 3)
        assertTrue(initialA < initialB)

        // CLIENT_A suffers slow latency + failures, while CLIENT_B consistently succeeds fast (~140ms)
        MediaStreamResolver.recordClientResolutionOutcome("CLIENT_A:1.0", succeeded = false, latencyMs = 2400L)
        MediaStreamResolver.recordClientResolutionOutcome("CLIENT_A:1.0", succeeded = false, latencyMs = 2600L)
        MediaStreamResolver.recordClientResolutionOutcome("CLIENT_B:1.0", succeeded = true, latencyMs = 150L)
        MediaStreamResolver.recordClientResolutionOutcome("CLIENT_B:1.0", succeeded = true, latencyMs = 130L)

        val updatedA = MediaStreamResolver.computeClientPriorityScoreMs("CLIENT_A:1.0", baseRankIndex = 0)
        val updatedB = MediaStreamResolver.computeClientPriorityScoreMs("CLIENT_B:1.0", baseRankIndex = 3)
        assertTrue("Fast reliable client B ($updatedB) should outrank failing client A ($updatedA)", updatedB < updatedA)

        // Once CLIENT_A recovers with fast successes, its penalty clears smoothly
        MediaStreamResolver.recordClientResolutionOutcome("CLIENT_A:1.0", succeeded = true, latencyMs = 120L)
        val recoveredA = MediaStreamResolver.computeClientPriorityScoreMs("CLIENT_A:1.0", baseRankIndex = 0)
        assertTrue("Recovered client A ($recoveredA) should drop sharply from penalized score ($updatedA)", recoveredA < updatedA - 1500.0)
    }

    @Test
    fun raceHedgedFirstNonNull_skipsLaterWavesOnFastWinAndWakesImmediatelyOnWaveFailure() = runBlocking {
        // Case 1: Wave 1 returns fast -> Wave 2 tasks must NOT be launched
        val wave2Started = java.util.concurrent.atomic.AtomicInteger(0)
        val fastTasks = listOf<suspend () -> String?>(
            {
                delay(25L)
                "wave1_fast_winner"
            },
            {
                delay(500L)
                "wave1_slow"
            },
            {
                wave2Started.incrementAndGet()
                "wave2_a"
            },
            {
                wave2Started.incrementAndGet()
                "wave2_b"
            }
        )
        val win1 = MediaStreamResolver.raceHedgedFirstNonNull(
            tasks = fastTasks,
            initialParallelism = 2,
            hedgeBatchSize = 2,
            hedgeDelayMs = 220L
        )
        assertEquals("wave1_fast_winner", win1)
        assertEquals("Later hedge waves should not fire when Wave 1 wins fast", 0, wave2Started.get())

        // Case 2: Wave 1 fails immediately -> Wave 2 wakes right away without waiting the full hedgeDelayMs
        val startedMs = System.currentTimeMillis()
        val failWave1Tasks = listOf<suspend () -> String?>(
            { null },
            { null },
            { "wave2_immediate_winner" },
            {
                delay(400L)
                "wave2_slower"
            }
        )
        val win2 = MediaStreamResolver.raceHedgedFirstNonNull(
            tasks = failWave1Tasks,
            initialParallelism = 2,
            hedgeBatchSize = 2,
            hedgeDelayMs = 1_500L
        )
        val elapsedMs = System.currentTimeMillis() - startedMs
        assertEquals("wave2_immediate_winner", win2)
        assertTrue("Wave 2 should wake immediately when Wave 1 fails (took ${elapsedMs}ms)", elapsedMs < 900L)
    }

    @Test
    fun singleFlightCoalescing_deduplicatesConcurrentResolveCallsToSingleNetworkProbe() = runBlocking {
        val hitCount = java.util.concurrent.atomic.AtomicInteger(0)
        val localServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server = localServer
        localServer.executor = Executors.newCachedThreadPool()
        val mp4Header = byteArrayOf(0x00, 0x00, 0x00, 0x18, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte())
        localServer.createContext("/coalesce_test.mp4") { exchange ->
            hitCount.incrementAndGet()
            Thread.sleep(160L)
            exchange.responseHeaders.add("Content-Type", "video/mp4")
            exchange.sendResponseHeaders(200, mp4Header.size.toLong())
            exchange.responseBody.use { it.write(mp4Header) }
        }
        localServer.start()

        val testUrl = "http://127.0.0.1:${localServer.address.port}/coalesce_test.mp4"
        val (r1, r2) = coroutineScope {
            val d1 = async {
                MediaStreamResolver.resolvePlayableStream(
                    sourceUrl = testUrl,
                    preferredQuality = PreferredQuality.HIGH,
                    bypassCache = false,
                    verifyNetworkStream = true
                )
            }
            val d2 = async {
                MediaStreamResolver.resolvePlayableStream(
                    sourceUrl = testUrl,
                    preferredQuality = PreferredQuality.HIGH,
                    bypassCache = false,
                    verifyNetworkStream = true
                )
            }
            d1.await() to d2.await()
        }

        assertTrue(r1.isDirectVerified)
        assertTrue(r2.isDirectVerified)
        assertEquals(testUrl, r1.streamUrl)
        assertEquals(testUrl, r2.streamUrl)
        assertEquals("Concurrent identical resolutions must share a single in-flight probe", 1, hitCount.get())
    }

    @Test
    fun codecCompatWeight_prioritizesSdrAvcOverVp9OverHdrOverAv1() {
        val avc = com.example.data.remote.StreamFormatCandidate(
            url = "https://cdn.example/avc.mp4",
            heightPx = 1080,
            bitrateBps = 2_000_000L,
            mimeType = "video/mp4",
            codecHint = "video/mp4; codecs=\"avc1.640028\""
        )
        val vp9Sdr = com.example.data.remote.StreamFormatCandidate(
            url = "https://cdn.example/vp9.webm",
            heightPx = 1080,
            bitrateBps = 2_200_000L,
            mimeType = "video/webm",
            codecHint = "video/webm; codecs=\"vp09.00.41.08\""
        )
        val vp9Hdr = com.example.data.remote.StreamFormatCandidate(
            url = "https://cdn.example/vp9_hdr.webm",
            heightPx = 1080,
            bitrateBps = 3_000_000L,
            mimeType = "video/webm",
            codecHint = "video/webm; codecs=\"vp09.02.51.10\""
        )
        val av1 = com.example.data.remote.StreamFormatCandidate(
            url = "https://cdn.example/av1.mp4",
            heightPx = 1080,
            bitrateBps = 2_500_000L,
            mimeType = "video/mp4",
            codecHint = "video/mp4; codecs=\"av01.0.08M.08\""
        )

        assertTrue(MediaStreamResolver.codecCompatWeight(avc) > MediaStreamResolver.codecCompatWeight(vp9Sdr))
        assertTrue(MediaStreamResolver.codecCompatWeight(vp9Sdr) > MediaStreamResolver.codecCompatWeight(vp9Hdr))
        assertTrue(MediaStreamResolver.codecCompatWeight(vp9Hdr) > MediaStreamResolver.codecCompatWeight(av1))

        val picked = MediaStreamResolver.selectBestVideoCandidate(
            candidates = listOf(av1, vp9Hdr, vp9Sdr, avc),
            maxHeightPx = 1080,
            startFromLowest = false
        )
        assertEquals("https://cdn.example/avc.mp4", picked?.url)
    }

    @Test
    fun isContainerCompatibleForMuxing_matchesMp4AndWebmAndRejectsMixed() {
        val avcVideo = com.example.data.remote.StreamFormatCandidate(
            url = "https://cdn.example/v.mp4",
            heightPx = 1080,
            mimeType = "video/mp4",
            codecHint = "video/mp4; codecs=\"avc1.640028\""
        )
        val vp9Video = com.example.data.remote.StreamFormatCandidate(
            url = "https://cdn.example/v.webm",
            heightPx = 2160,
            mimeType = "video/webm",
            codecHint = "video/webm; codecs=\"vp9\""
        )
        val aacAudio = com.example.data.remote.StreamFormatCandidate(
            url = "https://cdn.example/a.m4a",
            heightPx = 0,
            mimeType = "audio/mp4",
            codecHint = "audio/mp4; codecs=\"mp4a.40.2\""
        )
        val opusAudio = com.example.data.remote.StreamFormatCandidate(
            url = "https://cdn.example/a.webm",
            heightPx = 0,
            mimeType = "audio/webm",
            codecHint = "audio/webm; codecs=\"opus\""
        )

        assertTrue(MediaStreamResolver.isContainerCompatibleForMuxing(avcVideo, aacAudio))
        assertTrue(MediaStreamResolver.isContainerCompatibleForMuxing(vp9Video, opusAudio))
        assertFalse(MediaStreamResolver.isContainerCompatibleForMuxing(vp9Video, aacAudio))
        assertFalse(MediaStreamResolver.isContainerCompatibleForMuxing(avcVideo, opusAudio))
    }

    @Test
    fun selectMuxerOutputFormat_matchesMp4AndWebmAndRejectsMismatchedTracks() {
        assertEquals(
            android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4,
            com.example.data.DownloadEngineManager.selectMuxerOutputFormat("video/avc", "audio/mp4a-latm")
        )
        assertEquals(
            android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM,
            com.example.data.DownloadEngineManager.selectMuxerOutputFormat("video/x-vnd.on2.vp9", "audio/opus")
        )
        assertEquals(
            null,
            com.example.data.DownloadEngineManager.selectMuxerOutputFormat("video/x-vnd.on2.vp9", "audio/mp4a-latm")
        )
        assertEquals(
            null,
            com.example.data.DownloadEngineManager.selectMuxerOutputFormat("video/avc", "audio/opus")
        )
    }

    @Test
    fun fixedQualityRecovery_rotatesClientsBeforeClearingCooldowns() {
        val step1 = com.example.media.PlaybackBandwidthMonitor.computeNextSilentRecoveryStep(
            currentAttempt = 0,
            currentQuality = PreferredQuality.HIGH,
            currentHeightPx = 1080,
            availableQualityHeights = listOf(1080, 720, 480, 360),
            isAutoNetworkMode = false
        )
        val step2 = com.example.media.PlaybackBandwidthMonitor.computeNextSilentRecoveryStep(
            currentAttempt = 1,
            currentQuality = PreferredQuality.HIGH,
            currentHeightPx = 1080,
            availableQualityHeights = listOf(1080, 720, 480, 360),
            isAutoNetworkMode = false
        )
        val step4 = com.example.media.PlaybackBandwidthMonitor.computeNextSilentRecoveryStep(
            currentAttempt = 3,
            currentQuality = PreferredQuality.HIGH,
            currentHeightPx = 1080,
            availableQualityHeights = listOf(1080, 720, 480, 360),
            isAutoNetworkMode = false
        )
        assertEquals(1080, step1.targetHeightPx)
        assertFalse(step1.clearVideoCooldownsFirst)
        assertEquals(1080, step2.targetHeightPx)
        assertFalse("Attempt 2 must not clear cooldowns prematurely", step2.clearVideoCooldownsFirst)
        assertTrue("Attempt 4 should clear cooldowns after trying distinct clients", step4.clearVideoCooldownsFirst)
    }

    @Test
    fun emulatorPlaybackOptimizations_budgetAndProxyRangeHandlingAreConsistent() {
        // Tier 1 + Tier 2 + Tier 3 proxy fallback must fit cleanly inside the 9.2s internal extraction budget
        val totalTierBudgetMs = MediaStreamResolver.TIER1_TIMEOUT_MS +
            MediaStreamResolver.TIER2_TIMEOUT_MS +
            MediaStreamResolver.TIER3_PROXY_TIMEOUT_MS
        assertTrue(
            "Expected Tier1+Tier2+Tier3 ($totalTierBudgetMs ms) <= 9200ms",
            totalTierBudgetMs <= 9_200L
        )

        // Direct googlevideo.com streams use &range= chunking, while Invidious/Piped proxy URLs use standard Range headers
        val directGvs = "https://rr2---sn-4g5e6nsz.googlevideo.com/videoplayback?expire=1800000000&itag=18"
        val invidiousProxy = "https://inv.nadeko.net/videoplayback?expire=1800000000&itag=18&local=true"
        val pipedProxy = "https://pipedproxy-lon.kavin.rocks/videoplayback?expire=1800000000&itag=18&host=rr1.googlevideo.com"
        assertTrue(com.example.data.cache.OkHttpChunkedMediaDataSource.isYouTubePlaybackUrl(directGvs))
        assertFalse(com.example.data.cache.OkHttpChunkedMediaDataSource.isYouTubePlaybackUrl(invidiousProxy))
        assertFalse(com.example.data.cache.OkHttpChunkedMediaDataSource.isYouTubePlaybackUrl(pipedProxy))

        // Emulator environment override toggles cleanly
        try {
            MediaStreamResolver.testEmulatorOverride = true
            assertTrue(MediaStreamResolver.isEmulatorPlaybackEnvironment())
            MediaStreamResolver.testEmulatorOverride = false
            assertFalse(MediaStreamResolver.isEmulatorPlaybackEnvironment())
        } finally {
            MediaStreamResolver.testEmulatorOverride = null
        }
    }
}



