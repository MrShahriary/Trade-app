package com.example.cryptoscanner

import android.graphics.Paint
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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

private val LEVEL_COLOR = 0xFF9E9E9E.toInt()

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

    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(timeframe, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        if (data.shown.isEmpty()) {
            Text("No chart data available")
        } else {
            PriceChart(data.shown, times, s)

            PanelTitle("RSI ${s.rsiLength}")
            if (hasValues(data.rsi)) {
                OscillatorChart(
                    height = s.rsiHeight,
                    times = times,
                    showLabels = false,
                    lines = listOf(Pair(data.rsi, colorOr(s.rsiColor, 0xFF7E57C2.toInt()))),
                    lineWidth = s.rsiWidth.toFloat(),
                    yMin = 0f,
                    yMax = 100f,
                    levels = if (s.rsiLevels) listOf(s.rsiLower.toDouble(), s.rsiUpper.toDouble()) else emptyList()
                )
            } else {
                Text("Not enough data for RSI")
            }

            PanelTitle("Stoch ${s.stochKLength},${s.stochKSmooth},${s.stochDSmooth}")
            if (hasValues(data.stochK)) {
                val stochLines = mutableListOf<Pair<List<Double?>, Int>>()
                stochLines += Pair(data.stochK, colorOr(s.stochKColor, 0xFF2962FF.toInt()))
                if (s.stochShowD) stochLines += Pair(data.stochD, colorOr(s.stochDColor, 0xFFFF6D00.toInt()))
                OscillatorChart(
                    height = s.stochHeight,
                    times = times,
                    showLabels = false,
                    lines = stochLines,
                    lineWidth = s.stochWidth.toFloat(),
                    yMin = 0f,
                    yMax = 100f,
                    levels = if (s.stochLevels) listOf(s.stochLower.toDouble(), s.stochUpper.toDouble()) else emptyList()
                )
            } else {
                Text("Not enough data for Stochastic")
            }

            PanelTitle("Momentum ${s.momLength}")
            if (hasValues(data.mom)) {
                val momLevels = mutableListOf<Double>()
                if (s.momZero) momLevels += 0.0
                if (s.momLevels) {
                    momLevels += s.momLower.toDouble()
                    momLevels += s.momUpper.toDouble()
                }
                OscillatorChart(
                    height = s.momHeight,
                    times = times,
                    showLabels = false,
                    lines = listOf(Pair(data.mom, colorOr(s.momColor, 0xFFE91E63.toInt()))),
                    lineWidth = s.momWidth.toFloat(),
                    yMin = null,
                    yMax = null,
                    levels = momLevels
                )
            } else {
                Text("Not enough data for Momentum")
            }

            PanelTitle("MACD ${s.macdFast},${s.macdSlow},${s.macdSignal}")
            if (hasValues(data.macd)) {
                MacdChart(data, times, s)
            } else {
                Text("Not enough data for MACD")
            }
        }
    }
}

@Composable
private fun PanelTitle(text: String) {
    Text(text, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun PriceChart(shown: List<Candle>, times: List<Long>, s: ChartSettings) {
    val up = colorOr(s.upBody, 0xFF26A69A.toInt())
    val down = colorOr(s.downBody, 0xFFEF5350.toInt())
    val wick = colorOr(s.wickColor, 0xFF9E9E9E.toInt())
    AndroidView(
        factory = { ctx -> CandleStickChart(ctx) },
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
        modifier = Modifier.fillMaxWidth().height(s.priceHeight.coerceAtLeast(80).dp)
    )
}

@Composable
private fun OscillatorChart(
    height: Int,
    times: List<Long>,
    showLabels: Boolean,
    lines: List<Pair<List<Double?>, Int>>,
    lineWidth: Float,
    yMin: Float?,
    yMax: Float?,
    levels: List<Double>
) {
    AndroidView(
        factory = { ctx -> LineChart(ctx) },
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
                    lineWidth = 1f
                    enableDashedLine(8f, 6f, 0f)
                }
                chart.axisLeft.addLimitLine(limit)
            }
            chart.invalidate()
        },
        modifier = Modifier.fillMaxWidth().height(height.coerceAtLeast(60).dp)
    )
}

@Composable
private fun MacdChart(data: ChartData, times: List<Long>, s: ChartSettings) {
    val macdColor = colorOr(s.macdColor, 0xFF2962FF.toInt())
    val signalColor = colorOr(s.macdSignalColor, 0xFFFF6D00.toInt())
    val histUp = colorOr(s.histUpColor, 0xFF26A69A.toInt())
    val histDown = colorOr(s.histDownColor, 0xFFEF5350.toInt())
    AndroidView(
        factory = { ctx -> CombinedChart(ctx) },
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
        modifier = Modifier.fillMaxWidth().height(s.macdHeight.coerceAtLeast(60).dp)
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
