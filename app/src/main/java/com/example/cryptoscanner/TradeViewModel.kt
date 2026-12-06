package com.example.cryptoscanner

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class TradeViewModel(
    private val chartDao: ChartRowDao, 
    private val notifDao: NotificationDao,
    private val context: Context
) : ViewModel() {
    
    val groupedSymbols = chartDao.getAll().map { it.groupBy { row -> row.symbol } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())
    val notifications = notifDao.getAllNotifications().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun checkAndInsertDefaults(updateFirstCheck: Boolean) {
        viewModelScope.launch {
            val sdfDate = SimpleDateFormat("yyyy.MM.dd", Locale.getDefault())
            val sdfTime = SimpleDateFormat("HH:mm", Locale.getDefault())
            val today = sdfDate.format(Date())
            val now = sdfTime.format(Date())

            if (chartDao.getCount() == 0) {
                val defaults = listOf("EURUSD", "GBPUSD", "XAUUSD", "US30", "UT100", "BTCUSDT")
                defaults.forEach { addSymbol(it) }
            } else if (updateFirstCheck) {
                // آپدیت کردن First Check برای همه نمادها
                chartDao.getAll().first().forEach { row ->
                    chartDao.update(row.copy(firstCheckDate = today, firstCheckTime = now))
                }
            }
        }
    }

    fun addSymbol(symbolName: String) {
        viewModelScope.launch {
            val sdfDate = SimpleDateFormat("yyyy.MM.dd", Locale.getDefault())
            val sdfTime = SimpleDateFormat("HH:mm", Locale.getDefault())
            val timeframes = listOf("5m", "15m", "1H", "4H", "1D")
            timeframes.forEach { tf ->
                chartDao.insert(ChartRowEntity(symbol = symbolName.uppercase(), timeframe = tf, firstCheckDate = sdfDate.format(Date()), firstCheckTime = sdfTime.format(Date())))
            }
        }
    }

    fun updateRow(row: ChartRowEntity) {
        viewModelScope.launch { chartDao.update(row) }
    }

    fun deleteSymbol(symbol: String) {
        viewModelScope.launch { chartDao.deleteBySymbol(symbol) }
    }

    // این تابع آلارم را تریگر می‌کند (فعلاً برای تست)
    fun triggerAlarm(row: ChartRowEntity, alarmName: String) {
        viewModelScope.launch {
            // ۱. علامت‌گذاری در دیتابیس
            chartDao.update(row.copy(hasTriggeredAlarm = true))
            // ۲. ذخیره در تاریخچه
            notifDao.insertNotification(NotificationEntity(symbol = row.symbol, timeframe = row.timeframe, alarmName = alarmName))
            // ۳. ارسال نوتیفیکیشن سیستم
            NotificationHelper.showNotification(context, row.symbol, row.timeframe, alarmName)
        }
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
