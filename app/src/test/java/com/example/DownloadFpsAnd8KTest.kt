package com.example

import com.example.data.DownloadEngineManager
import com.example.data.local.LocalMediaScanner
import com.example.data.remote.HlsMasterVariant
import com.example.data.remote.MediaStreamResolver
import com.example.data.remote.StreamFormatCandidate
import com.example.model.PreferredQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadFpsAnd8KTest {

    @Test
    fun preferredQuality_mapsStandardHeightsUpTo8K() {
        assertEquals(PreferredQuality.ULTRA_8K, PreferredQuality.fromHeightPx(4320))
        assertEquals(PreferredQuality.ULTRA_4K, PreferredQuality.fromHeightPx(2160))
        assertEquals(PreferredQuality.QHD_1440, PreferredQuality.fromHeightPx(1440))
        assertEquals(PreferredQuality.HIGH, PreferredQuality.fromHeightPx(1080))
        assertEquals(PreferredQuality.MEDIUM, PreferredQuality.fromHeightPx(720))
        assertEquals(PreferredQuality.STANDARD_480, PreferredQuality.fromHeightPx(480))
        assertEquals(PreferredQuality.LOW_360, PreferredQuality.fromHeightPx(360))
        assertEquals(PreferredQuality.LOW_240, PreferredQuality.fromHeightPx(240))
        assertEquals(PreferredQuality.LOW_144, PreferredQuality.fromHeightPx(144))

        assertEquals(
            listOf(4320, 2160, 1440, 1080, 720, 480, 360, 240, 144),
            PreferredQuality.standardDownloadHeightsDescending
        )
    }

    @Test
    fun preferredQuality_formatsHeightWithFpsBadge() {
        assertEquals("8K60", PreferredQuality.formatHeightWithFpsBadge(4320, 60))
        assertEquals("4K60", PreferredQuality.formatHeightWithFpsBadge(2160, 60))
        assertEquals("1440p120", PreferredQuality.formatHeightWithFpsBadge(1440, 120))
        assertEquals("1080p60", PreferredQuality.formatHeightWithFpsBadge(1080, 60))
        assertEquals("720p30", PreferredQuality.formatHeightWithFpsBadge(720, 30))
        assertEquals("480p", PreferredQuality.formatHeightWithFpsBadge(480, 0))
    }

    @Test
    fun resolver_snapsAndFormats8KCorrectly() {
        assertEquals(4320, MediaStreamResolver.snapStandardHeight(4320))
        assertEquals(4320, MediaStreamResolver.snapStandardHeight(4300))
        assertEquals("8K", MediaStreamResolver.formatShortQualityBadge(4320))
        assertEquals("4320p (8K فائقة جداً)", MediaStreamResolver.formatQualityHeightLabel(4320))
        assertEquals("4K", MediaStreamResolver.formatShortQualityBadge(2160))
        assertEquals("2K", MediaStreamResolver.formatShortQualityBadge(1440))
    }

    @Test
    fun parseHlsMasterVariantsWithFps_parsesUpTo8K60() {
        val manifest = """
            #EXTM3U
            #EXT-X-VERSION:6
            #EXT-X-STREAM-INF:BANDWIDTH=48000000,RESOLUTION=7680x4320,FRAME-RATE=60.000,CODECS="hvc1.2.4.L180.B0",AUDIO="aud"
            8k60/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=24000000,RESOLUTION=3840x2160,FRAME-RATE=59.940,CODECS="avc1.640033",AUDIO="aud"
            4k60/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=6000000,RESOLUTION=1920x1080,FRAME-RATE=60,CODECS="avc1.64002a",AUDIO="aud"
            1080p60/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=3000000,RESOLUTION=1920x1080,FRAME-RATE=30,CODECS="avc1.640028",AUDIO="aud"
            1080p30/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=1500000,RESOLUTION=1280x720,FRAME-RATE=30,CODECS="avc1.4d401f",AUDIO="aud"
            720p30/index.m3u8
        """.trimIndent()

        val variants = MediaStreamResolver.parseHlsMasterVariantsWithFps(
            manifestText = manifest,
            baseUrl = "https://example.com/hls/master.m3u8"
        )
        assertEquals(5, variants.size)
        val v8k = variants.first { it.heightPx == 4320 }
        assertEquals(60f, v8k.frameRate, 0.01f)
        assertEquals("https://example.com/hls/8k60/index.m3u8", v8k.uri)
        assertEquals("aud", v8k.audioGroupId)
        assertEquals(7, v8k.codecWeight)

        val v1080p60 = variants.first { it.heightPx == 1080 && it.frameRate >= 59f }
        assertEquals(60f, v1080p60.frameRate, 0.01f)
        assertEquals(10, v1080p60.codecWeight)
    }

    @Test
    fun buildAvailableDownloadQualitiesFromPools_returnsOnlyAvailableWithMaxFps() {
        val progressive = listOf(
            StreamFormatCandidate(url = "https://ex/360.mp4", heightPx = 360, widthPx = 640, mimeType = "video/mp4", fps = 30),
            StreamFormatCandidate(url = "https://ex/720.mp4", heightPx = 720, widthPx = 1280, mimeType = "video/mp4", fps = 30)
        )
        val adaptiveVideo = listOf(
            StreamFormatCandidate(url = "https://ex/1080_30.mp4", heightPx = 1080, widthPx = 1920, mimeType = "video/mp4", codecHint = "avc1.640028", fps = 30),
            StreamFormatCandidate(url = "https://ex/1080_60.webm", heightPx = 1080, widthPx = 1920, mimeType = "video/webm", codecHint = "vp9", fps = 60),
            StreamFormatCandidate(url = "https://ex/2160_60.mp4", heightPx = 2160, widthPx = 3840, mimeType = "video/mp4", codecHint = "av01.0.12M.08", fps = 60),
            StreamFormatCandidate(url = "https://ex/4320_60.webm", heightPx = 4320, widthPx = 7680, mimeType = "video/webm", codecHint = "vp9", fps = 60)
        )
        val audio = listOf(
            StreamFormatCandidate(url = "https://ex/a.m4a", heightPx = 0, mimeType = "audio/mp4"),
            StreamFormatCandidate(url = "https://ex/a.webm", heightPx = 0, mimeType = "audio/webm")
        )
        val hls = listOf(
            HlsMasterVariant(heightPx = 720, frameRate = 60f, bandwidth = 4_000_000L, codecWeight = 10, audioGroupId = "a", uri = "https://ex/720p60.m3u8")
        )

        val resultNoAv1 = MediaStreamResolver.buildAvailableDownloadQualitiesFromPools(
            progressive = progressive,
            adaptiveVideo = adaptiveVideo,
            audio = audio,
            hlsVariants = hls,
            allowAv1 = false
        )

        // Only 4320, 1080, 720, 360 exist when AV1 is disallowed (2160 was AV1-only; 1440, 480, 240, 144 absent)
        assertEquals(listOf(4320, 1080, 720, 360), resultNoAv1.map { it.heightPx })
        assertEquals(listOf("8K60", "1080p60", "720p60", "360p30"), resultNoAv1.map { it.displayBadge })
        assertFalse(resultNoAv1.any { it.heightPx == 2160 })
        assertFalse(resultNoAv1.any { it.heightPx == 1440 })

        val resultWithAv1 = MediaStreamResolver.buildAvailableDownloadQualitiesFromPools(
            progressive = progressive,
            adaptiveVideo = adaptiveVideo,
            audio = audio,
            hlsVariants = hls,
            allowAv1 = true
        )
        assertTrue(resultWithAv1.any { it.heightPx == 2160 && it.maxFps == 60 && it.displayBadge == "4K60" })
    }

    @Test
    fun localMediaScanner_snapsAndEstimatesStandardFrameRates() {
        assertEquals(23.976f, LocalMediaScanner.snapStandardFrameRate(23.98f), 0.001f)
        assertEquals(29.97f, LocalMediaScanner.snapStandardFrameRate(29.95f), 0.001f)
        assertEquals(59.94f, LocalMediaScanner.snapStandardFrameRate(59.90f), 0.001f)
        assertEquals(60f, LocalMediaScanner.snapStandardFrameRate(60.02f), 0.001f)
        assertEquals(120f, LocalMediaScanner.snapStandardFrameRate(119.88f), 0.001f)

        val pts60 = (0..10).map { (it * 16_667L) }
        assertEquals(60f, LocalMediaScanner.estimateFrameRateFromPtsSamplesUs(pts60), 0.01f)

        val pts24 = (0..10).map { (it * 41_667L) }
        assertEquals(24f, LocalMediaScanner.estimateFrameRateFromPtsSamplesUs(pts24), 0.01f)

        val pts120 = (0..10).map { (it * 8_333L) }
        assertEquals(120f, LocalMediaScanner.estimateFrameRateFromPtsSamplesUs(pts120), 0.01f)
    }

    @Test
    fun computeNormalizedMuxTimestampUs_preservesIntervalAndNonDecreasing() {
        val base = 1_000_000L
        val first = DownloadEngineManager.computeNormalizedMuxTimestampUs(
            rawPtsUs = 1_000_000L,
            baseStartUs = base,
            lastWrittenPtsUs = -1L
        )
        val second = DownloadEngineManager.computeNormalizedMuxTimestampUs(
            rawPtsUs = 1_016_667L,
            baseStartUs = base,
            lastWrittenPtsUs = first
        )
        val outOfOrder = DownloadEngineManager.computeNormalizedMuxTimestampUs(
            rawPtsUs = 1_008_000L,
            baseStartUs = base,
            lastWrittenPtsUs = second
        )
        assertEquals(0L, first)
        assertEquals(16_667L, second)
        assertEquals(16_667L, outOfOrder)
    }
}
