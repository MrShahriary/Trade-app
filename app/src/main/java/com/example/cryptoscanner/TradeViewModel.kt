package com.example.cryptoscanner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TradeViewModel(private val dao: SymbolDao) : ViewModel() {
    
    val symbols = dao.getAll().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun checkAndInsertDefaults() {
        viewModelScope.launch {
            if (dao.getCount() == 0) {
                val defaults = listOf("EURUSD", "GBPUSD", "XAUUSD", "US30", "UT100")
                defaults.forEach { name ->
                    dao.insert(SymbolEntity(symbol = name))
                }
            }
        }
    }

    fun addSymbol(symbolName: String) {
        viewModelScope.launch { dao.insert(SymbolEntity(symbol = symbolName.uppercase())) }
    }

    fun updateSymbol(symbol: SymbolEntity) {
        viewModelScope.launch { dao.update(symbol) }
    }

    fun deleteSymbol(symbol: SymbolEntity) {
        viewModelScope.launch { dao.delete(symbol) }
    }
}

class TradeViewModelFactory(private val dao: SymbolDao) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TradeViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return TradeViewModel(dao) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
