package com.gastosph.app.data.local.relation

import androidx.room.Embedded
import androidx.room.Relation
import com.gastosph.app.data.local.entity.ReceiptEntity
import com.gastosph.app.data.local.entity.ReceiptItemEntity
import com.gastosph.app.data.local.entity.RecurringOccurrenceEntity
import com.gastosph.app.data.local.entity.RecurringScheduleEntity
import com.gastosph.app.data.local.entity.SavingsContributionEntity
import com.gastosph.app.data.local.entity.SavingsGoalEntity
import com.gastosph.app.data.local.entity.TransactionEntity
import com.gastosph.app.data.local.entity.WalletEntity

/** Receipt paired with its descriptive line items (never independent wallet expenses). */
data class ReceiptWithItems(
    @Embedded val receipt: ReceiptEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "receipt_id",
    )
    val items: List<ReceiptItemEntity>,
)

/** Transaction paired with its optional 1-to-1 receipt and receipt items. */
data class TransactionWithReceipt(
    @Embedded val transaction: TransactionEntity,
    @Relation(
        entity = ReceiptEntity::class,
        parentColumn = "id",
        entityColumn = "transaction_id",
    )
    val receiptWithItems: ReceiptWithItems?,
)

/** Wallet paired with its SQL-computed active balance in minor units (§24.1). */
data class WalletWithBalance(
    @Embedded val wallet: WalletEntity,
    val balanceMinor: Long,
)

/** Savings goal paired with its SQL-computed contribution sum (§24.3). */
data class SavingsGoalWithTotal(
    @Embedded val goal: SavingsGoalEntity,
    val savedAmountMinor: Long,
)

/** Savings goal paired with its full contribution history. */
data class SavingsGoalWithContributions(
    @Embedded val goal: SavingsGoalEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "goal_id",
    )
    val contributions: List<SavingsContributionEntity>,
)

/** Recurring schedule paired with its historical and pending occurrences. */
data class RecurringScheduleWithOccurrences(
    @Embedded val schedule: RecurringScheduleEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "schedule_id",
    )
    val occurrences: List<RecurringOccurrenceEntity>,
)
