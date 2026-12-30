package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.currency.CurrencyEngine
import com.example.core.database.AppDatabase
import com.example.core.database.AuditLogDao
import com.example.core.database.AuditLogEntity
import com.example.core.database.CurrencyDao
import com.example.core.database.DebtDao
import com.example.core.database.DebtEntity
import com.example.core.database.DebtPaymentEntity
import com.example.core.database.PersonEntity
import com.example.core.media.AttachmentHelper
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal

class DebtRepository(
    private val db: AppDatabase,
    private val debtDao: DebtDao,
    private val currencyDao: CurrencyDao,
    private val auditLogDao: AuditLogDao
) {
    fun observeAllPersons(): Flow<List<PersonEntity>> = debtDao.getAllPersons()
    fun observeAllDebts(): Flow<List<DebtEntity>> = debtDao.getAllDebts()
    fun observeAllPayments(): Flow<List<DebtPaymentEntity>> = debtDao.getAllPayments()
    fun observePaymentsForDebt(debtId: Long): Flow<List<DebtPaymentEntity>> = debtDao.getPaymentsForDebt(debtId)

    suspend fun getOrCreatePerson(name: String, phone: String? = null, notes: String? = null): Long {
        val cleanName = name.trim()
        val existing = debtDao.findPersonByName(cleanName)
        if (existing != null) {
            if (!phone.isNullOrBlank() && existing.phone.isNullOrBlank()) {
                debtDao.updatePerson(existing.copy(phone = phone.trim()))
            }
            return existing.id
        }
        return debtDao.insertPerson(
            PersonEntity(
                name = cleanName,
                phone = phone?.trim()?.ifBlank { null },
                notes = notes?.trim()?.ifBlank { null }
            )
        )
    }

    suspend fun updatePerson(person: PersonEntity): Result<Unit> = runCatching {
        require(person.name.isNotBlank()) { "يرجى إدخال اسم الشخص" }
        debtDao.updatePerson(person.copy(name = person.name.trim()))
    }

    suspend fun deletePerson(person: PersonEntity): Result<Unit> = runCatching {
        db.withTransaction {
            val debts = debtDao.getAllDebtsOnce().filter { it.personId == person.id }
            debts.forEach { AttachmentHelper.deleteAttachment(it.attachmentPath) }
            debtDao.deletePerson(person)
            auditLogDao.insert(
                AuditLogEntity(
                    entityType = "DEBT",
                    entityId = person.id,
                    action = "DELETE",
                    details = "حذف سجل الشخص: ${person.name}"
                )
            )
        }
    }

    suspend fun addDebt(
        personId: Long,
        direction: String, // "LENT" or "BORROWED"
        amount: BigDecimal,
        currencyCode: String,
        date: Long = System.currentTimeMillis(),
        dueDate: Long? = null,
        notes: String? = null,
        attachmentPath: String? = null
    ): Result<Long> = runCatching {
        require(amount > BigDecimal.ZERO) { "المبلغ يجب أن يكون أكبر من صفر" }
        val currency = currencyDao.getCurrencyByCode(currencyCode)
            ?: throw IllegalStateException("العملة غير مدعومة: $currencyCode")

        db.withTransaction {
            val personName = debtDao.getPersonById(personId)?.name ?: "شخص"
            val id = debtDao.insertDebt(
                DebtEntity(
                    personId = personId,
                    direction = direction,
                    principalAmount = amount,
                    remainingAmount = amount,
                    currencyCode = currencyCode,
                    exchangeRateSnapshot = currency.rateToBase,
                    date = date,
                    dueDate = dueDate,
                    notes = notes?.trim()?.ifBlank { null },
                    attachmentPath = attachmentPath,
                    status = "OPEN"
                )
            )
            val label = if (direction == "LENT") "إقراض" else "اقتراض"
            auditLogDao.insert(
                AuditLogEntity(
                    entityType = "DEBT",
                    entityId = id,
                    action = "CREATE",
                    details = "$label ($personName): ${CurrencyEngine.formatAmount(amount, currencyCode)}"
                )
            )
            id
        }
    }

    suspend fun updateDebt(
        debt: DebtEntity,
        newPrincipal: BigDecimal,
        newDueDate: Long?,
        newNotes: String?,
        newAttachmentPath: String?
    ): Result<Unit> = runCatching {
        require(newPrincipal > BigDecimal.ZERO) { "المبلغ يجب أن يكون أكبر من صفر" }
        db.withTransaction {
            val paidSoFar = debtDao.getPaymentsForDebtOnce(debt.id)
                .fold(BigDecimal.ZERO) { acc, p -> acc.add(p.amount) }
            val newRemaining = newPrincipal.subtract(paidSoFar).coerceAtLeast(BigDecimal.ZERO)
            val newStatus = when {
                newRemaining.compareTo(BigDecimal.ZERO) == 0 -> "SETTLED"
                paidSoFar > BigDecimal.ZERO -> "PARTIAL"
                else -> "OPEN"
            }
            debtDao.updateDebt(
                debt.copy(
                    principalAmount = newPrincipal,
                    remainingAmount = newRemaining,
                    dueDate = newDueDate,
                    notes = newNotes?.trim()?.ifBlank { null },
                    attachmentPath = newAttachmentPath,
                    status = newStatus
                )
            )
            auditLogDao.insert(
                AuditLogEntity(
                    entityType = "DEBT",
                    entityId = debt.id,
                    action = "UPDATE",
                    details = "تعديل دين إلى ${CurrencyEngine.formatAmount(newPrincipal, debt.currencyCode)}"
                )
            )
        }
    }

    suspend fun deleteDebt(debt: DebtEntity): Result<Unit> = runCatching {
        db.withTransaction {
            AttachmentHelper.deleteAttachment(debt.attachmentPath)
            debtDao.deleteDebt(debt)
            auditLogDao.insert(
                AuditLogEntity(
                    entityType = "DEBT",
                    entityId = debt.id,
                    action = "DELETE",
                    details = "حذف دين بقيمة ${CurrencyEngine.formatAmount(debt.principalAmount, debt.currencyCode)}"
                )
            )
        }
    }

    suspend fun recordPayment(
        debtId: Long,
        paymentAmount: BigDecimal,
        paymentDate: Long = System.currentTimeMillis(),
        notes: String? = null
    ): Result<Unit> = runCatching {
        require(paymentAmount > BigDecimal.ZERO) { "مبلغ السداد يجب أن يكون أكبر من صفر" }

        db.withTransaction {
            val debt = debtDao.getDebtById(debtId)
                ?: throw IllegalStateException("الدين غير موجود")
            if (debt.status == "SETTLED") {
                throw IllegalStateException("هذا الدين مسدد بالكامل مسبقاً")
            }
            if (paymentAmount > debt.remainingAmount) {
                throw IllegalArgumentException(
                    "مبلغ السداد أكبر من المتبقي (${CurrencyEngine.formatAmount(debt.remainingAmount, debt.currencyCode)})"
                )
            }

            val newRemaining = debt.remainingAmount.subtract(paymentAmount)
            val newStatus = if (newRemaining.compareTo(BigDecimal.ZERO) == 0) "SETTLED" else "PARTIAL"

            debtDao.insertPayment(
                DebtPaymentEntity(
                    debtId = debtId,
                    amount = paymentAmount,
                    paymentDate = paymentDate,
                    notes = notes?.trim()?.ifBlank { null }
                )
            )
            debtDao.updateDebt(
                debt.copy(
                    remainingAmount = newRemaining,
                    status = newStatus
                )
            )
            val personName = debtDao.getPersonById(debt.personId)?.name ?: "شخص"
            auditLogDao.insert(
                AuditLogEntity(
                    entityType = "PAYMENT",
                    entityId = debtId,
                    action = "CREATE",
                    details = "سداد ($personName): ${CurrencyEngine.formatAmount(paymentAmount, debt.currencyCode)} — المتبقي: ${CurrencyEngine.formatAmount(newRemaining, debt.currencyCode)}"
                )
            )
        }
    }

    suspend fun deletePayment(payment: DebtPaymentEntity): Result<Unit> = runCatching {
        db.withTransaction {
            val debt = debtDao.getDebtById(payment.debtId)
                ?: throw IllegalStateException("الدين غير موجود")
            debtDao.deletePayment(payment)
            val newRemaining = debt.remainingAmount.add(payment.amount).min(debt.principalAmount)
            val newStatus = when {
                newRemaining.compareTo(debt.principalAmount) == 0 -> "OPEN"
                newRemaining.compareTo(BigDecimal.ZERO) == 0 -> "SETTLED"
                else -> "PARTIAL"
            }
            debtDao.updateDebt(debt.copy(remainingAmount = newRemaining, status = newStatus))
            auditLogDao.insert(
                AuditLogEntity(
                    entityType = "PAYMENT",
                    entityId = payment.debtId,
                    action = "DELETE",
                    details = "حذف دفعة سداد بقيمة ${CurrencyEngine.formatAmount(payment.amount, debt.currencyCode)}"
                )
            )
        }
    }

    /**
     * Smart FIFO repayment/collection by person name (used by AI voice/text commands).
     */
    suspend fun recordPaymentByPersonName(
        personName: String,
        direction: String, // "BORROWED" (I paid them) or "LENT" (they paid me)
        amount: BigDecimal,
        currencyCode: String,
        note: String = "سداد عبر المساعد الذكي"
    ): Result<String> = runCatching {
        val person = debtDao.findPersonByName(personName.trim())
            ?: throw IllegalStateException("لم يتم العثور على شخص باسم: $personName")

        val openDebts = debtDao.getOpenDebtsForPerson(person.id, direction)
            .filter { it.currencyCode == currencyCode }

        if (openDebts.isEmpty()) {
            throw IllegalStateException("لا توجد ديون مفتوحة بعملة $currencyCode مع ${person.name}")
        }

        val totalRemaining = openDebts.fold(BigDecimal.ZERO) { acc, d -> acc.add(d.remainingAmount) }
        if (amount > totalRemaining) {
            throw IllegalArgumentException(
                "المبلغ أكبر من إجمالي المتبقي (${CurrencyEngine.formatAmount(totalRemaining, currencyCode)})"
            )
        }

        var leftToPay = amount
        db.withTransaction {
            for (debt in openDebts) {
                if (leftToPay <= BigDecimal.ZERO) break
                val payForThis = if (leftToPay >= debt.remainingAmount) debt.remainingAmount else leftToPay
                recordPayment(debt.id, payForThis, notes = note).getOrThrow()
                leftToPay = leftToPay.subtract(payForThis)
            }
        }
        val remainingAfter = totalRemaining.subtract(amount)
        "المتبقي مع ${person.name}: ${CurrencyEngine.formatAmount(remainingAfter, currencyCode)}"
    }
}
