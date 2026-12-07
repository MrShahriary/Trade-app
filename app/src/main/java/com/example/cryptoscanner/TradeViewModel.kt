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

private val timeframesDescending = listOf("1D", "4H", "1H", "15m", "5m")

class TradeViewModel(
    private val chartDao: ChartRowDao,
    private val notifDao: NotificationDao,
    private val context: Context
) : ViewModel() {
    val groupedSymbols = chartDao.getAll()
        .map { rows -> rows.groupBy { it.symbol }.mapValues { (_, symbolRows) -> symbolRows.sortedBy { timeframesDescending.indexOf(it.timeframe).let { index -> if (index < 0) Int.MAX_VALUE else index } } } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())
    val notifications = notifDao.getAllNotifications().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun checkAndInsertDefaults(updateFirstCheck: Boolean) {
        viewModelScope.launch {
            val now = dateTimeNow()
            val rows = chartDao.getAll().first()
            if (rows.isEmpty()) {
                listOf("EURUSD", "GBPUSD", "XAUUSD", "US30", "UT100", "BTCUSDT").forEach { addSymbol(it) }
            } else {
                rows.forEach { row ->
                    chartDao.update(row.copy(isDefault = true).let {
                        if (updateFirstCheck) it.copy(firstCheckDate = now.first, firstCheckTime = now.second) else it
                    })
                }
            }
        }
    }

    fun addSymbol(symbolName: String) {
        viewModelScope.launch {
            val symbol = symbolName.trim().uppercase(Locale.ROOT)
            if (symbol.isEmpty()) return@launch
            val existing = chartDao.getAll().first().filter { it.symbol == symbol }.map { it.timeframe }.toSet()
            timeframesDescending.filterNot(existing::contains).forEach { timeframe ->
                val (date, time) = dateTimeNow()
                chartDao.insert(ChartRowEntity(symbol = symbol, timeframe = timeframe, isDefault = true, firstCheckDate = date, firstCheckTime = time))
            }
        }
    }

    /** Record when market data for a timeframe was fetched and its chart was prepared. */
    fun recordChartPrepared(row: ChartRowEntity) {
        viewModelScope.launch {
            val (date, time) = dateTimeNow()
            chartDao.update(row.copy(isDefault = true, firstCheckDate = date, firstCheckTime = time))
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

    private fun dateTimeNow(): Pair<String, String> {
        val now = Date()
        return SimpleDateFormat("yyyy.MM.dd", Locale.getDefault()).format(now) to
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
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
