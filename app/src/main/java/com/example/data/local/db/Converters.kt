package com.example.data.local.db

import androidx.room.TypeConverter
import com.example.core.model.AccountType
import com.example.core.model.AssetType
import com.example.core.model.CategoryKind
import com.example.core.model.DebtDirection
import com.example.core.model.DebtStatus
import com.example.core.model.PulsaSource
import com.example.core.model.RepeatRule
import com.example.core.model.SchedulePriority
import com.example.core.model.TransactionType
import com.example.core.model.TransferLabel

class Converters {
    @TypeConverter fun fromAccountType(value: AccountType): String = value.name
    @TypeConverter fun toAccountType(value: String): AccountType = AccountType.valueOf(value)

    @TypeConverter fun fromCategoryKind(value: CategoryKind): String = value.name
    @TypeConverter fun toCategoryKind(value: String): CategoryKind = CategoryKind.valueOf(value)

    @TypeConverter fun fromTransactionType(value: TransactionType): String = value.name
    @TypeConverter fun toTransactionType(value: String): TransactionType = TransactionType.valueOf(value)

    @TypeConverter fun fromTransferLabel(value: TransferLabel): String = value.name
    @TypeConverter fun toTransferLabel(value: String): TransferLabel = TransferLabel.valueOf(value)

    @TypeConverter fun fromDebtDirection(value: DebtDirection): String = value.name
    @TypeConverter fun toDebtDirection(value: String): DebtDirection = DebtDirection.valueOf(value)

    @TypeConverter fun fromDebtStatus(value: DebtStatus): String = value.name
    @TypeConverter fun toDebtStatus(value: String): DebtStatus = DebtStatus.valueOf(value)

    @TypeConverter fun fromAssetType(value: AssetType): String = value.name
    @TypeConverter fun toAssetType(value: String): AssetType = AssetType.valueOf(value)

    @TypeConverter fun fromPulsaSource(value: PulsaSource): String = value.name
    @TypeConverter fun toPulsaSource(value: String): PulsaSource = PulsaSource.valueOf(value)

    @TypeConverter fun fromSchedulePriority(value: SchedulePriority): String = value.name
    @TypeConverter fun toSchedulePriority(value: String): SchedulePriority = SchedulePriority.valueOf(value)

    @TypeConverter fun fromRepeatRule(value: RepeatRule): String = value.name
    @TypeConverter fun toRepeatRule(value: String): RepeatRule = RepeatRule.valueOf(value)
}
