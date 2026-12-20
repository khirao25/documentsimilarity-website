package com.example.notifications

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
import com.example.MainActivity
import com.example.R
import java.util.Calendar
import java.util.concurrent.TimeUnit

data class NotificationPreferences(
    val dailyEnabled: Boolean = true,
    val includeToolUpdates: Boolean = true,
    val includeCreditStatus: Boolean = true,
    val includeAcademicTips: Boolean = true,
    val includePromotions: Boolean = true,
    val preferredHour: Int = 9
)

object DailyNotificationManager {

    const val CHANNEL_ID = "docusimilarity_daily_channel"
    private const val PREFS_NAME = "docusim_notification_prefs"
    private const val KEY_ENABLED = "daily_enabled"
    private const val KEY_TOOLS = "include_tools"
    private const val KEY_CREDITS = "include_credits"
    private const val KEY_TIPS = "include_tips"
    private const val KEY_PROMOS = "include_promos"
    private const val KEY_HOUR = "preferred_hour"
    private const val KEY_LAST_DAY = "last_notified_epoch_day"
    private const val KEY_CACHED_CREDITS = "cached_credits_summary"
    private const val KEY_CACHED_PRO = "cached_pro_summary"
    private const val ALARM_REQUEST_CODE = 4091
    private const val NOTIFICATION_ID = 4092

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Daily AI Tips & Account Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Daily reminders for Student AI Toolkit, credits, subscription status, and academic writing tips."
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun getPreferences(context: Context): NotificationPreferences {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return NotificationPreferences(
            dailyEnabled = p.getBoolean(KEY_ENABLED, true),
            includeToolUpdates = p.getBoolean(KEY_TOOLS, true),
            includeCreditStatus = p.getBoolean(KEY_CREDITS, true),
            includeAcademicTips = p.getBoolean(KEY_TIPS, true),
            includePromotions = p.getBoolean(KEY_PROMOS, true),
            preferredHour = p.getInt(KEY_HOUR, 9).coerceIn(6, 22)
        )
    }

    fun savePreferences(context: Context, prefs: NotificationPreferences) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ENABLED, prefs.dailyEnabled)
            .putBoolean(KEY_TOOLS, prefs.includeToolUpdates)
            .putBoolean(KEY_CREDITS, prefs.includeCreditStatus)
            .putBoolean(KEY_TIPS, prefs.includeAcademicTips)
            .putBoolean(KEY_PROMOS, prefs.includePromotions)
            .putInt(KEY_HOUR, prefs.preferredHour.coerceIn(6, 22))
            .apply()
        syncSchedule(context)
    }

    fun updateAccountSummaryCache(context: Context, credits: Int, isPro: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putInt(KEY_CACHED_CREDITS, credits)
            .putBoolean(KEY_CACHED_PRO, isPro)
            .apply()
    }

    fun syncSchedule(context: Context) {
        createNotificationChannel(context)
        val prefs = getPreferences(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, DailyReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!prefs.dailyEnabled ||
            (!prefs.includeToolUpdates && !prefs.includeCreditStatus && !prefs.includeAcademicTips && !prefs.includePromotions)
        ) {
            alarmManager.cancel(pendingIntent)
            return
        }

        val triggerCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, prefs.preferredHour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            triggerCal.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pendingIntent
        )
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun dispatchDailyNotificationIfDue(context: Context, forcePreview: Boolean = false): Boolean {
        createNotificationChannel(context)
        if (!hasNotificationPermission(context)) return false

        val prefs = getPreferences(context)
        if (!forcePreview && !prefs.dailyEnabled) return false

        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentDay = TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis())
        val lastDay = p.getLong(KEY_LAST_DAY, -1L)
        if (!forcePreview && lastDay == currentDay) {
            // Prevent duplicate daily notifications
            return false
        }

        val credits = p.getInt(KEY_CACHED_CREDITS, 5)
        val isPro = p.getBoolean(KEY_CACHED_PRO, false)
        val (title, body) = buildDailyMessage(prefs, currentDay, credits, isPro) ?: return false

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ds_logo_mark)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            if (!forcePreview) {
                p.edit().putLong(KEY_LAST_DAY, currentDay).apply()
            }
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun buildDailyMessage(
        prefs: NotificationPreferences,
        daySeed: Long,
        credits: Int,
        isPro: Boolean
    ): Pair<String, String>? {
        val candidates = mutableListOf<Pair<String, String>>()
        if (prefs.includeToolUpdates) {
            candidates.add(
                "DocuSimilarity AI Toolkit Ready" to
                    "Try the Academic Document Proofreader & 200–300 page DOCX/PDF formatting templates tailored to your university region."
            )
            candidates.add(
                "New Feature: Highlighted Audit Reports" to
                    "Scan PDF & DOCX drafts with Red/Yellow/Green similarity highlighting and branded DocuSimilarity AI exports."
            )
        }
        if (prefs.includeCreditStatus) {
            val planText = if (isPro) "DocuSimilarity Pro (Ad-Free)" else "Free Tier ($credits Credits remaining)"
            candidates.add(
                "Your Account & Credit Status" to
                    "Current Plan: $planText. Open Pro & Credits anytime to view purchase history or earn bonus credits."
            )
        }
        if (prefs.includeAcademicTips) {
            val tips = listOf(
                "Academic Tip: Paraphrasing requires restructuring the argument and adding a regional citation (APA, IEEE, Harvard, or UGC).",
                "Formatting Tip: Always verify Table of Contents numbering and subject index consistency before thesis submission.",
                "Originality Tip: Aim for Green (<35%) line similarity and review all Yellow/Red flagged passages before grading."
            )
            candidates.add("Daily Academic & Writing Tip" to tips[(daySeed % tips.size).toInt().coerceAtLeast(0)])
        }
        if (prefs.includePromotions && !isPro) {
            candidates.add(
                "Unlock DocuSimilarity Pro" to
                    "Upgrade to Annual Pro for 40% savings, ad-free workspace, and priority 200–300 page thesis generation."
            )
        }
        if (candidates.isEmpty()) return null
        return candidates[(daySeed % candidates.size).toInt().coerceAtLeast(0)]
    }
}

class DailyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        DailyNotificationManager.dispatchDailyNotificationIfDue(context, forcePreview = false)
    }
}
