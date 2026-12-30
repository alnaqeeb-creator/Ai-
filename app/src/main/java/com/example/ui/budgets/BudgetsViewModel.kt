package com.example.ui.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.currency.CurrencyEngine
import com.example.core.database.BudgetEntity
import com.example.core.database.CategoryEntity
import com.example.core.database.CurrencyEntity
import com.example.data.model.BudgetStatus
import com.example.data.repository.BudgetRepository
import com.example.data.repository.CurrencyRepository
import com.example.data.repository.TransactionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal

class BudgetsViewModel(
    private val budgetRepo: BudgetRepository,
    transactionRepo: TransactionRepository,
    currencyRepo: CurrencyRepository
) : ViewModel() {

    val currentMonth: String = CurrencyEngine.currentMonthYear()

    val budgets: StateFlow<List<BudgetStatus>> = budgetRepo
        .observeMonthBudgets(currentMonth)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expenseCategories: StateFlow<List<CategoryEntity>> = transactionRepo
        .observeCategoriesByType("EXPENSE")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currencies: StateFlow<List<CurrencyEntity>> = currencyRepo
        .observeAllCurrencies()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun saveBudget(categoryId: Long?, limitRaw: String, currencyCode: String) {
        val limit = CurrencyEngine.parseAmount(limitRaw)
        if (limit == null || limit <= BigDecimal.ZERO) {
            _message.value = "يرجى إدخال حد ميزانية صحيح أكبر من صفر"
            return
        }
        viewModelScope.launch {
            budgetRepo.setBudget(categoryId, limit, currencyCode, currentMonth)
                .onSuccess { _message.value = "تم حفظ الميزانية بنجاح" }
                .onFailure { _message.value = it.message ?: "تعذر حفظ الميزانية" }
        }
    }

    fun deleteBudget(budget: BudgetEntity) {
        viewModelScope.launch {
            budgetRepo.deleteBudget(budget)
                .onSuccess { _message.value = "تم حذف الميزانية" }
                .onFailure { _message.value = it.message ?: "تعذر حذف الميزانية" }
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
