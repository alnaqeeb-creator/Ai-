package com.example.core.database

import androidx.room.TypeConverter
import java.math.BigDecimal

class Converters {
    @TypeConverter
    fun fromBigDecimal(value: BigDecimal?): String? = value?.toPlainString()

    @TypeConverter
    fun toBigDecimal(value: String?): BigDecimal? = value?.let {
        try {
            BigDecimal(it)
        } catch (_: NumberFormatException) {
            BigDecimal.ZERO
        }
    }
}
