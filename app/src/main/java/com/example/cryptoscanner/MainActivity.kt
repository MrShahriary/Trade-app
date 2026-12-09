package com.example.cryptoscanner

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = AppDatabase.getDatabase(applicationContext)
        setContent {
            MaterialTheme {
                val vm: TradeViewModel = viewModel(factory = TradeViewModelFactory(db.chartRowDao(), db.notificationDao(), applicationContext))
                var settings by remember { mutableStateOf(false) }
                var notifications by remember { mutableStateOf(false) }
                var charts by remember { mutableStateOf(false) }
                var selectedSymbol by remember { mutableStateOf("") }
                var chartFilter by remember { mutableStateOf("Df") }
                var showFirstCheckDialog by remember { mutableStateOf(true) }
                if (showFirstCheckDialog) AlertDialog(
                    onDismissRequest = { showFirstCheckDialog = false },
                    title = { Text("Update First Check") },
                    text = { Text("Do you want to update the First Check time for all symbols to now?") },
                    confirmButton = { TextButton(onClick = { vm.checkAndInsertDefaults(true); showFirstCheckDialog = false }) { Text("Yes") } },
                    dismissButton = { TextButton(onClick = { vm.checkAndInsertDefaults(false); showFirstCheckDialog = false }) { Text("No") } }
                )
                Surface(Modifier.fillMaxSize(), color = Color.White) {
                    when {
                        settings -> SettingsScreen { settings = false }
                        notifications -> NotificationsScreen(vm, onBack = { notifications = false }, onOpenChart = { sym, tf ->
                            selectedSymbol = sym; chartFilter = tf; notifications = false; charts = true
                        })
                        charts -> SymbolChartScreen(vm, selectedSymbol, chartFilter) { charts = false }
                        else -> ExcelTableScreen(vm, { settings = true }, { notifications = true }, { symbol, filter ->
                            selectedSymbol = symbol; chartFilter = filter; charts = true
                        })
                    }
                }
            }
        }
    }
}

val allAvailableSymbols = listOf("EURUSD", "GBPUSD", "USDJPY", "XAUUSD", "US30", "BTCUSDT", "ETHUSDT", "SOLUSDT")
// Shared grid widths: every header span uses the same dimensions as its data columns.
val W_Timeframe = 76.dp
val W_Symbol = 76.dp
val W_Check = 76.dp
val W_Date = 100.dp
val W_Alarm = 100.dp
val BorderGray = Color.Black
val ColorEyeCare = Color(0xFF00B050)
val ColorAlarms = Color(0xFF00B0F0)
val ColorNews = Color(0xFFFFFF00)
val ColorRed = Color.Red
val ColorOrange = Color(0xFFFFC000)
val ColorCyan = Color.Cyan
val ColorBeige = Color(0xFFF5F5DC)
val ColorGray = Color(0xFFE0E0E0)

@Composable
fun ExcelTableScreen(viewModel: TradeViewModel, onOpenSettings: () -> Unit, onOpenNotifications: () -> Unit, onOpenChart: (String, String) -> Unit) {
    val groupedSymbols by viewModel.groupedSymbols.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().background(Color.Black).padding(4.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("ترید کاری بصری هست باید از چشمات مراقبت کنی (تاگفار بازی از بیش بااینده کنترل روان و سرمایه و تکنیکال فنی)", color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Trade Assistant", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    IconButton(onClick = onOpenNotifications, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.Notifications, "Notifications", tint = Color.White) }
                    IconButton(onClick = onOpenSettings, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.Settings, "Settings", tint = Color.White) }
                }
            }
        }
        if (showAddDialog) AddSymbolDialog(onDismiss = { showAddDialog = false }, onAdd = { viewModel.addSymbol(it); showAddDialog = false })
        Box(Modifier.fillMaxSize().pointerInput(Unit) {
            detectTransformGestures { _, pan, zoom, _ -> scale = (scale * zoom).coerceIn(0.5f, 2f); offset += pan }
        }.graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y)) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
                    Column {
                        TableHeader()
                        LazyColumn {
                            items(groupedSymbols.entries.toList()) { (symbol, rows) ->
                                SymbolRow(symbol, rows, { viewModel.updateRow(it) }, { viewModel.deleteSymbol(symbol) }, onOpenChart)
                            }
                            item {
                                Row {
                                    Box(Modifier.width(W_Timeframe + W_Symbol + W_Check * 2 + W_Date + W_Alarm * 5 + W_Date + W_Alarm * 4).height(40.dp).border(1.dp, BorderGray))
                                    Box(Modifier.width(W_Alarm).height(40.dp).border(1.dp, BorderGray), contentAlignment = Alignment.Center) {
                                        Box(Modifier.size(24.dp).background(Color(0xFF4CAF50), CircleShape).clickable { showAddDialog = true }, contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Add, "Add", tint = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val HEADER_LEFT_HEIGHT = 140

@Composable
fun TableHeader() {
    val leftHeight = HEADER_LEFT_HEIGHT.dp
    Row {
        Column {
            HeaderCell("Symbols", W_Timeframe + W_Symbol, leftHeight, ColorGray)
            HeaderCell("Default Charts", W_Check, leftHeight, ColorGray)
            HeaderCell("Chosen Charts", W_Check, leftHeight, ColorGray)
        }
        Column {
            Row {
                HeaderCell("", W_Date, 48.dp, Color.White)
                HeaderCell("Eye Care", W_Alarm * 5 + W_Date, 48.dp, ColorEyeCare)
                HeaderCell("Regular Checks", W_Alarm * 2, 48.dp, ColorBeige)
                HeaderCell("Release?", W_Alarm, 48.dp, ColorCyan)
                HeaderCell("Stare to Monitor / Stick to Chair", W_Alarm * 2, 48.dp, ColorRed)
            }
            Row {
                HeaderCell("First check", W_Date, 30.dp, ColorNews)
                HeaderCell("Alarms", W_Alarm * 5 + W_Date, 30.dp, ColorEyeCare)
                HeaderCell("News", W_Alarm, 30.dp, ColorNews)
                HeaderCell("", W_Alarm, 30.dp, Color.White)
                HeaderCell("Over checks & Over trades", W_Alarm * 2, 30.dp, ColorOrange)
            }
            Row {
                HeaderCell("", W_Date, 30.dp, Color.White)
                HeaderCell("(Place)", W_Alarm, 30.dp, ColorEyeCare)
                HeaderCell("(Indicator)", W_Alarm * 4, 30.dp, ColorEyeCare)
                HeaderCell("(Time)", W_Date, 30.dp, ColorEyeCare)
                HeaderCell("Numbers", W_Alarm, 30.dp, ColorGray)
                HeaderCell("", W_Alarm, 30.dp, Color.White)
                HeaderCell("Times", W_Alarm, 30.dp, ColorOrange)
                HeaderCell("Numbers", W_Alarm, 30.dp, ColorOrange)
            }
            Row {
                HeaderCell("", W_Date, 32.dp, Color.White)
                HeaderCell("Price", W_Alarm, 32.dp, ColorGray)
                HeaderCell("RSI", W_Alarm, 32.dp, ColorGray)
                HeaderCell("Stoch", W_Alarm, 32.dp, ColorGray)
                HeaderCell("MACD", W_Alarm, 32.dp, ColorGray)
                HeaderCell("Momentum", W_Alarm, 32.dp, ColorGray)
                HeaderCell("Next Check", W_Date, 32.dp, ColorGray)
                HeaderCell("", W_Alarm, 32.dp, ColorWhite)
                HeaderCell("", W_Alarm, 32.dp, ColorWhite)
                HeaderCell("", W_Alarm, 32.dp, ColorWhite)
                HeaderCell("", W_Alarm, 32.dp, ColorWhite)
            }
        }
    }
}

@Composable
private fun HeaderCell(text: String, width: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp, color: Color) {
    Box(Modifier.width(width).height(height).background(color).border(1.dp, BorderGray).padding(horizontal = 3.dp), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
    }
}

@Composable
fun SymbolRow(symbol: String, rows: List<ChartRowEntity>, onUpdate: (ChartRowEntity) -> Unit, onDelete: () -> Unit, onOpenChart: (String, String) -> Unit) {
    Row {
        Column { rows.forEach { row -> Box(Modifier.width(W_Timeframe).height(40.dp).border(1.dp, BorderGray), contentAlignment = Alignment.Center) { Text(row.timeframe, fontSize = 10.sp, fontWeight = FontWeight.Bold) } } }
        Box(Modifier.width(W_Symbol).height(200.dp).border(1.dp, BorderGray), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
                Text(symbol, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Df", color = Color.Blue, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onOpenChart(symbol, "Df") })
                    Text("Ch", color = Color.Blue, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onOpenChart(symbol, "Ch") })
                }
                Box(Modifier.size(20.dp).clip(CircleShape).background(Color.Red).clickable { onDelete() }, contentAlignment = Alignment.Center) { Icon(Icons.Default.Delete, "Delete", tint = Color.White, modifier = Modifier.size(14.dp)) }
            }
        }
        Column { rows.forEach { CellCheckbox(it.isDefault, W_Check) { onUpdate(it.copy(isDefault = it)) } } }
        Column { rows.forEach { CellCheckbox(it.isChosen, W_Check) { onUpdate(it.copy(isChosen = it)) } } }
        Column { rows.forEach { row -> CellDate(row.firstCheckDate, row.firstCheckTime, W_Date) { d, t -> onUpdate(row.copy(firstCheckDate = d, firstCheckTime = t)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmPrice, W_Alarm) { onUpdate(row.copy(alarmPrice = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmRsi, W_Alarm) { onUpdate(row.copy(alarmRsi = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmStoch, W_Alarm) { onUpdate(row.copy(alarmStoch = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmMacd, W_Alarm) { onUpdate(row.copy(alarmMacd = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmMom, W_Alarm) { onUpdate(row.copy(alarmMom = it)) } } }
        Column { rows.forEach { row -> CellDate(row.nextCheckDate, row.nextCheckTime, W_Date) { d, t -> onUpdate(row.copy(nextCheckDate = d, nextCheckTime = t)) } } }
        Column { rows.forEach { row -> CellEditable(row.numbers, W_Alarm) { onUpdate(row.copy(numbers = it)) } } }
        Column { rows.forEach { Box(Modifier.width(W_Alarm).height(40.dp).border(1.dp, BorderGray)) } }
        Column { rows.forEach { row -> CellDate(row.timesDate, row.timesTime, W_Alarm) { d, t -> onUpdate(row.copy(timesDate = d, timesTime = t)) } } }
        Column { rows.forEach { row -> CellEditable(row.periods, W_Alarm) { onUpdate(row.copy(periods = it)) } } }
    }
}

@Composable
fun CellCheckbox(checked: Boolean, width: androidx.compose.ui.unit.Dp, onChange: (Boolean) -> Unit) {
    Box(Modifier.width(width).height(40.dp).border(1.dp, BorderGray).clickable { onChange(!checked) }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(18.dp).border(1.dp, Color.Gray).background(if (checked) Color(0xFF2196F3) else Color.Transparent), contentAlignment = Alignment.Center) { if (checked) Text("✓", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun CellEditable(value: String, width: androidx.compose.ui.unit.Dp, onChange: (String) -> Unit) {
    var txt by remember(value) { mutableStateOf(value) }
    Box(Modifier.width(width).height(40.dp).border(1.dp, BorderGray), contentAlignment = Alignment.Center) {
        BasicTextField(txt, { txt = it; onChange(it) }, textStyle = TextStyle(fontSize = 10.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth().padding(2.dp), singleLine = true)
    }
}

@Composable
fun CellDate(date: String, time: String, width: androidx.compose.ui.unit.Dp, onChange: (String, String) -> Unit) {
    var d by remember(date) { mutableStateOf(date) }
    var t by remember(time) { mutableStateOf(time) }
    Column(Modifier.width(width).height(40.dp).border(1.dp, BorderGray), verticalArrangement = Arrangement.Center) {
        BasicTextField(d, { d = it; onChange(d, t) }, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth().padding(top = 2.dp), singleLine = true)
        Divider(color = BorderGray, thickness = 0.5.dp)
        BasicTextField(t, { t = it; onChange(d, t) }, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp), singleLine = true)
    }
}

@Composable
fun NotificationsScreen(viewModel: TradeViewModel, onBack: () -> Unit, onOpenChart: (String, String) -> Unit) {
    val notifications by viewModel.notifications.collectAsState()
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(50.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
            Text("Notifications", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        LazyColumn { items(notifications) { notif ->
            ListItem(headlineContent = { Text("${notif.symbol} - ${notif.timeframe}") }, supportingContent = { Text("Alarm: ${notif.alarmName}") }, modifier = Modifier.clickable { onOpenChart(notif.symbol, notif.timeframe) })
            Divider()
        } }
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("trade_app_settings", Context.MODE_PRIVATE) }
    var rsi by remember { mutableStateOf(prefs.getString("rsi_period", "3") ?: "3") }
    var stochK by remember { mutableStateOf(prefs.getString("stoch_k", "5") ?: "5") }
    var stochD by remember { mutableStateOf(prefs.getString("stoch_d", "3") ?: "3") }
    var mom by remember { mutableStateOf(prefs.getString("mom_period", "3") ?: "3") }
    var macdFast by remember { mutableStateOf(prefs.getString("macd_fast", "12") ?: "12") }
    var macdSlow by remember { mutableStateOf(prefs.getString("macd_slow", "26") ?: "26") }
    var macdSignal by remember { mutableStateOf(prefs.getString("macd_signal", "9") ?: "9") }
    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }; Text("Settings", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(16.dp)); Text("Indicator Periods", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Blue)
        Spacer(Modifier.height(8.dp)); Row { SettingInput("RSI", rsi, Modifier.weight(1f)) { rsi = it }; Spacer(Modifier.width(8.dp)); SettingInput("Mom", mom, Modifier.weight(1f)) { mom = it } }
        Spacer(Modifier.height(8.dp)); Row { SettingInput("Stoch K", stochK, Modifier.weight(1f)) { stochK = it }; Spacer(Modifier.width(8.dp)); SettingInput("Stoch D", stochD, Modifier.weight(1f)) { stochD = it } }
        Spacer(Modifier.height(8.dp)); Row { SettingInput("MACD Fast", macdFast, Modifier.weight(1f)) { macdFast = it }; Spacer(Modifier.width(8.dp)); SettingInput("MACD Slow", macdSlow, Modifier.weight(1f)) { macdSlow = it }; Spacer(Modifier.width(8.dp)); SettingInput("Signal", macdSignal, Modifier.weight(1f)) { macdSignal = it } }
        Spacer(Modifier.height(32.dp))
        Button(onClick = { prefs.edit().putString("rsi_period", rsi).putString("stoch_k", stochK).putString("stoch_d", stochD).putString("mom_period", mom).putString("macd_fast", macdFast).putString("macd_slow", macdSlow).putString("macd_signal", macdSignal).apply(); onBack() }, Modifier.fillMaxWidth().height(50.dp)) { Text("Save Settings", fontSize = 16.sp) }
    }
}

@Composable
fun SettingInput(label: String, value: String, modifier: Modifier = Modifier, onValueChange: (String) -> Unit) {
    OutlinedTextField(value, onValueChange, label = { Text(label, fontSize = 10.sp) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = modifier, singleLine = true)
}

@Composable
fun AddSymbolDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) { if (query.isBlank()) allAvailableSymbols.take(20) else allAvailableSymbols.filter { it.contains(query.uppercase()) } }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Add Symbol") }, text = {
        Column {
            OutlinedTextField(query, { query = it }, label = { Text("Search (BTC, EUR)") }, singleLine = true)
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.heightIn(max = 200.dp)) { items(filtered) { symbol ->
                Text(symbol, Modifier.fillMaxWidth().clickable { onAdd(symbol) }.padding(12.dp), fontSize = 14.sp)
                Divider(color = Color.LightGray, thickness = 0.5.dp)
            } }
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable
fun SymbolChartScreen(viewModel: TradeViewModel, symbol: String, filterType: String, onBack: () -> Unit) {
    val grouped by viewModel.groupedSymbols.collectAsState()
    val rows = grouped[symbol] ?: emptyList()
    val timeframes = remember(rows, filterType) { when (filterType) {
        "Df" -> rows.filter { it.isChosen && it.hasTriggeredAlarm }.map { it.timeframe }
        "Ch" -> rows.filter { it.isChosen }.map { it.timeframe }
        else -> listOf(filterType)
    } }
    var data by remember { mutableStateOf<Map<String, List<Candle>>>(emptyMap()) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(symbol, timeframes) {
        loading = true
        val result = mutableMapOf<String, List<Candle>>()
        for (tf in timeframes) { val candles = DataFetcher.fetchCandles(symbol, tf.lowercase()); if (candles.isNotEmpty()) result[tf] = candles }
        data = result; loading = false
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(50.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }; Text("$symbol Charts ($filterType)", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        Divider(color = Color.LightGray, thickness = 1.dp)
        if (loading) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        else if (timeframes.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No charts available for this filter.", color = Color.Gray) }
        else LazyColumn(Modifier.fillMaxSize().padding(8.dp)) {
            items(timeframes) { tf ->
                val candles = data[tf]
                if (candles == null) Text("No data for $tf", color = Color.Red, modifier = Modifier.padding(vertical = 8.dp))
                else {
                    Text(tf, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
                    AndroidView(factory = { context -> CandleStickChart(context).apply { description.isEnabled = false; setDrawGridBackground(false); xAxis.position = XAxis.XAxisPosition.BOTTOM; axisRight.isEnabled = false } }, update = { chart ->
                        val entries = candles.mapIndexed { index, candle -> CandleEntry(index.toFloat(), candle.high.toFloat(), candle.low.toFloat(), candle.open.toFloat(), candle.close.toFloat()) }
                        val set = CandleDataSet(entries, "$symbol $tf").apply {
                            color = Color.DarkGray.hashCode(); shadowColor = Color.Gray.hashCode(); decreasingColor = Color.Red.hashCode(); increasingColor = Color.Green.hashCode()
                            decreasingPaintStyle = CandleDataSet.PaintStyle.FILL; increasingPaintStyle = CandleDataSet.PaintStyle.FILL; neutralColor = Color.Blue.hashCode(); setDrawValues(false)
                        }
                        chart.data = CandleData(set); chart.invalidate()
                    }, modifier = Modifier.fillMaxWidth().height(250.dp))
                }
            }
        }
    }
}
