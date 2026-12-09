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
                        showNotificationsScreen -> NotificationsScreen(viewModel, onBack = { showNotificationsScreen = false }, onOpenChart = { sym, tf ->
                            selectedSymbol = sym; chartFilter = tf; showNotificationsScreen = false; showChartsScreen = true
                        })
                        showChartsScreen -> SymbolChartScreen(viewModel = viewModel, symbol = selectedSymbol, filterType = chartFilter, onBack = { showChartsScreen = false })
                        else -> ExcelTableScreen(
                            viewModel = viewModel, 
                            onOpenSettings = { showSettings = true },
                            onOpenNotifications = { showNotificationsScreen = true },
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

// عرض‌های دقیق برای هماهنگی کامل گرید (مجموع 935dp)
val W_Timeframe = 40.dp
val W_Symbol = 70.dp
val W_Check = 30.dp
val W_Date = 60.dp
val W_Alarm = 45.dp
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

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxWidth().background(Color.Black).padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "تريد كاري بصري هست بايد از چشمات مراقبت كني",
                    color = Color.White, fontSize = 9.sp, textAlign = TextAlign.Center
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Trade Assistant", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(onClick = onOpenNotifications, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Notifications, contentDescription = "Notifications", tint = Color.White)
                    }
                    IconButton(onClick = onOpenSettings, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White)
                    }
                }
            }
        }

        if (showAddDialog) {
            AddSymbolDialog(onDismiss = { showAddDialog = false }, onAdd = { sym -> viewModel.addSymbol(sym); showAddDialog = false })
        }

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
                        TableHeader()
                        LazyColumn {
                            items(groupedSymbols.entries.toList()) { (symbol, rows) ->
                                SymbolRow(symbol, rows, onUpdate = { viewModel.updateRow(it) }, onDelete = { viewModel.deleteSymbol(symbol) }, onOpenChart = onOpenChart)
                            }
                            item {
                                Row {
                                    Box(Modifier.width(W_Timeframe + W_Symbol).height(40.dp).border(1.dp, BorderGray))
                                    Box(Modifier.width(W_Check * 5).height(40.dp).border(1.dp, BorderGray))
                                    Box(Modifier.width(W_Check * 5).height(40.dp).border(1.dp, BorderGray))
                                    Box(Modifier.width(W_Date + W_Alarm * 5 + W_Date + W_Alarm * 4).height(40.dp).border(1.dp, BorderGray))
                                    
                                    Box(Modifier.width(W_Alarm).height(40.dp).border(1.dp, BorderGray), contentAlignment = Alignment.Center) {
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
        // ردیف ۱ (مجموع عرض: 935dp)
        Row(modifier = Modifier.height(25.dp)) {
            TableCell("", W_Timeframe, Color.White)
            TableCell("", W_Symbol, Color.White)
            TableCell("", W_Check * 5, Color.White)
            TableCell("", W_Check * 5, Color.White)
            TableCell("Eye Care", W_Date + W_Alarm * 5 + W_Date, ColorEyeCare)
            TableCell("Regular\nChecks", W_Alarm, ColorBeige)
            TableCell("Release?", W_Alarm, ColorCyan)
            TableCell("Stare to Monitor\nStick to Chair", W_Alarm, ColorRed)
        }
        // ردیف ۲ (مجموع عرض: 935dp)
        Row(modifier = Modifier.height(25.dp)) {
            TableCell("Symbols", W_Timeframe, ColorGray)
            TableCell("Default\nCharts", W_Symbol, ColorGray)
            TableCell("Chosen\nCharts", W_Check * 5, ColorGray)
            TableCell("", W_Check * 5, Color.White)
            TableCell("Firs check", W_Date, ColorNews)
            TableCell("Alarms", W_Alarm * 5 + W_Date, ColorEyeCare)
            TableCell("News", W_Alarm, ColorNews)
            TableCell("", W_Alarm, Color.White)
            TableCell("", W_Alarm, Color.White)
            TableCell("Over checks\n&\nOver trades", W_Alarm, ColorOrange)
        }
        // ردیف ۳ (مجموع عرض: 935dp)
        Row(modifier = Modifier.height(25.dp)) {
            TableCell("", W_Timeframe, Color.White)
            TableCell("", W_Symbol, Color.White)
            TableCell("", W_Check * 5, Color.White)
            TableCell("", W_Check * 5, Color.White)
            TableCell("", W_Date, Color.White)
            TableCell("(Place)", W_Alarm, ColorEyeCare)
            TableCell("(Indicator)", W_Alarm * 4, ColorEyeCare)
            TableCell("(Time)", W_Date, ColorEyeCare)
            TableCell("Numbers", W_Alarm, ColorGray)
            TableCell("", W_Alarm, Color.White)
            TableCell("Times", W_Alarm, ColorOrange)
            TableCell("Numbers", W_Alarm, ColorOrange)
        }
        // ردیف ۴ (مجموع عرض: 935dp)
        Row(modifier = Modifier.height(25.dp)) {
            TableCell("", W_Timeframe, Color.White)
            TableCell("", W_Symbol, Color.White)
            TableCell("", W_Check * 5, Color.White)
            TableCell("", W_Check * 5, Color.White)
            TableCell("", W_Date, Color.White)
            TableCell("Price", W_Alarm, ColorGray)
            TableCell("RSI", W_Alarm, ColorGray)
            TableCell("Stoch", W_Alarm, ColorGray)
            TableCell("MACD", W_Alarm, ColorGray)
            TableCell("Momentum", W_Alarm, ColorGray)
            TableCell("Next Check", W_Date, ColorGray)
            TableCell("", W_Alarm, Color.White)
            TableCell("", W_Alarm, Color.White)
            TableCell("", W_Alarm, Color.White)
            TableCell("", W_Alarm, Color.White)
        }
    }
}

@Composable
fun TableCell(text: String, width: androidx.compose.ui.unit.Dp, bg: Color = Color.White) {
    Box(
        modifier = Modifier.width(width).fillMaxHeight().background(bg).border(1.dp, BorderGray),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 10.sp)
    }
}

@Composable
fun SymbolRow(symbol: String, rows: List<ChartRowEntity>, onUpdate: (ChartRowEntity) -> Unit, onDelete: () -> Unit, onOpenChart: (String, String) -> Unit) {
    Row {
        Column { 
            rows.forEach { row -> 
                Box(Modifier.width(W_Timeframe).height(40.dp).border(1.dp, BorderGray), contentAlignment = Alignment.Center) { 
                    Text(row.timeframe, fontSize = 10.sp, fontWeight = FontWeight.Bold) 
                } 
            } 
        }
        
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

        Column { rows.forEach { row -> CellCheckbox(row.isDefault, W_Check) { onUpdate(row.copy(isDefault = it)) } } }
        Column { rows.forEach { row -> CellCheckbox(row.isChosen, W_Check) { onUpdate(row.copy(isChosen = it)) } } }
        
        Column { rows.forEach { row -> 
            CellDate(row.firstCheckDate, row.firstCheckTime, W_Date) { d, t -> onUpdate(row.copy(firstCheckDate = d, firstCheckTime = t)) }
        } }
        
        // قیمت و اندیکاتورها
        Column { rows.forEach { row -> CellEditable(row.alarmPrice, W_Alarm) { onUpdate(row.copy(alarmPrice = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmRsi, W_Alarm) { onUpdate(row.copy(alarmRsi = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmStoch, W_Alarm) { onUpdate(row.copy(alarmStoch = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmMacd, W_Alarm) { onUpdate(row.copy(alarmMacd = it)) } } }
        Column { rows.forEach { row -> CellEditable(row.alarmMom, W_Alarm) { onUpdate(row.copy(alarmMom = it)) } } }
        
        // Next Check در انتهای آلارم‌ها
        Column { rows.forEach { row -> CellDate(row.nextCheckDate, row.nextCheckTime, W_Date) { d, t -> onUpdate(row.copy(nextCheckDate = d, nextCheckTime = t)) } } }
        
        // ژورنال
        Column { rows.forEach { row -> CellEditable(row.numbers, W_Alarm) { onUpdate(row.copy(numbers = it)) } } }
        Column { rows.forEach { _ -> Box(Modifier.width(W_Alarm).height(40.dp).border(1.dp, BorderGray)) } }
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
        BasicTextField(value = d, onValueChange = { d = it; onChange(d, t) }, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth().padding(top = 2.dp))
        Divider(color = BorderGray, thickness = 0.5.dp)
        BasicTextField(value = t, onValueChange = { t = it; onChange(d, t) }, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp))
    }
}

// بقیه توابع (NotificationsScreen, SettingsScreen, AddSymbolDialog, SymbolChartScreen) بدون تغییر باقی می‌مانند.
// برای جلوگیری از طولانی شدن پاسخ، از نسخه قبلی خودتان استفاده کنید.
