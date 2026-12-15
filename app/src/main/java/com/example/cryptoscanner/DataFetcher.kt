package com.example.cryptoscanner

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

object DataFetcher {
    private val client = OkHttpClient()

    suspend fun fetchCandles(symbol: String, timeframe: String, limit: Int = 1000): List<Candle> =
        withContext(Dispatchers.IO) {
            if (symbol.contains("USDT")) {
                fetchKuCoin(symbol, timeframe, limit)
            } else {
                fetchYahoo(symbol, timeframe, limit)
            }
        }

    private fun fetchKuCoin(symbol: String, timeframe: String, limit: Int): List<Candle> {
        val kcTimeframe = when (timeframe) {
            "1m" -> "1min"
            "5m" -> "5min"
            "15m" -> "15min"
            "1h" -> "1hour"
            "4h" -> "4hour"
            "1d" -> "1day"
            else -> "15min"
        }
        val kcSymbol = if (symbol.contains("-")) symbol else symbol.replace("USDT", "-USDT")
        val url = "https://api.kucoin.com/api/v1/market/candles?type=$kcTimeframe&symbol=$kcSymbol"

        return try {
            val response = client.newCall(Request.Builder().url(url).build()).execute()
            if (!response.isSuccessful) return emptyList()
            val body = response.body?.string() ?: return emptyList()
            val json = JSONObject(body)
            if (json.optString("code") != "200000") return emptyList()
            val data = json.getJSONArray("data")
            val candles = mutableListOf<Candle>()

            for (i in 0 until data.length()) {
                val item = data.getJSONArray(i)
                candles.add(
                    Candle(
                        time = item.getString(0).toLong() * 1000,
                        open = item.getString(1).toDouble(),
                        high = item.getString(3).toDouble(),
                        low = item.getString(4).toDouble(),
                        close = item.getString(2).toDouble(),
                        volume = item.getString(5).toDouble()
                    )
                )
            }
            candles
                .filter { c ->
                    c.time > 0L &&
                        c.open.isFinite() && c.high.isFinite() &&
                        c.low.isFinite() && c.close.isFinite() &&
                        c.open > 0.0 && c.high > 0.0 &&
                        c.low > 0.0 && c.close > 0.0 &&
                        c.high >= c.low
                }
                .distinctBy { it.time }
                .sortedBy { it.time }
                .takeLast(limit.coerceIn(1, 1000))
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun fetchYahoo(symbol: String, timeframe: String, limit: Int): List<Candle> {
        val ySymbol = if (symbol.length == 6) "${symbol}=X" else symbol
        val interval = when (timeframe) {
            "1m" -> "1m"
            "5m" -> "5m"
            "15m" -> "15m"
            "1h", "4h" -> "60m"
            "1d" -> "1d"
            else -> "15m"
        }
        val url = "https://query1.finance.yahoo.com/v8/finance/chart/$ySymbol?interval=$interval&range=1mo"

        return try {
            val response = client.newCall(
                Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()
            ).execute()
            if (!response.isSuccessful) return emptyList()
            val body = response.body?.string() ?: return emptyList()
            val result = JSONObject(body).getJSONObject("chart")
                .getJSONArray("result").getJSONObject(0)
            val timestamps = result.getJSONArray("timestamp")
            val quote = result.getJSONObject("indicators")
                .getJSONArray("quote")
                .getJSONObject(0)

            val opens = quote.getJSONArray("open")
            val highs = quote.getJSONArray("high")
            val lows = quote.getJSONArray("low")
            val closes = quote.getJSONArray("close")
            val volumes = quote.getJSONArray("volume")
            val candles = mutableListOf<Candle>()

            for (i in 0 until timestamps.length()) {
                if (opens.isNull(i) || highs.isNull(i) || lows.isNull(i) || closes.isNull(i)) continue
                val candle = Candle(
                    time = timestamps.getLong(i) * 1000,
                    open = opens.getDouble(i),
                    high = highs.getDouble(i),
                    low = lows.getDouble(i),
                    close = closes.getDouble(i),
                    volume = if (volumes.isNull(i)) 0.0 else volumes.getDouble(i)
                )
                if (
                    candle.time > 0L &&
                    candle.open.isFinite() && candle.high.isFinite() &&
                    candle.low.isFinite() && candle.close.isFinite() &&
                    candle.open > 0.0 && candle.high > 0.0 &&
                    candle.low > 0.0 && candle.close > 0.0 &&
                    candle.high >= candle.low
                ) candles.add(candle)
            }
            candles
                .distinctBy { it.time }
                .sortedBy { it.time }
                .takeLast(limit.coerceIn(1, 1000))
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }
}
