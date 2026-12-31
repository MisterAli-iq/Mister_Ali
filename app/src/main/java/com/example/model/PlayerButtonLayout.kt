package com.example.model

/**
 * Zones where customizable video player buttons can be placed by the user.
 */
enum class PlayerButtonZone(
    val storageKey: String,
    val titleArabic: String,
    val subtitleArabic: String
) {
    INSIDE_VIDEO(
        storageKey = "IN",
        titleArabic = "داخل الفيديو",
        subtitleArabic = "تظهر في الشريط العلوي فوق الفيديو مباشرة"
    ),
    BELOW_PLAYER(
        storageKey = "BELOW",
        titleArabic = "أسفل مشغل الفيديو",
        subtitleArabic = "تظهر في شريط الأزرار السريعة أسفل الفيديو"
    ),
    OPTIONS_SHEET(
        storageKey = "OPT",
        titleArabic = "شريط الخيارات",
        subtitleArabic = "تظهر داخل قائمة الخيارات الإضافية (•••)"
    )
}

/**
 * All customizable video player tool/action buttons that the user can freely drag & move
 * between Inside Video, Below Video Player, and the Options Sheet.
 */
enum class PlayerCustomButton(
    val id: String,
    val titleArabic: String,
    val defaultZone: PlayerButtonZone
) {
    VOICE_EFFECT(
        id = "voice_effect",
        titleArabic = "نوع الصوت",
        defaultZone = PlayerButtonZone.INSIDE_VIDEO
    ),
    EQUALIZER(
        id = "equalizer",
        titleArabic = "المعادل الصوتي",
        defaultZone = PlayerButtonZone.INSIDE_VIDEO
    ),
    SHARE(
        id = "share",
        titleArabic = "مشاركة",
        defaultZone = PlayerButtonZone.BELOW_PLAYER
    ),
    DOWNLOAD(
        id = "download",
        titleArabic = "تنزيل",
        defaultZone = PlayerButtonZone.BELOW_PLAYER
    ),
    PLAYLIST(
        id = "playlist",
        titleArabic = "حفظ في قائمة",
        defaultZone = PlayerButtonZone.BELOW_PLAYER
    ),
    FEATURED(
        id = "featured",
        titleArabic = "تمييز الفيديو",
        defaultZone = PlayerButtonZone.BELOW_PLAYER
    ),
    QUALITY(
        id = "quality",
        titleArabic = "الجودة",
        defaultZone = PlayerButtonZone.OPTIONS_SHEET
    ),
    PLAY_NEXT_MODE(
        id = "play_next_mode",
        titleArabic = "التشغيل التالي والتكرار",
        defaultZone = PlayerButtonZone.OPTIONS_SHEET
    ),
    LOCK_SCREEN(
        id = "lock_screen",
        titleArabic = "قفل الشاشة",
        defaultZone = PlayerButtonZone.OPTIONS_SHEET
    ),
    VIDEO_AUDIO_MODE(
        id = "video_audio_mode",
        titleArabic = "صوت / فيديو",
        defaultZone = PlayerButtonZone.OPTIONS_SHEET
    ),
    EXTERNAL_LINK(
        id = "external_link",
        titleArabic = "فتح الرابط الأصلي",
        defaultZone = PlayerButtonZone.OPTIONS_SHEET
    ),
    BLUETOOTH(
        id = "bluetooth",
        titleArabic = "البلوتوث والصوت",
        defaultZone = PlayerButtonZone.INSIDE_VIDEO
    ),
    PIP(
        id = "pip",
        titleArabic = "النافذة العائمة (PiP)",
        defaultZone = PlayerButtonZone.INSIDE_VIDEO
    ),
    AB_LOOP(
        id = "ab_loop",
        titleArabic = "تكرار مقطع A-B",
        defaultZone = PlayerButtonZone.OPTIONS_SHEET
    ),
    SNAPSHOT(
        id = "snapshot",
        titleArabic = "التقاط صورة",
        defaultZone = PlayerButtonZone.OPTIONS_SHEET
    ),
    CAR_MODE(
        id = "car_mode",
        titleArabic = "وضع القيادة",
        defaultZone = PlayerButtonZone.BELOW_PLAYER
    );

    companion object {
        fun fromId(raw: String): PlayerCustomButton? =
            entries.firstOrNull { it.id.equals(raw.trim(), ignoreCase = true) }
    }
}

/**
 * Persisted layout of customizable video player buttons across the 3 zones.
 * Guarantees every [PlayerCustomButton] exists in exactly one zone with no duplicates.
 */
data class PlayerButtonLayoutConfig(
    val insideVideo: List<PlayerCustomButton> = defaultInsideVideo,
    val belowPlayer: List<PlayerCustomButton> = defaultBelowPlayer,
    val optionsSheet: List<PlayerCustomButton> = defaultOptionsSheet
) {
    fun buttonsIn(zone: PlayerButtonZone): List<PlayerCustomButton> = when (zone) {
        PlayerButtonZone.INSIDE_VIDEO -> insideVideo
        PlayerButtonZone.BELOW_PLAYER -> belowPlayer
        PlayerButtonZone.OPTIONS_SHEET -> optionsSheet
    }

    fun zoneOf(button: PlayerCustomButton): PlayerButtonZone = when {
        button in insideVideo -> PlayerButtonZone.INSIDE_VIDEO
        button in belowPlayer -> PlayerButtonZone.BELOW_PLAYER
        else -> PlayerButtonZone.OPTIONS_SHEET
    }

    fun moveButton(
        button: PlayerCustomButton,
        targetZone: PlayerButtonZone,
        targetIndex: Int? = null
    ): PlayerButtonLayoutConfig {
        val cleanedIn = insideVideo.filterNot { it == button }.toMutableList()
        val cleanedBelow = belowPlayer.filterNot { it == button }.toMutableList()
        val cleanedOpt = optionsSheet.filterNot { it == button }.toMutableList()

        val dest = when (targetZone) {
            PlayerButtonZone.INSIDE_VIDEO -> cleanedIn
            PlayerButtonZone.BELOW_PLAYER -> cleanedBelow
            PlayerButtonZone.OPTIONS_SHEET -> cleanedOpt
        }
        val insertIdx = if (targetIndex == null) dest.size else targetIndex.coerceIn(0, dest.size)
        dest.add(insertIdx, button)
        return PlayerButtonLayoutConfig(
            insideVideo = cleanedIn,
            belowPlayer = cleanedBelow,
            optionsSheet = cleanedOpt
        )
    }

    fun shiftWithinZone(button: PlayerCustomButton, delta: Int): PlayerButtonLayoutConfig {
        val zone = zoneOf(button)
        val list = buttonsIn(zone).toMutableList()
        val idx = list.indexOf(button)
        if (idx < 0) return this
        val target = (idx + delta).coerceIn(0, list.lastIndex)
        if (target == idx) return this
        list.removeAt(idx)
        list.add(target, button)
        return when (zone) {
            PlayerButtonZone.INSIDE_VIDEO -> copy(insideVideo = list)
            PlayerButtonZone.BELOW_PLAYER -> copy(belowPlayer = list)
            PlayerButtonZone.OPTIONS_SHEET -> copy(optionsSheet = list)
        }
    }

    fun serialize(): String {
        return listOf(
            "${PlayerButtonZone.INSIDE_VIDEO.storageKey}:${insideVideo.joinToString(",") { it.id }}",
            "${PlayerButtonZone.BELOW_PLAYER.storageKey}:${belowPlayer.joinToString(",") { it.id }}",
            "${PlayerButtonZone.OPTIONS_SHEET.storageKey}:${optionsSheet.joinToString(",") { it.id }}"
        ).joinToString("|")
    }

    companion object {
        val defaultInsideVideo: List<PlayerCustomButton> = listOf(
            PlayerCustomButton.VOICE_EFFECT,
            PlayerCustomButton.EQUALIZER,
            PlayerCustomButton.BLUETOOTH,
            PlayerCustomButton.PIP
        )
        val defaultBelowPlayer: List<PlayerCustomButton> = listOf(
            PlayerCustomButton.SHARE,
            PlayerCustomButton.DOWNLOAD,
            PlayerCustomButton.PLAYLIST,
            PlayerCustomButton.FEATURED,
            PlayerCustomButton.CAR_MODE
        )
        val defaultOptionsSheet: List<PlayerCustomButton> = listOf(
            PlayerCustomButton.QUALITY,
            PlayerCustomButton.PLAY_NEXT_MODE,
            PlayerCustomButton.LOCK_SCREEN,
            PlayerCustomButton.VIDEO_AUDIO_MODE,
            PlayerCustomButton.AB_LOOP,
            PlayerCustomButton.SNAPSHOT,
            PlayerCustomButton.EXTERNAL_LINK
        )

        val DEFAULT: PlayerButtonLayoutConfig = PlayerButtonLayoutConfig(
            insideVideo = defaultInsideVideo,
            belowPlayer = defaultBelowPlayer,
            optionsSheet = defaultOptionsSheet
        )

        fun deserialize(raw: String?): PlayerButtonLayoutConfig {
            if (raw.isNullOrBlank()) return DEFAULT
            val seen = mutableSetOf<PlayerCustomButton>()
            val inList = mutableListOf<PlayerCustomButton>()
            val belowList = mutableListOf<PlayerCustomButton>()
            val optList = mutableListOf<PlayerCustomButton>()

            raw.split("|").forEach { segment ->
                val colonIdx = segment.indexOf(':')
                if (colonIdx <= 0) return@forEach
                val zoneKey = segment.substring(0, colonIdx).trim().uppercase()
                val itemsStr = segment.substring(colonIdx + 1).trim()
                if (itemsStr.isEmpty()) return@forEach
                val targetList = when (zoneKey) {
                    PlayerButtonZone.INSIDE_VIDEO.storageKey -> inList
                    PlayerButtonZone.BELOW_PLAYER.storageKey -> belowList
                    PlayerButtonZone.OPTIONS_SHEET.storageKey -> optList
                    else -> return@forEach
                }
                itemsStr.split(",").forEach { token ->
                    val btn = PlayerCustomButton.fromId(token) ?: return@forEach
                    if (seen.add(btn)) {
                        targetList.add(btn)
                    }
                }
            }

            // Guarantee every button exists even if new buttons were introduced later
            PlayerCustomButton.entries.forEach { btn ->
                if (seen.add(btn)) {
                    when (btn.defaultZone) {
                        PlayerButtonZone.INSIDE_VIDEO -> inList.add(btn)
                        PlayerButtonZone.BELOW_PLAYER -> belowList.add(btn)
                        PlayerButtonZone.OPTIONS_SHEET -> optList.add(btn)
                    }
                }
            }

            return PlayerButtonLayoutConfig(
                insideVideo = inList,
                belowPlayer = belowList,
                optionsSheet = optList
            )
        }
    }
}
