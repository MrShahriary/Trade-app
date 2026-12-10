package com.example.cryptoscanner

import android.content.Context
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

/** Hosts the fixed, table-based dashboard shown in the spreadsheet reference. */
class FixedDashboardActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val database = AppDatabase.getDatabase(applicationContext)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                MaterialTheme {
                    val vm: TradeViewModel = viewModel(factory = TradeViewModelFactory(database.chartRowDao(), database.notificationDao(), applicationContext))
                    LaunchedEffect(Unit) { vm.checkAndInsertDefaults(false) }
                    FixedDashboardRoot(vm)
                }
            }
        }
    }
}

private val GridBorder = Color.Black
private val HeaderGray = Color(0xFFD9D9D9)
private val HeaderGreen = Color(0xFF009900)
private val HeaderLightGreen = Color(0xFF00D060)
private val HeaderYellow = Color.Yellow
private val HeaderBeige = Color(0xFFFFF2CC)
private val HeaderCyan = Color.Cyan
private val HeaderRed = Color.Red
private val HeaderOrange = Color(0xFFFFC000)
private val GridCellWidth = 82.dp
private val DateCellWidth = 100.dp
private val LeftCellWidth = 76.dp
// Every header group ends at the same baseline above the first data row.
private val HeaderHeight = 286.dp

private const val DEFAULT_EYE_CARE_TEXT = "ترید کاری بصری هست باید از چشمات مراقبت کنی (تا گرفتار بازی از پیش بازنده کنترل روان و سرمایه و تکنیکال نشی)"
private const val EYE_CARE_PREFS = "trade_app_dashboard"
private const val EYE_CARE_TEXT_KEY = "eye_care_message"

@Composable
private fun FixedDashboardRoot(viewModel: TradeViewModel) {
    var page by remember { mutableStateOf("table") }
    var showAddDialog by remember { mutableStateOf(false) }
    var chartSymbol by remember { mutableStateOf("") }
    var chartFilter by remember { mutableStateOf("Df") }
    when (page) {
        "settings" -> SettingsScreen { page = "table" }
        "notifications" -> NotificationsScreen(viewModel, onBack = { page = "table" }, onOpenChart = { symbol, filter ->
            chartSymbol = symbol
            chartFilter = filter
            page = "chart"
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
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences(EYE_CARE_PREFS, Context.MODE_PRIVATE) }
    var eyeCareText by remember { mutableStateOf(preferences.getString(EYE_CARE_TEXT_KEY, DEFAULT_EYE_CARE_TEXT) ?: DEFAULT_EYE_CARE_TEXT) }

    Column(Modifier.fillMaxSize().background(Color.White)) {
        Column(
            Modifier.fillMaxWidth().background(Color.Black).padding(horizontal = 6.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Editable merged title cell; changes are persisted across app restarts.
            Box(
                Modifier.fillMaxWidth().defaultMinSize(minHeight = 34.dp).border(1.dp, Color.White).padding(horizontal = 6.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                BasicTextField(
                    value = eyeCareText,
                    onValueChange = {
                        eyeCareText = it
                        preferences.edit().putString(EYE_CARE_TEXT_KEY, it).apply()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center),
                    cursorBrush = SolidColor(Color.White)
                )
            }
            Box(Modifier.fillMaxWidth().height(34.dp), contentAlignment = Alignment.Center) {
                Text("Trade Assistant", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onNotifications, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Notifications, "Notifications", tint = Color.White)
                    }
                    IconButton(onClick = onSettings, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Settings, "Settings", tint = Color.White)
                    }
                }
            }
        }

        // Headers and data live on one fixed-width canvas so all vertical borders line up.
        Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                FixedTableHeader()
                symbols.toSortedMap().forEach { (symbol, rows) ->
                    FixedSymbolRows(symbol, rows, onUpdate = viewModel::updateRow, onDelete = { viewModel.deleteSymbol(symbol) }, onOpenChart = onOpenChart)
                }
                Row {
                    // The add-symbol action occupies the final grid cell; the blank cells before
                    // it use the same total width as the table columns above.
                    GridCell("", LeftCellWidth * 3 + DateCellWidth + GridCellWidth * 8, 40.dp)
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

/** Header geometry follows the Excel reference: Symbols, Default Charts, the C-I area, then J-M. */
@Composable
private fun FixedTableHeader() {
    val eyeCareWidth = LeftCellWidth + DateCellWidth + GridCellWidth * 5 // C through I
    Row {
        // A-B are merged vertically through the complete header, so their bottoms match J-M.
        GridCell("Symbols", LeftCellWidth, HeaderHeight, HeaderGray)
        GridCell("Default\nCharts", LeftCellWidth, HeaderHeight, HeaderGray)

        // C-I: the four colored bands include column C, so there is no grey/white gap over
        // Chosen Charts. In the lower header row C is the merged Chosen Charts cell.
        Column {
            GridCell("Eye Care", eyeCareWidth, 104.dp, HeaderGreen)
            GridCell("Alarms", eyeCareWidth, 52.dp, HeaderLightGreen)
            GridCell("News", eyeCareWidth, 26.dp, HeaderYellow)
            GridCell("", eyeCareWidth, 26.dp, HeaderYellow)
            Row {
                GridCell("Chosen\nCharts", LeftCellWidth, 78.dp, HeaderGray)
                Column {
                    Row {
                        GridCell("(Time)", DateCellWidth, 26.dp, HeaderLightGreen)
                        GridCell("(Place)", GridCellWidth, 26.dp, HeaderLightGreen)
                        GridCell("(Indicator)", GridCellWidth * 4, 26.dp, HeaderLightGreen)
                    }
                    Row {
                        GridCell("Next\nCheck", DateCellWidth, 52.dp, HeaderGray)
                        GridCell("Price", GridCellWidth, 52.dp, HeaderGray)
                        listOf("RSI", "Stoch", "MACD", "Momentum").forEach { GridCell(it, GridCellWidth, 52.dp, HeaderGray) }
                    }
                }
            }
        }

        // J: Regular Checks is merged down to the last row; Numbers fills the bottom cell.
        Column {
            GridCell("Regular\nChecks", GridCellWidth, HeaderHeight - 52.dp, HeaderBeige)
            GridCell("Numbers", GridCellWidth, 52.dp, HeaderBeige)
        }

        // K: Release? spans the full height. L-M use the reference's three merged bands.
        GridCell("Release?", GridCellWidth, HeaderHeight, HeaderCyan)
        Column {
            GridCell("Stare to Monitor\nStick to Chair", GridCellWidth * 2, 104.dp, HeaderRed)
            GridCell("Over checks\n&\nOver trades", GridCellWidth * 2, 130.dp, HeaderOrange)
            Row {
                GridCell("Times", GridCellWidth, 52.dp, Color(0xFFFF8030))
                GridCell("Numbers", GridCellWidth, 52.dp, Color(0xFFFF8030))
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
    var firstCheckRow by remember { mutableStateOf<ChartRowEntity?>(null) }
    val blockHeight = 40.dp * rows.size
    Row {
        // A: Symbol group and existing chart/delete actions.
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
        // B: The timeframe remains visible. Tap it to edit First Check without adding a column
        // that would shift the spreadsheet layout.
        Column {
            rows.forEach { row ->
                GridCell(row.timeframe, LeftCellWidth, 40.dp, textSize = 10, onClick = { firstCheckRow = row })
            }
        }
        // C: chosen chart checkbox.
        Column { rows.forEach { row -> GridCheckbox(row.isChosen) { onUpdate(row.copy(isChosen = it)) } } }
        // D: Next Check.
        Column {
            rows.forEach { row ->
                GridDate(row.nextCheckDate, row.nextCheckTime, DateCellWidth) { date, time ->
                    onUpdate(row.copy(nextCheckDate = date, nextCheckTime = time))
                }
            }
        }
        // E-I: Place and indicator values.
        Column { rows.forEach { row -> GridTextField(row.alarmPrice, GridCellWidth) { onUpdate(row.copy(alarmPrice = it)) } } }
        Column { rows.forEach { row -> GridTextField(row.alarmRsi, GridCellWidth) { onUpdate(row.copy(alarmRsi = it)) } } }
        Column { rows.forEach { row -> GridTextField(row.alarmStoch, GridCellWidth) { onUpdate(row.copy(alarmStoch = it)) } } }
        Column { rows.forEach { row -> GridTextField(row.alarmMacd, GridCellWidth) { onUpdate(row.copy(alarmMacd = it)) } } }
        Column { rows.forEach { row -> GridTextField(row.alarmMom, GridCellWidth) { onUpdate(row.copy(alarmMom = it)) } } }
        // J: regular-check numbers; K: the empty Release? data cells.
        Column { rows.forEach { row -> GridTextField(row.numbers, GridCellWidth) { onUpdate(row.copy(numbers = it)) } } }
        Column { rows.forEach { GridCell("", GridCellWidth, 40.dp) } }
        // L-M: times and numbers.
        Column {
            rows.forEach { row ->
                GridDate(row.timesDate, row.timesTime, GridCellWidth) { date, time ->
                    onUpdate(row.copy(timesDate = date, timesTime = time))
                }
            }
        }
        Column { rows.forEach { row -> GridTextField(row.periods, GridCellWidth) { onUpdate(row.copy(periods = it)) } } }
    }

    firstCheckRow?.let { row ->
        FirstCheckDialog(
            row = row,
            onDismiss = { firstCheckRow = null },
            onSave = { date, time ->
                onUpdate(row.copy(firstCheckDate = date, firstCheckTime = time))
                firstCheckRow = null
            }
        )
    }
}

@Composable
private fun FirstCheckDialog(row: ChartRowEntity, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var date by remember(row.id) { mutableStateOf(row.firstCheckDate) }
    var time by remember(row.id) { mutableStateOf(row.firstCheckTime) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("First Check — ${row.symbol} ${row.timeframe}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date") }, singleLine = true)
                OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text("Time") }, singleLine = true)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(date, time) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun GridCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    color: Color = Color.White,
    textSize: Int = 12,
    onClick: (() -> Unit)? = null
) {
    val cellModifier = Modifier.width(width).height(height).background(color).border(1.dp, GridBorder).padding(horizontal = 2.dp)
    Box(
        modifier = if (onClick == null) cellModifier else cellModifier.clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = textSize.sp, textAlign = TextAlign.Center, softWrap = true)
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
private fun GridTextField(value: String, width: androidx.compose.ui.unit.Dp, onChange: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    Box(Modifier.width(width).height(40.dp).border(1.dp, GridBorder), contentAlignment = Alignment.Center) {
        BasicTextField(
            value = text,
            onValueChange = { text = it; onChange(it) },
            textStyle = TextStyle(fontSize = 10.sp, textAlign = TextAlign.Center, color = Color.Black),
            modifier = Modifier.fillMaxWidth().padding(2.dp)
        )
    }
}

@Composable
private fun GridDate(date: String, time: String, width: androidx.compose.ui.unit.Dp, onChange: (String, String) -> Unit) {
    var dateValue by remember(date) { mutableStateOf(date) }
    var timeValue by remember(time) { mutableStateOf(time) }
    Column(Modifier.width(width).height(40.dp).border(1.dp, GridBorder), verticalArrangement = Arrangement.Center) {
        BasicTextField(
            value = timeValue,
            onValueChange = { timeValue = it; onChange(dateValue, timeValue) },
            textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 1.dp)
        )
        Divider(color = GridBorder, thickness = 0.5.dp)
        BasicTextField(
            value = dateValue,
            onValueChange = { dateValue = it; onChange(dateValue, timeValue) },
            textStyle = TextStyle(fontSize = 8.sp, textAlign = TextAlign.Center, color = Color.Black),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 1.dp)
        )
    }
}
