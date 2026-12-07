package com.example.cryptoscanner

import android.Manifest
import android.app.Activity
import android.graphics.Paint
import android.os.Build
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
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import com.github.mikephil.charting.charts.CandleStickChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.CandleData
import com.github.mikephil.charting.data.CandleDataSet
import com.github.mikephil.charting.data.CandleEntry
import android.media.RingtoneManager

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2001)
        }
        val db = AppDatabase.getDatabase(applicationContext)
        setContent {
            MaterialTheme {
                val vm: TradeViewModel = viewModel(factory = TradeViewModelFactory(db.chartRowDao(), db.notificationDao(), applicationContext))
                TradeApp(vm)
            }
        }
    }
}

private val availableSymbols = listOf("EURUSD", "GBPUSD", "USDJPY", "XAUUSD", "US30", "BTCUSDT", "ETHUSDT", "SOLUSDT")
private val symbolWidth = 72.dp
private val timeframeWidth = 52.dp
private val checkboxWidth = 40.dp
private val rowHeight = 40.dp
private val grid = Color(0xFF202020)

@Composable
private fun TradeApp(vm: TradeViewModel) {
    val groups by vm.groupedSymbols.collectAsState()
    var chartSelection by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showNotifications by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    LaunchedEffect(groups.keys.toList()) {
        if (groups.isEmpty()) vm.checkAndInsertDefaults(false)
        else { vm.preloadDefaultCharts(groups); vm.refreshNewsForSymbols(groups) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60 * 60 * 1000L)
            vm.refreshNewsForSymbols(vm.groupedSymbols.first(), force = true)
        }
    }
    when {
        chartSelection != null -> ChartScreen(vm, chartSelection!!.first, chartSelection!!.second) { chartSelection = null }
        showNotifications -> NotificationsScreen(vm) { showNotifications = false }
        showSettings -> NewsSettingsScreen(vm) { showSettings = false }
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
                            SymbolTableRow(symbol, rows, vm, onChart = { chartSelection = symbol to it }, onDelete = { vm.deleteSymbol(symbol) })
                        }
                        item {
                            Row {
                                Box(Modifier.width(symbolWidth).height(44.dp).border(1.dp, grid))
                                Box(Modifier.width(timeframeWidth).height(44.dp).border(1.dp, grid))
                                Box(Modifier.width(checkboxWidth * 2).height(44.dp).border(1.dp, grid), contentAlignment = Alignment.Center) {
                                    Box(Modifier.size(25.dp).clip(CircleShape).background(Color(0xFF168A45)).clickable { showAddDialog = true }, contentAlignment = Alignment.Center) { Icon(Icons.Default.Add, "Add symbol", tint = Color.White) }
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
    val alarmWidth = 250.dp; val newsWidth = 160.dp; val regularWidth = 76.dp; val overWidth = 128.dp
    Row(Modifier.height(126.dp).background(Color.White)) {
        HeaderCell("Symbols", symbolWidth, 126.dp, Color.LightGray)
        HeaderCell("Time\nFrames", timeframeWidth, 126.dp, Color.LightGray)
        HeaderCell("Default\nCharts", checkboxWidth, 126.dp, Color.LightGray)
        HeaderCell("Chosen\nCharts", checkboxWidth, 126.dp, Color.LightGray)
        Column {
            Row(Modifier.height(25.dp)) {
                HeaderCell("Eye Care", alarmWidth + newsWidth + regularWidth, 25.dp, Color(0xFF08B320))
                HeaderCell("Stare to Monitor\nStick to Chart", overWidth, 25.dp, Color.Red)
            }
            Row(Modifier.height(101.dp)) {
                HeaderCell("First check", 76.dp, 101.dp, Color(0xFFFFF0C9))
                Column {
                    HeaderCell("ALARMS", alarmWidth, 25.dp, Color(0xFF00D875))
                    Row { HeaderCell("(Place)", 50.dp, 25.dp, Color(0xFF00D875)); HeaderCell("(Indicator)", 150.dp, 25.dp, Color(0xFF00D875)); HeaderCell("(Time)", 50.dp, 25.dp, Color(0xFF00D875)) }
                    Row { listOf("Price", "RSI", "Stoch", "MACD", "Momentum").forEach { HeaderCell(it, 50.dp, 25.dp, Color.Yellow) } }
                    HeaderCell("NEWS", newsWidth, 26.dp, Color.Yellow)
                }
                HeaderCell("Regular\nChecks", regularWidth, 101.dp, Color(0xFFFFF0C9))
                Column { HeaderCell("Over checks &\nOver trades", overWidth, 50.dp, Color(0xFFFFB300)); Row { HeaderCell("Times", 64.dp, 51.dp, Color(0xFFFFB300)); HeaderCell("Numbers", 64.dp, 51.dp, Color(0xFFFFB300)) } }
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
        Box(Modifier.width(symbolWidth).height(rowHeight * ordered.size).border(1.dp, grid), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
                Text(symbol, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) { Text("Df", color = Color.Blue, fontSize = 10.sp, modifier = Modifier.clickable { onChart("Df") }); Text("Ch", color = Color.Blue, fontSize = 10.sp, modifier = Modifier.clickable { onChart("Ch") }) }
                Icon(Icons.Default.Delete, "Delete $symbol", tint = Color.Red, modifier = Modifier.size(18.dp).clickable { onDelete() })
            }
        }
        Column(Modifier.width(timeframeWidth)) { ordered.forEach { row -> Cell(rowHeight) { Text(row.timeframe, fontSize = 10.sp, color = Color(0xFF163E78)) } } }
        Column(Modifier.width(checkboxWidth)) { ordered.forEach { row ->
            var checked by remember(row.id, row.isDefault) { mutableStateOf(row.isDefault) }
            Cell(rowHeight, onClick = { checked = !checked; vm.updateRow(row.copy(isDefault = checked)) }) { Checkbox(checked, { checked = it; vm.updateRow(row.copy(isDefault = it)) }, modifier = Modifier.size(28.dp)) }
        } }
        Column(Modifier.width(checkboxWidth)) { ordered.forEach { row ->
            var checked by remember(row.id, row.isChosen) { mutableStateOf(row.isChosen) }
            Cell(rowHeight, onClick = { checked = !checked; vm.updateRow(row.copy(isChosen = checked)) }) { Checkbox(checked, { checked = it; vm.updateRow(row.copy(isChosen = it)) }, modifier = Modifier.size(28.dp)) }
        } }
        Column(Modifier.width(76.dp)) { ordered.forEach { row -> Cell(rowHeight) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(row.firstCheckDate, fontSize = 8.sp); Text(row.firstCheckTime, fontSize = 8.sp) } } } }
        Column(Modifier.width(250.dp)) { ordered.forEach { row -> Row {
            listOf(row.alarmPrice, row.alarmRsi, row.alarmStoch, row.alarmMacd, row.alarmMom).forEachIndexed { index, value -> EditableCell(value, 50.dp, rowHeight) { text ->
                vm.updateRow(when (index) { 0 -> row.copy(alarmPrice = text); 1 -> row.copy(alarmRsi = text); 2 -> row.copy(alarmStoch = text); 3 -> row.copy(alarmMacd = text); else -> row.copy(alarmMom = text) })
            } }
        } } }
        val news = ordered.firstOrNull { it.news.isNotBlank() }?.news.orEmpty()
        Box(Modifier.width(160.dp).height(rowHeight * ordered.size).border(1.dp, grid).verticalScroll(rememberScrollState()).padding(4.dp), contentAlignment = Alignment.TopCenter) {
            Text(news.ifBlank { "—" }, fontSize = 9.sp, lineHeight = 13.sp, textAlign = TextAlign.Center, color = if (news.isBlank()) Color.Gray else Color(0xFF9B1C1C))
        }
        Column(Modifier.width(76.dp)) { ordered.forEach { row -> EditableCell(row.regularCheckNum, 76.dp, rowHeight) { vm.updateRow(row.copy(regularCheckNum = it)) } } }
        Column(Modifier.width(128.dp)) { ordered.forEach { row -> Row { EditableCell(row.timesTime, 64.dp, rowHeight) { vm.updateRow(row.copy(timesTime = it)) }; EditableCell(row.numbers, 64.dp, rowHeight) { vm.updateRow(row.copy(numbers = it)) } } } }
    }
}

@Composable
private fun Cell(height: androidx.compose.ui.unit.Dp, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().height(height).border(1.dp, grid).then(if (onClick != null) Modifier.clickable { onClick() } else Modifier), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun EditableCell(value: String, width: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp, onChange: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    Box(Modifier.width(width).height(height).border(1.dp, grid).padding(horizontal = 3.dp), contentAlignment = Alignment.Center) {
        BasicTextField(text, { text = it; onChange(it) }, modifier = Modifier.fillMaxWidth(), textStyle = TextStyle(fontSize = 9.sp, textAlign = TextAlign.Center, color = Color.Black), singleLine = true)
    }
}

@Composable
private fun ChartScreen(vm: TradeViewModel, symbol: String, filter: String, onBack: () -> Unit) {
    val groups by vm.groupedSymbols.collectAsState(); val cache by vm.chartCache.collectAsState()
    val rows = groups[symbol].orEmpty().sortedBy { tableTimeframes.indexOf(it.timeframe).let { idx -> if (idx < 0) Int.MAX_VALUE else idx } }
    val visible = when (filter) { "Df" -> rows.filter { it.isDefault }; "Ch" -> rows.filter { it.isChosen }; else -> rows.filter { it.timeframe == filter } }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }; Text("$symbol Charts ($filter)", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        HorizontalDivider()
        LazyColumn(Modifier.fillMaxSize().padding(8.dp)) { items(visible, key = { it.id }) { row ->
            val candles = vm.chartFor(symbol, row.timeframe)
            Text(row.timeframe, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
            if (candles.isNullOrEmpty()) Text("Chart data is not available yet", color = Color.Gray)
            else AndroidView(factory = { CandleStickChart(it).apply { description.isEnabled = false; setDrawGridBackground(false); xAxis.position = XAxis.XAxisPosition.BOTTOM; axisRight.isEnabled = false } }, update = { chart ->
                val entries = candles.mapIndexed { index, c -> CandleEntry(index.toFloat(), c.high.toFloat(), c.low.toFloat(), c.open.toFloat(), c.close.toFloat()) }
                val set = CandleDataSet(entries, "$symbol ${row.timeframe}").apply { color = android.graphics.Color.DKGRAY; shadowColor = android.graphics.Color.GRAY; decreasingColor = android.graphics.Color.RED; increasingColor = android.graphics.Color.GREEN; decreasingPaintStyle = Paint.Style.FILL; increasingPaintStyle = Paint.Style.FILL; neutralColor = android.graphics.Color.BLUE; setDrawValues(false) }
                chart.data = CandleData(set); chart.invalidate()
            }, modifier = Modifier.fillMaxWidth().height(250.dp))
        } } }
}

@Composable
private fun NotificationsScreen(vm: TradeViewModel, onBack: () -> Unit) {
    val notifications by vm.notifications.collectAsState()
    Column { Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }; Text("Notifications", fontWeight = FontWeight.Bold) }; LazyColumn { items(notifications) { item -> ListItem(headlineContent = { Text("${item.symbol} - ${item.timeframe}") }, supportingContent = { Text(item.alarmName) }) } } }
}

@Composable
private fun NewsSettingsScreen(vm: TradeViewModel, onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("news_alert_settings", android.content.Context.MODE_PRIVATE) }
    var notifications by remember { mutableStateOf(prefs.getBoolean("notification_enabled", true)) }
    var alarm by remember { mutableStateOf(prefs.getBoolean("alarm_enabled", true)) }
    var lead by remember { mutableStateOf(prefs.getString("minutes_before", "10") ?: "10") }
    val alarmDefault = remember { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)?.toString().orEmpty() }
    val notificationDefault = remember { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)?.toString().orEmpty() }
    val soundOptions = listOf("Alarm sound" to alarmDefault, "Notification sound" to notificationDefault, "Silent" to "")
    var selectedSound by remember { mutableStateOf(prefs.getString("sound_uri", "") ?: "") }
    var menuOpen by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }; Text("News alert settings", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) { Text("News notifications"); Switch(notifications, { notifications = it }) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) { Text("News alarm sound"); Switch(alarm, { alarm = it }) }
        OutlinedTextField(lead, { lead = it.filter(Char::isDigit).take(3) }, label = { Text("Alert minutes before news") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
        Spacer(Modifier.height(12.dp))
        Box {
            OutlinedButton(onClick = { menuOpen = true }) { Text("Sound: ${soundOptions.firstOrNull { it.second == selectedSound }?.first ?: "Alarm sound"}") }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) { soundOptions.forEach { (label, uri) -> DropdownMenuItem(text = { Text(label) }, onClick = { selectedSound = uri; menuOpen = false }) } }
        }
        Spacer(Modifier.height(20.dp))
        Button(onClick = { vm.saveNewsSettings(notifications, alarm, lead.toIntOrNull() ?: 10, selectedSound); onBack() }, modifier = Modifier.fillMaxWidth()) { Text("Save") }
        Text("Only high-impact (red) calendar events are used. The table shows currency and Iran time only. Alerts require network access and notification permission.", modifier = Modifier.padding(top = 16.dp), color = Color.Gray, fontSize = 12.sp)
    }
}

@Composable
private fun AddSymbolDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val matches = availableSymbols.filter { it.contains(query.trim(), ignoreCase = true) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Add symbol") }, text = { Column { OutlinedTextField(query, { query = it }, label = { Text("Search symbols") }, singleLine = true); LazyColumn(Modifier.heightIn(max = 220.dp)) { items(matches) { symbol -> Text(symbol, Modifier.fillMaxWidth().clickable { onAdd(symbol) }.padding(12.dp)) } } } }, confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } })
}
