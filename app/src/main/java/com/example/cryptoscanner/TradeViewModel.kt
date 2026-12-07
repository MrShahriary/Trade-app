package com.example.cryptoscanner

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

val tableTimeframes = listOf("1D", "4H", "1H", "15m", "5m")

class TradeViewModel(
    private val chartDao: ChartRowDao,
    private val notifDao: NotificationDao,
    private val context: Context
) : ViewModel() {
    val groupedSymbols = chartDao.getAll().map { rows ->
        rows.groupBy { it.symbol }.mapValues { (_, values) ->
            values.sortedBy { row -> tableTimeframes.indexOf(row.timeframe).let { if (it < 0) Int.MAX_VALUE else it } }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())
    val notifications = notifDao.getAllNotifications().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val fetchedCharts = MutableStateFlow<Map<String, List<Candle>>>(emptyMap())
    val chartCache: StateFlow<Map<String, List<Candle>>> = fetchedCharts.asStateFlow()
    private val requestedChartKeys = ConcurrentHashMap.newKeySet<String>()
    @Volatile private var lastNewsSignature = ""
    @Volatile private var lastNewsRefresh = 0L

    fun checkAndInsertDefaults(updateFirstCheck: Boolean) {
        viewModelScope.launch {
            val rows = chartDao.getAll().first()
            if (rows.isEmpty()) listOf("EURUSD", "GBPUSD", "XAUUSD", "US30", "UT100", "BTCUSDT").forEach { addSymbol(it) }
            else {
                val (date, time) = dateTimeNow()
                rows.forEach { row -> chartDao.update(row.copy(isDefault = true).let { if (updateFirstCheck) it.copy(firstCheckDate = date, firstCheckTime = time) else it }) }
            }
        }
    }

    fun addSymbol(symbolName: String) {
        viewModelScope.launch {
            val symbol = symbolName.trim().uppercase(Locale.ROOT)
            if (symbol.isEmpty()) return@launch
            val existing = chartDao.getAll().first().filter { it.symbol == symbol }.map { it.timeframe }.toSet()
            tableTimeframes.filterNot(existing::contains).forEach { timeframe ->
                val (date, time) = dateTimeNow()
                chartDao.insert(ChartRowEntity(symbol = symbol, timeframe = timeframe, isDefault = true, firstCheckDate = date, firstCheckTime = time))
            }
        }
    }

    fun preloadDefaultCharts(rowsBySymbol: Map<String, List<ChartRowEntity>>) {
        rowsBySymbol.values.flatten().filter { it.isDefault }.forEach { row ->
            val key = chartKey(row.symbol, row.timeframe)
            if (!requestedChartKeys.add(key)) return@forEach
            viewModelScope.launch {
                val candles = DataFetcher.fetchCandles(row.symbol, row.timeframe.lowercase(Locale.ROOT))
                if (candles.isNotEmpty()) {
                    fetchedCharts.update { it + (key to candles) }
                    val (date, time) = dateTimeNow()
                    chartDao.update(row.copy(firstCheckDate = date, firstCheckTime = time))
                } else requestedChartKeys.remove(key)
            }
        }
    }

    fun refreshNewsForSymbols(rowsBySymbol: Map<String, List<ChartRowEntity>>, force: Boolean = false) {
        val signature = rowsBySymbol.keys.sorted().joinToString("|")
        if (signature.isBlank()) return
        val now = System.currentTimeMillis()
        if (!force && signature == lastNewsSignature && now - lastNewsRefresh < 60 * 60 * 1000L) return
        lastNewsSignature = signature
        lastNewsRefresh = now
        viewModelScope.launch {
            val events = EconomicNewsFetcher.upcomingHighImpactEvents()
            if (events.isEmpty()) return@launch
            rowsBySymbol.forEach { (symbol, rows) ->
                val display = EconomicNewsFetcher.compactTimesForSymbol(symbol, events)
                rows.forEach { row -> if (row.news != display) chartDao.update(row.copy(news = display)) }
            }
            val currencies = rowsBySymbol.keys.flatMap { EconomicNewsFetcher.currenciesForSymbol(it) }.toSet()
            NewsAlarmScheduler.schedule(context, events, currencies)
        }
    }

    fun saveNewsSettings(notificationEnabled: Boolean, alarmEnabled: Boolean, minutesBefore: Int, soundUri: String) {
        context.getSharedPreferences("news_alert_settings", Context.MODE_PRIVATE).edit()
            .putBoolean("notification_enabled", notificationEnabled)
            .putBoolean("alarm_enabled", alarmEnabled)
            .putString("minutes_before", minutesBefore.coerceIn(1, 180).toString())
            .putString("sound_uri", soundUri)
            .apply()
        viewModelScope.launch {
            lastNewsRefresh = 0L
            refreshNewsForSymbols(groupedSymbols.first(), force = true)
        }
    }

    fun chartFor(symbol: String, timeframe: String): List<Candle>? = fetchedCharts.value[chartKey(symbol, timeframe)]
    private fun chartKey(symbol: String, timeframe: String) = "${symbol.uppercase(Locale.ROOT)}|${timeframe.uppercase(Locale.ROOT)}"
    fun updateRow(row: ChartRowEntity) { viewModelScope.launch { chartDao.update(row) } }
    fun deleteSymbol(symbol: String) { viewModelScope.launch { chartDao.deleteBySymbol(symbol) } }

    fun triggerAlarm(row: ChartRowEntity, alarmName: String) {
        viewModelScope.launch {
            chartDao.update(row.copy(hasTriggeredAlarm = true))
            notifDao.insertNotification(NotificationEntity(symbol = row.symbol, timeframe = row.timeframe, alarmName = alarmName))
            NotificationHelper.showNotification(context, row.symbol, row.timeframe, alarmName)
        }
    }

    private fun dateTimeNow(): Pair<String, String> {
        val now = Date()
        return SimpleDateFormat("yyyy.MM.dd", Locale.getDefault()).format(now) to SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
    }
}

class TradeViewModelFactory(private val chartDao: ChartRowDao, private val notifDao: NotificationDao, private val context: Context) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TradeViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return TradeViewModel(chartDao, notifDao, context) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
