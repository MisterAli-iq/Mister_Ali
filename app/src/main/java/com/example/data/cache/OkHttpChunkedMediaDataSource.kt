package com.example.data.cache

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.io.InputStream
import java.util.Locale

/**
 * High-throughput HTTP/2 Media3 [DataSource] backed by a shared [OkHttpClient] connection pool.
 *
 * Key performance optimizations:
 * 1. Reuses warm HTTP/2 + TLS sessions across ExoPlayer, temporary cache, and stream resolution
 *    (eliminating repeated TCP/TLS handshakes on `HttpURLConnection`).
 * 2. Automatically splits YouTube `googlevideo.com/videoplayback` streams into bounded `&range=`
 *    slices (initial 256 KB slice for instant first frame, followed by 1.5 MB slices) — bypassing
 *    YouTube CDN's single-GET throttling that otherwise caps unbounded requests to ~60–150 KB/s.
 * 3. Extracts exact content length directly from YouTube's `clen=` query parameter in 0ms without
 *    an extra HTTP probe round-trip.
 */
@OptIn(UnstableApi::class)
class OkHttpChunkedMediaDataSource(
    private val client: OkHttpClient,
    private val defaultHeaders: Map<String, String> = emptyMap(),
    private val headerResolver: ((String) -> Map<String, String>)? = null
) : BaseDataSource(/* isNetwork = */ true) {

    class Factory(
        private val client: OkHttpClient,
        private val defaultHeaders: Map<String, String> = emptyMap(),
        private val headerResolver: ((String) -> Map<String, String>)? = null
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            OkHttpChunkedMediaDataSource(client, defaultHeaders, headerResolver)
    }

    private var activeDataSpec: DataSpec? = null
    private var baseUrl: String = ""
    private var resolvedChunkBaseUrl: String = ""
    private var useYouTubeChunking: Boolean = false
    private var opened: Boolean = false

    private var currentPosition: Long = 0L
    private var bytesRemainingToReturn: Long = C.LENGTH_UNSET.toLong()
    private var totalKnownLength: Long = C.LENGTH_UNSET.toLong()
    private var currentChunkBytesRead: Long = 0L
    private var currentChunkExpectedBytes: Long = C.LENGTH_UNSET.toLong()

    private var activeCall: Call? = null
    private var activeResponse: Response? = null
    private var activeInputStream: InputStream? = null
    private var lastResponseHeaders: Map<String, List<String>> = emptyMap()

    override fun open(dataSpec: DataSpec): Long {
        activeDataSpec = dataSpec
        baseUrl = dataSpec.uri.toString()
        resolvedChunkBaseUrl = baseUrl
        currentPosition = dataSpec.position.coerceAtLeast(0L)
        bytesRemainingToReturn = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            dataSpec.length.coerceAtLeast(0L)
        } else {
            C.LENGTH_UNSET.toLong()
        }
        useYouTubeChunking = isYouTubePlaybackUrl(baseUrl)
        totalKnownLength = if (useYouTubeChunking) {
            extractContentLengthFromUrl(baseUrl) ?: C.LENGTH_UNSET.toLong()
        } else {
            C.LENGTH_UNSET.toLong()
        }

        transferInitializing(dataSpec)

        if (bytesRemainingToReturn == 0L) {
            opened = true
            transferStarted(dataSpec)
            return 0L
        }

        if (totalKnownLength != C.LENGTH_UNSET.toLong() && currentPosition >= totalKnownLength) {
            throw HttpDataSource.HttpDataSourceException(
                "Requested position $currentPosition >= totalLength $totalKnownLength",
                dataSpec,
                PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
                HttpDataSource.HttpDataSourceException.TYPE_OPEN
            )
        }

        openNextChunk(isFirstChunk = true, dataSpec = dataSpec)
        opened = true
        transferStarted(dataSpec)

        if (bytesRemainingToReturn != C.LENGTH_UNSET.toLong()) {
            if (totalKnownLength != C.LENGTH_UNSET.toLong()) {
                val maxAvail = (totalKnownLength - dataSpec.position).coerceAtLeast(0L)
                bytesRemainingToReturn = minOf(bytesRemainingToReturn, maxAvail)
            }
            return bytesRemainingToReturn
        }

        return if (totalKnownLength != C.LENGTH_UNSET.toLong()) {
            val remaining = (totalKnownLength - dataSpec.position).coerceAtLeast(0L)
            bytesRemainingToReturn = remaining
            remaining
        } else {
            C.LENGTH_UNSET.toLong()
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemainingToReturn == 0L) return C.RESULT_END_OF_INPUT

        val spec = activeDataSpec ?: return C.RESULT_END_OF_INPUT
        while (true) {
            val stream = activeInputStream ?: return C.RESULT_END_OF_INPUT
            val toRead = if (bytesRemainingToReturn != C.LENGTH_UNSET.toLong()) {
                minOf(length.toLong(), bytesRemainingToReturn).toInt()
            } else {
                length
            }
            if (toRead <= 0) return C.RESULT_END_OF_INPUT

            val readCount = try {
                stream.read(buffer, offset, toRead)
            } catch (e: IOException) {
                throw HttpDataSource.HttpDataSourceException.createForIOException(
                    e,
                    spec,
                    HttpDataSource.HttpDataSourceException.TYPE_READ
                )
            }

            if (readCount > 0) {
                currentPosition += readCount
                currentChunkBytesRead += readCount
                if (bytesRemainingToReturn != C.LENGTH_UNSET.toLong()) {
                    bytesRemainingToReturn = (bytesRemainingToReturn - readCount).coerceAtLeast(0L)
                }
                bytesTransferred(readCount)
                return readCount
            }

            // Current HTTP response reached EOF.
            val deliveredBytes = currentChunkBytesRead
            val expectedBytes = currentChunkExpectedBytes
            closeActiveResponseQuietly()

            if (!useYouTubeChunking) {
                return C.RESULT_END_OF_INPUT
            }
            if (bytesRemainingToReturn == 0L) {
                return C.RESULT_END_OF_INPUT
            }
            if (totalKnownLength != C.LENGTH_UNSET.toLong() && currentPosition >= totalKnownLength) {
                return C.RESULT_END_OF_INPUT
            }
            // If server returned fewer bytes than our bounded chunk, we've reached real stream EOF.
            if (deliveredBytes <= 0L || (expectedBytes > 0L && deliveredBytes < expectedBytes)) {
                return C.RESULT_END_OF_INPUT
            }

            // Seamlessly open the next 1.5 MB HTTP/2 chunk on the same warm connection!
            openNextChunk(isFirstChunk = false, dataSpec = spec)
        }
    }

    override fun getUri(): Uri? = activeDataSpec?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = lastResponseHeaders

    override fun close() {
        closeActiveResponseQuietly()
        activeDataSpec = null
        if (opened) {
            opened = false
            transferEnded()
        }
    }

    private fun openNextChunk(isFirstChunk: Boolean, dataSpec: DataSpec) {
        closeActiveResponseQuietly()
        currentChunkBytesRead = 0L
        currentChunkExpectedBytes = C.LENGTH_UNSET.toLong()

        val mergedHeaders = LinkedHashMap<String, String>()
        mergedHeaders.putAll(defaultHeaders)
        headerResolver?.invoke(baseUrl)?.let { mergedHeaders.putAll(it) }
        mergedHeaders.putAll(dataSpec.httpRequestHeaders)

        val requestUrl: String
        var rangeHeaderValue: String? = null

        if (useYouTubeChunking) {
            val desiredSliceBytes = if (isFirstChunk) INITIAL_YT_CHUNK_BYTES else STANDARD_YT_CHUNK_BYTES
            val boundedLen = if (bytesRemainingToReturn != C.LENGTH_UNSET.toLong()) {
                minOf(bytesRemainingToReturn, desiredSliceBytes)
            } else {
                desiredSliceBytes
            }
            val rawEnd = currentPosition + boundedLen - 1L
            val chunkEnd = if (totalKnownLength != C.LENGTH_UNSET.toLong()) {
                minOf(rawEnd, totalKnownLength - 1L)
            } else {
                rawEnd
            }
            currentChunkExpectedBytes = (chunkEnd - currentPosition + 1L).coerceAtLeast(0L)
            requestUrl = buildChunkedRangeUrl(resolvedChunkBaseUrl, currentPosition, chunkEnd)
        } else {
            requestUrl = baseUrl
            if (currentPosition > 0L || bytesRemainingToReturn != C.LENGTH_UNSET.toLong()) {
                rangeHeaderValue = if (bytesRemainingToReturn != C.LENGTH_UNSET.toLong()) {
                    "bytes=$currentPosition-${currentPosition + bytesRemainingToReturn - 1L}"
                } else {
                    "bytes=$currentPosition-"
                }
            }
        }

        val reqBuilder = Request.Builder().url(requestUrl).get()
        var hasUserAgent = false
        for ((key, value) in mergedHeaders) {
            if (key.equals("Range", ignoreCase = true)) continue
            if (key.equals("Accept-Encoding", ignoreCase = true)) continue
            if (key.equals("User-Agent", ignoreCase = true)) hasUserAgent = true
            reqBuilder.header(key, value)
        }
        if (!hasUserAgent) {
            reqBuilder.header("User-Agent", FALLBACK_BROWSER_UA)
        }
        // Prevent transparent gzip on binary media streams so byte offsets stay exact
        reqBuilder.header("Accept-Encoding", "identity")
        if (!rangeHeaderValue.isNullOrBlank()) {
            reqBuilder.header("Range", rangeHeaderValue)
        }

        val call = client.newCall(reqBuilder.build())
        activeCall = call
        val response = try {
            call.execute()
        } catch (e: IOException) {
            activeCall = null
            throw HttpDataSource.HttpDataSourceException.createForIOException(
                e,
                dataSpec,
                if (isFirstChunk) HttpDataSource.HttpDataSourceException.TYPE_OPEN
                else HttpDataSource.HttpDataSourceException.TYPE_READ
            )
        }
        activeResponse = response
        lastResponseHeaders = response.headers.toMultimap()

        val code = response.code
        if (code !in 200..299) {
            val errHeaders = response.headers.toMultimap()
            val errMsg = response.message
            closeActiveResponseQuietly()
            throw HttpDataSource.InvalidResponseCodeException(
                code,
                errMsg,
                null,
                errHeaders,
                dataSpec,
                ByteArray(0)
            )
        }

        // Cache redirected googlevideo edge host for subsequent chunks (skips extra 302 RTTs)
        if (useYouTubeChunking && isFirstChunk) {
            val finalUrl = response.request.url.toString()
            if (finalUrl.isNotBlank() && isYouTubePlaybackUrl(finalUrl)) {
                resolvedChunkBaseUrl = stripRangeQueryParam(finalUrl)
            }
        }

        val contentRange = response.header("Content-Range")
        val parsedTotalFromHeader = parseTotalLengthFromContentRange(contentRange)
        val bodyLength = response.body?.contentLength()?.takeIf { it > 0L } ?: C.LENGTH_UNSET.toLong()
        if (parsedTotalFromHeader != null && parsedTotalFromHeader > 0L) {
            totalKnownLength = parsedTotalFromHeader
        } else if (!useYouTubeChunking && totalKnownLength == C.LENGTH_UNSET.toLong() && bodyLength > 0L) {
            totalKnownLength = if (currentPosition == 0L) bodyLength else currentPosition + bodyLength
        }
        if (useYouTubeChunking && bodyLength > 0L && currentChunkExpectedBytes > 0L && bodyLength < currentChunkExpectedBytes) {
            currentChunkExpectedBytes = bodyLength
            if (totalKnownLength == C.LENGTH_UNSET.toLong()) {
                totalKnownLength = currentPosition + bodyLength
            }
        }

        val body = response.body ?: run {
            closeActiveResponseQuietly()
            throw HttpDataSource.HttpDataSourceException(
                "Empty HTTP response body",
                dataSpec,
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                if (isFirstChunk) HttpDataSource.HttpDataSourceException.TYPE_OPEN
                else HttpDataSource.HttpDataSourceException.TYPE_READ
            )
        }
        activeInputStream = body.byteStream()
    }

    private fun closeActiveResponseQuietly() {
        runCatching { activeInputStream?.close() }
        activeInputStream = null
        runCatching { activeResponse?.close() }
        activeResponse = null
        activeCall = null
    }

    companion object {
        // First 256 KB slice delivers MP4 moov/sidx + opening keyframe in < 100ms
        const val INITIAL_YT_CHUNK_BYTES = 262_144L
        // Subsequent 1.5 MB slices defeat YouTube CDN single-GET throttling over warm HTTP/2
        const val STANDARD_YT_CHUNK_BYTES = 1_572_864L

        private const val FALLBACK_BROWSER_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

        private val CLEN_QUERY_REGEX = Regex("""[?&]clen=(\d+)""", RegexOption.IGNORE_CASE)
        private val CLEN_PATH_REGEX = Regex("""/clen/(\d+)(?:/|$)""", RegexOption.IGNORE_CASE)
        private val RANGE_QUERY_REGEX = Regex("""([?&])range=[^&]*&?""", RegexOption.IGNORE_CASE)

        fun isYouTubePlaybackUrl(url: String?): Boolean {
            val clean = url?.trim().orEmpty()
            if (clean.isBlank()) return false
            val lower = clean.lowercase(Locale.ROOT)
            if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
            if (lower.contains(".m3u8") || lower.contains("/hls_playlist/") || lower.contains("/hls_variant/")) {
                return false
            }
            if (lower.contains("local=true")) return false
            val host = runCatching { java.net.URI(clean).host?.lowercase(Locale.ROOT) }.getOrNull().orEmpty()
                .ifBlank {
                    lower.substringAfter("://", "")
                        .substringBefore("/")
                        .substringBefore("?")
                        .substringBefore(":")
                }
            return host.endsWith("googlevideo.com")
        }

        fun extractContentLengthFromUrl(url: String?): Long? {
            val clean = url?.trim().orEmpty()
            if (clean.isBlank()) return null
            val qMatch = CLEN_QUERY_REGEX.find(clean)?.groupValues?.getOrNull(1)?.toLongOrNull()
            if (qMatch != null && qMatch > 0L) return qMatch
            val pMatch = CLEN_PATH_REGEX.find(clean)?.groupValues?.getOrNull(1)?.toLongOrNull()
            if (pMatch != null && pMatch > 0L) return pMatch
            return null
        }

        fun stripRangeQueryParam(url: String): String {
            var cleaned = RANGE_QUERY_REGEX.replace(url) { match ->
                val prefix = match.groupValues[1]
                if (match.value.endsWith("&")) prefix else ""
            }
            if (cleaned.endsWith("?") || cleaned.endsWith("&")) {
                cleaned = cleaned.dropLast(1)
            }
            return cleaned
        }

        fun buildChunkedRangeUrl(baseUrl: String, startByte: Long, endByte: Long): String {
            val stripped = stripRangeQueryParam(baseUrl)
            val safeStart = startByte.coerceAtLeast(0L)
            val safeEnd = endByte.coerceAtLeast(safeStart)
            val separator = if (stripped.contains("?")) "&" else "?"
            return "$stripped${separator}range=$safeStart-$safeEnd"
        }

        fun parseTotalLengthFromContentRange(contentRange: String?): Long? {
            if (contentRange.isNullOrBlank()) return null
            val slashIdx = contentRange.lastIndexOf('/')
            if (slashIdx < 0 || slashIdx == contentRange.lastIndex) return null
            return contentRange.substring(slashIdx + 1).trim().toLongOrNull()?.takeIf { it > 0L }
        }
    }
}
