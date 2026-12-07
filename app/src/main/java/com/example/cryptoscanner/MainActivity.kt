package com.example.cryptoscanner

import android.content.Context
import android.graphics.Paint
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
import androidx.compose.ui.text.style.TextOverflow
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
                val viewModel: TradeViewModel = viewModel(factory = TradeViewModelFactory(db.chartRowDao(), db.notificationDao(), applicationContext))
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
                        text = { Text("Do you want to update the First Check time for all symbols to now?") },
                        confirmButton = { TextButton(onClick = { viewModel.checkAndInsertDefaults(true); showFirstCheckDialog = false }) { Text("Yes") } },
                        dismissButton = { TextButton(onClick = { viewModel.checkAndInsertDefaults(false); showFirstCheckDialog = false }) { Text("No") } }
                    )
                }
                Surface(Modifier.fillMaxSize(), color = Color.White) {
                    when {
                        showSettings -> SettingsScreen(onBack = { showSettings = false })
                        showNotificationsScreen -> NotificationsScreen(viewModel, onBack = { showNotificationsScreen = false }, onOpenChart = { sym, tf ->
                            selectedSymbol = sym; chartFilter = tf; showNotificationsScreen = false; showChartsScreen = true
                        })
                        showChartsScreen -> SymbolChartScreen(viewModel, selectedSymbol, chartFilter, onBack = { showChartsScreen = false })
                        else -> ExcelTableScreen(viewModel, onOpenSettings = { showSettings = true }, onOpenNotifications = { showNotificationsScreen = true }, onOpenChart = { symbol, filter ->
                            selectedSymbol = symbol; chartFilter = filter; showChartsScreen = true
                        })
                    }
                }
            }
        }
    }
}

val allAvailableSymbols = listOf("EURUSD", "GBPUSD", "USDJPY", "XAUUSD", "US30", "BTCUSDT", "ETHUSDT", "SOLUSDT")

// Header and data use the same fixed widths to keep every group and sub-column aligned.
private val W_Symbol = 72.dp
private val W_Timeframe = 52.dp
private val W_Check = 40.dp
private val W_Date = 76.dp
private val W_Alarm = 50.dp
private val W_Regular = 92.dp
private val W_OverChild = 64.dp
private val ROW_HEIGHT = 40.dp
private val HEADER_HEIGHT = 100.dp
private val BorderGray = Color(0xFFB8B8B8)

@Composable
fun ExcelTableScreen(viewModel: TradeViewModel, onOpenSettings: () -> Unit, onOpenNotifications: () -> Unit, onOpenChart: (String, String) -> Unit) {
    val groupedSymbols by viewModel.groupedSymbols.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(50.dp).background(Color(0xFFF4F5F7)).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Trade App", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF17212B))
            Row {
                IconButton(onClick = onOpenNotifications) { Icon(Icons.Default.Notifications, contentDescription = "Notifications") }
                IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, contentDescription = "Settings") }
            }
        }
        if (showAddDialog) AddSymbolDialog(onDismiss = { showAddDialog = false }, onAdd = { sym -> viewModel.addSymbol(sym); showAddDialog = false })
        Box(Modifier.fillMaxSize().pointerInput(Unit) {
            detectTransformGestures { _, pan, zoom, _ ->
                scale = (scale * zoom).coerceIn(0.75f, 1.6f)
                offset += pan
            }
        }) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(Modifier.fillMaxSize().graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y).horizontalScroll(rememberScrollState())) {
                    Column {
                        TableHeader()
                        LazyColumn {
                            items(groupedSymbols.entries.toList(), key = { it.key }) { (symbol, rows) ->
                                SymbolRow(symbol, rows, onUpdate = viewModel::updateRow, onDelete = { viewModel.deleteSymbol(symbol) }, onOpenChart = onOpenChart)
                                HorizontalDivider(color = Color(0xFF303030), thickness = 1.dp)
                            }
                            item {
                                Row {
                                    Box(Modifier.width(W_Symbol).height(44.dp).border(0.5.dp, BorderGray))
                                    Box(Modifier.width(W_Timeframe).height(44.dp).border(0.5.dp, BorderGray))
                                    Box(Modifier.width(W_Check * 2).height(44.dp).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
                                        Box(Modifier.size(26.dp).clip(CircleShape).background(Color(0xFF168A45)).clickable { showAddDialog = true }, contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Add, contentDescription = "Add symbol", tint = Color.White, modifier = Modifier.size(19.dp))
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

@Composable
fun TableHeader() {
    val eyeCareWidth = W_Date * 2 + W_Alarm * 5 + W_Regular
    val overChecksWidth = W_OverChild * 2
    Row(Modifier.height(HEADER_HEIGHT).background(Color(0xFFE7E9ED))) {
        HeaderCell("Symbols", W_Symbol, HEADER_HEIGHT, Color(0xFFD8D8D8))
        HeaderCell("Timeframe", W_Timeframe, HEADER_HEIGHT, Color(0xFFD8D8D8))
        HeaderCell("Default Charts", W_Check, HEADER_HEIGHT, Color(0xFFD8D8D8))
        HeaderCell("Chosen Charts", W_Check, HEADER_HEIGHT, Color(0xFFD8D8D8))
        Column {
            Row(Modifier.height(25.dp)) {
                HeaderCell("Eye Care", eyeCareWidth, 25.dp, Color(0xFF08B320))
                HeaderCell("Stare to Monitor Stick to Chart", overChecksWidth, 25.dp, Color(0xFFFF3030))
            }
            Row(Modifier.height(75.dp)) {
                HeaderCell("First check", W_Date, 75.dp, Color(0xFFFFF0C9))
                Column {
                    HeaderCell("Next Check", W_Date, 25.dp, Color(0xFFFFF0C9))
                    HeaderCell("Date / Time", W_Date, 25.dp, Color(0xFFE2E5EA))
                    HeaderCell("Next Check", W_Date, 25.dp, Color(0xFFD9E2F3))
                }
                Column {
                    HeaderCell("ALARM", W_Alarm * 5, 25.dp, Color(0xFF00D875))
                    Row {
                        HeaderCell("Price", W_Alarm, 25.dp, Color(0xFF00D875))
                        HeaderCell("Indicator", W_Alarm * 4, 25.dp, Color(0xFF00D875))
                    }
                    Row {
                        HeaderCell("Price", W_Alarm, 25.dp, Color(0xFFD9E2F3))
                        listOf("RSI", "Stoch", "MACD", "Momentum").forEach { HeaderCell(it, W_Alarm, 25.dp, Color(0xFFD9E2F3)) }
                    }
                }
                Column {
                    HeaderCell("Regular Checks", W_Regular, 50.dp, Color(0xFFFFF0C9))
                    HeaderCell("Numbers", W_Regular, 25.dp, Color(0xFFFFD986))
                }
                Column {
                    HeaderCell("Over checks & Over trades", overChecksWidth, 25.dp, Color(0xFFFFB300))
                    Row {
                        HeaderCell("Times", W_OverChild, 25.dp, Color(0xFFFFB300))
                        HeaderCell("Numbers", W_OverChild, 25.dp, Color(0xFFFFB300))
                    }
                    Row {
                        HeaderCell("Times", W_OverChild, 25.dp, Color(0xFFFFD986))
                        HeaderCell("Periods", W_OverChild, 25.dp, Color(0xFFFFD986))
                    }
                }
            }
        }
    }
}

@Composable
fun HeaderCell(text: String, width: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp, bg: Color) {
    Box(Modifier.width(width).height(height).background(bg).border(0.6.dp, Color.Black).padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 8.sp, lineHeight = 9.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun SymbolRow(symbol: String, rows: List<ChartRowEntity>, onUpdate: (ChartRowEntity) -> Unit, onDelete: () -> Unit, onOpenChart: (String, String) -> Unit) {
    val rowHeight = ROW_HEIGHT * rows.size
    Row {
        Box(Modifier.width(W_Symbol).height(rowHeight).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
                Text(symbol, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF132D55), textAlign = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Df", color = Color.Blue, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onOpenChart(symbol, "Df") })
                    Text("Ch", color = Color.Blue, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onOpenChart(symbol, "Ch") })
                }
                Box(Modifier.size(21.dp).clip(CircleShape).background(Color(0xFFD83B3B)).clickable { onDelete() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete $symbol", tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
        }
        Column { rows.forEach { row -> Box(Modifier.width(W_Timeframe).height(ROW_HEIGHT).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) { Text(row.timeframe, fontSize = 10.sp, color = Color(0xFF163E78)) } } }
        Column { rows.forEach { row -> CellCheckbox(row.isDefault, W_Check) { onUpdate(row.copy(isDefault = it)) } } }
        Column { rows.forEach { row -> CellCheckbox(row.isChosen, W_Check) { onUpdate(row.copy(isChosen = it)) } } }
        Column { rows.forEach { row ->
            var d by remember(row.id) { mutableStateOf(row.firstCheckDate) }
            var t by remember(row.id) { mutableStateOf(row.firstCheckTime) }
            Column(Modifier.width(W_Date).height(ROW_HEIGHT).border(0.5.dp, BorderGray).padding(horizontal = 2.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                CompactTextField(d, { d = it; onUpdate(row.copy(firstCheckDate = it)) })
                CompactTextField(t, { t = it; onUpdate(row.copy(firstCheckTime = it)) })
            }
        } }
        Column { rows.forEach { row -> CellDate(row.nextCheckDate, row.nextCheckTime, W_Date) { d, t -> onUpdate(row.copy(nextCheckDate = d, nextCheckTime = t)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmPrice, W_Alarm) { onUpdate(row.copy(alarmPrice = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmRsi, W_Alarm) { onUpdate(row.copy(alarmRsi = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmStoch, W_Alarm) { onUpdate(row.copy(alarmStoch = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmMacd, W_Alarm) { onUpdate(row.copy(alarmMacd = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmMom, W_Alarm) { onUpdate(row.copy(alarmMom = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.numbers, W_Regular) { onUpdate(row.copy(numbers = it)) } } }
        Column { rows.forEach { row -> CellDate(row.timesDate, row.timesTime, W_OverChild) { d, t -> onUpdate(row.copy(timesDate = d, timesTime = t)) } } }
        Column { rows.forEach { row -> CellEditable(row.periods, W_OverChild) { onUpdate(row.copy(periods = it)) } } }
    }
}

@Composable
private fun CompactTextField(value: String, onChange: (String) -> Unit) {
    BasicTextField(value = value, onValueChange = onChange, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth())
}

@Composable
fun CellCheckbox(checked: Boolean, width: androidx.compose.ui.unit.Dp, onChange: (Boolean) -> Unit) {
    Box(Modifier.width(width).height(ROW_HEIGHT).border(0.5.dp, BorderGray).clickable { onChange(!checked) }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(17.dp).border(1.dp, Color.Gray).background(if (checked) Color(0xFF2196F3) else Color.Transparent), contentAlignment = Alignment.Center) {
            if (checked) Text("✓", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun CellEditable(value: String, width: androidx.compose.ui.unit.Dp, onChange: (String) -> Unit) {
    var txt by remember(value) { mutableStateOf(value) }
    Box(Modifier.width(width).height(ROW_HEIGHT).border(0.5.dp, BorderGray).padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
        BasicTextField(txt, onValueChange = { txt = it; onChange(it) }, textStyle = TextStyle(fontSize = 9.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun CellDate(date: String, time: String, width: androidx.compose.ui.unit.Dp, onChange: (String, String) -> Unit) {
    var d by remember(date) { mutableStateOf(date) }
    var t by remember(time) { mutableStateOf(time) }
    Column(Modifier.width(width).height(ROW_HEIGHT).border(0.5.dp, BorderGray).padding(horizontal = 2.dp), verticalArrangement = Arrangement.Center) {
        CompactTextField(d) { d = it; onChange(d, t) }
        CompactTextField(t) { t = it; onChange(d, t) }
    }
}

@Composable
fun NotificationsScreen(viewModel: TradeViewModel, onBack: () -> Unit, onOpenChart: (String, String) -> Unit) {
    val notifications by viewModel.notifications.collectAsState()
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(50.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
            Text("Notifications", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        LazyColumn {
            items(notifications) { notif ->
                ListItem(headlineContent = { Text("${notif.symbol} - ${notif.timeframe}") }, supportingContent = { Text("Alarm: ${notif.alarmName}") }, modifier = Modifier.clickable { onOpenChart(notif.symbol, notif.timeframe) })
                HorizontalDivider()
            }
        }
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("trade_app_settings", Context.MODE_PRIVATE) }
    var rsiPeriod by remember { mutableStateOf(prefs.getString("rsi_period", "3") ?: "3") }
    var stochK by remember { mutableStateOf(prefs.getString("stoch_k", "5") ?: "5") }
    var stochD by remember { mutableStateOf(prefs.getString("stoch_d", "3") ?: "3") }
    var momPeriod by remember { mutableStateOf(prefs.getString("mom_period", "3") ?: "3") }
    var macdFast by remember { mutableStateOf(prefs.getString("macd_fast", "12") ?: "12") }
    var macdSlow by remember { mutableStateOf(prefs.getString("macd_slow", "26") ?: "26") }
    var macdSignal by remember { mutableStateOf(prefs.getString("macd_signal", "9") ?: "9") }
    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
            Text("Settings", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(16.dp)); Text("Indicator Periods", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Blue); Spacer(Modifier.height(8.dp))
        Row { SettingInput("RSI", rsiPeriod, Modifier.weight(1f)) { rsiPeriod = it }; Spacer(Modifier.width(8.dp)); SettingInput("Mom", momPeriod, Modifier.weight(1f)) { momPeriod = it } }
        Spacer(Modifier.height(8.dp))
        Row { SettingInput("Stoch K", stochK, Modifier.weight(1f)) { stochK = it }; Spacer(Modifier.width(8.dp)); SettingInput("Stoch D", stochD, Modifier.weight(1f)) { stochD = it } }
        Spacer(Modifier.height(8.dp))
        Row { SettingInput("MACD Fast", macdFast, Modifier.weight(1f)) { macdFast = it }; Spacer(Modifier.width(8.dp)); SettingInput("MACD Slow", macdSlow, Modifier.weight(1f)) { macdSlow = it }; Spacer(Modifier.width(8.dp)); SettingInput("Signal", macdSignal, Modifier.weight(1f)) { macdSignal = it } }
        Spacer(Modifier.height(32.dp))
        Button(onClick = {
            prefs.edit().putString("rsi_period", rsiPeriod).putString("stoch_k", stochK).putString("stoch_d", stochD).putString("mom_period", momPeriod).putString("macd_fast", macdFast).putString("macd_slow", macdSlow).putString("macd_signal", macdSignal).apply()
            onBack()
        }, Modifier.fillMaxWidth().height(50.dp)) { Text("Save Settings", fontSize = 16.sp) }
    }
}

@Composable
fun SettingInput(label: String, value: String, modifier: Modifier = Modifier, onValueChange: (String) -> Unit) {
    OutlinedTextField(value, onValueChange, label = { Text(label, fontSize = 10.sp) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = modifier, singleLine = true)
}

@Composable
fun AddSymbolDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredList = remember(searchQuery) { if (searchQuery.isBlank()) allAvailableSymbols.take(20) else allAvailableSymbols.filter { it.contains(searchQuery.uppercase()) } }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Add Symbol") }, text = {
        Column {
            OutlinedTextField(searchQuery, { searchQuery = it }, label = { Text("Search (BTC, EUR)") }, singleLine = true)
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.heightIn(max = 200.dp)) {
                items(filteredList) { symbol ->
                    Text(symbol, Modifier.fillMaxWidth().clickable { onAdd(symbol) }.padding(12.dp), fontSize = 14.sp)
                    HorizontalDivider(color = Color.LightGray, thickness = 0.5.dp)
                }
            }
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable
fun SymbolChartScreen(viewModel: TradeViewModel, symbol: String, filterType: String, onBack: () -> Unit) {
    val groupedSymbols by viewModel.groupedSymbols.collectAsState()
    val rowsForSymbol = groupedSymbols[symbol] ?: emptyList()
    val timeframesToShow = remember(rowsForSymbol, filterType) {
        when (filterType) {
            "Df" -> rowsForSymbol.filter { it.isChosen && it.hasTriggeredAlarm }.map { it.timeframe }
            "Ch" -> rowsForSymbol.filter { it.isChosen }.map { it.timeframe }
            else -> listOf(filterType)
        }
    }
    var chartsData by remember { mutableStateOf<Map<String, List<Candle>>>(emptyMap()) }
    var isLoading by remember { mutableStateOf(true) }
    LaunchedEffect(symbol, timeframesToShow) {
        isLoading = true
        val data = mutableMapOf<String, List<Candle>>()
        for (tf in timeframesToShow) {
            val candles = DataFetcher.fetchCandles(symbol, tf.lowercase())
            if (candles.isNotEmpty()) data[tf] = candles
        }
        chartsData = data
        isLoading = false
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(50.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
            Text("$symbol Charts ($filterType)", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        HorizontalDivider(color = Color.LightGray, thickness = 1.dp)
        if (isLoading) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        else if (timeframesToShow.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No charts available for this filter.", color = Color.Gray) }
        else LazyColumn(Modifier.fillMaxSize().padding(8.dp)) {
            items(timeframesToShow) { tf ->
                val candles = chartsData[tf]
                if (candles != null) {
                    Text(tf, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
                    AndroidView(factory = { context -> CandleStickChart(context).apply {
                        description.isEnabled = false; setDrawGridBackground(false); xAxis.position = XAxis.XAxisPosition.BOTTOM; axisRight.isEnabled = false
                    } }, update = { chart ->
                        val entries = candles.mapIndexed { index, candle -> CandleEntry(index.toFloat(), candle.high.toFloat(), candle.low.toFloat(), candle.open.toFloat(), candle.close.toFloat()) }
                        val dataSet = CandleDataSet(entries, "$symbol $tf").apply {
                            color = android.graphics.Color.DKGRAY; shadowColor = android.graphics.Color.GRAY
                            decreasingColor = android.graphics.Color.RED; increasingColor = android.graphics.Color.GREEN
                            decreasingPaintStyle = Paint.Style.FILL; increasingPaintStyle = Paint.Style.FILL
                            neutralColor = android.graphics.Color.BLUE; setDrawValues(false)
                        }
                        chart.data = CandleData(dataSet); chart.invalidate()
                    }, modifier = Modifier.fillMaxWidth().height(250.dp))
                } else Text("No data for $tf", color = Color.Red, modifier = Modifier.padding(vertical = 8.dp))
            }
        }
    }
}
