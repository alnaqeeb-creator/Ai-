package com.example.data.model

import com.example.core.database.BudgetEntity
import com.example.core.database.DebtEntity
import com.example.core.database.PersonEntity
import com.example.core.database.TransactionEntity
import java.math.BigDecimal

data class DashboardSummary(
    val incomeByCurrency: Map<String, BigDecimal> = emptyMap(),
    val expenseByCurrency: Map<String, BigDecimal> = emptyMap(),
    val availableBalanceByCurrency: Map<String, BigDecimal> = emptyMap(),
    val lentReceivableByCurrency: Map<String, BigDecimal> = emptyMap(),
    val borrowedPayableByCurrency: Map<String, BigDecimal> = emptyMap(),

    val baseCurrencyCode: String = "YER",
    val baseCurrencySymbol: String = "ر.ي",
    val totalIncomeInBase: BigDecimal = BigDecimal.ZERO,
    val totalExpenseInBase: BigDecimal = BigDecimal.ZERO,
    val netCashFlowInBase: BigDecimal = BigDecimal.ZERO,
    val totalReceivableInBase: BigDecimal = BigDecimal.ZERO,
    val totalPayableInBase: BigDecimal = BigDecimal.ZERO,

    val todayIncomeInBase: BigDecimal = BigDecimal.ZERO,
    val todayExpenseInBase: BigDecimal = BigDecimal.ZERO,
    val monthIncomeInBase: BigDecimal = BigDecimal.ZERO,
    val monthExpenseInBase: BigDecimal = BigDecimal.ZERO,
    val yearIncomeInBase: BigDecimal = BigDecimal.ZERO,

    val overdueDebtsCount: Int = 0,
    val recentTransactions: List<TransactionEntity> = emptyList(),
    val monthlySeries: List<MonthlyFlowPoint> = emptyList()
)

data class MonthlyFlowPoint(
    val label: String,
    val income: BigDecimal,
    val expense: BigDecimal
)

data class BudgetStatus(
    val budget: BudgetEntity,
    val categoryName: String,
    val categoryColorHex: String,
    val spentAmount: BigDecimal,
    val remainingAmount: BigDecimal,
    val percentUsed: Int,
    val currencySymbol: String
)

data class PersonDebtSummary(
    val person: PersonEntity,
    val debts: List<DebtEntity>,
    val lentRemainingByCurrency: Map<String, BigDecimal>,
    val borrowedRemainingByCurrency: Map<String, BigDecimal>,
    val overdueCount: Int
)

data class CategoryBreakdown(
    val categoryId: Long,
    val nameAr: String,
    val colorHex: String,
    val totalInBase: BigDecimal,
    val percent: Float
)

data class AiParsedCommand(
    val intent: String, // RECORD_EXPENSE, RECORD_INCOME, RECORD_DEBT_LENT, RECORD_DEBT_BORROWED, RECORD_DEBT_PAYMENT, RECORD_DEBT_COLLECTED, ANALYTICS_QUERY, CHAT_ADVICE
    val amount: BigDecimal? = null,
    val currencyCode: String = "YER",
    val categoryNameAr: String? = null,
    val personName: String? = null,
    val dateOffsetDays: Int = 0,
    val description: String = "",
    val analyticsQueryType: String? = null,
    val replyMessage: String = ""
) {
    val isRecordAction: Boolean
        get() = intent.startsWith("RECORD_")
}
