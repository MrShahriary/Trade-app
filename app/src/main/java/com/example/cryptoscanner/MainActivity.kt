package com.example.cryptoscanner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFFF5F5F5)
                ) {
                    ExcelLikeScreen()
                }
            }
        }
    }
}

@Composable
fun ExcelLikeScreen() {
    // یک لیست موقت برای نمایش (بعداً به دیتابیس وصل می‌شود)
    val symbols = listOf("EURUSD", "GBPUSD", "XAUUSD", "US30", "BTCUSDT")
    
    Column(modifier = Modifier.fillMaxSize().padding(8.dp)) {
        Text("Trade Scanner Dashboard", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.Black)
        Spacer(modifier = Modifier.height(8.dp))

        // اسکرول افقی و عمودی برای جدول
        Box(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(rememberScrollState())
                .verticalScroll(rememberScrollState())
                .border(1.dp, Color.Gray)
        ) {
            Column {
                // هدر جدول
                TableRow(
                    cells = listOf(
                        "Symbol", "5m", "15m", "1H", "4H", "1D", // پیش‌فرض
                        "Next Check", "Price", "RSI", "Stoch", "MACD", "Mom", "Over Check"
                    ),
                    isHeader = true
                )

                // ردیف‌های داده
                symbols.forEach { symbol ->
                    TableRow(
                        cells = listOf(
                            symbol, "☑", "☐", "☐", "☐", "☐", 
                            "2026.12.05\n14:30", "", "", "", "", "", "0 | -"
                        ),
                        isHeader = false
                    )
                }
            }
        }
    }
}

@Composable
fun TableRow(cells: List<String>, isHeader: Boolean = false) {
    Row(
        modifier = Modifier
            .background(if (isHeader) Color(0xFFE0E0E0) else Color.White)
            .border(0.5.dp, Color.LightGray)
    ) {
        cells.forEachIndexed { index, text ->
            val width = when {
                index == 0 -> 90.dp // عرض ستون نماد
                index == 6 -> 100.dp // عرض ستون تاریخ
                else -> 50.dp
            }
            
            Box(
                modifier = Modifier
                    .width(width)
                    .height(if (isHeader) 40.dp else 50.dp)
                    .border(0.5.dp, Color.LightGray)
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = text,
                    fontSize = if (isHeader) 12.sp else 11.sp,
                    fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                    color = Color.Black,
                    maxLines = 2
                )
            }
        }
    }
}
