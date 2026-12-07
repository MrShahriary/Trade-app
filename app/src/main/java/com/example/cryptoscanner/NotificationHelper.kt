package com.example.cryptoscanner

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

object NotificationHelper {
    private const val CHANNEL_ID = "trade_app_alarms"
    private const val NEWS_CHANNEL_PREFIX = "news_alert_"

    fun showNotification(context: Context, symbol: String, timeframe: String, alarmName: String) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("OPEN_SYMBOL", symbol)
            putExtra("OPEN_TIMEFRAME", timeframe)
        }
        val pending = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Alarm: $symbol ($timeframe)")
            .setContentText("Condition met: $alarmName")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pending)
            .setAutoCancel(true)
        createChannel(context, CHANNEL_ID, "Trade Alarms", null)
        NotificationManagerCompat.from(context).notify(System.currentTimeMillis().toInt(), builder.build())
    }

    fun showNewsNotification(context: Context, currency: String, timestamp: Long) {
        val prefs = context.getSharedPreferences("news_alert_settings", Context.MODE_PRIVATE)
        val sound = prefs.getString("sound_uri", "") ?: ""
        // Alarm audio is played by the receiver, so the notification itself remains silent and won't double-ring.
        val channelId = NEWS_CHANNEL_PREFIX + sound.hashCode().toUInt().toString(16)
        createChannel(context, channelId, "News alerts", null)
        val time = EconomicNewsFetcher.iranTime(timestamp)
        val pending = PendingIntent.getActivity(context, currency.hashCode(), Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("News alert")
            .setContentText("$currency $time (Iran time)")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify((currency + timestamp).hashCode(), notification)
    }

    private fun createChannel(context: Context, id: String, name: String, sound: Uri?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(id) == null) {
                val channel = NotificationChannel(id, name, NotificationManager.IMPORTANCE_HIGH)
                channel.setSound(sound, if (sound == null) null else AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build())
                manager.createNotificationChannel(channel)
            }
        }
    }
}
