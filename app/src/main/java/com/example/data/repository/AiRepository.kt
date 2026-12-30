package com.example.data.repository

import android.util.Log
import com.example.core.currency.CurrencyEngine
import com.example.core.database.CategoryDao
import com.example.core.database.CurrencyDao
import com.example.core.database.TransactionDao
import com.example.data.model.AiParsedCommand
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.math.BigDecimal

private const val TAG = "AiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class AiRepository(
    private val transactionRepo: TransactionRepository,
    private val debtRepo: DebtRepository,
    private val categoryDao: CategoryDao,
    private val currencyDao: CurrencyDao,
    private val transactionDao: TransactionDao
) {
    private val commandSchema = Schema.obj(
        properties = mapOf(
            "intent" to Schema.enumeration(
                values = listOf(
                    "RECORD_EXPENSE",
                    "RECORD_INCOME",
                    "RECORD_DEBT_LENT",
                    "RECORD_DEBT_BORROWED",
                    "RECORD_DEBT_PAYMENT",
                    "RECORD_DEBT_COLLECTED",
                    "ANALYTICS_QUERY",
                    "CHAT_ADVICE"
                ),
                description = "نوع الأمر المالي المستخرج من كلام المستخدم"
            ),
            "amount" to Schema.double(
                description = "المبلغ الرقمي المستخرج (مثال: 20 ألف = 20000، 150 ألف = 150000)",
                nullable = true
            ),
            "currencyCode" to Schema.string(
                description = "رمز العملة: YER أو SAR أو USD (الافتراضي YER إذا قال ريال دون تحديد)"
            ),
            "categoryNameAr" to Schema.string(
                description = "اسم التصنيف العربي الأقرب إن وجد",
                nullable = true
            ),
            "personName" to Schema.string(
                description = "اسم الشخص في الديون أو السداد إن وجد",
                nullable = true
            ),
            "dateOffsetDays" to Schema.integer(
                description = "0 لليوم، -1 لأمس، -2 قبل يومين"
            ),
            "description" to Schema.string(
                description = "وصف مختصر وواضح للعملية بالعربية"
            ),
            "analyticsQueryType" to Schema.enumeration(
                values = listOf(
                    "TODAY_SUMMARY",
                    "THIS_WEEK_EXPENSE",
                    "THIS_MONTH_EXPENSE",
                    "TOTAL_DEBTS",
                    "TOP_CATEGORY_MONTH",
                    "COMPARE_MONTHS",
                    "FULL_OVERVIEW",
                    "NONE"
                ),
                description = "نوع السؤال المالي عند اختيار ANALYTICS_QUERY"
            ),
            "replyMessage" to Schema.string(
                description = "رسالة عربية مختصرة وودودة توضح ما فهمته أو تطلب التوضيح"
            )
        ),
        optionalProperties = listOf("amount", "categoryNameAr", "personName")
    )

    private val systemPrompt = content {
        text(
            """
            أنت المحاسب الشخصي الذكي داخل تطبيق "المحاسب الذكي – Smart Daftar".
            دورك تحليل الجمل العربية الطبيعية المتعلقة بالمحاسبة الشخصية فقط (المصاريف، الإيرادات، الديون الشخصية، والسداد).
            لا توجد وظائف تجارية أو مخازن أو مبيعات أو موردين.
            
            قواعد دقيقة لاستخراج البيانات:
            - "ألف" = 1000، "ألفين" = 2000، "آلاف" = مضاعفات 1000، "نص مليون" = 500000.
            - إذا قال المستخدم "ريال" دون تحديد سعودي أو يمني، استخدم "YER" كافتراضي.
            - "سعودي" / "ر.س" = "SAR"، "دولار" / "$" = "USD"، "يمني" / "ر.ي" = "YER".
            - "صرفت" / "دفعت" / "اشتريت" (طعام، مواصلات، دواء، ملابس...) = RECORD_EXPENSE.
            - "استلمت راتبي" / "قبضت" / "دخلني" / "هدية" = RECORD_INCOME.
            - "أقرضت فلان" / "سلفت فلان" / "عطيت فلان دين" = RECORD_DEBT_LENT.
            - "استلفت من فلان" / "اقترضت من فلان" / "عليّ لفلان" = RECORD_DEBT_BORROWED.
            - "سددت لفلان" / "رجعت لفلان" / "دفعت لفلان من الدين" = RECORD_DEBT_PAYMENT.
            - "سدد لي فلان" / "رجع لي فلان" / "حصلت من فلان" = RECORD_DEBT_COLLECTED.
            - الأسئلة عن المصاريف، الإيرادات، الديون، المقارنة، أكثر تصنيف = ANALYTICS_QUERY.
            - لا تخترع أي أرقام مالية غير موجودة في كلام المستخدم.
            - التصنيفات المتاحة للمصاريف: الطعام والشراب، المواصلات، الصحة والأدوية، الملابس، الاتصالات والإنترنت، السكن والإيجار، التعليم، الترفيه، المصاريف العائلية، مصاريف شخصية أخرى.
            - التصنيفات المتاحة للإيرادات: الراتب، الدخل الإضافي، العمل الحر، الهدايا، استرداد الأموال، مصادر دخل أخرى.
            """.trimIndent()
        )
    }

    private val adviceSystemPrompt = content {
        text(
            """
            أنت مستشار ومحاسب مالي شخصي عربي دقيق ومحترف.
            سأعطيك أرقاماً حقيقية محسوبة مباشرة من قاعدة بيانات المستخدم المحلية.
            ممنوع منعاً باتاً اختراع أو تخمين أي أرقام أو عمليات غير موجودة في البيانات المرفقة.
            قدم إجابة عربية واضحة، مختصرة، ومنظمة في نقاط عند الحاجة مع نصيحة عملية واحدة مبنية فقط على هذه الأرقام.
            """.trimIndent()
        )
    }

    private fun createParserModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = commandSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private fun createAdviceModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = adviceSystemPrompt,
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryParserModel by lazy {
        createParserModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }
    private val fallbackParserModel by lazy {
        createParserModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val primaryAdviceModel by lazy {
        createAdviceModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }
    private val fallbackAdviceModel by lazy {
        createAdviceModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    /**
     * Parses a natural Arabic command using Gemini via Firebase AI Logic and,
     * for analytics queries, computes real numbers strictly from Room DB.
     */
    suspend fun analyzeCommand(userText: String): AiParsedCommand {
        val currencies = currencyDao.getAllCurrenciesOnce().map { it.code }.joinToString(", ")
        val categories = categoryDao.getAllOnce().joinToString("، ") { "${it.nameAr} (${it.type})" }
        val prompt = """
            كلام المستخدم: "$userText"
            العملات المتوفرة في التطبيق: $currencies
            التصنيفات المتوفرة: $categories
        """.trimIndent()

        val rawJson = runWithFallback(primaryParserModel, fallbackParserModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("لم يرجع المساعد الذكي أي استجابة، حاول مرة أخرى.")
        }

        val json = JSONObject(rawJson)
        val intent = json.optString("intent", "CHAT_ADVICE")
        val amount = if (json.isNull("amount")) null else {
            val d = json.optDouble("amount", Double.NaN)
            if (d.isNaN() || d <= 0.0) null else BigDecimal.valueOf(d).stripTrailingZeros()
        }
        val currencyCode = json.optString("currencyCode", "YER").uppercase()
        val categoryNameAr = if (json.isNull("categoryNameAr")) null else json.optString("categoryNameAr").ifBlank { null }
        val personName = if (json.isNull("personName")) null else json.optString("personName").ifBlank { null }
        val dateOffsetDays = json.optInt("dateOffsetDays", 0)
        val description = json.optString("description", userText.take(60))
        val analyticsQueryType = json.optString("analyticsQueryType", "NONE")
        val baseReply = json.optString("replyMessage", "")

        val finalReply = if (intent == "ANALYTICS_QUERY" || intent == "CHAT_ADVICE") {
            val groundedData = buildRealDatabaseSnapshot(analyticsQueryType)
            try {
                runWithFallback(primaryAdviceModel, fallbackAdviceModel) { model ->
                    val sb = StringBuilder()
                    model.generateContentStream(
                        "سؤال المستخدم: \"$userText\"\n\nالبيانات الحقيقية من قاعدة البيانات:\n$groundedData"
                    ).collect { chunk ->
                        sb.append(chunk.text.orEmpty())
                    }
                    sb.toString().ifBlank { groundedData }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Advice wording step failed, returning exact DB numbers", e)
                groundedData
            }
        } else {
            baseReply
        }

        return AiParsedCommand(
            intent = intent,
            amount = amount,
            currencyCode = currencyCode,
            categoryNameAr = categoryNameAr,
            personName = personName,
            dateOffsetDays = dateOffsetDays,
            description = description,
            analyticsQueryType = analyticsQueryType,
            replyMessage = finalReply
        )
    }

    /**
     * Executes a user-confirmed AI command safely against Room DB with duplicate protection.
     */
    suspend fun executeConfirmedCommand(cmd: AiParsedCommand): Result<String> = runCatching {
        val amount = cmd.amount
            ?: throw IllegalArgumentException("لم يتم تحديد مبلغ صالح للعملية")
        require(amount > BigDecimal.ZERO) { "المبلغ يجب أن يكون أكبر من صفر" }

        val validCurrency = currencyDao.getCurrencyByCode(cmd.currencyCode)?.code
            ?: currencyDao.getBaseCurrency()?.code ?: "YER"

        val timestamp = System.currentTimeMillis() + (cmd.dateOffsetDays * 24L * 60L * 60L * 1000L)

        when (cmd.intent) {
            "RECORD_EXPENSE" -> {
                val cat = cmd.categoryNameAr?.let { categoryDao.findByNameAndType(it, "EXPENSE") }
                    ?: categoryDao.getCategoriesByType("EXPENSE").first().last()
                transactionRepo.addTransaction(
                    type = "EXPENSE",
                    amount = amount,
                    currencyCode = validCurrency,
                    categoryId = cat.id,
                    description = cmd.description.ifBlank { cat.nameAr },
                    timestamp = timestamp,
                    createdViaAi = true
                ).getOrThrow()
                "تم تسجيل مصروف ${CurrencyEngine.formatAmount(amount, validCurrency)} ضمن تصنيف (${cat.nameAr})"
            }

            "RECORD_INCOME" -> {
                val cat = cmd.categoryNameAr?.let { categoryDao.findByNameAndType(it, "INCOME") }
                    ?: categoryDao.getCategoriesByType("INCOME").first().first()
                transactionRepo.addTransaction(
                    type = "INCOME",
                    amount = amount,
                    currencyCode = validCurrency,
                    categoryId = cat.id,
                    description = cmd.description.ifBlank { cat.nameAr },
                    timestamp = timestamp,
                    createdViaAi = true
                ).getOrThrow()
                "تم تسجيل إيراد ${CurrencyEngine.formatAmount(amount, validCurrency)} ضمن تصنيف (${cat.nameAr})"
            }

            "RECORD_DEBT_LENT" -> {
                val personName = cmd.personName?.takeIf { it.isNotBlank() }
                    ?: throw IllegalArgumentException("لم يتم تحديد اسم الشخص")
                val personId = debtRepo.getOrCreatePerson(personName)
                debtRepo.addDebt(
                    personId = personId,
                    direction = "LENT",
                    amount = amount,
                    currencyCode = validCurrency,
                    date = timestamp,
                    notes = cmd.description.ifBlank { "مسجل عبر المساعد الذكي" }
                ).getOrThrow()
                "تم تسجيل دين مستحق لك على ($personName) بمبلغ ${CurrencyEngine.formatAmount(amount, validCurrency)}"
            }

            "RECORD_DEBT_BORROWED" -> {
                val personName = cmd.personName?.takeIf { it.isNotBlank() }
                    ?: throw IllegalArgumentException("لم يتم تحديد اسم الشخص")
                val personId = debtRepo.getOrCreatePerson(personName)
                debtRepo.addDebt(
                    personId = personId,
                    direction = "BORROWED",
                    amount = amount,
                    currencyCode = validCurrency,
                    date = timestamp,
                    notes = cmd.description.ifBlank { "مسجل عبر المساعد الذكي" }
                ).getOrThrow()
                "تم تسجيل دين مستحق عليك لـ ($personName) بمبلغ ${CurrencyEngine.formatAmount(amount, validCurrency)}"
            }

            "RECORD_DEBT_PAYMENT" -> {
                val personName = cmd.personName?.takeIf { it.isNotBlank() }
                    ?: throw IllegalArgumentException("لم يتم تحديد اسم الشخص")
                val result = debtRepo.recordPaymentByPersonName(
                    personName = personName,
                    direction = "BORROWED",
                    amount = amount,
                    currencyCode = validCurrency
                ).getOrThrow()
                "تم تسجيل سداد بمبلغ ${CurrencyEngine.formatAmount(amount, validCurrency)}. $result"
            }

            "RECORD_DEBT_COLLECTED" -> {
                val personName = cmd.personName?.takeIf { it.isNotBlank() }
                    ?: throw IllegalArgumentException("لم يتم تحديد اسم الشخص")
                val result = debtRepo.recordPaymentByPersonName(
                    personName = personName,
                    direction = "LENT",
                    amount = amount,
                    currencyCode = validCurrency,
                    note = "تحصيل دين عبر المساعد الذكي"
                ).getOrThrow()
                "تم تسجيل تحصيل بمبلغ ${CurrencyEngine.formatAmount(amount, validCurrency)}. $result"
            }

            else -> throw IllegalStateException("نوع العملية غير مدعوم للحفظ")
        }
    }

    private suspend fun buildRealDatabaseSnapshot(queryType: String): String {
        val summary = transactionRepo.observeDashboardSummary().first()
        val sym = summary.baseCurrencySymbol
        val allCats = categoryDao.getAllOnce().associateBy { it.id }

        val sb = StringBuilder()
        sb.appendLine("العملة الأساسية للتقارير: ${summary.baseCurrencyCode} ($sym)")

        when (queryType) {
            "TODAY_SUMMARY" -> {
                sb.appendLine("دخل اليوم: ${CurrencyEngine.formatAmount(summary.todayIncomeInBase, sym)}")
                sb.appendLine("مصاريف اليوم: ${CurrencyEngine.formatAmount(summary.todayExpenseInBase, sym)}")
            }
            "THIS_WEEK_EXPENSE" -> {
                val (start, end) = CurrencyEngine.weekBounds()
                val weekExp = transactionDao.getTransactionsBetweenOnce(start, end)
                    .filter { it.type == "EXPENSE" }
                val byCur = CurrencyEngine.sumByCurrency(weekExp.map { it.currencyCode to it.amount })
                val totalBase = weekExp.fold(BigDecimal.ZERO) { acc, t ->
                    acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot))
                }
                sb.appendLine("مصاريف آخر 7 أيام (بالموحد): ${CurrencyEngine.formatAmount(totalBase, sym)}")
                if (byCur.isNotEmpty()) {
                    sb.appendLine("التفصيل حسب العملة:")
                    byCur.forEach { (code, v) -> sb.appendLine("- ${CurrencyEngine.formatAmount(v, code)}") }
                } else {
                    sb.appendLine("لا توجد مصاريف مسجلة في آخر 7 أيام.")
                }
            }
            "TOTAL_DEBTS" -> {
                sb.appendLine("إجمالي الديون المستحقة لك (بالموحد): ${CurrencyEngine.formatAmount(summary.totalReceivableInBase, sym)}")
                if (summary.lentReceivableByCurrency.isNotEmpty()) {
                    sb.appendLine("مستحقة لك حسب العملة: " + summary.lentReceivableByCurrency.entries.joinToString(" | ") { CurrencyEngine.formatAmount(it.value, it.key) })
                }
                sb.appendLine("إجمالي الديون المستحقة عليك (بالموحد): ${CurrencyEngine.formatAmount(summary.totalPayableInBase, sym)}")
                if (summary.borrowedPayableByCurrency.isNotEmpty()) {
                    sb.appendLine("مستحقة عليك حسب العملة: " + summary.borrowedPayableByCurrency.entries.joinToString(" | ") { CurrencyEngine.formatAmount(it.value, it.key) })
                }
                sb.appendLine("عدد الديون المتأخرة عن الاستحقاق: ${summary.overdueDebtsCount}")
            }
            "TOP_CATEGORY_MONTH", "THIS_MONTH_EXPENSE" -> {
                val (mStart, mEnd) = CurrencyEngine.monthBounds(CurrencyEngine.currentMonthYear())
                val monthExp = transactionDao.getTransactionsBetweenOnce(mStart, mEnd).filter { it.type == "EXPENSE" }
                val totalMonth = monthExp.fold(BigDecimal.ZERO) { acc, t ->
                    acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot))
                }
                sb.appendLine("إجمالي مصاريف هذا الشهر (بالموحد): ${CurrencyEngine.formatAmount(totalMonth, sym)}")
                val byCat = monthExp.groupBy { it.categoryId }
                    .mapValues { (_, list) ->
                        list.fold(BigDecimal.ZERO) { acc, t ->
                            acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot))
                        }
                    }
                    .entries.sortedByDescending { it.value }
                if (byCat.isEmpty()) {
                    sb.appendLine("لا توجد مصاريف مسجلة هذا الشهر.")
                } else {
                    sb.appendLine("أكثر التصنيفات إنفاقاً هذا الشهر:")
                    byCat.take(5).forEach { (catId, amt) ->
                        sb.appendLine("- ${allCats[catId]?.nameAr ?: "تصنيف"}: ${CurrencyEngine.formatAmount(amt, sym)}")
                    }
                }
            }
            "COMPARE_MONTHS" -> {
                val curMonth = CurrencyEngine.currentMonthYear()
                val prevMonth = CurrencyEngine.previousMonthYear(curMonth)
                val (cStart, cEnd) = CurrencyEngine.monthBounds(curMonth)
                val (pStart, pEnd) = CurrencyEngine.monthBounds(prevMonth)
                val curExp = transactionDao.getTransactionsBetweenOnce(cStart, cEnd).filter { it.type == "EXPENSE" }
                    .fold(BigDecimal.ZERO) { acc, t -> acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot)) }
                val prevExp = transactionDao.getTransactionsBetweenOnce(pStart, pEnd).filter { it.type == "EXPENSE" }
                    .fold(BigDecimal.ZERO) { acc, t -> acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot)) }
                sb.appendLine("مصاريف هذا الشهر (${CurrencyEngine.formatShortMonthArabic(curMonth)}): ${CurrencyEngine.formatAmount(curExp, sym)}")
                sb.appendLine("مصاريف الشهر الماضي (${CurrencyEngine.formatShortMonthArabic(prevMonth)}): ${CurrencyEngine.formatAmount(prevExp, sym)}")
                sb.appendLine("الفرق: ${CurrencyEngine.formatAmount(curExp.subtract(prevExp), sym)}")
            }
            else -> {
                sb.appendLine("إجمالي الدخل (الموحد): ${CurrencyEngine.formatAmount(summary.totalIncomeInBase, sym)}")
                sb.appendLine("إجمالي المصاريف (الموحد): ${CurrencyEngine.formatAmount(summary.totalExpenseInBase, sym)}")
                sb.appendLine("صافي التدفق المالي: ${CurrencyEngine.formatAmount(summary.netCashFlowInBase, sym)}")
                sb.appendLine("مصاريف هذا الشهر: ${CurrencyEngine.formatAmount(summary.monthExpenseInBase, sym)}")
                sb.appendLine("دخل هذا الشهر: ${CurrencyEngine.formatAmount(summary.monthIncomeInBase, sym)}")
                sb.appendLine("ديون مستحقة لي: ${CurrencyEngine.formatAmount(summary.totalReceivableInBase, sym)}")
                sb.appendLine("ديون مستحقة عليّ: ${CurrencyEngine.formatAmount(summary.totalPayableInBase, sym)}")
                sb.appendLine("ديون متأخرة: ${summary.overdueDebtsCount}")
            }
        }
        return sb.toString().trim()
    }
}
