package com.example.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.currency.CurrencyEngine
import com.example.core.database.AuditLogDao
import com.example.core.database.AuditLogEntity
import com.example.core.database.CurrencyEntity
import com.example.core.notifications.NotificationHelper
import com.example.core.security.AppPreferences
import com.example.core.security.PreferencesManager
import com.example.data.repository.BackupRepository
import com.example.data.repository.CurrencyRepository
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal

class SettingsViewModel(
    private val currencyRepo: CurrencyRepository,
    private val backupRepo: BackupRepository,
    private val prefsManager: PreferencesManager,
    auditLogDao: AuditLogDao
) : ViewModel() {

    val currencies: StateFlow<List<CurrencyEntity>> = currencyRepo
        .observeAllCurrencies()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferences: StateFlow<AppPreferences> = prefsManager
        .preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences())

    val auditLogs: StateFlow<List<AuditLogEntity>> = auditLogDao
        .getRecentLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsManager.setThemeMode(mode) }
    }

    fun addOrUpdateCurrency(code: String, nameAr: String, symbol: String, rateRaw: String) {
        val rate = CurrencyEngine.parseAmount(rateRaw)
        if (rate == null || rate <= BigDecimal.ZERO) {
            _message.value = "يرجى إدخال سعر صرف صحيح أكبر من صفر"
            return
        }
        viewModelScope.launch {
            currencyRepo.addOrUpdateCurrency(code, nameAr, symbol, rate)
                .onSuccess { _message.value = "تم حفظ العملة ($code)" }
                .onFailure { _message.value = it.message ?: "تعذر حفظ العملة" }
        }
    }

    fun setBaseCurrency(code: String) {
        viewModelScope.launch {
            currencyRepo.setBaseCurrency(code)
                .onSuccess { _message.value = "تم تغيير العملة الأساسية للتقارير إلى $code" }
                .onFailure { _message.value = it.message ?: "تعذر تغيير العملة الأساسية" }
        }
    }

    fun setPin(pin: String) {
        if (pin.length < 4) {
            _message.value = "رمز PIN يجب أن يتكون من 4 أرقام على الأقل"
            return
        }
        viewModelScope.launch {
            prefsManager.setPin(pin)
            _message.value = "تم تفعيل قفل التطبيق برمز PIN"
        }
    }

    fun disablePin() {
        viewModelScope.launch {
            prefsManager.clearPin()
            _message.value = "تم تعطيل قفل التطبيق"
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsManager.setBiometricEnabled(enabled)
            _message.value = if (enabled) "تم تفعيل فتح التطبيق بالبصمة" else "تم تعطيل البصمة"
        }
    }

    fun setDailyReminder(context: Context, enabled: Boolean) {
        viewModelScope.launch {
            prefsManager.setDailyReminderEnabled(enabled)
            if (enabled) {
                NotificationHelper.scheduleDailyReminder(context, 21, 0)
                _message.value = "تم تفعيل التذكير اليومي الساعة 9:00 مساءً"
            } else {
                NotificationHelper.cancelDailyReminder(context)
                _message.value = "تم إيقاف التذكير اليومي"
            }
        }
    }

    fun exportBackupToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val json = backupRepo.exportToJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { os ->
                        os.write(json.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("تعذر الكتابة إلى الملف المختار")
                }
                _message.value = "تم حفظ النسخة الاحتياطية بنجاح"
            } catch (e: Exception) {
                _message.value = "فشل النسخ الاحتياطي: ${e.message}"
            }
        }
    }

    fun restoreBackupFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val json = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: throw IllegalStateException("تعذر قراءة الملف المختار")
                }
                backupRepo.restoreFromJson(json)
                    .onSuccess { _message.value = it }
                    .onFailure { _message.value = it.message ?: "ملف نسخة احتياطية غير صالح" }
            } catch (e: Exception) {
                _message.value = "فشلت الاستعادة: ${e.message}"
            }
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
