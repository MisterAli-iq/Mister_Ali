package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.example.data.cache.AppCacheManager
import com.example.data.cache.CrashDiagnosticsLogger
import com.example.data.cache.SessionVideoCacheManager
import com.example.data.local.LocalMediaThumbnailHelper
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Custom [Application] configuring global high-capacity Coil [ImageLoader],
 * session-scoped Media3 [androidx.media3.datasource.cache.SimpleCache], HTTP caches,
 * non-blocking startup housekeeping, and OS memory-pressure shedding for maximum stability.
 */
class RahmaApplication : Application(), ImageLoaderFactory {

    private val appHousekeepingScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, err ->
            android.util.Log.w("RahmaApplication", "Startup housekeeping skipped: ${err.message}")
        }
    )

    private fun isIsolatedAddonProcess(): Boolean {
        val processName = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            runCatching { getProcessName() }.getOrNull().orEmpty()
        } else {
            ""
        }
        return processName.contains(":addon_")
    }

    override fun onCreate() {
        super.onCreate()
        CrashDiagnosticsLogger.install(this)
        // Isolated add-on OS processes (:addon_montage, :addon_vault, :addon_cleaner, :addon_equalizer)
        // must NEVER touch the main player's playback session cache or run main-app startup housekeeping.
        if (isIsolatedAddonProcess()) {
            return
        }
        runCatching {
            AppCacheManager.initialize(this)
        }.onFailure { err ->
            android.util.Log.w("RahmaApplication", "AppCacheManager init skipped: ${err.message}")
        }
        appHousekeepingScope.launch {
            runCatching {
                // Sweep any leftover temporary session playback cache from a prior force-killed session off Main thread
                SessionVideoCacheManager.clearAllSessionCache(this@RahmaApplication)
            }
            runCatching {
                // Keep persistent local thumbnail disk cache cleanly within its 120 MB LRU budget
                LocalMediaThumbnailHelper.pruneDiskCacheIfNeeded(this@RahmaApplication)
            }
        }
    }

    override fun newImageLoader(): ImageLoader {
        return AppCacheManager.getImageLoader(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        AppCacheManager.trimMemory(level)
    }

    override fun onLowMemory() {
        super.onLowMemory()
        AppCacheManager.trimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
    }
}
