package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.database.AppDatabase
import com.example.core.database.AuditLogDao
import com.example.core.database.AuditLogEntity
import com.example.core.database.CurrencyDao
import com.example.core.database.CurrencyEntity
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal
import java.math.RoundingMode

class CurrencyRepository(
    private val db: AppDatabase,
    private val currencyDao: CurrencyDao,
    private val auditLogDao: AuditLogDao
) {
    fun observeAllCurrencies(): Flow<List<CurrencyEntity>> = currencyDao.getAllCurrencies()

    suspend fun addOrUpdateCurrency(
        code: String,
        nameAr: String,
        symbol: String,
        rateToBase: BigDecimal
    ): Result<Unit> = runCatching {
        val cleanCode = code.trim().uppercase()
        require(cleanCode.length in 2..5) { "رمز العملة يجب أن يكون بين 2 و 5 أحرف" }
        require(nameAr.isNotBlank()) { "يرجى إدخال اسم العملة" }
        require(rateToBase > BigDecimal.ZERO) { "سعر الصرف يجب أن يكون أكبر من صفر" }

        db.withTransaction {
            val existing = currencyDao.getCurrencyByCode(cleanCode)
            val isBase = existing?.isBase ?: false
            currencyDao.upsertCurrency(
                CurrencyEntity(
                    code = cleanCode,
                    nameAr = nameAr.trim(),
                    symbol = symbol.trim().ifBlank { cleanCode },
                    rateToBase = if (isBase) BigDecimal.ONE else rateToBase,
                    isBase = isBase,
                    updatedAt = System.currentTimeMillis()
                )
            )
            auditLogDao.insert(
                AuditLogEntity(
                    entityType = "CURRENCY",
                    entityId = 0,
                    action = if (existing == null) "CREATE" else "UPDATE",
                    details = "عملة $cleanCode ($nameAr) بسعر صرف ${rateToBase.toPlainString()}"
                )
            )
        }
    }

    suspend fun setBaseCurrency(code: String): Result<Unit> = runCatching {
        db.withTransaction {
            val target = currencyDao.getCurrencyByCode(code)
                ?: throw IllegalStateException("العملة غير موجودة")
            if (target.isBase) return@withTransaction

            val factor = target.rateToBase
            val all = currencyDao.getAllCurrenciesOnce()
            currencyDao.clearBaseFlags()
            all.forEach { cur ->
                val newRate = if (cur.code == code) {
                    BigDecimal.ONE
                } else {
                    cur.rateToBase.divide(factor, 4, RoundingMode.HALF_UP)
                }
                currencyDao.upsertCurrency(
                    cur.copy(
                        isBase = cur.code == code,
                        rateToBase = newRate,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
            auditLogDao.insert(
                AuditLogEntity(
                    entityType = "CURRENCY",
                    entityId = 0,
                    action = "UPDATE",
                    details = "تغيير العملة الأساسية للتقارير إلى $code"
                )
            )
        }
    }
}
