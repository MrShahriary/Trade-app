package com.example.cryptoscanner

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

class FixedDashboardActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ForexCalendarBackgroundSync.ensureScheduled(applicationContext)
        val database = AppDatabase.getDatabase(applicationContext)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                MaterialTheme {
                    val vm: TradeViewModel = viewModel(factory = TradeViewModelFactory(database.chartRowDao(), database.notificationDao(), applicationContext))
                    // اگر دیتابیس خالی باشد، نمادهای پیش‌فرض بی‌صدا اضافه می‌شوند
                    LaunchedEffect(Unit) { vm.checkAndInsertDefaults(false) }
                    FixedDashboardRoot(vm)
                }
            }
        }
    }
}

private val GridBorder = Color.Black
private val HeaderGray = Color(0xFFD9D9D9)
private val HeaderGreen = Color(0xFF009900)
private val HeaderLightGreen = Color(0xFF00D060)
private val HeaderYellow = Color.Yellow
private val HeaderBeige = Color(0xFFFFF2CC)
private val HeaderCyan = Color.Cyan
private val HeaderRed = Color.Red
private val HeaderOrange = Color(0xFFFFC000)
private val GridCellWidth = 82.dp
private val MomentumCellWidth = 108.dp
private val DateCellWidth = 100.dp
private val LeftCellWidth = 76.dp
private val HeaderHeight = 286.dp
private val IranZone = ZoneId.of("Asia/Tehran")
private const val DEFAULT_EYE_CARE_TEXT = "ترید کاری بصری هست باید از چشمات مراقبت کنی (تا گرفتار بازی از پیش بازنده کنترل روان و سرمایه و تکنیکال نشی)"
private const val EYE_CARE_PREFS = "trade_app_dashboard"
private const val EYE_CARE_TEXT_KEY = "eye_care_message"
private const val LAST_REFRESH_TIME_KEY = "last_refresh_time"
private const val LAST_REFRESH_DATE_KEY = "last_refresh_date"

@Composable
private fun FixedDashboardRoot(viewModel: TradeViewModel) {
    // پشته ناوبری: هر صفحه باز شده در این لیست قرار می‌گیرد و دکمه برگشت به صفحه قبلی برمی‌گردد
    val backStack = remember { mutableStateListOf("table") }
    val page = backStack.last()
    var showAddDialog by remember { mutableStateOf(false) }
    var chartSymbol by remember { mutableStateOf("") }
    var chartFilter by remember { mutableStateOf("Df") }
    var tableScale by remember { mutableStateOf(1f) }

    fun navigate(target: String) { backStack.add(target) }
    fun goBack() { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }

    // دکمه برگشت موبایل: اول پنجره افزودن نماد را می‌بندد، بعد به صفحه قبلی می‌رود
    BackHandler(enabled = showAddDialog || backStack.size > 1) {
        if (showAddDialog) showAddDialog = false else goBack()
    }

    // درخواست اجازه نوتیفیکیشن (اندروید ۱۳ به بالا). بدون این اجازه، نوتیفیکیشن خبرها نمایش داده نمی‌شود
    val context = LocalContext.current
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    when (page) {
        "settings" -> CombinedSettingsScreen(onBack = { goBack() }, onIndicatorSettings = { navigate("indicator") })
        "indicator" -> ChartSettingsScreen(onBack = { goBack() })
        "notifications" -> NotificationsScreen(viewModel, onBack = { goBack() }, onOpenChart = { symbol, filter ->
            chartSymbol = symbol; chartFilter = filter; navigate("chart")
        })
        "chart" -> CachedSymbolChartScreen(viewModel, chartSymbol, chartFilter) { goBack() }
        else -> FixedDashboardScreen(
            viewModel = viewModel,
            scale = tableScale,
            onScaleChange = { tableScale = it },
            onSettings = { navigate("settings") },
            onNotifications = { navigate("notifications") },
            onAddSymbol = { showAddDialog = true },
            onOpenChart = { symbol, filter -> chartSymbol = symbol; chartFilter = filter; navigate("chart") }
        )
    }
    if (showAddDialog) AddSymbolDialog(onDismiss = { showAddDialog = false }, onAdd = { viewModel.addSymbol(it); showAddDialog = false })
}

// زوم: اندازه محتوا با ضریب زوم تغییر می‌کند تا اسکرول و برش درست کار کنند
private fun Modifier.zoomed(scale: Float): Modifier = this.layout { measurable, constraints ->
    val childConstraints = Constraints(
        minWidth = 0,
        maxWidth = if (constraints.hasBoundedWidth) (constraints.maxWidth / scale).roundToInt() else Constraints.Infinity,
        minHeight = 0,
        maxHeight = if (constraints.hasBoundedHeight) (constraints.maxHeight / scale).roundToInt() else Constraints.Infinity
    )
    val placeable = measurable.measure(childConstraints)
    val scaledWidth = (placeable.width * scale).roundToInt()
    val scaledHeight = (placeable.height * scale).roundToInt()
    layout(scaledWidth, scaledHeight) {
        placeable.placeWithLayer(0, 0) {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0f, 0f)
        }
    }
}

@Composable
private fun FixedDashboardScreen(
    viewModel: TradeViewModel,
    scale: Float,
    onScaleChange: (Float) -> Unit,
    onSettings: () -> Unit,
    onNotifications: () -> Unit,
    onAddSymbol: () -> Unit,
    onOpenChart: (String, String) -> Unit
) {
    val symbols by viewModel.groupedSymbols.collectAsState()
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences(EYE_CARE_PREFS, android.content.Context.MODE_PRIVATE) }
    var eyeCareText by remember { mutableStateOf(preferences.getString(EYE_CARE_TEXT_KEY, DEFAULT_EYE_CARE_TEXT) ?: DEFAULT_EYE_CARE_TEXT) }
    var newsEvents by remember { mutableStateOf(emptyList<ForexNewsEvent>()) }
    // زمان و تاریخ آخرین رفرش از SharedPreferences خوانده می‌شود
    var lastUpdateTime by remember { mutableStateOf(preferences.getString(LAST_REFRESH_TIME_KEY, "--:--") ?: "--:--") }
    var lastUpdateDate by remember { mutableStateOf(preferences.getString(LAST_REFRESH_DATE_KEY, "--.--.----") ?: "--.--.----") }

    // مقدار فعلی زوم و تابع تغییر آن را داخل پردازش لمسی همیشه به‌روز نگه می‌داریم
    val latestScale = rememberUpdatedState(scale)
    val latestOnScaleChange = rememberUpdatedState(onScaleChange)

    LaunchedEffect(symbols.keys.toList()) {
        while (isActive) {
            val events = ForexCalendarRepository.fetchThisWeek()
            // فقط نمادهایی که حداقل یک ردیف Default Charts فعال دارند در ارتباط خبرها لحاظ می‌شوند.
            val activeSymbols = symbols.keys
    .map { it.uppercase(Locale.ROOT) }
    .toSet()
            newsEvents = events
                .filter { event ->
                    event.iranDate() == LocalDate.now(IranZone) &&
                        activeSymbols.any { symbol -> symbol.contains(event.currency) }
                }
                // در سلول واحد News، هر ارز در هر ساعت فقط یک بار نمایش داده شود.
                .distinctBy { event -> "${event.currency}_${event.iranTime()}" }
                .sortedBy { it.eventTimeMillis }
                            Toast.makeText(context, "feed=${NewsStats.total} high=${NewsStats.high} today=${newsEvents.size} err=${NewsStats.error ?: "-"}", Toast.LENGTH_LONG).show()
            ForexNewsAlarmScheduler.schedule(context, events, activeSymbols)
            delay(30 * 60 * 1000L)
        }
    }

    Column(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxWidth().background(Color.Black).padding(horizontal = 6.dp, vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().defaultMinSize(minHeight = 34.dp).border(1.dp, Color.White).padding(horizontal = 6.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                BasicTextField(
                    value = eyeCareText,
                    onValueChange = { eyeCareText = it; preferences.edit().putString(EYE_CARE_TEXT_KEY, it).apply() },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center),
                    cursorBrush = SolidColor(Color.White)
                )
            }
            Box(Modifier.fillMaxWidth().height(34.dp), contentAlignment = Alignment.Center) {
                Text("Trade Assistant", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onNotifications, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.Notifications, "Notifications", tint = Color.White) }
                    IconButton(onClick = onSettings, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.Settings, "Settings", tint = Color.White) }
                }
            }
        }
        // زوم با دو انگشت؛ محتوا بیرون از ناحیه جدول برش داده می‌شود
        Box(
            Modifier.fillMaxSize()
                .clipToBounds()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            if (event.changes.count { it.pressed } >= 2) {
                                val zoom = event.calculateZoom()
                                if (zoom != 1f) {
                                    latestOnScaleChange.value.invoke((latestScale.value * zoom).coerceIn(0.5f, 2f))
                                }
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
        ) {
            // اسکرول افقی: هدر و ردیف‌ها با هم حرکت می‌کنند تا ستون‌ها هم‌تراز بمانند
            Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
                Column(Modifier.fillMaxSize().zoomed(scale)) {
                    // هدر ثابت است و با اسکرول عمودی جابه‌جا نمی‌شود
                    FixedTableHeader(newsEvents, lastUpdateTime, lastUpdateDate, onRefresh = {
                        val now = java.util.Date()
                        lastUpdateTime = java.text.SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
                        lastUpdateDate = java.text.SimpleDateFormat("yyyy.MM.dd", Locale.getDefault()).format(now)
                        preferences.edit()
                            .putString(LAST_REFRESH_TIME_KEY, lastUpdateTime)
                            .putString(LAST_REFRESH_DATE_KEY, lastUpdateDate)
                            .apply()
                        // دریافت مجدد همه چارت‌های همه نمادها و تایم‌فریم‌ها
                        viewModel.refreshAllCharts(symbols)
                    })
                    // فقط ردیف‌های نمادها زیر هدر اسکرول عمودی دارند
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        symbols.toSortedMap().forEach { (symbol, rows) ->
                            FixedSymbolRows(symbol, rows, onUpdate = viewModel::updateRow, onDelete = { viewModel.deleteSymbol(symbol) }, onOpenChart = onOpenChart)
                        }
                        // ردیف پایین: دکمه + زیر آخرین نماد ستون Symbols (سمت چپ)
                        Row {
                            Box(Modifier.width(LeftCellWidth).height(40.dp).border(1.dp, GridBorder), contentAlignment = Alignment.Center) {
                                Box(Modifier.size(24.dp).clip(CircleShape).background(Color(0xFF4CAF50)).clickable(onClick = onAddSymbol), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Add, "Add", tint = Color.White)
                                }
                            }
                            GridCell("", LeftCellWidth * 2 + DateCellWidth + GridCellWidth * 8 + MomentumCellWidth, 40.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FixedTableHeader(newsEvents: List<ForexNewsEvent>, lastUpdateTime: String, lastUpdateDate: String, onRefresh: () -> Unit) {
    val indicatorGroupWidth = GridCellWidth * 3 + MomentumCellWidth
    // گروه Time + Place + Indicator (زیر آن، ستون Chosen قرار دارد)
    val alarmsGroupWidth = DateCellWidth + GridCellWidth + indicatorGroupWidth
    // بخش‌های بالایی از ستون Chosen شروع می‌شوند و بالای Chosen Charts را پر می‌کنند
    val topSectionWidth = LeftCellWidth + alarmsGroupWidth
    Row {
        GridCell("Symbols", LeftCellWidth, HeaderHeight, HeaderGray)
        DefaultChartsHeaderCell(lastUpdateTime, lastUpdateDate, onRefresh)
        Column {
            GridCell("Eye Care", topSectionWidth, 104.dp, HeaderGreen)
            GridCell("Alarms", topSectionWidth, 52.dp, HeaderLightGreen)
            GridCell("News", topSectionWidth, 26.dp, HeaderYellow)
            ForexNewsGridCell(newsEvents, topSectionWidth, 26.dp)
            Row {
                GridCell("Chosen\nCharts", LeftCellWidth, 78.dp, HeaderLightGreen)
                Column {
                    Row {
                        GridCell("(Time)", DateCellWidth, 26.dp, HeaderLightGreen)
                        GridCell("(Place)", GridCellWidth, 26.dp, HeaderLightGreen)
                        GridCell("(Indicator)", indicatorGroupWidth, 26.dp, HeaderLightGreen)
                    }
                    Row {
                        GridCell("Next\nCheck", DateCellWidth, 52.dp, HeaderGray)
                        GridCell("Price", GridCellWidth, 52.dp, HeaderGray)
                        listOf("RSI", "Stoch", "MACD").forEach { GridCell(it, GridCellWidth, 52.dp, HeaderGray) }
                        GridCell("Momentum", MomentumCellWidth, 52.dp, HeaderGray)
                    }
                }
            }
        }
        Column {
            GridCell("Regular\nChecks", GridCellWidth, HeaderHeight - 52.dp, HeaderBeige)
            GridCell("Numbers", GridCellWidth, 52.dp, HeaderBeige)
        }
        GridCell("Release?", GridCellWidth, HeaderHeight, HeaderCyan)
        Column {
            GridCell("Stare to Monitor\nStick to Chair", GridCellWidth * 2, 104.dp, HeaderRed)
            GridCell("Over checks\n&\nOver trades", GridCellWidth * 2, 130.dp, HeaderOrange)
            Row {
                GridCell("Times", GridCellWidth, 52.dp, Color(0xFFFF8030))
                GridCell("Numbers", GridCellWidth, 52.dp, Color(0xFFFF8030))
            }
        }
    }
}

// سلول Default Charts: عنوان، دکمه رفرش (دریافت همه چارت‌ها)، ساعت و تاریخ آخرین رفرش
@Composable
private fun DefaultChartsHeaderCell(lastUpdateTime: String, lastUpdateDate: String, onRefresh: () -> Unit) {
    Column(
        Modifier.width(LeftCellWidth).height(HeaderHeight).background(HeaderGray).border(1.dp, GridBorder).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        Text("Default\nCharts", fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        IconButton(onClick = onRefresh, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Default.Refresh, "Refresh", tint = Color.Blue, modifier = Modifier.size(20.dp))
        }
        Text(lastUpdateTime, fontSize = 8.sp, color = Color.Red, textAlign = TextAlign.Center)
        Text(lastUpdateDate, fontSize = 8.sp, color = Color.Red, textAlign = TextAlign.Center)
    }
}

@Composable
private fun FixedSymbolRows(symbol: String, rows: List<ChartRowEntity>, onUpdate: (ChartRowEntity) -> Unit, onDelete: () -> Unit, onOpenChart: (String, String) -> Unit) {
    if (rows.isEmpty()) return
    var firstCheckRow by remember { mutableStateOf<ChartRowEntity?>(null) }
    val blockHeight = 40.dp * rows.size
    Row {
        Box(Modifier.width(LeftCellWidth).height(blockHeight).border(1.dp, GridBorder)) {
            // نام نماد بالای سلول
            Text(
                symbol,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp)
            )
            // Df و Ch وسط سلول
            Row(
                Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Df", color = Color.Blue, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onOpenChart(symbol, "Df") })
                Text("Ch", color = Color.Blue, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onOpenChart(symbol, "Ch") })
            }
            // سطل آشغال پایین سلول
            Box(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).size(20.dp).clip(CircleShape).background(Color.Red).clickable(onClick = onDelete),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Delete, "Delete", tint = Color.White) }
        }
        Column {
            rows.forEach { row ->
                GridCell(
                    row.timeframe, LeftCellWidth, 40.dp, textSize = 10,
                    onClick = { onOpenChart(symbol, row.timeframe) },
                    onLongClick = { firstCheckRow = row }
                )
            }
        }
        Column { rows.forEach { row -> GridCheckbox(row.isChosen) { onUpdate(row.copy(isChosen = it)) } } }
        Column { rows.forEach { row -> GridDate(row.nextCheckDate, row.nextCheckTime, DateCellWidth) { d, t -> onUpdate(row.copy(nextCheckDate = d, nextCheckTime = t)) } } }
        Column { rows.forEach { row -> GridTextField(row.alarmPrice, GridCellWidth) { onUpdate(row.copy(alarmPrice = it)) } } }
        Column { rows.forEach { row -> GridTextField(row.alarmRsi, GridCellWidth) { onUpdate(row.copy(alarmRsi = it)) } } }
        Column { rows.forEach { row -> GridTextField(row.alarmStoch, GridCellWidth) { onUpdate(row.copy(alarmStoch = it)) } } }
        Column { rows.forEach { row -> GridTextField(row.alarmMacd, GridCellWidth) { onUpdate(row.copy(alarmMacd = it)) } } }
        Column { rows.forEach { row -> GridTextField(row.alarmMom, MomentumCellWidth) { onUpdate(row.copy(alarmMom = it)) } } }
        Column { rows.forEach { row -> GridTextField(row.numbers, GridCellWidth) { onUpdate(row.copy(numbers = it)) } } }
        Column { rows.forEach { GridCell("", GridCellWidth, 40.dp) } }
        Column { rows.forEach { row -> GridDate(row.timesDate, row.timesTime, GridCellWidth) { d, t -> onUpdate(row.copy(timesDate = d, timesTime = t)) } } }
        Column { rows.forEach { row -> GridTextField(row.periods, GridCellWidth) { onUpdate(row.copy(periods = it)) } } }
    }
    firstCheckRow?.let { row ->
        FirstCheckDialog(row, onDismiss = { firstCheckRow = null }, onSave = { d, t -> onUpdate(row.copy(firstCheckDate = d, firstCheckTime = t)); firstCheckRow = null })
    }
}

@Composable
private fun FirstCheckDialog(row: ChartRowEntity, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var date by remember(row.id) { mutableStateOf(row.firstCheckDate) }
    var time by remember(row.id) { mutableStateOf(row.firstCheckTime) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("First Check — ${row.symbol} ${row.timeframe}") },
        text = { Column { OutlinedTextField(date, { date = it }, label = { Text("Date") }); OutlinedTextField(time, { time = it }, label = { Text("Time") }) } },
        confirmButton = { TextButton(onClick = { onSave(date, time) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun GridCell(text: String, width: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp, color: Color = Color.White, textSize: Int = 12, onClick: (() -> Unit)? = null, onLongClick: (() -> Unit)? = null) {
    var modifier = Modifier.width(width).height(height).background(color).border(1.dp, GridBorder)
    if (onClick != null || onLongClick != null) modifier = modifier.pointerInput(onClick, onLongClick) {
        detectTapGestures(onTap = { onClick?.invoke() }, onLongPress = { onLongClick?.invoke() })
    }
    Box(modifier.padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
        Text(text, fontSize = textSize.sp, textAlign = TextAlign.Center, softWrap = true)
    }
}

@Composable
private fun GridCheckbox(checked: Boolean, onChange: (Boolean) -> Unit) {
    Box(Modifier.width(LeftCellWidth).height(40.dp).border(1.dp, GridBorder).clickable { onChange(!checked) }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(18.dp).border(1.dp, Color.Gray).background(if (checked) Color(0xFF2196F3) else Color.Transparent), contentAlignment = Alignment.Center) { if (checked) Text("✓", color = Color.White) }
    }
}

@Composable
private fun GridTextField(value: String, width: androidx.compose.ui.unit.Dp, onChange: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    Box(Modifier.width(width).height(40.dp).border(1.dp, GridBorder), contentAlignment = Alignment.Center) {
        BasicTextField(text, { text = it; onChange(it) }, textStyle = TextStyle(fontSize = 10.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth().padding(2.dp))
    }
}

@Composable
private fun GridDate(date: String, time: String, width: androidx.compose.ui.unit.Dp, onChange: (String, String) -> Unit) {
    var dateValue by remember(date) { mutableStateOf(date) }
    var timeValue by remember(time) { mutableStateOf(time) }
    Column(Modifier.width(width).height(40.dp).border(1.dp, GridBorder), verticalArrangement = Arrangement.Center) {
        BasicTextField(timeValue, { timeValue = it; onChange(dateValue, timeValue) }, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth().padding(horizontal = 1.dp))
        Divider(color = GridBorder, thickness = 0.5.dp)
        BasicTextField(dateValue, { dateValue = it; onChange(dateValue, timeValue) }, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth().padding(horizontal = 1.dp))
    }
}
