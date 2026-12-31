package com.example

import com.example.data.local.LocalFileEntity
import com.example.data.local.LocalMediaScanner
import com.example.data.remote.LinkCheckStatus
import com.example.data.remote.LinkValidator
import com.example.model.AppSettings
import com.example.model.LinkSourceConfig
import com.example.model.LinkSourceType
import com.example.model.LocalMediaSortOption
import com.example.model.LocalMediaType
import com.example.model.PreferredQuality
import com.example.model.Song
import com.example.model.SongCategory
import com.example.ui.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkValidatorAndSourcesTest {

    @Test
    fun `sanitizeAndAutoCorrect repairs missing scheme typos whitespace and tracking params`() {
        val messy = "  شاهد الفيديو htps://m.youtube.com/watch?v=dQw4w9WgXcQ&utm_source=ig_web_copy_link&fbclid=123   "
        val fixed = LinkValidator.sanitizeAndAutoCorrect(messy)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", fixed)

        val noScheme = "fb.watch/abcd1234/"
        assertEquals("https://fb.watch/abcd1234/", LinkValidator.sanitizeAndAutoCorrect(noScheme))
    }

    @Test
    fun `detectSource identifies built-in platforms and custom domains`() {
        val yt = LinkValidator.detectSource("https://youtu.be/abc123")
        assertEquals(LinkSourceType.YOUTUBE, yt.sourceType)

        val ig = LinkValidator.detectSource("https://www.instagram.com/reel/xyz/")
        assertEquals(LinkSourceType.INSTAGRAM, ig.sourceType)

        val tt = LinkValidator.detectSource("https://vm.tiktok.com/ZM12345/")
        assertEquals(LinkSourceType.TIKTOK, tt.sourceType)

        val fb = LinkValidator.detectSource("https://fb.watch/demo/")
        assertEquals(LinkSourceType.FACEBOOK, fb.sourceType)

        assertEquals(LinkSourceType.SPOTIFY, LinkValidator.detectSource("https://open.spotify.com/track/123").sourceType)
        assertEquals(LinkSourceType.TELEGRAM, LinkValidator.detectSource("https://t.me/RahmaRiad/10").sourceType)
        assertEquals(LinkSourceType.WHATSAPP, LinkValidator.detectSource("https://whatsapp.com/channel/0029").sourceType)
        assertEquals(LinkSourceType.GOOGLE_NEWS, LinkValidator.detectSource("https://news.google.com/search?q=Rahma").sourceType)
        assertEquals(LinkSourceType.SOUNDCLOUD, LinkValidator.detectSource("https://soundcloud.com/rahma-riad/waed").sourceType)

        val custom = LinkValidator.detectSource(
            url = "https://player.vimeo.com/video/12345",
            customDomains = listOf("vimeo.com")
        )
        assertTrue(custom.isCustomDomainMatch)
        assertEquals("vimeo.com", custom.matchedDomain)
    }

    @Test
    fun `inspectLocally flags disabled source and malformed links with clear Arabic reasons`() {
        val disabledSettings = AppSettings(
            linkSources = com.example.model.defaultLinkSourceConfigs().toMutableMap().apply {
                put(LinkSourceType.TIKTOK, LinkSourceConfig(enabled = false))
            }
        )

        val disabledResult = LinkValidator.inspectLocally("vm.tiktok.com/ZTest", disabledSettings)
        assertEquals(LinkCheckStatus.SOURCE_DISABLED, disabledResult.status)
        assertFalse(disabledResult.isSourceEnabled)
        assertTrue(disabledResult.wasAutoCorrected)
        assertEquals("https://vm.tiktok.com/ZTest", disabledResult.correctedUrl)
        assertTrue(disabledResult.exactReason!!.contains("معطّل"))

        val invalidResult = LinkValidator.inspectLocally("https://notadomain", AppSettings())
        assertEquals(LinkCheckStatus.INVALID, invalidResult.status)
        assertFalse(invalidResult.exactReason.isNullOrBlank())

        val fixedValid = LinkValidator.inspectLocally("  youtube.com/shorts/rahma123  ", AppSettings())
        assertEquals(LinkCheckStatus.FIXED_AND_VALID, fixedValid.status)
        assertEquals("https://youtube.com/shorts/rahma123", fixedValid.correctedUrl)
    }

    @Test
    fun `filterAndSortLocalMedia handles videos audio images search and folder sorting`() {
        val sample = listOf(
            LocalFileEntity(
                id = "1",
                uriString = "content://local/1",
                displayName = "Rahma_Clip.mp4",
                sizeFormatted = "15 MB",
                mimeType = "video/mp4",
                durationFormatted = "3:20",
                mediaType = "VIDEO",
                folderName = "Movies",
                dateModified = 2000L,
                addedAt = 2000L
            ),
            LocalFileEntity(
                id = "2",
                uriString = "content://local/2",
                displayName = "Concert_Photo.jpg",
                sizeFormatted = "2 MB",
                mimeType = "image/jpeg",
                durationFormatted = "صورة",
                mediaType = "IMAGE",
                folderName = "Camera",
                dateModified = 3000L,
                addedAt = 3000L
            ),
            LocalFileEntity(
                id = "3",
                uriString = "content://local/3",
                displayName = "Asaad_Gamar.mp3",
                sizeFormatted = "5 MB",
                mimeType = "audio/mpeg",
                durationFormatted = "4:10",
                mediaType = "AUDIO",
                folderName = "Download",
                dateModified = 1000L,
                addedAt = 1000L
            )
        )

        val onlyImages = LocalMediaScanner.filterAndSortLocalMedia(
            items = sample,
            query = "",
            typeFilter = LocalMediaType.IMAGE,
            sortOption = LocalMediaSortOption.DATE_DESC
        )
        assertTrue(onlyImages.isEmpty())

        // Audio files are excluded because Local Files are strictly video-only
        val searchAudio = LocalMediaScanner.filterAndSortLocalMedia(
            items = sample,
            query = "asaad",
            typeFilter = LocalMediaType.ALL,
            sortOption = LocalMediaSortOption.DATE_DESC
        )
        assertTrue(searchAudio.isEmpty())

        val searchVideo = LocalMediaScanner.filterAndSortLocalMedia(
            items = sample,
            query = "rahma",
            typeFilter = LocalMediaType.ALL,
            sortOption = LocalMediaSortOption.DATE_DESC
        )
        assertEquals(1, searchVideo.size)
        assertEquals("1", searchVideo.first().id)

        val sortedByFolder = LocalMediaScanner.filterAndSortLocalMedia(
            items = sample,
            query = "",
            typeFilter = LocalMediaType.ALL,
            sortOption = LocalMediaSortOption.FOLDER
        )
        assertEquals(listOf("Movies"), sortedByFolder.map { it.folderName })

        // RahmaCatalog.matchesEnabledSources requires showLocalDeviceFiles, showLocalMediaInHomeFeed, and VIDEO mediaType
        val localVideoSong = Song(
            id = "local_v1",
            title = "Local Clip",
            arabicTitle = "فيديو محلي",
            category = SongCategory.LOCAL_MEDIA,
            isUserImported = true,
            mediaType = "VIDEO"
        )
        val localAudioSong = localVideoSong.copy(id = "local_a1", mediaType = "AUDIO")
        assertTrue(
            com.example.data.RahmaCatalog.matchesEnabledSources(
                localVideoSong,
                AppSettings(showLocalDeviceFiles = true, showLocalMediaInHomeFeed = true)
            )
        )
        assertFalse(
            com.example.data.RahmaCatalog.matchesEnabledSources(
                localVideoSong,
                AppSettings(showLocalDeviceFiles = true, showLocalMediaInHomeFeed = false)
            )
        )
        assertFalse(
            com.example.data.RahmaCatalog.matchesEnabledSources(
                localAudioSong,
                AppSettings(showLocalDeviceFiles = true, showLocalMediaInHomeFeed = true)
            )
        )
    }

    @Test
    fun `nextLowerQuality steps down cleanly for weak network recovery`() {
        assertEquals(PreferredQuality.MEDIUM, MainViewModel.nextLowerQuality(PreferredQuality.HIGH))
        assertEquals(PreferredQuality.MEDIUM, MainViewModel.nextLowerQuality(PreferredQuality.AUTO))
        assertEquals(PreferredQuality.STANDARD_480, MainViewModel.nextLowerQuality(PreferredQuality.MEDIUM))
        assertEquals(PreferredQuality.LOW_360, MainViewModel.nextLowerQuality(PreferredQuality.STANDARD_480))
        assertEquals(PreferredQuality.DATA_SAVER, MainViewModel.nextLowerQuality(PreferredQuality.LOW_360))
        assertEquals(PreferredQuality.DATA_SAVER, MainViewModel.nextLowerQuality(PreferredQuality.DATA_SAVER))
    }

    @Test
    fun `inspectLocally enforces YouTube-only source and reports minor syntax errors and unsupported schemes`() {
        val settings = AppSettings()

        // Minor syntax errors on supported YouTube link
        val typoYt = LinkValidator.inspectLocally("htpps:\\\\youtube..com/watch?v=rahma1&utm_source=ig", settings)
        assertEquals(LinkCheckStatus.FIXED_AND_VALID, typoYt.status)
        assertTrue(typoYt.isSupported)
        assertTrue(typoYt.hasMinorSyntaxErrors)
        assertTrue(typoYt.syntaxIssues.isNotEmpty())
        assertEquals("https://youtube.com/watch?v=rahma1", typoYt.correctedUrl)

        // Valid youtu.be short link
        val validShortYt = LinkValidator.inspectLocally("https://youtu.be/dQw4w9WgXcQ", settings)
        assertEquals(LinkCheckStatus.VALID, validShortYt.status)
        assertTrue(validShortYt.isSupported)
        assertFalse(validShortYt.hasMinorSyntaxErrors)

        // External non-YouTube URLs are disabled in YouTube-only mode
        val directMp4 = LinkValidator.inspectLocally("https://cdn.example.com/media/clip.mp4", settings)
        assertEquals(LinkCheckStatus.SOURCE_DISABLED, directMp4.status)
        assertFalse(directMp4.isSourceEnabled)

        val unknownSite = LinkValidator.inspectLocally("https://wikipedia.org/wiki/Rahma_Riad", settings)
        assertEquals(LinkCheckStatus.SOURCE_DISABLED, unknownSite.status)
        assertFalse(unknownSite.isSourceEnabled)

        // Unsupported protocol
        val ftpUrl = LinkValidator.inspectLocally("ftp://files.example.com/clip.mp4", settings)
        assertEquals(LinkCheckStatus.UNSUPPORTED, ftpUrl.status)
        assertFalse(ftpUrl.isSupported)
        assertFalse(ftpUrl.canOfferCustomDomain)
    }

    @Test
    fun `filterAndSortLocalMedia supports duration resolution path direction and real local publisher`() {
        val vShort = LocalFileEntity(
            id = "v1",
            uriString = "content://media/external/video/media/10",
            displayName = "Clip_A.mp4",
            sizeFormatted = "10 MB",
            mimeType = "video/mp4",
            durationFormatted = "0:45",
            mediaType = "VIDEO",
            folderName = "Camera",
            sizeBytes = 10_000_000L,
            dateModified = 1000L,
            publisherName = "Ali Studio",
            durationMs = 45_000L,
            widthPx = 1280,
            heightPx = 720,
            frameRateFps = 30f,
            folderPath = "DCIM/Camera/Clip_A.mp4"
        )
        val vLong4k = LocalFileEntity(
            id = "v2",
            uriString = "content://media/external/video/media/20",
            displayName = "Clip_B.mp4",
            sizeFormatted = "80 MB",
            mimeType = "video/mp4",
            durationFormatted = "4:20",
            mediaType = "VIDEO",
            folderName = "Movies",
            sizeBytes = 80_000_000L,
            dateModified = 2000L,
            publisherName = "",
            durationMs = 260_000L,
            widthPx = 3840,
            heightPx = 2160,
            frameRateFps = 60f,
            folderPath = "Movies/Clip_B.mp4"
        )

        val byDurationDesc = LocalMediaScanner.filterAndSortLocalMedia(
            items = listOf(vShort, vLong4k),
            query = "",
            typeFilter = LocalMediaType.VIDEO,
            sortOption = LocalMediaSortOption.DURATION,
            sortAscending = false
        )
        assertEquals(listOf("v2", "v1"), byDurationDesc.map { it.id })

        val byDurationAsc = LocalMediaScanner.filterAndSortLocalMedia(
            items = listOf(vShort, vLong4k),
            query = "",
            typeFilter = LocalMediaType.VIDEO,
            sortOption = LocalMediaSortOption.DURATION,
            sortAscending = true
        )
        assertEquals(listOf("v1", "v2"), byDurationAsc.map { it.id })

        val byResolutionDesc = LocalMediaScanner.filterAndSortLocalMedia(
            items = listOf(vShort, vLong4k),
            query = "",
            typeFilter = LocalMediaType.ALL,
            sortOption = LocalMediaSortOption.RESOLUTION,
            sortAscending = false
        )
        assertEquals(listOf("v2", "v1"), byResolutionDesc.map { it.id })

        assertEquals("Ali Studio", LocalMediaScanner.resolvePublisherLabel(vShort))
        assertEquals("Movies", LocalMediaScanner.resolvePublisherLabel(vLong4k))
        assertEquals("4K", LocalMediaScanner.formatResolutionBadge(3840, 2160))
        assertEquals("720p", LocalMediaScanner.formatResolutionBadge(1280, 720))

        val localSong = com.example.model.Song(
            id = "local_v1",
            title = vShort.displayName,
            arabicTitle = vShort.displayName,
            sourcePlatform = LocalMediaScanner.resolvePublisherLabel(vShort),
            channelHandle = vShort.folderName,
            mediaType = "VIDEO",
            externalUrl = vShort.uriString,
            thumbnailUrl = vShort.uriString
        )
        assertTrue(com.example.data.RahmaCatalog.isLocalMediaSong(localSong))
        assertFalse(com.example.data.RahmaCatalog.isOfficialRahmaChannel(localSong))
        assertEquals("Ali Studio", com.example.data.RahmaCatalog.displayChannelName(localSong))
        assertEquals(vShort.uriString, com.example.data.RahmaCatalog.resolvedAvatarUrl(localSong))
    }
}
