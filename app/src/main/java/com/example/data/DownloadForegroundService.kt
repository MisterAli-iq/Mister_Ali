package com.example.data

import android.Manifest
import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.model.DownloadProgressState
import com.example.model.DownloadStatus
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicReference

/**
 * Play-policy-compliant Foreground Service (`dataSync`) that keeps active downloads alive
 * when the app is backgrounded or the screen turns off.
 *
 * Crash-hardened lifecycle:
 * - Never calls external `stopService()` while a `startForegroundService()` intent may be in flight
 *   (prevents Android 8–16 `ForegroundServiceDidNotStartInTimeException` on fast completion, failure, or retry/link renewal).
 * - Checks process foreground state on Android 12+ before calling `startForegroundService()`
 *   (prevents `ForegroundServiceStartNotAllowedException` during background retries or notification actions).
 * - Uses debounced self-stop (`scheduleStopIfIdle`) so rapid cancel -> renewLink transitions reuse the
 *   active service seamlessly without teardown races.
 */
class DownloadForegroundService : Service() {

    companion object {
        private const val TAG = "DownloadFgService"
        const val FOREGROUND_NOTIFICATION_ID = 41009
        const val GROUP_KEY_DOWNLOADS = "com.example.group.DOWNLOADS"
        const val ACTION_START_OR_UPDATE = "com.example.action.DOWNLOAD_FGS_START"
        const val ACTION_STOP_IF_IDLE = "com.example.action.DOWNLOAD_FGS_STOP_IDLE"
        private const val IDLE_STOP_DEBOUNCE_MS = 650L

        private val activeServiceRef = AtomicReference<DownloadForegroundService?>(null)

        internal fun isAppProcessInForeground(context: Context): Boolean {
            return runCatching {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return@runCatching true
                val myPid = android.os.Process.myPid()
                val proc = am.runningAppProcesses?.firstOrNull { it.pid == myPid } ?: return@runCatching true
                proc.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE
            }.getOrDefault(true)
        }

        fun ensureRunning(context: Context) {
            val appCtx = context.applicationContext ?: context
            val running = activeServiceRef.get()
            if (running != null) {
                running.cancelScheduledIdleStopAndRefresh()
                return
            }
            // On Android 12+ (API 31+), starting a Foreground Service from a backgrounded process
            // throws ForegroundServiceStartNotAllowedException (or triggers FGS start-in-time crash).
            // Skip FGS promotion cleanly when backgrounded — downloads still run safely on managerScope.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !isAppProcessInForeground(appCtx)) {
                Log.i(TAG, "Skipping FGS promotion while app is backgrounded on API ${Build.VERSION.SDK_INT}")
                return
            }
            runCatching {
                val intent = Intent(appCtx, DownloadForegroundService::class.java).apply {
                    action = ACTION_START_OR_UPDATE
                }
                ContextCompat.startForegroundService(appCtx, intent)
            }.onFailure { err ->
                Log.w(TAG, "Unable to promote download foreground service: ${err.message}")
            }
        }

        fun stopIfIdle(context: Context) {
            if (DownloadEngineManager.hasActiveDownloads()) return
            // NEVER call context.stopService() externally here: if startForegroundService() was just queued,
            // external stopService() races with onStartCommand() and causes ForegroundServiceDidNotStartInTimeException.
            // Instead, ask the running service instance to debounce and stopSelf() cleanly after startForeground().
            activeServiceRef.get()?.scheduleStopIfIdle()
        }
    }

    private val serviceExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.w(TAG, "DownloadForegroundService coroutine error: ${throwable.message}")
    }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + serviceExceptionHandler)
    private var observerJob: Job? = null
    private var idleStopJob: Job? = null
    private var lastNotificationUpdateMs: Long = 0L
    private var lastNotifiedSignature: String = ""

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        activeServiceRef.set(this)
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        activeServiceRef.set(this)
        val activeList = DownloadEngineManager.liveProgressMap.value.values
            .filter { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.PAUSED }
        // Always satisfy startForegroundService() contract IMMEDIATELY before any stopSelf decision
        val promoted = promoteToForeground(buildForegroundNotification(activeList))
        if (!promoted) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if ((intent?.action == ACTION_STOP_IF_IDLE || activeList.isEmpty()) &&
            !DownloadEngineManager.hasActiveDownloads()
        ) {
            scheduleStopIfIdle(delayMs = 450L)
        } else {
            idleStopJob?.cancel()
            idleStopJob = null
        }
        startObservingDownloads()
        return START_NOT_STICKY
    }

    internal fun cancelScheduledIdleStopAndRefresh() {
        serviceScope.launch {
            idleStopJob?.cancel()
            idleStopJob = null
            val visibleItems = DownloadEngineManager.liveProgressMap.value.values.filter {
                it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.PAUSED
            }
            if (visibleItems.isNotEmpty()) {
                updateForegroundNotificationSafe(visibleItems, force = true)
            }
        }
    }

    internal fun scheduleStopIfIdle(delayMs: Long = IDLE_STOP_DEBOUNCE_MS) {
        serviceScope.launch {
            idleStopJob?.cancel()
            idleStopJob = serviceScope.launch {
                delay(delayMs.coerceAtLeast(150L))
                val map = DownloadEngineManager.liveProgressMap.value
                val activeRunning = map.values.any { it.status == DownloadStatus.DOWNLOADING && !it.isPaused }
                if (!activeRunning && !DownloadEngineManager.hasActiveDownloads()) {
                    stopForegroundCompat()
                    stopSelf()
                }
            }
        }
    }

    private fun startObservingDownloads() {
        if (observerJob?.isActive == true) return
        observerJob = serviceScope.launch {
            DownloadEngineManager.liveProgressMap.collectLatest { map ->
                val activeRunning = map.values.filter { it.status == DownloadStatus.DOWNLOADING && !it.isPaused }
                if (activeRunning.isEmpty() && !DownloadEngineManager.hasActiveDownloads()) {
                    scheduleStopIfIdle()
                } else {
                    idleStopJob?.cancel()
                    idleStopJob = null
                    val visibleItems = map.values.filter {
                        it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.PAUSED
                    }
                    if (visibleItems.isEmpty() && !DownloadEngineManager.hasActiveDownloads()) {
                        scheduleStopIfIdle()
                        return@collectLatest
                    }
                    // When only 1 download exists, cancel any separate child notification so there is strictly 1 notification total
                    if (visibleItems.size == 1) {
                        DownloadEngineManager.cancelIndividualNotification(this@DownloadForegroundService, visibleItems.first().downloadId)
                    }
                    updateForegroundNotificationSafe(visibleItems, force = false)
                }
            }
        }
    }

    private fun updateForegroundNotificationSafe(
        visibleItems: List<DownloadProgressState>,
        force: Boolean
    ) {
        val now = System.currentTimeMillis()
        val sig = visibleItems.joinToString("|") { "${it.downloadId}:${it.status}:${it.isPaused}:${it.percent}" }
        if (!force && sig == lastNotifiedSignature && (now - lastNotificationUpdateMs) < 450L) {
            return
        }
        lastNotifiedSignature = sig
        lastNotificationUpdateMs = now
        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        if (canNotify) {
            runCatching {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.notify(FOREGROUND_NOTIFICATION_ID, buildForegroundNotification(visibleItems))
            }.onFailure { err ->
                Log.w(TAG, "Failed updating foreground notification: ${err.message}")
            }
        }
    }

    private fun promoteToForeground(notification: Notification): Boolean {
        return runCatching {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            }
            ServiceCompat.startForeground(this, FOREGROUND_NOTIFICATION_ID, notification, fgsType)
            true
        }.onFailure { err ->
            Log.w(TAG, "startForeground failed: ${err.message}")
        }.getOrDefault(false)
    }

    private fun stopForegroundCompat() {
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
    }

    private fun ensureChannel() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                if (nm.getNotificationChannel(DownloadEngineManager.CHANNEL_ID_DOWNLOADS) == null) {
                    val channel = NotificationChannel(
                        DownloadEngineManager.CHANNEL_ID_DOWNLOADS,
                        "إدارة التنزيلات",
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        description = "تتبع التنزيلات في الخلفية مع أزرار الإيقاف المؤقت والإلغاء"
                        setShowBadge(false)
                    }
                    nm.createNotificationChannel(channel)
                }
            }
        }
    }

    private fun buildOpenDownloadsPendingIntent(requestCode: Int): PendingIntent {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(DownloadEngineManager.EXTRA_OPEN_DOWNLOADS_TAB, true)
        }
        return PendingIntent.getActivity(
            this,
            requestCode,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildForegroundNotification(visibleItems: List<DownloadProgressState>): Notification {
        val openDownloadsPending = buildOpenDownloadsPendingIntent(FOREGROUND_NOTIFICATION_ID)

        // Single download: render directly with Pause/Resume & Cancel actions (strictly ONE notification)
        if (visibleItems.size == 1) {
            val item = visibleItems.first()
            val title = item.song.arabicTitle.ifBlank { item.song.title }.ifBlank { "تنزيل وسائط" }
            val isPaused = item.isPaused || item.status == DownloadStatus.PAUSED
            val pct = item.percent.coerceIn(0, 100)
            val detailLine = if (isPaused) {
                "متوقف مؤقتاً • $pct% • ${item.sizeProgressFormatted}"
            } else if (pct > 0) {
                "$pct% • ${item.sizeProgressFormatted} • ${item.speedFormatted}"
            } else {
                "جارٍ تحضير الملف للتنزيل..."
            }

            val toggleAction = if (isPaused) {
                DownloadNotificationActionReceiver.ACTION_RESUME_DOWNLOAD
            } else {
                DownloadNotificationActionReceiver.ACTION_PAUSE_DOWNLOAD
            }
            val toggleIntent = Intent(this, DownloadNotificationActionReceiver::class.java).apply {
                action = toggleAction
                putExtra(DownloadNotificationActionReceiver.EXTRA_DOWNLOAD_ID, item.downloadId)
            }
            val togglePending = PendingIntent.getBroadcast(
                this,
                ("toggle_" + item.downloadId).hashCode(),
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val cancelIntent = Intent(this, DownloadNotificationActionReceiver::class.java).apply {
                action = DownloadNotificationActionReceiver.ACTION_CANCEL_DOWNLOAD
                putExtra(DownloadNotificationActionReceiver.EXTRA_DOWNLOAD_ID, item.downloadId)
            }
            val cancelPending = PendingIntent.getBroadcast(
                this,
                ("cancel_" + item.downloadId).hashCode(),
                cancelIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            return NotificationCompat.Builder(this, DownloadEngineManager.CHANNEL_ID_DOWNLOADS)
                .setSmallIcon(if (isPaused) android.R.drawable.ic_media_pause else android.R.drawable.stat_sys_download)
                .setContentTitle(title)
                .setContentText(detailLine)
                .setSubText(if (isPaused) "متوقف مؤقتاً" else "تنزيل نشط")
                .setContentIntent(openDownloadsPending)
                .setOngoing(!isPaused)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setGroup(GROUP_KEY_DOWNLOADS)
                .setProgress(100, pct, !isPaused && pct <= 1)
                .addAction(
                    if (isPaused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause,
                    if (isPaused) "استئناف" else "إيقاف مؤقت",
                    togglePending
                )
                .addAction(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    "إلغاء",
                    cancelPending
                )
                .build()
        }

        // Multiple downloads: act as clean Group Summary unifying all download child notifications
        val activeCount = visibleItems.size.coerceAtLeast(DownloadEngineManager.activeDownloadCount().coerceAtLeast(1))
        val avgPct = if (visibleItems.isNotEmpty()) {
            visibleItems.map { it.percent.coerceIn(0, 100) }.average().toInt().coerceIn(0, 100)
        } else {
            0
        }
        val titleText = if (visibleItems.isEmpty()) {
            "جارٍ تحضير التنزيلات..."
        } else {
            "جارٍ تنزيل $activeCount ملفات ($avgPct%)"
        }
        val inboxStyle = NotificationCompat.InboxStyle()
            .setBigContentTitle(titleText)
            .setSummaryText("اضغط لفتح صفحة التنزيلات")
        visibleItems.take(5).forEach { item ->
            val label = item.song.arabicTitle.ifBlank { item.song.title }
            val st = if (item.isPaused || item.status == DownloadStatus.PAUSED) "متوقف" else "${item.percent}%"
            inboxStyle.addLine("$label • $st")
        }

        return NotificationCompat.Builder(this, DownloadEngineManager.CHANNEL_ID_DOWNLOADS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(titleText)
            .setContentText("اضغط لفتح صفحة التنزيلات • $avgPct%")
            .setStyle(inboxStyle)
            .setContentIntent(openDownloadsPending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setGroup(GROUP_KEY_DOWNLOADS)
            .setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
            .setProgress(100, avgPct, avgPct <= 0)
            .build()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        stopForegroundCompat()
        stopSelf(startId)
    }

    override fun onDestroy() {
        activeServiceRef.compareAndSet(this, null)
        idleStopJob?.cancel()
        observerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
