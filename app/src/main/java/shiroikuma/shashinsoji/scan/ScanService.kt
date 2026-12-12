package shiroikuma.shashinsoji.scan

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import shiroikuma.shashinsoji.MainActivity
import shiroikuma.shashinsoji.R
import shiroikuma.shashinsoji.data.AppState
import shiroikuma.shashinsoji.sk.SkLanguage
import shiroikuma.shashinsoji.ui.Desk

/**
 * Keeps the app alive while a directory is read: thousands of photos take minutes, and the phone
 * may be put away meanwhile. A notice shows how far the reading has come.
 */
class ScanService : Service() {
    companion object {
        private const val CHANNEL = "scan"
        private const val NOTICE = 2
        private const val EXTRA_DIRECTORY = "directory"
        private const val EXTRA_ALL = "all"
        private const val ACTION_STOP = "stop"

        /** Reads [directories] one after the other, without opening any of them. */
        fun startAll(context: Context, directories: List<String>) {
            context.startForegroundService(Intent(context, ScanService::class.java).putExtra(EXTRA_ALL, directories.toTypedArray()))
        }

        fun start(context: Context, directory: String) {
            context.startForegroundService(Intent(context, ScanService::class.java).putExtra(EXTRA_DIRECTORY, directory))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, ScanService::class.java).setAction(ACTION_STOP))
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val words = SkLanguage.words(this)
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, words.getString(R.string.scan_notice_channel), NotificationManager.IMPORTANCE_LOW))
        startForeground(NOTICE, notice(words, null), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        if (intent?.action == ACTION_STOP) {
            job?.cancel()
            if (job == null) stopSelf()
            return START_NOT_STICKY
        }
        val directory = intent?.getStringExtra(EXTRA_DIRECTORY)
        val all = intent?.getStringArrayExtra(EXTRA_ALL)
        if (directory == null && all == null) { if (job == null) stopSelf(); return START_NOT_STICKY }
        val app = applicationContext
        val before = job
        var mine: Job? = null
        mine = scope.launch {
            // A reading that is still running is for a directory that was left: it ends first.
            before?.cancelAndJoin()
            val ticker = launch {
                while (true) {
                    manager.notify(NOTICE, notice(words, Scanner.progress))
                    delay(1_000)
                }
            }
            try {
                val below = AppState.bool(AppState.SUBDIRECTORIES, false)
                if (directory != null) Desk.take(app, Scanner.scan(app, directory, below))
                else all.orEmpty().forEachIndexed { i, each ->
                    if (!java.io.File(each).isDirectory) return@forEachIndexed
                    Desk.runAt(i + 1, all.orEmpty().size, each)
                    Desk.survey(app, Scanner.scan(app, each, below))
                }
            } catch (_: CancellationException) {
                if (directory != null) Desk.scanStopped(directory)
            } catch (e: Exception) {
                if (directory != null) Desk.scanFailed(directory, e) else Desk.trouble = e.message ?: e.javaClass.simpleName
            } finally {
                if (directory == null) Desk.runEnded()
                ticker.cancel()
                // Only the newest reading ends the service: an older one that was stopped leaves it to its successor.
                if (job === mine) {
                    job = null
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
        }
        job = mine
        return START_NOT_STICKY
    }

    private fun notice(words: Context, progress: Progress?): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher_monochrome)
            .setContentTitle(words.getString(R.string.scan_notice_title))
            .setContentText(progress?.let { words.getString(R.string.scan_progress, it.done, it.total) })
            .setProgress(progress?.total ?: 0, progress?.done ?: 0, progress == null)
            .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(open)
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
