package com.example.ui.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.currency.CurrencyEngine
import com.example.core.database.CategoryEntity
import com.example.core.database.CurrencyEntity
import com.example.core.database.TransactionEntity
import com.example.data.repository.CurrencyRepository
import com.example.data.repository.TransactionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TransactionsViewModel(
    private val transactionRepo: TransactionRepository,
    currencyRepo: CurrencyRepository
) : ViewModel() {

    val transactions: StateFlow<List<TransactionEntity>> = transactionRepo
        .observeAllTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expenseCategories: StateFlow<List<CategoryEntity>> = transactionRepo
        .observeCategoriesByType("EXPENSE")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val incomeCategories: StateFlow<List<CategoryEntity>> = transactionRepo
        .observeCategoriesByType("INCOME")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currencies: StateFlow<List<CurrencyEntity>> = currencyRepo
        .observeAllCurrencies()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun saveTransaction(
        existing: TransactionEntity?,
        type: String,
        amountRaw: String,
        currencyCode: String,
        categoryId: Long,
        description: String,
        notes: String?,
        timestamp: Long
    ) {
        val amount = CurrencyEngine.parseAmount(amountRaw)
        if (amount == null || amount <= java.math.BigDecimal.ZERO) {
            _message.value = "يرجى إدخال مبلغ صحيح أكبر من صفر"
            return
        }
        viewModelScope.launch {
            val result = if (existing == null) {
                transactionRepo.addTransaction(
                    type = type,
                    amount = amount,
                    currencyCode = currencyCode,
                    categoryId = categoryId,
                    description = description.ifBlank { if (type == "INCOME") "إيراد شخصي" else "مصروف شخصي" },
                    notes = notes,
                    timestamp = timestamp
                ).map { "تم حفظ العملية بنجاح" }
            } else {
                val cur = currencies.value.firstOrNull { it.code == currencyCode }
                val rate = if (currencyCode == existing.currencyCode) {
                    existing.exchangeRateSnapshot
                } else {
                    cur?.rateToBase ?: existing.exchangeRateSnapshot
                }
                transactionRepo.updateTransaction(
                    existing.copy(
                        type = type,
                        amount = amount,
                        currencyCode = currencyCode,
                        exchangeRateSnapshot = rate,
                        categoryId = categoryId,
                        description = description.ifBlank { existing.description },
                        notes = notes?.trim()?.ifBlank { null },
                        timestamp = timestamp
                    )
                ).map { "تم تعديل العملية بنجاح" }
            }
            result
                .onSuccess { _message.value = it }
                .onFailure { _message.value = it.message ?: "تعذر حفظ العملية" }
        }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            transactionRepo.deleteTransaction(tx)
                .onSuccess { _message.value = "تم حذف العملية" }
                .onFailure { _message.value = it.message ?: "تعذر حذف العملية" }
        }
    }

    fun addCustomCategory(nameAr: String, type: String, colorHex: String) {
        viewModelScope.launch {
            transactionRepo.addCustomCategory(nameAr, type, "label", colorHex)
                .onSuccess { _message.value = "تمت إضافة التصنيف ($nameAr)" }
                .onFailure { _message.value = it.message ?: "تعذر إضافة التصنيف" }
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
