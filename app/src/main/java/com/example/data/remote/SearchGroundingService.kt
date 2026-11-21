package com.example.data.remote

import android.util.Log
import com.example.model.AppSettings
import com.example.model.LinkSourceType
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.GroundingMetadata
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "SearchGroundingService"
private const val GROUNDED_MODEL_NAME = "gemini-3.8-flash"
private const val INFERENCE_TIMEOUT_MS = 60_000L

data class GroundedWebSource(
    val title: String,
    val uri: String,
    val domain: String
)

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

    private val groundedModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = GROUNDED_MODEL_NAME,
            tools = listOf(Tool.googleSearch()),
            systemInstruction = content {
                text(
                    "أنت باحث ذكي متخصص في الفنانة العراقية رحمة رياض (Rahma Riad) وقناتها الرسمية @RahmaRiad وحسابها الرسمي على إنستغرام instagram.com/rahmariadh (@rahmariadh)، " +
                        "وأغانيها وألبوماتها وحفلاتها ومهرجاناتها وبرامجها التلفزيونية وآخر أخبارها الفنية. " +
                        "استخدم أداة البحث في Google دائماً للحصول على أحدث المعلومات الموثوقة والتواريخ الحقيقية والروابط المباشرة. " +
                        "أجب باللغة العربية بشكل مرتب وموجز ومباشر مع ذكر اسم المصدر أو المنصة لكل نتيجة والروابط المباشرة عند توفرها."
                )
            }
        )
    }

    private val generalGroundedModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = GROUNDED_MODEL_NAME,
            tools = listOf(Tool.googleSearch()),
            systemInstruction = content {
                text(
                    "أنت محرك بحث ذكي شامل متصل ببحث Google للبحث عن أي أغنية أو فنان أو مقطع فيديو أو موضوع أو خبر في مختلف المنصات والمواقع. " +
                        "استخدم أداة البحث في Google دائماً للحصول على أدق النتائج والمعلومات المحدثة والروابط المباشرة. " +
                        "أجب باللغة العربية بشكل مرتب وموجز ومباشر مع ذكر اسم المصدر أو المنصة لكل نتيجة والروابط المباشرة عند توفرها."
                )
            }
        )
    }

    fun buildSearchPrompt(
        rawQuery: String,
        enabledSources: List<LinkSourceType> = LinkSourceType.twelvePlatforms,
        customDomains: List<String> = emptyList(),
        openGlobalSearch: Boolean = false
    ): String {
        val cleaned = rawQuery.trim()
        val scopedPlatforms = enabledSources
            .filter { it != LinkSourceType.OTHER }
        val customEnabled = LinkSourceType.OTHER in enabledSources && customDomains.isNotEmpty()
        val customSuffix = if (customEnabled) " والمواقع المخصصة (${customDomains.joinToString("، ")})" else ""
        val scopeHint = when {
            openGlobalSearch && scopedPlatforms.isEmpty() && !customEnabled ->
                " (من جميع المصادر والمنصات الموثوقة)."
            openGlobalSearch && scopedPlatforms.size >= LinkSourceType.twelvePlatforms.size && !customEnabled ->
                " (من جميع المنصات والمواقع المفتوحة)."
            (scopedPlatforms.isEmpty() && !customEnabled) ->
                " (يشمل يوتيوب @RahmaRiad وإنستغرام instagram.com/rahmariadh والمصادر الرسمية)."
            scopedPlatforms.size >= LinkSourceType.twelvePlatforms.size && !customEnabled ->
                " (يشمل يوتيوب @RahmaRiad وإنستغرام instagram.com/rahmariadh والمصادر الرسمية)."
            scopedPlatforms.size == 1 && !customEnabled -> {
                val single = scopedPlatforms.first()
                val extra = if (!openGlobalSearch && single == LinkSourceType.INSTAGRAM) " instagram.com/rahmariadh" else ""
                " ركّز البحث حصرياً على مصدر: ${single.titleArabic} (${single.hostsSummary}$extra)."
            }
            scopedPlatforms.isEmpty() && customEnabled ->
                " ركّز البحث حصرياً على المواقع المحددة: ${customDomains.joinToString("، ")}."
            else ->
                " ركّز البحث حصرياً على المصادر المحددة فقط: ${scopedPlatforms.joinToString("، ") { "${it.titleArabic} (${it.hostsSummary})" }}$customSuffix."
        }

        if (openGlobalSearch) {
            return if (cleaned.isBlank()) {
                "ما هي أحدث الأغاني والفيديوهات والأعمال الفنية الرائجة حالياً؟ استخدم بحث Google لعرض أحدث النتائج الموثوقة مع ذكر المصدر والرابط المباشر.$scopeHint"
            } else {
                "ابحث في Google بشكل شامل وقدّم معلومات محدثة ودقيقة وروابط مباشرة حول: \"$cleaned\" مع ذكر اسم المصدر أو المنصة.$scopeHint"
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
            "ابحث في Google وقدّم معلومات محدثة ودقيقة ونتائج قريبة وذات صلة عن الفنانة رحمة رياض (@RahmaRiad) فيما يخص: \"$cleaned\" (مثل الأغنية، الحفل، الملحن/الشاعر، تاريخ الإصدار، أو المقابلات الرسمية) مع ذكر المصدر.$scopeHint"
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
        val openGlobalSearch = settings?.globalOpenSearchEnabled == true
        val displayQuery = rawQuery.trim().ifBlank {
            if (openGlobalSearch) {
                "أحدث الأغاني والفيديوهات والأخبار الرائجة"
            } else {
                "أحدث أخبار وأعمال رحمة رياض @RahmaRiad"
            }
        }
        emit(GroundedSearchUiState.Loading(displayQuery))

        val prompt = buildSearchPrompt(displayQuery, enabledSources, customDomains, openGlobalSearch)
        val targetModel = if (openGlobalSearch) generalGroundedModel else groundedModel
        val accumulatedText = StringBuilder()
        var capturedQueries: List<String> = emptyList()
        var capturedSources: List<GroundedWebSource> = emptyList()

        try {
            withTimeout(INFERENCE_TIMEOUT_MS) {
                targetModel.generateContentStream(prompt).collect { chunk ->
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
            Log.e(TAG, "Grounded search timed out after 60s for query=$displayQuery", e)
            emit(
                GroundedSearchUiState.Error(
                    query = displayQuery,
                    message = "انتهت مهلة البحث المباشر عبر Google (60 ثانية). تحقق من الاتصال وأعد المحاولة."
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
