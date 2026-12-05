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
                val viewModel: TradeViewModel = viewModel(
                    factory = TradeViewModelFactory(db.symbolDao())
                )
                Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
                    ExcelTableScreen(viewModel)
                }
            }
        }
    }
}

@Composable
fun ExcelTableScreen(viewModel: TradeViewModel) {
    val symbols by viewModel.symbols.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var newSymbolName by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().padding(4.dp)) {
        // هدر بالای صفحه
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Trade App", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            IconButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add", tint = Color.Blue)
            }
        }

        // دیالوگ اضافه کردن نماد
        if (showAddDialog) {
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text("Add Symbol") },
                text = {
                    OutlinedTextField(
                        value = newSymbolName,
                        onValueChange = { newSymbolName = it },
                        label = { Text("e.g. BTCUSDT, EURUSD") }
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (newSymbolName.isNotBlank()) {
                            viewModel.addSymbol(newSymbolName.uppercase())
                            newSymbolName = ""
                            showAddDialog = false
                        }
                    }) { Text("Add") }
                },
                dismissButton = {
                    TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
                }
            )
        }

        // جدول (با اسکرول افقی)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(rememberScrollState())
        ) {
            Column {
                TableHeader()
                LazyColumn {
                    items(symbols, key = { it.id }) { symbol ->
                        TableRow(symbol, onUpdate = { viewModel.updateSymbol(it) })
                    }
                }
            }
        }
    }
}

@Composable
fun TableHeader() {
    Column {
        Row {
            HeaderCell("", 100.dp, 1)
            HeaderCell("Default Charts", 250.dp, 1)
            HeaderCell("Chosen Charts", 250.dp, 1)
            HeaderCell("ALARM", 350.dp, 1)
            HeaderCell("Over Checks", 100.dp, 1)
        }
        Row {
            HeaderCell("Symbols", 100.dp, 2)
            HeaderCell("(Time)", 250.dp, 1, color = Color(0xFFE0E0E0))
            HeaderCell("(Time)", 250.dp, 1, color = Color(0xFFE0E0E0))
            HeaderCell("(Time) | (Price) | (Indicator)", 350.dp, 1, color = Color(0xFFE0E0E0))
            HeaderCell("Journal", 100.dp, 1)
        }
        Row {
            HeaderCell("", 100.dp, 1)
            listOf("5m", "15m", "1H", "4H", "1D").forEach { HeaderCell(it, 50.dp, 1) }
            listOf("5m", "15m", "1H", "4H", "1D").forEach { HeaderCell(it, 50.dp, 1) }
            HeaderCell("Firs check", 50.dp, 1)
            HeaderCell("Next Check", 50.dp, 1)
            listOf("Time", "Price", "RSI", "Stoch", "MACD", "Momentum").forEach { HeaderCell(it, 50.dp, 1) }
            HeaderCell("Numbers", 50.dp, 1)
            HeaderCell("Times", 50.dp, 1)
        }
    }
}

@Composable
fun HeaderCell(text: String, width: androidx.compose.ui.unit.Dp, rowSpan: Int = 1, color: Color = Color(0xFFCCCCCC)) {
    Box(
        modifier = Modifier
            .width(width)
            .height((30 * rowSpan).dp)
            .background(color)
            .border(0.5.dp, Color.Gray),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
fun TableRow(data: SymbolEntity, onUpdate: (SymbolEntity) -> Unit) {
    Row {
        Cell(data.symbol, 100.dp, true)
        
        // Default Checkboxes
        listOf(data.d5m, data.d15m, data.d1h, data.d4h, data.d1d).forEachIndexed { index, isChecked ->
            CellCheckbox(isChecked, 50.dp) { 
                val updated = when(index) {
                    0 -> data.copy(d5m = it)
                    1 -> data.copy(d15m = it)
                    2 -> data.copy(d1h = it)
                    3 -> data.copy(d4h = it)
                    4 -> data.copy(d1d = it)
                    else -> data
                }
                onUpdate(updated)
            }
        }
        
        // Chosen Checkboxes
        listOf(data.c5m, data.c15m, data.c1h, data.c4h, data.c1d).forEachIndexed { index, isChecked ->
            CellCheckbox(isChecked, 50.dp) { 
                val updated = when(index) {
                    0 -> data.copy(c5m = it)
                    1 -> data.copy(c15m = it)
                    2 -> data.copy(c1h = it)
                    3 -> data.copy(c4h = it)
                    4 -> data.copy(c1d = it)
                    else -> data
                }
                onUpdate(updated)
            }
        }
        
        // First Check
        CellDateTime(data.firstCheckDate, data.firstCheckTime, 50.dp) { date, time ->
            onUpdate(data.copy(firstCheckDate = date, firstCheckTime = time))
        }
        
        // Next Check
        CellDateTime(data.nextCheckDate, data.nextCheckTime, 50.dp) { date, time ->
            onUpdate(data.copy(nextCheckDate = date, nextCheckTime = time))
        }
        
        // Alarms
        CellEditable(data.alarmTime, 50.dp) { onUpdate(data.copy(alarmTime = it)) }
        CellEditable(data.alarmPrice, 50.dp) { onUpdate(data.copy(alarmPrice = it)) }
        CellEditable(data.alarmRsi, 50.dp) { onUpdate(data.copy(alarmRsi = it)) }
        CellEditable(data.alarmStoch, 50.dp) { onUpdate(data.copy(alarmStoch = it)) }
        CellEditable(data.alarmMacd, 50.dp) { onUpdate(data.copy(alarmMacd = it)) }
        CellEditable(data.alarmMom, 50.dp) { onUpdate(data.copy(alarmMom = it)) }
        
        // Journal
        Cell(data.overChecksCount.toString(), 50.dp)
        Cell(data.overChecksTimes, 50.dp)
    }
}

@Composable
fun Cell(text: String, width: androidx.compose.ui.unit.Dp, isBold: Boolean = false) {
    Box(
        modifier = Modifier.width(width).height(45.dp).border(0.5.dp, Color.LightGray).padding(2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 11.sp, fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal, textAlign = TextAlign.Center)
    }
}

@Composable
fun CellCheckbox(isChecked: Boolean, width: androidx.compose.ui.unit.Dp, onCheckedChange: (Boolean) -> Unit) {
    Box(
        modifier = Modifier.width(width).height(45.dp).border(0.5.dp, Color.LightGray),
        contentAlignment = Alignment.Center
    ) {
        Checkbox(checked = isChecked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun CellEditable(value: String, width: androidx.compose.ui.unit.Dp, onValueChange: (String) -> Unit) {
    var text by remember { mutableStateOf(value) }
    
    Box(
        modifier = Modifier.width(width).height(45.dp).border(0.5.dp, Color.LightGray).padding(2.dp),
        contentAlignment = Alignment.Center
    ) {
        BasicTextField(
            value = text,
            onValueChange = { 
                text = it
                onValueChange(it)
            },
            textStyle = TextStyle(fontSize = 11.sp, textAlign = TextAlign.Center, color = Color.Black),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun CellDateTime(date: String, time: String, width: androidx.compose.ui.unit.Dp, onValueChange: (String, String) -> Unit) {
    var d by remember { mutableStateOf(date) }
    var t by remember { mutableStateOf(time) }

    Column(
        modifier = Modifier.width(width).height(45.dp).border(0.5.dp, Color.LightGray),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BasicTextField(
            value = d,
            onValueChange = { 
                d = it
                onValueChange(d, t)
            },
            textStyle = TextStyle(fontSize = 9.sp, textAlign = TextAlign.Center, color = Color.Black),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)
        )
        Divider(color = Color.LightGray, thickness = 0.5.dp)
        BasicTextField(
            value = t,
            onValueChange = { 
                t = it
                onValueChange(d, t)
            },
            textStyle = TextStyle(fontSize = 9.sp, textAlign = TextAlign.Center, color = Color.Black),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)
        )
    }
}
