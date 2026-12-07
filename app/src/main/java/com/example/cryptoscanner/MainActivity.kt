package com.example.cryptoscanner

import android.Manifest
import android.graphics.Paint
import android.media.RingtoneManager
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
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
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
private val symbolWidth = 80.dp
private val defaultChartsWidth = 77.dp
private val chosenChartsWidth = 77.dp
private val rowHeight = 40.dp
private val firstCheckWidth = 90.dp
private val placeWidth = 66.dp
private val indicatorWidth = 60.dp
private val nextCheckWidth = 116.dp
private val regularWidth = 84.dp
private val releaseWidth = 85.dp
private val overCellWidth = 83.dp
private val alarmWidth = placeWidth + indicatorWidth * 5 + nextCheckWidth
private val grid = Color(0xFF202020)
private const val defaultBanner = "ترید کاری بصری هست باید از چشمات مراقبت کنی (تا گرفتار بازی از پیش بازنده کنترل روان و سرمایه و تکنیکال نشی)"

@Composable
private fun TradeApp(vm: TradeViewModel) {
    val groups by vm.groupedSymbols.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("trade_ui_settings", android.content.Context.MODE_PRIVATE) }
    var banner by remember { mutableStateOf(prefs.getString("care_banner", defaultBanner) ?: defaultBanner) }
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
            vm.refreshNewsForSymbols(vm.groupedSymbols.value, force = true)
        }
    }

    when {
        chartSelection != null -> ChartScreen(vm, chartSelection!!.first, chartSelection!!.second) { chartSelection = null }
        showNotifications -> NotificationsScreen(vm) { showNotifications = false }
        showSettings -> NewsSettingsScreen(vm) { showSettings = false }
        else -> Column(Modifier.fillMaxSize().background(Color.White), horizontalAlignment = Alignment.Start) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 34.dp).background(Color.Black).border(1.dp, grid).padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = banner,
                    onValueChange = { banner = it; prefs.edit().putString("care_banner", it).apply() },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, textDirection = TextDirection.Rtl),
                    singleLine = false
                )
            }
            Row(
                Modifier.fillMaxWidth().height(42.dp).background(Color.Black).padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(Modifier.width(48.dp))
                Text("Trade Assistant", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Row {
                    IconButton(onClick = { showNotifications = true }) { Icon(Icons.Default.Notifications, "Notifications", tint = Color.White) }
                    IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, "Settings", tint = Color.White) }
                }
            }
            if (showAddDialog) AddSymbolDialog(onDismiss = { showAddDialog = false }, onAdd = { vm.addSymbol(it); showAddDialog = false })
            Row(Modifier.fillMaxSize().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.Start) {
                Column(Modifier.wrapContentWidth(Alignment.Start), horizontalAlignment = Alignment.Start) {
                    TableHeader()
                    LazyColumn(horizontalAlignment = Alignment.Start) {
                        groups.toSortedMap().forEach { (symbol, rows) ->
                            item(key = "symbol-$symbol") {
                                SymbolTableRow(symbol, rows, vm, onChart = { chartSelection = symbol to it }, onDelete = { vm.deleteSymbol(symbol) })
                            }
                            item(key = "news-$symbol") {
                                NewsRow(symbolNews(rows), leftWidth = symbolWidth + defaultChartsWidth + chosenChartsWidth + firstCheckWidth)
                            }
                        }
                        item(key = "add-symbol-row") {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Start) {
                                Box(Modifier.width(symbolWidth).height(44.dp).border(1.dp, grid))
                                Box(Modifier.width(defaultChartsWidth).height(44.dp).border(1.dp, grid))
                                Box(Modifier.width(chosenChartsWidth).height(44.dp).border(1.dp, grid))
                                Box(Modifier.width(firstCheckWidth + alarmWidth + regularWidth + releaseWidth + overCellWidth * 2).height(44.dp).border(1.dp, grid), contentAlignment = Alignment.CenterStart) {
                                    Box(Modifier.padding(start = 8.dp).size(28.dp).clip(CircleShape).background(Color(0xFF168A45)).clickable { showAddDialog = true }, contentAlignment = Alignment.Center) {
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

private fun symbolNews(rows: List<ChartRowEntity>): String = rows.firstOrNull { it.news.isNotBlank() }?.news.orEmpty()

@Composable
private fun TableHeader() {
    Row(Modifier.height(126.dp).background(Color.White), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.Start) {
        HeaderCell("Symbols", symbolWidth, 126.dp, Color.LightGray)
        HeaderCell("Default\nCharts", defaultChartsWidth, 126.dp, Color.LightGray)
        HeaderCell("Chosen\nCharts", chosenChartsWidth, 126.dp, Color.LightGray)
        Column {
            Row(Modifier.height(25.dp), horizontalArrangement = Arrangement.Start) {
                HeaderCell("Eye Care", firstCheckWidth + alarmWidth + regularWidth + releaseWidth, 25.dp, Color(0xFF079D12))
                HeaderCell("Stare to Monitor\nStick to Chair", overCellWidth * 2, 25.dp, Color.Red)
            }
            Row(Modifier.height(101.dp), horizontalArrangement = Arrangement.Start) {
                HeaderCell("First check", firstCheckWidth, 101.dp, Color(0xFFFFF0C9))
                Column {
                    HeaderCell("ALARMS", alarmWidth, 25.dp, Color(0xFF00D875))
                    HeaderCell("NEWS", alarmWidth, 26.dp, Color.Yellow)
                    Row(horizontalArrangement = Arrangement.Start) {
                        HeaderCell("(Place)", placeWidth, 25.dp, Color(0xFF00D875))
                        HeaderCell("(Indicator)", indicatorWidth * 5, 25.dp, Color(0xFF00D875))
                        HeaderCell("(Time)", nextCheckWidth, 25.dp, Color(0xFF00D875))
                    }
                    Row(horizontalArrangement = Arrangement.Start) {
                        listOf("Price", "RSI", "Stoch", "MACD", "Momentum").forEach { HeaderCell(it, indicatorWidth, 25.dp, Color(0xFFBFE3FF)) }
                        HeaderCell("Next Check", nextCheckWidth, 25.dp, Color(0xFFBFE3FF))
                    }
                }
                Column {
                    HeaderCell("Regular\nChecks", regularWidth, 76.dp, Color(0xFFFFF0C9))
                    HeaderCell("Numbers", regularWidth, 25.dp, Color(0xFFFFF0C9))
                }
                HeaderCell("Release?", releaseWidth, 101.dp, Color(0xFF62F2F2))
                Column {
                    HeaderCell("Over checks\n&\nOver trades", overCellWidth * 2, 50.dp, Color(0xFFFFB300))
                    Row(horizontalArrangement = Arrangement.Start) {
                        HeaderCell("Times", overCellWidth, 51.dp, Color(0xFFEE7623))
                        HeaderCell("Numbers", overCellWidth, 51.dp, Color(0xFFEE7623))
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(label: String, width: Dp, height: Dp, color: Color) {
    Box(Modifier.width(width).height(height).background(color).border(1.dp, Color.Black).padding(2.dp), contentAlignment = Alignment.Center) {
        Text(label, fontSize = 12.sp, lineHeight = 17.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SymbolTableRow(symbol: String, rows: List<ChartRowEntity>, vm: TradeViewModel, onChart: (String) -> Unit, onDelete: () -> Unit) {
    val ordered = rows.sortedBy { tableTimeframes.indexOf(it.timeframe).let { idx -> if (idx < 0) Int.MAX_VALUE else idx } }
    Row(horizontalArrangement = Arrangement.Start, verticalAlignment = Alignment.Top) {
        Box(Modifier.width(symbolWidth).height(rowHeight * ordered.size).border(1.dp, grid), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
                Text(symbol, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Df", color = Color.Blue, fontSize = 10.sp, modifier = Modifier.clickable { onChart("Df") })
                    Text("Ch", color = Color.Blue, fontSize = 10.sp, modifier = Modifier.clickable { onChart("Ch") })
                }
                Icon(Icons.Default.Delete, "Delete $symbol", tint = Color.Red, modifier = Modifier.size(18.dp).clickable { onDelete() })
            }
        }
        // Time Frames is removed: its labels now appear under Default Charts, with no default-selection checkboxes.
        Column(Modifier.width(defaultChartsWidth)) { ordered.forEach { row -> Cell(rowHeight) { Text(row.timeframe, fontSize = 12.sp, color = Color.Black) } } }
        // Chosen Charts remains the only chart-selection checkbox column.
        Column(Modifier.width(chosenChartsWidth)) {
            ordered.forEach { row ->
                var checked by remember(row.id, row.isChosen) { mutableStateOf(row.isChosen) }
                Cell(rowHeight, onClick = { checked = !checked; vm.updateRow(row.copy(isChosen = checked)) }) {
                    Checkbox(checked, { checked = it; vm.updateRow(row.copy(isChosen = it)) }, modifier = Modifier.size(30.dp))
                }
            }
        }
        Column(Modifier.width(firstCheckWidth)) {
            ordered.forEach { row -> Cell(rowHeight) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(row.firstCheckDate, fontSize = 9.sp); Text(row.firstCheckTime, fontSize = 9.sp) } } }
        }
        Column(Modifier.width(placeWidth)) { ordered.forEach { row -> EditableCell(row.alarmTime, placeWidth, rowHeight) { vm.updateRow(row.copy(alarmTime = it)) } } }
        listOf<(ChartRowEntity) -> String>({ it.alarmPrice }, { it.alarmRsi }, { it.alarmStoch }, { it.alarmMacd }, { it.alarmMom }).forEachIndexed { index, getValue ->
            Column(Modifier.width(indicatorWidth)) {
                ordered.forEach { row ->
                    EditableCell(getValue(row), indicatorWidth, rowHeight) { text ->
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
        }
        Column(Modifier.width(nextCheckWidth)) { ordered.forEach { row -> EditableCell(row.nextCheckTime.ifBlank { row.nextCheckDate }, nextCheckWidth, rowHeight) { vm.updateRow(row.copy(nextCheckTime = it)) } } }
        Column(Modifier.width(regularWidth)) { ordered.forEach { row -> EditableCell(row.regularCheckNum, regularWidth, rowHeight) { vm.updateRow(row.copy(regularCheckNum = it)) } } }
        // Release? cells are deliberately blank for manual green checks or red crosses.
        Column(Modifier.width(releaseWidth)) { ordered.forEach { Box(Modifier.width(releaseWidth).height(rowHeight).border(1.dp, grid)) } }
        Column(Modifier.width(overCellWidth)) { ordered.forEach { row -> EditableCell(row.timesTime, overCellWidth, rowHeight) { vm.updateRow(row.copy(timesTime = it)) } } }
        Column(Modifier.width(overCellWidth)) { ordered.forEach { row -> EditableCell(row.numbers, overCellWidth, rowHeight) { vm.updateRow(row.copy(numbers = it)) } } }
    }
}

@Composable
private fun NewsRow(news: String, leftWidth: Dp) {
    Row(Modifier.height(34.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Start) {
        Box(Modifier.width(leftWidth).height(34.dp).border(1.dp, grid))
        // This is the dedicated cell directly below the NEWS header; fetched news is displayed here.
        Box(Modifier.width(alarmWidth).height(34.dp).border(1.dp, grid).padding(horizontal = 5.dp), contentAlignment = Alignment.Center) {
            Text(news.ifBlank { "—" }, fontSize = 10.sp, lineHeight = 13.sp, textAlign = TextAlign.Center, color = if (news.isBlank()) Color.Gray else Color(0xFF9B1C1C))
        }
        Box(Modifier.width(regularWidth + releaseWidth + overCellWidth * 2).height(34.dp).border(1.dp, grid))
    }
}

@Composable
private fun Cell(height: Dp, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().height(height).border(1.dp, grid).then(if (onClick != null) Modifier.clickable { onClick() } else Modifier), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun EditableCell(value: String, width: Dp, height: Dp, onChange: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    Box(Modifier.width(width).height(height).border(1.dp, grid).padding(horizontal = 3.dp), contentAlignment = Alignment.Center) {
        BasicTextField(text, { text = it; onChange(it) }, modifier = Modifier.fillMaxWidth(), textStyle = TextStyle(fontSize = 10.sp, textAlign = TextAlign.Center, color = Color.Black), singleLine = true)
    }
}

@Composable
private fun ChartScreen(vm: TradeViewModel, symbol: String, filter: String, onBack: () -> Unit) {
    val groups by vm.groupedSymbols.collectAsState()
    val rows = groups[symbol].orEmpty().sortedBy { tableTimeframes.indexOf(it.timeframe).let { idx -> if (idx < 0) Int.MAX_VALUE else idx } }
    val visible = when (filter) { "Df" -> rows.filter { it.isDefault }; "Ch" -> rows.filter { it.isChosen }; else -> rows.filter { it.timeframe == filter } }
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
                if (candles.isNullOrEmpty()) Text("Chart data is not available yet", color = Color.Gray)
                else AndroidView(factory = { CandleStickChart(it).apply {
                    description.isEnabled = false
                    setDrawGridBackground(false)
                    xAxis.position = XAxis.XAxisPosition.BOTTOM
                    axisRight.isEnabled = false
                } }, update = { chart ->
                    val entries = candles.mapIndexed { index, candle -> CandleEntry(index.toFloat(), candle.high.toFloat(), candle.low.toFloat(), candle.open.toFloat(), candle.close.toFloat()) }
                    val set = CandleDataSet(entries, "$symbol ${row.timeframe}").apply {
                        color = android.graphics.Color.DKGRAY
                        shadowColor = android.graphics.Color.GRAY
                        decreasingColor = android.graphics.Color.RED
                        increasingColor = android.graphics.Color.GREEN
                        decreasingPaintStyle = Paint.Style.FILL
                        increasingPaintStyle = Paint.Style.FILL
                        neutralColor = android.graphics.Color.BLUE
                        setDrawValues(false)
                    }
                    chart.data = CandleData(set)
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
        LazyColumn { items(notifications) { notification ->
            ListItem(headlineContent = { Text("${notification.symbol} - ${notification.timeframe}") }, supportingContent = { Text(notification.alarmName) })
        } }
    }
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
            Text("News alert settings", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("News notifications")
            Switch(notifications, { notifications = it })
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("News alarm sound")
            Switch(alarm, { alarm = it })
        }
        OutlinedTextField(lead, { lead = it.filter(Char::isDigit).take(3) }, label = { Text("Alert minutes before news") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
        Spacer(Modifier.height(12.dp))
        Box {
            OutlinedButton(onClick = { menuOpen = true }) { Text("Sound: ${soundOptions.firstOrNull { it.second == selectedSound }?.first ?: "Alarm sound"}") }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                soundOptions.forEach { (label, uri) -> DropdownMenuItem(text = { Text(label) }, onClick = { selectedSound = uri; menuOpen = false }) }
            }
        }
        Spacer(Modifier.height(20.dp))
        Button(onClick = { vm.saveNewsSettings(notifications, alarm, lead.toIntOrNull() ?: 10, selectedSound); onBack() }, modifier = Modifier.fillMaxWidth()) { Text("Save") }
        Text("Only high-impact (red) calendar events are used. Alerts require network access and notification permission.", modifier = Modifier.padding(top = 16.dp), color = Color.Gray, fontSize = 12.sp)
    }
}

@Composable
private fun AddSymbolDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val matches = availableSymbols.filter { it.contains(query.trim(), ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add symbol") },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, label = { Text("Search symbols") }, singleLine = true)
                LazyColumn(Modifier.heightIn(max = 220.dp)) {
                    items(matches) { symbol -> Text(symbol, Modifier.fillMaxWidth().clickable { onAdd(symbol) }.padding(12.dp)) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
