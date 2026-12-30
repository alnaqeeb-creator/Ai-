package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.math.BigDecimal

@Database(
    entities = [
        CurrencyEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        PersonEntity::class,
        DebtEntity::class,
        DebtPaymentEntity::class,
        BudgetEntity::class,
        AuditLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun currencyDao(): CurrencyDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun debtDao(): DebtDao
    abstract fun budgetDao(): BudgetDao
    abstract fun auditLogDao(): AuditLogDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context, scope: CoroutineScope): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: build(context.applicationContext, scope).also { INSTANCE = it }
            }
        }

        private fun build(context: Context, scope: CoroutineScope): AppDatabase {
            lateinit var instance: AppDatabase
            instance = Room.databaseBuilder(
                context,
                AppDatabase::class.java,
                "smart_daftar_ai.db"
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        scope.launch(Dispatchers.IO) {
                            DatabaseSeeder.seed(instance)
                        }
                    }
                })
                .build()
            return instance
        }
    }
}

object DatabaseSeeder {
    suspend fun seed(db: AppDatabase) {
        if (db.currencyDao().getAllCurrenciesOnce().isEmpty()) {
            db.currencyDao().insertAll(defaultCurrencies())
        }
        if (db.categoryDao().getAllOnce().isEmpty()) {
            db.categoryDao().insertAll(defaultCategories())
        }
    }

    fun defaultCurrencies(): List<CurrencyEntity> = listOf(
        CurrencyEntity("YER", "الريال اليمني", "ر.ي", BigDecimal("1.00"), isBase = true),
        CurrencyEntity("SAR", "الريال السعودي", "ر.س", BigDecimal("140.00"), isBase = false),
        CurrencyEntity("USD", "الدولار الأمريكي", "$", BigDecimal("530.00"), isBase = false)
    )

    fun defaultCategories(): List<CategoryEntity> = listOf(
        // Personal Expense Categories (strictly non-commercial)
        CategoryEntity(nameAr = "الطعام والشراب", type = "EXPENSE", iconName = "restaurant", colorHex = "#E11D48"),
        CategoryEntity(nameAr = "المواصلات", type = "EXPENSE", iconName = "directions_car", colorHex = "#EA580C"),
        CategoryEntity(nameAr = "الصحة والأدوية", type = "EXPENSE", iconName = "medical_services", colorHex = "#DB2777"),
        CategoryEntity(nameAr = "الملابس", type = "EXPENSE", iconName = "checkroom", colorHex = "#9333EA"),
        CategoryEntity(nameAr = "الاتصالات والإنترنت", type = "EXPENSE", iconName = "wifi", colorHex = "#4F46E5"),
        CategoryEntity(nameAr = "السكن والإيجار", type = "EXPENSE", iconName = "home", colorHex = "#0D9488"),
        CategoryEntity(nameAr = "التعليم", type = "EXPENSE", iconName = "school", colorHex = "#0284C7"),
        CategoryEntity(nameAr = "الترفيه", type = "EXPENSE", iconName = "sports_esports", colorHex = "#65A30D"),
        CategoryEntity(nameAr = "المصاريف العائلية", type = "EXPENSE", iconName = "family_restroom", colorHex = "#D97706"),
        CategoryEntity(nameAr = "مصاريف شخصية أخرى", type = "EXPENSE", iconName = "more_horiz", colorHex = "#64748B"),

        // Personal Income Categories
        CategoryEntity(nameAr = "الراتب", type = "INCOME", iconName = "payments", colorHex = "#059669"),
        CategoryEntity(nameAr = "الدخل الإضافي", type = "INCOME", iconName = "add_card", colorHex = "#0D9488"),
        CategoryEntity(nameAr = "العمل الحر", type = "INCOME", iconName = "laptop", colorHex = "#0284C7"),
        CategoryEntity(nameAr = "الهدايا", type = "INCOME", iconName = "card_giftcard", colorHex = "#DB2777"),
        CategoryEntity(nameAr = "استرداد الأموال", type = "INCOME", iconName = "assignment_return", colorHex = "#65A30D"),
        CategoryEntity(nameAr = "مصادر دخل أخرى", type = "INCOME", iconName = "account_balance_wallet", colorHex = "#475569")
    )
}
