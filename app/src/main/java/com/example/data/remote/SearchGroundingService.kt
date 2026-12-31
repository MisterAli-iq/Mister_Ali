package com.example.data.remote

import android.util.Log
import com.example.data.RahmaCatalog
import com.example.model.AppSettings
import com.example.model.LinkSourceType
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.GroundingMetadata
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "SearchGroundingService"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_EXPANSION_CACHE_SIZE = 200

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class GroundedWebSource(
    val title: String,
    val uri: String,
    val domain: String
)

data class ResolvedContentCandidate(
    val title: String,
    val artist: String = "",
    val searchPhrase: String,
    val matchedSnippet: String = ""
)

data class ContentSearchExpansion(
    val canonicalQueries: List<String> = emptyList(),
    val candidates: List<ResolvedContentCandidate> = emptyList()
) {
    companion object {
        val EMPTY = ContentSearchExpansion()
    }
}

sealed interface GroundedSearchUiState {
    data object Idle : GroundedSearchUiState
    data class Loading(val query: String) : GroundedSearchUiState
    data class Streaming(
        val query: String,
        val text: String,
        val webQueries: List<String> = emptyList(),
        val sources: List<GroundedWebSource> = emptyList()
    ) : GroundedSearchUiState

    data class Success(
        val query: String,
        val text: String,
        val webQueries: List<String> = emptyList(),
        val sources: List<GroundedWebSource> = emptyList()
    ) : GroundedSearchUiState

    data class Error(
        val query: String,
        val message: String
    ) : GroundedSearchUiState
}

object SearchGroundingService {

    private val expansionCache = ConcurrentHashMap<String, ContentSearchExpansion>()

    private fun buildGroundedModel(
        modelName: String,
        level: ThinkingLevel,
        systemText: String
    ): GenerativeModel = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
        modelName = modelName,
        tools = listOf(Tool.googleSearch()),
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content {
            text(systemText)
        }
    )

    private val rahmaSystemPrompt =
        "أنت محرك بحث ذكي ضمن تطبيق ✪Mr. Tubi، منصة شاملة لجميع الفيديوهات والموسيقى والمواضيع المتنوعة، " +
            "ومتخصص في البحث مع أولوية إضافية عند الحاجة لأعمال واقتراحات الفنانة العراقية رحمة رياض (@RahmaRiad و instagram.com/rahmariadh). " +
            "إذا كتب المستخدم كلمات أو مقاطع من داخل أغنية أو فيديو أو خطاب، تعرّف أولاً على العمل الأصلي واسم الفنان/القناة. " +
            "استخدم أداة البحث في Google دائماً للحصول على أحدث المعلومات الموثوقة والتواريخ الحقيقية وأسماء الناشرين والروابط المباشرة. " +
            "أجب باللغة العربية بشكل مرتب وموجز ومباشر مع ذكر اسم الناشر والمنصة والرابط المباشر لكل نتيجة."

    private val generalSystemPrompt =
        "أنت محرك بحث ذكي شامل في تطبيق ✪Mr. Tubi متصل ببحث Google للبحث عن أي أغنية أو فنان أو مقطع فيديو أو قناة أو موضوع أو خبر في جميع المجالات والمنصات والمواقع. " +
            "إذا بحث المستخدم بكلمات من داخل الأغنية أو الفيديو أو الاقتباس، تعرّف على العمل المقصود بدقة واذكر عنوانه الحقيقي وناشره. " +
            "استخدم أداة البحث في Google دائماً للحصول على أدق النتائج والمعلومات المحدثة وأسماء الناشرين الحقيقيين والروابط المباشرة. " +
            "أجب باللغة العربية بشكل مرتب وموجز ومباشر مع ذكر اسم المصدر أو الناشر والمنصة لكل نتيجة."

    private val groundedPrimaryModel by lazy {
        buildGroundedModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, rahmaSystemPrompt)
    }

    private val groundedFallbackModel by lazy {
        buildGroundedModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, rahmaSystemPrompt)
    }

    private val generalPrimaryModel by lazy {
        buildGroundedModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, generalSystemPrompt)
    }

    private val generalFallbackModel by lazy {
        buildGroundedModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, generalSystemPrompt)
    }

    private val contentExpansionSchema = Schema.obj(
        properties = mapOf(
            "matches" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Exact official work, song, or video title"),
                        "artist" to Schema.string(description = "Artist, reciter, speaker, or channel name"),
                        "searchPhrase" to Schema.string(description = "Best concise YouTube search query combining title and artist"),
                        "matchedSnippet" to Schema.string(description = "Short lyric or spoken line matching the query")
                    ),
                    optionalProperties = listOf("artist", "matchedSnippet")
                ),
                description = "Up to 5 matching songs, videos, speeches, or works whose lyrics, dialogue, or content match the user query"
            )
        )
    )

    private fun contentResolverConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = contentExpansionSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val contentResolverPrimaryModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = contentResolverConfig(ThinkingLevel.LOW)
        )
    }

    private val contentResolverFallbackModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = contentResolverConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
        fallbackTimeoutMs: Long = FALLBACK_TIMEOUT_MS,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${primaryTimeoutMs}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; failing over", e)
        }
        return withTimeout(fallbackTimeoutMs) { block(fallback) }
    }

    private fun cacheKey(query: String, settings: AppSettings?): String {
        val modeKey = when {
            settings?.basimKarbalaiModeEnabled == true -> "BK"
            settings?.rahmaRiadModeEnabled == true -> "RR"
            else -> "ALL"
        }
        return "$modeKey|${RahmaCatalog.normalizeArabic(query)}"
    }

    fun getCachedSearchPhrases(query: String, settings: AppSettings? = null): List<String> {
        val norm = RahmaCatalog.normalizeArabic(query)
        if (norm.isBlank()) return emptyList()
        if (settings != null) {
            expansionCache[cacheKey(query, settings)]?.let { return it.canonicalQueries }
        }
        val matchingEntries = expansionCache.entries
            .filter { it.key.endsWith("|$norm") }
            .flatMap { it.value.canonicalQueries }
            .distinct()
        return matchingEntries
    }

    suspend fun resolveContentMatchesForQuery(
        rawQuery: String,
        settings: AppSettings = AppSettings(),
        totalTimeoutMs: Long = 5_000L
    ): ContentSearchExpansion {
        val cleaned = rawQuery.trim()
        if (cleaned.length < 2) return ContentSearchExpansion.EMPTY
        if (settings.basimKarbalaiModeEnabled && RahmaCatalog.isSongSearchQuery(cleaned)) {
            return ContentSearchExpansion.EMPTY
        }
        val key = cacheKey(cleaned, settings)
        expansionCache[key]?.let { return it }

        val basimRule = if (settings.basimKarbalaiModeEnabled) {
            "تنبيه إلزامي: وضع باسم الكربلائي مفعّل. أرجع فقط لطميات أو قصائد أو مجالس أو أدعية أو أناشيد أو رواديد لباسم الكربلائي بدون أي أغاني أو موسيقى."
        } else if (settings.rahmaRiadModeEnabled) {
            "فضّل اقتراحات وأعمال رحمة رياض (@RahmaRiad) إن كانت الكلمات أو المقطع يطابق إحدى أغانيها أو أعمالها، وأدرج أيضاً أي عمل مطابق آخر بوضوح."
        } else {
            "ابحث ضمن جميع الأغاني والفيديوهات والقصائد والمقاطع والأفلام والمحتوى العربي والعالمي."
        }

        val prompt = """
            المستخدم يبحث في تطبيق فيديو وموسيقى بالعبارة التالية: "$cleaned"
            قد تكون هذه العبارة عنواناً، أو مجرد كلمة أو جملة وردت داخل كلمات أغنية أو حوار أو مقطع فيديو (مثلاً: "احبك حب عمري" تطابق أغنية "شي حلو - رحمة رياض"، و"حبيتك" تطابق أغاني مثل "من تزعل - رحمة رياض" وغيرها).
            $basimRule
            استخرج حتى 5 أعمال أو فيديوهات أو أغاني حقيقية تحتوي كلماتها أو مضمونها أو عنوانها على هذه العبارة أو تقصدها مباشرة.
            أعد JSON فقط وفق المخطط المحدد.
        """.trimIndent()

        return try {
            val rawJson = withTimeout(totalTimeoutMs) {
                runWithFallback(
                    primary = contentResolverPrimaryModel,
                    fallback = contentResolverFallbackModel,
                    primaryTimeoutMs = (totalTimeoutMs * 0.65f).toLong().coerceAtLeast(1_500L),
                    fallbackTimeoutMs = (totalTimeoutMs * 0.65f).toLong().coerceAtLeast(1_500L)
                ) { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        buffer.append(chunk.text.orEmpty())
                    }
                    buffer.toString()
                }
            }
            if (rawJson.isBlank()) return ContentSearchExpansion.EMPTY
            val root = JSONObject(rawJson)
            val arr = root.optJSONArray("matches") ?: return ContentSearchExpansion.EMPTY
            val candidates = ArrayList<ResolvedContentCandidate>(arr.length())
            val queries = LinkedHashSet<String>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim()
                val artist = obj.optString("artist").trim()
                val phrase = obj.optString("searchPhrase").trim().ifBlank {
                    listOf(title, artist).filter { it.isNotBlank() }.joinToString(" ")
                }
                val snippet = obj.optString("matchedSnippet").trim()
                if (title.isBlank() && phrase.isBlank()) continue
                if (settings.basimKarbalaiModeEnabled && RahmaCatalog.isSongSearchQuery("$title $phrase")) {
                    continue
                }
                candidates.add(
                    ResolvedContentCandidate(
                        title = title.ifBlank { phrase },
                        artist = artist,
                        searchPhrase = phrase,
                        matchedSnippet = snippet
                    )
                )
                if (title.isNotBlank()) queries.add(title)
                if (phrase.isNotBlank()) queries.add(phrase)
            }
            val expansion = ContentSearchExpansion(
                canonicalQueries = queries.toList(),
                candidates = candidates
            )
            if (expansionCache.size >= MAX_EXPANSION_CACHE_SIZE) {
                expansionCache.clear()
            }
            expansionCache[key] = expansion
            expansion
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Content search expansion unavailable for '$cleaned': ${e.message}")
            ContentSearchExpansion.EMPTY
        }
    }

    fun buildSearchPrompt(
        rawQuery: String,
        enabledSources: List<LinkSourceType> = LinkSourceType.twelvePlatforms,
        customDomains: List<String> = emptyList(),
        openGlobalSearch: Boolean = true,
        prioritizeRahmaRiad: Boolean = false,
        prioritizeBasim: Boolean = false
    ): String {
        val cleaned = rawQuery.trim()
        val scopedPlatforms = enabledSources
            .filter { it != LinkSourceType.OTHER }
        val customEnabled = LinkSourceType.OTHER in enabledSources && customDomains.isNotEmpty()
        val customSuffix = if (customEnabled) " والمواقع المخصصة (${customDomains.joinToString("، ")})" else ""
        val scopeHint = when {
            scopedPlatforms.isEmpty() && !customEnabled ->
                " (من جميع المصادر والمنصات الموثوقة)."
            scopedPlatforms.size >= LinkSourceType.twelvePlatforms.size && !customEnabled ->
                " (من جميع المنصات والمواقع المفتوحة)."
            scopedPlatforms.size == 1 && !customEnabled -> {
                val single = scopedPlatforms.first()
                " ركّز البحث حصرياً على مصدر: ${single.titleArabic} (${single.hostsSummary})."
            }
            scopedPlatforms.isEmpty() && customEnabled ->
                " ركّز البحث حصرياً على المواقع المحددة: ${customDomains.joinToString("، ")}."
            else ->
                " ركّز البحث حصرياً على المصادر المحددة فقط: ${scopedPlatforms.joinToString("، ") { "${it.titleArabic} (${it.hostsSummary})" }}$customSuffix."
        }

        if (prioritizeBasim) {
            val strictBasimInstruction = "تنبيه إلزامي: وضع باسم الكربلائي مفعّل. يُمنع منعاً باتاً عرض أو اقتراح أي أغاني أو موسيقى أو مطربين. الاقتراحات والنتائج يجب أن تكون فقط في: لطميات، قصائد، مجالس، أدعية، أناشيد، رواديد."
            return if (cleaned.isBlank()) {
                "$strictBasimInstruction اعرض أحدث اللطميات والقصائد والمجالس والأدعية والأناشيد والرواديد لباسم الكربلائي.$scopeHint"
            } else {
                "$strictBasimInstruction ابحث عن: \"$cleaned\" (سواء كان عنواناً أو كلمات داخل قصيدة أو لطمية) حصراً ضمن اللطميات والقصائد والمجالس والأدعية والأناشيد والرواديد لباسم الكربلائي مع ذكر المصدر.$scopeHint"
            }
        }

        if (openGlobalSearch && !prioritizeRahmaRiad) {
            return if (cleaned.isBlank()) {
                "ما هي أحدث الفيديوهات والأغاني والأخبار والمحتوى الرائج اليوم في مختلف المجالات؟ استخدم بحث Google لعرض أحدث النتائج الموثوقة مع ذكر اسم الناشر والمنصة والرابط المباشر.$scopeHint"
            } else {
                "ابحث في Google بشكل شامل عن: \"$cleaned\" (سواء كان عنواناً أو كلمات/اقتباساً داخل أغنية أو فيديو) وقدّم الأعمال المقصودة بدقة مع ذكر اسم الناشر والمنصة والرابط المباشر.$scopeHint"
            }
        }

        if (openGlobalSearch && prioritizeRahmaRiad) {
            return if (cleaned.isBlank()) {
                "اعرض أحدث الفيديوهات والأغاني الرائجة في مختلف المواضيع والمنصات، مع إظهار واقتراح أحدث أعمال الفنانة رحمة رياض (@RahmaRiad و instagram.com/rahmariadh) بأولوية أعلى عبر بحث Google مع ذكر اسم الناشر والمنصة والرابط.$scopeHint"
            } else {
                "ابحث في Google بشكل شامل عن: \"$cleaned\" (حتى لو كان كلمات من داخل أغنية أو فيديو) مع ذكر العمل المقصود واسم الناشر والمنصة والرابط المباشر، وإعطاء أولوية للاقتراحات المرتبطة بالفنانة رحمة رياض عند توافر صلة بالموضوع.$scopeHint"
            }
        }

        if (cleaned.isBlank()) {
            return "ما هي أحدث أغاني وحفلات ومنشورات وأخبار الفنانة رحمة رياض (@RahmaRiad و instagram.com/rahmariadh) مؤخراً؟ استخدم بحث Google لعرض أحدث النتائج الموثوقة مع ذكر المصدر.$scopeHint"
        }
        val mentionsArtist = cleaned.contains("رحمة") ||
            cleaned.contains("rahma", ignoreCase = true) ||
            cleaned.contains("@rahmariad", ignoreCase = true)
        return if (mentionsArtist) {
            "ابحث في Google وقدّم معلومات محدثة ودقيقة ونتائج قريبة وذات صلة حول: \"$cleaned\" مع إبراز التواريخ والأعمال وذكر المصدر والرابط المباشر.$scopeHint"
        } else {
            "ابحث في Google وقدّم معلومات محدثة ودقيقة ونتائج قريبة وذات صلة عن الفنانة رحمة رياض (@RahmaRiad) فيما يخص: \"$cleaned\" (بما في ذلك الكلمات داخل الأغاني أو المقاطع) مع ذكر المصدر.$scopeHint"
        }
    }

    fun filterGroundedSourcesBySettings(
        sources: List<GroundedWebSource>,
        settings: AppSettings
    ): List<GroundedWebSource> {
        if (settings.allLinkSourcesEnabled && settings.customSourceConfig.enabled) return sources
        return sources.filter { src ->
            val detection = LinkValidator.detectSource(src.uri, settings.customLinkDomains)
            LinkValidator.isSourceEnabledInSettings(detection, settings)
        }
    }

    fun extractGroundingData(metadata: GroundingMetadata?): Pair<List<String>, List<GroundedWebSource>> {
        if (metadata == null) return emptyList<String>() to emptyList()
        val queries = metadata.webSearchQueries
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        val sources = metadata.groundingChunks
            .mapNotNull { chunk -> chunk.web }
            .mapNotNull { web ->
                val uri = web.uri?.trim().orEmpty()
                if (uri.isBlank()) return@mapNotNull null
                val domain = web.domain?.trim().orEmpty()
                val title = web.title?.trim()?.takeIf { it.isNotBlank() }
                    ?: domain.takeIf { it.isNotBlank() }
                    ?: uri
                GroundedWebSource(title = title, uri = uri, domain = domain)
            }
            .distinctBy { it.uri }
        return queries to sources
    }

    fun streamGroundedSearch(
        rawQuery: String,
        enabledSources: List<LinkSourceType> = LinkSourceType.twelvePlatforms,
        customDomains: List<String> = emptyList(),
        settings: AppSettings? = null
    ): Flow<GroundedSearchUiState> = flow {
        val openGlobalSearch = settings?.globalOpenSearchEnabled ?: true
        val prioritizeRahma = settings?.rahmaRiadModeEnabled ?: false
        val basimMode = settings?.basimKarbalaiModeEnabled == true
        if (basimMode && RahmaCatalog.isSongSearchQuery(rawQuery)) {
            emit(
                GroundedSearchUiState.Error(
                    query = rawQuery.trim(),
                    message = "في وضع باسم الكربلائي لا يُسمح بالبحث عن الأغاني أبداً. الاقتراحات المتاحة فقط: لطميات، قصائد، مجالس، أدعية، أناشيد، رواديد."
                )
            )
            return@flow
        }
        val displayQuery = rawQuery.trim().ifBlank {
            when {
                basimMode -> "أحدث لطميات وقصائد ومجالس وأدعية وأناشيد ورواديد باسم الكربلائي"
                prioritizeRahma -> "أحدث الفيديوهات الرائجة واقتراحات رحمة رياض"
                else -> "أحدث الفيديوهات والأغاني والمحتوى الرائج"
            }
        }
        emit(GroundedSearchUiState.Loading(displayQuery))

        val prompt = buildSearchPrompt(
            rawQuery = displayQuery,
            enabledSources = enabledSources,
            customDomains = customDomains,
            openGlobalSearch = openGlobalSearch,
            prioritizeRahmaRiad = prioritizeRahma,
            prioritizeBasim = basimMode
        )
        val primary = if (prioritizeRahma && !basimMode) groundedPrimaryModel else generalPrimaryModel
        val fallback = if (prioritizeRahma && !basimMode) groundedFallbackModel else generalFallbackModel
        val accumulatedText = StringBuilder()
        var capturedQueries: List<String> = emptyList()
        var capturedSources: List<GroundedWebSource> = emptyList()

        try {
            runWithFallback(primary = primary, fallback = fallback) { model ->
                accumulatedText.clear()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text.orEmpty()
                    if (delta.isNotEmpty()) {
                        accumulatedText.append(delta)
                    }
                    val metadata = chunk.candidates.firstOrNull()?.groundingMetadata
                    if (metadata != null) {
                        val (queries, sources) = extractGroundingData(metadata)
                        if (queries.isNotEmpty()) capturedQueries = queries
                        if (sources.isNotEmpty()) {
                            capturedSources = if (settings != null) {
                                filterGroundedSourcesBySettings(sources, settings)
                            } else {
                                sources
                            }
                        }
                    }
                    if (accumulatedText.isNotBlank() || capturedSources.isNotEmpty()) {
                        emit(
                            GroundedSearchUiState.Streaming(
                                query = displayQuery,
                                text = accumulatedText.toString(),
                                webQueries = capturedQueries,
                                sources = capturedSources
                            )
                        )
                    }
                }
            }

            val finalAnswer = accumulatedText.toString().trim()
            if (finalAnswer.isNotBlank() || capturedSources.isNotEmpty()) {
                emit(
                    GroundedSearchUiState.Success(
                        query = displayQuery,
                        text = finalAnswer.ifBlank { "تم العثور على مصادر مرتبطة في بحث Google أدناه." },
                        webQueries = capturedQueries,
                        sources = capturedSources
                    )
                )
            } else {
                emit(
                    GroundedSearchUiState.Error(
                        query = displayQuery,
                        message = "لم يُرجع البحث المباشر نتائج نصية لهذا الاستعلام؛ جرب صياغة أخرى."
                    )
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Grounded search timed out after fallback for query=$displayQuery", e)
            emit(
                GroundedSearchUiState.Error(
                    query = displayQuery,
                    message = "انتهت مهلة البحث المباشر عبر Google. تحقق من الاتصال وأعد المحاولة."
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Grounded search failed for query=$displayQuery", e)
            emit(
                GroundedSearchUiState.Error(
                    query = displayQuery,
                    message = e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "تعذر إتمام البحث المباشر عبر Google حالياً."
                )
            )
        }
    }
}
