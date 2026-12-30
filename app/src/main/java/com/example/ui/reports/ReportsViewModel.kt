package com.example.ui.reports

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.currency.CurrencyEngine
import com.example.core.database.CategoryEntity
import com.example.core.database.CurrencyEntity
import com.example.core.database.DebtEntity
import com.example.core.database.DebtPaymentEntity
import com.example.core.database.PersonEntity
import com.example.core.database.TransactionEntity
import com.example.core.export.ReportExporter
import com.example.data.model.CategoryBreakdown
import com.example.data.repository.CurrencyRepository
import com.example.data.repository.DebtRepository
import com.example.data.repository.TransactionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal

enum class ReportPeriod(val labelAr: String) {
    DAILY("يومي"),
    WEEKLY("أسبوعي"),
    MONTHLY("شهري"),
    YEARLY("سنوي"),
    ALL("الكل")
}

class ReportsViewModel(
    transactionRepo: TransactionRepository,
    debtRepo: DebtRepository,
    currencyRepo: CurrencyRepository
) : ViewModel() {

    val transactions: StateFlow<List<TransactionEntity>> = transactionRepo
        .observeAllTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<CategoryEntity>> = transactionRepo
        .observeAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val debts: StateFlow<List<DebtEntity>> = debtRepo
        .observeAllDebts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val persons: StateFlow<List<PersonEntity>> = debtRepo
        .observeAllPersons()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val payments: StateFlow<List<DebtPaymentEntity>> = debtRepo
        .observeAllPayments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currencies: StateFlow<List<CurrencyEntity>> = currencyRepo
        .observeAllCurrencies()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedPeriod = MutableStateFlow(ReportPeriod.MONTHLY)
    val selectedPeriod: StateFlow<ReportPeriod> = _selectedPeriod.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun setPeriod(period: ReportPeriod) {
        _selectedPeriod.value = period
    }

    fun filterByPeriod(list: List<TransactionEntity>, period: ReportPeriod): List<TransactionEntity> {
        val bounds = when (period) {
            ReportPeriod.DAILY -> CurrencyEngine.dayBounds(0)
            ReportPeriod.WEEKLY -> CurrencyEngine.weekBounds()
            ReportPeriod.MONTHLY -> CurrencyEngine.monthBounds(CurrencyEngine.currentMonthYear())
            ReportPeriod.YEARLY -> CurrencyEngine.yearBounds(0)
            ReportPeriod.ALL -> return list
        }
        return list.filter { it.timestamp in bounds.first..bounds.second }
    }

    fun computeExpenseBreakdown(
        periodTxs: List<TransactionEntity>,
        catMap: Map<Long, CategoryEntity>
    ): List<CategoryBreakdown> {
        val expenses = periodTxs.filter { it.type == "EXPENSE" }
        val total = expenses.fold(BigDecimal.ZERO) { acc, t ->
            acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot))
        }
        if (total <= BigDecimal.ZERO) return emptyList()

        return expenses.groupBy { it.categoryId }
            .map { (catId, txs) ->
                val sum = txs.fold(BigDecimal.ZERO) { acc, t ->
                    acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot))
                }
                val pct = (sum.toFloat() / total.toFloat()) * 100f
                val cat = catMap[catId]
                CategoryBreakdown(
                    categoryId = catId,
                    nameAr = cat?.nameAr ?: "أخرى",
                    colorHex = cat?.colorHex ?: "#64748B",
                    totalInBase = sum,
                    percent = pct
                )
            }
            .sortedByDescending { it.totalInBase }
    }

    fun exportPdf(context: Context, period: ReportPeriod) {
        viewModelScope.launch {
            try {
                val baseCur = currencies.value.firstOrNull { it.isBase }
                val sym = baseCur?.symbol ?: "ر.ي"
                val filtered = filterByPeriod(transactions.value, period)
                val catMap = categories.value.associateBy { it.id }
                val personMap = persons.value.associateBy { it.id }

                val totalInc = filtered.filter { it.type == "INCOME" }
                    .fold(BigDecimal.ZERO) { acc, t -> acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot)) }
                val totalExp = filtered.filter { it.type == "EXPENSE" }
                    .fold(BigDecimal.ZERO) { acc, t -> acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot)) }
                val totalLent = debts.value.filter { it.direction == "LENT" && it.status != "SETTLED" }
                    .fold(BigDecimal.ZERO) { acc, d -> acc.add(CurrencyEngine.convertToBase(d.remainingAmount, d.exchangeRateSnapshot)) }
                val totalBorrowed = debts.value.filter { it.direction == "BORROWED" && it.status != "SETTLED" }
                    .fold(BigDecimal.ZERO) { acc, d -> acc.add(CurrencyEngine.convertToBase(d.remainingAmount, d.exchangeRateSnapshot)) }

                val summaryLines = listOf(
                    "إجمالي الدخل: ${CurrencyEngine.formatAmount(totalInc, sym)}",
                    "إجمالي المصاريف: ${CurrencyEngine.formatAmount(totalExp, sym)}",
                    "صافي التدفق: ${CurrencyEngine.formatAmount(totalInc.subtract(totalExp), sym)}",
                    "الديون المستحقة لي: ${CurrencyEngine.formatAmount(totalLent, sym)}",
                    "الديون المستحقة عليّ: ${CurrencyEngine.formatAmount(totalBorrowed, sym)}"
                )

                val file = withContext(Dispatchers.IO) {
                    ReportExporter.exportPdfReport(
                        context = context,
                        title = "التقرير المالي (${period.labelAr})",
                        summaryLines = summaryLines,
                        transactions = filtered,
                        categoriesMap = catMap,
                        debts = debts.value,
                        personsMap = personMap
                    )
                }
                ReportExporter.shareFile(context, file, "application/pdf", "مشاركة تقرير PDF")
                _message.value = "تم إنشاء تقرير PDF بنجاح"
            } catch (e: Exception) {
                _message.value = "تعذر تصدير PDF: ${e.message}"
            }
        }
    }

    fun exportExcel(context: Context, period: ReportPeriod) {
        viewModelScope.launch {
            try {
                val filtered = filterByPeriod(transactions.value, period)
                val catMap = categories.value.associateBy { it.id }
                val personMap = persons.value.associateBy { it.id }
                val file = withContext(Dispatchers.IO) {
                    ReportExporter.exportExcelCsv(
                        context = context,
                        transactions = filtered,
                        categoriesMap = catMap,
                        debts = debts.value,
                        personsMap = personMap
                    )
                }
                ReportExporter.shareFile(context, file, "text/csv", "مشاركة ملف Excel")
                _message.value = "تم إنشاء ملف Excel (CSV UTF-8) بنجاح"
            } catch (e: Exception) {
                _message.value = "تعذر تصدير Excel: ${e.message}"
            }
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
