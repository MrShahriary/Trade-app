package com.example.cryptoscanner

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.ConcurrentHashMap

// تعداد کندل‌هایی که برای هر چارت دریافت می‌شود (برای محاسبه اندیکاتورها و ATR کافی است)
private const val CHART_CANDLE_LIMIT = 300

class TradeViewModel(
    private val chartDao: ChartRowDao,
    private val notifDao: NotificationDao,
    private val context: Context
) : ViewModel() {
    val groupedSymbols = chartDao.getAll().map { it.groupBy { row -> row.symbol } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())
    val notifications = notifDao.getAllNotifications()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _chartCache = MutableStateFlow<Map<String, List<Candle>>>(emptyMap())
    val chartCache: StateFlow<Map<String, List<Candle>>> = _chartCache.asStateFlow()
    private val chartsInFlight = ConcurrentHashMap.newKeySet<String>()

    private fun chartKey(symbol: String, timeframe: String) = "$symbol|${timeframe.lowercase(Locale.ROOT)}"

    /** Warm every timeframe present in the Default Charts column when the dashboard opens/changes. */
    fun preloadDefaultCharts(symbols: Map<String, List<ChartRowEntity>>) {
        viewModelScope.launch {
            val semaphore = Semaphore(permits = 3)
            coroutineScope {
                symbols.flatMap { (symbol, rows) -> rows.map { row ->
                    async(Dispatchers.IO) { semaphore.withPermit { loadChart(symbol, row.timeframe) } }
                } }.awaitAll()
            }
        }
    }

    /**
     * Downloads every chart of every symbol and timeframe again (ignores the cache).
     * If a download fails, the previously cached data for that chart is kept.
     */
    fun refreshAllCharts(symbols: Map<String, List<ChartRowEntity>>) {
        viewModelScope.launch {
            val semaphore = Semaphore(permits = 3)
            coroutineScope {
                symbols.flatMap { (symbol, rows) -> rows.map { row ->
                    async(Dispatchers.IO) {
                        semaphore.withPermit {
                            val data = DataFetcher.fetchCandles(symbol, row.timeframe.lowercase(Locale.ROOT), CHART_CANDLE_LIMIT)
                            if (data.isNotEmpty()) {
                                _chartCache.update { it + (chartKey(symbol, row.timeframe) to data) }
                            }
                        }
                    }
                } }.awaitAll()
            }
        }
    }

    suspend fun loadChart(symbol: String, timeframe: String): List<Candle> {
        val key = chartKey(symbol, timeframe)
        _chartCache.value[key]?.let { return it }
        if (!chartsInFlight.add(key)) {
            repeat(40) {
                kotlinx.coroutines.delay(250)
                _chartCache.value[key]?.let { return it }
            }
            return emptyList()
        }
        return try {
            val data = DataFetcher.fetchCandles(symbol, timeframe.lowercase(Locale.ROOT), CHART_CANDLE_LIMIT)
            _chartCache.update { it + (key to data) }
            data
        } finally {
            chartsInFlight.remove(key)
        }
    }

    fun checkAndInsertDefaults(updateFirstCheck: Boolean) {
        viewModelScope.launch {
            val sdfDate = SimpleDateFormat("yyyy.MM.dd", Locale.getDefault())
            val sdfTime = SimpleDateFormat("HH:mm", Locale.getDefault())
            val today = sdfDate.format(Date())
            val now = sdfTime.format(Date())
            if (chartDao.getCount() == 0) {
                listOf("EURUSD", "GBPUSD", "XAUUSD", "US30", "UT100", "BTCUSDT").forEach { addSymbol(it) }
            } else if (updateFirstCheck) {
                chartDao.getAll().first().forEach { row -> chartDao.update(row.copy(firstCheckDate = today, firstCheckTime = now)) }
            }
        }
    }

    fun addSymbol(symbolName: String) {
        viewModelScope.launch {
            val sdfDate = SimpleDateFormat("yyyy.MM.dd", Locale.getDefault())
            val sdfTime = SimpleDateFormat("HH:mm", Locale.getDefault())
            listOf("5m", "15m", "1H", "4H", "1D").forEach { timeframe ->
                chartDao.insert(ChartRowEntity(symbol = symbolName.uppercase(Locale.ROOT), timeframe = timeframe, firstCheckDate = sdfDate.format(Date()), firstCheckTime = sdfTime.format(Date())))
            }
        }
    }

    fun updateRow(row: ChartRowEntity) { viewModelScope.launch { chartDao.update(row) } }
    fun deleteSymbol(symbol: String) { viewModelScope.launch { chartDao.deleteBySymbol(symbol) } }

    fun triggerAlarm(row: ChartRowEntity, alarmName: String) {
        viewModelScope.launch {
            chartDao.update(row.copy(hasTriggeredAlarm = true))
            notifDao.insertNotification(NotificationEntity(symbol = row.symbol, timeframe = row.timeframe, alarmName = alarmName))
            NotificationHelper.showNotification(context, row.symbol, row.timeframe, alarmName)
        }
    }
}

class TradeViewModelFactory(
    private val chartDao: ChartRowDao,
    private val notifDao: NotificationDao,
    private val context: Context
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TradeViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return TradeViewModel(chartDao, notifDao, context) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
