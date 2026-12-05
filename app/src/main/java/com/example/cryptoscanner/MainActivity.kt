package com.example.cryptoscanner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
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
                
                Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
                    if (showSettings) {
                        SettingsScreen(onBack = { showSettings = false })
                    } else {
                        MainScreen(viewModel, onOpenSettings = { showSettings = true })
                    }
                }
            }
        }
    }
}

// لیست نمادها
val forexSymbols = listOf("EURUSD", "GBPUSD", "USDJPY", "AUDUSD", "XAUUSD", "US30", "NAS100", "UT100", "GER30", "UK100")
val cryptoSymbols = listOf("BTCUSDT", "ETHUSDT", "SOLUSDT", "BNBUSDT", "XRPUSDT", "ADAUSDT", "DOGEUSDT", "AVAXUSDT", "DOTUSDT", "LINKUSDT", "MATICUSDT", "LTCUSDT")
val allAvailableSymbols = forexSymbols + cryptoSymbols

// رنگ‌های اکسل
val ExcelHeaderBg = Color(0xFFE0E0E0)
val BorderGray = Color(0xFF808080)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: TradeViewModel, onOpenSettings: () -> Unit) {
    val symbols by viewModel.symbols.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // نوار بالا
        TopAppBar(
            title = { Text("Trade App", fontSize = 18.sp, fontWeight = FontWeight.Bold) },
            actions = {
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.DarkGray)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFFF0F0F0))
        )

        if (showAddDialog) {
            AddSymbolDialog(onDismiss = { showAddDialog = false }, onAdd = { sym -> viewModel.addSymbol(sym); showAddDialog = false })
        }

        // جدول با عرض ثابت (1100dp) برای جلوگیری از به هم ریختن ستون‌ها
        Box(modifier = Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
            Column(modifier = Modifier.width(1100.dp).fillMaxHeight()) {
                ExcelHeader()
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(symbols, key = { it.id }) { symbol ->
                        ExcelRow(symbol, onUpdate = { viewModel.updateSymbol(it) }, onDelete = { viewModel.deleteSymbol(it) })
                    }
                    // دکمه سبز افزودن در انتهای لیست
                    item {
                        Row(modifier = Modifier.height(40.dp)) {
                            Box(modifier = Modifier.width(40.dp).fillMaxHeight().border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
                                Box(
                                    modifier = Modifier.size(24.dp).background(Color(0xFF4CAF50), CircleShape).clickable { showAddDialog = true },
                                    contentAlignment = Alignment.Center
                                ) { Icon(Icons.Default.Add, contentDescription = "Add", tint = Color.White, modifier = Modifier.size(16.dp)) }
                            }
                            Box(modifier = Modifier.width(80.dp).fillMaxHeight().border(0.5.dp, BorderGray))
                        }
                    }
                }
            }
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
        Text("Indicator Periods (Coming Soon)", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text("RSI: 3", fontSize = 14.sp)
        Text("Stochastic: 5, 3, 3", fontSize = 14.sp)
        Text("Momentum: 3", fontSize = 14.sp)
        Text("MACD: 12, 26, 9", fontSize = 14.sp)
        Spacer(modifier = Modifier.height(16.dp))
        Text("Chart Types", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text("Candle (Standard)", fontSize = 14.sp)
        Text("Renko (Coming Soon)", fontSize = 14.sp)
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

@Composable
fun ExcelHeader() {
    Column {
        Row(modifier = Modifier.height(25.dp)) {
            HeaderCell("", 40.dp)
            HeaderCell("Symbols", 80.dp)
            HeaderCell("Default Charts", 200.dp)
            HeaderCell("Chosen Charts", 200.dp)
            HeaderCell("ALARM", 300.dp)
            HeaderCell("Over Checks", 100.dp)
        }
        Row(modifier = Modifier.height(25.dp)) {
            HeaderCell("", 40.dp, bg = Color.White)
            HeaderCell("", 80.dp, bg = Color.White)
            HeaderCell("(Time)", 200.dp, bg = Color.LightGray)
            HeaderCell("(Time)", 200.dp, bg = Color.LightGray)
            HeaderCell("(Time) | (Price) | (Indicator)", 300.dp, bg = Color.LightGray)
            HeaderCell("Journal", 100.dp, bg = Color.LightGray)
        }
        Row(modifier = Modifier.height(25.dp)) {
            HeaderCell("", 40.dp, bg = Color.White)
            HeaderCell("", 80.dp, bg = Color.White)
            listOf("5m", "15m", "1H", "4H", "1D").forEach { HeaderCell(it, 40.dp) }
            listOf("5m", "15m", "1H", "4H", "1D").forEach { HeaderCell(it, 40.dp) }
            HeaderCell("First", 50.dp)
            HeaderCell("Next", 50.dp)
            listOf("Time", "Price", "RSI", "Stoch", "MACD", "Mom").forEach { HeaderCell(it, 50.dp) } // مجموع 300
            HeaderCell("Num", 50.dp)
            HeaderCell("Times", 50.dp)
        }
    }
}

@Composable
fun HeaderCell(text: String, width: androidx.compose.ui.unit.Dp, bg: Color = ExcelHeaderBg) {
    Box(modifier = Modifier.width(width).fillMaxHeight().background(bg).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1)
    }
}

@Composable
fun ExcelRow(data: SymbolEntity, onUpdate: (SymbolEntity) -> Unit, onDelete: (SymbolEntity) -> Unit) {
    Row(modifier = Modifier.height(40.dp)) {
        // دایره قرمز حذف
        Box(modifier = Modifier.width(40.dp).fillMaxHeight().border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
            Box(modifier = Modifier.size(20.dp).background(Color.Red, CircleShape).clickable { onDelete(data) }, contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Remove, contentDescription = "Del", tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
        // نام نماد
        Box(modifier = Modifier.width(80.dp).fillMaxHeight().border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
            Text(data.symbol, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
        
        // تیک‌ها
        listOf(data.d5m, data.d15m, data.d1h, data.d4h, data.d1d).forEachIndexed { i, check ->
            CellCheckbox(check, 40.dp) { val up = when(i){0->data.copy(d5m=it);1->data.copy(d15m=it);2->data.copy(d1h=it);3->data.copy(d4h=it);else->data.copy(d1d=it)}; onUpdate(up) }
        }
        listOf(data.c5m, data.c15m, data.c1h, data.c4h, data.c1d).forEachIndexed { i, check ->
            CellCheckbox(check, 40.dp) { val up = when(i){0->data.copy(c5m=it);1->data.copy(c15m=it);2->data.copy(c1h=it);3->data.copy(c4h=it);else->data.copy(c1d=it)}; onUpdate(up) }
        }
        
        // تاریخ‌ها و آلارم‌ها
        CellDate(data.firstCheckDate, data.firstCheckTime, 50.dp) { d, t -> onUpdate(data.copy(firstCheckDate=d, firstCheckTime=t)) }
        CellDate(data.nextCheckDate, data.nextCheckTime, 50.dp) { d, t -> onUpdate(data.copy(nextCheckDate=d, nextCheckTime=t)) }
        CellEditable(data.alarmTime, 50.dp) { onUpdate(data.copy(alarmTime=it)) }
        CellEditable(data.alarmPrice, 50.dp) { onUpdate(data.copy(alarmPrice=it)) }
        CellEditable(data.alarmRsi, 50.dp) { onUpdate(data.copy(alarmRsi=it)) }
        CellEditable(data.alarmStoch, 50.dp) { onUpdate(data.copy(alarmStoch=it)) }
        CellEditable(data.alarmMacd, 50.dp) { onUpdate(data.copy(alarmMacd=it)) }
        CellEditable(data.alarmMom, 50.dp) { onUpdate(data.copy(alarmMom=it)) }
        
        CellText(data.overChecksCount.toString(), 50.dp)
        CellText(data.overChecksTimes, 50.dp)
    }
}

@Composable
fun CellText(text: String, width: androidx.compose.ui.unit.Dp) {
    Box(modifier = Modifier.width(width).fillMaxHeight().border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 10.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun CellCheckbox(checked: Boolean, width: androidx.compose.ui.unit.Dp, onChange: (Boolean) -> Unit) {
    Box(modifier = Modifier.width(width).fillMaxHeight().border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
        Checkbox(checked = checked, onCheckedChange = onChange, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun CellEditable(value: String, width: androidx.compose.ui.unit.Dp, onChange: (String) -> Unit) {
    var txt by remember { mutableStateOf(value) }
    Box(modifier = Modifier.width(width).fillMaxHeight().border(0.5.dp, BorderGray).padding(2.dp), contentAlignment = Alignment.Center) {
        BasicTextField(value = txt, onValueChange = { txt = it; onChange(it) }, textStyle = TextStyle(fontSize = 10.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun CellDate(date: String, time: String, width: androidx.compose.ui.unit.Dp, onChange: (String, String) -> Unit) {
    var d by remember { mutableStateOf(date) }
    var t by remember { mutableStateOf(time) }
    Column(modifier = Modifier.width(width).fillMaxHeight().border(0.5.dp, BorderGray), verticalArrangement = Arrangement.Center) {
        BasicTextField(value = d, onValueChange = { d = it; onChange(d, t) }, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        Divider(color = BorderGray, thickness = 0.5.dp)
        BasicTextField(value = t, onValueChange = { t = it; onChange(d, t) }, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
    }
}
