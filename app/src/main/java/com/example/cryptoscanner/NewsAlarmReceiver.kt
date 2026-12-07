package com.example.cryptoscanner

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationManagerCompat
import java.util.concurrent.TimeUnit

object NewsAlarmScheduler {
    private const val PREFS = "news_alert_settings"
    private const val SCHEDULED_IDS = "scheduled_ids"
    private const val ACTION_PREFIX = "com.example.cryptoscanner.NEWS_ALARM."

    fun schedule(context: Context, events: List<EconomicNewsFetcher.HighImpactEvent>, currencies: Set<String>) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val alarmOn = prefs.getBoolean("alarm_enabled", true)
        val notificationOn = prefs.getBoolean("notification_enabled", true)
        val minutesBefore = prefs.getString("minutes_before", "10")?.toIntOrNull()?.coerceIn(1, 180) ?: 10
        val sound = prefs.getString("sound_uri", "") ?: ""
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        prefs.getStringSet(SCHEDULED_IDS, emptySet()).orEmpty().forEach { oldId ->
            val oldIntent = Intent(context, NewsAlarmReceiver::class.java).setAction(ACTION_PREFIX + oldId)
            PendingIntent.getBroadcast(context, oldId.hashCode(), oldIntent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let(manager::cancel)
        }
        val scheduledIds = linkedSetOf<String>()
        if (!alarmOn && !notificationOn) {
            prefs.edit().putStringSet(SCHEDULED_IDS, emptySet()).apply()
            return
        }
        val now = System.currentTimeMillis()
        events.asSequence().filter { it.currency in currencies }.distinctBy { it.id }.forEach { event ->
            val triggerAt = event.timestamp - TimeUnit.MINUTES.toMillis(minutesBefore.toLong())
            if (triggerAt <= now) return@forEach
            val id = event.id
            val intent = Intent(context, NewsAlarmReceiver::class.java).apply {
                action = ACTION_PREFIX + id
                putExtra("currency", event.currency)
                putExtra("event_time", event.timestamp)
                putExtra("alarm_enabled", alarmOn)
                putExtra("notification_enabled", notificationOn)
                putExtra("sound_uri", sound)
            }
            val pending = PendingIntent.getBroadcast(context, id.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            else manager.set(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            scheduledIds += id
        }
        prefs.edit().putStringSet(SCHEDULED_IDS, scheduledIds).apply()
    }
}

class NewsAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val currency = intent.getStringExtra("currency") ?: return
        val timestamp = intent.getLongExtra("event_time", 0L)
        val notify = intent.getBooleanExtra("notification_enabled", true)
        val alarm = intent.getBooleanExtra("alarm_enabled", true)
        val sound = intent.getStringExtra("sound_uri").orEmpty()
        if (notify) NotificationHelper.showNewsNotification(context, currency, timestamp)
        if (alarm) playAlarm(context, sound)
    }

    private fun playAlarm(context: Context, sound: String) {
        val uri = sound.takeIf { it.isNotBlank() }?.let(Uri::parse) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val ringtone = runCatching { RingtoneManager.getRingtone(context, uri) }.getOrNull() ?: return
        runCatching { ringtone.play() }
        Handler(Looper.getMainLooper()).postDelayed({ runCatching { if (ringtone.isPlaying) ringtone.stop() } }, 15_000L)
    }
}
