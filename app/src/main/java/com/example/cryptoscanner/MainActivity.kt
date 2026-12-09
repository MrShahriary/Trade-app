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
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = AppDatabase.getDatabase(applicationContext)
        setContent {
            MaterialTheme {
                val vm: TradeViewModel = viewModel(factory = TradeViewModelFactory(db.chartRowDao(), db.notificationDao(), applicationContext))
                var settings by remember { mutableStateOf(false) }
                var charts by remember { mutableStateOf(false) }
                var selected by remember { mutableStateOf("") }
                var filter by remember { mutableStateOf("Df") }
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
                        charts -> SymbolChartScreen(vm, selected, filter) { charts = false }
                        else -> ExcelTableScreen(vm, { settings = true }) { symbol, type -> selected = symbol; filter = type; charts = true }
                    }
                }
            }
        }
    }
}

val allAvailableSymbols = listOf("EURUSD", "GBPUSD", "USDJPY", "XAUUSD", "US30", "BTCUSDT", "ETHUSDT", "SOLUSDT")
// Column widths follow the reference table; the full table remains horizontally scrollable.
val W_Timeframe = 77.dp
val W_Symbol = 77.dp
val W_Check = 77.dp
val W_Date = 90.dp
val W_Alarm = 65.dp
val W_Momentum = 105.dp
val W_NextCheck = 116.dp
val W_Regular = 83.dp
val W_Release = 85.dp
val W_Over = 83.dp
val BorderGray = Color.Black
val ColorEyeCare = Color(0xFF00A000)
val ColorAlarms = Color(0xFF00D060)
val ColorNews = Color.Yellow
val ColorRed = Color.Red
val ColorOrange = Color(0xFFFFC000)
val ColorCyan = Color.Cyan
val ColorBeige = Color(0xFFFFF2CC)
val ColorGray = Color(0xFFE0E0E0)

@Composable
fun ExcelTableScreen(viewModel: TradeViewModel, onOpenSettings: () -> Unit, onOpenChart: (String, String) -> Unit) {
    val groupedSymbols by viewModel.groupedSymbols.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().background(Color.Black).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("تريد کاری بصری هست باید از چشمانت مراقبت کنی (کنترل روان و سرمایه و تکنیکال)", color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Trade Assistant", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = onOpenSettings, modifier = Modifier.size(24.dp)) { Icon(Icons.Default.Settings, "Settings", tint = Color.White) }
            }
        }
        if (showAddDialog) AddSymbolDialog({ showAddDialog = false }) { viewModel.addSymbol(it); showAddDialog = false }
        Box(Modifier.fillMaxSize().pointerInput(Unit) {
            detectTransformGestures { _, pan, zoom, _ -> scale = (scale * zoom).coerceIn(0.5f, 2f); offset += pan }
        }.graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y)) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
                    ComplexTableHeader()
                    LazyColumn {
                        items(groupedSymbols.entries.toList()) { (symbol, rows) ->
                            SymbolRow(symbol, rows, { viewModel.updateRow(it) }, { viewModel.deleteSymbol(symbol) }, onOpenChart)
                        }
                        item {
                            Row {
                                repeat(3) { Box(Modifier.width(W_Timeframe).height(40.dp).border(1.dp, BorderGray)) }
                                repeat(11) { Box(Modifier.width(if (it == 0) W_Date else W_Alarm).height(40.dp).border(1.dp, BorderGray)) }
                                Box(Modifier.width(W_Over).height(40.dp).border(1.dp, BorderGray), contentAlignment = Alignment.Center) {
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

@Composable
fun ComplexTableHeader() {
    val eyeWidth = W_Date + W_Alarm * 4 + W_Momentum + W_NextCheck + W_Regular + W_Release
    Row {
        Column {
            HeaderCell("Symbols", W_Timeframe, ColorGray, 4)
            HeaderCell("Default\nCharts", W_Symbol, ColorGray, 4)
            HeaderCell("Chosen\nCharts", W_Check, ColorGray, 4)
        }
        Column {
            Row(Modifier.height(25.dp)) {
                HeaderCell("Eye Care", eyeWidth, ColorEyeCare)
                HeaderCell("Over checks\n&\nOver trades", W_Over * 2, ColorRed)
            }
            Row(Modifier.height(25.dp)) {
                HeaderCell("Firs check", W_Date, ColorNews, 3)
                HeaderCell("Alarms", W_Alarm * 4 + W_Momentum + W_NextCheck, ColorAlarms)
                HeaderCell("Regular\nChecks", W_Regular, ColorBeige, 2)
                HeaderCell("Release?", W_Release, ColorCyan, 3)
                HeaderCell("Over checks\n&\nOver trades", W_Over * 2, ColorOrange, 2)
            }
            Row(Modifier.height(25.dp)) {
                HeaderCell("(Place)", W_Alarm, ColorAlarms)
                HeaderCell("(Indicator)", W_Alarm * 3 + W_Momentum, ColorAlarms)
                HeaderCell("(Time)", W_NextCheck, ColorAlarms)
                HeaderCell("Numbers", W_Regular, ColorBeige)
            }
            Row(Modifier.height(25.dp)) {
                HeaderCell("Price", W_Alarm, ColorGray)
                HeaderCell("RSI", W_Alarm, ColorGray)
                HeaderCell("Stoch", W_Alarm, ColorGray)
                HeaderCell("MACD", W_Alarm, ColorGray)
                HeaderCell("Momentum", W_Momentum, ColorGray)
                HeaderCell("Next Check", W_NextCheck, ColorGray)
                HeaderCell("Times", W_Over, ColorOrange)
                HeaderCell("Numbers", W_Over, ColorOrange)
            }
        }
    }
}

@Composable
fun HeaderCell(text: String, width: androidx.compose.ui.unit.Dp, bg: Color, rowSpan: Int = 1) {
    Box(Modifier.width(width).height((25 * rowSpan).dp).background(bg).border(1.dp, BorderGray).padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 14.sp, textAlign = TextAlign.Center, lineHeight = 17.sp, maxLines = 3, softWrap = true)
    }
}

@Composable
fun SymbolRow(symbol: String, rows: List<ChartRowEntity>, onUpdate: (ChartRowEntity) -> Unit, onDelete: () -> Unit, onOpenChart: (String, String) -> Unit) {
    Row {
        Column { rows.forEach { row -> Box(Modifier.width(W_Timeframe).height(40.dp).border(1.dp, BorderGray), contentAlignment = Alignment.Center) { Text(row.timeframe, fontSize = 11.sp, fontWeight = FontWeight.Bold) } } }
        Box(Modifier.width(W_Symbol).height((40 * rows.size).dp).border(1.dp, BorderGray), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
                Text(symbol, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Df", color = Color.Blue, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onOpenChart(symbol, "Df") })
                    Text("Ch", color = Color.Blue, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onOpenChart(symbol, "Ch") })
                }
                Box(Modifier.size(20.dp).clip(CircleShape).background(Color.Red).clickable { onDelete() }, contentAlignment = Alignment.Center) { Icon(Icons.Default.Delete, "Delete", tint = Color.White, modifier = Modifier.size(14.dp)) }
            }
        }
        Column { rows.forEach { row ->
            Row(Modifier.width(W_Check).height(40.dp).border(1.dp, BorderGray), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                TinyCheckbox(row.isDefault) { onUpdate(row.copy(isDefault = it)) }
                TinyCheckbox(row.isChosen) { onUpdate(row.copy(isChosen = it)) }
            }
        } }
        Column { rows.forEach { row -> CellDate(row.firstCheckDate, row.firstCheckTime, W_Date) { d, t -> onUpdate(row.copy(firstCheckDate = d, firstCheckTime = t)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmPrice, W_Alarm) { onUpdate(row.copy(alarmPrice = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmRsi, W_Alarm) { onUpdate(row.copy(alarmRsi = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmStoch, W_Alarm) { onUpdate(row.copy(alarmStoch = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmMacd, W_Alarm) { onUpdate(row.copy(alarmMacd = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmMom, W_Momentum) { onUpdate(row.copy(alarmMom = it)) } } }
        Column { rows.forEach { row -> CellDate(row.nextCheckDate, row.nextCheckTime, W_NextCheck) { d, t -> onUpdate(row.copy(nextCheckDate = d, nextCheckTime = t)) } } }
        Column { rows.forEach { row -> CellEditable(row.numbers, W_Regular) { onUpdate(row.copy(numbers = it)) } } }
        Column { rows.forEach { _ -> Box(Modifier.width(W_Release).height(40.dp).border(1.dp, BorderGray)) } }
        Column { rows.forEach { row -> CellDate(row.timesDate, row.timesTime, W_Over) { d, t -> onUpdate(row.copy(timesDate = d, timesTime = t)) } } }
        Column { rows.forEach { row -> CellEditable(row.periods, W_Over) { onUpdate(row.copy(periods = it)) } } }
    }
}

@Composable
fun TinyCheckbox(checked: Boolean, onChange: (Boolean) -> Unit) {
    Box(Modifier.size(28.dp).clickable { onChange(!checked) }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(16.dp).border(1.dp, Color.Gray).background(if (checked) Color(0xFF2196F3) else Color.Transparent), contentAlignment = Alignment.Center) {
            if (checked) Text("✓", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun CellEditable(value: String, width: androidx.compose.ui.unit.Dp, onChange: (String) -> Unit) {
    var txt by remember { mutableStateOf(value) }
    Box(Modifier.width(width).height(40.dp).border(1.dp, BorderGray), contentAlignment = Alignment.Center) {
        BasicTextField(txt, { txt = it; onChange(it) }, textStyle = TextStyle(fontSize = 10.sp, textAlign = TextAlign.Center, color = Color.Black), singleLine = true, modifier = Modifier.fillMaxWidth().padding(2.dp))
    }
}

@Composable
fun CellDate(date: String, time: String, width: androidx.compose.ui.unit.Dp, onChange: (String, String) -> Unit) {
    var d by remember { mutableStateOf(date) }
    var t by remember { mutableStateOf(time) }
    Column(Modifier.width(width).height(40.dp).border(1.dp, BorderGray), verticalArrangement = Arrangement.Center) {
        BasicTextField(d, { d = it; onChange(d, t) }, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black), singleLine = true, modifier = Modifier.fillMaxWidth())
        BasicTextField(t, { t = it; onChange(d, t) }, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black), singleLine = true, modifier = Modifier.fillMaxWidth())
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
    var signal by remember { mutableStateOf(prefs.getString("macd_signal", "9") ?: "9") }
    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }; Text("Settings", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        Text("Indicator Periods", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Blue)
        SettingInput("RSI", rsi) { rsi = it }; SettingInput("Mom", mom) { mom = it }
        SettingInput("Stoch K", stochK) { stochK = it }; SettingInput("Stoch D", stochD) { stochD = it }
        SettingInput("MACD Fast", macdFast) { macdFast = it }; SettingInput("MACD Slow", macdSlow) { macdSlow = it }; SettingInput("Signal", signal) { signal = it }
        Button(onClick = { prefs.edit().putString("rsi_period", rsi).putString("stoch_k", stochK).putString("stoch_d", stochD).putString("mom_period", mom).putString("macd_fast", macdFast).putString("macd_slow", macdSlow).putString("macd_signal", signal).apply(); onBack() }, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text("Save Settings") }
    }
}

@Composable
fun SettingInput(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(value, onValueChange, label = { Text(label, fontSize = 10.sp) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), singleLine = true)
}

@Composable
fun AddSymbolDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val symbols = remember(query) { if (query.isBlank()) allAvailableSymbols else allAvailableSymbols.filter { it.contains(query.uppercase()) } }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Add Symbol") }, text = {
        Column {
            OutlinedTextField(query, { query = it }, label = { Text("Search (BTC, EUR)") }, singleLine = true)
            LazyColumn(Modifier.heightIn(max = 200.dp)) { items(symbols) { symbol -> Text(symbol, Modifier.fillMaxWidth().clickable { onAdd(symbol) }.padding(12.dp)); HorizontalDivider() } }
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable
fun SymbolChartScreen(viewModel: TradeViewModel, symbol: String, filterType: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }; Text("Charts for $symbol ($filterType)", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        Text("Charts will be rendered here.", Modifier.padding(top = 16.dp))
    }
}
