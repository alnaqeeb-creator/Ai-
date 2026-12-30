package com.example

import com.example.core.currency.CurrencyEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class CurrencyEngineTest {

    @Test
    fun parseAmount_handlesArabicIndicDigitsAndSeparators() {
        assertEquals(BigDecimal("3000"), CurrencyEngine.parseAmount("٣٠٠٠"))
        assertEquals(BigDecimal("150000.5"), CurrencyEngine.parseAmount("150,000.5"))
        assertEquals(BigDecimal("20500.25"), CurrencyEngine.parseAmount("٢٠٥٠٠٫٢٥"))
        assertNull(CurrencyEngine.parseAmount("غير صالح"))
    }

    @Test
    fun convertToBase_usesExactBigDecimalArithmetic() {
        val usdAmount = BigDecimal("100")
        val rate = BigDecimal("530.50")
        assertEquals(BigDecimal("53050.00"), CurrencyEngine.convertToBase(usdAmount, rate))

        val small = BigDecimal("0.10")
        val smallRate = BigDecimal("3.00")
        assertEquals(BigDecimal("0.30"), CurrencyEngine.convertToBase(small, smallRate))
    }

    @Test
    fun sumByCurrency_keepsCurrenciesStrictlySeparate() {
        val items = listOf(
            "YER" to BigDecimal("3000"),
            "SAR" to BigDecimal("100"),
            "YER" to BigDecimal("2500"),
            "USD" to BigDecimal("50")
        )
        val result = CurrencyEngine.sumByCurrency(items)
        assertEquals(3, result.size)
        assertEquals(BigDecimal("5500"), result["YER"])
        assertEquals(BigDecimal("100"), result["SAR"])
        assertEquals(BigDecimal("50"), result["USD"])
    }

    @Test
    fun formatAmount_formatsWithThousandsSeparators() {
        assertEquals("150,000 ر.ي", CurrencyEngine.formatAmount(BigDecimal("150000"), "ر.ي"))
        assertEquals("+20,000 YER", CurrencyEngine.formatSignedAmount(BigDecimal("20000"), "YER", true))
        assertEquals("-3,500 SAR", CurrencyEngine.formatSignedAmount(BigDecimal("3500"), "SAR", false))
    }
}
