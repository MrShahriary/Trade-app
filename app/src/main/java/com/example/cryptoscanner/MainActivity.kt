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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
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
                val viewModel: TradeViewModel = viewModel(factory = TradeViewModelFactory(db.chartRowDao()))
                LaunchedEffect(Unit) { viewModel.checkAndInsertDefaults() }
                
                var showSettings by remember { mutableStateOf(false) }
                
                Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
                    if (showSettings) {
                        SettingsScreen(onBack = { showSettings = false })
                    } else {
                        ExcelTableScreen(viewModel, onOpenSettings = { showSettings = true })
                    }
                }
            }
        }
    }
}

val allAvailableSymbols = listOf("EURUSD", "GBPUSD", "USDJPY", "XAUUSD", "US30", "BTCUSDT", "ETHUSDT", "SOLUSDT")
val W_Timeframe = 50.dp
val W_Symbol = 80.dp
val W_Check = 40.dp
val W_Date = 60.dp
val W_Alarm = 50.dp
val BorderGray = Color(0xFFB0B0B0)

@Composable
fun ExcelTableScreen(viewModel: TradeViewModel, onOpenSettings: () -> Unit) {
    val groupedSymbols by viewModel.groupedSymbols.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }

    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(50.dp).background(Color(0xFFF0F0F0)).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Trade App", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.DarkGray)
            }
        }

        if (showAddDialog) {
            AddSymbolDialog(onDismiss = { showAddDialog = false }, onAdd = { sym -> viewModel.addSymbol(sym); showAddDialog = false })
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(0.5f, 3f)
                        offset += pan
                    }
                }
                .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y)
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(modifier = Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
                    Column {
                        TableHeader()
                        LazyColumn {
                            items(groupedSymbols.entries.toList()) { (symbol, rows) ->
                                SymbolRow(symbol, rows, onUpdate = { viewModel.updateRow(it) }, onDelete = { viewModel.deleteSymbol(symbol) })
                                Divider(color = Color.Black, thickness = 1.dp)
                            }
                            item {
                                Row {
                                    Box(Modifier.width(W_Timeframe).height(40.dp).border(0.5.dp, BorderGray))
                                    Box(Modifier.width(W_Symbol).height(40.dp).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
                                        Box(
                                            Modifier.size(24.dp).background(Color(0xFF4CAF50), CircleShape).clickable { showAddDialog = true },
                                            contentAlignment = Alignment.Center
                                        ) { Icon(Icons.Default.Add, contentDescription = "Add", tint = Color.White) }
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
    Column {
        Row(modifier = Modifier.height(25.dp)) {
            HeaderCell("", W_Timeframe)
            HeaderCell("", W_Symbol)
            HeaderCell("", W_Check * 5)
            HeaderCell("", W_Check * 5)
            HeaderCell("Eye Care", W_Date + W_Alarm * 6, bg = Color(0xFF4CAF50))
            HeaderCell("Stare to Monitor...", W_Alarm * 2, bg = Color.Red)
        }
        Row(modifier = Modifier.height(25.dp)) {
            HeaderCell("", W_Timeframe)
            HeaderCell("Symbols", W_Symbol)
            HeaderCell("Default Charts", W_Check * 5)
            HeaderCell("Chosen Charts", W_Check * 5)
            HeaderCell("Firs check", W_Date, bg = Color.Yellow)
            HeaderCell("Next Check", W_Date)
            HeaderCell("ALARM", W_Alarm * 6, bg = Color(0xFF4CAF50))
            HeaderCell("Over checks", W_Alarm, bg = Color(0xFFFFA500))
            HeaderCell("Over trades", W_Alarm, bg = Color(0xFFFFA500))
        }
        Row(modifier = Modifier.height(25.dp)) {
            HeaderCell("", W_Timeframe)
            HeaderCell("", W_Symbol)
            HeaderCell("", W_Check * 5)
            HeaderCell("", W_Check * 5)
            HeaderCell("(Time)", W_Date)
            HeaderCell("(Time)", W_Date)
            HeaderCell("(Price)", W_Alarm)
            HeaderCell("(Indicator)", W_Alarm * 4, bg = Color(0xFF4CAF50))
            HeaderCell("Numbers", W_Alarm)
            HeaderCell("Times", W_Alarm)
        }
        Row(modifier = Modifier.height(25.dp)) {
            HeaderCell("", W_Timeframe)
            HeaderCell("", W_Symbol)
            HeaderCell("", W_Check * 5)
            HeaderCell("", W_Check * 5)
            HeaderCell("Next Check", W_Date)
            HeaderCell("Price", W_Alarm)
            HeaderCell("RSI", W_Alarm)
            HeaderCell("Stoch", W_Alarm)
            HeaderCell("MACD", W_Alarm)
            HeaderCell("Momentum", W_Alarm)
            HeaderCell("Numbers", W_Alarm)
            HeaderCell("Times", W_Alarm)
        }
    }
}

@Composable
fun HeaderCell(text: String, width: androidx.compose.ui.unit.Dp, bg: Color = Color(0xFFE0E0E0)) {
    Box(
        modifier = Modifier.width(width).fillMaxHeight().background(bg).border(0.5.dp, BorderGray),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
    }
}

@Composable
fun SymbolRow(symbol: String, rows: List<ChartRowEntity>, onUpdate: (ChartRowEntity) -> Unit, onDelete: () -> Unit) {
    Row {
        Column {
            rows.forEach { row ->
                Box(Modifier.width(W_Timeframe).height(40.dp).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
                    Text(row.timeframe, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Box(Modifier.width(W_Symbol).height(5 * 40.dp).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(symbol, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Box(Modifier.padding(top = 4.dp).size(20.dp).clip(CircleShape).background(Color.Red).clickable { onDelete() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
        }
        Column { rows.forEach { row -> CellCheckbox(row.isDefault, W_Check) { onUpdate(row.copy(isDefault = it)) } } }
        Column { rows.forEach { row -> CellCheckbox(row.isChosen, W_Check) { onUpdate(row.copy(isChosen = it)) } } }
        Column { rows.forEach { row -> CellDate(row.firstCheckDate, row.firstCheckTime, W_Date) { d, t -> onUpdate(row.copy(firstCheckDate = d, firstCheckTime = t)) } } }
        Column { rows.forEach { row -> CellDate(row.nextCheckDate, row.nextCheckTime, W_Date) { d, t -> onUpdate(row.copy(nextCheckDate = d, nextCheckTime = t)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmPrice, W_Alarm) { onUpdate(row.copy(alarmPrice = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmRsi, W_Alarm) { onUpdate(row.copy(alarmRsi = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmStoch, W_Alarm) { onUpdate(row.copy(alarmStoch = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmMacd, W_Alarm) { onUpdate(row.copy(alarmMacd = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmMom, W_Alarm) { onUpdate(row.copy(alarmMom = it)) } } }
        Column { rows.forEach { row -> CellText(row.overChecksNum.toString(), W_Alarm) } }
        Column { rows.forEach { row -> CellText(row.overChecksTimes, W_Alarm) } }
    }
}

@Composable
fun CellCheckbox(checked: Boolean, width: androidx.compose.ui.unit.Dp, onChange: (Boolean) -> Unit) {
    Box(modifier = Modifier.width(width).height(40.dp).border(0.5.dp, BorderGray).clickable { onChange(!checked) }, contentAlignment = Alignment.Center) {
        Box(modifier = Modifier.size(18.dp).border(1.dp, Color.Gray).background(if (checked) Color(0xFF2196F3) else Color.Transparent), contentAlignment = Alignment.Center) {
            if (checked) Text("✓", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun CellText(text: String, width: androidx.compose.ui.unit.Dp) {
    Box(modifier = Modifier.width(width).height(40.dp).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 10.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun CellEditable(value: String, width: androidx.compose.ui.unit.Dp, onChange: (String) -> Unit) {
    var txt by remember { mutableStateOf(value) }
    Box(modifier = Modifier.width(width).height(40.dp).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
        BasicTextField(value = txt, onValueChange = { txt = it; onChange(it) }, textStyle = TextStyle(fontSize = 10.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth().padding(2.dp))
    }
}

@Composable
fun CellDate(date: String, time: String, width: androidx.compose.ui.unit.Dp, onChange: (String, String) -> Unit) {
    var d by remember { mutableStateOf(date) }
    var t by remember { mutableStateOf(time) }
    Column(modifier = Modifier.width(width).height(40.dp).border(0.5.dp, BorderGray), verticalArrangement = Arrangement.Center) {
        BasicTextField(value = d, onValueChange = { d = it; onChange(d, t) }, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth().padding(top = 2.dp))
        Divider(color = BorderGray, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 4.dp))
        BasicTextField(value = t, onValueChange = { t = it; onChange(d, t) }, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp))
    }
}

// -------------------------------------------------------------------------
// ✨ صفحه تنظیمات کاملاً تعاملی و قابل ویرایش (جدید) ✨
// -------------------------------------------------------------------------
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("trade_app_settings", Context.MODE_PRIVATE) }

    // متغیرهای وضعیت (State) که مقدار اولیه خود را از SharedPreferences می‌خوانند
    var rsiPeriod by remember { mutableStateOf(prefs.getString("rsi_period", "3") ?: "3") }
    var stochK by remember { mutableStateOf(prefs.getString("stoch_k", "5") ?: "5") }
    var stochD by remember { mutableStateOf(prefs.getString("stoch_d", "3") ?: "3") }
    var stochSmooth by remember { mutableStateOf(prefs.getString("stoch_smooth", "3") ?: "3") }
    var momPeriod by remember { mutableStateOf(prefs.getString("mom_period", "3") ?: "3") }
    var macdFast by remember { mutableStateOf(prefs.getString("macd_fast", "12") ?: "12") }
    var macdSlow by remember { mutableStateOf(prefs.getString("macd_slow", "26") ?: "26") }
    var macdSignal by remember { mutableStateOf(prefs.getString("macd_signal", "9") ?: "9") }

    var chartType by remember { mutableStateOf(prefs.getString("chart_type", "Candle") ?: "Candle") }
    var bullColor by remember { mutableStateOf(prefs.getString("bull_color", "Green") ?: "Green") }
    var bearColor by remember { mutableStateOf(prefs.getString("bear_color", "Red") ?: "Red") }
    var renkoBrickSize by remember { mutableStateOf(prefs.getString("renko_size", "0.5") ?: "0.5") }
    var renkoAtr by remember { mutableStateOf(prefs.getString("renko_atr", "14") ?: "14") }
    var renkoReversal by remember { mutableStateOf(prefs.getString("renko_reversal", "2") ?: "2") }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
            Text("Settings", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(16.dp))

        Text("Indicator Periods", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Blue)
        Spacer(modifier = Modifier.height(8.dp))
        
        Row {
            SettingInput("RSI Period", rsiPeriod, Modifier.weight(1f)) { rsiPeriod = it }
            Spacer(Modifier.width(8.dp))
            SettingInput("Mom Period", momPeriod, Modifier.weight(1f)) { momPeriod = it }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row {
            SettingInput("Stoch K", stochK, Modifier.weight(1f)) { stochK = it }
            Spacer(Modifier.width(8.dp))
            SettingInput("Stoch D", stochD, Modifier.weight(1f)) { stochD = it }
            Spacer(Modifier.width(8.dp))
            SettingInput("Stoch Smooth", stochSmooth, Modifier.weight(1f)) { stochSmooth = it }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row {
            SettingInput("MACD Fast", macdFast, Modifier.weight(1f)) { macdFast = it }
            Spacer(Modifier.width(8.dp))
            SettingInput("MACD Slow", macdSlow, Modifier.weight(1f)) { macdSlow = it }
            Spacer(Modifier.width(8.dp))
            SettingInput("MACD Signal", macdSignal, Modifier.weight(1f)) { macdSignal = it }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text("Chart Types", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Blue)
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { chartType = "Candle" }, colors = ButtonDefaults.buttonColors(containerColor = if(chartType=="Candle") Color.Green else Color.Gray)) { Text("Candle") }
            Spacer(Modifier.width(16.dp))
            Button(onClick = { chartType = "Renko" }, colors = ButtonDefaults.buttonColors(containerColor = if(chartType=="Renko") Color.Green else Color.Gray)) { Text("Renko") }
        }
        
        if (chartType == "Candle") {
            Spacer(modifier = Modifier.height(8.dp))
            Row {
                SettingInput("Bull Color", bullColor, Modifier.weight(1f)) { bullColor = it }
                Spacer(Modifier.width(8.dp))
                SettingInput("Bear Color", bearColor, Modifier.weight(1f)) { bearColor = it }
            }
        } else {
            Spacer(modifier = Modifier.height(8.dp))
            Row {
                SettingInput("Brick Size", renkoBrickSize, Modifier.weight(1f)) { renkoBrickSize = it }
                Spacer(Modifier.width(8.dp))
                SettingInput("ATR Length", renkoAtr, Modifier.weight(1f)) { renkoAtr = it }
                Spacer(modifier = Modifier.width(8.dp))
                SettingInput("Reversal", renkoReversal, Modifier.weight(1f)) { renkoReversal = it }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = {
                // ذخیره تمام مقادیر در SharedPreferences
                prefs.edit()
                    .putString("rsi_period", rsiPeriod)
                    .putString("stoch_k", stochK)
                    .putString("stoch_d", stochD)
                    .putString("stoch_smooth", stochSmooth)
                    .putString("mom_period", momPeriod)
                    .putString("macd_fast", macdFast)
                    .putString("macd_slow", macdSlow)
                    .putString("macd_signal", macdSignal)
                    .putString("chart_type", chartType)
                    .putString("bull_color", bullColor)
                    .putString("bear_color", bearColor)
                    .putString("renko_size", renkoBrickSize)
                    .putString("renko_atr", renkoAtr)
                    .putString("renko_reversal", renkoReversal)
                    .apply()
                onBack()
            },
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text("Save Settings", fontSize = 16.sp)
        }
    }
}

// کامپوزبل کمکی برای فیلدهای ورودی تنظیمات
@Composable
fun SettingInput(label: String, value: String, modifier: Modifier = Modifier, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 10.sp) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
        singleLine = true
    )
}

@Composable
fun AddSymbolDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredList = remember(searchQuery) {
        if (searchQuery.isBlank()) allAvailableSymbols.take(20)
        else allAvailableSymbols.filter { it.contains(searchQuery.uppercase()) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Symbol") },
        text = {
            Column {
                OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, label = { Text("Search (BTC, EUR)") }, singleLine = true)
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                    items(filteredList) { symbol ->
                        Text(symbol, modifier = Modifier.fillMaxWidth().clickable { onAdd(symbol) }.padding(12.dp), fontSize = 14.sp)
                        Divider(color = Color.LightGray, thickness = 0.5.dp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
