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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val CALENDAR_FEED_URL = "https://nfs.faireconomy.media/ff_calendar_thisweek.json"
private const val NEWS_PREFS = "trade_app_news_settings"
private const val PREF_NEWS_NOTIFICATIONS = "news_notifications_enabled"
private const val PREF_NEWS_ALARM = "news_alarm_enabled"
private const val PREF_NEWS_LEAD_MINUTES = "news_lead_minutes"
private const val PREF_NEWS_SOUND_URI = "news_alarm_sound_uri"
private const val PREF_NEWS_SEEN_PREFIX = "news_seen_"
private const val PREF_PWR_HOUR = "pwr_hour"
private const val PREF_PWR_MINUTE = "pwr_minute"
private const val WORK_NAME = "forex_calendar_refresh"
private const val ACTION_NEWS_ALARM = "com.example.cryptoscanner.FOREX_NEWS_ALARM"
private const val EXTRA_KEY = "alarm_key"
private const val EXTRA_KIND = "alarm_kind"
private const val EXTRA_CURRENCY = "currency"
private const val EXTRA_TIME = "event_time"
private const val KIND_LEAD = "lead"
private const val KIND_TWO = "two"
private const val TWO_MIN_MILLIS = 2 * 60_000L
private val IRAN_ZONE: ZoneId = ZoneId.of("Asia/Tehran")
private const val FEED_CACHE_PREFS = "trade_app_news_feed"
private const val FEED_CACHE_JSON = "feed_json"
private const val FEED_CACHE_DAY = "feed_day"
private const val FEED_LAST_ATTEMPT = "feed_last_attempt"
private const val PWR_CURRENCY = "PWR"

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
    var preview: String = ""
}

// رویداد ثابت PWR برای ۸ روز آینده با ساعت و دقیقهٔ داده‌شده
fun pwrEventsFor(hour: Int, minute: Int, days: Int = 8): List<ForexNewsEvent> {
    val today = LocalDate.now(IRAN_ZONE)
    return (0 until days).map { offset ->
        val date = today.plusDays(offset.toLong())
        val millis = date.atTime(hour, minute).atZone(IRAN_ZONE).toInstant().toEpochMilli()
        ForexNewsEvent("PWR_${date}_${hour}_${minute}", PWR_CURRENCY, "High", millis)
    }
}

// رویدادهای PWR با تنظیم فعلی
fun pwrEvents(context: Context): List<ForexNewsEvent> =
    pwrEventsFor(ForexNewsPreferences.pwrHour(context), ForexNewsPreferences.pwrMinute(context))

object ForexCalendarRepository {
    private val httpClient = OkHttpClient()

    @Volatile
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    // فقط رویدادهای فید؛ رویداد PWR جداگانه ساخته می‌شود
    suspend fun fetchThisWeek(): List<ForexNewsEvent> = fetchFeed()

    // فید هر روز فقط یک بار دریافت می‌شود و روی گوشی ذخیره می‌ماند
    private suspend fun fetchFeed(): List<ForexNewsEvent> = withContext(Dispatchers.IO) {
        NewsStats.error = null
        NewsStats.total = 0
        NewsStats.high = 0
        val ctx = appContext
        if (ctx == null) {
            NewsStats.error = "NoContext"
            return@withContext emptyList()
        }
        val prefs = ctx.getSharedPreferences(FEED_CACHE_PREFS, Context.MODE_PRIVATE)
        val cachedJson = prefs.getString(FEED_CACHE_JSON, null)
        val today = LocalDate.now(IRAN_ZONE).toString()

        // اگر امروز قبلاً دریافت شده، هیچ درخواستی فرستاده نمی‌شود
        if (cachedJson != null && prefs.getString(FEED_CACHE_DAY, null) == today) {
            NewsStats.preview = "cache"
            return@withContext parse(cachedJson)
        }

        // اگر در همین ساعت تلاش ناموفق بوده، دوباره درخواست نمی‌شود
        val lastAttempt = prefs.getLong(FEED_LAST_ATTEMPT, 0L)
        if (System.currentTimeMillis() - lastAttempt < 60 * 60_000L) {
            NewsStats.preview = "waiting"
            return@withContext runCatching { parse(cachedJson ?: "[]") }.getOrDefault(emptyList())
        }

        prefs.edit().putLong(FEED_LAST_ATTEMPT, System.currentTimeMillis()).apply()
        try {
            val response = httpClient.newCall(
                Request.Builder().url(CALENDAR_FEED_URL).header("User-Agent", "TradeAssistant/1.0").build()
            ).execute()
            val body = response.use { it.body?.string() }.orEmpty()
            NewsStats.preview = "HTTP ${response.code}: " + body.take(120).replace("\n", " ")
            val events = parse(body) // اگر JSON معتبر نباشد، استثنا پرتاب می‌شود و چیزی ذخیره نمی‌شود
            prefs.edit().putString(FEED_CACHE_JSON, body).putString(FEED_CACHE_DAY, today).apply()
            events
        } catch (e: Exception) {
            NewsStats.error = e.javaClass.simpleName + " | " + NewsStats.preview
            runCatching { parse(cachedJson ?: "[]") }.getOrDefault(emptyList())
        }
    }

    private fun parse(json: String): List<ForexNewsEvent> {
        val arr = JSONArray(json)
        val result = mutableListOf<ForexNewsEvent>()
        for (i in 0 until arr.length()) {
            NewsStats.total++
            val o = arr.optJSONObject(i) ?: continue
            val currency = o.optString("country", "").trim().uppercase(Locale.ROOT)
            val impact = o.optString("impact", "").trim()
            val title = o.optString("title", "")
            val time = parseEventTime(o.optString("date", ""))
            if (currency.matches(Regex("[A-Z]{3}")) && impact.equals("High", true) && time != null) {
                val id = "${currency}_${time.toEpochMilli()}_${title.hashCode()}"
                result += ForexNewsEvent(id, currency, impact, time.toEpochMilli())
                NewsStats.high++
            }
        }
        return result.distinctBy { it.id }
    }

    // نمونه: "2026-12-15T08:30:00-05:00" (وقت نیویورک همراه با افست)
    private fun parseEventTime(dateText: String): java.time.Instant? =
        runCatching { OffsetDateTime.parse(dateText.trim()).toInstant() }.getOrNull()
}

object ForexNewsPreferences {
    fun preferences(context: Context) = context.getSharedPreferences(NEWS_PREFS, Context.MODE_PRIVATE)
    fun leadMinutes(context: Context): Int = preferences(context).getString(PREF_NEWS_LEAD_MINUTES, "10")?.toIntOrNull()?.coerceIn(1, 180) ?: 10
    fun pwrHour(context: Context): Int = preferences(context).getInt(PREF_PWR_HOUR, 13).coerceIn(0, 23)
    fun pwrMinute(context: Context): Int = preferences(context).getInt(PREF_PWR_MINUTE, 0).coerceIn(0, 59)
}

private fun alarmKey(event: ForexNewsEvent, kind: String): String = "${event.id}|$kind"

private val claimLock = Any()

// هر کلید فقط یک بار اعلان می‌شود؛ true یعنی این بار مجاز به نمایش است
private fun claimAlarm(context: Context, key: String): Boolean = synchronized(claimLock) {
    val prefs = ForexNewsPreferences.preferences(context)
    val seenKey = PREF_NEWS_SEEN_PREFIX + key
    if (prefs.getBoolean(seenKey, false)) {
        false
    } else {
        prefs.edit().putBoolean(seenKey, true).commit()
        true
    }
}

object ForexNewsAlarmScheduler {
    private val lock = Any()
    private var lastEvents: List<ForexNewsEvent> = emptyList()
    private var lastSymbols: Set<String> = emptySet()

    fun schedule(context: Context, feedEvents: List<ForexNewsEvent>, symbols: Set<String>) {
        synchronized(lock) {
            lastEvents = feedEvents
            lastSymbols = symbols
            val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val leadMillis = ForexNewsPreferences.leadMinutes(context) * 60_000L
            val now = System.currentTimeMillis()
            val all = feedEvents + pwrEvents(context)
            val active = all.filter { event ->
                event.currency == PWR_CURRENCY || symbols.any { it.uppercase(Locale.ROOT).contains(event.currency) }
            }
            active.forEach { event ->
                // خبرهایی که زمانشان گذشته، اعلان نمی‌شوند
                if (event.eventTimeMillis <= now) return@forEach
                scheduleOne(context, manager, event, KIND_LEAD, event.eventTimeMillis - leadMillis, now)
                scheduleOne(context, manager, event, KIND_TWO, event.eventTimeMillis - TWO_MIN_MILLIS, now)
            }
        }
    }

    private fun scheduleOne(
        context: Context,
        manager: AlarmManager,
        event: ForexNewsEvent,
        kind: String,
        triggerAt: Long,
        now: Long
    ) {
        val intent = buildIntent(context, event, kind)
        if (triggerAt <= now) {
            // زمان این اعلان گذشته ولی خبر هنوز نیامده: همین الان؛ تکراری بودن را گیرنده کنترل می‌کند
            context.sendBroadcast(intent)
        } else {
            val pending = PendingIntent.getBroadcast(
                context, alarmKey(event, kind).hashCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
    }

    // بازسازی آلارم‌ها با تنظیمات فعلی (مثلاً بعد از تغییر زمان قبل از خبر)
    fun rescheduleLast(context: Context) {
        schedule(context, lastEvents, lastSymbols)
    }

    // تغییر ساعت PWR: آلارم‌های قدیمی لغو و با ساعت جدید دوباره ساخته می‌شوند
    fun setPwrTime(context: Context, hour: Int, minute: Int) {
        synchronized(lock) {
            cancelPwr(context, ForexNewsPreferences.pwrHour(context), ForexNewsPreferences.pwrMinute(context))
            ForexNewsPreferences.preferences(context).edit()
                .putInt(PREF_PWR_HOUR, hour)
                .putInt(PREF_PWR_MINUTE, minute)
                .commit()
            schedule(context, lastEvents, lastSymbols)
        }
    }

    private fun cancelPwr(context: Context, hour: Int, minute: Int) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        pwrEventsFor(hour, minute).forEach { event ->
            listOf(KIND_LEAD, KIND_TWO).forEach { kind ->
                val pending = PendingIntent.getBroadcast(
                    context, alarmKey(event, kind).hashCode(), buildIntent(context, event, kind),
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                )
                if (pending != null) manager.cancel(pending)
            }
        }
    }

    private fun buildIntent(context: Context, event: ForexNewsEvent, kind: String): Intent =
        Intent(context, ForexNewsAlarmReceiver::class.java).apply {
            action = ACTION_NEWS_ALARM
            putExtra(EXTRA_KEY, alarmKey(event, kind))
            putExtra(EXTRA_KIND, kind)
            putExtra(EXTRA_CURRENCY, event.currency)
            putExtra(EXTRA_TIME, event.eventTimeMillis)
        }
}

class ForexNewsAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = ForexNewsPreferences.preferences(context)
        val notificationsEnabled = prefs.getBoolean(PREF_NEWS_NOTIFICATIONS, true)
        val alarmEnabled = prefs.getBoolean(PREF_NEWS_ALARM, true)
        // اگر نوتیفیکیشن خاموش باشد چیزی نمایش داده نمی‌شود؛ صدای آلارم هم به همان نوتیفیکیشن وابسته است
        if (!notificationsEnabled) return

        val key = intent.getStringExtra(EXTRA_KEY).orEmpty()
        val kind = intent.getStringExtra(EXTRA_KIND).orEmpty()
        val currency = intent.getStringExtra(EXTRA_CURRENCY).orEmpty()
        val eventTime = intent.getLongExtra(EXTRA_TIME, 0L)
        if (key.isBlank() || currency.isBlank() || eventTime <= 0L) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        // اعلان فقط یک بار برای هر کلید
        if (!claimAlarm(context, key)) return

        val leadMinutes = ForexNewsPreferences.leadMinutes(context)
        val label = if (kind == KIND_TWO) "Red news 2 min" else "Red news $leadMinutes min"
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
            .setContentText("$label - $iranTime Iran time")
            .setPriority(if (alarmEnabled) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        // شناسهٔ ثابت: اگر دوباره نشان داده شود، جایگزین می‌شود و تکراری نمی‌شود
        runCatching { NotificationManagerCompat.from(context).notify(key.hashCode(), notification) }

        // ثبت در لاگ داخلی برنامه (بخش اعلان‌ها)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AppDatabase.getDatabase(context.applicationContext).notificationDao().insertNotification(
                    NotificationEntity(symbol = currency, timeframe = iranTime, alarmName = label)
                )
            } catch (_: Exception) {
            } finally {
                pending.finish()
            }
        }
    }
}

class ForexCalendarRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        ForexCalendarRepository.attach(applicationContext)
        val events = ForexCalendarRepository.fetchThisWeek()
        val database = AppDatabase.getDatabase(applicationContext)
        val symbols = database.chartRowDao().getAll().first().map { it.symbol }.toSet()
        ForexNewsAlarmScheduler.schedule(applicationContext, events, symbols)
        return Result.success()
    }
}

object ForexCalendarBackgroundSync {
    fun ensureScheduled(context: Context) {
        ForexCalendarRepository.attach(context)
        val request = PeriodicWorkRequestBuilder<ForexCalendarRefreshWorker>(60, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}

@Composable
fun CombinedSettingsScreen(onBack: () -> Unit, onIndicatorSettings: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { ForexNewsPreferences.preferences(context) }
    var notificationsEnabled by remember { mutableStateOf(prefs.getBoolean(PREF_NEWS_NOTIFICATIONS, true)) }
    var alarmEnabled by remember { mutableStateOf(prefs.getBoolean(PREF_NEWS_ALARM, true)) }
    var leadMinutes by remember { mutableStateOf(prefs.getString(PREF_NEWS_LEAD_MINUTES, "10") ?: "10") }
    var pwrHour by remember { mutableStateOf(ForexNewsPreferences.pwrHour(context).toString()) }
    var pwrMinute by remember { mutableStateOf(ForexNewsPreferences.pwrMinute(context).toString()) }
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
                ForexNewsAlarmScheduler.rescheduleLast(context)
            },
            label = { Text("Reminder minutes before event (1–180)") },
            singleLine = true
        )
        OutlinedTextField(
            value = pwrHour,
            onValueChange = { value ->
                pwrHour = value.filter(Char::isDigit).take(2)
                val h = pwrHour.toIntOrNull()
                val m = pwrMinute.toIntOrNull()
                if (h != null && h in 0..23 && m != null && m in 0..59) {
                    ForexNewsAlarmScheduler.setPwrTime(context, h, m)
                }
            },
            label = { Text("PWR hour (0-23)") },
            singleLine = true
        )
        OutlinedTextField(
            value = pwrMinute,
            onValueChange = { value ->
                pwrMinute = value.filter(Char::isDigit).take(2)
                val h = pwrHour.toIntOrNull()
                val m = pwrMinute.toIntOrNull()
                if (h != null && h in 0..23 && m != null && m in 0..59) {
                    ForexNewsAlarmScheduler.setPwrTime(context, h, m)
                }
            },
            label = { Text("PWR minute (0-59)") },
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

// خلاصه خبرهای قرمز امروز (به‌علاوه PWR). هر مورد ۵ دقیقه بعد از زمانش حذف می‌شود (هر ۱۵ ثانیه بررسی می‌شود)
@Composable
fun ForexNewsGridCell(events: List<ForexNewsEvent>, width: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp) {
    val context = LocalContext.current
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }
    val today = LocalDate.now(IRAN_ZONE)
    // PWR از تنظیمات خوانده می‌شود، پس با هر تغییر ساعت، همان لحظه به‌روز می‌شود
    val pwr = remember(nowMillis) { pwrEvents(context) }
    val visible = (events + pwr).filter { event ->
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
                .sortedWith(compareBy({ it.currency != PWR_CURRENCY }, { it.eventTimeMillis }))
                .forEachIndexed { index, event ->
                    if (index > 0) {
                        Box(Modifier.width(2.dp).height(16.dp).background(androidx.compose.ui.graphics.Color.Black))
                    }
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
