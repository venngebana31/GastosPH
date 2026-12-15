package com.gastosph.app.data.local.converter

import androidx.room.TypeConverter
import com.gastosph.app.core.time.DateTimeStrategy
import com.gastosph.app.data.local.entity.CategoryTransactionType
import com.gastosph.app.data.local.entity.RecurringOccurrenceStatus
import com.gastosph.app.data.local.entity.TransactionType
import com.gastosph.app.data.local.entity.WalletType
import java.time.LocalDate

/**
 * Explicit Room type converters for calendar dates and entity enums (spec §18.3, §21).
 */
class GastosTypeConverters {

    @TypeConverter
    fun fromLocalDate(value: LocalDate?): String? =
        value?.let(DateTimeStrategy::formatLocalDate)

    @TypeConverter
    fun toLocalDate(value: String?): LocalDate? =
        value?.let(DateTimeStrategy::parseLocalDate)

    @TypeConverter
    fun fromWalletType(value: WalletType): String = value.name

    @TypeConverter
    fun toWalletType(value: String): WalletType = WalletType.valueOf(value)

    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType = TransactionType.valueOf(value)

    @TypeConverter
    fun fromCategoryTransactionType(value: CategoryTransactionType): String = value.name

    @TypeConverter
    fun toCategoryTransactionType(value: String): CategoryTransactionType =
        CategoryTransactionType.valueOf(value)

    @TypeConverter
    fun fromRecurringOccurrenceStatus(value: RecurringOccurrenceStatus): String = value.name

    @TypeConverter
    fun toRecurringOccurrenceStatus(value: String): RecurringOccurrenceStatus =
        RecurringOccurrenceStatus.valueOf(value)
}
