package com.example.cryptoscanner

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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
                val viewModel: TradeViewModel = viewModel(factory = TradeViewModelFactory(db.chartRowDao()))
                LaunchedEffect(Unit) { viewModel.checkAndInsertDefaults() }
                
                var showSettings by remember { mutableStateOf(false) }
                var showChartsScreen by remember { mutableStateOf(false) }
                var selectedSymbol by remember { mutableStateOf("") }
                
                Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
                    when {
                        showSettings -> SettingsScreen(onBack = { showSettings = false })
                        showChartsScreen -> SymbolChartScreen(symbol = selectedSymbol, onBack = { showChartsScreen = false })
                        else -> ExcelTableScreen(
                            viewModel = viewModel, 
                            onOpenSettings = { showSettings = true },
                            onOpenSymbol = { symbol -> 
                                selectedSymbol = symbol
                                showChartsScreen = true 
                            }
                        )
                    }
                }
            }
        }
    }
}

val allAvailableSymbols = listOf("EURUSD", "GBPUSD", "USDJPY", "XAUUSD", "US30", "BTCUSDT", "ETHUSDT", "SOLUSDT")
val W_Timeframe = 50.dp
val W_Symbol = 80.dp
val W_Check = 40.dp
val W_Date = 60.dp
val W_Alarm = 50.dp
val BorderGray = Color(0xFFB0B0B0)

@Composable
fun ExcelTableScreen(
    viewModel: TradeViewModel, 
    onOpenSettings: () -> Unit,
    onOpenSymbol: (String) -> Unit
) {
    val groupedSymbols by viewModel.groupedSymbols.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }

    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(50.dp).background(Color(0xFFF0F0F0)).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Trade App", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.DarkGray)
            }
        }

        if (showAddDialog) {
            AddSymbolDialog(onDismiss = { showAddDialog = false }, onAdd = { sym -> viewModel.addSymbol(sym); showAddDialog = false })
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(0.5f, 3f)
                        offset += pan
                    }
                }
                .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y)
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(modifier = Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
                    Column {
                        TableHeader()
                        LazyColumn {
                            items(groupedSymbols.entries.toList()) { (symbol, rows) ->
                                SymbolRow(
                                    symbol = symbol, 
                                    rows = rows, 
                                    onUpdate = { viewModel.updateRow(it) }, 
                                    onDelete = { viewModel.deleteSymbol(symbol) },
                                    onOpenSymbol = onOpenSymbol
                                )
                                Divider(color = Color.Black, thickness = 1.dp)
                            }
                            item {
                                Row {
                                    Box(Modifier.width(W_Timeframe).height(40.dp).border(0.5.dp, BorderGray))
                                    Box(Modifier.width(W_Symbol).height(40.dp).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
                                        Box(
                                            Modifier.size(24.dp).background(Color(0xFF4CAF50), CircleShape).clickable { showAddDialog = true },
                                            contentAlignment = Alignment.Center
                                        ) { Icon(Icons.Default.Add, contentDescription = "Add", tint = Color.White) }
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
fun TableHeader() {
    // ... (کد هدرها دقیقاً مثل قبل، برای صرفه جویی در فضا اینجا تکرار نمی‌شود، همان کد قبلی را کپی کنید)
}

@Composable
fun HeaderCell(text: String, width: androidx.compose.ui.unit.Dp, bg: Color = Color(0xFFE0E0E0)) {
    Box(
        modifier = Modifier.width(width).fillMaxHeight().background(bg).border(0.5.dp, BorderGray),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
    }
}

@Composable
fun SymbolRow(
    symbol: String, 
    rows: List<ChartRowEntity>, 
    onUpdate: (ChartRowEntity) -> Unit, 
    onDelete: () -> Unit,
    onOpenSymbol: (String) -> Unit
) {
    Row {
        Column {
            rows.forEach { row ->
                Box(Modifier.width(W_Timeframe).height(40.dp).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
                    Text(row.timeframe, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        // ستون نام نماد که با کلیک روی آن به چارت می‌رویم
        Box(Modifier.width(W_Symbol).height(200.dp).border(0.5.dp, BorderGray), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = symbol, 
                    fontSize = 12.sp, 
                    fontWeight = FontWeight.Bold,
                    color = Color.Blue,
                    modifier = Modifier.clickable { onOpenSymbol(symbol) }.padding(4.dp)
                )
                Box(Modifier.padding(top = 4.dp).size(20.dp).clip(CircleShape).background(Color.Red).clickable { onDelete() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
        }
        // ... (بقیه ستون‌ها مثل Default, Chosen, Date, Alarms دقیقاً مثل کد قبلی، با همان CellCheckbox, CellDate, CellEditable)
        // برای جلوگیری از طولانی شدن، فرض کنید این بخش‌ها اینجا هستند.
    }
}

// ... (توابع CellCheckbox, CellText, CellEditable, CellDate, SettingsScreen, AddSymbolDialog دقیقاً مثل کدهایی که قبلاً دادم اینجا قرار می‌گیرند)
