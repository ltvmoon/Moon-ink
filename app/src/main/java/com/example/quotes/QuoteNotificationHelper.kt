package com.example.quotes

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
import com.example.MainActivity
import com.example.R
import com.example.eink.EInkSettings
import com.example.eink.EInkSettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object QuoteNotificationHelper {
    const val CHANNEL_ID = "moon_ink_quote_reminders"
    private const val CHANNEL_NAME = "Nhắc nhở đọc sách"
    private const val CHANNEL_DESC = "Gửi câu trích dẫn sách giúp nhắc bạn duy trì thói quen đọc."
    const val NOTIFICATION_ID = 4107

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = CHANNEL_DESC
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showQuoteNotification(context: Context, quote: QuoteItem): Boolean {
        createNotificationChannel(context)
        if (!hasNotificationPermission(context)) return false
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val formattedQuote = "“${quote.quote}”\n— ${quote.author}"
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_moon_ink)
            .setContentTitle("Moon-Ink • Nhắc đọc sách")
            .setContentText("“${quote.quote}”")
            .setSubText(quote.author)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle("Moon-Ink • Nhắc đọc sách")
                    .bigText(formattedQuote)
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        }.getOrElse { false }
    }
}

object QuoteReminderScheduler {
    private const val REQUEST_CODE_ALARM = 4108

    fun schedule(
        context: Context,
        settings: EInkSettings,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildAlarmPendingIntent(context)
        alarmManager.cancel(pendingIntent)

        if (!settings.quoteNotificationsEnabled) return

        val triggerAtMs = when (QuoteNotifyMode.fromId(settings.quoteNotifyMode)) {
            QuoteNotifyMode.FIXED_TIME -> QuoteSchedulerMath.nextFixedTimeTriggerMs(
                nowMs = nowMs,
                hour = settings.quoteNotifyHour,
                minute = settings.quoteNotifyMinute
            )
            QuoteNotifyMode.ON_QUOTE_CHANGE -> QuoteSchedulerMath.nextIntervalTriggerMs(
                lastRotatedMs = settings.quoteLastRotatedMs,
                nowMs = nowMs,
                intervalHours = settings.quoteIntervalHours
            )
        }

        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMs,
            pendingIntent
        )
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.cancel(buildAlarmPendingIntent(context))
    }

    private fun buildAlarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, QuoteReminderReceiver::class.java).apply {
            action = QuoteReminderReceiver.ACTION_TRIGGER_QUOTE_REMINDER
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class QuoteReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settingsStore = EInkSettingsStore(appContext)
                val repo = QuoteRepository(appContext)
                val nowMs = System.currentTimeMillis()
                val settings = settingsStore.settingsFlow.first()

                if (!settings.quoteNotificationsEnabled) {
                    QuoteReminderScheduler.cancel(appContext)
                    return@launch
                }

                val quote = when (QuoteNotifyMode.fromId(settings.quoteNotifyMode)) {
                    QuoteNotifyMode.ON_QUOTE_CHANGE -> {
                        repo.forceRotateQuote(settings, settingsStore, nowMs)
                    }
                    QuoteNotifyMode.FIXED_TIME -> {
                        repo.resolveActiveQuote(settings, settingsStore, nowMs)
                    }
                }

                QuoteNotificationHelper.showQuoteNotification(appContext, quote)

                val updatedSettings = settingsStore.settingsFlow.first()
                QuoteReminderScheduler.schedule(appContext, updatedSettings, nowMs + 1_000L)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_TRIGGER_QUOTE_REMINDER = "com.example.quotes.TRIGGER_REMINDER"
    }
}

class QuoteBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = EInkSettingsStore(appContext).settingsFlow.first()
                QuoteReminderScheduler.schedule(appContext, settings)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
