package com.example.cryptoscanner

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val DEFAULT_BARS = 100
private const val MIN_BARS = 12
private const val RIGHT_AXIS_DP = 58f
private const val TIME_AXIS_DP = 18f
private val TAG_BG = Color(0xFF1E88E5)
private val SEPARATOR = Color(0xFFBDBDBD)
private val LEVEL = Color(0xFF9E9E9E)
private val CURSOR_LINE = Color(0xFF455A64)
private val IRAN_TZ: TimeZone = TimeZone.getTimeZone("Asia/Tehran")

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

// هندسه بلوک: پنل‌ها از بالا به پایین، محور قیمت در سمت راست، محور زمان در پایین
private class ChartLayout(
    val canvasSize: Size,
    val density: Float,
    val heights: FloatArray,
    val rightAxis: Float,
    val timeAxis: Float
) {
    val plotLeft = 0f
    val plotRight = canvasSize.width - rightAxis
    val tops = FloatArray(heights.size)
    val bottoms = FloatArray(heights.size)

    init {
        var y = 0f
        for (i in heights.indices) {
            tops[i] = y
            bottoms[i] = y + heights[i]
            y += heights[i]
        }
    }

    fun panelAt(y: Float): Int {
        for (i in heights.indices) {
            if (y >= tops[i] && y < bottoms[i]) return i
        }
        return -1
    }

    fun step(count: Int): Float = (plotRight - plotLeft) / count.coerceAtLeast(1)

    fun xOf(index: Float, start: Float, count: Int): Float = plotLeft + (index - start + 0.5f) * step(count)
}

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

private fun fmtVal(v: Double, dec: Int): String = String.format(Locale.US, "%.${dec}f", v)

private fun fmtTime(ms: Long, pattern: String): String =
    SimpleDateFormat(pattern, Locale.US).apply { timeZone = IRAN_TZ }.format(Date(ms))

private fun clampStart(start: Float, count: Int, n: Int): Float =
    start.coerceIn(0f, (n - count).coerceAtLeast(0).toFloat())

private fun rangeOf(includeZero: Boolean, fromIdx: Int, toIdx: Int, vararg series: List<Double?>): Pair<Double, Double> {
    var lo = Double.MAX_VALUE
    var hi = -Double.MAX_VALUE
    if (includeZero) {
        lo = 0.0
        hi = 0.0
    }
    for (sr in series) {
        for (i in fromIdx until toIdx) {
            val v = sr.getOrNull(i) ?: continue
            lo = min(lo, v)
            hi = max(hi, v)
        }
    }
    if (lo > hi) return Pair(-1.0, 1.0)
    val pad = max((hi - lo) * 0.08, 1e-9)
    return Pair(lo - pad, hi + pad)
}

private fun DrawScope.drawLabel(text: String, x: Float, y: Float, paint: Paint) {
    drawContext.canvas.nativeCanvas.drawText(text, x, y, paint)
}

private fun DrawScope.drawTag(text: String, x: Float, y: Float, tagPaint: Paint) {
    val w = tagPaint.measureText(text) + 10f
    val h = tagPaint.textSize + 8f
    drawRect(TAG_BG, topLeft = Offset(x, y - h / 2f), size = Size(w, h))
    drawContext.canvas.nativeCanvas.drawText(text, x + 5f, y + tagPaint.textSize / 3f, tagPaint)
}

private fun DrawScope.drawChartBlock(
    data: ChartData,
    s: ChartSettings,
    lay: ChartLayout,
    start: Float,
    count: Int,
    cIdx: Int,
    cPanel: Int,
    cX: Float,
    cY: Float,
    priceDec: Int,
    labelPaint: Paint,
    tagPaint: Paint
) {
    val n = data.shown.size
    val fromIdx = floor(start).toInt().coerceIn(0, n - 1)
    val toIdx = min(n, fromIdx + count + 2)

    // محدوده‌های هر پنل
    val mins = DoubleArray(5)
    val maxs = DoubleArray(5)
    val decs = IntArray(5)

    var lo = Double.MAX_VALUE
    var hi = -Double.MAX_VALUE
    for (i in fromIdx until toIdx) {
        lo = min(lo, data.shown[i].low)
        hi = max(hi, data.shown[i].high)
    }
    if (lo > hi) {
        lo = 0.0
        hi = 1.0
    }
    val pad = max((hi - lo) * 0.05, 1e-9)
    mins[0] = lo - pad
    maxs[0] = hi + pad
    decs[0] = priceDec
    mins[1] = 0.0
    maxs[1] = 100.0
    decs[1] = 1
    mins[2] = 0.0
    maxs[2] = 100.0
    decs[2] = 1
    val (momLo, momHi) = rangeOf(false, fromIdx, toIdx, data.mom)
    mins[3] = momLo
    maxs[3] = momHi
    decs[3] = priceDec
    val (macdLo, macdHi) = rangeOf(true, fromIdx, toIdx, data.macd, data.macdSignal, data.hist)
    mins[4] = macdLo
    maxs[4] = macdHi
    decs[4] = priceDec

    fun yOf(p: Int, v: Double): Float {
        val top = lay.tops[p]
        val bot = lay.bottoms[p]
        val span = max(maxs[p] - mins[p], 1e-9)
        return bot - ((v - mins[p]) / span).toFloat() * (bot - top)
    }

    fun valueAt(p: Int, y: Float): Double {
        val top = lay.tops[p]
        val bot = lay.bottoms[p]
        val span = max(maxs[p] - mins[p], 1e-9)
        return mins[p] + ((bot - y) / (bot - top)).toDouble() * span
    }

    val upC = Color(colorOr(s.upBody, 0xFF26A69A.toInt()))
    val downC = Color(colorOr(s.downBody, 0xFFEF5350.toInt()))
    val wickC = Color(colorOr(s.wickColor, 0xFF9E9E9E.toInt()))
    val rsiC = Color(colorOr(s.rsiColor, 0xFF7E57C2.toInt()))
    val stochKC = Color(colorOr(s.stochKColor, 0xFF2962FF.toInt()))
    val stochDC = Color(colorOr(s.stochDColor, 0xFFFF6D00.toInt()))
    val momC = Color(colorOr(s.momColor, 0xFFE91E63.toInt()))
    val macdC = Color(colorOr(s.macdColor, 0xFF2962FF.toInt()))
    val sigC = Color(colorOr(s.macdSignalColor, 0xFFFF6D00.toInt()))
    val histUpC = Color(colorOr(s.histUpColor, 0xFF26A69A.toInt()))
    val histDownC = Color(colorOr(s.histDownColor, 0xFFEF5350.toInt()))

    val step = lay.step(count)
    val bodyW = step * 0.7f

    fun drawSeries(series: List<Double?>, p: Int, color: Color, width: Float) {
        val path = Path()
        var started = false
        for (i in fromIdx until toIdx) {
            val v = series.getOrNull(i)
            if (v == null) {
                started = false
                continue
            }
            val x = lay.xOf(i.toFloat(), start, count)
            val y = yOf(p, v)
            if (started) path.lineTo(x, y) else path.moveTo(x, y)
            started = true
        }
        drawPath(path, color, style = Stroke(width = width))
    }

    fun drawHist(series: List<Double?>, p: Int, upCol: Color, downCol: Color) {
        val zeroY = yOf(p, 0.0)
        for (i in fromIdx until toIdx) {
            val v = series.getOrNull(i) ?: continue
            val x = lay.xOf(i.toFloat(), start, count)
            val y = yOf(p, v)
            drawRect(
                if (v >= 0) upCol else downCol,
                topLeft = Offset(x - bodyW / 2f, min(y, zeroY)),
                size = Size(bodyW, max(1f, abs(zeroY - y)))
            )
        }
    }

    fun level(p: Int, v: Double) {
        val y = yOf(p, v)
        drawLine(
            LEVEL,
            Offset(lay.plotLeft, y),
            Offset(lay.plotRight, y),
            strokeWidth = 1f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
        )
    }

    // خطوط جداکننده پنل‌ها و محور قیمت
    for (p in 1 until 5) {
        drawLine(SEPARATOR, Offset(0f, lay.tops[p]), Offset(lay.plotRight, lay.tops[p]), strokeWidth = 1f)
    }
    drawLine(SEPARATOR, Offset(lay.plotRight, 0f), Offset(lay.plotRight, lay.bottoms[4]), strokeWidth = 1f)

    // کندل‌ها و سری‌های اندیکاتور (داخل ناحیهٔ رسم)
    clipRect(lay.plotLeft, 0f, lay.plotRight, lay.bottoms[4]) {
        for (i in fromIdx until toIdx) {
            val c = data.shown[i]
            val x = lay.xOf(i.toFloat(), start, count)
            drawLine(wickC, Offset(x, yOf(0, c.high)), Offset(x, yOf(0, c.low)), strokeWidth = 1f)
            val yo = yOf(0, c.open)
            val yc = yOf(0, c.close)
            drawRect(
                if (c.close >= c.open) upC else downC,
                topLeft = Offset(x - bodyW / 2f, min(yo, yc)),
                size = Size(bodyW, max(1f, abs(yc - yo)))
            )
        }
        drawSeries(data.rsi, 1, rsiC, s.rsiWidth.toFloat())
        drawSeries(data.stochK, 2, stochKC, s.stochWidth.toFloat())
        if (s.stochShowD) drawSeries(data.stochD, 2, stochDC, s.stochWidth.toFloat())
        drawSeries(data.mom, 3, momC, s.momWidth.toFloat())
        if (s.macdShowHist) drawHist(data.hist, 4, histUpC, histDownC)
        drawSeries(data.macd, 4, macdC, s.macdWidth.toFloat())
        drawSeries(data.macdSignal, 4, sigC, s.macdWidth.toFloat())
    }

    // خطوط مرجع
    if (s.rsiLevels) {
        level(1, s.rsiLower.toDouble())
        level(1, s.rsiUpper.toDouble())
    }
    if (s.stochLevels) {
        level(2, s.stochLower.toDouble())
        level(2, s.stochUpper.toDouble())
    }
    if (s.momLevels) {
        level(3, s.momLower.toDouble())
        level(3, s.momUpper.toDouble())
    }
    if (s.momZero) level(3, 0.0)
    level(4, 0.0)

    // عنوان هر پنل اندیکاتور
    val titles = listOf(
        "",
        "RSI ${s.rsiLength}",
        "Stoch ${s.stochKLength},${s.stochKSmooth},${s.stochDSmooth}",
        "Momentum ${s.momLength}",
        "MACD ${s.macdFast},${s.macdSlow},${s.macdSignal}"
    )
    for (p in 1 until 5) {
        drawLabel(titles[p], lay.plotLeft + 4f, lay.tops[p] + labelPaint.textSize + 2f, labelPaint)
    }

    // سه برچسب میانی در هر پنل؛ برچسب‌های لبه‌ای حذف شده‌اند تا
    // اعداد دو پنل مجاور روی خط جداکننده با هم تداخل نکنند.
    for (p in 0 until 5) {
        for (k in 1..3) {
            val v = mins[p] + (maxs[p] - mins[p]) * k / 4.0
            val y = yOf(p, v)
            drawLabel(fmtVal(v, decs[p]), lay.plotRight + 4f, y + labelPaint.textSize / 3f, labelPaint)
        }
    }

    // برچسب‌های محور زمان (پایین)
    val every = max(1, count / 5)
    for (i in fromIdx until toIdx) {
        if (i % every == 0) {
            val x = lay.xOf(i.toFloat(), start, count)
            drawLabel(fmtTime(data.shown[i].time, "HH:mm"), x - 14f, lay.bottoms[4] + labelPaint.textSize + 3f, labelPaint)
        }
    }

    // نشانگر آزاد: بدون مگنت، بدون پاپ‌آپ؛ فقط خط‌ها و برچسب‌های محور
    if (cIdx in 0 until n && cPanel >= 0) {
        drawLine(CURSOR_LINE, Offset(cX, 0f), Offset(cX, lay.bottoms[4]), strokeWidth = 1f)
        drawLine(CURSOR_LINE, Offset(lay.plotLeft, cY), Offset(lay.plotRight, cY), strokeWidth = 1f)

        val v = valueAt(cPanel, cY)
        drawTag(fmtVal(v, decs[cPanel]), lay.plotRight + 2f, cY, tagPaint)

        val t = fmtTime(data.shown[cIdx].time, "MM-dd HH:mm")
        val tw = tagPaint.measureText(t) + 10f
        val tx = (cX - tw / 2f).coerceIn(0f, canvasWidthOf(lay) - tw)
        drawTag(t, tx, lay.bottoms[4] + lay.timeAxis / 2f, tagPaint)
    }
}

private fun canvasWidthOf(lay: ChartLayout): Float = lay.canvasSize.width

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

    // فقط از حافظهٔ ذخیره‌شده می‌خواند؛ هیچ درخواست شبکه‌ای انجام نمی‌شود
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
                    TimeframeChart(tf, chartCache["$symbol|${tf.lowercase(Locale.ROOT)}"].orEmpty(), settings)
                }
            }
        }
    }
}

@Composable
private fun TimeframeChart(timeframe: String, raw: List<Candle>, s: ChartSettings) {
    val data = remember(raw, s) { computeChartData(raw, s) }
    val n = data.shown.size
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(timeframe, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        if (n == 0) {
            Text("برای دریافت اطلاعات، دکمهٔ آپدیت را بزن")
        } else {
            ChartCanvas(data, s, n)
        }
    }
}

@Composable
private fun ChartCanvas(data: ChartData, s: ChartSettings, n: Int) {
    val density = LocalDensity.current
    val priceDec = remember(data) { priceDecimals(data.shown) }

    var count by remember(n) { mutableStateOf(min(DEFAULT_BARS, n)) }
    var start by remember(n) { mutableStateOf((n - min(DEFAULT_BARS, n)).toFloat()) }
    var canvasSize by remember { mutableStateOf(Size.Zero) }

    var cIdx by remember { mutableStateOf(-1) }
    var cPanel by remember { mutableStateOf(-1) }
    var cX by remember { mutableStateOf(0f) }
    var cY by remember { mutableStateOf(0f) }

    val heightsDp = listOf(s.priceHeight, s.rsiHeight, s.stochHeight, s.momHeight, s.macdHeight)
        .map { it.coerceAtLeast(60) }
    val totalDp = heightsDp.sum() + TIME_AXIS_DP
    val heightsPx = FloatArray(5) { heightsDp[it] * density.density }
    val lay = if (canvasSize.width > 0f) {
        ChartLayout(canvasSize, density.density, heightsPx, RIGHT_AXIS_DP * density.density, TIME_AXIS_DP * density.density)
    } else {
        null
    }
    val latestLay by rememberUpdatedState(lay)

    val labelPaint = remember(density) {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.DKGRAY
            textSize = with(density) { 10.sp.toPx() }
        }
    }
    val tagPaint = remember(density) {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.WHITE
            isFakeBoldText = true
            textSize = with(density) { 10.sp.toPx() }
        }
    }

    fun pickCursor(p: Offset) {
        val l = latestLay ?: return
        val step = l.step(count)
        cX = p.x
        cY = p.y
        cPanel = l.panelAt(p.y)
        cIdx = (start + (p.x - l.plotLeft) / step - 0.5f).roundToInt().coerceIn(0, n - 1)
    }

    Canvas(
        Modifier.fillMaxWidth().height(totalDp.dp)
            .onSizeChanged { canvasSize = Size(it.width.toFloat(), it.height.toFloat()) }
            .pointerInput(n) {
                // یک انگشت افقی: جابه‌جایی نمودار؛ حرکت عمودی به LazyColumn واگذار می‌شود.
                // دو انگشت: زوم حفظ می‌شود.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var lastX = down.position.x
                    var totalX = 0f
                    var totalY = 0f
                    var horizontalDrag = false
                    var multiTouch = false
                    var previousCentroidX = 0f
                    var previousSpan = 0f

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break

                        if (pressed.size >= 2) {
                            val x1 = pressed[0].position.x
                            val y1 = pressed[0].position.y
                            val x2 = pressed[1].position.x
                            val y2 = pressed[1].position.y
                            val centroidX = (x1 + x2) / 2f
                            val span = kotlin.math.sqrt((x2 - x1) * (x2 - x1) + (y2 - y1) * (y2 - y1))
                            if (multiTouch && previousSpan > 0f && span > 0f) {
                                val l = latestLay
                                if (l != null) {
                                    val zoom = span / previousSpan
                                    val newCount = (count / zoom).roundToInt().coerceIn(min(MIN_BARS, n), n)
                                    val center = start + count / 2f
                                    count = newCount
                                    start = clampStart(center - newCount / 2f, newCount, n)
                                    val panX = centroidX - previousCentroidX
                                    if (panX != 0f) start = clampStart(start - panX / l.step(count), count, n)
                                }
                            }
                            multiTouch = true
                            previousCentroidX = centroidX
                            previousSpan = span
                            event.changes.forEach { it.consume() }
                        } else if (!multiTouch) {
                            val change = pressed.first()
                            val dx = change.position.x - lastX
                            totalX += dx
                            totalY += change.position.y - (down.position.y + totalY)
                            if (!horizontalDrag && (kotlin.math.abs(totalX) > viewConfiguration.touchSlop || kotlin.math.abs(totalY) > viewConfiguration.touchSlop)) {
                                horizontalDrag = kotlin.math.abs(totalX) > kotlin.math.abs(totalY)
                            }
                            if (horizontalDrag) {
                                val l = latestLay
                                if (l != null && dx != 0f) start = clampStart(start - dx / l.step(count), count, n)
                                change.consume()
                            } else if (kotlin.math.abs(totalY) > viewConfiguration.touchSlop) {
                                // حرکت عمودی را مصرف نمی‌کنیم تا صفحهٔ نمودارها اسکرول شود.
                                break
                            }
                            lastX = change.position.x
                        }
                    }
                }
            }
            .pointerInput(n) {
                // نگه داشتن و کشیدن: نشانگر
                detectDragGesturesAfterLongPress(
                    onDragStart = { p -> pickCursor(p) },
                    onDrag = { change, _ ->
                        change.consume()
                        pickCursor(change.position)
                    },
                    onDragEnd = {
                        cIdx = -1
                        cPanel = -1
                    },
                    onDragCancel = {
                        cIdx = -1
                        cPanel = -1
                    }
                )
            }
    ) {
        val l = lay ?: return@Canvas
        drawChartBlock(data, s, l, start, count, cIdx, cPanel, cX, cY, priceDec, labelPaint, tagPaint)
    }
}
