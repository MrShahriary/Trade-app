package com.example.cryptoscanner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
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
                // یک بار در شروع برنامه نمادهای پیش‌فرض را چک می‌کند
                LaunchedEffect(Unit) { viewModel.checkAndInsertDefaults() }
                
                Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
                    ExcelTableScreen(viewModel)
                }
            }
        }
    }
}

val ExcelBg = Color(0xFFF3F3F3)
val BorderGray = Color(0xFFB0B0B0)

@Composable
fun ExcelTableScreen(viewModel: TradeViewModel) {
    val symbols by viewModel.symbols.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var newSymbolName by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().padding(4.dp)) {
        // نوار بالا
        Row(
            modifier = Modifier.fillMaxWidth().padding(4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Trade App", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            IconButton(onClick = { showAddDialog = true }, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Default.Add, contentDescription = "Add", tint = Color.DarkGray)
            }
        }

        if (showAddDialog) {
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text("Add Symbol", fontSize = 16.sp) },
                text = { OutlinedTextField(value = newSymbolName, onValueChange = { newSymbolName = it }, label = { Text("e.g. BTCUSDT") }, singleLine = true) },
                confirmButton = {
                    TextButton(onClick = {
                        if (newSymbolName.isNotBlank()) {
                            viewModel.addSymbol(newSymbolName)
                            newSymbolName = ""
                            showAddDialog = false
                        }
                    }) { Text("Add") }
                },
                dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
            )
        }

        // جدول با اسکرول افقی
        Box(modifier = Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).border(1.dp, BorderGray)) {
            Column {
                TableHeader()
                LazyColumn {
                    items(symbols, key = { it.id }) { symbol ->
                        TableRow(symbol, onUpdate = { viewModel.updateSymbol(it) }, onDelete = { viewModel.deleteSymbol(it) })
                    }
                }
            }
        }
    }
}

@Composable
fun TableHeader() {
    Column {
        // ردیف ۱
        Row {
            HeaderCell("Symbols", 80.dp, 2)
            HeaderCell("Default Charts", 200.dp, 1)
            HeaderCell("Chosen Charts", 200.dp, 1)
            HeaderCell("ALARM", 320.dp, 1)
            HeaderCell("Over Checks", 80.dp, 1)
            HeaderCell("", 40.dp, 2) // ستون حذف
        }
        // ردیف ۲
        Row {
            HeaderCell("(Time)", 200.dp, 1, Color.LightGray)
            HeaderCell("(Time)", 200.dp, 1, Color.LightGray)
            HeaderCell("First | Next | Time | Price | RSI | Stoch | MACD | Mom", 320.dp, 1, Color.LightGray)
            HeaderCell("Journal", 80.dp, 1, Color.LightGray)
        }
        // ردیف ۳
        Row {
            HeaderCell("", 80.dp, 1)
            listOf("5m", "15m", "1H", "4H", "1D").forEach { HeaderCell(it, 40.dp, 1) }
            listOf("5m", "15m", "1H", "4H", "1D").forEach { HeaderCell(it, 40.dp, 1) }
            listOf("Firs", "Next", "Time", "Price", "RSI", "Stoch", "MACD", "Mom").forEach { HeaderCell(it, 40.dp, 1) }
            listOf("Num", "Times").forEach { HeaderCell(it, 40.dp, 1) }
            HeaderCell("Del", 40.dp, 1)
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
        Box(modifier = Modifier.width(80.dp).height(45.dp).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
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
        
        // دکمه حذف
        Box(modifier = Modifier.width(40.dp).height(45.dp).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
            IconButton(onClick = { onDelete(data) }, modifier = Modifier.size(20.dp)) {
                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red)
            }
        }
    }
}

@Composable
fun CellText(text: String, width: androidx.compose.ui.unit.Dp) {
    Box(modifier = Modifier.width(width).height(45.dp).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 10.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun CellCheckbox(checked: Boolean, width: androidx.compose.ui.unit.Dp, onChange: (Boolean) -> Unit) {
    Box(modifier = Modifier.width(width).height(45.dp).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
        Checkbox(checked = checked, onCheckedChange = onChange, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun CellEditable(value: String, width: androidx.compose.ui.unit.Dp, onChange: (String) -> Unit) {
    var txt by remember { mutableStateOf(value) }
    Box(modifier = Modifier.width(width).height(45.dp).border(0.5.dp, BorderGray).padding(2.dp), contentAlignment = Alignment.Center) {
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
    Column(modifier = Modifier.width(width).height(45.dp).border(0.5.dp, BorderGray), verticalArrangement = Arrangement.Center) {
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
