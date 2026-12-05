package com.example.cryptoscanner

import kotlin.math.abs

object Indicators {
    
    // RSI
    fun calculateRsi(candles: List<Candle>, period: Int = 3): List<Double?> {
        val rsiList = MutableList<Double?>(candles.size) { null }
        if (candles.size <= period) return rsiList

        var avgGain = 0.0
        var avgLoss = 0.0

        for (i in 1..period) {
            val change = candles[i].close - candles[i - 1].close
            if (change > 0) avgGain += change else avgLoss += abs(change)
        }
        avgGain /= period
        avgLoss /= period

        rsiList[period] = 100.0 - (100.0 / (1.0 + (avgGain / if (avgLoss == 0.0) 1e-9 else avgLoss)))

        for (i in period + 1 until candles.size) {
            val change = candles[i].close - candles[i - 1].close
            val gain = if (change > 0) change else 0.0
            val loss = if (change < 0) abs(change) else 0.0

            avgGain = (avgGain * (period - 1) + gain) / period
            avgLoss = (avgLoss * (period - 1) + loss) / period

            rsiList[i] = 100.0 - (100.0 / (1.0 + (avgGain / if (avgLoss == 0.0) 1e-9 else avgLoss)))
        }
        return rsiList
    }

    // Stochastic (فقط خط K)
    fun calculateStochK(candles: List<Candle>, kPeriod: Int = 5, dPeriod: Int = 3, smooth: Int = 3): List<Double?> {
        val stochList = MutableList<Double?>(candles.size) { null }
        if (candles.size < kPeriod) return stochList

        val rawK = MutableList<Double?>(candles.size) { null }
        for (i in (kPeriod - 1) until candles.size) {
            val highMax = candles.subList(i - kPeriod + 1, i + 1).maxOf { it.high }
            val lowMin = candles.subList(i - kPeriod + 1, i + 1).minOf { it.low }
            val currentClose = candles[i].close
            rawK[i] = if (highMax - lowMin == 0.0) 50.0 else ((currentClose - lowMin) / (highMax - lowMin)) * 100.0
        }
        
        // Smoothing خط K (میانگین متحرک ساده)
        for (i in (kPeriod + smooth - 2) until candles.size) {
            var sum = 0.0
            var count = 0
            for (j in 0 until smooth) {
                val valK = rawK[i - j]
                if (valK != null) { sum += valK; count++ }
            }
            if (count > 0) stochList[i] = sum / count
        }
        return stochList
    }

    // Momentum
    fun calculateMomentum(candles: List<Candle>, period: Int = 3): List<Double?> {
        val momList = MutableList<Double?>(candles.size) { null }
        if (candles.size <= period) return momList
        for (i in period until candles.size) {
            momList[i] = candles[i].close - candles[i - period].close
        }
        return momList
    }

    // MACD
    fun calculateMacd(candles: List<Candle>, fast: Int = 12, slow: Int = 26, signal: Int = 9): Pair<List<Double?>, List<Double?>> {
        val macdLine = MutableList<Double?>(candles.size) { null }
        val signalLine = MutableList<Double?>(candles.size) { null }
        if (candles.size < slow) return Pair(macdLine, signalLine)

        val emaFast = ema(candles.map { it.close }, fast)
        val emaSlow = ema(candles.map { it.close }, slow)

        for (i in 0 until candles.size) {
            if (emaFast[i] != null && emaSlow[i] != null) {
                macdLine[i] = emaFast[i]!! - emaSlow[i]!!
            }
        }

        val macdValues = macdLine.filterNotNull()
        val signalValues = ema(macdValues, signal)
        
        var signalIdx = 0
        for (i in 0 until candles.size) {
            if (macdLine[i] != null) {
                if (signalIdx < signalValues.size) {
                    signalLine[i] = signalValues[signalIdx]
                }
                signalIdx++
            }
        }
        return Pair(macdLine, signalLine)
    }

    private fun ema(data: List<Double>, period: Int): List<Double?> {
        val result = MutableList<Double?>(data.size) { null }
        if (data.size < period) return result
        val multiplier = 2.0 / (period + 1)
        var prevEma = data.take(period).average()
        result[period - 1] = prevEma
        for (i in period until data.size) {
            prevEma = (data[i] - prevEma) * multiplier + prevEma
            result[i] = prevEma
        }
        return result
    }
}
