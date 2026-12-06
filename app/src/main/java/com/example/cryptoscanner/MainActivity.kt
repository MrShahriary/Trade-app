package com.example.cryptoscanner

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
                var showNotificationsScreen by remember { mutableStateOf(false) }
                var selectedSymbol by remember { mutableStateOf("") }
                var chartFilter by remember { mutableStateOf("Df") } // "Df" یا "Ch"
                
                // دیالوگ آپدیت First Check
                var showFirstCheckDialog by remember { mutableStateOf(true) }
                if (showFirstCheckDialog) {
                    AlertDialog(
                        onDismissRequest = { showFirstCheckDialog = false },
                        title = { Text("Update First Check") },
                        text = { Text("Do you want to update the First Check time for all symbols to now?") },
                        confirmButton = {
                            TextButton(onClick = { 
                                viewModel.checkAndInsertDefaults(true)
                                showFirstCheckDialog = false 
                            }) { Text("Yes") }
                        },
                        dismissButton = {
                            TextButton(onClick = { 
                                viewModel.checkAndInsertDefaults(false)
                                showFirstCheckDialog = false 
                            }) { Text("No") }
                        }
                    )
                }
                
                Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
                    when {
                        showSettings -> SettingsScreen(onBack = { showSettings = false })
                        showNotificationsScreen -> NotificationsScreen(viewModel, onBack = { showNotificationsScreen = false }, onOpenChart = { sym, tf ->
                            selectedSymbol = sym
                            chartFilter = "Specific" // برای نمایش یک تایم‌فریم خاص
                            showNotificationsScreen = false
                            showChartsScreen = true
                        })
                        showChartsScreen -> SymbolChartScreen(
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

val allAvailableSymbols = listOf("EURUSD", "GBPUSD", "USDJPY", "XAUUSD", "US30", "BTCUSDT", "ETHUSDT", "SOLUSDT")
val W_Timeframe = 50.dp
val W_Symbol = 70.dp
val W_Check = 40.dp
val W_Date = 60.dp
val W_Alarm = 50.dp
val BorderGray = Color(0xFFB0B0B0)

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

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(50.dp).background(Color(0xFFF0F0F0)).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Trade App", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            Row {
                IconButton(onClick = onOpenNotifications) {
                    Icon(Icons.Default.Notifications, contentDescription = "Notifications", tint = Color.DarkGray)
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.DarkGray)
                }
            }
        }

        if (showAddDialog) {
            AddSymbolDialog(onDismiss = { showAddDialog = false }, onAdd = { sym -> viewModel.addSymbol(sym); showAddDialog = false })
        }

        Box(
            modifier = Modifier.fillMaxSize().pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(0.5f, 3f)
                    offset += pan
                }
            }.graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y)
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(modifier = Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
                    Column {
                        TableHeader()
                        LazyColumn {
                            items(groupedSymbols.entries.toList()) { (symbol, rows) ->
                                SymbolRow(
                                    symbol = symbol, rows = rows, 
                                    onUpdate = { viewModel.updateRow(it) }, 
                                    onDelete = { viewModel.deleteSymbol(symbol) },
                                    onOpenChart = onOpenChart
                                )
                                Divider(color = Color.Black, thickness = 1.dp)
                            }
                            item {
                                Row {
                                    Box(Modifier.width(W_Timeframe).height(40.dp).border(0.5.dp, BorderGray))
                                    Box(Modifier.width(W_Symbol).height(40.dp).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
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
fun TableHeader() {
    Column {
        Row(modifier = Modifier.height(25.dp)) {
            HeaderCell("", W_Timeframe); HeaderCell("", W_Symbol); HeaderCell("", W_Check * 5); HeaderCell("", W_Check * 5)
            HeaderCell("Eye Care", W_Date + W_Alarm * 6, bg = Color(0xFF4CAF50)); HeaderCell("Stare to Monitor...", W_Alarm * 3, bg = Color.Red)
        }
        Row(modifier = Modifier.height(25.dp)) {
            HeaderCell("", W_Timeframe); HeaderCell("Symbols", W_Symbol); HeaderCell("Default Charts", W_Check * 5); HeaderCell("Chosen Charts", W_Check * 5)
            HeaderCell("Firs check", W_Date, bg = Color.Yellow); HeaderCell("Next Check", W_Date); HeaderCell("ALARM", W_Alarm * 6, bg = Color(0xFF4CAF50))
            HeaderCell("Over checks", W_Alarm, bg = Color(0xFFFFA500)); HeaderCell("Over trades", W_Alarm * 2, bg = Color(0xFFFFA500))
        }
        Row(modifier = Modifier.height(25.dp)) {
            HeaderCell("", W_Timeframe); HeaderCell("", W_Symbol); HeaderCell("", W_Check * 5); HeaderCell("", W_Check * 5)
            HeaderCell("(Time)", W_Date); HeaderCell("(Time)", W_Date); HeaderCell("(Price)", W_Alarm); HeaderCell("(Indicator)", W_Alarm * 4, bg = Color(0xFF4CAF50))
            HeaderCell("Numbers", W_Alarm); HeaderCell("Times", W_Alarm); HeaderCell("Periods", W_Alarm)
        }
        Row(modifier = Modifier.height(25.dp)) {
            HeaderCell("", W_Timeframe); HeaderCell("", W_Symbol); HeaderCell("", W_Check * 5); HeaderCell("", W_Check * 5)
            HeaderCell("Next Check", W_Date); HeaderCell("Price", W_Alarm); HeaderCell("RSI", W_Alarm); HeaderCell("Stoch", W_Alarm); HeaderCell("MACD", W_Alarm); HeaderCell("Momentum", W_Alarm)
            HeaderCell("Numbers", W_Alarm); HeaderCell("Times", W_Alarm); HeaderCell("Periods", W_Alarm)
        }
    }
}

@Composable
fun HeaderCell(text: String, width: androidx.compose.ui.unit.Dp, bg: Color = Color(0xFFE0E0E0)) {
    Box(modifier = Modifier.width(width).fillMaxHeight().background(bg).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
    }
}

@Composable
fun SymbolRow(symbol: String, rows: List<ChartRowEntity>, onUpdate: (ChartRowEntity) -> Unit, onDelete: () -> Unit, onOpenChart: (String, String) -> Unit) {
    Row {
        Column { rows.forEach { row -> Box(Modifier.width(W_Timeframe).height(40.dp).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) { Text(row.timeframe, fontSize = 10.sp, fontWeight = FontWeight.Bold) } } }
        
        // ستون نماد (نام، Df، Ch، حذف)
        Box(Modifier.width(W_Symbol).height(200.dp).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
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

        Column { rows.forEach { row -> CellCheckbox(row.isDefault, W_Check) { onUpdate(row.copy(isDefault = it)) } } }
        Column { rows.forEach { row -> CellCheckbox(row.isChosen, W_Check) { onUpdate(row.copy(isChosen = it)) } } }
        
        // First Check (بدون خط جداکننده)
        Column { rows.forEach { row -> 
            var d by remember { mutableStateOf(row.firstCheckDate) }
            var t by remember { mutableStateOf(row.firstCheckTime) }
            Column(Modifier.width(W_Date).height(40.dp).border(0.5.dp, BorderGray), verticalArrangement = Arrangement.Center) {
                BasicTextField(value = d, onValueChange = { d = it; onUpdate(row.copy(firstCheckDate = it)) }, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center), modifier = Modifier.fillMaxWidth())
                BasicTextField(value = t, onValueChange = { t = it; onUpdate(row.copy(firstCheckTime = it)) }, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center), modifier = Modifier.fillMaxWidth())
            }
        } }

        Column { rows.forEach { row -> CellDate(row.nextCheckDate, row.nextCheckTime, W_Date) { d, t -> onUpdate(row.copy(nextCheckDate = d, nextCheckTime = t)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmPrice, W_Alarm) { onUpdate(row.copy(alarmPrice = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmRsi, W_Alarm) { onUpdate(row.copy(alarmRsi = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmStoch, W_Alarm) { onUpdate(row.copy(alarmStoch = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmMacd, W_Alarm) { onUpdate(row.copy(alarmMacd = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmMom, W_Alarm) { onUpdate(row.copy(alarmMom = it)) } } }
        
        // ژورنال
        Column { rows.forEach { row -> CellEditable(row.numbers, W_Alarm) { onUpdate(row.copy(numbers = it)) } } }
        Column { rows.forEach { row -> CellDate(row.timesDate, row.timesTime, W_Alarm) { d, t -> onUpdate(row.copy(timesDate = d, timesTime = t)) } } }
        Column { rows.forEach { row -> CellEditable(row.periods, W_Alarm) { onUpdate(row.copy(periods = it)) } } }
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
        BasicTextField(value = d, onValueChange = { d = it; onChange(d, t) }, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth())
        BasicTextField(value = t, onValueChange = { t = it; onChange(d, t) }, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun NotificationsScreen(viewModel: TradeViewModel, onBack: () -> Unit, onOpenChart: (String, String) -> Unit) {
    val notifications by viewModel.notifications.collectAsState()
    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth().height(50.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
            Text("Notifications", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        LazyColumn {
            items(notifications) { notif ->
                ListItem(
                    headlineText = { Text("${notif.symbol} - ${notif.timeframe}") },
                    supportingText = { Text("Alarm: ${notif.alarmName}") },
                    modifier = Modifier.clickable { onOpenChart(notif.symbol, notif.timeframe) }
                )
                Divider()
            }
        }
    }
}

// فایل‌های باقی مانده (SettingsScreen, AddSymbolDialog, ChartScreen) همان‌طور که قبلاً بودند باقی می‌مانند.
// فقط در ChartScreen باید منطق فیلتر کردن (filterType) را پیاده‌سازی کنیم.
