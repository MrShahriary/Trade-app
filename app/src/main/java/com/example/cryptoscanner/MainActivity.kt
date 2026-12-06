package com.example.cryptoscanner

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = AppDatabase.getDatabase(applicationContext)
        setContent {
            MaterialTheme {
                val tradeViewModel: TradeViewModel = viewModel(factory = TradeViewModelFactory(db.chartRowDao()))
                LaunchedEffect(Unit) { tradeViewModel.checkAndInsertDefaults() }
                var showSettings by remember { mutableStateOf(false) }
                var showCharts by remember { mutableStateOf(false) }
                var selectedSymbol by remember { mutableStateOf("") }

                Surface(Modifier.fillMaxSize(), color = Color.White) {
                    when {
                        showSettings -> SettingsScreen(onBack = { showSettings = false })
                        showCharts -> SymbolChartScreen(selectedSymbol, onBack = { showCharts = false })
                        else -> ExcelTableScreen(
                            viewModel = tradeViewModel,
                            onOpenSettings = { showSettings = true },
                            onOpenSymbol = { symbol -> selectedSymbol = symbol; showCharts = true }
                        )
                    }
                }
            }
        }
    }
}

private val allAvailableSymbols = listOf("EURUSD", "GBPUSD", "USDJPY", "XAUUSD", "US30", "UT100", "BTCUSDT", "ETHUSDT", "SOLUSDT")
private val SymbolWidth = 51.dp
private val TimeframeWidth = 82.dp
private val ChosenChartsWidth = 82.dp
private val FirstCheckWidth = 59.dp
private val NextCheckWidth = 104.dp
private val PriceWidth = 44.dp
private val IndicatorWidth = 44.dp
private val RegularChecksWidth = 88.dp
private val OverCheckWidth = 54.dp
private val RowHeight = 28.dp
private val HeaderHeight = 112.dp
private val GridLine = Color(0xFFD6D6D6)

@Composable
fun ExcelTableScreen(
    viewModel: TradeViewModel,
    onOpenSettings: () -> Unit,
    onOpenSymbol: (String) -> Unit
) {
    val groupedSymbols by viewModel.groupedSymbols.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var scale by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }

    if (showAddDialog) {
        AddSymbolDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { symbol -> viewModel.addSymbol(symbol); showAddDialog = false }
        )
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(Modifier.fillMaxSize()) {
            // Fixed header: the rows below scroll vertically; the whole sheet scrolls horizontally.
            TableHeader()
            Box(
                Modifier.fillMaxSize()
                    .horizontalScroll(rememberScrollState())
                    .pointerInput(Unit) {
                        detectTransformGestures { _, gesturePan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(0.65f, 2.2f)
                            pan += gesturePan
                        }
                    }
            ) {
                Column(Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = pan.x
                    translationY = pan.y
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                }) {
                    // The header is outside the scrolling list to remain visible during vertical scrolling.
                    LazyColumn {
                        items(groupedSymbols.entries.toList(), key = { it.key }) { (symbol, rows) ->
                            SymbolRow(
                                symbol = symbol,
                                rows = rows,
                                onUpdate = viewModel::updateRow,
                                onDelete = { viewModel.deleteSymbol(symbol) },
                                onOpenSymbol = onOpenSymbol
                            )
                            Divider(color = Color.Black, thickness = 1.dp)
                        }
                        item {
                            Row {
                                Box(
                                    Modifier.width(SymbolWidth + TimeframeWidth + ChosenChartsWidth).height(42.dp)
                                        .border(0.5.dp, GridLine),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(28.dp).clip(CircleShape).background(Color(0xFF388E3C)).clickable { showAddDialog = true }, contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Add, contentDescription = "Add symbol", tint = Color.White)
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        IconButton(onClick = onOpenSettings, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.DarkGray, modifier = Modifier.size(18.dp))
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
}

@Composable
private fun TableHeader() {
    val leftWidth = SymbolWidth + TimeframeWidth + ChosenChartsWidth
    val alarmWidth = NextCheckWidth + PriceWidth + IndicatorWidth * 4
    val eyeWidth = FirstCheckWidth + alarmWidth + RegularChecksWidth
    val orange = Color(0xFFFFC000)
    val leaf = Color(0xFFE7E6E6)
    Row(Modifier.height(HeaderHeight)) {
        HeaderCell("Symbols", SymbolWidth, HeaderHeight, leaf)
        HeaderCell("Default Charts", TimeframeWidth, HeaderHeight, leaf)
        HeaderCell("Chosen Charts", ChosenChartsWidth, HeaderHeight, leaf)

        Column(Modifier.width(eyeWidth).height(HeaderHeight)) {
            HeaderCell("Eye Care", eyeWidth, 54.dp, Color(0xFF079B0A))
            Row(Modifier.height(HeaderHeight - 54.dp)) {
                HeaderCell("Firs check", FirstCheckWidth, HeaderHeight - 54.dp, Color(0xFFFFF2CC))
                Column(Modifier.width(alarmWidth).height(HeaderHeight - 54.dp)) {
                    HeaderCell("ALARM", alarmWidth, 27.dp, Color(0xFF00D875))
                    Row(Modifier.height(17.dp)) {
                        HeaderCell("(Time)", NextCheckWidth, 17.dp, Color(0xFF00D875))
                        HeaderCell("(Place)", PriceWidth, 17.dp, Color(0xFF00D875))
                        HeaderCell("(Indicator)", IndicatorWidth * 4, 17.dp, Color(0xFF00D875))
                    }
                    Row(Modifier.height(14.dp)) {
                        HeaderCell("Next Check", NextCheckWidth, 14.dp, leaf)
                        HeaderCell("Price", PriceWidth, 14.dp, leaf)
                        HeaderCell("RSI", IndicatorWidth, 14.dp, leaf)
                        HeaderCell("Stoch", IndicatorWidth, 14.dp, leaf)
                        HeaderCell("MACD", IndicatorWidth, 14.dp, leaf)
                        HeaderCell("Momentum", IndicatorWidth, 14.dp, leaf)
                    }
                }
                Column(Modifier.width(RegularChecksWidth).height(HeaderHeight - 54.dp)) {
                    HeaderCell("Regular Checks", RegularChecksWidth, 44.dp, Color(0xFFFFF2CC))
                    HeaderCell("Numbers", RegularChecksWidth, 14.dp, leaf)
                }
            }
        }

        Column(Modifier.width(OverCheckWidth * 2).height(HeaderHeight)) {
            HeaderCell("Stare to Monitor\nStick to Chair", OverCheckWidth * 2, 54.dp, Color.Red)
            HeaderCell("Over checks\n&\nOver trades", OverCheckWidth * 2, 44.dp, orange)
            Row(Modifier.height(14.dp)) {
                HeaderCell("Times", OverCheckWidth, 14.dp, Color(0xFFF28C28))
                HeaderCell("Numbers", OverCheckWidth, 14.dp, Color(0xFFF28C28))
            }
        }
    }
}

@Composable
private fun HeaderCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    bg: Color = Color(0xFFE7E6E6)
) {
    Box(
        Modifier.width(width).height(height).background(bg).border(0.75.dp, Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 9.sp,
            textAlign = TextAlign.Center,
            lineHeight = 10.sp,
            maxLines = if ('\n' in text) 3 else 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            color = Color.Black
        )
    }
}

@Composable
private fun SymbolRow(
    symbol: String,
    rows: List<ChartRowEntity>,
    onUpdate: (ChartRowEntity) -> Unit,
    onDelete: () -> Unit,
    onOpenSymbol: (String) -> Unit
) {
    val groupHeight = RowHeight * rows.size
    Row {
        Box(Modifier.width(SymbolWidth).height(groupHeight).border(0.5.dp, GridLine), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    symbol,
                    fontSize = 9.sp,
                    color = Color(0xFF000080),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.clickable { onOpenSymbol(symbol) }.padding(horizontal = 1.dp)
                )
                IconButton(onClick = onDelete, modifier = Modifier.size(22.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete $symbol", tint = Color.Gray, modifier = Modifier.size(13.dp))
                }
            }
        }
        Column {
            rows.forEach { row ->
                DataCell(row.timeframe, TimeframeWidth)
            }
        }
        Column {
            rows.forEach { row ->
                ChartChoicesCell(
                    isDefault = row.isDefault,
                    isChosen = row.isChosen,
                    onDefaultChange = { onUpdate(row.copy(isDefault = it)) },
                    onChosenChange = { onUpdate(row.copy(isChosen = it)) }
                )
            }
        }
        Column {
            rows.forEach { row ->
                DateCell(row.firstCheckDate, row.firstCheckTime, FirstCheckWidth) { date, time ->
                    onUpdate(row.copy(firstCheckDate = date, firstCheckTime = time))
                }
            }
        }
        Column {
            rows.forEach { row ->
                DateCell(row.nextCheckDate, row.nextCheckTime, NextCheckWidth) { date, time ->
                    onUpdate(row.copy(nextCheckDate = date, nextCheckTime = time))
                }
            }
        }
        Column { rows.forEach { row -> EditableCell(row.alarmPrice, PriceWidth) { onUpdate(row.copy(alarmPrice = it)) } } }
        Column { rows.forEach { row -> EditableCell(row.alarmRsi, IndicatorWidth) { onUpdate(row.copy(alarmRsi = it)) } } }
        Column { rows.forEach { row -> EditableCell(row.alarmStoch, IndicatorWidth) { onUpdate(row.copy(alarmStoch = it)) } } }
        Column { rows.forEach { row -> EditableCell(row.alarmMacd, IndicatorWidth) { onUpdate(row.copy(alarmMacd = it)) } } }
        Column { rows.forEach { row -> EditableCell(row.alarmMom, IndicatorWidth) { onUpdate(row.copy(alarmMom = it)) } } }
        Column { rows.forEach { row -> DataCell("", RegularChecksWidth) } }
        Column { rows.forEach { row -> DataCell(row.overChecksTimes, OverCheckWidth) } }
        Column { rows.forEach { row -> DataCell(row.overChecksNum.toString(), OverCheckWidth) } }
    }
}

/** Keeps both existing chart toggles usable without introducing another grid column. */
@Composable
private fun ChartChoicesCell(
    isDefault: Boolean,
    isChosen: Boolean,
    onDefaultChange: (Boolean) -> Unit,
    onChosenChange: (Boolean) -> Unit
) {
    Row(Modifier.width(ChosenChartsWidth).height(RowHeight).border(0.5.dp, GridLine)) {
        ChartChoice(isDefault, "Default chart", Modifier.weight(1f), onDefaultChange)
        ChartChoice(isChosen, "Chosen chart", Modifier.weight(1f), onChosenChange)
    }
}

@Composable
private fun ChartChoice(checked: Boolean, label: String, modifier: Modifier, onChange: (Boolean) -> Unit) {
    Box(
        modifier.fillMaxHeight().clickable { onChange(!checked) }.semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Box(Modifier.size(13.dp).background(Color(0xFF2196F3), CircleShape), contentAlignment = Alignment.Center) {
                Text("✓", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DataCell(text: String, width: androidx.compose.ui.unit.Dp) {
    Box(Modifier.width(width).height(RowHeight).border(0.5.dp, GridLine), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 9.sp, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun EditableCell(value: String, width: androidx.compose.ui.unit.Dp, onChange: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    Box(Modifier.width(width).height(RowHeight).border(0.5.dp, GridLine).padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
        BasicTextField(
            value = text,
            onValueChange = { text = it; onChange(it) },
            textStyle = TextStyle(fontSize = 9.sp, textAlign = TextAlign.Center, color = Color.Black),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun DateCell(date: String, time: String, width: androidx.compose.ui.unit.Dp, onChange: (String, String) -> Unit) {
    var currentDate by remember(date) { mutableStateOf(date) }
    var currentTime by remember(time) { mutableStateOf(time) }
    Column(Modifier.width(width).height(RowHeight).border(0.5.dp, GridLine).padding(horizontal = 2.dp), verticalArrangement = Arrangement.Center) {
        BasicTextField(
            value = currentDate,
            onValueChange = { currentDate = it; onChange(currentDate, currentTime) },
            textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Divider(color = GridLine, thickness = 0.5.dp)
        BasicTextField(
            value = currentTime,
            onValueChange = { currentTime = it; onChange(currentDate, currentTime) },
            textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("trade_app_settings", Context.MODE_PRIVATE) }
    var rsiPeriod by remember { mutableStateOf(prefs.getString("rsi_period", "3") ?: "3") }
    var stochK by remember { mutableStateOf(prefs.getString("stoch_k", "5") ?: "5") }
    var stochD by remember { mutableStateOf(prefs.getString("stoch_d", "3") ?: "3") }
    var momPeriod by remember { mutableStateOf(prefs.getString("mom_period", "3") ?: "3") }
    var macdFast by remember { mutableStateOf(prefs.getString("macd_fast", "12") ?: "12") }
    var macdSlow by remember { mutableStateOf(prefs.getString("macd_slow", "26") ?: "26") }
    var macdSignal by remember { mutableStateOf(prefs.getString("macd_signal", "9") ?: "9") }

    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
            Text("Settings", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(16.dp))
        Text("Indicator Periods", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Blue)
        Spacer(Modifier.height(8.dp))
        Row {
            SettingInput("RSI", rsiPeriod, Modifier.weight(1f)) { rsiPeriod = it }
            Spacer(Modifier.width(8.dp))
            SettingInput("Mom", momPeriod, Modifier.weight(1f)) { momPeriod = it }
        }
        Spacer(Modifier.height(8.dp))
        Row {
            SettingInput("Stoch K", stochK, Modifier.weight(1f)) { stochK = it }
            Spacer(Modifier.width(8.dp))
            SettingInput("Stoch D", stochD, Modifier.weight(1f)) { stochD = it }
        }
        Spacer(Modifier.height(8.dp))
        Row {
            SettingInput("MACD Fast", macdFast, Modifier.weight(1f)) { macdFast = it }
            Spacer(Modifier.width(8.dp))
            SettingInput("MACD Slow", macdSlow, Modifier.weight(1f)) { macdSlow = it }
            Spacer(Modifier.width(8.dp))
            SettingInput("Signal", macdSignal, Modifier.weight(1f)) { macdSignal = it }
        }
        Spacer(Modifier.height(32.dp))
        Button(onClick = {
            prefs.edit()
                .putString("rsi_period", rsiPeriod)
                .putString("stoch_k", stochK)
                .putString("stoch_d", stochD)
                .putString("mom_period", momPeriod)
                .putString("macd_fast", macdFast)
                .putString("macd_slow", macdSlow)
                .putString("macd_signal", macdSignal)
                .apply()
            onBack()
        }, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text("Save Settings", fontSize = 16.sp) }
    }
}

@Composable
private fun SettingInput(label: String, value: String, modifier: Modifier = Modifier, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 10.sp) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
        singleLine = true
    )
}

@Composable
private fun AddSymbolDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredSymbols = remember(searchQuery) {
        if (searchQuery.isBlank()) allAvailableSymbols
        else allAvailableSymbols.filter { it.contains(searchQuery.uppercase()) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Symbol") },
        text = {
            Column {
                OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, label = { Text("Search (BTC, EUR)") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 200.dp)) {
                    items(filteredSymbols) { symbol ->
                        Text(symbol, Modifier.fillMaxWidth().clickable { onAdd(symbol) }.padding(12.dp), fontSize = 14.sp)
                        Divider(color = Color.LightGray, thickness = 0.5.dp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
