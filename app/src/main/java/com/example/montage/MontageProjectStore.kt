package com.example.montage

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persistent SharedPreferences store for the Pro Montage & Design Studio:
 * - Auto-saved Projects & Drafts (reopenable anytime)
 * - Edited / Exported Video Grid history
 * - Quick-Pick Bookmarks ("المحفوظات") saved inside the Montage picker
 * - Studio Settings
 */
class MontageProjectStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _projects = MutableStateFlow<List<MontageProject>>(loadProjectsInternal())
    val projects: StateFlow<List<MontageProject>> = _projects.asStateFlow()

    private val _exports = MutableStateFlow<List<MontageExportRecord>>(loadExportsInternal())
    val exports: StateFlow<List<MontageExportRecord>> = _exports.asStateFlow()

    private val _bookmarks = MutableStateFlow<List<MontageBookmarkItem>>(loadBookmarksInternal())
    val bookmarks: StateFlow<List<MontageBookmarkItem>> = _bookmarks.asStateFlow()

    private val _studioSettings = MutableStateFlow(loadStudioSettingsInternal())
    val studioSettings: StateFlow<MontageStudioSettings> = _studioSettings.asStateFlow()

    fun saveProject(project: MontageProject) {
        val updated = project.copy(updatedAtMs = System.currentTimeMillis())
        val nextList = buildList {
            add(updated)
            addAll(_projects.value.filterNot { it.id == updated.id })
        }.take(40)
        _projects.value = nextList
        val arr = JSONArray()
        nextList.forEach { arr.put(projectToJson(it)) }
        prefs.edit().putString(KEY_PROJECTS, arr.toString()).apply()
    }

    fun deleteProject(projectId: String) {
        val nextList = _projects.value.filterNot { it.id == projectId }
        _projects.value = nextList
        val arr = JSONArray()
        nextList.forEach { arr.put(projectToJson(it)) }
        prefs.edit().putString(KEY_PROJECTS, arr.toString()).apply()
    }

    fun recordExport(record: MontageExportRecord) {
        val nextList = buildList {
            add(record)
            addAll(_exports.value.filterNot { it.id == record.id || it.outputPath == record.outputPath })
        }.take(60)
        _exports.value = nextList
        val arr = JSONArray()
        nextList.forEach { arr.put(exportToJson(it)) }
        prefs.edit().putString(KEY_EXPORTS, arr.toString()).apply()
    }

    fun deleteExportRecord(recordId: String) {
        val nextList = _exports.value.filterNot { it.id == recordId }
        _exports.value = nextList
        val arr = JSONArray()
        nextList.forEach { arr.put(exportToJson(it)) }
        prefs.edit().putString(KEY_EXPORTS, arr.toString()).apply()
    }

    fun toggleBookmark(item: MontageBookmarkItem): Boolean {
        val exists = _bookmarks.value.any { it.id == item.id }
        val nextList = if (exists) {
            _bookmarks.value.filterNot { it.id == item.id }
        } else {
            buildList {
                add(item.copy(savedAtMs = System.currentTimeMillis()))
                addAll(_bookmarks.value)
            }.take(80)
        }
        _bookmarks.value = nextList
        val arr = JSONArray()
        nextList.forEach { arr.put(bookmarkToJson(it)) }
        prefs.edit().putString(KEY_BOOKMARKS, arr.toString()).apply()
        return !exists
    }

    fun isBookmarked(itemId: String): Boolean = _bookmarks.value.any { it.id == itemId }

    fun updateStudioSettings(transform: (MontageStudioSettings) -> MontageStudioSettings) {
        val updated = transform(_studioSettings.value)
        _studioSettings.value = updated
        val obj = JSONObject().apply {
            put("autoSaveEnabled", updated.autoSaveEnabled)
            put("defaultExportQuality", updated.defaultExportQuality.key)
            put("defaultExportFps", updated.defaultExportFps)
            put("showShortsSafeZoneByDefault", updated.showShortsSafeZoneByDefault)
            put("saveCopyToGalleryByDefault", updated.saveCopyToGalleryByDefault)
        }
        prefs.edit().putString(KEY_STUDIO_SETTINGS, obj.toString()).apply()
    }

    private fun loadProjectsInternal(): List<MontageProject> {
        val raw = prefs.getString(KEY_PROJECTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    jsonToProject(arr.getJSONObject(i))?.let { add(it) }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun loadExportsInternal(): List<MontageExportRecord> {
        val raw = prefs.getString(KEY_EXPORTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        MontageExportRecord(
                            id = o.optString("id"),
                            projectId = o.optString("projectId"),
                            title = o.optString("title"),
                            outputPath = o.optString("outputPath"),
                            coverPath = o.optString("coverPath"),
                            durationFormatted = o.optString("durationFormatted"),
                            fileSizeFormatted = o.optString("fileSizeFormatted"),
                            qualityLabel = o.optString("qualityLabel", "1080p"),
                            aspectLabel = o.optString("aspectLabel", "16:9"),
                            isAudioOnly = o.optBoolean("isAudioOnly", false),
                            exportedAtMs = o.optLong("exportedAtMs")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun loadBookmarksInternal(): List<MontageBookmarkItem> {
        val raw = prefs.getString(KEY_BOOKMARKS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        MontageBookmarkItem(
                            id = o.optString("id"),
                            title = o.optString("title"),
                            channelName = o.optString("channelName"),
                            durationFormatted = o.optString("durationFormatted"),
                            durationMs = o.optLong("durationMs"),
                            thumbnailUrl = o.optString("thumbnailUrl"),
                            thumbnailLocalPath = o.optString("thumbnailLocalPath"),
                            uriString = o.optString("uriString"),
                            localFilePath = o.optString("localFilePath"),
                            youtubeVideoId = o.optString("youtubeVideoId"),
                            isRemote = o.optBoolean("isRemote", false),
                            savedAtMs = o.optLong("savedAtMs")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun loadStudioSettingsInternal(): MontageStudioSettings {
        val raw = prefs.getString(KEY_STUDIO_SETTINGS, null) ?: return MontageStudioSettings()
        return runCatching {
            val o = JSONObject(raw)
            MontageStudioSettings(
                autoSaveEnabled = o.optBoolean("autoSaveEnabled", true),
                defaultExportQuality = StudioExportQuality.fromKey(o.optString("defaultExportQuality")),
                defaultExportFps = o.optInt("defaultExportFps", 30),
                showShortsSafeZoneByDefault = o.optBoolean("showShortsSafeZoneByDefault", true),
                saveCopyToGalleryByDefault = o.optBoolean("saveCopyToGalleryByDefault", true)
            )
        }.getOrDefault(MontageStudioSettings())
    }

    private fun projectToJson(p: MontageProject): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("title", p.title)
        put("createdAtMs", p.createdAtMs)
        put("updatedAtMs", p.updatedAtMs)
        put("muteOriginalVideo", p.muteOriginalVideo)
        put("originalVideoVolume", p.originalVideoVolume.toDouble())
        put("originalFadeInMs", p.originalFadeInMs)
        put("originalFadeOutMs", p.originalFadeOutMs)
        put("noiseReductionOnOriginal", p.noiseReductionOnOriginal)
        put("showShortsSafeGuides", p.showShortsSafeGuides)
        put("exportQuality", p.exportQuality.key)
        put("exportFps", p.exportFps)
        put("lastExportedPath", p.lastExportedPath)

        put("clips", JSONArray().apply {
            p.clips.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("title", c.title)
                    put("uriString", c.uriString)
                    put("localFilePath", c.localFilePath)
                    put("thumbnailPath", c.thumbnailPath)
                    put("youtubeVideoId", c.youtubeVideoId)
                    put("sourceDurationMs", c.sourceDurationMs)
                    put("trimStartMs", c.trimStartMs)
                    put("trimEndMs", c.trimEndMs)
                    put("speed", c.speed.toDouble())
                    put("isReversed", c.isReversed)
                    put("isFrozenFrame", c.isFrozenFrame)
                    put("freezeDurationMs", c.freezeDurationMs)
                    put("transitionToNext", c.transitionToNext.key)
                    put("volume", c.volume.toDouble())
                    put("isMuted", c.isMuted)
                })
            }
        })

        put("audioTracks", JSONArray().apply {
            p.audioTracks.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("title", a.title)
                    put("uriString", a.uriString)
                    put("localFilePath", a.localFilePath)
                    put("isVoiceover", a.isVoiceover)
                    put("soundEffect", a.soundEffect?.key ?: "")
                    put("startAtTimelineMs", a.startAtTimelineMs)
                    put("trimStartMs", a.trimStartMs)
                    put("trimEndMs", a.trimEndMs)
                    put("volume", a.volume.toDouble())
                    put("fadeInMs", a.fadeInMs)
                    put("fadeOutMs", a.fadeOutMs)
                    put("noiseReductionEnabled", a.noiseReductionEnabled)
                })
            }
        })

        put("textOverlays", JSONArray().apply {
            p.textOverlays.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("text", t.text)
                    put("startMs", t.startMs)
                    put("endMs", t.endMs)
                    put("xFraction", t.xFraction.toDouble())
                    put("yFraction", t.yFraction.toDouble())
                    put("font", t.font.key)
                    put("customFontPath", t.customFontPath)
                    put("customFontName", t.customFontName)
                    put("fontSizeSp", t.fontSizeSp.toDouble())
                    put("textColorHex", t.textColorHex)
                    put("hasShadow", t.hasShadow)
                    put("hasStroke", t.hasStroke)
                    put("strokeColorHex", t.strokeColorHex)
                    put("hasBackgroundBox", t.hasBackgroundBox)
                    put("backgroundColorHex", t.backgroundColorHex)
                    put("alignment", t.alignment.key)
                    put("enterAnimation", t.enterAnimation.key)
                    put("exitAnimation", t.exitAnimation.key)
                    put("isCaption", t.isCaption)
                    put("scale", t.scale.toDouble())
                    put("isGradientText", t.isGradientText)
                    put("gradientEndColorHex", t.gradientEndColorHex)
                    put("keyframes", keyframesToJson(t.keyframes))
                })
            }
        })

        put("visualOverlays", JSONArray().apply {
            p.visualOverlays.forEach { v ->
                put(JSONObject().apply {
                    put("id", v.id)
                    put("label", v.label)
                    put("kind", v.kind)
                    put("stickerEmoji", v.stickerEmoji)
                    put("mediaUriString", v.mediaUriString)
                    put("localFilePath", v.localFilePath)
                    put("startMs", v.startMs)
                    put("endMs", v.endMs)
                    put("xFraction", v.xFraction.toDouble())
                    put("yFraction", v.yFraction.toDouble())
                    put("scale", v.scale.toDouble())
                    put("opacity", v.opacity.toDouble())
                    put("colorHex", v.colorHex)
                    put("removeBackground", v.removeBackground)
                    put("maskShape", v.maskShape.key)
                    put("keyframes", keyframesToJson(v.keyframes))
                })
            }
        })

        put("colorGrading", JSONObject().apply {
            put("filterKey", p.colorGrading.filterKey)
            put("brightness", p.colorGrading.brightness.toDouble())
            put("contrast", p.colorGrading.contrast.toDouble())
            put("saturation", p.colorGrading.saturation.toDouble())
            put("warmth", p.colorGrading.warmth.toDouble())
            put("sharpness", p.colorGrading.sharpness.toDouble())
            put("visualEffect", p.colorGrading.visualEffect.key)
        })

        put("transform", JSONObject().apply {
            put("aspectRatio", p.transform.aspectRatio.key)
            put("rotationDegrees", p.transform.rotationDegrees)
            put("flipHorizontal", p.transform.flipHorizontal)
            put("flipVertical", p.transform.flipVertical)
            put("cropZoom", p.transform.cropZoom.toDouble())
            put("backgroundStyle", p.transform.backgroundStyle.key)
            put("backgroundColorHex", p.transform.backgroundColorHex)
            put("stabilizeEnabled", p.transform.stabilizeEnabled)
            put("clipAnimation", p.transform.clipAnimation.key)
        })

        put("coverDesign", JSONObject().apply {
            put("imageUriString", p.coverDesign.imageUriString)
            put("localImagePath", p.coverDesign.localImagePath)
            put("removeImageBackground", p.coverDesign.removeImageBackground)
            put("template", p.coverDesign.template.key)
            put("aspectRatio", p.coverDesign.aspectRatio.key)
            put("headlineText", p.coverDesign.headlineText)
            put("subtitleText", p.coverDesign.subtitleText)
            put("font", p.coverDesign.font.key)
            put("customFontPath", p.coverDesign.customFontPath)
            put("customFontName", p.coverDesign.customFontName)
            put("headlineColorHex", p.coverDesign.headlineColorHex)
            put("stickerEmoji", p.coverDesign.stickerEmoji)
            put("renderedCoverPath", p.coverDesign.renderedCoverPath)
        })
    }

    private fun jsonToProject(o: JSONObject): MontageProject? = runCatching {
        val clipsArr = o.optJSONArray("clips") ?: JSONArray()
        val clips = buildList {
            for (i in 0 until clipsArr.length()) {
                val c = clipsArr.getJSONObject(i)
                add(
                    TimelineVideoClip(
                        id = c.optString("id"),
                        title = c.optString("title"),
                        uriString = c.optString("uriString"),
                        localFilePath = c.optString("localFilePath"),
                        thumbnailPath = c.optString("thumbnailPath"),
                        youtubeVideoId = c.optString("youtubeVideoId"),
                        sourceDurationMs = c.optLong("sourceDurationMs", 15_000L),
                        trimStartMs = c.optLong("trimStartMs", 0L),
                        trimEndMs = c.optLong("trimEndMs", 15_000L),
                        speed = c.optDouble("speed", 1.0).toFloat(),
                        isReversed = c.optBoolean("isReversed", false),
                        isFrozenFrame = c.optBoolean("isFrozenFrame", false),
                        freezeDurationMs = c.optLong("freezeDurationMs", 3_000L),
                        transitionToNext = ClipTransitionType.fromKey(c.optString("transitionToNext")),
                        volume = c.optDouble("volume", 1.0).toFloat(),
                        isMuted = c.optBoolean("isMuted", false)
                    )
                )
            }
        }
        val audioArr = o.optJSONArray("audioTracks") ?: JSONArray()
        val audioTracks = buildList {
            for (i in 0 until audioArr.length()) {
                val a = audioArr.getJSONObject(i)
                val sfxKey = a.optString("soundEffect")
                add(
                    TimelineAudioTrack(
                        id = a.optString("id"),
                        title = a.optString("title"),
                        uriString = a.optString("uriString"),
                        localFilePath = a.optString("localFilePath"),
                        isVoiceover = a.optBoolean("isVoiceover", false),
                        soundEffect = if (sfxKey.isNotBlank()) StudioSoundEffect.fromKey(sfxKey) else null,
                        startAtTimelineMs = a.optLong("startAtTimelineMs", 0L),
                        trimStartMs = a.optLong("trimStartMs", 0L),
                        trimEndMs = a.optLong("trimEndMs", 15_000L),
                        volume = a.optDouble("volume", 0.85).toFloat(),
                        fadeInMs = a.optLong("fadeInMs", 0L),
                        fadeOutMs = a.optLong("fadeOutMs", 0L),
                        noiseReductionEnabled = a.optBoolean("noiseReductionEnabled", false)
                    )
                )
            }
        }
        val textArr = o.optJSONArray("textOverlays") ?: JSONArray()
        val textOverlays = buildList {
            for (i in 0 until textArr.length()) {
                val t = textArr.getJSONObject(i)
                add(
                    TimelineTextOverlay(
                        id = t.optString("id"),
                        text = t.optString("text"),
                        startMs = t.optLong("startMs", 0L),
                        endMs = t.optLong("endMs", 5_000L),
                        xFraction = t.optDouble("xFraction", 0.5).toFloat(),
                        yFraction = t.optDouble("yFraction", 0.78).toFloat(),
                        font = MontageArabicFont.fromKey(t.optString("font")),
                        customFontPath = t.optString("customFontPath"),
                        customFontName = t.optString("customFontName"),
                        fontSizeSp = t.optDouble("fontSizeSp", 22.0).toFloat(),
                        textColorHex = t.optLong("textColorHex", 0xFFFFFFFF),
                        hasShadow = t.optBoolean("hasShadow", true),
                        hasStroke = t.optBoolean("hasStroke", true),
                        strokeColorHex = t.optLong("strokeColorHex", 0xFF000000),
                        hasBackgroundBox = t.optBoolean("hasBackgroundBox", true),
                        backgroundColorHex = t.optLong("backgroundColorHex", 0x99000000),
                        alignment = TextAlignmentMode.fromKey(t.optString("alignment")),
                        enterAnimation = TextAnimationType.fromKey(t.optString("enterAnimation")),
                        exitAnimation = TextAnimationType.fromKey(t.optString("exitAnimation")),
                        isCaption = t.optBoolean("isCaption", false),
                        scale = t.optDouble("scale", 1.0).toFloat(),
                        isGradientText = t.optBoolean("isGradientText", false),
                        gradientEndColorHex = t.optLong("gradientEndColorHex", 0xFF1598E5),
                        keyframes = jsonToKeyframes(t.optJSONArray("keyframes"))
                    )
                )
            }
        }
        val visualArr = o.optJSONArray("visualOverlays") ?: JSONArray()
        val visualOverlays = buildList {
            for (i in 0 until visualArr.length()) {
                val v = visualArr.getJSONObject(i)
                add(
                    TimelineVisualOverlay(
                        id = v.optString("id"),
                        label = v.optString("label"),
                        kind = v.optString("kind", "STICKER"),
                        stickerEmoji = v.optString("stickerEmoji"),
                        mediaUriString = v.optString("mediaUriString"),
                        localFilePath = v.optString("localFilePath"),
                        startMs = v.optLong("startMs", 0L),
                        endMs = v.optLong("endMs", 6_000L),
                        xFraction = v.optDouble("xFraction", 0.5).toFloat(),
                        yFraction = v.optDouble("yFraction", 0.35).toFloat(),
                        scale = v.optDouble("scale", 1.0).toFloat(),
                        opacity = v.optDouble("opacity", 1.0).toFloat(),
                        colorHex = v.optLong("colorHex", 0xFFFACC15),
                        removeBackground = v.optBoolean("removeBackground", false),
                        maskShape = OverlayMaskShape.fromKey(v.optString("maskShape")),
                        keyframes = jsonToKeyframes(v.optJSONArray("keyframes"))
                    )
                )
            }
        }

        val cg = o.optJSONObject("colorGrading")
        val tr = o.optJSONObject("transform")
        val cv = o.optJSONObject("coverDesign")

        MontageProject(
            id = o.optString("id"),
            title = o.optString("title", "مشروع مونتاج"),
            createdAtMs = o.optLong("createdAtMs"),
            updatedAtMs = o.optLong("updatedAtMs"),
            clips = clips,
            audioTracks = audioTracks,
            textOverlays = textOverlays,
            visualOverlays = visualOverlays,
            colorGrading = if (cg != null) ColorGradingState(
                filterKey = cg.optString("filterKey", "original"),
                brightness = cg.optDouble("brightness", 0.0).toFloat(),
                contrast = cg.optDouble("contrast", 0.0).toFloat(),
                saturation = cg.optDouble("saturation", 0.0).toFloat(),
                warmth = cg.optDouble("warmth", 0.0).toFloat(),
                sharpness = cg.optDouble("sharpness", 0.0).toFloat(),
                visualEffect = VideoEffectType.fromKey(cg.optString("visualEffect"))
            ) else ColorGradingState(),
            transform = if (tr != null) TransformState(
                aspectRatio = StudioAspectRatio.fromKey(tr.optString("aspectRatio")),
                rotationDegrees = tr.optInt("rotationDegrees", 0),
                flipHorizontal = tr.optBoolean("flipHorizontal", false),
                flipVertical = tr.optBoolean("flipVertical", false),
                cropZoom = tr.optDouble("cropZoom", 1.0).toFloat(),
                backgroundStyle = CanvasBackgroundStyle.fromKey(tr.optString("backgroundStyle")),
                backgroundColorHex = tr.optLong("backgroundColorHex", 0xFF0A0B14),
                stabilizeEnabled = tr.optBoolean("stabilizeEnabled", false),
                clipAnimation = MontageClipAnimation.fromKey(tr.optString("clipAnimation"))
            ) else TransformState(),
            coverDesign = if (cv != null) CoverDesignState(
                imageUriString = cv.optString("imageUriString"),
                localImagePath = cv.optString("localImagePath"),
                removeImageBackground = cv.optBoolean("removeImageBackground", false),
                template = CoverTemplatePreset.fromKey(cv.optString("template")),
                aspectRatio = StudioAspectRatio.fromKey(cv.optString("aspectRatio")),
                headlineText = cv.optString("headlineText"),
                subtitleText = cv.optString("subtitleText"),
                font = MontageArabicFont.fromKey(cv.optString("font")),
                customFontPath = cv.optString("customFontPath"),
                customFontName = cv.optString("customFontName"),
                headlineColorHex = cv.optLong("headlineColorHex", 0xFFFFFFFF),
                stickerEmoji = cv.optString("stickerEmoji"),
                renderedCoverPath = cv.optString("renderedCoverPath")
            ) else CoverDesignState(),
            muteOriginalVideo = o.optBoolean("muteOriginalVideo", false),
            originalVideoVolume = o.optDouble("originalVideoVolume", 1.0).toFloat(),
            originalFadeInMs = o.optLong("originalFadeInMs", 0L),
            originalFadeOutMs = o.optLong("originalFadeOutMs", 0L),
            noiseReductionOnOriginal = o.optBoolean("noiseReductionOnOriginal", false),
            showShortsSafeGuides = o.optBoolean("showShortsSafeGuides", false),
            exportQuality = StudioExportQuality.fromKey(o.optString("exportQuality")),
            exportFps = o.optInt("exportFps", 30),
            lastExportedPath = o.optString("lastExportedPath")
        )
    }.getOrNull()

    private fun keyframesToJson(kfs: List<OverlayKeyframe>): JSONArray = JSONArray().apply {
        kfs.forEach { k ->
            put(JSONObject().apply {
                put("id", k.id)
                put("timeMs", k.timeMs)
                put("x", k.xFraction.toDouble())
                put("y", k.yFraction.toDouble())
                put("scale", k.scale.toDouble())
                put("opacity", k.opacity.toDouble())
            })
        }
    }

    private fun jsonToKeyframes(arr: JSONArray?): List<OverlayKeyframe> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val k = arr.getJSONObject(i)
                add(
                    OverlayKeyframe(
                        id = k.optString("id"),
                        timeMs = k.optLong("timeMs"),
                        xFraction = k.optDouble("x", 0.5).toFloat(),
                        yFraction = k.optDouble("y", 0.5).toFloat(),
                        scale = k.optDouble("scale", 1.0).toFloat(),
                        opacity = k.optDouble("opacity", 1.0).toFloat()
                    )
                )
            }
        }
    }

    private fun exportToJson(r: MontageExportRecord): JSONObject = JSONObject().apply {
        put("id", r.id)
        put("projectId", r.projectId)
        put("title", r.title)
        put("outputPath", r.outputPath)
        put("coverPath", r.coverPath)
        put("durationFormatted", r.durationFormatted)
        put("fileSizeFormatted", r.fileSizeFormatted)
        put("qualityLabel", r.qualityLabel)
        put("aspectLabel", r.aspectLabel)
        put("isAudioOnly", r.isAudioOnly)
        put("exportedAtMs", r.exportedAtMs)
    }

    private fun bookmarkToJson(b: MontageBookmarkItem): JSONObject = JSONObject().apply {
        put("id", b.id)
        put("title", b.title)
        put("channelName", b.channelName)
        put("durationFormatted", b.durationFormatted)
        put("durationMs", b.durationMs)
        put("thumbnailUrl", b.thumbnailUrl)
        put("thumbnailLocalPath", b.thumbnailLocalPath)
        put("uriString", b.uriString)
        put("localFilePath", b.localFilePath)
        put("youtubeVideoId", b.youtubeVideoId)
        put("isRemote", b.isRemote)
        put("savedAtMs", b.savedAtMs)
    }

    companion object {
        private const val PREFS_NAME = "rahma_montage_studio_store"
        private const val KEY_PROJECTS = "montage_projects_json"
        private const val KEY_EXPORTS = "montage_exports_json"
        private const val KEY_BOOKMARKS = "montage_bookmarks_json"
        private const val KEY_STUDIO_SETTINGS = "montage_studio_settings_json"
    }
}
