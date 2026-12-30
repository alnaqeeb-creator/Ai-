package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.database.AppDatabase
import com.example.core.database.AuditLogEntity
import com.example.core.database.BudgetEntity
import com.example.core.database.CategoryEntity
import com.example.core.database.CurrencyEntity
import com.example.core.database.DebtEntity
import com.example.core.database.DebtPaymentEntity
import com.example.core.database.PersonEntity
import com.example.core.database.TransactionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal

class BackupRepository(private val db: AppDatabase) {

    suspend fun exportToJson(): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
        root.put("app", "SmartDaftarAI")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())

        root.put("currencies", JSONArray().apply {
            db.currencyDao().getAllCurrenciesOnce().forEach { c ->
                put(JSONObject().apply {
                    put("code", c.code)
                    put("nameAr", c.nameAr)
                    put("symbol", c.symbol)
                    put("rateToBase", c.rateToBase.toPlainString())
                    put("isBase", c.isBase)
                    put("updatedAt", c.updatedAt)
                })
            }
        })

        root.put("categories", JSONArray().apply {
            db.categoryDao().getAllOnce().forEach { cat ->
                put(JSONObject().apply {
                    put("id", cat.id)
                    put("nameAr", cat.nameAr)
                    put("type", cat.type)
                    put("iconName", cat.iconName)
                    put("colorHex", cat.colorHex)
                    put("isCustom", cat.isCustom)
                })
            }
        })

        root.put("transactions", JSONArray().apply {
            db.transactionDao().getAllOnce().forEach { tx ->
                put(JSONObject().apply {
                    put("id", tx.id)
                    put("type", tx.type)
                    put("amount", tx.amount.toPlainString())
                    put("currencyCode", tx.currencyCode)
                    put("exchangeRateSnapshot", tx.exchangeRateSnapshot.toPlainString())
                    put("categoryId", tx.categoryId)
                    put("description", tx.description)
                    put("notes", tx.notes ?: JSONObject.NULL)
                    put("timestamp", tx.timestamp)
                    put("createdViaAi", tx.createdViaAi)
                })
            }
        })

        root.put("persons", JSONArray().apply {
            db.debtDao().getAllPersonsOnce().forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("phone", p.phone ?: JSONObject.NULL)
                    put("notes", p.notes ?: JSONObject.NULL)
                    put("createdAt", p.createdAt)
                })
            }
        })

        root.put("debts", JSONArray().apply {
            db.debtDao().getAllDebtsOnce().forEach { d ->
                put(JSONObject().apply {
                    put("id", d.id)
                    put("personId", d.personId)
                    put("direction", d.direction)
                    put("principalAmount", d.principalAmount.toPlainString())
                    put("remainingAmount", d.remainingAmount.toPlainString())
                    put("currencyCode", d.currencyCode)
                    put("exchangeRateSnapshot", d.exchangeRateSnapshot.toPlainString())
                    put("date", d.date)
                    put("dueDate", d.dueDate ?: JSONObject.NULL)
                    put("notes", d.notes ?: JSONObject.NULL)
                    put("status", d.status)
                })
            }
        })

        root.put("debtPayments", JSONArray().apply {
            db.debtDao().getAllPaymentsOnce().forEach { dp ->
                put(JSONObject().apply {
                    put("id", dp.id)
                    put("debtId", dp.debtId)
                    put("amount", dp.amount.toPlainString())
                    put("paymentDate", dp.paymentDate)
                    put("notes", dp.notes ?: JSONObject.NULL)
                })
            }
        })

        root.put("budgets", JSONArray().apply {
            db.budgetDao().getAllOnce().forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id)
                    put("categoryId", b.categoryId ?: JSONObject.NULL)
                    put("limitAmount", b.limitAmount.toPlainString())
                    put("currencyCode", b.currencyCode)
                    put("monthYear", b.monthYear)
                })
            }
        })

        root.toString(2)
    }

    suspend fun restoreFromJson(jsonString: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject(jsonString)
            require(root.optString("app") == "SmartDaftarAI") {
                "ملف النسخة الاحتياطية غير صالح أو لا يخص تطبيق المحاسب الذكي"
            }

            val currencies = mutableListOf<CurrencyEntity>()
            root.optJSONArray("currencies")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    currencies.add(
                        CurrencyEntity(
                            code = o.getString("code"),
                            nameAr = o.getString("nameAr"),
                            symbol = o.getString("symbol"),
                            rateToBase = BigDecimal(o.getString("rateToBase")),
                            isBase = o.optBoolean("isBase", false),
                            updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            val categories = mutableListOf<CategoryEntity>()
            root.optJSONArray("categories")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    categories.add(
                        CategoryEntity(
                            id = o.getLong("id"),
                            nameAr = o.getString("nameAr"),
                            type = o.getString("type"),
                            iconName = o.optString("iconName", "label"),
                            colorHex = o.optString("colorHex", "#0B6E5B"),
                            isCustom = o.optBoolean("isCustom", false)
                        )
                    )
                }
            }

            val transactions = mutableListOf<TransactionEntity>()
            root.optJSONArray("transactions")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    transactions.add(
                        TransactionEntity(
                            id = o.getLong("id"),
                            type = o.getString("type"),
                            amount = BigDecimal(o.getString("amount")),
                            currencyCode = o.getString("currencyCode"),
                            exchangeRateSnapshot = BigDecimal(o.getString("exchangeRateSnapshot")),
                            categoryId = o.getLong("categoryId"),
                            description = o.getString("description"),
                            notes = if (o.isNull("notes")) null else o.optString("notes"),
                            timestamp = o.getLong("timestamp"),
                            createdViaAi = o.optBoolean("createdViaAi", false)
                        )
                    )
                }
            }

            val persons = mutableListOf<PersonEntity>()
            root.optJSONArray("persons")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    persons.add(
                        PersonEntity(
                            id = o.getLong("id"),
                            name = o.getString("name"),
                            phone = if (o.isNull("phone")) null else o.optString("phone"),
                            notes = if (o.isNull("notes")) null else o.optString("notes"),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            val debts = mutableListOf<DebtEntity>()
            root.optJSONArray("debts")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    debts.add(
                        DebtEntity(
                            id = o.getLong("id"),
                            personId = o.getLong("personId"),
                            direction = o.getString("direction"),
                            principalAmount = BigDecimal(o.getString("principalAmount")),
                            remainingAmount = BigDecimal(o.getString("remainingAmount")),
                            currencyCode = o.getString("currencyCode"),
                            exchangeRateSnapshot = BigDecimal(o.getString("exchangeRateSnapshot")),
                            date = o.getLong("date"),
                            dueDate = if (o.isNull("dueDate")) null else o.optLong("dueDate"),
                            notes = if (o.isNull("notes")) null else o.optString("notes"),
                            status = o.optString("status", "OPEN")
                        )
                    )
                }
            }

            val payments = mutableListOf<DebtPaymentEntity>()
            root.optJSONArray("debtPayments")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    payments.add(
                        DebtPaymentEntity(
                            id = o.getLong("id"),
                            debtId = o.getLong("debtId"),
                            amount = BigDecimal(o.getString("amount")),
                            paymentDate = o.getLong("paymentDate"),
                            notes = if (o.isNull("notes")) null else o.optString("notes")
                        )
                    )
                }
            }

            val budgets = mutableListOf<BudgetEntity>()
            root.optJSONArray("budgets")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    budgets.add(
                        BudgetEntity(
                            id = o.getLong("id"),
                            categoryId = if (o.isNull("categoryId")) null else o.optLong("categoryId"),
                            limitAmount = BigDecimal(o.getString("limitAmount")),
                            currencyCode = o.getString("currencyCode"),
                            monthYear = o.getString("monthYear")
                        )
                    )
                }
            }

            db.withTransaction {
                db.debtDao().deleteAllPayments()
                db.debtDao().deleteAllDebts()
                db.debtDao().deleteAllPersons()
                db.budgetDao().deleteAll()
                db.transactionDao().deleteAll()
                db.categoryDao().deleteAll()
                db.currencyDao().deleteAll()

                if (currencies.isNotEmpty()) db.currencyDao().insertAll(currencies)
                if (categories.isNotEmpty()) db.categoryDao().insertAll(categories)
                if (transactions.isNotEmpty()) db.transactionDao().insertAll(transactions)
                if (persons.isNotEmpty()) db.debtDao().insertPersons(persons)
                if (debts.isNotEmpty()) db.debtDao().insertDebts(debts)
                if (payments.isNotEmpty()) db.debtDao().insertPayments(payments)
                if (budgets.isNotEmpty()) db.budgetDao().insertAll(budgets)

                db.auditLogDao().insert(
                    AuditLogEntity(
                        entityType = "BACKUP",
                        entityId = 0,
                        action = "RESTORE",
                        details = "تمت استعادة ${transactions.size} معاملة و ${debts.size} دين"
                    )
                )
            }
            "تمت استعادة النسخة الاحتياطية بنجاح (${transactions.size} معاملة، ${debts.size} دين)"
        }
    }
}
