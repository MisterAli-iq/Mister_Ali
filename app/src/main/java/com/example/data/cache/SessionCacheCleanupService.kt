package com.example.data.cache

import android.app.Service
import android.content.Intent
import android.os.IBinder

/**
 * Lightweight non-foreground lifecycle sentinel service whose sole responsibility is
 * clearing temporary session-cached videos & Shorts the instant the user swipes the
 * app away from Recents (even if background media playback service was not started).
 */
class SessionCacheCleanupService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        SessionVideoCacheManager.clearAllSessionCache(applicationContext)
        AppCacheManager.clearSessionMediaCache(applicationContext)
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        SessionVideoCacheManager.clearAllSessionCache(applicationContext)
        super.onDestroy()
    }
}
