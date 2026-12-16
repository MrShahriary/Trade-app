package com.example.cryptoscanner

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val CALENDAR_FEED_URL = "https://cdn-nfs.faireconomy.media/ff_calendar_thisweek.xml"
private const val NEWS_PREFS = "trade_app_news_settings"
private const val PREF_NEWS_NOTIFICATIONS = "news_notifications_enabled"
private const val PREF_NEWS_ALARM = "news_alarm_enabled"
private const val PREF_NEWS_LEAD_MINUTES = "news_lead_minutes"
private const val PREF_NEWS_SOUND_URI = "news_alarm_sound_uri"
private const val PREF_NEWS_SEEN_PREFIX = "news_seen_"
private const val WORK_NAME = "forex_calendar_refresh"
private const val ACTION_NEWS_ALARM = "com.example.cryptoscanner.FOREX_NEWS_ALARM"
private const val EXTRA_EVENT_ID = "event_id"
private const val EXTRA_CURRENCY = "currency"
private const val EXTRA_TIME = "event_time"
private val IRAN_ZONE: ZoneId = ZoneId.of("Asia/Tehran")

data class ForexNewsEvent(
    val id: String,
    val currency: String,
    val impact: String,
    val eventTimeMillis: Long
) {
    fun iranTime(): String = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
        .withZone(IRAN_ZONE).format(Instant.ofEpochMilli(eventTimeMillis))

    fun iranDate(): LocalDate = Instant.ofEpochMilli(eventTimeMillis).atZone(IRAN_ZONE).toLocalDate()
    fun displayText(): String = "$currency ${iranTime()}"
}

object NewsStats {
    var total = 0
    var high = 0
    var error: String? = null
}

object ForexCalendarRepository {
    private val httpClient = OkHttpClient()

    suspend fun fetchThisWeek(): List<ForexNewsEvent> = withContext(Dispatchers.IO) {
        NewsStats.error = null
        NewsStats.total = 0
        NewsStats.high = 0
        try {
            val response = httpClient.newCall(
                Request.Builder().url(CALENDAR_FEED_URL).header("User-Agent", "TradeAssistant/1.0").build()
            ).execute()
            val xml = response.use { it.body?.string() } ?: return@withContext emptyList()
            parse(xml)
        } catch (e: Exception) {
            NewsStats.error = e.javaClass.simpleName
            emptyList()
        }
    }

    private fun parse(xml: String): List<ForexNewsEvent> {
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)), "UTF-8")
        val result = mutableListOf<ForexNewsEvent>()
        var fields: MutableMap<String, String>? = null
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> if (parser.name.equals("event", true)) {
                    fields = mutableMapOf()
                    NewsStats.total++
                }
                XmlPullParser.END_TAG -> if (parser.name.equals("event", true)) {
                    fields?.let { values ->
                        val currency = (values["country"] ?: values["currency"] ?: "").trim().uppercase(Locale.ROOT)
                        val impact = (values["impact"] ?: values["importance"] ?: "").trim()
                        val title = values["title"].orEmpty()
                        val time = parseEventTime(values["date"].orEmpty(), values["time"].orEmpty())
                        if (currency.matches(Regex("[A-Z]{3}")) && impact.contains("high", true) && time != null) {
                            val id = "${currency}_${time.toEpochMilli()}_${title.hashCode()}"
                            result += ForexNewsEvent(id, currency, impact, time.toEpochMilli())
                            NewsStats.high++
                        }
                    }
                    fields = null
                }
            }
            if (eventType == XmlPullParser.START_TAG && fields != null && !parser.name.equals("event", true)) {
                val name = parser.name.lowercase(Locale.ROOT)
                val value = try { parser.nextText() } catch (_: Exception) { "" }
                fields?.set(name, value)
            }
            eventType = parser.next()
        }
        return result.distinctBy { it.id }
    }

    private fun parseEventTime(dateText: String, timeText: String): Instant? {
        val date = dateText.trim()
        val time = timeText.trim().uppercase(Locale.US)
        if (date.isBlank() || time.isBlank() || time.contains("ALL DAY") || time.contains("TENTATIVE") || time.contains("TBD")) return null
        runCatching { return Instant.parse(date) }
        runCatching { return java.time.OffsetDateTime.parse(date).toInstant() }
        val localDate = listOf("MM-dd-yyyy", "yyyy-MM-dd", "yyyy.MM.dd", "MMM d, yyyy", "EEE MMM d, yyyy")
            .firstNotNullOfOrNull { pattern ->
                runCatching { LocalDate.parse(date, DateTimeFormatter.ofPattern(pattern, Locale.US)) }.getOrNull()
            } ?: return null
        val localTime = listOf("h:mma", "h:mm a", "HH:mm", "H:mm")
            .firstNotNullOfOrNull { pattern ->
                runCatching { LocalTime.parse(time, DateTimeFormatter.ofPattern(pattern, Locale.US)) }.getOrNull()
            } ?: return null
        // ساعت‌های فید بر اساس وقت نیویورک است
        return LocalDateTime.of(localDate, localTime).atZone(ZoneId.of("America/New_York")).toInstant()
    }
}

object ForexNewsPreferences {
    fun preferences(context: Context) = context.getSharedPreferences(NEWS_PREFS, Context.MODE_PRIVATE)
    fun leadMinutes(context: Context): Int = preferences(context).getString(PREF_NEWS_LEAD_MINUTES, "10")?.toIntOrNull()?.coerceIn(1, 180) ?: 10
}

object ForexNewsAlarmScheduler {
    fun schedule(context: Context, events: List<ForexNewsEvent>, symbols: Set<String>) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val leadMillis = ForexNewsPreferences.leadMinutes(context) * 60_000L
        val activeEvents = events.filter { event -> symbols.any { it.uppercase(Locale.ROOT).contains(event.currency) } }
        activeEvents.forEach { event ->
            val triggerAt = event.eventTimeMillis - leadMillis
            if (triggerAt <= System.currentTimeMillis()) return@forEach
            val intent = Intent(context, ForexNewsAlarmReceiver::class.java).apply {
                action = ACTION_NEWS_ALARM
                putExtra(EXTRA_EVENT_ID, event.id)
                putExtra(EXTRA_CURRENCY, event.currency)
                putExtra(EXTRA_TIME, event.eventTimeMillis)
            }
            val pending = PendingIntent.getBroadcast(
                context, event.id.hashCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
    }
}

class ForexNewsAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = ForexNewsPreferences.preferences(context)
        val notificationsEnabled = prefs.getBoolean(PREF_NEWS_NOTIFICATIONS, true)
        val alarmEnabled = prefs.getBoolean(PREF_NEWS_ALARM, true)
        // اگر نوتیفیکیشن خاموش باشد چیزی نمایش داده نمی‌شود؛ صدای آلارم هم به همان نوتیفیکیشن وابسته است
        if (!notificationsEnabled) return
        val eventId = intent.getStringExtra(EXTRA_EVENT_ID).orEmpty()
        val currency = intent.getStringExtra(EXTRA_CURRENCY).orEmpty()
        val eventTime = intent.getLongExtra(EXTRA_TIME, 0L)
        if (eventId.isBlank() || currency.isBlank() || eventTime <= 0L) return
        if (prefs.getBoolean(PREF_NEWS_SEEN_PREFIX + eventId, false)) return
        prefs.edit().putBoolean(PREF_NEWS_SEEN_PREFIX + eventId, true).apply()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val selectedSound = prefs.getString(PREF_NEWS_SOUND_URI, null)
        val soundUri = if (alarmEnabled) selectedSound?.let(Uri::parse)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) else null
        val channelId = "forex_news_${if (alarmEnabled) (soundUri?.toString()?.hashCode() ?: 0) else "silent"}"
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.getNotificationChannel(channelId) == null) {
            val channel = NotificationChannel(channelId, "Forex high-impact news", if (alarmEnabled) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT)
            channel.setSound(soundUri, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            manager.createNotificationChannel(channel)
        }
        val iranTime = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT).withZone(IRAN_ZONE).format(Instant.ofEpochMilli(eventTime))
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Forex news: $currency")
            .setContentText("High-impact event at $iranTime Iran time")
            .setPriority(if (alarmEnabled) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(eventId.hashCode(), notification) }
    }
}

class ForexCalendarRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val events = ForexCalendarRepository.fetchThisWeek()
        val database = AppDatabase.getDatabase(applicationContext)
        val symbols = database.chartRowDao().getAll().first().map { it.symbol }.toSet()
        ForexNewsAlarmScheduler.schedule(applicationContext, events, symbols)
        return if (events.isEmpty()) Result.retry() else Result.success()
    }
}

object ForexCalendarBackgroundSync {
    fun ensureScheduled(context: Context) {
        val request = PeriodicWorkRequestBuilder<ForexCalendarRefreshWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}

@Composable
fun CombinedSettingsScreen(onBack: () -> Unit, onIndicatorSettings: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { ForexNewsPreferences.preferences(context) }
    var notificationsEnabled by remember { mutableStateOf(prefs.getBoolean(PREF_NEWS_NOTIFICATIONS, true)) }
    var alarmEnabled by remember { mutableStateOf(prefs.getBoolean(PREF_NEWS_ALARM, true)) }
    var leadMinutes by remember { mutableStateOf(prefs.getString(PREF_NEWS_LEAD_MINUTES, "10") ?: "10") }
    var selectedSound by remember { mutableStateOf(prefs.getString(PREF_NEWS_SOUND_URI, null)) }
    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        selectedSound = uri?.toString()
        prefs.edit().putString(PREF_NEWS_SOUND_URI, selectedSound).apply()
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
            Text("Settings")
        }
        Text("Forex red-news alerts")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = notificationsEnabled, onCheckedChange = {
                notificationsEnabled = it
                prefs.edit().putBoolean(PREF_NEWS_NOTIFICATIONS, it).apply()
            })
            Text("Enable news notifications")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = alarmEnabled, onCheckedChange = {
                alarmEnabled = it
                prefs.edit().putBoolean(PREF_NEWS_ALARM, it).apply()
            })
            Text("Enable alarm sound")
        }
        OutlinedTextField(
            value = leadMinutes,
            onValueChange = { value ->
                val digits = value.filter(Char::isDigit).take(3)
                leadMinutes = digits
                val valid = digits.toIntOrNull()?.coerceIn(1, 180) ?: 10
                prefs.edit().putString(PREF_NEWS_LEAD_MINUTES, valid.toString()).apply()
            },
            label = { Text("Reminder minutes before event (1–180)") },
            singleLine = true
        )
        Button(onClick = {
            val picker = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Choose forex-news alarm sound")
                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                selectedSound?.let { putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it)) }
            }
            ringtonePicker.launch(picker)
        }) { Text("Choose alarm sound") }
        TextButton(onClick = onIndicatorSettings) { Text("Indicator settings") }
    }
}

// خلاصه خبرهای قرمز امروز. خبرها ۵ دقیقه بعد از زمانشان حذف می‌شوند (هر ۱۵ ثانیه بررسی می‌شود)
@Composable
fun ForexNewsGridCell(events: List<ForexNewsEvent>, width: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp) {
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }
    val today = LocalDate.now(IRAN_ZONE)
    val visible = events.filter { event ->
        event.iranDate() == today && nowMillis < event.eventTimeMillis + 5 * 60_000L
    }
    Box(
        Modifier.width(width).height(height).background(androidx.compose.ui.graphics.Color.Yellow)
            .border(1.dp, androidx.compose.ui.graphics.Color.Black).horizontalScroll(rememberScrollState()),
        contentAlignment = Alignment.CenterStart
    ) {
        // تمام موارد خبر در یک ردیف افقی و داخل همین سلول قرار می‌گیرند؛
        // در صورت بیشتر بودن متن از عرض سلول، کاربر می‌تواند افقی پیمایش کند.
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            visible.distinctBy { "${it.currency}_${it.iranTime()}" }
                .sortedBy { it.eventTimeMillis }
                .forEach { event ->
                    Text(
                        text = event.displayText(),
                        color = androidx.compose.ui.graphics.Color.Red,
                        maxLines = 1,
                        softWrap = false
                    )
                }
        }
    }
}
