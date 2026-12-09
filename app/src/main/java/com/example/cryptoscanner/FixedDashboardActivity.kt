package com.example.cryptoscanner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import androidx.lifecycle.viewmodel.compose.viewModel

/** Hosts the fixed, table-based dashboard shown in the user's reference image. */
class FixedDashboardActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val database = AppDatabase.getDatabase(applicationContext)
        setContent {
            MaterialTheme {
                val vm: TradeViewModel = viewModel(factory = TradeViewModelFactory(database.chartRowDao(), database.notificationDao(), applicationContext))
                LaunchedEffect(Unit) { vm.checkAndInsertDefaults(false) }
                FixedDashboardRoot(vm)
            }
        }
    }
}

private val GridBorder = Color.Black
private val HeaderGray = Color(0xFFD9D9D9)
private val HeaderGreen = Color(0xFF00B050)
private val HeaderLightGreen = Color(0xFF00D060)
private val HeaderBeige = Color(0xFFFFF2CC)
private val HeaderCyan = Color(0xFF66F5F5)
private val HeaderRed = Color(0xFFFF0000)
private val HeaderOrange = Color(0xFFFFC000)
private val GridCellWidth = 100.dp
private val LeftCellWidth = 76.dp
private const val DashboardHeaderHeight = 140

@Composable
private fun FixedDashboardRoot(viewModel: TradeViewModel) {
    var page by remember { mutableStateOf("table") }
    var showAddDialog by remember { mutableStateOf(false) }
    var chartSymbol by remember { mutableStateOf("") }
    var chartFilter by remember { mutableStateOf("Df") }
    when (page) {
        "settings" -> SettingsScreen { page = "table" }
        "notifications" -> NotificationsScreen(viewModel, onBack = { page = "table" }, onOpenChart = { symbol, filter ->
            chartSymbol = symbol; chartFilter = filter; page = "chart"
        })
        "chart" -> SymbolChartScreen(viewModel, chartSymbol, chartFilter) { page = "table" }
        else -> FixedDashboardScreen(
            viewModel = viewModel,
            onSettings = { page = "settings" },
            onNotifications = { page = "notifications" },
            onAddSymbol = { showAddDialog = true },
            onOpenChart = { symbol, filter -> chartSymbol = symbol; chartFilter = filter; page = "chart" }
        )
    }
    if (showAddDialog) AddSymbolDialog(onDismiss = { showAddDialog = false }, onAdd = {
        viewModel.addSymbol(it)
        showAddDialog = false
    })
}

@Composable
private fun FixedDashboardScreen(
    viewModel: TradeViewModel,
    onSettings: () -> Unit,
    onNotifications: () -> Unit,
    onAddSymbol: () -> Unit,
    onOpenChart: (String, String) -> Unit
) {
    val symbols by viewModel.groupedSymbols.collectAsState()
    Column(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxWidth().background(Color.Black).padding(horizontal = 6.dp, vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "ترید کاری بصری هست باید از چشمات مراقبت کنی (تاگفار بازی از بیش بااینده کنترل روان و سرمایه و تکنیکا)",
                color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Trade Assistant", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = onNotifications, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Notifications, "Notifications", tint = Color.White)
                }
                IconButton(onClick = onSettings, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Settings, "Settings", tint = Color.White)
                }
            }
        }

        // One horizontally scrollable canvas keeps every header and data column on the same grid.
        Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                FixedTableHeader()
                symbols.toSortedMap().forEach { (symbol, rows) ->
                    FixedSymbolRows(symbol, rows, onUpdate = viewModel::updateRow, onDelete = { viewModel.deleteSymbol(symbol) }, onOpenChart = onOpenChart)
                }
                Row {
                    GridCell("", LeftCellWidth * 4 + GridCellWidth * 10, 40.dp)
                    Box(Modifier.width(GridCellWidth).height(40.dp).border(1.dp, GridBorder), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(24.dp).clip(CircleShape).background(Color(0xFF4CAF50)).clickable(onClick = onAddSymbol), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Add, "Add", tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FixedTableHeader() {
    val totalHeight = DashboardHeaderHeight.dp
    Row {
        GridCell("Symbols", LeftCellWidth * 2, totalHeight, HeaderGray)
        GridCell("Default\nCharts", LeftCellWidth, totalHeight, HeaderGray)
        GridCell("Chosen\nCharts", LeftCellWidth, totalHeight, HeaderGray)
        GridCell("First check", GridCellWidth, totalHeight, HeaderBeige)
        Column {
            GridCell("Eye Care", GridCellWidth * 6, 48.dp, HeaderGreen)
            GridCell("Alarms", GridCellWidth * 6, 30.dp, HeaderLightGreen)
            Row {
                GridCell("(Place)", GridCellWidth, 30.dp, HeaderLightGreen)
                GridCell("(Indicator)", GridCellWidth * 4, 30.dp, HeaderLightGreen)
                GridCell("(Time)", GridCellWidth, 30.dp, HeaderLightGreen)
            }
            Row {
                listOf("Price", "RSI", "Stoch", "MACD", "Momentum", "Next Check").forEach { GridCell(it, GridCellWidth, 32.dp, HeaderGray) }
            }
        }
        GridCell("Regular\nChecks\n\nNumbers", GridCellWidth, totalHeight, HeaderBeige)
        GridCell("Release?", GridCellWidth, totalHeight, HeaderCyan)
        Column {
            GridCell("Stare to Monitor\nStick to Chair", GridCellWidth * 2, 48.dp, HeaderRed)
            GridCell("Over checks\n&\nOver trades", GridCellWidth * 2, 60.dp, HeaderOrange)
            Row {
                GridCell("Times", GridCellWidth, 32.dp, Color(0xFFFF8030))
                GridCell("Numbers", GridCellWidth, 32.dp, Color(0xFFFF8030))
            }
        }
    }
}

@Composable
private fun FixedSymbolRows(
    symbol: String,
    rows: List<ChartRowEntity>,
    onUpdate: (ChartRowEntity) -> Unit,
    onDelete: () -> Unit,
    onOpenChart: (String, String) -> Unit
) {
    if (rows.isEmpty()) return
    val blockHeight = 40.dp * rows.size
    Row {
        Column {
            rows.forEach { row -> GridCell(row.timeframe, LeftCellWidth, 40.dp, textSize = 10) }
        }
        Box(Modifier.width(LeftCellWidth).height(blockHeight).border(1.dp, GridBorder), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
                Text(symbol, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Df", color = Color.Blue, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onOpenChart(symbol, "Df") })
                    Text("Ch", color = Color.Blue, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onOpenChart(symbol, "Ch") })
                }
                Box(Modifier.size(20.dp).clip(CircleShape).background(Color.Red).clickable(onClick = onDelete), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Delete, "Delete", tint = Color.White)
                }
            }
        }
        Column { rows.forEach { row -> GridCheckbox(row.isDefault) { onUpdate(row.copy(isDefault = it)) } } }
        Column { rows.forEach { row -> GridCheckbox(row.isChosen) { onUpdate(row.copy(isChosen = it)) } } }
        Column { rows.forEach { row -> GridDate(row.firstCheckDate, row.firstCheckTime) { date, time -> onUpdate(row.copy(firstCheckDate = date, firstCheckTime = time)) } } }
        Column { rows.forEach { row -> GridTextField(row.alarmPrice) { onUpdate(row.copy(alarmPrice = it)) } } }
        Column { rows.forEach { row -> GridTextField(row.alarmRsi) { onUpdate(row.copy(alarmRsi = it)) } } }
        Column { rows.forEach { row -> GridTextField(row.alarmStoch) { onUpdate(row.copy(alarmStoch = it)) } } }
        Column { rows.forEach { row -> GridTextField(row.alarmMacd) { onUpdate(row.copy(alarmMacd = it)) } } }
        Column { rows.forEach { row -> GridTextField(row.alarmMom) { onUpdate(row.copy(alarmMom = it)) } } }
        Column { rows.forEach { row -> GridDate(row.nextCheckDate, row.nextCheckTime) { date, time -> onUpdate(row.copy(nextCheckDate = date, nextCheckTime = time)) } } }
        Column { rows.forEach { row -> GridTextField(row.regularCheckNum) { onUpdate(row.copy(regularCheckNum = it)) } } }
        Column { rows.forEach { GridCell("", GridCellWidth, 40.dp) } }
        Column { rows.forEach { row -> GridDate(row.timesDate, row.timesTime) { date, time -> onUpdate(row.copy(timesDate = date, timesTime = time)) } } }
        Column { rows.forEach { row -> GridTextField(row.periods) { onUpdate(row.copy(periods = it)) } } }
    }
}

@Composable
private fun GridCell(text: String, width: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp, color: Color = Color.White, textSize: Int = 12) {
    Box(Modifier.width(width).height(height).background(color).border(1.dp, GridBorder).padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
        Text(text, fontSize = textSize.sp, textAlign = TextAlign.Center, maxLines = 3)
    }
}

@Composable
private fun GridCheckbox(checked: Boolean, onChange: (Boolean) -> Unit) {
    Box(Modifier.width(LeftCellWidth).height(40.dp).border(1.dp, GridBorder).clickable { onChange(!checked) }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(18.dp).border(1.dp, Color.Gray).background(if (checked) Color(0xFF2196F3) else Color.Transparent), contentAlignment = Alignment.Center) {
            if (checked) Text("✓", color = Color.White)
        }
    }
}

@Composable
private fun GridTextField(value: String, onChange: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    Box(Modifier.width(GridCellWidth).height(40.dp).border(1.dp, GridBorder), contentAlignment = Alignment.Center) {
        BasicTextField(text, { text = it; onChange(it) }, textStyle = TextStyle(fontSize = 10.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth().padding(2.dp))
    }
}

@Composable
private fun GridDate(date: String, time: String, onChange: (String, String) -> Unit) {
    var dateValue by remember(date) { mutableStateOf(date) }
    var timeValue by remember(time) { mutableStateOf(time) }
    Column(Modifier.width(GridCellWidth).height(40.dp).border(1.dp, GridBorder), verticalArrangement = Arrangement.Center) {
        BasicTextField(dateValue, { dateValue = it; onChange(dateValue, timeValue) }, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth().padding(top = 2.dp))
        Divider(color = GridBorder, thickness = 0.5.dp)
        BasicTextField(timeValue, { timeValue = it; onChange(dateValue, timeValue) }, textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black), modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp))
    }
}
