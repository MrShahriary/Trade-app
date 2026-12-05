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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Room
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest

class TradeViewModel(db: AppDatabase) : ViewModel() {
    private val dao = db.symbolDao()
    private val _symbols = MutableStateFlow<List<SymbolEntity>>(emptyList())
    val symbols: StateFlow<List<SymbolEntity>> = _symbols

    init {
        // در یک پروژه واقعی از viewModelScope استفاده می‌شود، اینجا ساده‌سازی شده
    }

    fun addSymbol(symbol: String) {
        // دیتابیس در فاز بعدی وصل می‌شود. فعلاً فقط UI تست می‌شود.
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
                    ExcelTableScreen()
                }
            }
        }
    }
}

@Composable
fun ExcelTableScreen() {
    // دیتای تستی برای نمایش دقیق ساختار اکسل
    val testData = listOf(
        SymbolEntity(symbol = "EURUSD", d5m = true, c5m = true, firstCheckDate = "2026.12.05", firstCheckTime = "10:00", nextCheckDate = "2026.12.05", nextCheckTime = "14:30", alarmRsi = "63", alarmPrice = "5630.8"),
        SymbolEntity(symbol = "XAUUSD")
    )

    Column(modifier = Modifier.fillMaxSize().padding(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Trade App", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            IconButton(onClick = { /* افزودن نماد */ }) {
                Icon(Icons.Default.Add, contentDescription = "Add", tint = Color.Blue)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(rememberScrollState())
        ) {
            Column {
                // هدر اکسل دقیقاً طبق عکس
                TableHeader()
                
                LazyColumn {
                    items(testData) { data ->
                        TableRow(data)
                    }
                }
            }
        }
    }
}

@Composable
fun TableHeader() {
    Column {
        // ردیف اول: گروه‌ها
        Row {
            HeaderCell("", 100.dp, 1)
            HeaderCell("Default Charts", 250.dp, 1)
            HeaderCell("Chosen Charts", 250.dp, 1)
            HeaderCell("ALARM", 350.dp, 1)
            HeaderCell("Over Checks", 100.dp, 1)
        }
        // ردیف دوم: زیرگروه‌ها
        Row {
            HeaderCell("Symbols", 100.dp, 2)
            HeaderCell("(Time)", 250.dp, 1, color = Color(0xFFE0E0E0))
            HeaderCell("(Time)", 250.dp, 1, color = Color(0xFFE0E0E0))
            HeaderCell("(Time) | (Price) | (Indicator)", 350.dp, 1, color = Color(0xFFE0E0E0))
            HeaderCell("Journal", 100.dp, 1)
        }
        // ردیف سوم: ستون‌های اصلی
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
fun TableRow(data: SymbolEntity) {
    Row {
        // نماد
        Cell(data.symbol, 100.dp, true)
        // تیک‌های پیش‌فرض
        listOf(data.d5m, data.d15m, data.d1h, data.d4h, data.d1d).forEach { CellCheckbox(it, 50.dp) }
        // تیک‌های منتخب
        listOf(data.c5m, data.c15m, data.c1h, data.c4h, data.c1d).forEach { CellCheckbox(it, 50.dp) }
        
        // First Check (تاریخ بالا، ساعت پایین)
        CellDateTime(data.firstCheckDate, data.firstCheckTime, 50.dp)
        
        // Next Check (تاریخ بالا، ساعت پایین)
        CellDateTime(data.nextCheckDate, data.nextCheckTime, 50.dp)
        
        // آلارم‌ها (متنی)
        Cell(data.alarmTime, 50.dp)
        Cell(data.alarmPrice, 50.dp)
        Cell(data.alarmRsi, 50.dp)
        Cell(data.alarmStoch, 50.dp)
        Cell(data.alarmMacd, 50.dp)
        Cell(data.alarmMom, 50.dp)
        
        // ژورنال
        Cell("${data.overChecksCount}", 50.dp)
        Cell(data.overChecksTimes, 50.dp)
    }
}

@Composable
fun Cell(text: String, width: androidx.compose.ui.unit.Dp, isBold: Boolean = false) {
    Box(
        modifier = Modifier
            .width(width)
            .height(45.dp)
            .border(0.5.dp, Color.LightGray)
            .padding(2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 11.sp, fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal, textAlign = TextAlign.Center)
    }
}

@Composable
fun CellCheckbox(isChecked: Boolean, width: androidx.compose.ui.unit.Dp) {
    Box(
        modifier = Modifier
            .width(width)
            .height(45.dp)
            .border(0.5.dp, Color.LightGray),
        contentAlignment = Alignment.Center
    ) {
        Checkbox(checked = isChecked, onCheckedChange = { /* آپدیت دیتابیس */ })
    }
}

@Composable
fun CellDateTime(date: String, time: String, width: androidx.compose.ui.unit.Dp) {
    Column(
        modifier = Modifier
            .width(width)
            .height(45.dp)
            .border(0.5.dp, Color.LightGray),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // تاریخ با کیبورد عددی
        TextField(
            value = date,
            onValueChange = { /* آپدیت تاریخ */ },
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, textAlign = TextAlign.Center),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().height(22.dp),
            colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
        )
        // ساعت ۲۴ ساعته
        TextField(
            value = time,
            onValueChange = { /* آپدیت ساعت */ },
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 10.sp, textAlign = TextAlign.Center),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().height(22.dp),
            colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent)
        )
    }
}
