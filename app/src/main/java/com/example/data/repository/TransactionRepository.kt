package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.currency.CurrencyEngine
import com.example.core.database.AppDatabase
import com.example.core.database.AuditLogDao
import com.example.core.database.AuditLogEntity
import com.example.core.database.CategoryDao
import com.example.core.database.CategoryEntity
import com.example.core.database.CurrencyDao
import com.example.core.database.CurrencyEntity
import com.example.core.database.DebtDao
import com.example.core.database.TransactionDao
import com.example.core.database.TransactionEntity
import com.example.data.model.DashboardSummary
import com.example.data.model.MonthlyFlowPoint
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class TransactionRepository(
    private val db: AppDatabase,
    private val transactionDao: TransactionDao,
    private val currencyDao: CurrencyDao,
    private val categoryDao: CategoryDao,
    private val debtDao: DebtDao,
    private val auditLogDao: AuditLogDao
) {
    fun observeAllTransactions(): Flow<List<TransactionEntity>> = transactionDao.getAllTransactions()
    fun observeCategoriesByType(type: String): Flow<List<CategoryEntity>> = categoryDao.getCategoriesByType(type)
    fun observeAllCategories(): Flow<List<CategoryEntity>> = categoryDao.getAllCategories()

    suspend fun addCustomCategory(
        nameAr: String,
        type: String,
        iconName: String = "label",
        colorHex: String = "#0B6E5B"
    ): Result<Long> = runCatching {
        require(nameAr.isNotBlank()) { "يرجى إدخال اسم التصنيف" }
        categoryDao.insert(
            CategoryEntity(
                nameAr = nameAr.trim(),
                type = type,
                iconName = iconName,
                colorHex = colorHex,
                isCustom = true
            )
        )
    }

    suspend fun deleteCustomCategory(category: CategoryEntity): Result<Unit> = runCatching {
        require(category.isCustom) { "لا يمكن حذف التصنيفات الأساسية" }
        categoryDao.delete(category)
    }

    suspend fun addTransaction(
        type: String,
        amount: BigDecimal,
        currencyCode: String,
        categoryId: Long,
        description: String,
        notes: String? = null,
        timestamp: Long = System.currentTimeMillis(),
        createdViaAi: Boolean = false
    ): Result<Long> = runCatching {
        require(amount > BigDecimal.ZERO) { "يجب أن يكون المبلغ أكبر من صفر" }
        val currency = currencyDao.getCurrencyByCode(currencyCode)
            ?: throw IllegalStateException("العملة غير موجودة: $currencyCode")

        if (createdViaAi) {
            val fiveMinutesAgo = System.currentTimeMillis() - (5 * 60 * 1000L)
            val duplicate = transactionDao.findRecentDuplicate(
                type = type,
                amountStr = amount.toPlainString(),
                currencyCode = currencyCode,
                sinceMillis = fiveMinutesAgo
            )
            if (duplicate != null) {
                throw IllegalStateException("تم رصد عملية مطابقة مسجلة قبل قليل (${duplicate.description}) لمنع التكرار")
            }
        }

        db.withTransaction {
            val id = transactionDao.insert(
                TransactionEntity(
                    type = type,
                    amount = amount,
                    currencyCode = currencyCode,
                    exchangeRateSnapshot = currency.rateToBase,
                    categoryId = categoryId,
                    description = description.trim().ifBlank { "عملية مالية" },
                    notes = notes?.trim()?.ifBlank { null },
                    timestamp = timestamp,
                    createdViaAi = createdViaAi
                )
            )
            auditLogDao.insert(
                AuditLogEntity(
                    entityType = "TRANSACTION",
                    entityId = id,
                    action = "CREATE",
                    details = "${if (type == "INCOME") "إيراد" else "مصروف"}: ${CurrencyEngine.formatAmount(amount, currencyCode)} — $description"
                )
            )
            id
        }
    }

    suspend fun updateTransaction(transaction: TransactionEntity): Result<Unit> = runCatching {
        require(transaction.amount > BigDecimal.ZERO) { "يجب أن يكون المبلغ أكبر من صفر" }
        db.withTransaction {
            transactionDao.update(transaction)
            auditLogDao.insert(
                AuditLogEntity(
                    entityType = "TRANSACTION",
                    entityId = transaction.id,
                    action = "UPDATE",
                    details = "تعديل ${if (transaction.type == "INCOME") "إيراد" else "مصروف"}: ${CurrencyEngine.formatAmount(transaction.amount, transaction.currencyCode)} — ${transaction.description}"
                )
            )
        }
    }

    suspend fun deleteTransaction(transaction: TransactionEntity): Result<Unit> = runCatching {
        db.withTransaction {
            transactionDao.delete(transaction)
            auditLogDao.insert(
                AuditLogEntity(
                    entityType = "TRANSACTION",
                    entityId = transaction.id,
                    action = "DELETE",
                    details = "حذف ${if (transaction.type == "INCOME") "إيراد" else "مصروف"}: ${CurrencyEngine.formatAmount(transaction.amount, transaction.currencyCode)} — ${transaction.description}"
                )
            )
        }
    }

    fun observeDashboardSummary(): Flow<DashboardSummary> {
        return combine(
            transactionDao.getAllTransactions(),
            debtDao.getAllDebts(),
            currencyDao.getAllCurrencies()
        ) { transactions, debts, currencies ->
            val baseCurrency = currencies.firstOrNull { it.isBase }
                ?: CurrencyEntity("YER", "الريال اليمني", "ر.ي", BigDecimal.ONE, isBase = true)

            val incomes = transactions.filter { it.type == "INCOME" }
            val expenses = transactions.filter { it.type == "EXPENSE" }

            val incomeByCur = CurrencyEngine.sumByCurrency(incomes.map { it.currencyCode to it.amount })
            val expenseByCur = CurrencyEngine.sumByCurrency(expenses.map { it.currencyCode to it.amount })
            val allCodes = (incomeByCur.keys + expenseByCur.keys).distinct()
            val availableByCur = allCodes.associateWith { code ->
                (incomeByCur[code] ?: BigDecimal.ZERO).subtract(expenseByCur[code] ?: BigDecimal.ZERO)
            }

            val openLent = debts.filter { it.direction == "LENT" && it.status != "SETTLED" }
            val openBorrowed = debts.filter { it.direction == "BORROWED" && it.status != "SETTLED" }

            val lentByCur = CurrencyEngine.sumByCurrency(openLent.map { it.currencyCode to it.remainingAmount })
            val borrowedByCur = CurrencyEngine.sumByCurrency(openBorrowed.map { it.currencyCode to it.remainingAmount })

            val totalIncomeBase = incomes.fold(BigDecimal.ZERO) { acc, t ->
                acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot))
            }
            val totalExpenseBase = expenses.fold(BigDecimal.ZERO) { acc, t ->
                acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot))
            }
            val totalReceivableBase = openLent.fold(BigDecimal.ZERO) { acc, d ->
                acc.add(CurrencyEngine.convertToBase(d.remainingAmount, d.exchangeRateSnapshot))
            }
            val totalPayableBase = openBorrowed.fold(BigDecimal.ZERO) { acc, d ->
                acc.add(CurrencyEngine.convertToBase(d.remainingAmount, d.exchangeRateSnapshot))
            }

            val (todayStart, todayEnd) = CurrencyEngine.dayBounds(0)
            val (monthStart, monthEnd) = CurrencyEngine.monthBounds(CurrencyEngine.currentMonthYear())
            val (yearStart, yearEnd) = CurrencyEngine.yearBounds(0)

            val todayIncomeBase = incomes.filter { it.timestamp in todayStart..todayEnd }
                .fold(BigDecimal.ZERO) { acc, t -> acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot)) }
            val todayExpenseBase = expenses.filter { it.timestamp in todayStart..todayEnd }
                .fold(BigDecimal.ZERO) { acc, t -> acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot)) }
            val monthIncomeBase = incomes.filter { it.timestamp in monthStart..monthEnd }
                .fold(BigDecimal.ZERO) { acc, t -> acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot)) }
            val monthExpenseBase = expenses.filter { it.timestamp in monthStart..monthEnd }
                .fold(BigDecimal.ZERO) { acc, t -> acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot)) }
            val yearIncomeBase = incomes.filter { it.timestamp in yearStart..yearEnd }
                .fold(BigDecimal.ZERO) { acc, t -> acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot)) }

            val now = System.currentTimeMillis()
            val overdueCount = debts.count { it.dueDate != null && it.dueDate < now && it.status != "SETTLED" }

            // Build last 6 months flow series for interactive dashboard chart
            val monthlySeries = buildMonthlySeries(transactions)

            DashboardSummary(
                incomeByCurrency = incomeByCur,
                expenseByCurrency = expenseByCur,
                availableBalanceByCurrency = availableByCur,
                lentReceivableByCurrency = lentByCur,
                borrowedPayableByCurrency = borrowedByCur,
                baseCurrencyCode = baseCurrency.code,
                baseCurrencySymbol = baseCurrency.symbol,
                totalIncomeInBase = totalIncomeBase,
                totalExpenseInBase = totalExpenseBase,
                netCashFlowInBase = totalIncomeBase.subtract(totalExpenseBase),
                totalReceivableInBase = totalReceivableBase,
                totalPayableInBase = totalPayableBase,
                todayIncomeInBase = todayIncomeBase,
                todayExpenseInBase = todayExpenseBase,
                monthIncomeInBase = monthIncomeBase,
                monthExpenseInBase = monthExpenseBase,
                yearIncomeInBase = yearIncomeBase,
                overdueDebtsCount = overdueCount,
                recentTransactions = transactions.take(8),
                monthlySeries = monthlySeries
            )
        }
    }

    private fun buildMonthlySeries(transactions: List<TransactionEntity>): List<MonthlyFlowPoint> {
        val monthFormat = SimpleDateFormat("yyyy-MM", Locale.US)
        val labelFormat = SimpleDateFormat("MMM", Locale("ar"))
        val cal = Calendar.getInstance()
        val points = mutableListOf<MonthlyFlowPoint>()
        for (i in 5 downTo 0) {
            val c = (cal.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, -i)
            }
            val key = monthFormat.format(c.time)
            val (start, end) = CurrencyEngine.monthBounds(key)
            val periodTxs = transactions.filter { it.timestamp in start..end }
            val inc = periodTxs.filter { it.type == "INCOME" }
                .fold(BigDecimal.ZERO) { acc, t -> acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot)) }
            val exp = periodTxs.filter { it.type == "EXPENSE" }
                .fold(BigDecimal.ZERO) { acc, t -> acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot)) }
            points.add(MonthlyFlowPoint(labelFormat.format(c.time), inc, exp))
        }
        return points
    }
}
