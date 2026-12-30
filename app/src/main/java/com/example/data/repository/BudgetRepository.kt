package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.currency.CurrencyEngine
import com.example.core.database.AppDatabase
import com.example.core.database.AuditLogDao
import com.example.core.database.AuditLogEntity
import com.example.core.database.BudgetDao
import com.example.core.database.BudgetEntity
import com.example.core.database.CategoryDao
import com.example.core.database.CurrencyDao
import com.example.core.database.TransactionDao
import com.example.data.model.BudgetStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.math.BigDecimal
import java.math.RoundingMode

class BudgetRepository(
    private val db: AppDatabase,
    private val budgetDao: BudgetDao,
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao,
    private val currencyDao: CurrencyDao,
    private val auditLogDao: AuditLogDao
) {
    suspend fun setBudget(
        categoryId: Long?,
        limitAmount: BigDecimal,
        currencyCode: String,
        monthYear: String = CurrencyEngine.currentMonthYear()
    ): Result<Unit> = runCatching {
        require(limitAmount > BigDecimal.ZERO) { "يجب أن يكون حد الميزانية أكبر من صفر" }
        db.withTransaction {
            val existing = budgetDao.findBudget(monthYear, categoryId, currencyCode)
            val entity = existing?.copy(limitAmount = limitAmount)
                ?: BudgetEntity(
                    categoryId = categoryId,
                    limitAmount = limitAmount,
                    currencyCode = currencyCode,
                    monthYear = monthYear
                )
            val id = budgetDao.upsertBudget(entity)
            auditLogDao.insert(
                AuditLogEntity(
                    entityType = "BUDGET",
                    entityId = id,
                    action = if (existing == null) "CREATE" else "UPDATE",
                    details = "تحديد ميزانية ($monthYear): ${CurrencyEngine.formatAmount(limitAmount, currencyCode)}"
                )
            )
        }
    }

    suspend fun deleteBudget(budget: BudgetEntity): Result<Unit> = runCatching {
        db.withTransaction {
            budgetDao.deleteBudget(budget)
            auditLogDao.insert(
                AuditLogEntity(
                    entityType = "BUDGET",
                    entityId = budget.id,
                    action = "DELETE",
                    details = "حذف ميزانية (${budget.monthYear})"
                )
            )
        }
    }

    fun observeMonthBudgets(monthYear: String): Flow<List<BudgetStatus>> {
        val (startMillis, endMillis) = CurrencyEngine.monthBounds(monthYear)
        return combine(
            budgetDao.getBudgetsForMonth(monthYear),
            transactionDao.getTransactionsBetween(startMillis, endMillis),
            categoryDao.getCategoriesByType("EXPENSE"),
            currencyDao.getAllCurrencies()
        ) { budgets, transactions, categories, currencies ->
            val expenses = transactions.filter { it.type == "EXPENSE" }
            val currencyMap = currencies.associateBy { it.code }
            val categoryMap = categories.associateBy { it.id }

            budgets.map { budget ->
                val matching = if (budget.categoryId == null) {
                    expenses
                } else {
                    expenses.filter { it.categoryId == budget.categoryId }
                }

                // Strictly sum expenses matching this budget's currency (never mix silently)
                val spent = matching
                    .filter { it.currencyCode == budget.currencyCode }
                    .fold(BigDecimal.ZERO) { acc, t -> acc.add(t.amount) }

                val remaining = budget.limitAmount.subtract(spent)
                val percent = if (budget.limitAmount > BigDecimal.ZERO) {
                    spent.multiply(BigDecimal(100))
                        .divide(budget.limitAmount, 0, RoundingMode.HALF_UP)
                        .toInt()
                } else 0

                val cat = budget.categoryId?.let { categoryMap[it] }
                BudgetStatus(
                    budget = budget,
                    categoryName = cat?.nameAr ?: "الميزانية الشهرية الإجمالية",
                    categoryColorHex = cat?.colorHex ?: "#0B6E5B",
                    spentAmount = spent,
                    remainingAmount = remaining,
                    percentUsed = percent,
                    currencySymbol = currencyMap[budget.currencyCode]?.symbol ?: budget.currencyCode
                )
            }.sortedByDescending { it.percentUsed }
        }
    }
}
