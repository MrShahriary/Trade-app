package com.example.cryptoscanner

import kotlin.math.max
import kotlin.math.min

object Renko {

    /** اندازهٔ آجر: اگر ATR فعال باشد، ATR آخرین کندل؛ در غیر این صورت مقدار ثابت. */
    fun brickSize(candles: List<Candle>, useAtr: Boolean, atrLength: Int, fixedValue: Double): Double {
        if (!useAtr) return fixedValue
        val last = Indicators.atr(candles, atrLength).lastOrNull { it != null }
        return last ?: fixedValue
    }

    /**
     * ساخت کندل‌های رنکو بر اساس قیمت بسته‌شدن.
     * اگر wicks فعال باشد، شدوها از بالاترین و پایین‌ترین قیمت کندل‌های اصلی بین دو آجر محاسبه می‌شوند.
     */
    fun build(candles: List<Candle>, brick: Double, wicks: Boolean): List<Candle> {
        if (candles.isEmpty() || brick <= 0.0) return emptyList()
        val out = mutableListOf<Candle>()
        var base = candles[0].close
        var runHigh = candles[0].high
        var runLow = candles[0].low

        for (c in candles) {
            runHigh = max(runHigh, c.high)
            runLow = min(runLow, c.low)

            while (c.close >= base + brick) {
                val open = base
                val close = base + brick
                val high = if (wicks) max(runHigh, close) else close
                val low = if (wicks) min(runLow, open) else open
                out += Candle(c.time, open, high, low, close, c.volume)
                base = close
                runHigh = c.high
                runLow = c.low
            }

            while (c.close <= base - brick) {
                val open = base
                val close = base - brick
                val high = if (wicks) max(runHigh, open) else open
                val low = if (wicks) min(runLow, close) else close
                out += Candle(c.time, open, high, low, close, c.volume)
                base = close
                runHigh = c.high
                runLow = c.low
            }
        }
        return out
    }
}
