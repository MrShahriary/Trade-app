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
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = AppDatabase.getDatabase(applicationContext)
        setContent {
            MaterialTheme {
                val viewModel: TradeViewModel = viewModel(factory = TradeViewModelFactory(db.chartRowDao(), db.notificationDao(), applicationContext))
                
                var showSettings by remember { mutableStateOf(false) }
                var showChartsScreen by remember { mutableStateOf(false) }
                var selectedSymbol by remember { mutableStateOf("") }
                var chartFilter by remember { mutableStateOf("Df") } 
                
                var showFirstCheckDialog by remember { mutableStateOf(true) }
                if (showFirstCheckDialog) {
                    AlertDialog(
                        onDismissRequest = { showFirstCheckDialog = false },
                        title = { Text("Update First Check") },
                        text = { Text("Do you want to update the First Check time for all symbols to now?") },
                        confirmButton = {
                            TextButton(onClick = { viewModel.checkAndInsertDefaults(true); showFirstCheckDialog = false }) { Text("Yes") }
                        },
                        dismissButton = {
                            TextButton(onClick = { viewModel.checkAndInsertDefaults(false); showFirstCheckDialog = false }) { Text("No") }
                        }
                    )
                }
                
                Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
                    when {
                        showSettings -> SettingsScreen(onBack = { showSettings = false })
                        showChartsScreen -> SymbolChartScreen(viewModel = viewModel, symbol = selectedSymbol, filterType = chartFilter, onBack = { showChartsScreen = false })
                        else -> ExcelTableScreen(
                            viewModel = viewModel, 
                            onOpenSettings = { showSettings = true },
                            onOpenChart = { symbol, filter -> 
                                selectedSymbol = symbol; chartFilter = filter; showChartsScreen = true 
                            }
                        )
                    }
                }
            }
        }
    }
}

val allAvailableSymbols = listOf("EURUSD", "GBPUSD", "USDJPY", "XAUUSD", "US30", "BTCUSDT", "ETHUSDT", "SOLUSDT")
// عرض ثابت ستون‌ها برای اینکه به هم نریزند
val W_Timeframe = 40.dp
val W_Symbol = 70.dp
val W_Check = 30.dp
val W_Date = 60.dp
val W_Alarm = 45.dp
val BorderGray = Color(0xFF000000) // خطوط مشکی مثل اکسل

// رنگ‌های عکس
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
    onOpenChart: (String, String) -> Unit
) {
    val groupedSymbols by viewModel.groupedSymbols.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Column(modifier = Modifier.fillMaxSize()) {
        // ۱. هدر بالای برنامه (مشکی)
        Box(
            modifier = Modifier.fillMaxWidth().background(Color.Black).padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "تريد كاري بصري هست بايد از چشمات مراقبت كني (تاگفار بازي از بيش بااينده كنترل روان و سرمايه و تكنيكل فني)",
                    color = Color.White, fontSize = 9.sp, textAlign = TextAlign.Center
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Trade Assistant", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(onClick = onOpenSettings, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White)
                    }
                }
            }
        }

        if (showAddDialog) {
            AddSymbolDialog(onDismiss = { showAddDialog = false }, onAdd = { sym -> viewModel.addSymbol(sym); showAddDialog = false })
        }

        // ۲. جدول (با اسکرول و زوم)
        Box(
            modifier = Modifier.fillMaxSize().pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(0.5f, 2f); offset += pan
                }
            }.graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y)
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(modifier = Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
                    Column {
                        ComplexTableHeader()
                        LazyColumn {
                            items(groupedSymbols.entries.toList()) { (symbol, rows) ->
                                SymbolRow(symbol, rows, onUpdate = { viewModel.updateRow(it) }, onDelete = { viewModel.deleteSymbol(symbol) }, onOpenChart = onOpenChart)
                            }
                            item {
                                Row {
                                    Box(Modifier.width(W_Timeframe + W_Symbol).height(40.dp).border(0.5.dp, BorderGray))
                                    Box(Modifier.width(W_Check * 5).height(40.dp).border(0.5.dp, BorderGray))
                                    Box(Modifier.width(W_Check * 5).height(40.dp).border(0.5.dp, BorderGray))
                                    Box(Modifier.width(W_Date * 2 + W_Alarm * 6).height(40.dp).border(0.5.dp, BorderGray))
                                    Box(Modifier.width(W_Alarm * 3).height(40.dp).border(0.5.dp, BorderGray)) // Regular Checks, Release, Over checks
                                    
                                    // دکمه افزودن (سبز)
                                    Box(Modifier.width(W_Alarm).height(40.dp).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
                                        Box(Modifier.size(24.dp).background(Color(0xFF4CAF50), CircleShape).clickable { showAddDialog = true }, contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Add, contentDescription = "Add", tint = Color.White)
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
fun ComplexTableHeader() {
    Column {
        // ردیف اول هدر
        Row(modifier = Modifier.height(25.dp)) {
            HeaderCell("", W_Timeframe, Color.White)
            HeaderCell("", W_Symbol, Color.White)
            HeaderCell("", W_Check * 5, Color.White)
            HeaderCell("", W_Check * 5, Color.White)
            HeaderCell("Eye Care", W_Date * 2 + W_Alarm * 4, ColorEyeCare)
            HeaderCell("Regular\nChecks", W_Alarm, ColorBeige)
            HeaderCell("Release?", W_Alarm, ColorCyan)
            HeaderCell("Stare to Monitor\nStick to Chair", W_Alarm * 2, ColorRed)
        }
        // ردیف دوم
        Row(modifier = Modifier.height(25.dp)) {
            HeaderCell("Symbols", W_Timeframe, ColorGray, rowSpan = 2)
            HeaderCell("Default\nCharts", W_Symbol, ColorGray, rowSpan = 2)
            HeaderCell("Chosen\nCharts", W_Check * 5, ColorGray, rowSpan = 2)
            HeaderCell("", W_Check * 5, Color.White)
            HeaderCell("Firs check", W_Date, ColorNews)
            HeaderCell("Alarms", W_Date + W_Alarm * 4, ColorEyeCare)
            HeaderCell("News", W_Alarm, ColorNews)
            HeaderCell("", W_Alarm, Color.White) // زیر Regular checks
            HeaderCell("", W_Alarm, Color.White) // زیر Release
            HeaderCell("Over checks\n&\nOver trades", W_Alarm * 2, ColorOrange)
        }
        // ردیف سوم
        Row(modifier = Modifier.height(25.dp)) {
            HeaderCell("", W_Timeframe, Color.White)
            HeaderCell("", W_Symbol, Color.White)
            HeaderCell("", W_Check * 5, Color.White)
            HeaderCell("", W_Check * 5, Color.White)
            HeaderCell("", W_Date, Color.White)
            HeaderCell("(Place)", W_Alarm, ColorEyeCare)
            HeaderCell("(Indicator)", W_Alarm * 3, ColorEyeCare)
            HeaderCell("(Time)", W_Alarm, ColorEyeCare)
            HeaderCell("Numbers", W_Alarm, ColorGray)
            HeaderCell("", W_Alarm, Color.White)
            HeaderCell("Times", W_Alarm, ColorOrange)
            HeaderCell("Numbers", W_Alarm, ColorOrange)
        }
        // ردیف چهارم
        Row(modifier = Modifier.height(25.dp)) {
            HeaderCell("", W_Timeframe, Color.White)
            HeaderCell("", W_Symbol, Color.White)
            HeaderCell("", W_Check * 5, Color.White)
            HeaderCell("", W_Check * 5, Color.White)
            HeaderCell("Next Check", W_Date, ColorGray)
            HeaderCell("Price", W_Alarm, ColorGray)
            HeaderCell("RSI", W_Alarm, ColorGray)
            HeaderCell("Stoch", W_Alarm, ColorGray)
            HeaderCell("MACD", W_Alarm, ColorGray)
            HeaderCell("Momentum", W_Alarm, ColorGray)
            HeaderCell("", W_Alarm, Color.White)
            HeaderCell("", W_Alarm, Color.White)
            HeaderCell("", W_Alarm, Color.White)
            HeaderCell("", W_Alarm, Color.White)
        }
    }
}

@Composable
fun HeaderCell(text: String, width: androidx.compose.ui.unit.Dp, bg: Color, rowSpan: Int = 1) {
    Box(
        modifier = Modifier.width(width).height((25 * rowSpan).dp).background(bg).border(1.dp, BorderGray), 
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 10.sp)
    }
}

@Composable
fun SymbolRow(symbol: String, rows: List<ChartRowEntity>, onUpdate: (ChartRowEntity) -> Unit, onDelete: () -> Unit, onOpenChart: (String, String) -> Unit) {
    Row {
        // ستون تایم‌فریم‌ها (عمودی)
        Column { 
            rows.forEach { row -> 
                Box(Modifier.width(W_Timeframe).height(40.dp).border(1.dp, BorderGray), contentAlignment = Alignment.Center) { 
                    Text(row.timeframe, fontSize = 10.sp, fontWeight = FontWeight.Bold) 
                } 
            } 
        }
        
        // ستون نماد (ادغام شده با Df و Ch)
        Box(Modifier.width(W_Symbol).height(200.dp).border(1.dp, BorderGray), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
                Text(symbol, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Df", color = Color.Blue, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onOpenChart(symbol, "Df") })
                    Text("Ch", color = Color.Blue, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onOpenChart(symbol, "Ch") })
                }
                Box(Modifier.size(20.dp).clip(CircleShape).background(Color.Red).clickable { onDelete() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
        }

        // ستون‌های تیک‌ها
        Column { rows.forEach { row -> CellCheckbox(row.isDefault, W_Check) { onUpdate(row.copy(isDefault = it)) } } }
        Column { rows.forEach { row -> CellCheckbox(row.isChosen, W_Check) { onUpdate(row.copy(isChosen = it)) } } }
        
        // Firs check
        Column { rows.forEach { row -> 
            CellDate(row.firstCheckDate, row.firstCheckTime, W_Date) { d, t -> onUpdate(row.copy(firstCheckDate = d, firstCheckTime = t)) }
        } }
        
        // Next check
        Column { rows.forEach { row -> CellDate(row.nextCheckDate, row.nextCheckTime, W_Date) { d, t -> onUpdate(row.copy(nextCheckDate = d, nextCheckTime = t)) } } }
        
        // Alarms (Price, RSI, Stoch, MACD, Mom)
        Column { rows.forEach { row -> CellEditable(row.alarmPrice, W_Alarm) { onUpdate(row.copy(alarmPrice = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmRsi, W_Alarm) { onUpdate(row.copy(alarmRsi = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmStoch, W_Alarm) { onUpdate(row.copy(alarmStoch = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmMacd, W_Alarm) { onUpdate(row.copy(alarmMacd = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmMom, W_Alarm) { onUpdate(row.copy(alarmMom = it)) } } }
        
        // Regular Checks
        Column { rows.forEach { row -> CellEditable(row.numbers, W_Alarm) { onUpdate(row.copy(numbers = it)) } } }
        
        // Release (خالی)
        Column { rows.forEach { _ -> Box(Modifier.width(W_Alarm).height(40.dp).border(1.dp, BorderGray)) } }
        
        // Over checks & Over trades (Times, Numbers)
        Column { rows.forEach { row -> CellDate(row.timesDate, row.timesTime, W_Alarm) { d, t -> onUpdate(row.copy(timesDate = d, timesTime = t)) } } }
        Column { rows.forEach { row -> CellEditable(row.periods, W_Alarm) { onUpdate(row.copy(periods = it)) } } }
    }
}

@Composable
fun CellCheckbox(checked: Boolean, width: androidx.compose.ui.unit.Dp, onChange: (Boolean) -> Unit) {
    Box(modifier = Modifier.width(width).height(40.dp).border(1.dp, BorderGray).clickable { onChange(!checked) }, contentAlignment = Alignment.Center) {
        Box(modifier = Modifier.size(18.dp).border(1.dp, Color.Gray).background(if (checked) Color(0xFF2196F3) else Color.Transparent), contentAlignment = Alignment.Center) {
            if (checked) Text("✓", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun CellEditable(value: String, width: androidx.compose.ui.unit.Dp, onChange: (String) -> Unit) {
    var txt by remember { mutableStateOf(value) }
    Box(modifier = Modifier.width(width).height(40.dp).border(1.dp, BorderGray), contentAlignment = Alignment.Center) {
        BasicTextField(value = txt, onValueChange = { txt = it; onChange(it) }, textStyle = TextStyle(fontSize = 10.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth().padding(2.dp))
    }
}

@Composable
fun CellDate(date: String, time: String, width: androidx.compose.ui.unit.Dp, onChange: (String, String) -> Unit) {
    var d by remember { mutableStateOf(date) }
    var t by remember { mutableStateOf(time) }
    Column(modifier = Modifier.width(width).height(40.dp).border(1.dp, BorderGray), verticalArrangement = Arrangement.Center) {
        BasicTextField(value = d, onValueChange = { d = it; onChange(d, t) }, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth())
        BasicTextField(value = t, onValueChange = { t = it; onChange(d, t) }, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth())
    }
}

// ---------------- بقیه توابع مثل Settings, AddSymbol و ChartScreen ----------------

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

    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
            Text("Settings", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text("Indicator Periods", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Blue)
        Spacer(modifier = Modifier.height(8.dp))
        Row {
            SettingInput("RSI", rsiPeriod, Modifier.weight(1f)) { rsiPeriod = it }
            Spacer(Modifier.width(8.dp))
            SettingInput("Mom", momPeriod, Modifier.weight(1f)) { momPeriod = it }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row {
            SettingInput("Stoch K", stochK, Modifier.weight(1f)) { stochK = it }
            Spacer(Modifier.width(8.dp))
            SettingInput("Stoch D", stochD, Modifier.weight(1f)) { stochD = it }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row {
            SettingInput("MACD Fast", macdFast, Modifier.weight(1f)) { macdFast = it }
            Spacer(Modifier.width(8.dp))
            SettingInput("MACD Slow", macdSlow, Modifier.weight(1f)) { macdSlow = it }
            Spacer(Modifier.width(8.dp))
            SettingInput("Signal", macdSignal, Modifier.weight(1f)) { macdSignal = it }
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
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) { Text("Save Settings", fontSize = 16.sp) }
    }
}

@Composable
fun SettingInput(label: String, value: String, modifier: Modifier = Modifier, onValueChange: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = onValueChange, label = { Text(label, fontSize = 10.sp) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = modifier, singleLine = true)
}

@Composable
fun AddSymbolDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredList = remember(searchQuery) {
        if (searchQuery.isBlank()) allAvailableSymbols.take(20) else allAvailableSymbols.filter { it.contains(searchQuery.uppercase()) }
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

@Composable
fun SymbolChartScreen(viewModel: TradeViewModel, symbol: String, filterType: String, onBack: () -> Unit) {
    // این بخش همان کد قبلی است (چارت‌ها) که برای جلوگیری از طولانی شدن اینجا خلاصه شده است.
    // شما می‌توانید کد SymbolChartScreen را دقیقاً مثل پیام‌های قبل از همین‌جا استفاده کنید.
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
            Text("Charts for $symbol ($filterType)", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Text("Charts will be rendered here.", modifier = Modifier.padding(top = 16.dp))
    }
}
