package com.expensetracker.app.planner.notify

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.expensetracker.app.MainActivity
import com.expensetracker.app.R
import com.expensetracker.app.planner.data.DigestSettings
import com.expensetracker.app.planner.logic.DailyDigest
import java.time.ZoneId

enum class DigestKind(val requestCode: Int, val title: String) {
    MORNING(910_001, "תקציר הבוקר"),
    EVENING(910_002, "סקירת הערב"),
}

/**
 * Daily notifications for the morning brief and the evening review, at the times the user chose. They are
 * inexact (Android may deliver them a few minutes late), so no extra permission is needed for them.
 * The text is built on the phone from tasks only; the calendar is not read in the background.
 */
object DigestNotifier {
    const val CHANNEL_ID = "digests"

    fun schedule(context: Context, settings: DigestSettings) {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        set(context, DigestKind.MORNING, settings.morningOn, DailyDigest.nextAt(settings.morningMinute, now, zone))
        set(context, DigestKind.EVENING, settings.eveningOn, DailyDigest.nextAt(settings.eveningMinute, now, zone))
    }

    private fun set(context: Context, kind: DigestKind, on: Boolean, at: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val intent = alarmIntent(context, kind)
        if (on) alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent) else alarmManager.cancel(intent)
    }

    private fun alarmIntent(context: Context, kind: DigestKind): PendingIntent = PendingIntent.getBroadcast(
        context, kind.requestCode,
        Intent(context, DigestReceiver::class.java).setAction(DigestReceiver.ACTION).putExtra(DigestReceiver.EXTRA_KIND, kind.name),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun show(context: Context, kind: DigestKind, text: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "תקציר יומי", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "תקציר הבוקר וסקירת הערב של העוזר האישי"
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
                }
            )
        }
        val open = PendingIntent.getActivity(
            context, kind.requestCode,
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_TASKS, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val publicVersion = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle(kind.title)
            .setContentText("פתח את האפליקציה כדי לראות")
            .build()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle(kind.title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(kind.requestCode, notification)
    }
}

/** The time of a daily brief has come: shows it and sets tomorrow's. */
class DigestReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val kind = intent.getStringExtra(EXTRA_KIND)?.let { runCatching { DigestKind.valueOf(it) }.getOrNull() } ?: return
        work(context) { app ->
            val settings = app.planner.digestSettings.settings.value
            val on = if (kind == DigestKind.MORNING) settings.morningOn else settings.eveningOn
            if (on) {
                val text = app.planner.repository.digestText(kind == DigestKind.MORNING)
                DigestNotifier.show(context, kind, text)
            }
            DigestNotifier.schedule(context, settings)
        }
    }

    companion object {
        const val ACTION = "com.expensetracker.app.action.DIGEST"
        const val EXTRA_KIND = "kind"
    }
}
