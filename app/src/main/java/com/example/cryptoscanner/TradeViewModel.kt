package com.example.cryptoscanner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TradeViewModel(private val dao: ChartRowDao) : ViewModel() {
    
    // گروه‌بندی ردیف‌ها بر اساس نام نماد
    val groupedSymbols = dao.getAll().map { list ->
        list.groupBy { it.symbol }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyMap()
    )

    fun checkAndInsertDefaults() {
        viewModelScope.launch {
            if (dao.getCount() == 0) {
                val defaults = listOf("EURUSD", "GBPUSD", "XAUUSD", "US30", "UT100")
                defaults.forEach { addSymbol(it) }
            }
        }
    }

    fun addSymbol(symbolName: String) {
        viewModelScope.launch {
            val timeframes = listOf("5m", "15m", "1H", "4H", "1D")
            timeframes.forEach { tf ->
                dao.insert(ChartRowEntity(symbol = symbolName.uppercase(), timeframe = tf))
            }
        }
    }

    fun updateRow(row: ChartRowEntity) {
        viewModelScope.launch { dao.update(row) }
    }

    fun deleteSymbol(symbol: String) {
        viewModelScope.launch { dao.deleteBySymbol(symbol) }
    }
}

class TradeViewModelFactory(private val dao: ChartRowDao) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TradeViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return TradeViewModel(dao) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
