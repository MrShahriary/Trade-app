package com.example.cryptoscanner

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import com.github.mikephil.charting.charts.CandleStickChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.CandleData
import com.github.mikephil.charting.data.CandleDataSet
import com.github.mikephil.charting.data.CandleEntry
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = AppDatabase.getDatabase(applicationContext)
        setContent {
            MaterialTheme {
                val viewModel: TradeViewModel = viewModel(
                    factory = TradeViewModelFactory(
                        db.chartRowDao(),
                        db.notificationDao(),
                        applicationContext
                    )
                )
                var showSettings by remember { mutableStateOf(false) }
                var showChartsScreen by remember { mutableStateOf(false) }
                var showNotificationsScreen by remember { mutableStateOf(false) }
                var selectedSymbol by remember { mutableStateOf("") }
                var chartFilter by remember { mutableStateOf("Df") }
                var showFirstCheckDialog by remember { mutableStateOf(true) }

                if (showFirstCheckDialog) {
                    AlertDialog(
                        onDismissRequest = { showFirstCheckDialog = false },
                        title = { Text("Update First Check") },
                        text = {
                            Text("Do you want to update the First Check time for all symbols to now?")
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    viewModel.checkAndInsertDefaults(true)
                                    showFirstCheckDialog = false
                                }
                            ) {
                                Text("Yes")
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = {
                                    viewModel.checkAndInsertDefaults(false)
                                    showFirstCheckDialog = false
                                }
                            ) {
                                Text("No")
                            }
                        }
                    )
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color.White
                ) {
                    when {
                        showSettings -> SettingsScreen(
                            onBack = { showSettings = false }
                        )

                        showNotificationsScreen -> NotificationsScreen(
                            viewModel,
                            onBack = { showNotificationsScreen = false },
                            onOpenChart = { sym, tf ->
                                selectedSymbol = sym
                                chartFilter = tf
                                showNotificationsScreen = false
                                showChartsScreen = true
                            }
                        )

                        showChartsScreen -> SymbolChartScreen(
                            viewModel = viewModel,
                            symbol = selectedSymbol,
                            filterType = chartFilter,
                            onBack = { showChartsScreen = false }
                        )

                        else -> ExcelTableScreen(
                            viewModel = viewModel,
                            onOpenSettings = { showSettings = true },
                            onOpenNotifications = { showNotificationsScreen = true },
                            onOpenChart = { symbol, filter ->
                                selectedSymbol = symbol
                                chartFilter = filter
                                showChartsScreen = true
                            }
                        )
                    }
                }
            }
        }
    }
}

val allAvailableSymbols = listOf(
    "EURUSD",
    "GBPUSD",
    "USDJPY",
    "XAUUSD",
    "US30",
    "BTCUSDT",
    "ETHUSDT",
    "SOLUSDT"
)

// محاسبات دقیق عرض ستون‌ها
val W_Timeframe = 40.dp
val W_Symbol = 70.dp
val W_DefaultCharts = 70.dp
val W_ChosenCharts = 60.dp
val W_Date = 60.dp
val W_Alarm = 45.dp
val W_Momentum = 55.dp

// اصلاح شده: چهار ستون 45dp به علاوه Momentum
val W_IndicatorGroup = W_Alarm * 4 + W_Momentum // 235.dp

// اصلاح شده: عرض گروه اصلی متناسب با عرض واقعی Indicator
val W_AlarmsGroup = W_Date + W_Alarm + W_IndicatorGroup // 340.dp

val W_RegularChecks = 45.dp
val W_Release = 45.dp
val W_OverChecks = W_Alarm * 2 // 90.dp

val BorderGray = Color(0xFF000000)
val ColorEyeCare = Color(0xFF00B050)
val ColorAlarms = Color(0xFF00B0F0)
val ColorNews = Color(0xFFFFFF00)
val ColorRed = Color(0xFFFF0000)
val ColorOrange = Color(0xFFFFC000)
val ColorCyan = Color(0xFF00FFFF)
val ColorBeige = Color(0xFFF5F5DC)
val ColorGray = Color(0xFFE0E0E0)

@Composable
fun ExcelTableScreen(
    viewModel: TradeViewModel,
    onOpenSettings: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenChart: (String, String) -> Unit
) {
    val groupedSymbols by viewModel.groupedSymbols.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var lastUpdateTime by remember { mutableStateOf("--:--") }
    var lastUpdateDate by remember { mutableStateOf("--.--.----") }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black)
                .padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "تريد كاري بصري هست بايد از چشمات مراقبت كني",
                    color = Color.White,
                    fontSize = 9.sp,
                    textAlign = TextAlign.Center
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Trade Assistant",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            Icons.Default.Notifications,
                            contentDescription = "Notifications",
                            tint = Color.White
                        )
                    }

                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = Color.White
                        )
                    }
                }
            }
        }

        if (showAddDialog) {
            AddSymbolDialog(
                onDismiss = { showAddDialog = false },
                onAdd = { sym ->
                    viewModel.addSymbol(sym)
                    showAddDialog = false
                }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(0.5f, 2f)
                        offset += pan
                    }
                }
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y
                )
        ) {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Ltr
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(rememberScrollState())
                ) {
                    Column {
                        TableHeader(
                            lastUpdateTime = lastUpdateTime,
                            lastUpdateDate = lastUpdateDate,
                            onRefresh = {
                                lastUpdateTime = SimpleDateFormat(
                                    "HH:mm",
                                    Locale.getDefault()
                                ).format(Date())

                                lastUpdateDate = SimpleDateFormat(
                                    "yyyy.MM.dd",
                                    Locale.getDefault()
                                ).format(Date())
                            }
                        )

                        LazyColumn {
                            items(groupedSymbols.entries.toList()) { (symbol, rows) ->
                                SymbolRow(
                                    symbol,
                                    rows,
                                    onUpdate = { viewModel.updateRow(it) },
                                    onDelete = { viewModel.deleteSymbol(symbol) },
                                    onOpenChart = onOpenChart
                                )
                            }

                            item {
                                Row {
                                    Box(
                                        Modifier
                                            .width(W_Timeframe + W_Symbol)
                                            .height(40.dp)
                                            .border(1.dp, BorderGray)
                                    )

                                    Box(
                                        Modifier
                                            .width(W_DefaultCharts)
                                            .height(40.dp)
                                            .border(1.dp, BorderGray)
                                    )

                                    Box(
                                        Modifier
                                            .width(W_ChosenCharts)
                                            .height(40.dp)
                                            .border(1.dp, BorderGray)
                                    )

                                    Box(
                                        Modifier
                                            .width(W_AlarmsGroup)
                                            .height(40.dp)
                                            .border(1.dp, BorderGray)
                                    )

                                    Box(
                                        Modifier
                                            .width(W_RegularChecks)
                                            .height(40.dp)
                                            .border(1.dp, BorderGray)
                                    )

                                    Box(
                                        Modifier
                                            .width(W_Release)
                                            .height(40.dp)
                                            .border(1.dp, BorderGray)
                                    )

                                    Box(
                                        Modifier
                                            .width(W_Alarm)
                                            .height(40.dp)
                                            .border(1.dp, BorderGray),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            Modifier
                                                .size(24.dp)
                                                .background(
                                                    Color(0xFF4CAF50),
                                                    CircleShape
                                                )
                                                .clickable {
                                                    showAddDialog = true
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Default.Add,
                                                contentDescription = "Add",
                                                tint = Color.White
                                            )
                                        }
                                    }

                                    Box(
                                        Modifier
                                            .width(W_Alarm)
                                            .height(40.dp)
                                            .border(1.dp, BorderGray)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TableHeader(
    lastUpdateTime: String,
    lastUpdateDate: String,
    onRefresh: () -> Unit
) {
    Column {
        // ردیف ۱
        Row(modifier = Modifier.height(25.dp)) {
            TableCell(
                "",
                W_Timeframe + W_Symbol + W_DefaultCharts + W_ChosenCharts,
                Color.White
            )

            TableCell("Eye Care", W_AlarmsGroup, ColorEyeCare)
            TableCell("Regular\nChecks", W_RegularChecks, ColorBeige)
            TableCell("Release?", W_Release, ColorCyan)
            TableCell(
                "Stare to Monitor\nStick to Chair",
                W_OverChecks,
                ColorRed
            )
        }

        // ردیف ۲
        Row(modifier = Modifier.height(50.dp)) {
            TableCell("Symbols", W_Timeframe, ColorGray)
            TableCell("Default\nCharts", W_Symbol, ColorGray)

            DefaultChartsHeader(
                W_DefaultCharts,
                lastUpdateTime,
                lastUpdateDate,
                onRefresh
            )

            TableCell("Chosen\nCharts", W_ChosenCharts, ColorGray)
            TableCell("Alarms", W_AlarmsGroup, ColorEyeCare)
            TableCell("Numbers", W_RegularChecks, ColorBeige)
            TableCell("", W_Release, Color.White)
            TableCell(
                "Over checks\n&\nOver trades",
                W_OverChecks,
                ColorOrange
            )
        }

        // ردیف ۳
        Row(modifier = Modifier.height(25.dp)) {
            TableCell(
                "",
                W_Timeframe + W_Symbol + W_DefaultCharts + W_ChosenCharts,
                Color.White
            )

            TableCell("News", W_AlarmsGroup, ColorNews)
            TableCell("", W_RegularChecks, Color.White)
            TableCell("", W_Release, Color.White)
            TableCell("Times", W_Alarm, ColorOrange)
            TableCell("Numbers", W_Alarm, ColorOrange)
        }

        // ردیف ۴
        Row(modifier = Modifier.height(25.dp)) {
            TableCell(
                "",
                W_Timeframe + W_Symbol + W_DefaultCharts + W_ChosenCharts,
                Color.White
            )

            TableCell("(Time)", W_Date, ColorEyeCare)
            TableCell("(Place)", W_Alarm, ColorEyeCare)
            TableCell("(Indicators)", W_IndicatorGroup, ColorEyeCare)

            // اصلاح موردنظر: ادامه رنگ سبز کنار Indicators
            TableCell("", W_RegularChecks, ColorEyeCare)

            TableCell("", W_Release, Color.White)
            TableCell("", W_Alarm, Color.White)
            TableCell("", W_Alarm, Color.White)
        }

        // ردیف ۵
        Row(modifier = Modifier.height(25.dp)) {
            TableCell(
                "",
                W_Timeframe + W_Symbol + W_DefaultCharts + W_ChosenCharts,
                Color.White
            )

            TableCell("Next Check", W_Date, ColorGray)
            TableCell("Price", W_Alarm, ColorGray)
            TableCell("RSI", W_Alarm, ColorGray)
            TableCell("Stoch", W_Alarm, ColorGray)
            TableCell("MACD", W_Alarm, ColorGray)
            TableCell("Momentum", W_Momentum, ColorGray)
            TableCell("", W_RegularChecks, Color.White)
            TableCell("", W_Release, Color.White)
            TableCell("", W_Alarm, Color.White)
            TableCell("", W_Alarm, Color.White)
        }
    }
}

@Composable
fun DefaultChartsHeader(
    width: androidx.compose.ui.unit.Dp,
    lastUpdateTime: String,
    lastUpdateDate: String,
    onRefresh: () -> Unit
) {
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .background(ColorGray)
            .border(1.dp, BorderGray),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.size(18.dp)
            ) {
                Icon(
                    Icons.Default.Refresh,
                    contentDescription = "Refresh",
                    tint = Color.Blue,
                    modifier = Modifier.size(14.dp)
                )
            }

            Text(
                lastUpdateTime,
                fontSize = 7.sp,
                color = Color.Red,
                textAlign = TextAlign.Center
            )

            Text(
                lastUpdateDate,
                fontSize = 7.sp,
                color = Color.Red,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun TableCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    bg: Color = Color.White
) {
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .background(bg)
            .border(1.dp, BorderGray),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            lineHeight = 9.sp
        )
    }
}

@Composable
fun SymbolRow(
    symbol: String,
    rows: List<ChartRowEntity>,
    onUpdate: (ChartRowEntity) -> Unit,
    onDelete: () -> Unit,
    onOpenChart: (String, String) -> Unit
) {
    Row {
        Column {
            rows.forEach { row ->
                Box(
                    Modifier
                        .width(W_Timeframe)
                        .height(40.dp)
                        .border(1.dp, BorderGray),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        row.timeframe,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Box(
            Modifier
                .width(W_Symbol)
                .height(200.dp)
                .border(1.dp, BorderGray),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                Text(
                    symbol,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Df",
                        color = Color.Blue,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            onOpenChart(symbol, "Df")
                        }
                    )

                    Text(
                        "Ch",
                        color = Color.Blue,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            onOpenChart(symbol, "Ch")
                        }
                    )
                }

                Box(
                    Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color.Red)
                        .clickable { onDelete() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        Column {
            rows.forEach { row ->
                CellCheckbox(row.isDefault, W_DefaultCharts) {
                    onUpdate(row.copy(isDefault = it))
                }
            }
        }

        Column {
            rows.forEach { row ->
                CellCheckbox(row.isChosen, W_ChosenCharts) {
                    onUpdate(row.copy(isChosen = it))
                }
            }
        }

        Column {
            rows.forEach { row ->
                CellDate(
                    row.nextCheckDate,
                    row.nextCheckTime,
                    W_Date
                ) { d, t ->
                    onUpdate(
                        row.copy(
                            nextCheckDate = d,
                            nextCheckTime = t
                        )
                    )
                }
            }
        }

        Column {
            rows.forEach { row ->
                CellEditable(row.alarmPrice, W_Alarm) {
                    onUpdate(row.copy(alarmPrice = it))
                }
            }
        }

        Column {
            rows.forEach { row ->
                CellEditable(row.alarmRsi, W_Alarm) {
                    onUpdate(row.copy(alarmRsi = it))
                }
            }
        }

        Column {
            rows.forEach { row ->
                CellEditable(row.alarmStoch, W_Alarm) {
                    onUpdate(row.copy(alarmStoch = it))
                }
            }
        }

        Column {
            rows.forEach { row ->
                CellEditable(row.alarmMacd, W_Alarm) {
                    onUpdate(row.copy(alarmMacd = it))
                }
            }
        }

        Column {
            rows.forEach { row ->
                CellEditable(row.alarmMom, W_Momentum) {
                    onUpdate(row.copy(alarmMom = it))
                }
            }
        }

        Column {
            rows.forEach { row ->
                CellEditable(row.numbers, W_RegularChecks) {
                    onUpdate(row.copy(numbers = it))
                }
            }
        }

        Box(
            Modifier
                .width(W_Release)
                .height(200.dp)
                .border(1.dp, BorderGray)
        )

        Column {
            rows.forEach { row ->
                CellDate(
                    row.timesDate,
                    row.timesTime,
                    W_Alarm
                ) { d, t ->
                    onUpdate(
                        row.copy(
                            timesDate = d,
                            timesTime = t
                        )
                    )
                }
            }
        }

        Column {
            rows.forEach { row ->
                CellEditable(row.periods, W_Alarm) {
                    onUpdate(row.copy(periods = it))
                }
            }
        }
    }
}

@Composable
fun CellCheckbox(
    checked: Boolean,
    width: androidx.compose.ui.unit.Dp,
    onChange: (Boolean) -> Unit
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(40.dp)
            .border(1.dp, BorderGray)
            .clickable { onChange(!checked) },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .border(1.dp, Color.Gray)
                .background(
                    if (checked) Color(0xFF2196F3)
                    else Color.Transparent
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Text(
                    "✓",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun CellEditable(
    value: String,
    width: androidx.compose.ui.unit.Dp,
    onChange: (String) -> Unit
) {
    var txt by remember { mutableStateOf(value) }

    Box(
        modifier = Modifier
            .width(width)
            .height(40.dp)
            .border(1.dp, BorderGray),
        contentAlignment = Alignment.Center
    ) {
        BasicTextField(
            value = txt,
            onValueChange = {
                txt = it
                onChange(it)
            },
            textStyle = TextStyle(
                fontSize = 10.sp,
                textAlign = TextAlign.Center,
                color = Color.Black
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(2.dp)
        )
    }
}

@Composable
fun CellDate(
    date: String,
    time: String,
    width: androidx.compose.ui.unit.Dp,
    onChange: (String, String) -> Unit
) {
    var d by remember { mutableStateOf(date) }
    var t by remember { mutableStateOf(time) }

    Column(
        modifier = Modifier
            .width(width)
            .height(40.dp)
            .border(1.dp, BorderGray),
        verticalArrangement = Arrangement.Center
    ) {
        BasicTextField(
            value = d,
            onValueChange = {
                d = it
                onChange(d, t)
            },
            textStyle = TextStyle(
                fontSize = 8.sp,
                textAlign = TextAlign.Center,
                color = Color.Black
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp)
        )

        Divider(
            color = BorderGray,
            thickness = 0.5.dp
        )

        BasicTextField(
            value = t,
            onValueChange = {
                t = it
                onChange(d, t)
            },
            textStyle = TextStyle(
                fontSize = 8.sp,
                textAlign = TextAlign.Center,
                color = Color.Black
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 2.dp)
        )
    }
}

@Composable
fun NotificationsScreen(
    viewModel: TradeViewModel,
    onBack: () -> Unit,
    onOpenChart: (String, String) -> Unit
) {
    val notifications by viewModel.notifications.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.Default.ArrowBack,
                    contentDescription = "Back"
                )
            }

            Text(
                "Notifications",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        LazyColumn {
            items(notifications) { notif ->
                ListItem(
                    headlineContent = {
                        Text("${notif.symbol} - ${notif.timeframe}")
                    },
                    supportingContent = {
                        Text("Alarm: ${notif.alarmName}")
                    },
                    modifier = Modifier.clickable {
                        onOpenChart(notif.symbol, notif.timeframe)
                    }
                )

                Divider()
            }
        }
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    val prefs = remember {
        context.getSharedPreferences(
            "trade_app_settings",
            Context.MODE_PRIVATE
        )
    }

    var rsiPeriod by remember {
        mutableStateOf(prefs.getString("rsi_period", "3") ?: "3")
    }

    var stochK by remember {
        mutableStateOf(prefs.getString("stoch_k", "5") ?: "5")
    }

    var stochD by remember {
        mutableStateOf(prefs.getString("stoch_d", "3") ?: "3")
    }

    var momPeriod by remember {
        mutableStateOf(prefs.getString("mom_period", "3") ?: "3")
    }

    var macdFast by remember {
        mutableStateOf(prefs.getString("macd_fast", "12") ?: "12")
    }

    var macdSlow by remember {
        mutableStateOf(prefs.getString("macd_slow", "26") ?: "26")
    }

    var macdSignal by remember {
        mutableStateOf(prefs.getString("macd_signal", "9") ?: "9")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.Default.ArrowBack,
                    contentDescription = "Back"
                )
            }

            Text(
                "Settings",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            "Indicator Periods",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Blue
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row {
            SettingInput(
                "RSI",
                rsiPeriod,
                Modifier.weight(1f)
            ) {
                rsiPeriod = it
            }

            Spacer(modifier = Modifier.width(8.dp))

            SettingInput(
                "Mom",
                momPeriod,
                Modifier.weight(1f)
            ) {
                momPeriod = it
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row {
            SettingInput(
                "Stoch K",
                stochK,
                Modifier.weight(1f)
            ) {
                stochK = it
            }

            Spacer(modifier = Modifier.width(8.dp))

            SettingInput(
                "Stoch D",
                stochD,
                Modifier.weight(1f)
            ) {
                stochD = it
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row {
            SettingInput(
                "MACD Fast",
                macdFast,
                Modifier.weight(1f)
            ) {
                macdFast = it
            }

            Spacer(modifier = Modifier.width(8.dp))

            SettingInput(
                "MACD Slow",
                macdSlow,
                Modifier.weight(1f)
            ) {
                macdSlow = it
            }

            Spacer(modifier = Modifier.width(8.dp))

            SettingInput(
                "Signal",
                macdSignal,
                Modifier.weight(1f)
            ) {
                macdSignal = it
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = {
                prefs.edit()
                    .putString("rsi_period", rsiPeriod)
                    .putString("stoch_k", stochK)
                    .putString("stoch_d", stochD)
                    .putString("mom_period", momPeriod)
                    .putString("macd_fast", macdFast)
                    .putString("macd_slow", macdSlow)
                    .putString("macd_signal", macdSignal)
                    .apply()

                onBack()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text(
                "Save Settings",
                fontSize = 16.sp
            )
        }
    }
}

@Composable
fun SettingInput(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = {
            Text(label, fontSize = 10.sp)
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number
        ),
        modifier = modifier,
        singleLine = true
    )
}

@Composable
fun AddSymbolDialog(
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }

    val filteredList = remember(searchQuery) {
        if (searchQuery.isBlank()) {
            allAvailableSymbols.take(20)
        } else {
            allAvailableSymbols.filter {
                it.contains(searchQuery.uppercase())
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Add Symbol")
        },
        text = {
            Column {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = {
                        Text("Search (BTC, EUR)")
                    },
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier.heightIn(max = 200.dp)
                ) {
                    items(filteredList) { symbol ->
                        Text(
                            symbol,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAdd(symbol)
                                }
                                .padding(12.dp),
                            fontSize = 14.sp
                        )

                        Divider(
                            color = Color.LightGray,
                            thickness = 0.5.dp
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun SymbolChartScreen(
    viewModel: TradeViewModel,
    symbol: String,
    filterType: String,
    onBack: () -> Unit
) {
    val groupedSymbols by viewModel.groupedSymbols.collectAsState()
    val rowsForSymbol = groupedSymbols[symbol] ?: emptyList()

    val timeframesToShow = remember(rowsForSymbol, filterType) {
        when (filterType) {
            "Df" -> rowsForSymbol
                .filter { it.isChosen && it.hasTriggeredAlarm }
                .map { it.timeframe }

            "Ch" -> rowsForSymbol
                .filter { it.isChosen }
                .map { it.timeframe }

            else -> listOf(filterType)
        }
    }

    var chartsData by remember {
        mutableStateOf<Map<String, List<Candle>>>(emptyMap())
    }

    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(symbol, timeframesToShow) {
        isLoading = true

        val data = mutableMapOf<String, List<Candle>>()

        for (tf in timeframesToShow) {
            val candles = DataFetcher.fetchCandles(
                symbol,
                tf.lowercase()
            )

            if (candles.isNotEmpty()) {
                data[tf] = candles
            }
        }

        chartsData = data
        isLoading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.Default.ArrowBack,
                    contentDescription = "Back"
                )
            }

            Text(
                "$symbol Charts ($filterType)",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Divider(
            color = Color.LightGray,
            thickness = 1.dp
        )

        if (isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (timeframesToShow.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "No charts available for this filter.",
                    color = Color.Gray
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
            ) {
                items(timeframesToShow) { tf ->
                    val candles = chartsData[tf]

                    if (candles != null) {
                        Text(
                            tf,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )

                        AndroidView(
                            factory = { context ->
                                CandleStickChart(context).apply {
                                    description.isEnabled = false
                                    setDrawGridBackground(false)
                                    xAxis.position = XAxis.XAxisPosition.BOTTOM
                                    axisRight.isEnabled = false
                                }
                            },
                            update = { chart ->
                                val entries = candles.mapIndexed { index, candle ->
                                    CandleEntry(
                                        index.toFloat(),
                                        candle.high.toFloat(),
                                        candle.low.toFloat(),
                                        candle.open.toFloat(),
                                        candle.close.toFloat()
                                    )
                                }

                                val dataSet = CandleDataSet(
                                    entries,
                                    "$symbol $tf"
                                ).apply {
                                    color = Color.DarkGray.hashCode()
                                    shadowColor = Color.Gray.hashCode()
                                    decreasingColor = Color.Red.hashCode()
                                    increasingColor = Color.Green.hashCode()

                                    decreasingPaintStyle =
                                        android.graphics.Paint.Style.FILL

                                    increasingPaintStyle =
                                        android.graphics.Paint.Style.FILL

                                    neutralColor = Color.Blue.hashCode()
                                    setDrawValues(false)
                                }

                                chart.data = CandleData(dataSet)
                                chart.invalidate()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp)
                        )
                    } else {
                        Text(
                            "No data for $tf",
                            color = Color.Red,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
