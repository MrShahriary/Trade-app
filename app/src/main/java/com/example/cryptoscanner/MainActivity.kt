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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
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
                
                Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
                    ExcelTableScreen(viewModel)
                }
            }
        }
    }
}

// لیست نمادهای پیش‌فرض
val forexSymbols = listOf(
    "EURUSD", "GBPUSD", "USDJPY", "AUDUSD", "USDCAD", "USDCHF", "NZDUSD",
    "EURGBP", "EURJPY", "GBPJPY", "AUDJPY", "CADJPY", "CHFJPY", "EURCHF",
    "EURCAD", "EURAUD", "XAUUSD", "XAGUSD", "US30", "NAS100", "SPX500", "GER30", "UK100", "JP225", "UT100"
)
val cryptoSymbols = listOf(
    "BTCUSDT", "ETHUSDT", "BNBUSDT", "SOLUSDT", "XRPUSDT", "ADAUSDT", "DOGEUSDT", "AVAXUSDT", "SHIBUSDT", "DOTUSDT",
    "TRXUSDT", "LINKUSDT", "MATICUSDT", "LTCUSDT", "BCHUSDT", "NEARUSDT", "UNIUSDT", "ICPUSDT", "ATOMUSDT", "XLMUSDT",
    "INJUSDT", "OPUSDT", "ARBUSDT", "RNDRUSDT", "SUIUSDT", "TIAUSDT", "SEIUSDT", "APTUSDT", "FILUSDT", "LDOUSDT",
    "IMXUSDT", "STXUSDT", "HBARUSDT", "VETUSDT", "GRTUSDT", "MKRUSDT", "THETAUSDT", "RUNEUSDT", "AAVEUSDT", "ALGOUSDT",
    "FTMUSDT", "SANDUSDT", "MANAUSDT", "AXSUSDT", "EGLDUSDT", "SNXUSDT", "CRVUSDT", "ENJUSDT", "CHZUSDT", "1000PEPEUSDT"
)
val allAvailableSymbols = forexSymbols + cryptoSymbols

val ExcelBg = Color(0xFFF3F3F3)
val BorderGray = Color(0xFFB0B0B0)

@Composable
fun ExcelTableScreen(viewModel: TradeViewModel) {
    val symbols by viewModel.symbols.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (showAddDialog) {
            AddSymbolDialog(
                onDismiss = { showAddDialog = false },
                onAdd = { symbol -> 
                    viewModel.addSymbol(symbol)
                    showAddDialog = false
                }
            )
        }

        // جدول با اسکرول افقی
        Box(modifier = Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).border(1.dp, BorderGray)) {
            Column {
                TableHeader()
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(symbols, key = { it.id }) { symbol ->
                        TableRow(symbol, onUpdate = { viewModel.updateSymbol(it) }, onDelete = { viewModel.deleteSymbol(it) })
                    }
                    // دکمه سبز افزودن در انتهای لیست
                    item {
                        Row {
                            Box(
                                modifier = Modifier.width(40.dp).height(40.dp).border(0.5.dp, BorderGray),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .background(Color(0xFF4CAF50), CircleShape)
                                        .clickable { showAddDialog = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Add", tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                            }
                            Box(modifier = Modifier.width(80.dp).height(40.dp).border(0.5.dp, BorderGray))
                        }
                    }
                }
            }
        }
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
        title = { Text("Add Symbol", fontSize = 16.sp) },
        text = {
            Column {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search (e.g. BTC, EUR)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                // لیست پیشنهادات با اسکرول
                LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                    items(filteredList) { symbol ->
                        Text(
                            text = symbol,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAdd(symbol) }
                                .padding(12.dp),
                            fontSize = 14.sp
                        )
                        Divider(color = Color.LightGray, thickness = 0.5.dp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun TableHeader() {
    Column {
        Row {
            HeaderCell("", 40.dp, 2) // ستون حذف
            HeaderCell("Symbols", 80.dp, 2)
            HeaderCell("Default Charts", 200.dp, 1)
            HeaderCell("Chosen Charts", 200.dp, 1)
            HeaderCell("ALARM", 320.dp, 1)
            HeaderCell("Over Checks", 80.dp, 1)
        }
        Row {
            HeaderCell("(Time)", 200.dp, 1, Color.LightGray)
            HeaderCell("(Time)", 200.dp, 1, Color.LightGray)
            HeaderCell("First | Next | Time | Price | RSI | Stoch | MACD | Mom", 320.dp, 1, Color.LightGray)
            HeaderCell("Journal", 80.dp, 1, Color.LightGray)
        }
        Row {
            listOf("5m", "15m", "1H", "4H", "1D").forEach { HeaderCell(it, 40.dp, 1) }
            listOf("5m", "15m", "1H", "4H", "1D").forEach { HeaderCell(it, 40.dp, 1) }
            listOf("Firs", "Next", "Time", "Price", "RSI", "Stoch", "MACD", "Mom").forEach { HeaderCell(it, 40.dp, 1) }
            listOf("Num", "Times").forEach { HeaderCell(it, 40.dp, 1) }
        }
    }
}

@Composable
fun HeaderCell(text: String, width: androidx.compose.ui.unit.Dp, rowSpan: Int = 1, color: Color = ExcelBg) {
    Box(
        modifier = Modifier.width(width).height((25 * rowSpan).dp).background(color).border(0.5.dp, BorderGray),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
    }
}

@Composable
fun TableRow(data: SymbolEntity, onUpdate: (SymbolEntity) -> Unit, onDelete: (SymbolEntity) -> Unit) {
    Row {
        // دایره قرمز حذف
        Box(modifier = Modifier.width(40.dp).height(40.dp).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .background(Color.Red, CircleShape)
                    .clickable { onDelete(data) },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Delete", tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
        
        Box(modifier = Modifier.width(80.dp).height(40.dp).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
            Text(data.symbol, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        
        listOf(data.d5m, data.d15m, data.d1h, data.d4h, data.d1d).forEachIndexed { i, check ->
            CellCheckbox(check, 40.dp) { val up = when(i){0->data.copy(d5m=it);1->data.copy(d15m=it);2->data.copy(d1h=it);3->data.copy(d4h=it);else->data.copy(d1d=it)}; onUpdate(up) }
        }
        listOf(data.c5m, data.c15m, data.c1h, data.c4h, data.c1d).forEachIndexed { i, check ->
            CellCheckbox(check, 40.dp) { val up = when(i){0->data.copy(c5m=it);1->data.copy(c15m=it);2->data.copy(c1h=it);3->data.copy(c4h=it);else->data.copy(c1d=it)}; onUpdate(up) }
        }
        
        CellDate(data.firstCheckDate, data.firstCheckTime, 40.dp) { d, t -> onUpdate(data.copy(firstCheckDate=d, firstCheckTime=t)) }
        CellDate(data.nextCheckDate, data.nextCheckTime, 40.dp) { d, t -> onUpdate(data.copy(nextCheckDate=d, nextCheckTime=t)) }
        CellEditable(data.alarmTime, 40.dp) { onUpdate(data.copy(alarmTime=it)) }
        CellEditable(data.alarmPrice, 40.dp) { onUpdate(data.copy(alarmPrice=it)) }
        CellEditable(data.alarmRsi, 40.dp) { onUpdate(data.copy(alarmRsi=it)) }
        CellEditable(data.alarmStoch, 40.dp) { onUpdate(data.copy(alarmStoch=it)) }
        CellEditable(data.alarmMacd, 40.dp) { onUpdate(data.copy(alarmMacd=it)) }
        CellEditable(data.alarmMom, 40.dp) { onUpdate(data.copy(alarmMom=it)) }
        
        CellText(data.overChecksCount.toString(), 40.dp)
        CellText(data.overChecksTimes, 40.dp)
    }
}

@Composable
fun CellText(text: String, width: androidx.compose.ui.unit.Dp) {
    Box(modifier = Modifier.width(width).height(40.dp).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 10.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun CellCheckbox(checked: Boolean, width: androidx.compose.ui.unit.Dp, onChange: (Boolean) -> Unit) {
    Box(modifier = Modifier.width(width).height(40.dp).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
        Checkbox(checked = checked, onCheckedChange = onChange, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun CellEditable(value: String, width: androidx.compose.ui.unit.Dp, onChange: (String) -> Unit) {
    var txt by remember { mutableStateOf(value) }
    Box(modifier = Modifier.width(width).height(40.dp).border(0.5.dp, BorderGray).padding(2.dp), contentAlignment = Alignment.Center) {
        BasicTextField(
            value = txt, onValueChange = { txt = it; onChange(it) },
            textStyle = TextStyle(fontSize = 10.sp, textAlign = TextAlign.Center, color = Color.Black),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun CellDate(date: String, time: String, width: androidx.compose.ui.unit.Dp, onChange: (String, String) -> Unit) {
    var d by remember { mutableStateOf(date) }
    var t by remember { mutableStateOf(time) }
    Column(modifier = Modifier.width(width).height(40.dp).border(0.5.dp, BorderGray), verticalArrangement = Arrangement.Center) {
        BasicTextField(
            value = d, onValueChange = { d = it; onChange(d, t) },
            textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        Divider(color = BorderGray, thickness = 0.5.dp)
        BasicTextField(
            value = t, onValueChange = { t = it; onChange(d, t) },
            textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
