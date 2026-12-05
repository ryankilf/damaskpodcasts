package uk.co.kilfeder.damask.podcasts.downloads

import uk.co.kilfeder.damask.podcasts.ui.platform.PlatformText
import uk.co.kilfeder.damask.podcasts.ui.platform.textNow
import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import uk.co.kilfeder.damask.podcasts.MainActivity
import uk.co.kilfeder.damask.podcasts.R

/**
 * Keeps the process going while downloads are pending (spec › Storage › Downloading): a quiet
 * "Downloading episodes" notification. The work itself is the shared queue's; this only says the
 * app is busy. If Android won't let it start (the app's in the background), downloads carry on
 * for as long as the process lives, and resume next time.
 */
class DownloadService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, notification(this), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        return START_NOT_STICKY
    }

    /** Android 15 limits data sync to six hours a day: stop, and the queue resumes on next start. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        stopSelf()
    }

    internal companion object {
        private const val CHANNEL = "downloads"
        private const val NOTIFICATION_ID = 2

        fun start(context: Context, intent: Intent) {
            try {
                context.startForegroundService(intent)
            } catch (_: ForegroundServiceStartNotAllowedException) {
                // In the background: downloads still run while the process does.
            }
        }

        private fun notification(context: Context): Notification {
            val manager = context.getSystemService(NotificationManager::class.java)
            val name = PlatformText.DOWNLOADS.textNow()
            manager.createNotificationChannel(NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_LOW))
            val open = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE,
            )
            return Notification.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(context.getString(R.string.downloads_notification))
                .setContentIntent(open)
                .setOngoing(true)
                .build()
        }
    }
}
