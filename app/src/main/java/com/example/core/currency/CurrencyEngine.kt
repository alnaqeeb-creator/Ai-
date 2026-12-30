package com.example.core.currency

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object CurrencyEngine {

    /**
     * Converts an amount from its original currency into the base reporting currency
     * using the snapshot exchange rate saved with the transaction/debt.
     */
    fun convertToBase(
        amount: BigDecimal,
        rateToBase: BigDecimal
    ): BigDecimal {
        return amount.multiply(rateToBase).setScale(2, RoundingMode.HALF_UP)
    }

    /**
     * Sums amounts grouped strictly by their currency code.
     * Never mixes different currencies without explicit conversion.
     */
    fun sumByCurrency(items: List<Pair<String, BigDecimal>>): Map<String, BigDecimal> {
        val result = linkedMapOf<String, BigDecimal>()
        for ((code, amount) in items) {
            val current = result[code] ?: BigDecimal.ZERO
            result[code] = current.add(amount)
        }
        return result
    }

    /**
     * Safely parses user-entered decimal strings (handles Arabic-Indic digits too).
     */
    fun parseAmount(raw: String): BigDecimal? {
        val normalized = raw
            .trim()
            .replace(",", "")
            .replace("،", "")
            .replace(" ", "")
            .map { ch ->
                when (ch) {
                    in '٠'..'٩' -> ('0' + (ch - '٠'))
                    in '۰'..'۹' -> ('0' + (ch - '۰'))
                    '٫' -> '.'
                    else -> ch
                }
            }
            .joinToString("")
        return try {
            val bd = BigDecimal(normalized)
            if (bd.scale() > 4) bd.setScale(4, RoundingMode.HALF_UP) else bd
        } catch (_: Exception) {
            null
        }
    }

    fun formatAmount(amount: BigDecimal, symbolOrCode: String = ""): String {
        val symbols = DecimalFormatSymbols(Locale.US)
        val df = DecimalFormat("#,##0.##", symbols)
        val formatted = df.format(amount)
        return if (symbolOrCode.isBlank()) formatted else "$formatted $symbolOrCode"
    }

    fun formatSignedAmount(amount: BigDecimal, symbolOrCode: String, isPositive: Boolean): String {
        val sign = if (isPositive) "+" else "-"
        return "$sign${formatAmount(amount.abs(), symbolOrCode)}"
    }

    fun currentMonthYear(): String {
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
        return sdf.format(Date())
    }

    fun monthBounds(monthYear: String): Pair<Long, Long> {
        val parts = monthYear.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: (Calendar.getInstance().get(Calendar.MONTH) + 1)) - 1
        val start = Calendar.getInstance().apply {
            set(year, month, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = Calendar.getInstance().apply {
            set(year, month, start.getActualMaximum(Calendar.DAY_OF_MONTH), 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return start.timeInMillis to end.timeInMillis
    }

    fun dayBounds(offsetDays: Int = 0): Pair<Long, Long> {
        val start = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, offsetDays)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, offsetDays)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return start.timeInMillis to end.timeInMillis
    }

    fun weekBounds(): Pair<Long, Long> {
        val end = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        val start = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -6)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return start.timeInMillis to end.timeInMillis
    }

    fun yearBounds(yearOffset: Int = 0): Pair<Long, Long> {
        val year = Calendar.getInstance().get(Calendar.YEAR) + yearOffset
        val start = Calendar.getInstance().apply {
            set(year, Calendar.JANUARY, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = Calendar.getInstance().apply {
            set(year, Calendar.DECEMBER, 31, 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return start.timeInMillis to end.timeInMillis
    }

    fun previousMonthYear(monthYear: String = currentMonthYear()): String {
        val parts = monthYear.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: (Calendar.getInstance().get(Calendar.MONTH) + 1)) - 1
        val cal = Calendar.getInstance().apply { set(year, month, 1) }
        cal.add(Calendar.MONTH, -1)
        return SimpleDateFormat("yyyy-MM", Locale.US).format(cal.time)
    }

    fun formatDateArabic(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale("ar"))
        return sdf.format(Date(millis))
    }

    fun formatDateTimeArabic(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale("ar"))
        return sdf.format(Date(millis))
    }

    fun formatShortMonthArabic(monthYear: String): String {
        val parts = monthYear.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return monthYear
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: return monthYear) - 1
        val cal = Calendar.getInstance().apply { set(year, month, 1) }
        return SimpleDateFormat("MMMM yyyy", Locale("ar")).format(cal.time)
    }
}
