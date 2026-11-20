package com.example

import com.example.data.RahmaCatalog
import com.example.data.remote.LinkValidator
import com.example.data.remote.MediaStreamResolver
import com.example.data.remote.OfficialChannelFeedService
import com.example.model.AppSettings
import com.example.model.LinkSourceConfig
import com.example.model.LinkSourceType
import com.example.model.PreferredQuality
import com.example.model.Song
import com.example.model.SongCategory
import com.example.model.defaultLinkSourceConfigs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class MultiSiteVideoFeedTest {

    @Before
    fun setUp() {
        MediaStreamResolver.clearStreamCache()
    }

    @Test
    fun parseTikTokVideosJson_extractsTikTokItemsAndPreCachesStream() {
        val json = """
            {
              "code": 0,
              "data": {
                "videos": [
                  {
                    "video_id": "738811223344",
                    "title": "رحمة رياض - الكوكب لايف #رحمة_رياض",
                    "cover": "https://cdn.tiktok.com/cover1.jpg",
                    "hdplay": "https://cdn.tiktok.com/hd_clip1.mp4",
                    "play": "https://cdn.tiktok.com/sd_clip1.mp4",
                    "music": "https://cdn.tiktok.com/audio1.mp3",
                    "play_count": 450000,
                    "create_time": 1720000000,
                    "duration": 28,
                    "author": {
                      "unique_id": "rahmariadh",
                      "nickname": "Rahma Riad"
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        val items = OfficialChannelFeedService.parseTikTokVideosJson(json)
        assertEquals(1, items.size)
        val item = items.first()
        assertEquals("tt_738811223344", item.id)
        assertEquals("", item.videoId)
        assertEquals("https://www.tiktok.com/@rahmariadh/video/738811223344", item.sourceUrl)
        assertTrue(item.isShort)
        assertTrue(item.isOfficialChannel)
        assertEquals("Rahma Riad", item.channelName)
        assertEquals("0:28", item.durationText)

        val cached = MediaStreamResolver.getCachedStream(item.sourceUrl, preferredQuality = PreferredQuality.HIGH)
        assertNotNull(cached)
        assertEquals("https://cdn.tiktok.com/hd_clip1.mp4", cached?.streamUrl)

        val song = Song(
            id = item.id,
            title = item.title,
            arabicTitle = item.title,
            category = SongCategory.REELS,
            externalUrl = item.sourceUrl,
            sourcePlatform = item.channelName,
            youtubeVideoId = item.videoId,
            channelHandle = item.channelHandle,
            viewsCount = item.viewsCount,
            publishDate = item.publishedAt,
            thumbnailUrl = item.thumbnailUrl,
            channelAvatarUrl = item.channelAvatarUrl,
            isShort = true
        )
        assertEquals("تيك توك", RahmaCatalog.displayMediaSourceLabel(song))
        assertEquals("Rahma Riad", RahmaCatalog.displayChannelName(song))
        val subtitle = RahmaCatalog.formatVideoSubtitle(song)
        assertTrue(subtitle.contains("Rahma Riad"))
        assertTrue(subtitle.contains("450"))
        assertFalse(subtitle.contains("تيك توك • تيك توك"))
    }

    @Test
    fun parseDailymotionJson_extractsVideosWithoutYoutubeIds() {
        val json = """
            {
              "list": [
                {
                  "id": "x8zt123",
                  "title": "Rahma Riad Concert MBC",
                  "thumbnail_720_url": "https://s1.dmcdn.net/v/x8zt123/x720",
                  "url": "https://www.dailymotion.com/video/x8zt123",
                  "owner.screenname": "MBC Iraq",
                  "owner.username": "mbciraq",
                  "views_total": 82400,
                  "created_time": 1720500000,
                  "duration": 240
                }
              ]
            }
        """.trimIndent()

        val items = OfficialChannelFeedService.parseDailymotionJson(json)
        assertEquals(1, items.size)
        val dm = items.first()
        assertEquals("dm_x8zt123", dm.id)
        assertEquals("", dm.videoId)
        assertEquals("https://www.dailymotion.com/video/x8zt123", dm.sourceUrl)
        assertFalse(dm.isShort)
        assertEquals("MBC Iraq", dm.channelName)
        assertEquals("4:00", dm.durationText)
        assertTrue(dm.viewsCount.contains("82 ألف"))

        val song = Song(
            id = dm.id,
            title = dm.title,
            arabicTitle = dm.title,
            category = SongCategory.CONCERTS,
            externalUrl = dm.sourceUrl,
            sourcePlatform = dm.channelName,
            youtubeVideoId = dm.videoId,
            thumbnailUrl = dm.thumbnailUrl,
            viewsCount = dm.viewsCount,
            publishDate = dm.publishedAt
        )
        assertTrue(RahmaCatalog.displayMediaSourceLabel(song).contains("dailymotion.com"))
        assertEquals("MBC Iraq", RahmaCatalog.displayChannelName(song))
        assertTrue(RahmaCatalog.formatVideoSubtitle(song).contains("82 ألف"))
    }

    @Test
    fun parseSoundCloudAndTelegramHtml_extractNonYoutubeMedia() {
        val scHtml = """
            <html><body>
            <script>window.__sc_hydration=[{"hydratable":"sound","data":{"kind":"track","permalink_url":"https://soundcloud.com/rahma-riad/waed-meni","title":"وعد مني - رحمة رياض","artwork_url":"https://i1.sndcdn.com/art-large.jpg","playback_count":1250000,"likes_count":42000,"duration":235000,"created_at":"2021-07-04T10:15:00Z","user":{"username":"رحمة رياض","permalink":"rahma-riad","avatar_url":"https://i1.sndcdn.com/avatar-large.jpg"}}}];</script>
            </body></html>
        """.trimIndent()
        val scItems = OfficialChannelFeedService.parseSoundCloudHtml(scHtml)
        assertEquals(1, scItems.size)
        val sc = scItems.first()
        assertEquals("https://soundcloud.com/rahma-riad/waed-meni", sc.sourceUrl)
        assertEquals("", sc.videoId)
        assertEquals("https://i1.sndcdn.com/art-t500x500.jpg", sc.thumbnailUrl)
        assertEquals("https://i1.sndcdn.com/avatar-t500x500.jpg", sc.channelAvatarUrl)
        assertEquals("رحمة رياض", sc.channelName)
        assertEquals("@rahma-riad", sc.channelHandle)
        assertEquals("3:55", sc.durationText)
        assertEquals("2021-07-04", sc.publishedAt)
        assertTrue(sc.viewsCount.contains("1.3 مليون"))
        assertTrue(sc.likesCount.contains("42 ألف"))

        val tgHtml = """
            <div class="tgme_widget_message" data-post="RahmaRiad/402">
              <video src="https://cdn4.telesco.pe/file/rahma402.mp4" poster="https://cdn4.telesco.pe/file/thumb402.jpg"></video>
              <div class="tgme_widget_message_text">مقطع حصري من الحفل ✨</div>
              <span class="tgme_widget_message_views">18.4K</span>
              <time datetime="2025-02-10T18:00:00+00:00"></time>
            </div>
        """.trimIndent()
        val tgItems = OfficialChannelFeedService.parseTelegramChannelHtml(tgHtml, "RahmaRiad")
        assertEquals(1, tgItems.size)
        assertEquals("tg_RahmaRiad_402", tgItems.first().id)
        assertEquals("https://t.me/RahmaRiad/402", tgItems.first().sourceUrl)
        assertEquals("2025-02-10", tgItems.first().publishedAt)
        val cachedTg = MediaStreamResolver.getCachedStream("https://t.me/RahmaRiad/402", preferredQuality = PreferredQuality.HIGH)
        assertEquals("https://cdn4.telesco.pe/file/rahma402.mp4", cachedTg?.streamUrl)
    }

    @Test
    fun parseCustomWebsiteRssAndHtml_extractsCustomDomainVideosAndPreCachesDirectStreams() {
        val rssXml = """
            <rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/">
              <channel>
                <item>
                  <title>لقاء رحمة رياض الجديد</title>
                  <link>https://arabicmusic.example/videos/rahma-1</link>
                  <enclosure url="https://arabicmusic.example/media/rahma-1.mp4" type="video/mp4" />
                  <pubDate>Tue, 14 Jan 2025 12:00:00 GMT</pubDate>
                </item>
              </channel>
            </rss>
        """.trimIndent()
        val rssItems = OfficialChannelFeedService.parseCustomWebsiteRss(rssXml, "arabicmusic.example", "رحمة")
        assertEquals(1, rssItems.size)
        assertEquals("https://arabicmusic.example/videos/rahma-1", rssItems.first().sourceUrl)
        assertEquals(
            "https://arabicmusic.example/media/rahma-1.mp4",
            MediaStreamResolver.getCachedStream("https://arabicmusic.example/videos/rahma-1")?.streamUrl
        )

        val customHtml = """
            <html>
              <head>
                <script type="application/ld+json">
                  {
                    "@type": "VideoObject",
                    "name": "فيديو كليب حصري",
                    "url": "https://arabicmusic.example/watch/99",
                    "contentUrl": "https://arabicmusic.example/cdn/clip99.mp4",
                    "thumbnailUrl": "https://arabicmusic.example/cdn/thumb99.jpg",
                    "uploadDate": "2025-03-01"
                  }
                </script>
              </head>
              <body></body>
            </html>
        """.trimIndent()
        val htmlItems = OfficialChannelFeedService.parseCustomWebsiteHtml(customHtml, "https://arabicmusic.example/", "arabicmusic.example")
        assertEquals(1, htmlItems.size)
        assertEquals("https://arabicmusic.example/watch/99", htmlItems.first().sourceUrl)
        assertEquals(
            "https://arabicmusic.example/cdn/clip99.mp4",
            MediaStreamResolver.getCachedStream("https://arabicmusic.example/watch/99")?.streamUrl
        )

        val detection = LinkValidator.detectSource(htmlItems.first().sourceUrl, listOf("arabicmusic.example"))
        assertTrue(detection.isCustomDomainMatch)
        assertEquals("موقع مخصص (arabicmusic.example)", detection.sourceLabelArabic)
    }

    @Test
    fun parseBingVideoSearchHtml_filtersYoutubeAndRespectsDisabledSources() {
        val bingHtml = """
            <div class="dg_u" vrhm="{&quot;murl&quot;:&quot;https://www.youtube.com/watch?v=abc123&quot;,&quot;t&quot;:&quot;YT Video&quot;}"></div>
            <div class="dg_u" vrhm="{&quot;murl&quot;:&quot;https://vimeo.com/987654321&quot;,&quot;t&quot;:&quot;حفلة رحمة رياض Vimeo&quot;,&quot;turl&quot;:&quot;https://ts1.mm.bing.net/th?id=1&quot;}"></div>
            <div class="dg_u" vrhm="{&quot;murl&quot;:&quot;https://www.tiktok.com/@fan/video/555666&quot;,&quot;t&quot;:&quot;تيك توك رحمة رياض&quot;}"></div>
        """.trimIndent()

        // Default settings: excludes YouTube, keeps Vimeo + TikTok
        val allEnabledResults = OfficialChannelFeedService.parseBingVideoSearchHtml(
            bingHtml,
            settings = AppSettings(),
            excludeYoutube = true
        )
        assertEquals(2, allEnabledResults.size)
        assertTrue(allEnabledResults.any { it.sourceUrl.contains("vimeo.com") })
        assertTrue(allEnabledResults.any { it.sourceUrl.contains("tiktok.com") })

        // Disable TikTok in Settings -> only Vimeo remains
        val noTikTokSettings = AppSettings(
            linkSources = defaultLinkSourceConfigs().toMutableMap().apply {
                put(LinkSourceType.TIKTOK, LinkSourceConfig(enabled = false))
            }
        )
        val filteredResults = OfficialChannelFeedService.parseBingVideoSearchHtml(
            bingHtml,
            settings = noTikTokSettings,
            excludeYoutube = true
        )
        assertEquals(1, filteredResults.size)
        assertTrue(filteredResults.first().sourceUrl.contains("vimeo.com"))
    }

    @Test
    fun interleaveByPlatform_surfacesOtherWebsitesNearTopAlongsideYoutube() {
        val songs = (1..5).map { i ->
            Song(
                id = "yt_$i",
                title = "YT $i",
                arabicTitle = "أغنية يوتيوب $i",
                category = SongCategory.LATEST,
                youtubeVideoId = "vid_$i",
                externalUrl = "https://www.youtube.com/watch?v=vid_$i",
                sourcePlatform = "رحمة رياض الرسمية",
                channelHandle = "@RahmaRiad"
            )
        } + listOf(
            Song(
                id = "tt_1",
                title = "TT 1",
                arabicTitle = "مقطع تيك توك",
                category = SongCategory.REELS,
                externalUrl = "https://www.tiktok.com/@rahmariadh/video/111",
                sourcePlatform = "تيك توك",
                isShort = true
            ),
            Song(
                id = "dm_1",
                title = "DM 1",
                arabicTitle = "فيديو دايلي موشن",
                category = SongCategory.CONCERTS,
                externalUrl = "https://www.dailymotion.com/video/x999",
                sourcePlatform = "Dailymotion"
            ),
            Song(
                id = "web_1",
                title = "Web 1",
                arabicTitle = "فيديو موقع مخصص",
                category = SongCategory.IMPORTED,
                externalUrl = "https://custom.site/watch/1",
                sourcePlatform = "موقع مخصص (custom.site)"
            )
        )

        val interleaved = RahmaCatalog.interleaveByPlatform(
            songs = songs,
            customDomains = listOf("custom.site"),
            leadingOfficialLimit = 2
        )

        // All 8 preserved, and first 6 items contain YouTube, TikTok, Dailymotion, and Custom Website!
        assertEquals(8, interleaved.size)
        val topUrls = interleaved.take(6).map { it.externalUrl.orEmpty() }
        assertTrue(topUrls.any { it.contains("youtube.com") })
        assertTrue(topUrls.any { it.contains("tiktok.com") })
        assertTrue(topUrls.any { it.contains("dailymotion.com") })
        assertTrue(topUrls.any { it.contains("custom.site") })
    }

    @Test
    fun rahmaCatalog_formatVideoSubtitleAndImageResolvers_stripPlaceholdersAndDuplicates() {
        val brokenLegacySoundCloud = Song(
            id = "sc_legacy",
            title = "Al Kawkab",
            arabicTitle = "رحمة رياض - الكوكب",
            category = SongCategory.LATEST,
            externalUrl = "https://soundcloud.com/rahma-riad/al-kawkab",
            thumbnailUrl = "",
            channelAvatarUrl = "",
            sourcePlatform = "ساوند كلاود • SoundCloud",
            viewsCount = "ساوند كلاود",
            publishDate = "SoundCloud",
            channelHandle = ""
        )
        assertEquals(null, RahmaCatalog.resolvedThumbnailUrl(brokenLegacySoundCloud))
        assertEquals(null, RahmaCatalog.resolvedAvatarUrl(brokenLegacySoundCloud))
        assertEquals("SoundCloud", RahmaCatalog.displayChannelName(brokenLegacySoundCloud))
        val legacySubtitle = RahmaCatalog.formatVideoSubtitle(brokenLegacySoundCloud)
        assertEquals("SoundCloud", legacySubtitle)
        assertFalse(legacySubtitle.contains("ساوند كلاود • SoundCloud"))

        val enrichedSoundCloud = Song(
            id = "sc_real",
            title = "Al Kawkab",
            arabicTitle = "رحمة رياض - الكوكب",
            category = SongCategory.LATEST,
            externalUrl = "https://soundcloud.com/rahma-riad/al-kawkab",
            thumbnailUrl = "https://i1.sndcdn.com/artworks-123-t500x500.jpg",
            channelAvatarUrl = "https://i1.sndcdn.com/avatars-456-t500x500.jpg",
            sourcePlatform = "رحمة رياض",
            channelHandle = "@rahma-riad",
            viewsCount = "2.5 مليون استماع",
            publishDate = "2021-07-04"
        )
        assertEquals("https://i1.sndcdn.com/artworks-123-t500x500.jpg", RahmaCatalog.resolvedThumbnailUrl(enrichedSoundCloud))
        assertEquals("https://i1.sndcdn.com/avatars-456-t500x500.jpg", RahmaCatalog.resolvedAvatarUrl(enrichedSoundCloud))
        val realSubtitle = RahmaCatalog.formatVideoSubtitle(enrichedSoundCloud)
        assertTrue(realSubtitle.contains("2.5 مليون استماع"))
        assertTrue(realSubtitle.contains("2021-07-04"))
    }
}
