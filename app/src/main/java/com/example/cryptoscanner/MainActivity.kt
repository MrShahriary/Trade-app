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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Remove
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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
                val viewModel: TradeViewModel = viewModel(factory = TradeViewModelFactory(db.symbolDao()))
                LaunchedEffect(Unit) { viewModel.checkAndInsertDefaults() }
                
                var showSettings by remember { mutableStateOf(false) }
                var showChartsScreen by remember { mutableStateOf(false) }
                var chartScreenTitle by remember { mutableStateOf("") }
                
                Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
                    when {
                        showSettings -> SettingsScreen(onBack = { showSettings = false })
                        showChartsScreen -> ChartsPlaceholderScreen(title = chartScreenTitle, onBack = { showChartsScreen = false })
                        else -> MainScreen(
                            viewModel = viewModel, 
                            onOpenSettings = { showSettings = true },
                            onOpenCharts = { title -> 
                                chartScreenTitle = title
                                showChartsScreen = true 
                            }
                        )
                    }
                }
            }
        }
    }
}

val forexSymbols = listOf("EURUSD", "GBPUSD", "USDJPY", "AUDUSD", "XAUUSD", "US30", "NAS100", "UT100", "GER30", "UK100")
val cryptoSymbols = listOf("BTCUSDT", "ETHUSDT", "SOLUSDT", "BNBUSDT", "XRPUSDT", "ADAUSDT", "DOGEUSDT", "AVAXUSDT", "DOTUSDT", "LINKUSDT", "MATICUSDT", "LTCUSDT")
val allAvailableSymbols = forexSymbols + cryptoSymbols

val ExcelHeaderBg = Color(0xFFE0E0E0)
val BorderGray = Color(0xFFB0B0B0)

val W_Action = 40.dp
val W_Symbol = 80.dp
val W_Check = 40.dp
val W_Date = 50.dp
val W_Alarm = 50.dp

@Composable
fun MainScreen(
    viewModel: TradeViewModel, 
    onOpenSettings: () -> Unit,
    onOpenCharts: (String) -> Unit
) {
    val symbols by viewModel.symbols.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }

    // متغیرهای زوم
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Column(modifier = Modifier.fillMaxSize()) {
        // نوار بالا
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
        
        Divider(color = BorderGray, thickness = 1.dp)

        if (showAddDialog) {
            AddSymbolDialog(onDismiss = { showAddDialog = false }, onAdd = { sym -> viewModel.addSymbol(sym); showAddDialog = false })
        }

        // اعمال زوم و اجبار به چپ‌چین (LTR)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(0.5f, 3f) // محدوده زوم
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
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(modifier = Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
                    Column {
                        TableHeader(onOpenCharts = onOpenCharts)
                        LazyColumn {
                            items(symbols, key = { it.id }) { symbol ->
                                ExcelRow(symbol, onUpdate = { viewModel.updateSymbol(it) }, onDelete = { viewModel.deleteSymbol(it) })
                            }
                            item {
                                Row(modifier = Modifier.height(40.dp)) {
                                    Box(modifier = Modifier.width(W_Action).fillMaxHeight().border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
                                        Box(
                                            modifier = Modifier.size(24.dp).background(Color(0xFF4CAF50), CircleShape).clickable { showAddDialog = true },
                                            contentAlignment = Alignment.Center
                                        ) { Icon(Icons.Default.Add, contentDescription = "Add", tint = Color.White, modifier = Modifier.size(16.dp)) }
                                    }
                                    Box(modifier = Modifier.width(W_Symbol).fillMaxHeight().border(0.5.dp, BorderGray))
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
fun TableHeader(onOpenCharts: (String) -> Unit) {
    Column {
        Row(modifier = Modifier.height(25.dp)) {
            HeaderCell("", W_Action)
            HeaderCell("Symbols", W_Symbol)
            // هدرهای کلیک‌پذیر برای چارت‌ها
            HeaderCell("Default Charts", W_Check * 5, isClickable = true) { onOpenCharts("Default Charts") }
            HeaderCell("Chosen Charts", W_Check * 5, isClickable = true) { onOpenCharts("Chosen Charts") }
            HeaderCell("ALARM", W_Alarm * 6)
            HeaderCell("Over Checks", W_Date * 2)
        }
        Row(modifier = Modifier.height(25.dp)) {
            HeaderCell("", W_Action, Color.White)
            HeaderCell("", W_Symbol, Color.White)
            HeaderCell("(Time)", W_Check * 5, Color.LightGray)
            HeaderCell("(Time)", W_Check * 5, Color.LightGray)
            HeaderCell("(Time) | (Price) | (Indicator)", W_Alarm * 6, Color.LightGray)
            HeaderCell("Journal", W_Date * 2, Color.LightGray)
        }
        Row(modifier = Modifier.height(25.dp)) {
            HeaderCell("", W_Action, Color.White)
            HeaderCell("", W_Symbol, Color.White)
            listOf("5m", "15m", "1H", "4H", "1D").forEach { HeaderCell(it, W_Check) }
            listOf("5m", "15m", "1H", "4H", "1D").forEach { HeaderCell(it, W_Check) }
            HeaderCell("First", W_Date)
            HeaderCell("Next", W_Date)
            listOf("Time", "Price", "RSI", "Stoch", "MACD", "Mom").forEach { HeaderCell(it, W_Alarm) }
            HeaderCell("Num", W_Date)
            HeaderCell("Times", W_Date)
        }
    }
}

@Composable
fun HeaderCell(
    text: String, 
    width: androidx.compose.ui.unit.Dp, 
    bg: Color = ExcelHeaderBg,
    isClickable: Boolean = false,
    onClick: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .background(if (isClickable) Color(0xFFD0E8FF) else bg)
            .border(0.5.dp, BorderGray)
            .clickable(enabled = isClickable) { onClick() }, 
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1)
    }
}

@Composable
fun ExcelRow(data: SymbolEntity, onUpdate: (SymbolEntity) -> Unit, onDelete: (SymbolEntity) -> Unit) {
    Row(modifier = Modifier.height(40.dp)) {
        Box(modifier = Modifier.width(W_Action).fillMaxHeight().border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
            Box(modifier = Modifier.size(20.dp).clip(CircleShape).background(Color.Red).clickable { onDelete(data) }, contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Remove, contentDescription = "Del", tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
        Box(modifier = Modifier.width(W_Symbol).fillMaxHeight().border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
            Text(data.symbol, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
        listOf(data.d5m, data.d15m, data.d1h, data.d4h, data.d1d).forEachIndexed { i, check ->
            CellCheckbox(check, W_Check) { val up = when(i){0->data.copy(d5m=it);1->data.copy(d15m=it);2->data.copy(d1h=it);3->data.copy(d4h=it);else->data.copy(d1d=it)}; onUpdate(up) }
        }
        listOf(data.c5m, data.c15m, data.c1h, data.c4h, data.c1d).forEachIndexed { i, check ->
            CellCheckbox(check, W_Check) { val up = when(i){0->data.copy(c5m=it);1->data.copy(c15m=it);2->data.copy(c1h=it);3->data.copy(c4h=it);else->data.copy(c1d=it)}; onUpdate(up) }
        }
        CellDate(data.firstCheckDate, data.firstCheckTime, W_Date) { d, t -> onUpdate(data.copy(firstCheckDate=d, firstCheckTime=t)) }
        CellDate(data.nextCheckDate, data.nextCheckTime, W_Date) { d, t -> onUpdate(data.copy(nextCheckDate=d, nextCheckTime=t)) }
        CellEditable(data.alarmTime, W_Alarm) { onUpdate(data.copy(alarmTime=it)) }
        CellEditable(data.alarmPrice, W_Alarm) { onUpdate(data.copy(alarmPrice=it)) }
        CellEditable(data.alarmRsi, W_Alarm) { onUpdate(data.copy(alarmRsi=it)) }
        CellEditable(data.alarmStoch, W_Alarm) { onUpdate(data.copy(alarmStoch=it)) }
        CellEditable(data.alarmMacd, W_Alarm) { onUpdate(data.copy(alarmMacd=it)) }
        CellEditable(data.alarmMom, W_Alarm) { onUpdate(data.copy(alarmMom=it)) }
        CellText(data.overChecksCount.toString(), W_Date)
        CellText(data.overChecksTimes, W_Date)
    }
}

@Composable
fun CellCheckbox(checked: Boolean, width: androidx.compose.ui.unit.Dp, onChange: (Boolean) -> Unit) {
    Box(modifier = Modifier.width(width).fillMaxHeight().border(0.5.dp, BorderGray).clickable { onChange(!checked) }, contentAlignment = Alignment.Center) {
        Box(modifier = Modifier.size(18.dp).border(1.dp, Color.Gray).background(if (checked) Color(0xFF2196F3) else Color.Transparent), contentAlignment = Alignment.Center) {
            if (checked) Text("✓", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun CellText(text: String, width: androidx.compose.ui.unit.Dp) {
    Box(modifier = Modifier.width(width).fillMaxHeight().border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 10.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun CellEditable(value: String, width: androidx.compose.ui.unit.Dp, onChange: (String) -> Unit) {
    var txt by remember { mutableStateOf(value) }
    Box(modifier = Modifier.width(width).fillMaxHeight().border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
        BasicTextField(value = txt, onValueChange = { txt = it; onChange(it) }, textStyle = TextStyle(fontSize = 10.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth().padding(2.dp))
    }
}

@Composable
fun CellDate(date: String, time: String, width: androidx.compose.ui.unit.Dp, onChange: (String, String) -> Unit) {
    var d by remember { mutableStateOf(date) }
    var t by remember { mutableStateOf(time) }
    Column(modifier = Modifier.width(width).fillMaxHeight().border(0.5.dp, BorderGray), verticalArrangement = Arrangement.Center) {
        BasicTextField(value = d, onValueChange = { d = it; onChange(d, t) }, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth().padding(top = 2.dp))
        Divider(color = BorderGray, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 4.dp))
        BasicTextField(value = t, onValueChange = { t = it; onChange(d, t) }, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp))
    }
}

// صفحه موقت برای چارت‌ها
@Composable
fun ChartsPlaceholderScreen(title: String, onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(16.dp))
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Charts for $title will be rendered here.", fontSize = 16.sp, color = Color.Gray)
        }
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
            Text("Settings", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text("Indicator Periods", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text("RSI: 3", fontSize = 14.sp)
        Text("Stochastic: 5, 3, 3", fontSize = 14.sp)
        Text("Momentum: 3", fontSize = 14.sp)
        Text("MACD: 12, 26, 9", fontSize = 14.sp)
    }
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
