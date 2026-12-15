package com.gastosph.app.domain.usecase

import com.gastosph.app.core.money.MoneyParseError
import com.gastosph.app.core.money.MoneyParseResult
import com.gastosph.app.core.money.MoneyParser
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.domain.model.CategoryKind
import com.gastosph.app.domain.model.Receipt
import com.gastosph.app.domain.model.ReceiptQuantity
import com.gastosph.app.domain.repository.CategoryRepository
import com.gastosph.app.domain.repository.NewReceiptItemInput
import com.gastosph.app.domain.repository.ReceiptRepository
import com.gastosph.app.domain.repository.WalletRepository
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.time.LocalDate
import javax.inject.Inject

data class ReviewedReceiptItemInput(
    val itemName: String,
    val quantityText: String,
    val unitPriceText: String,
)

class ObserveReceiptForTransactionUseCase @Inject constructor(
    private val receiptRepository: ReceiptRepository,
) {
    operator fun invoke(transactionId: Long): Flow<Receipt?> =
        receiptRepository.observeReceiptForTransaction(transactionId)
}

/**
 * Validates user-reviewed receipt fields and saves **one** expense transaction +
 * **one** receipt record + descriptive receipt items atomically (spec §11.3, FR-RCP-005..012).
 */
class SaveReviewedReceiptUseCase @Inject constructor(
    private val receiptRepository: ReceiptRepository,
    private val walletRepository: WalletRepository,
    private val categoryRepository: CategoryRepository,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(
        walletId: Long?,
        categoryId: Long?,
        storeName: String,
        purchaseDate: LocalDate,
        totalAmountInput: String,
        description: String?,
        items: List<ReviewedReceiptItemInput>,
        stagingImageFile: File?,
    ): DomainResult<Long> {
        if (walletId == null) {
            return DomainResult.Failure("Select a wallet before saving the receipt.")
        }
        val wallet = walletRepository.getWalletById(walletId)
            ?: return DomainResult.Failure("Selected wallet was not found.")
        if (wallet.isArchived) {
            return DomainResult.Failure("Cannot record a receipt against an archived wallet.")
        }

        if (categoryId != null) {
            val category = categoryRepository.getCategoryById(categoryId)
                ?: return DomainResult.Failure("Selected category was not found.")
            if (category.kind != CategoryKind.EXPENSE) {
                return DomainResult.Failure("Receipt expenses must use an Expense category.")
            }
        }

        val parsedTotal = when (
            val parsed = MoneyParser.parse(totalAmountInput, wallet.currency, requirePositive = true)
        ) {
            is MoneyParseResult.Success -> parsed.money
            is MoneyParseResult.Failure -> return DomainResult.Failure(
                when (parsed.reason) {
                    MoneyParseError.BLANK -> "Receipt total amount is required."
                    MoneyParseError.MUST_BE_POSITIVE -> "Receipt total must be greater than zero."
                    MoneyParseError.TOO_MANY_DECIMALS ->
                        "At most ${wallet.currency.fractionDigits} decimal places allowed for ${wallet.currency.code}."
                    MoneyParseError.OUT_OF_RANGE -> "Receipt total is out of supported range."
                    MoneyParseError.INVALID_FORMAT -> "Enter a valid numeric receipt total."
                },
            )
        }

        val validatedItems = mutableListOf<NewReceiptItemInput>()
        items.forEachIndexed { index, rawItem ->
            val rowNum = index + 1
            val trimmedName = rawItem.itemName.trim()
            if (trimmedName.isEmpty()) {
                return DomainResult.Failure("Item #$rowNum needs an item name (or remove the blank row).")
            }
            val qty = ReceiptQuantity.parseOrNull(rawItem.quantityText)
                ?: return DomainResult.Failure("Item #$rowNum has an invalid quantity (use a positive number up to 3 decimals).")
            val unitPrice = when (
                val parsed = MoneyParser.parse(rawItem.unitPriceText, wallet.currency, requirePositive = true)
            ) {
                is MoneyParseResult.Success -> parsed.money
                is MoneyParseResult.Failure -> return DomainResult.Failure(
                    "Item #$rowNum has an invalid unit price for ${wallet.currency.code}.",
                )
            }
            validatedItems += NewReceiptItemInput(
                itemName = trimmedName,
                quantity = qty,
                unitPriceMinor = unitPrice.amountMinor,
            )
        }

        val cleanStore = storeName.trim().takeIf { it.isNotEmpty() }
        val cleanDescription = description?.trim()?.takeIf { it.isNotEmpty() } ?: cleanStore
        val occurredAt = purchaseDate
            .atTime(12, 0)
            .atZone(clockProvider.zoneId)
            .toInstant()
            .toEpochMilli()
        val now = clockProvider.nowEpochMillis()

        val txnId = receiptRepository.saveExpenseWithReceiptAtomically(
            walletId = wallet.id,
            categoryId = categoryId,
            totalAmountMinor = parsedTotal.amountMinor,
            currency = wallet.currency,
            description = cleanDescription,
            occurredAtEpochMillis = occurredAt,
            storeName = cleanStore,
            purchaseDate = purchaseDate,
            stagingImageFile = stagingImageFile,
            items = validatedItems,
            timestampMillis = now,
        )
        return DomainResult.Success(txnId)
    }
}
