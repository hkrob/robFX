package app.robfx.work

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
import androidx.core.content.ContextCompat
import app.robfx.MainActivity
import app.robfx.R
import app.robfx.calc.Format
import app.robfx.data.Alert

object Notifier {
    private const val CHANNEL = "alerts"
    private const val UPDATES = "updates"
    private const val UPDATE_ID = 7001

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_DEFAULT),
            )
            nm.createNotificationChannel(
                NotificationChannel(UPDATES, context.getString(R.string.channel_updates), NotificationManager.IMPORTANCE_LOW),
            )
        }
    }

    /** False without the Android 13 permission, and also when notifications are switched off for the app in system settings. */
    fun canPost(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
        (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    // canPost() is the permission check; lint can't see through it, and runCatching covers a revoke racing the call.
    @android.annotation.SuppressLint("MissingPermission")
    fun alert(context: Context, alert: Alert, current: Double) {
        if (!canPost(context)) return
        val open = PendingIntent.getActivity(
            context, alert.id.toInt(),
            // Straight to that pair's converter, not the home screen.
            Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_FROM, alert.from).putExtra(MainActivity.EXTRA_TO, alert.to)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = if (alert.isMove) {
            val base = alert.base ?: current
            val pct = (current / base - 1) * 100
            "${if (pct >= 0) "Up" else "Down"} ${"%.1f".format(kotlin.math.abs(pct))}% from ${Format.rate(base)}"
        } else {
            "${if (alert.above) "Rose to" else "Fell to"} your target of ${Format.rate(alert.target)}"
        }
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_alert)
            .setContentTitle("${alert.from}/${alert.to} ${Format.rate(current)}")
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(alert.id.toInt(), n) }
    }

    @android.annotation.SuppressLint("MissingPermission")
    fun updateAvailable(context: Context, version: String) {
        if (!canPost(context)) return
        val open = PendingIntent.getActivity(
            context, UPDATE_ID,
            Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_UPDATE, true).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(context, UPDATES)
            .setSmallIcon(R.drawable.ic_stat_alert)
            .setContentTitle("robFX $version is available")
            .setContentText("Tap to see what's new and install")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(UPDATE_ID, n) }
    }

    /** After an update installed in the background: nothing else tells the user the app changed. */
    @android.annotation.SuppressLint("MissingPermission")
    fun updated(context: Context, version: String) {
        if (!canPost(context)) return
        val open = PendingIntent.getActivity(
            context, UPDATE_ID + 2, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, UPDATES)
            .setSmallIcon(R.drawable.ic_stat_alert)
            .setContentTitle("robFX updated to $version")
            .setContentText("Installed in the background. What's new is on the About tab.")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(UPDATE_ID, n) }
    }

    /** The system's own install dialog, reached from a notification when we aren't on screen to show it. */
    @android.annotation.SuppressLint("MissingPermission")
    fun confirmInstall(context: Context, confirm: Intent, version: String?) {
        if (!canPost(context)) return
        val go = PendingIntent.getActivity(context, UPDATE_ID + 1, confirm, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(context, UPDATES)
            .setSmallIcon(R.drawable.ic_stat_alert)
            .setContentTitle("robFX ${version ?: "update"} is ready")
            .setContentText("Tap to install")
            .setContentIntent(go)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(UPDATE_ID, n) }
    }
}
