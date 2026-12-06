package com.example.cryptoscanner

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class Candle(val time: Long, val open: Double, val high: Double, val low: Double, val close: Double, val volume: Double)

object DataFetcher {
    private val client = OkHttpClient()

    suspend fun fetchCandles(symbol: String, timeframe: String, limit: Int = 100): List<Candle> = withContext(Dispatchers.IO) {
        if (symbol.contains("USDT")) fetchKuCoin(symbol, timeframe, limit) else fetchYahoo(symbol, timeframe)
    }

    private fun fetchKuCoin(symbol: String, timeframe: String, limit: Int): List<Candle> {
        val kcTimeframe = when(timeframe) {
            "1m" -> "1min"; "5m" -> "5min"; "15m" -> "15min"
            "1h", "1H" -> "1hour"; "4h", "4H" -> "4hour"; "1d", "1D" -> "1day"
            else -> "15min"
        }
        val kcSymbol = if (symbol.contains("-")) symbol else symbol.replace("USDT", "-USDT")
        val url = "https://api.kucoin.com/api/v1/market/candles?type=$kcTimeframe&symbol=$kcSymbol"
        return try {
            val response = client.newCall(Request.Builder().url(url).build()).execute()
            val data = JSONObject(response.body?.string() ?: "").getJSONArray("data")
            val candles = mutableListOf<Candle>()
            for (i in 0 until data.length()) {
                val item = data.getJSONArray(i)
                candles.add(Candle(item.getString(0).toLong() * 1000, item.getString(1).toDouble(), item.getString(3).toDouble(), item.getString(4).toDouble(), item.getString(2).toDouble(), item.getString(5).toDouble()))
            }
            candles.reversed().takeLast(limit)
        } catch (e: Exception) { emptyList() }
    }

    private fun fetchYahoo(symbol: String, timeframe: String): List<Candle> {
        // تبدیل نام نمادهای متداول به فرمت Yahoo Finance
        val yahooMap = mapOf(
            "XAUUSD" to "GC=F", "US30" to "^DJI", "UT100" to "^NDX",
            "NAS100" to "^NDX", "GER30" to "^GDAXI", "UK100" to "^FTSE"
        )
        val ySymbol = yahooMap[symbol] ?: if (symbol.length == 6) "${symbol}=X" else symbol
        
        val interval = when(timeframe) {
            "1m" -> "1m"; "5m" -> "5m"; "15m" -> "15m"
            "1h", "4h", "1H", "4H" -> "60m"
            "1d", "1D" -> "1d"
            else -> "15m"
        }
        val url = "https://query1.finance.yahoo.com/v8/finance/chart/$ySymbol?interval=$interval&range=1mo"
        return try {
            val response = client.newCall(Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()).execute()
            val result = JSONObject(response.body?.string() ?: "").getJSONObject("chart").getJSONArray("result").getJSONObject(0)
            val timestamps = result.getJSONArray("timestamp")
            val quote = result.getJSONObject("indicators").getJSONArray("quote").getJSONObject(0)
            
            val candles = mutableListOf<Candle>()
            for (i in 0 until timestamps.length()) {
                if (quote.getJSONArray("close").isNull(i)) continue
                candles.add(Candle(timestamps.getLong(i) * 1000, quote.getJSONArray("open").getDouble(i), quote.getJSONArray("high").getDouble(i), quote.getJSONArray("low").getDouble(i), quote.getJSONArray("close").getDouble(i), 0.0))
            }
            candles.takeLast(100)
        } catch (e: Exception) { emptyList() }
    }
}
