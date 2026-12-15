package com.example.cryptoscanner

import kotlin.math.abs
import kotlin.math.max

enum class PriceSource(val label: String) {
    CLOSE("close"), OPEN("open"), HIGH("high"), LOW("low"), HL2("hl2"), HLC3("hlc3"), OHLC4("ohlc4");

    fun of(c: Candle): Double = when (this) {
        CLOSE -> c.close
        OPEN -> c.open
        HIGH -> c.high
        LOW -> c.low
        HL2 -> (c.high + c.low) / 2.0
        HLC3 -> (c.high + c.low + c.close) / 3.0
        OHLC4 -> (c.open + c.high + c.low + c.close) / 4.0
    }
}

enum class MaType(val label: String) { EMA("EMA"), SMA("SMA") }

object Indicators {

    fun series(candles: List<Candle>, source: PriceSource): List<Double> = candles.map { source.of(it) }

    // Wilder smoothing (RMA)، همان روشی که RSI و ATR در تریدینگ‌ویو استفاده می‌کنند
    private fun rma(values: List<Double>, length: Int): List<Double?> {
        val out = MutableList<Double?>(values.size) { null }
        if (length < 1 || values.size < length) return out
        var prev = values.take(length).average()
        out[length - 1] = prev
        for (i in length until values.size) {
            prev = (prev * (length - 1) + values[i]) / length
            out[i] = prev
        }
        return out
    }

    fun atr(candles: List<Candle>, length: Int): List<Double?> {
        val tr = List(candles.size) { i ->
            val c = candles[i]
            if (i == 0) {
                c.high - c.low
            } else {
                val pc = candles[i - 1].close
                max(c.high - c.low, max(abs(c.high - pc), abs(c.low - pc)))
            }
        }
        return rma(tr, length)
    }

    fun rsi(candles: List<Candle>, length: Int, source: PriceSource): List<Double?> {
        val n = candles.size
        val out = MutableList<Double?>(n) { null }
        if (length < 1 || n <= length) return out
        val src = series(candles, source)
        val gains = List(n - 1) { i -> max(src[i + 1] - src[i], 0.0) }
        val losses = List(n - 1) { i -> max(src[i] - src[i + 1], 0.0) }
        val avgGain = rma(gains, length)
        val avgLoss = rma(losses, length)
        for (j in 0 until n - 1) {
            val g = avgGain[j] ?: continue
            val l = avgLoss[j] ?: continue
            out[j + 1] = if (l == 0.0) 100.0 else 100.0 - 100.0 / (1.0 + g / l)
        }
        return out
    }

    data class StochResult(val k: List<Double?>, val d: List<Double?>)

    fun stochastic(candles: List<Candle>, kLength: Int, kSmooth: Int, dSmooth: Int): StochResult {
        val n = candles.size
        val empty = MutableList<Double?>(n) { null }
        if (kLength < 1) return StochResult(empty, empty)
        val raw = MutableList<Double?>(n) { null }
        for (i in (kLength - 1) until n) {
            val window = candles.subList(i - kLength + 1, i + 1)
            val hh = window.maxOf { it.high }
            val ll = window.minOf { it.low }
            raw[i] = if (hh == ll) 50.0 else 100.0 * (candles[i].close - ll) / (hh - ll)
        }
        val k = sma(raw, kSmooth)
        val d = sma(k, dSmooth)
        return StochResult(k, d)
    }

    fun momentum(candles: List<Candle>, length: Int, source: PriceSource): List<Double?> {
        val n = candles.size
        val out = MutableList<Double?>(n) { null }
        if (length < 1 || n <= length) return out
        val src = series(candles, source)
        for (i in length until n) out[i] = src[i] - src[i - length]
        return out
    }

    data class MacdResult(val macd: List<Double?>, val signal: List<Double?>, val hist: List<Double?>)

    /**
     * MACD-specific gap handling:
     * - Keep the normal warm-up period (fast/slow/signal lengths are unchanged).
     * - If a source value is missing or non-finite after data has started,
     *   carry the last valid value forward instead of resetting the EMA/SMA.
     * This prevents an isolated bad candle from creating a visible hole in all
     * three MACD plots.
     */
    private fun forwardFillFinite(values: List<Double?>): List<Double?> {
        var last: Double? = null
        return values.map { value ->
            if (value != null && value.isFinite()) last = value
            last
        }
    }

    fun macd(
        candles: List<Candle>,
        fast: Int,
        slow: Int,
        signalLength: Int,
        source: PriceSource,
        oscMa: MaType,
        signalMa: MaType
    ): MacdResult {
        val n = candles.size
        if (n == 0 || fast < 1 || slow < 1 || signalLength < 1) {
            val empty = List<Double?>(n) { null }
            return MacdResult(empty, empty, empty)
        }

        // Price source is non-null in the model, but may contain a non-finite
        // value if a provider returns a malformed candle.
        val src = forwardFillFinite(series(candles, source).map { it })
        val maFast = movingAverage(src, fast, oscMa)
        val maSlow = movingAverage(src, slow, oscMa)

        val rawMacd = List<Double?>(n) { i ->
            val a = maFast[i]
            val b = maSlow[i]
            if (a != null && b != null && a.isFinite() && b.isFinite()) a - b else null
        }
        val macdLine = forwardFillFinite(rawMacd)
        val signalInput = forwardFillFinite(macdLine)
        val rawSignal = movingAverage(signalInput, signalLength, signalMa)
        val signal = forwardFillFinite(rawSignal)

        val hist = List<Double?>(n) { i ->
            val m = macdLine[i]
            val s = signal[i]
            if (m != null && s != null && m.isFinite() && s.isFinite()) m - s else null
        }
        return MacdResult(macdLine, signal, hist)
    }

    fun movingAverage(values: List<Double?>, length: Int, type: MaType): List<Double?> = when (type) {
        MaType.SMA -> sma(values, length)
        MaType.EMA -> ema(values, length)
    }

    private fun sma(values: List<Double?>, length: Int): List<Double?> {
        val n = values.size
        val out = MutableList<Double?>(n) { null }
        if (length < 1) return out
        for (i in (length - 1) until n) {
            var sum = 0.0
            var ok = true
            for (j in (i - length + 1)..i) {
                val v = values[j]
                if (v == null) {
                    ok = false
                    break
                }
                sum += v
            }
            if (ok) out[i] = sum / length
        }
        return out
    }

    // EMA با سیدِ SMA روی اولین بازهٔ 'length' مقدار غیرخالی
    private fun ema(values: List<Double?>, length: Int): List<Double?> {
        val n = values.size
        val out = MutableList<Double?>(n) { null }
        if (length < 1) return out
        val alpha = 2.0 / (length + 1)
        var prev: Double? = null
        var seedSum = 0.0
        var seedCount = 0
        for (i in 0 until n) {
            val v = values[i]
            if (v == null) {
                prev = null
                seedSum = 0.0
                seedCount = 0
                continue
            }
            val p = prev
            if (p == null) {
                seedSum += v
                seedCount++
                if (seedCount == length) {
                    prev = seedSum / length
                    out[i] = prev
                }
            } else {
                prev = alpha * v + (1 - alpha) * p
                out[i] = prev
            }
        }
        return out
    }
}
