package com.example.di

import android.content.Context
import com.example.core.database.AppDatabase
import com.example.core.database.DatabaseSeeder
import com.example.core.security.PreferencesManager
import com.example.data.repository.AiRepository
import com.example.data.repository.BackupRepository
import com.example.data.repository.BudgetRepository
import com.example.data.repository.CurrencyRepository
import com.example.data.repository.DebtRepository
import com.example.data.repository.TransactionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val database: AppDatabase = AppDatabase.getInstance(context, appScope)
    val preferencesManager = PreferencesManager(context.applicationContext)

    init {
        // Ensure defaults exist even on first cold open
        appScope.launch {
            DatabaseSeeder.seed(database)
        }
    }

    val transactionRepository = TransactionRepository(
        db = database,
        transactionDao = database.transactionDao(),
        currencyDao = database.currencyDao(),
        categoryDao = database.categoryDao(),
        debtDao = database.debtDao(),
        auditLogDao = database.auditLogDao()
    )

    val debtRepository = DebtRepository(
        db = database,
        debtDao = database.debtDao(),
        currencyDao = database.currencyDao(),
        auditLogDao = database.auditLogDao()
    )

    val budgetRepository = BudgetRepository(
        db = database,
        budgetDao = database.budgetDao(),
        transactionDao = database.transactionDao(),
        categoryDao = database.categoryDao(),
        currencyDao = database.currencyDao(),
        auditLogDao = database.auditLogDao()
    )

    val currencyRepository = CurrencyRepository(
        db = database,
        currencyDao = database.currencyDao(),
        auditLogDao = database.auditLogDao()
    )

    val backupRepository = BackupRepository(database)

    val aiRepository = AiRepository(
        transactionRepo = transactionRepository,
        debtRepo = debtRepository,
        categoryDao = database.categoryDao(),
        currencyDao = database.currencyDao(),
        transactionDao = database.transactionDao()
    )
}
