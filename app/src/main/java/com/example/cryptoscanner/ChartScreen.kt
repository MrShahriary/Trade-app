package com.example.cryptoscanner

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.github.mikephil.charting.charts.CandleStickChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.CandleData
import com.github.mikephil.charting.data.CandleDataSet
import com.github.mikephil.charting.data.CandleEntry

@Composable
fun SymbolChartScreen(symbol: String, onBack: () -> Unit) {
    val timeframes = listOf("1d", "4h", "1h", "15m", "5m", "1m")
    var chartsData by remember { mutableStateOf<Map<String, List<Candle>>>(emptyMap()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(symbol) {
        isLoading = true
        val data = mutableMapOf<String, List<Candle>>()
        for (tf in timeframes) {
            val candles = DataFetcher.fetchCandles(symbol, tf)
            if (candles.isNotEmpty()) data[tf] = candles
        }
        chartsData = data
        isLoading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(50.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Text(
                "$symbol Charts",
                fontSize = 18.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
            )
        }
        Divider(color = Color.LightGray, thickness = 1.dp)

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                items(timeframes) { tf ->
                    val candles = chartsData[tf]
                    if (candles != null) {
                        Text(
                            tf.uppercase(),
                            fontSize = 16.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                        AndroidView(
                            factory = { context ->
                                CandleStickChart(context).apply {
                                    description.isEnabled = false
                                    setDrawGridBackground(false)
                                    xAxis.position = XAxis.XAxisPosition.BOTTOM
                                    axisRight.isEnabled = false
                                }
                            },
                            update = { chart ->
                                val entries = candles.mapIndexed { index, candle ->
                                    CandleEntry(
                                        index.toFloat(),
                                        candle.high.toFloat(),
                                        candle.low.toFloat(),
                                        candle.open.toFloat(),
                                        candle.close.toFloat()
                                    )
                                }
                                val dataSet = CandleDataSet(entries, "$symbol $tf").apply {
                                    color = Color.DarkGray.hashCode()
                                    shadowColor = Color.Gray.hashCode()
                                    decreasingColor = Color.Red.hashCode()
                                    increasingColor = Color.Green.hashCode()
                                    neutralColor = Color.Blue.hashCode()
                                    setDrawValues(false)
                                }
                                chart.data = CandleData(dataSet)
                                chart.invalidate()
                            },
                            modifier = Modifier.fillMaxWidth().height(250.dp)
                        )
                    } else {
                        Text(
                            "No data for ${tf.uppercase()}",
                            color = Color.Red,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
