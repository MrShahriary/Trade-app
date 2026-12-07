package com.example.cryptoscanner

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/** Community-maintained Forex Factory calendar mirror (not an official Forex Factory API). */
object EconomicNewsFetcher {
    private const val FEED_URL = "https://raw.githubusercontent.com/joor0x/forex-factory-agent-feed/main/news/calendar.json"
    private val client = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build()
    private val iranTimeZone = TimeZone.getTimeZone("Asia/Tehran")

    data class HighImpactEvent(val currency: String, val title: String, val timestamp: Long) {
        val id: String get() = "$currency|$title|$timestamp"
    }

    suspend fun upcomingHighImpactEvents(): List<HighImpactEvent> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(FEED_URL).header("User-Agent", "TradeAssistant/1.0").build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                val items = JSONArray(response.body?.string().orEmpty())
                val now = System.currentTimeMillis()
                val weekLimit = now + TimeUnit.DAYS.toMillis(7)
                buildList {
                    for (i in 0 until items.length()) {
                        val item = items.optJSONObject(i) ?: continue
                        val red = item.optString("impact").equals("red", true) || item.optString("impact_level").equals("high", true)
                        if (!red) continue
                        val currency = item.optString("currency").uppercase(Locale.ROOT)
                        val title = item.optString("event").trim()
                        val timestamp = parseUtc(item.optString("datetime_utc")) ?: continue
                        if (currency.length == 3 && title.isNotBlank() && timestamp in now..weekLimit) {
                            add(HighImpactEvent(currency, title, timestamp))
                        }
                    }
                }.distinctBy { it.id }.sortedBy { it.timestamp }
            }
        }.getOrDefault(emptyList())
    }

    /** The NEWS cell intentionally shows only currency and Iran-local event time, never event titles. */
    fun compactTimesForSymbol(symbol: String, events: List<HighImpactEvent>): String {
        val currencies = currenciesForSymbol(symbol)
        val formatter = SimpleDateFormat("HH:mm", Locale.ROOT).apply { timeZone = iranTimeZone }
        return events.asSequence()
            .filter { it.currency in currencies }
            .sortedBy { it.timestamp }
            .map { "${it.currency} ${formatter.format(Date(it.timestamp))}" }
            .distinct()
            .joinToString("\n")
    }

    fun currenciesForSymbol(symbol: String): Set<String> {
        val value = symbol.uppercase(Locale.ROOT)
        val fiat = setOf("USD", "EUR", "GBP", "JPY", "CAD", "AUD", "NZD", "CHF")
        if (value.length >= 6) {
            val base = value.substring(0, 3)
            val quote = value.substring(3, 6)
            if (base in fiat && quote in fiat) return setOf(base, quote)
        }
        // Metals, indices and crypto pairs in this app are treated as USD-sensitive.
        return setOf("USD")
    }

    fun iranTime(timestamp: Long): String = SimpleDateFormat("HH:mm", Locale.ROOT).apply { timeZone = iranTimeZone }.format(Date(timestamp))

    private fun parseUtc(value: String): Long? = runCatching {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssX", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.parse(value)?.time
    }.getOrNull()
}
