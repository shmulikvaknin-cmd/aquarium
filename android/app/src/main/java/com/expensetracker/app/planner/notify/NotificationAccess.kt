package com.expensetracker.app.planner.notify

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.net.toUri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.content.edit

/** Turning reminder notifications and exact alarms on, the way Android allows on each version. */
object NotificationAccess {

    private const val PREFS = "planner_settings"
    private const val KEY_ASKED = "notification_permission_asks"

    /**
     * True when the system permission dialog should be shown (Android 13+, not granted, asked fewer than twice).
     * After two refusals Android stops showing the dialog, so the app's notification settings are opened instead.
     */
    fun shouldRequestPermission(activity: Activity): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return false
        return prefs(activity).getInt(KEY_ASKED, 0) < 2
    }

    fun noteRequested(context: Context) {
        val p = prefs(context)
        p.edit { putInt(KEY_ASKED, p.getInt(KEY_ASKED, 0) + 1) }
    }

    /** The app's notification settings, where the user can turn them on. */
    fun openNotificationSettings(context: Context) {
        open(
            context,
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
        )
    }

    /** Android 12+: the "Alarms & reminders" setting for this app. */
    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        open(context, Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, ("package:" + context.packageName).toUri()))
    }

    private fun open(context: Context, intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, ("package:" + context.packageName).toUri()))
        }
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
