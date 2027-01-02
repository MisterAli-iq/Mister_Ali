package com.example.data.cache

import android.content.Context
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Lightweight uncaught-exception diagnostics recorder.
 *
 * Captures the most recent fatal crash details into app-private storage
 * (`filesDir/last_crash.txt`, capped at 16 KB) before chaining back to the
 * system's default uncaught exception handler.
 */
object CrashDiagnosticsLogger {

    private const val TAG = "CrashDiagnosticsLogger"
    private const val CRASH_FILE_NAME = "last_crash.txt"
    private const val MAX_CRASH_LOG_BYTES = 16 * 1024

    private val installed = AtomicBoolean(false)

    @Volatile
    private var previousHandler: Thread.UncaughtExceptionHandler? = null

    fun install(context: Context) {
        if (!installed.compareAndSet(false, true)) return
        val appCtx = context.applicationContext ?: context
        previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                recordCrash(appCtx, thread, throwable)
            }
            val prev = previousHandler
            if (prev != null && prev !== Thread.getDefaultUncaughtExceptionHandler()) {
                prev.uncaughtException(thread, throwable)
            }
        }
    }

    internal fun formatCrashReport(
        threadName: String,
        throwable: Throwable,
        timestampMs: Long = System.currentTimeMillis()
    ): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US)
        val stack = StringWriter().also { sw ->
            PrintWriter(sw).use { pw -> throwable.printStackTrace(pw) }
        }.toString()
        val raw = buildString {
            appendLine("timestamp=${formatter.format(Date(timestampMs))}")
            appendLine("thread=$threadName")
            appendLine("type=${throwable::class.java.name}")
            appendLine("message=${throwable.message.orEmpty()}")
            appendLine("stack:")
            append(stack)
        }
        return if (raw.length > MAX_CRASH_LOG_BYTES) {
            raw.take(MAX_CRASH_LOG_BYTES)
        } else {
            raw
        }
    }

    fun recordCrash(context: Context, thread: Thread, throwable: Throwable) {
        val report = formatCrashReport(thread.name, throwable)
        Log.e(TAG, "Captured uncaught crash on thread=${thread.name}: ${throwable.message}", throwable)
        runCatching {
            val file = File(context.filesDir, CRASH_FILE_NAME)
            file.writeText(report, Charsets.UTF_8)
        }
    }

    fun readLastCrash(context: Context): String? {
        return runCatching {
            val file = File(context.filesDir, CRASH_FILE_NAME)
            if (file.exists() && file.length() > 0L) file.readText(Charsets.UTF_8) else null
        }.getOrNull()
    }

    fun clearLastCrash(context: Context) {
        runCatching {
            val file = File(context.filesDir, CRASH_FILE_NAME)
            if (file.exists()) file.delete()
        }
    }
}
