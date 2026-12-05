package com.example.cryptoscanner

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.IOException

data class Candle(
    val time: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double
)

object DataFetcher {
    private val client = OkHttpClient()

    // دریافت دیتا از KuCoin (برای کریپتو)
    suspend fun fetchKuCoinCandles(symbol: String, timeframe: String, limit: Int = 100): List<Candle> = withContext(Dispatchers.IO) {
        // تبدیل تایم‌فریم به فرمت KuCoin
        val kcTimeframe = when(timeframe) {
            "5m" -> "5min"
            "15m" -> "15min"
            "1h" -> "1hour"
            "4h" -> "4hour"
            "1d" -> "1day"
            else -> "15min"
        }
        
        // تبدیل نماد (مثلاً BTCUSDT به BTC-USDT)
        val kcSymbol = if (symbol.contains("-")) symbol else symbol.replace("USDT", "-USDT")

        val url = "https://api.kucoin.com/api/v1/market/candles?type=$kcTimeframe&symbol=$kcSymbol"
        val request = Request.Builder().url(url).build()

        try {
            val response = client.newCall(request).execute()
            val body = response.body?.string() ?: return@withContext emptyList()
            val json = org.json.JSONObject(body)
            val data = json.getJSONArray("data")
            val candles = mutableListOf<Candle>()

            for (i in 0 until data.length()) {
                val item = data.getJSONArray(i)
                // KuCoin: [time, open, close, high, low, volume, turnover]
                candles.add(
                    Candle(
                        time = item.getString(0).toLong() * 1000,
                        open = item.getString(1).toDouble(),
                        close = item.getString(2).toDouble(),
                        high = item.getString(3).toDouble(),
                        low = item.getString(4).toDouble(),
                        volume = item.getString(5).toDouble()
                    )
                )
            }
            // KuCoin دیتا را از جدید به قدیم می‌دهد، ما برعکسش می‌کنیم
            return@withContext candles.reversed().takeLast(limit)
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext emptyList()
        }
    }
}
