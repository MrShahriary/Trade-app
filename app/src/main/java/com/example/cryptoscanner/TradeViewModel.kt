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
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.ConcurrentHashMap

// تعداد کندل‌هایی که برای هر چارت دریافت و ذخیره می‌شود
private const val CHART_CANDLE_LIMIT = 1000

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

    private fun chartKey(symbol: String, timeframe: String) = "$symbol|${timeframe.lowercase(Locale.ROOT)}"

    /**
     * Downloads every chart of every symbol and timeframe, then saves them on the device.
     * If a download fails, the previously saved data for that chart is kept.
     */
    fun refreshAllCharts(symbols: Map<String, List<ChartRowEntity>>) {
        viewModelScope.launch {
            val semaphore = Semaphore(permits = 3)
            coroutineScope {
                symbols.flatMap { (symbol, rows) -> rows.map { row ->
                    async(Dispatchers.IO) {
                        semaphore.withPermit {
                            val key = chartKey(symbol, row.timeframe)
                            val data = DataFetcher.fetchCandles(symbol, row.timeframe.lowercase(Locale.ROOT), CHART_CANDLE_LIMIT)
                            if (data.isNotEmpty()) {
                                ChartStore.save(context, key, data)
                                _chartCache.update { it + (key to data) }
                            }
                        }
                    }
                } }.awaitAll()
            }
        }
    }

    
/**
 * Loads saved chart data and refreshes old/undersized caches.
 */
suspend fun loadChart(symbol: String, timeframe: String): List<Candle> {
    val key = chartKey(symbol, timeframe)

    val inMemory = _chartCache.value[key]
    val saved = inMemory ?: withContext(Dispatchers.IO) {
        ChartStore.load(context, key)
    }

    if (saved != null && saved.size >= CHART_CANDLE_LIMIT) {
        if (inMemory == null) {
            _chartCache.update { it + (key to saved) }
        }
        return saved
    }

    val downloaded = withContext(Dispatchers.IO) {
        DataFetcher.fetchCandles(
            symbol,
            timeframe.lowercase(Locale.ROOT),
            CHART_CANDLE_LIMIT
        )
    }

    if (downloaded.isNotEmpty() && downloaded.size > (saved?.size ?: 0)) {
        withContext(Dispatchers.IO) {
            ChartStore.save(context, key, downloaded)
        }
        _chartCache.update { it + (key to downloaded) }
        return downloaded
    }

    val bestAvailable = saved ?: downloaded

    if (bestAvailable.isNotEmpty()) {
        _chartCache.update { it + (key to bestAvailable) }
    }

    return bestAvailable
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
