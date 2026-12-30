package com.example.ui.debts

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.currency.CurrencyEngine
import com.example.core.database.CurrencyEntity
import com.example.core.database.DebtEntity
import com.example.core.database.DebtPaymentEntity
import com.example.core.database.PersonEntity
import com.example.core.media.AttachmentHelper
import com.example.data.repository.CurrencyRepository
import com.example.data.repository.DebtRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal

class DebtsViewModel(
    private val debtRepo: DebtRepository,
    currencyRepo: CurrencyRepository
) : ViewModel() {

    val persons: StateFlow<List<PersonEntity>> = debtRepo
        .observeAllPersons()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val debts: StateFlow<List<DebtEntity>> = debtRepo
        .observeAllDebts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val payments: StateFlow<List<DebtPaymentEntity>> = debtRepo
        .observeAllPayments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currencies: StateFlow<List<CurrencyEntity>> = currencyRepo
        .observeAllCurrencies()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun saveDebt(
        context: Context,
        existing: DebtEntity?,
        personName: String,
        phone: String?,
        direction: String,
        amountRaw: String,
        currencyCode: String,
        date: Long,
        dueDate: Long?,
        notes: String?,
        pickedImageUri: Uri?,
        keepExistingAttachment: Boolean
    ) {
        val amount = CurrencyEngine.parseAmount(amountRaw)
        if (amount == null || amount <= BigDecimal.ZERO) {
            _message.value = "يرجى إدخال مبلغ صحيح أكبر من صفر"
            return
        }
        if (existing == null && personName.isBlank()) {
            _message.value = "يرجى إدخال اسم الشخص"
            return
        }

        viewModelScope.launch {
            val attachmentPath = when {
                pickedImageUri != null -> AttachmentHelper.copyImageToInternalStorage(context, pickedImageUri)
                keepExistingAttachment -> existing?.attachmentPath
                else -> null
            }

            if (existing == null) {
                val personId = debtRepo.getOrCreatePerson(personName, phone)
                debtRepo.addDebt(
                    personId = personId,
                    direction = direction,
                    amount = amount,
                    currencyCode = currencyCode,
                    date = date,
                    dueDate = dueDate,
                    notes = notes,
                    attachmentPath = attachmentPath
                ).onSuccess {
                    _message.value = "تم تسجيل الدين بنجاح"
                }.onFailure {
                    _message.value = it.message ?: "تعذر حفظ الدين"
                }
            } else {
                debtRepo.updateDebt(
                    debt = existing,
                    newPrincipal = amount,
                    newDueDate = dueDate,
                    newNotes = notes,
                    newAttachmentPath = attachmentPath
                ).onSuccess {
                    _message.value = "تم تحديث بيانات الدين"
                }.onFailure {
                    _message.value = it.message ?: "تعذر تحديث الدين"
                }
            }
        }
    }

    fun recordPayment(debtId: Long, amountRaw: String, notes: String?) {
        val amount = CurrencyEngine.parseAmount(amountRaw)
        if (amount == null || amount <= BigDecimal.ZERO) {
            _message.value = "يرجى إدخال مبلغ سداد صحيح"
            return
        }
        viewModelScope.launch {
            debtRepo.recordPayment(debtId, amount, notes = notes)
                .onSuccess { _message.value = "تم تسجيل السداد بنجاح" }
                .onFailure { _message.value = it.message ?: "تعذر تسجيل السداد" }
        }
    }

    fun deletePayment(payment: DebtPaymentEntity) {
        viewModelScope.launch {
            debtRepo.deletePayment(payment)
                .onSuccess { _message.value = "تم التراجع عن دفعة السداد" }
                .onFailure { _message.value = it.message ?: "تعذر حذف الدفعة" }
        }
    }

    fun deleteDebt(debt: DebtEntity) {
        viewModelScope.launch {
            debtRepo.deleteDebt(debt)
                .onSuccess { _message.value = "تم حذف الدين" }
                .onFailure { _message.value = it.message ?: "تعذر حذف الدين" }
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
