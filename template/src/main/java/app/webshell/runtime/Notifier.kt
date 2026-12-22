package app.webshell.runtime

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.util.concurrent.atomic.AtomicInteger

object Notifier {
    private const val CHANNEL = "webapp"
    private val ids = AtomicInteger(1)

    fun canPost(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun show(ctx: Context, title: String, body: String, tag: String) {
        if (!canPost(ctx)) return
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(NotificationChannel(CHANNEL, "Notifications", NotificationManager.IMPORTANCE_DEFAULT))
            }
        }
        val open = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pi = PendingIntent.getActivity(ctx, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        try {
            val id = if (tag.isEmpty()) ids.getAndIncrement() else tag.hashCode()
            NotificationManagerCompat.from(ctx).notify(id, n)
        } catch (_: SecurityException) {
        }
    }

    private const val DL_CHANNEL = "downloads"

    private fun ensureDownloadChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(DL_CHANNEL) == null) {
                nm.createNotificationChannel(NotificationChannel(DL_CHANNEL, "Downloads", NotificationManager.IMPORTANCE_LOW))
            }
        }
    }

    fun progress(ctx: Context, id: Int, name: String, done: Long, total: Long) {
        if (!canPost(ctx)) return
        ensureDownloadChannel(ctx)
        val b = NotificationCompat.Builder(ctx, DL_CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(name)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        if (total > 0) b.setProgress(100, (done * 100 / total).toInt(), false).setContentText("${done * 100 / total}%")
        else b.setProgress(0, 0, true).setContentText("${done / 1024} KB")
        try { NotificationManagerCompat.from(ctx).notify(DL_TAG, id, b.build()) } catch (_: SecurityException) { }
    }

    fun done(ctx: Context, id: Int, name: String, uri: android.net.Uri?, mime: String) {
        if (!canPost(ctx)) return
        ensureDownloadChannel(ctx)
        val b = NotificationCompat.Builder(ctx, DL_CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(name)
            .setContentText("Download complete")
            .setAutoCancel(true)
        if (uri != null && uri.scheme != "file") {
            val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            b.setContentIntent(PendingIntent.getActivity(ctx, id, view, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        }
        try { NotificationManagerCompat.from(ctx).notify(DL_TAG, id, b.build()) } catch (_: SecurityException) { }
    }

    fun cancel(ctx: Context, id: Int) { NotificationManagerCompat.from(ctx).cancel(DL_TAG, id) }

    private const val DL_TAG = "download"
}
