package com.example.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.math.BigDecimal

/**
 * Currencies and manual exchange rates relative to the base reporting currency.
 */
@Entity(tableName = "currencies")
data class CurrencyEntity(
    @PrimaryKey val code: String, // "YER", "USD", "SAR", etc.
    val nameAr: String,
    val symbol: String,
    val rateToBase: BigDecimal, // 1 unit of this currency = rateToBase units of base currency
    val isBase: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Personal expense and income categories (strictly personal finance, zero commercial categories).
 */
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nameAr: String,
    val type: String, // "EXPENSE" or "INCOME"
    val iconName: String,
    val colorHex: String,
    val isCustom: Boolean = false
)

/**
 * Personal financial transactions (EXPENSE or INCOME only).
 * Retains exact currency and exchange rate snapshot at creation time.
 */
@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = CurrencyEntity::class,
            parentColumns = ["code"],
            childColumns = ["currencyCode"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("categoryId"), Index("currencyCode"), Index("timestamp")]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // "EXPENSE" or "INCOME"
    val amount: BigDecimal,
    val currencyCode: String,
    val exchangeRateSnapshot: BigDecimal,
    val categoryId: Long,
    val description: String,
    val notes: String? = null,
    val timestamp: Long,
    val createdViaAi: Boolean = false
)

/**
 * Contacts for personal lending and borrowing.
 */
@Entity(tableName = "persons")
data class PersonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String? = null,
    val notes: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Personal debts (LENT = owed to me, BORROWED = owed by me).
 */
@Entity(
    tableName = "debts",
    foreignKeys = [
        ForeignKey(
            entity = PersonEntity::class,
            parentColumns = ["id"],
            childColumns = ["personId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CurrencyEntity::class,
            parentColumns = ["code"],
            childColumns = ["currencyCode"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("personId"), Index("currencyCode"), Index("dueDate")]
)
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personId: Long,
    val direction: String, // "LENT" or "BORROWED"
    val principalAmount: BigDecimal,
    val remainingAmount: BigDecimal,
    val currencyCode: String,
    val exchangeRateSnapshot: BigDecimal,
    val date: Long,
    val dueDate: Long? = null,
    val notes: String? = null,
    val attachmentPath: String? = null, // Internal copied image path (no persistent URI permission issues)
    val status: String = "OPEN" // "OPEN", "PARTIAL", "SETTLED"
)

/**
 * Partial or full debt repayment records.
 */
@Entity(
    tableName = "debt_payments",
    foreignKeys = [
        ForeignKey(
            entity = DebtEntity::class,
            parentColumns = ["id"],
            childColumns = ["debtId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("debtId")]
)
data class DebtPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val debtId: Long,
    val amount: BigDecimal,
    val paymentDate: Long,
    val notes: String? = null
)

/**
 * Personal monthly budgets (categoryId == null represents overall monthly budget).
 */
@Entity(
    tableName = "budgets",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("categoryId"), Index("monthYear")]
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long?,
    val limitAmount: BigDecimal,
    val currencyCode: String,
    val monthYear: String // "YYYY-MM"
)

/**
 * Modification audit trail for financial reliability and transparency.
 */
@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entityType: String, // "TRANSACTION", "DEBT", "PAYMENT", "BUDGET", "CURRENCY", "BACKUP"
    val entityId: Long,
    val action: String, // "CREATE", "UPDATE", "DELETE", "RESTORE"
    val details: String,
    val timestamp: Long = System.currentTimeMillis()
)
