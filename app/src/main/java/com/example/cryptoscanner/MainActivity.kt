package com.example.cryptoscanner

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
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
private val SymbolWidth = 86.dp
private val TimeframeWidth = 92.dp
private val ChosenChartsWidth = 104.dp
private val FirstCheckWidth = 92.dp
private val NextCheckWidth = 118.dp
private val PriceWidth = 72.dp
private val IndicatorWidth = 76.dp
private val NewsWidth = 180.dp
private val RegularChecksWidth = 106.dp
private val ReleaseWidth = 86.dp
private val OverCheckWidth = 80.dp
private val RowHeight = 42.dp
private val HeaderHeight = 154.dp
private val GridLine = Color(0xFFD6D6D6)
private val AlarmWidth = NextCheckWidth + PriceWidth + IndicatorWidth * 4
private val EyeCareWidth = FirstCheckWidth + AlarmWidth + NewsWidth + RegularChecksWidth + ReleaseWidth
private val TableWidth = SymbolWidth + TimeframeWidth + ChosenChartsWidth + EyeCareWidth + OverCheckWidth * 2
private const val DefaultTitle = "ترید کاری بصری هست باید از چشمات مراقبت کنی (تا گرفتار بازی از پیش بازنده کنترل روان و سرمایه و تکنیکال نشی)"

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExcelTableScreen(
    viewModel: TradeViewModel,
    onOpenSettings: () -> Unit,
    onOpenSymbol: (String) -> Unit
) {
    val groupedSymbols by viewModel.groupedSymbols.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var scale by remember { mutableFloatStateOf(1f) }
    val horizontalState = rememberScrollState()
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("trade_app_settings", Context.MODE_PRIVATE) }
    var sheetTitle by remember { mutableStateOf(preferences.getString("sheet_title", DefaultTitle) ?: DefaultTitle) }
    val zoomState = rememberTransformableState { zoomChange, _, _ ->
        scale = (scale * zoomChange).coerceIn(0.65f, 2.2f)
    }

    if (showAddDialog) {
        AddSymbolDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { symbol -> viewModel.addSymbol(symbol); showAddDialog = false }
        )
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(Modifier.fillMaxSize().transformable(state = zoomState, canPan = { false }).horizontalScroll(horizontalState)) {
            Column(
                Modifier.width(TableWidth).fillMaxHeight().graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                }
            ) {
                TableTitle(
                    title = sheetTitle,
                    onTitleChange = {
                        sheetTitle = it
                        preferences.edit().putString("sheet_title", it).apply()
                    },
                    onOpenSettings = onOpenSettings
                )
                TableHeader()
                LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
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
                                Modifier.width(SymbolWidth + TimeframeWidth + ChosenChartsWidth).height(48.dp)
                                    .border(0.5.dp, GridLine),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    Modifier.size(32.dp).clip(CircleShape).background(Color(0xFF388E3C))
                                        .clickable { showAddDialog = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Add symbol", tint = Color.White)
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
private fun TableTitle(title: String, onTitleChange: (String) -> Unit, onOpenSettings: () -> Unit) {
    Column(Modifier.width(TableWidth).background(Color.Black)) {
        Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                value = title,
                onValueChange = onTitleChange,
                textStyle = TextStyle(fontSize = 13.sp, textAlign = TextAlign.Center, color = Color.White),
                singleLine = true,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
            )
            IconButton(onClick = onOpenSettings, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White)
            }
        }
        Box(Modifier.fillMaxWidth().height(24.dp), contentAlignment = Alignment.Center) {
            Text("Trade Assistant", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

@Composable
private fun TableHeader() {
    val gray = Color(0xFFE7E6E6)
    val green = Color(0xFF00D875)
    val yellow = Color(0xFFFFFF00)
    val cream = Color(0xFFFFF2CC)
    Row(Modifier.height(HeaderHeight)) {
        HeaderCell("Symbols", SymbolWidth, HeaderHeight, gray)
        HeaderCell("Default Charts", TimeframeWidth, HeaderHeight, gray)
        HeaderCell("Chosen Charts", ChosenChartsWidth, HeaderHeight, gray)
        Column(Modifier.width(EyeCareWidth).height(HeaderHeight)) {
            HeaderCell("Eye Care", EyeCareWidth, 38.dp, Color(0xFF079B0A))
            Row(Modifier.height(HeaderHeight - 38.dp)) {
                HeaderCell("First check", FirstCheckWidth, HeaderHeight - 38.dp, cream)
                Column(Modifier.width(AlarmWidth).height(HeaderHeight - 38.dp)) {
                    HeaderCell("Alarms", AlarmWidth, 30.dp, green)
                    Row(Modifier.height(28.dp)) {
                        HeaderCell("(Time)", NextCheckWidth, 28.dp, green)
                        HeaderCell("(Place)", PriceWidth, 28.dp, green)
                        HeaderCell("(Indicator)", IndicatorWidth * 4, 28.dp, green)
                    }
                    Row(Modifier.height(HeaderHeight - 96.dp)) {
                        HeaderCell("Next Check", NextCheckWidth, HeaderHeight - 96.dp, gray)
                        HeaderCell("Price", PriceWidth, HeaderHeight - 96.dp, gray)
                        HeaderCell("Relative Strength Index", IndicatorWidth, HeaderHeight - 96.dp, gray)
                        HeaderCell("Stochastic Oscillator", IndicatorWidth, HeaderHeight - 96.dp, gray)
                        HeaderCell("Moving Average Convergence Divergence", IndicatorWidth, HeaderHeight - 96.dp, gray)
                        HeaderCell("Momentum", IndicatorWidth, HeaderHeight - 96.dp, gray)
                    }
                }
                Column(Modifier.width(NewsWidth).height(HeaderHeight)) {
                    HeaderCell("News", NewsWidth, 38.dp, yellow)
                    HeaderCell("Headline", NewsWidth, 56.dp, yellow)
                    HeaderCell("Red news time", NewsWidth, HeaderHeight - 94.dp, yellow)
                }
                Column(Modifier.width(RegularChecksWidth).height(HeaderHeight)) {
                    HeaderCell("Regular Checks", RegularChecksWidth, 105.dp, cream)
                    HeaderCell("Numbers", RegularChecksWidth, HeaderHeight - 105.dp, gray)
                }
                Column(Modifier.width(ReleaseWidth).height(HeaderHeight)) {
                    HeaderCell("Release?", ReleaseWidth, 105.dp, Color(0xFF66FFFF))
                    HeaderCell("Time", ReleaseWidth, HeaderHeight - 105.dp, gray)
                }
            }
        }
        Column(Modifier.width(OverCheckWidth * 2).height(HeaderHeight)) {
            HeaderCell("Stare to Monitor\nStick to Chair", OverCheckWidth * 2, 38.dp, Color.Red)
            HeaderCell("Over checks\nand\nOver trades", OverCheckWidth * 2, 67.dp, Color(0xFFFFC000))
            Row(Modifier.height(HeaderHeight - 105.dp)) {
                HeaderCell("Times", OverCheckWidth, HeaderHeight - 105.dp, Color(0xFFF28C28))
                HeaderCell("Numbers", OverCheckWidth, HeaderHeight - 105.dp, Color(0xFFF28C28))
            }
        }
    }
}

@Composable
private fun HeaderCell(text: String, width: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp, bg: Color = Color(0xFFE7E6E6)) {
    Box(Modifier.width(width).height(height).background(bg).border(0.75.dp, Color.Black).padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
        Text(
            text,
            fontSize = 10.sp,
            textAlign = TextAlign.Center,
            lineHeight = 12.sp,
            maxLines = 5,
            softWrap = true,
            overflow = TextOverflow.Clip,
            color = Color.Black
        )
    }
}

@Composable
private fun SymbolRow(symbol: String, rows: List<ChartRowEntity>, onUpdate: (ChartRowEntity) -> Unit, onDelete: () -> Unit, onOpenSymbol: (String) -> Unit) {
    val groupHeight = RowHeight * rows.size
    Row {
        Box(Modifier.width(SymbolWidth).height(groupHeight).border(0.5.dp, GridLine), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    symbol,
                    fontSize = 11.sp,
                    color = Color(0xFF000080),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.clickable { onOpenSymbol(symbol) }.padding(horizontal = 1.dp)
                )
                IconButton(onClick = onDelete, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete $symbol", tint = Color.Gray, modifier = Modifier.size(15.dp))
                }
            }
        }
        Column { rows.forEach { DataCell(it.timeframe, TimeframeWidth) } }
        Column {
            rows.forEach { row ->
                ChartChoicesCell(row.isDefault, row.isChosen,
                    { onUpdate(row.copy(isDefault = it)) }, { onUpdate(row.copy(isChosen = it)) })
            }
        }
        Column { rows.forEach { row -> DateCell(row.firstCheckDate, row.firstCheckTime, FirstCheckWidth) { d, t -> onUpdate(row.copy(firstCheckDate = d, firstCheckTime = t)) } } }
        Column { rows.forEach { row -> DateCell(row.nextCheckDate, row.nextCheckTime, NextCheckWidth) { d, t -> onUpdate(row.copy(nextCheckDate = d, nextCheckTime = t)) } } }
        Column { rows.forEach { row -> EditableCell(row.alarmPrice, PriceWidth) { onUpdate(row.copy(alarmPrice = it)) } } }
        Column { rows.forEach { row -> EditableCell(row.alarmRsi, IndicatorWidth) { onUpdate(row.copy(alarmRsi = it)) } } }
        Column { rows.forEach { row -> EditableCell(row.alarmStoch, IndicatorWidth) { onUpdate(row.copy(alarmStoch = it)) } } }
        Column { rows.forEach { row -> EditableCell(row.alarmMacd, IndicatorWidth) { onUpdate(row.copy(alarmMacd = it)) } } }
        Column { rows.forEach { row -> EditableCell(row.alarmMom, IndicatorWidth) { onUpdate(row.copy(alarmMom = it)) } } }
        Column { rows.forEach { row -> NewsCell(row.newsHeadline, row.redNewsTime, NewsWidth) { headline, time -> onUpdate(row.copy(newsHeadline = headline, redNewsTime = time)) } } }
        Column { rows.forEach { DataCell("", RegularChecksWidth) } }
        Column { rows.forEach { EditableCell(it.alarmTime, ReleaseWidth) { onUpdate(it.copy(alarmTime = it)) } } }
        Column { rows.forEach { DataCell(it.overChecksTimes, OverCheckWidth) } }
        Column { rows.forEach { DataCell(it.overChecksNum.toString(), OverCheckWidth) } }
    }
}

@Composable
private fun NewsCell(headline: String, redTime: String, width: androidx.compose.ui.unit.Dp, onChange: (String, String) -> Unit) {
    var currentHeadline by remember(headline) { mutableStateOf(headline) }
    var currentTime by remember(redTime) { mutableStateOf(redTime) }
    Column(
        Modifier.width(width).height(RowHeight).border(0.5.dp, GridLine).padding(horizontal = 4.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.Center
    ) {
        BasicTextField(
            value = currentHeadline,
            onValueChange = { currentHeadline = it; onChange(currentHeadline, currentTime) },
            textStyle = TextStyle(fontSize = 10.sp, textAlign = TextAlign.Center, color = Color.Black),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Divider(color = GridLine, thickness = 0.5.dp)
        BasicTextField(
            value = currentTime,
            onValueChange = { currentTime = it; onChange(currentHeadline, currentTime) },
            textStyle = TextStyle(fontSize = 10.sp, textAlign = TextAlign.Center, color = Color.Red),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ChartChoicesCell(isDefault: Boolean, isChosen: Boolean, onDefaultChange: (Boolean) -> Unit, onChosenChange: (Boolean) -> Unit) {
    Row(Modifier.width(ChosenChartsWidth).height(RowHeight).border(0.5.dp, GridLine)) {
        ChartChoice(isDefault, "Default chart", Modifier.weight(1f), onDefaultChange)
        ChartChoice(isChosen, "Chosen chart", Modifier.weight(1f), onChosenChange)
    }
}

@Composable
private fun ChartChoice(checked: Boolean, label: String, modifier: Modifier, onChange: (Boolean) -> Unit) {
    Box(modifier.fillMaxHeight().clickable { onChange(!checked) }.semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        if (checked) Box(Modifier.size(16.dp).background(Color(0xFF2196F3), CircleShape), contentAlignment = Alignment.Center) {
            Text("✓", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun DataCell(text: String, width: androidx.compose.ui.unit.Dp) {
    Box(Modifier.width(width).height(RowHeight).border(0.5.dp, GridLine), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun EditableCell(value: String, width: androidx.compose.ui.unit.Dp, onChange: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    Box(Modifier.width(width).height(RowHeight).border(0.5.dp, GridLine).padding(horizontal = 3.dp), contentAlignment = Alignment.Center) {
        BasicTextField(value = text, onValueChange = { text = it; onChange(it) },
            textStyle = TextStyle(fontSize = 10.sp, textAlign = TextAlign.Center, color = Color.Black), singleLine = true, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun DateCell(date: String, time: String, width: androidx.compose.ui.unit.Dp, onChange: (String, String) -> Unit) {
    var currentDate by remember(date) { mutableStateOf(date) }
    var currentTime by remember(time) { mutableStateOf(time) }
    Column(Modifier.width(width).height(RowHeight).border(0.5.dp, GridLine).padding(horizontal = 3.dp, vertical = 2.dp), verticalArrangement = Arrangement.Center) {
        BasicTextField(value = currentDate, onValueChange = { currentDate = it; onChange(currentDate, currentTime) },
            textStyle = TextStyle(fontSize = 9.sp, textAlign = TextAlign.Center, color = Color.Black), singleLine = true, modifier = Modifier.fillMaxWidth())
        Divider(color = GridLine, thickness = 0.5.dp)
        BasicTextField(value = currentTime, onValueChange = { currentTime = it; onChange(currentDate, currentTime) },
            textStyle = TextStyle(fontSize = 9.sp, textAlign = TextAlign.Center, color = Color.Black), singleLine = true, modifier = Modifier.fillMaxWidth())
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
            SettingInput("Momentum", momPeriod, Modifier.weight(1f)) { momPeriod = it }
        }
        Spacer(Modifier.height(8.dp))
        Row {
            SettingInput("Stochastic K", stochK, Modifier.weight(1f)) { stochK = it }
            Spacer(Modifier.width(8.dp))
            SettingInput("Stochastic D", stochD, Modifier.weight(1f)) { stochD = it }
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
            prefs.edit().putString("rsi_period", rsiPeriod).putString("stoch_k", stochK)
                .putString("stoch_d", stochD).putString("mom_period", momPeriod)
                .putString("macd_fast", macdFast).putString("macd_slow", macdSlow)
                .putString("macd_signal", macdSignal).apply()
            onBack()
        }, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text("Save Settings", fontSize = 16.sp) }
    }
}

@Composable
private fun SettingInput(label: String, value: String, modifier: Modifier = Modifier, onValueChange: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = onValueChange, label = { Text(label, fontSize = 10.sp) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = modifier, singleLine = true)
}

@Composable
private fun AddSymbolDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredSymbols = remember(searchQuery) {
        if (searchQuery.isBlank()) allAvailableSymbols else allAvailableSymbols.filter { it.contains(searchQuery.uppercase()) }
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
