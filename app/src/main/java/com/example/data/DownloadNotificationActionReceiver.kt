package com.example.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Handles Pause, Resume, and Cancel action buttons directly from Android download notifications.
 */
class DownloadNotificationActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_PAUSE_DOWNLOAD = "com.example.action.NOTIF_PAUSE_DOWNLOAD"
        const val ACTION_RESUME_DOWNLOAD = "com.example.action.NOTIF_RESUME_DOWNLOAD"
        const val ACTION_CANCEL_DOWNLOAD = "com.example.action.NOTIF_CANCEL_DOWNLOAD"
        const val EXTRA_DOWNLOAD_ID = "extra_notif_download_id"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        runCatching {
            val action = intent?.action ?: return
            val downloadId = intent.getStringExtra(EXTRA_DOWNLOAD_ID)?.trim().orEmpty()
            if (downloadId.isBlank()) return
            val appCtx = context.applicationContext ?: context

            when (action) {
                ACTION_PAUSE_DOWNLOAD -> DownloadEngineManager.pauseDownload(appCtx, downloadId)
                ACTION_RESUME_DOWNLOAD -> {
                    val settings = runCatching { SettingsManager(appCtx).settings.value }
                        .getOrDefault(com.example.model.AppSettings())
                    DownloadEngineManager.resumeDownload(appCtx, downloadId, settings)
                }
                ACTION_CANCEL_DOWNLOAD -> DownloadEngineManager.cancelDownload(appCtx, downloadId)
            }
        }
    }
}
