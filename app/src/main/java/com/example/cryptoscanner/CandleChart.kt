package com.example.cryptoscanner

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.github.mikephil.charting.charts.BarLineChartBase
import com.github.mikephil.charting.charts.CandleStickChart
import com.github.mikephil.charting.charts.CombinedChart
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.LimitLine
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.CandleData
import com.github.mikephil.charting.data.CandleDataSet
import com.github.mikephil.charting.data.CandleEntry
import com.github.mikephil.charting.data.CombinedData
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.ValueFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

private const val LEFT_OFFSET_DP = 62f
private const val RIGHT_OFFSET_DP = 6f
private val LEVEL_COLOR = 0xFF9E9E9E.toInt()
private val CURSOR_LINE = Color(0xFF455A64)
private val TAG_BG = Color(0xFF1E88E5)

private class ChartData(
    val shown: List<Candle>,
    val rsi: List<Double?>,
    val stochK: List<Double?>,
    val stochD: List<Double?>,
    val mom: List<Double?>,
    val macd: List<Double?>,
    val macdSignal: List<Double?>,
    val hist: List<Double?>
)

private class ChartRef {
    var chart: BarLineChartBase<*>? = null
}

private data class CursorState(val panel: Int, val index: Int, val pos: Offset)

// تبدیل مختصات پیکسلی به داده و برعکس، بر اساس ناحیهٔ رسم هر نمودار
private class PanelGeo(private val chart: BarLineChartBase<*>) {
    fun xToPx(index: Float): Float {
        val r = chart.viewPortHandler.contentRect
        val mn = chart.xAxis.axisMinimum
        val mx = chart.xAxis.axisMaximum
        if (mx - mn == 0f) return r.left
        return r.left + (index - mn) / (mx - mn) * r.width()
    }

    fun pxToX(px: Float): Float {
        val r = chart.viewPortHandler.contentRect
        val mn = chart.xAxis.axisMinimum
        val mx = chart.xAxis.axisMaximum
        if (r.width() == 0f) return mn
        return mn + (px - r.left) / r.width() * (mx - mn)
    }

    fun pxToY(py: Float): Double {
        val r = chart.viewPortHandler.contentRect
        val mn = chart.axisLeft.axisMinimum.toDouble()
        val mx = chart.axisLeft.axisMaximum.toDouble()
        if (r.height() == 0f) return mn
        return mx - (py - r.top) / r.height() * (mx - mn)
    }
}

// کندل‌های نمایش (معمولی یا رنکو) و همهٔ اندیکاتورها روی همان سری محاسبه می‌شوند
private fun computeChartData(raw: List<Candle>, s: ChartSettings): ChartData {
    val shown = if (s.candleType == "renko") {
        val brick = Renko.brickSize(raw, s.renkoUseAtr, s.renkoAtrLength, s.renkoFixed.toDoubleOrNull() ?: 0.001)
        Renko.build(raw, brick, s.renkoWicks)
    } else {
        raw
    }
    val rsi = Indicators.rsi(shown, s.rsiLength, s.rsiSource)
    val stoch = Indicators.stochastic(shown, s.stochKLength, s.stochKSmooth, s.stochDSmooth)
    val mom = Indicators.momentum(shown, s.momLength, s.momSource)
    val macd = Indicators.macd(
        shown, s.macdFast, s.macdSlow, s.macdSignal, s.macdSource, s.macdOscMa, s.macdSignalMa
    )
    return ChartData(shown, rsi, stoch.k, stoch.d, mom, macd.macd, macd.signal, macd.hist)
}

private fun hasValues(list: List<Double?>): Boolean = list.any { it != null }

// تعداد رقم اعشار بر اساس بزرگی قیمت
private fun priceDecimals(shown: List<Candle>): Int {
    if (shown.isEmpty()) return 2
    val p = shown[shown.size / 2].close
    return when {
        p >= 1000 -> 2
        p >= 10 -> 3
        p >= 1 -> 5
        else -> 6
    }
}

private fun fmt(v: Double?, decimals: Int): String =
    if (v == null) "—" else String.format(Locale.US, "%.${decimals}f", v)

private fun fmtTime(t: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.US).apply { timeZone = TimeZone.getTimeZone("Asia/Tehran") }.format(Date(t))

@Composable
fun CachedSymbolChartScreen(viewModel: TradeViewModel, symbol: String, filterType: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val settings = remember { ChartSettings.load(context) }
    val grouped by viewModel.groupedSymbols.collectAsState()
    val chartCache by viewModel.chartCache.collectAsState()
    val rows = grouped[symbol].orEmpty()
    val timeframes = remember(rows, filterType) {
        when (filterType) {
            "Df" -> rows.map { it.timeframe }
            "Ch" -> rows.filter { it.isChosen }.map { it.timeframe }
            else -> rows.map { it.timeframe }.filter { it.equals(filterType, true) }.ifEmpty { listOf(filterType) }
        }.distinct()
    }

    LaunchedEffect(symbol, timeframes) {
        timeframes.forEach { viewModel.loadChart(symbol, it) }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
            Text("$symbol Charts", fontWeight = FontWeight.Bold)
        }
        Divider()
        if (timeframes.isEmpty()) {
            Text("No timeframes available.", modifier = Modifier.padding(16.dp))
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(8.dp)) {
                items(timeframes) { tf ->
                    TimeframeCharts(tf, chartCache["$symbol|${tf.lowercase(Locale.ROOT)}"].orEmpty(), settings)
                }
            }
        }
    }
}

@Composable
private fun TimeframeCharts(timeframe: String, raw: List<Candle>, s: ChartSettings) {
    val data = remember(raw, s) { computeChartData(raw, s) }
    val times = remember(data) { data.shown.map { it.time } }
    val n = data.shown.size
    val priceDec = remember(data) { priceDecimals(data.shown) }
    var cursor by remember(data) { mutableStateOf<CursorState?>(null) }
    val onCursor: (CursorState?) -> Unit = { cursor = it }

    val refPrice = remember { ChartRef() }
    val refRsi = remember { ChartRef() }
    val refStoch = remember { ChartRef() }
    val refMom = remember { ChartRef() }
    val refMacd = remember { ChartRef() }

    val idx = cursor?.index?.takeIf { it in 0 until n }
    val c = idx?.let { data.shown[it] }
    val timeText = c?.let { fmtTime(it.time) }

    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(timeframe, fontWeight = FontWeight.Bold, fontSize = 14.sp)

        if (n == 0) {
            Text("No chart data available")
        } else {
            Readout(
                title = timeText ?: "Price",
                values = if (c != null) {
                    "O ${fmt(c.open, priceDec)}  H ${fmt(c.high, priceDec)}  L ${fmt(c.low, priceDec)}  C ${fmt(c.close, priceDec)}"
                } else ""
            )
            PanelFrame(0, s.priceHeight, refPrice, n, cursor, onCursor, priceDec, null) {
                PriceChartView(data.shown, times, s, refPrice)
            }

            Readout("RSI ${s.rsiLength}", fmt(idx?.let { data.rsi.getOrNull(it) }, 2))
            if (hasValues(data.rsi)) {
                PanelFrame(1, s.rsiHeight, refRsi, n, cursor, onCursor, 2, null) {
                    OscillatorView(
                        times = times,
                        showLabels = false,
                        lines = listOf(Pair(data.rsi, colorOr(s.rsiColor, 0xFF7E57C2.toInt()))),
                        lineWidth = s.rsiWidth.toFloat(),
                        yMin = 0f,
                        yMax = 100f,
                        levels = if (s.rsiLevels) listOf(s.rsiLower.toDouble(), s.rsiUpper.toDouble()) else emptyList(),
                        ref = refRsi
                    )
                }
            } else {
                Text("Not enough data for RSI")
            }

            val kVal = idx?.let { data.stochK.getOrNull(it) }
            val dVal = idx?.let { data.stochD.getOrNull(it) }
            Readout(
                "Stoch ${s.stochKLength},${s.stochKSmooth},${s.stochDSmooth}",
                "%K ${fmt(kVal, 2)}" + if (s.stochShowD) "  %D ${fmt(dVal, 2)}" else ""
            )
            if (hasValues(data.stochK)) {
                val stochLines = mutableListOf<Pair<List<Double?>, Int>>()
                stochLines += Pair(data.stochK, colorOr(s.stochKColor, 0xFF2962FF.toInt()))
                if (s.stochShowD) stochLines += Pair(data.stochD, colorOr(s.stochDColor, 0xFFFF6D00.toInt()))
                PanelFrame(2, s.stochHeight, refStoch, n, cursor, onCursor, 2, null) {
                    OscillatorView(
                        times = times,
                        showLabels = false,
                        lines = stochLines,
                        lineWidth = s.stochWidth.toFloat(),
                        yMin = 0f,
                        yMax = 100f,
                        levels = if (s.stochLevels) listOf(s.stochLower.toDouble(), s.stochUpper.toDouble()) else emptyList(),
                        ref = refStoch
                    )
                }
            } else {
                Text("Not enough data for Stochastic")
            }

            Readout("Momentum ${s.momLength}", fmt(idx?.let { data.mom.getOrNull(it) }, priceDec))
            if (hasValues(data.mom)) {
                val momLevels = mutableListOf<Double>()
                if (s.momZero) momLevels += 0.0
                if (s.momLevels) {
                    momLevels += s.momLower.toDouble()
                    momLevels += s.momUpper.toDouble()
                }
                PanelFrame(3, s.momHeight, refMom, n, cursor, onCursor, priceDec, null) {
                    OscillatorView(
                        times = times,
                        showLabels = false,
                        lines = listOf(Pair(data.mom, colorOr(s.momColor, 0xFFE91E63.toInt()))),
                        lineWidth = s.momWidth.toFloat(),
                        yMin = null,
                        yMax = null,
                        levels = momLevels,
                        ref = refMom
                    )
                }
            } else {
                Text("Not enough data for Momentum")
            }

            val mVal = idx?.let { data.macd.getOrNull(it) }
            val sVal = idx?.let { data.macdSignal.getOrNull(it) }
            val hVal = idx?.let { data.hist.getOrNull(it) }
            Readout(
                "MACD ${s.macdFast},${s.macdSlow},${s.macdSignal}",
                "M ${fmt(mVal, priceDec)}  S ${fmt(sVal, priceDec)}  H ${fmt(hVal, priceDec)}"
            )
            if (hasValues(data.macd)) {
                PanelFrame(4, s.macdHeight, refMacd, n, cursor, onCursor, priceDec, timeText) {
                    MacdView(data, times, s, refMacd)
                }
            } else {
                Text("Not enough data for MACD")
            }
        }
    }
}

// سطر عنوان و مقادیر در لحظهٔ نشانگر (مقادیر با فونت درشت)
@Composable
private fun Readout(title: String, values: String) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text(values, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

// قاب هر نمودار: نشانگر آزاد با نگه داشتن انگشت و کشیدن، بدون مگنت
@Composable
private fun PanelFrame(
    id: Int,
    heightDp: Int,
    ref: ChartRef,
    count: Int,
    cursor: CursorState?,
    onCursor: (CursorState?) -> Unit,
    valueDecimals: Int,
    timeTag: String?,
    content: @Composable () -> Unit
) {
    val h = heightDp.coerceAtLeast(60)
    Box(
        Modifier.fillMaxWidth().height(h.dp)
            .pointerInput(id, count) {
                fun handle(pos: Offset) {
                    val chart = ref.chart ?: return
                    if (count == 0) return
                    val index = PanelGeo(chart).pxToX(pos.x).roundToInt().coerceIn(0, count - 1)
                    onCursor(CursorState(id, index, pos))
                }
                detectDragGesturesAfterLongPress(
                    onDragStart = { handle(it) },
                    onDrag = { change, _ ->
                        change.consume()
                        handle(change.position)
                    },
                    onDragEnd = { onCursor(null) },
                    onDragCancel = { onCursor(null) }
                )
            }
    ) {
        content()

        val c = cursor
        val geo = ref.chart?.let { PanelGeo(it) }
        if (c != null && geo != null) {
            val x = geo.xToPx(c.index.toFloat())
            Canvas(Modifier.fillMaxSize()) {
                drawLine(CURSOR_LINE, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
                if (c.panel == id) {
                    drawLine(CURSOR_LINE, Offset(0f, c.pos.y), Offset(size.width, c.pos.y), strokeWidth = 1.dp.toPx())
                }
            }
            if (c.panel == id) {
                val value = geo.pxToY(c.pos.y)
                Tag(
                    text = fmt(value, valueDecimals),
                    modifier = Modifier.offset {
                        IntOffset(0, (c.pos.y - 10.dp.toPx()).roundToInt().coerceAtLeast(0))
                    }
                )
            }
            if (timeTag != null) {
                Tag(
                    text = timeTag,
                    modifier = Modifier.offset {
                        IntOffset(
                            (x - 40.dp.toPx()).roundToInt().coerceAtLeast(0),
                            (h.dp.toPx() - 22.dp.toPx()).roundToInt()
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun Tag(text: String, modifier: Modifier) {
    Box(modifier.background(TAG_BG).padding(horizontal = 4.dp, vertical = 2.dp)) {
        Text(text, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

private fun applyOffsets(chart: BarLineChartBase<*>) {
    chart.setExtraLeftOffset(LEFT_OFFSET_DP)
    chart.setExtraRightOffset(RIGHT_OFFSET_DP)
}

@Composable
private fun PriceChartView(shown: List<Candle>, times: List<Long>, s: ChartSettings, ref: ChartRef) {
    val up = colorOr(s.upBody, 0xFF26A69A.toInt())
    val down = colorOr(s.downBody, 0xFFEF5350.toInt())
    val wick = colorOr(s.wickColor, 0xFF9E9E9E.toInt())
    AndroidView(
        factory = { ctx -> CandleStickChart(ctx).also { ref.chart = it; applyOffsets(it) } },
        update = { chart ->
            setupBase(chart, shown.size, times, showLabels = false)
            val entries = shown.mapIndexed { i, c ->
                CandleEntry(i.toFloat(), c.high.toFloat(), c.low.toFloat(), c.open.toFloat(), c.close.toFloat())
            }
            val set = CandleDataSet(entries, "price").apply {
                increasingColor = up
                decreasingColor = down
                increasingPaintStyle = Paint.Style.FILL
                decreasingPaintStyle = Paint.Style.FILL
                shadowColor = wick
                shadowWidth = 1f
                neutralColor = wick
                setDrawValues(false)
            }
            chart.data = CandleData(set)
            chart.invalidate()
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun OscillatorView(
    times: List<Long>,
    showLabels: Boolean,
    lines: List<Pair<List<Double?>, Int>>,
    lineWidth: Float,
    yMin: Float?,
    yMax: Float?,
    levels: List<Double>,
    ref: ChartRef
) {
    AndroidView(
        factory = { ctx -> LineChart(ctx).also { ref.chart = it; applyOffsets(it) } },
        update = { chart ->
            setupBase(chart, times.size, times, showLabels)
            val dataSets = lines.mapIndexed { i, pair -> lineSet("line$i", pair.first, pair.second, lineWidth) }
            chart.data = LineData(dataSets)

            if (yMin != null) chart.axisLeft.axisMinimum = yMin else chart.axisLeft.resetAxisMinimum()
            if (yMax != null) chart.axisLeft.axisMaximum = yMax else chart.axisLeft.resetAxisMaximum()

            chart.axisLeft.removeAllLimitLines()
            levels.forEach { level ->
                val limit = LimitLine(level.toFloat()).apply {
                    lineColor = LEVEL_COLOR
                    this.lineWidth = 1f
                    enableDashedLine(8f, 6f, 0f)
                }
                chart.axisLeft.addLimitLine(limit)
            }
            chart.invalidate()
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun MacdView(data: ChartData, times: List<Long>, s: ChartSettings, ref: ChartRef) {
    val macdColor = colorOr(s.macdColor, 0xFF2962FF.toInt())
    val signalColor = colorOr(s.macdSignalColor, 0xFFFF6D00.toInt())
    val histUp = colorOr(s.histUpColor, 0xFF26A69A.toInt())
    val histDown = colorOr(s.histDownColor, 0xFFEF5350.toInt())
    AndroidView(
        factory = { ctx -> CombinedChart(ctx).also { ref.chart = it; applyOffsets(it) } },
        update = { chart ->
            val n = data.shown.size
            setupBase(chart, n, times, showLabels = true)

            val macdSet = lineSet("MACD", data.macd, macdColor, s.macdWidth.toFloat())
            val signalSet = lineSet("Signal", data.macdSignal, signalColor, s.macdWidth.toFloat())

            val combined = CombinedData()
            combined.setData(LineData(macdSet, signalSet))
            if (s.macdShowHist) {
                val barEntries = ArrayList<BarEntry>()
                val barColors = ArrayList<Int>()
                for (i in 0 until n) {
                    val v = data.hist[i] ?: 0.0
                    barEntries.add(BarEntry(i.toFloat(), v.toFloat()))
                    barColors.add(if (v >= 0) histUp else histDown)
                }
                val barSet = BarDataSet(barEntries, "Histogram").apply {
                    setColors(barColors)
                    setDrawValues(false)
                }
                combined.setData(BarData(barSet))
            }

            chart.drawOrder = arrayOf(CombinedChart.DrawOrder.BAR, CombinedChart.DrawOrder.LINE)
            chart.data = combined
            chart.invalidate()
        },
        modifier = Modifier.fillMaxSize()
    )
}

private fun lineSet(name: String, series: List<Double?>, lineColorValue: Int, widthValue: Float): LineDataSet {
    val entries = ArrayList<Entry>()
    series.forEachIndexed { i, v ->
        if (v != null) entries.add(Entry(i.toFloat(), v.toFloat()))
    }
    return LineDataSet(entries, name).apply {
        color = lineColorValue
        lineWidth = widthValue
        setDrawCircles(false)
        setDrawValues(false)
        setDrawHighlightIndicators(false)
        mode = LineDataSet.Mode.LINEAR
    }
}

private fun setupBase(chart: BarLineChartBase<*>, n: Int, times: List<Long>, showLabels: Boolean) {
    chart.description.isEnabled = false
    chart.legend.isEnabled = false
    chart.setDrawGridBackground(false)
    chart.setDrawBorders(false)
    chart.setTouchEnabled(false)

    chart.axisRight.isEnabled = false
    chart.axisLeft.setDrawGridLines(false)
    chart.axisLeft.textSize = 9f
    chart.axisLeft.removeAllLimitLines()

    chart.xAxis.setDrawGridLines(false)
    chart.xAxis.position = XAxis.XAxisPosition.BOTTOM
    chart.xAxis.setDrawLabels(showLabels)
    chart.xAxis.textSize = 9f
    chart.xAxis.valueFormatter = timeFormatter(times)
    chart.xAxis.axisMinimum = -0.5f
    chart.xAxis.axisMaximum = (n - 0.5f).coerceAtLeast(0.5f)
}

private fun timeFormatter(times: List<Long>): ValueFormatter {
    val fmt = SimpleDateFormat("HH:mm", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("Asia/Tehran")
    }
    return object : ValueFormatter() {
        override fun getFormattedValue(value: Float): String {
            val idx = value.roundToInt()
            return times.getOrNull(idx)?.let { fmt.format(Date(it)) } ?: ""
        }
    }
}
