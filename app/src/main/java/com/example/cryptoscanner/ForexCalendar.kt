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

object ForexCalendarRepository {
    private val httpClient = OkHttpClient()

    suspend fun fetchThisWeek(): List<ForexNewsEvent> = withContext(Dispatchers.IO) {
        try {
            val response = httpClient.newCall(
                Request.Builder().url(CALENDAR_FEED_URL).header("User-Agent", "TradeAssistant/1.0").build()
            ).execute()
            val xml = response.use { it.body?.string() } ?: return@withContext emptyList()
            parse(xml)
        } catch (_: Exception) {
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
                XmlPullParser.START_TAG -> if (parser.name.equals("event", true)) fields = mutableMapOf()
                XmlPullParser.END_TAG -> if (parser.name.equals("event", true)) {
                    fields?.let { values ->
                        val currency = (values["country"] ?: values["currency"] ?: "").trim().uppercase(Locale.ROOT)
                        val impact = (values["impact"] ?: values["importance"] ?: "").trim()
                        val title = values["title"].orEmpty()
                        val time = parseEventTime(values["date"].orEmpty(), values["time"].orEmpty())
                        if (currency.matches(Regex("[A-Z]{3}")) && impact.contains("high", true) && time != null) {
                            val id = "${currency}_${time.toEpochMilli()}_${title.hashCode()}"
                            result += ForexNewsEvent(id, currency, impact, time.toEpochMilli())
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
        val time = timeText.trim()
        if (date.isBlank() || time.isBlank() || time.contains("all day", true) || time.contains("tentative", true)) return null
        runCatching { return Instant.parse(date) }
        runCatching { return java.time.OffsetDateTime.parse(date).toInstant() }
        val dateFormats = listOf(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("yyyy.MM.dd", Locale.US),
            DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US),
            DateTimeFormatter.ofPattern("EEE MMM d, yyyy", Locale.US)
        )
        val localDate = dateFormats.firstNotNullOfOrNull { formatter -> runCatching { LocalDate.parse(date, formatter) }.getOrNull() } ?: return null
        val timeFormats = listOf(
            DateTimeFormatter.ofPattern("H:mm", Locale.US),
            DateTimeFormatter.ofPattern("HH:mm", Locale.US),
            DateTimeFormatter.ofPattern("h:mm a", Locale.US),
            DateTimeFormatter.ofPattern("h:mm a", Locale.UK)
        )
        val localTime = timeFormats.firstNotNullOfOrNull { formatter -> runCatching { LocalTime.parse(time.uppercase(Locale.US), formatter) }.getOrNull() } ?: return null
        return LocalDateTime.of(localDate, localTime).toInstant(ZoneOffset.UTC)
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
fun CombinedSettingsScreen(onBack: () -> Unit) {
    var showIndicatorSettings by remember { mutableStateOf(false) }
    if (showIndicatorSettings) {
        SettingsScreen(onBack = { showIndicatorSettings = false })
        return
    }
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
        TextButton(onClick = { showIndicatorSettings = true }) { Text("Indicator settings") }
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
        Row(Modifier.padding(horizontal = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            visible.forEach { Text(it.displayText(), maxLines = 1, softWrap = false) }
        }
    }
}

@Composable
fun CachedSymbolChartScreen(viewModel: TradeViewModel, symbol: String, filterType: String, onBack: () -> Unit) {
    val grouped by viewModel.groupedSymbols.collectAsState()
    val chartCache by viewModel.chartCache.collectAsState()
    val rows = grouped[symbol].orEmpty()
    val timeframes = remember(rows, filterType) {
        when (filterType) {
            "Df" -> rows.map { it.timeframe }
            "Ch" -> rows.filter { it.isChosen }.map { it.timeframe }
            else -> rows.map { it.timeframe }.filter { it.equals(filterType, true) }.ifEmpty { listOf(filterType) }
        }.distinct()
    }
    var isLoading by remember(symbol, filterType) { mutableStateOf(true) }
    androidx.compose.runtime.LaunchedEffect(symbol, timeframes) {
        isLoading = true
        timeframes.forEach { viewModel.loadChart(symbol, it) }
        isLoading = false
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(50.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
            Text("$symbol Charts")
        }
        Divider()
        if (isLoading) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { androidx.compose.material3.CircularProgressIndicator() }
        else if (timeframes.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No timeframes available.") }
        else LazyColumn(Modifier.fillMaxSize().padding(8.dp)) {
            items(timeframes.size) { index ->
                val timeframe = timeframes[index]
                val candles = chartCache["$symbol|${timeframe.lowercase(Locale.ROOT)}"].orEmpty()
                Text(timeframe, modifier = Modifier.padding(vertical = 8.dp))
                if (candles.isEmpty()) Text("No chart data available")
                else androidx.compose.ui.viewinterop.AndroidView(
                    factory = { ctx -> com.github.mikephil.charting.charts.CandleStickChart(ctx).apply {
                        description.isEnabled = false
                        setDrawGridBackground(false)
                        xAxis.position = com.github.mikephil.charting.components.XAxis.XAxisPosition.BOTTOM
                        axisRight.isEnabled = false
                    } },
                    update = { chart ->
                        val entries = candles.mapIndexed { i, candle ->
                            com.github.mikephil.charting.data.CandleEntry(i.toFloat(), candle.high.toFloat(), candle.low.toFloat(), candle.open.toFloat(), candle.close.toFloat())
                        }
                        val set = com.github.mikephil.charting.data.CandleDataSet(entries, "$symbol $timeframe").apply {
                            color = android.graphics.Color.DKGRAY
                            shadowColor = android.graphics.Color.GRAY
                            increasingColor = android.graphics.Color.GREEN
                            decreasingColor = android.graphics.Color.RED
                            neutralColor = android.graphics.Color.BLUE
                            setDrawValues(false)
                        }
                        chart.data = com.github.mikephil.charting.data.CandleData(set)
                        chart.invalidate()
                    },
                    modifier = Modifier.fillMaxWidth().height(250.dp)
                )
            }
        }
    }
}
