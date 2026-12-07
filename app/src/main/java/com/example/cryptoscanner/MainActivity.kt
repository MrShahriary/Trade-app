package com.example.cryptoscanner

import android.graphics.Paint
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
                val vm: TradeViewModel = viewModel(factory = TradeViewModelFactory(db.chartRowDao(), db.notificationDao(), applicationContext))
                TradeApp(vm)
            }
        }
    }
}

private val symbols = listOf("EURUSD", "GBPUSD", "USDJPY", "XAUUSD", "US30", "BTCUSDT", "ETHUSDT", "SOLUSDT")
private val symbolWidth = 72.dp
private val timeframeWidth = 52.dp
private val checkboxWidth = 40.dp
private val rowHeight = 40.dp
private val lineColor = Color(0xFF202020)

@Composable
private fun TradeApp(vm: TradeViewModel) {
    val groups by vm.groupedSymbols.collectAsState()
    var chartSelection by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showNotifications by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    LaunchedEffect(groups) { if (groups.isEmpty()) vm.checkAndInsertDefaults(false) else vm.preloadDefaultCharts(groups) }

    when {
        chartSelection != null -> ChartScreen(vm, chartSelection!!.first, chartSelection!!.second) { chartSelection = null }
        showNotifications -> NotificationsScreen(vm) { showNotifications = false }
        showSettings -> SimpleSettingsScreen { showSettings = false }
        else -> Column(Modifier.fillMaxSize().background(Color.White)) {
            Row(Modifier.fillMaxWidth().height(42.dp).background(Color(0xFFF2F2F2)).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Trade Assistant", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Row {
                    IconButton(onClick = { showNotifications = true }) { Icon(Icons.Default.Notifications, "Notifications") }
                    IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, "Settings") }
                }
            }
            if (showAddDialog) AddSymbolDialog(onDismiss = { showAddDialog = false }, onAdd = { vm.addSymbol(it); showAddDialog = false })
            Row(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
                Column {
                    TableHeader()
                    LazyColumn {
                        items(groups.toSortedMap().entries.toList(), key = { it.key }) { (symbol, rows) ->
                            SymbolTableRow(symbol, rows, vm, onChart = { filter -> chartSelection = symbol to filter }, onDelete = { vm.deleteSymbol(symbol) })
                        }
                        item {
                            Row {
                                Box(Modifier.width(symbolWidth).height(44.dp).border(1.dp, lineColor))
                                Box(Modifier.width(timeframeWidth).height(44.dp).border(1.dp, lineColor))
                                Box(Modifier.width(checkboxWidth * 2).height(44.dp).border(1.dp, lineColor), contentAlignment = Alignment.Center) {
                                    Box(Modifier.size(25.dp).clip(CircleShape).background(Color(0xFF168A45)).clickable { showAddDialog = true }, contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Add, "Add symbol", tint = Color.White)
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
private fun TableHeader() {
    val green = Color(0xFF08B320)
    val pale = Color(0xFFFFF0C9)
    val alarmWidth = 250.dp
    val newsWidth = 160.dp
    val regularWidth = 76.dp
    val overWidth = 128.dp
    Row(Modifier.height(126.dp).background(Color.White)) {
        HeaderCell("Symbols", symbolWidth, 126.dp, Color.LightGray)
        HeaderCell("Time\nFrames", timeframeWidth, 126.dp, Color.LightGray)
        HeaderCell("Default\nCharts", checkboxWidth, 126.dp, Color.LightGray)
        HeaderCell("Chosen\nCharts", checkboxWidth, 126.dp, Color.LightGray)
        Column {
            Row(Modifier.height(25.dp)) {
                HeaderCell("Eye Care", alarmWidth + newsWidth + regularWidth, 25.dp, green)
                HeaderCell("Stare to Monitor\nStick to Chart", overWidth, 25.dp, Color.Red)
            }
            Row(Modifier.height(101.dp)) {
                HeaderCell("First check", 76.dp, 101.dp, pale)
                Column {
                    HeaderCell("ALARMS", alarmWidth, 25.dp, Color(0xFF00D875))
                    Row {
                        HeaderCell("(Place)", 50.dp, 25.dp, Color(0xFF00D875))
                        HeaderCell("(Indicator)", 150.dp, 25.dp, Color(0xFF00D875))
                        HeaderCell("(Time)", 50.dp, 25.dp, Color(0xFF00D875))
                    }
                    Row {
                        listOf("Price", "RSI", "Stoch", "MACD", "Momentum").forEach { HeaderCell(it, 50.dp, 25.dp, Color(0xFFFFFF00)) }
                    }
                    HeaderCell("NEWS", newsWidth, 26.dp, Color(0xFFFFFF00))
                }
                HeaderCell("Regular\nChecks", regularWidth, 101.dp, pale)
                Column {
                    HeaderCell("Over checks &\nOver trades", overWidth, 50.dp, Color(0xFFFFB300))
                    Row {
                        HeaderCell("Times", 64.dp, 51.dp, Color(0xFFFFB300))
                        HeaderCell("Numbers", 64.dp, 51.dp, Color(0xFFFFB300))
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(label: String, width: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp, color: Color) {
    Box(Modifier.width(width).height(height).background(color).border(1.dp, Color.Black).padding(2.dp), contentAlignment = Alignment.Center) {
        Text(label, fontSize = 9.sp, lineHeight = 11.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SymbolTableRow(symbol: String, rows: List<ChartRowEntity>, vm: TradeViewModel, onChart: (String) -> Unit, onDelete: () -> Unit) {
    val ordered = rows.sortedBy { tableTimeframes.indexOf(it.timeframe).let { idx -> if (idx < 0) Int.MAX_VALUE else idx } }
    Row {
        Column(Modifier.width(symbolWidth)) {
            Box(Modifier.fillMaxWidth().height(rowHeight * ordered.size).border(1.dp, lineColor), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
                    Text(symbol, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("Df", color = Color.Blue, fontSize = 10.sp, modifier = Modifier.clickable { onChart("Df") })
                        Text("Ch", color = Color.Blue, fontSize = 10.sp, modifier = Modifier.clickable { onChart("Ch") })
                    }
                    Icon(Icons.Default.Delete, "Delete $symbol", tint = Color.Red, modifier = Modifier.size(18.dp).clickable { onDelete() })
                }
            }
        }
        Column(Modifier.width(timeframeWidth)) {
            ordered.forEach { row -> Cell(rowHeight) { Text(row.timeframe, fontSize = 10.sp, color = Color(0xFF163E78)) } }
        }
        Column(Modifier.width(checkboxWidth)) {
            ordered.forEach { row ->
                var checked by remember(row.id, row.isDefault) { mutableStateOf(row.isDefault) }
                Cell(rowHeight, onClick = { checked = !checked; vm.updateRow(row.copy(isDefault = checked)) }) {
                    Checkbox(checked, { checked = it; vm.updateRow(row.copy(isDefault = it)) }, modifier = Modifier.size(28.dp))
                }
            }
        }
        Column(Modifier.width(checkboxWidth)) {
            ordered.forEach { row ->
                var checked by remember(row.id, row.isChosen) { mutableStateOf(row.isChosen) }
                Cell(rowHeight, onClick = { checked = !checked; vm.updateRow(row.copy(isChosen = checked)) }) {
                    Checkbox(checked, { checked = it; vm.updateRow(row.copy(isChosen = it)) }, modifier = Modifier.size(28.dp))
                }
            }
        }
        Column(Modifier.width(76.dp)) {
            ordered.forEach { row ->
                Cell(rowHeight) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(row.firstCheckDate, fontSize = 8.sp, textAlign = TextAlign.Center)
                        Text(row.firstCheckTime, fontSize = 8.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        Column(Modifier.width(250.dp)) {
            ordered.forEach { row ->
                Row {
                    listOf(row.alarmPrice, row.alarmRsi, row.alarmStoch, row.alarmMacd, row.alarmMom).forEachIndexed { index, value ->
                        EditableCell(value, 50.dp, rowHeight) { text ->
                            vm.updateRow(when (index) {
                                0 -> row.copy(alarmPrice = text)
                                1 -> row.copy(alarmRsi = text)
                                2 -> row.copy(alarmStoch = text)
                                3 -> row.copy(alarmMacd = text)
                                else -> row.copy(alarmMom = text)
                            })
                        }
                    }
                }
                EditableCell(row.news, 250.dp, rowHeight) { vm.updateRow(row.copy(news = it)) }
            }
        }
        Column(Modifier.width(76.dp)) { ordered.forEach { row -> EditableCell(row.regularCheckNum, 76.dp, rowHeight) { vm.updateRow(row.copy(regularCheckNum = it)) } } }
        Column(Modifier.width(128.dp)) {
            ordered.forEach { row -> Row {
                EditableCell(row.timesTime, 64.dp, rowHeight) { vm.updateRow(row.copy(timesTime = it)) }
                EditableCell(row.numbers, 64.dp, rowHeight) { vm.updateRow(row.copy(numbers = it)) }
            } }
        }
    }
}

@Composable
private fun Cell(height: androidx.compose.ui.unit.Dp, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().height(height).border(1.dp, lineColor).then(if (onClick != null) Modifier.clickable { onClick() } else Modifier), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun EditableCell(value: String, width: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp, onChange: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    Box(Modifier.width(width).height(height).border(1.dp, lineColor).padding(horizontal = 3.dp), contentAlignment = Alignment.Center) {
        BasicTextField(text, { text = it; onChange(it) }, modifier = Modifier.fillMaxWidth(), textStyle = TextStyle(fontSize = 9.sp, textAlign = TextAlign.Center, color = Color.Black), singleLine = true)
    }
}

@Composable
private fun ChartScreen(vm: TradeViewModel, symbol: String, filter: String, onBack: () -> Unit) {
    val groups by vm.groupedSymbols.collectAsState()
    val rows = groups[symbol].orEmpty().sortedBy { tableTimeframes.indexOf(it.timeframe).let { idx -> if (idx < 0) Int.MAX_VALUE else idx } }
    val visible = when (filter) {
        "Df" -> rows.filter { it.isDefault }
        "Ch" -> rows.filter { it.isChosen }
        else -> rows.filter { it.timeframe == filter }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
            Text("$symbol Charts ($filter)", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        HorizontalDivider()
        LazyColumn(Modifier.fillMaxSize().padding(8.dp)) {
            items(visible, key = { it.id }) { row ->
                val candles = vm.chartFor(symbol, row.timeframe)
                Text(row.timeframe, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
                if (candles.isNullOrEmpty()) Text("Chart data is not available yet", color = Color.Gray, modifier = Modifier.padding(bottom = 12.dp))
                else AndroidView(factory = { context -> CandleStickChart(context).apply {
                    description.isEnabled = false
                    setDrawGridBackground(false)
                    xAxis.position = XAxis.XAxisPosition.BOTTOM
                    axisRight.isEnabled = false
                } }, update = { chart ->
                    val entries = candles.mapIndexed { index, candle -> CandleEntry(index.toFloat(), candle.high.toFloat(), candle.low.toFloat(), candle.open.toFloat(), candle.close.toFloat()) }
                    val dataSet = CandleDataSet(entries, "$symbol ${row.timeframe}").apply {
                        color = android.graphics.Color.DKGRAY
                        shadowColor = android.graphics.Color.GRAY
                        decreasingColor = android.graphics.Color.RED
                        increasingColor = android.graphics.Color.GREEN
                        decreasingPaintStyle = Paint.Style.FILL
                        increasingPaintStyle = Paint.Style.FILL
                        neutralColor = android.graphics.Color.BLUE
                        setDrawValues(false)
                    }
                    chart.data = CandleData(dataSet)
                    chart.invalidate()
                }, modifier = Modifier.fillMaxWidth().height(250.dp))
            }
        }
    }
}

@Composable
private fun NotificationsScreen(vm: TradeViewModel, onBack: () -> Unit) {
    val notifications by vm.notifications.collectAsState()
    Column {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
            Text("Notifications", fontWeight = FontWeight.Bold)
        }
        LazyColumn { items(notifications) { item -> ListItem(headlineContent = { Text("${item.symbol} - ${item.timeframe}") }, supportingContent = { Text(item.alarmName) }) } }
    }
}

@Composable
private fun SimpleSettingsScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
            Text("Settings", fontWeight = FontWeight.Bold)
        }
        Text("Indicator settings are available from the app preferences.", modifier = Modifier.padding(16.dp))
    }
}

@Composable
private fun AddSymbolDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val matches = symbols.filter { it.contains(query.trim(), ignoreCase = true) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Add symbol") }, text = {
        Column {
            OutlinedTextField(query, { query = it }, label = { Text("Search symbols") }, singleLine = true)
            LazyColumn(Modifier.heightIn(max = 220.dp)) {
                items(matches) { symbol -> Text(symbol, Modifier.fillMaxWidth().clickable { onAdd(symbol) }.padding(12.dp)) }
            }
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } })
}
