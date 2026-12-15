package com.gastosph.app.data.mapper

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.data.local.entity.ReceiptItemEntity
import com.gastosph.app.data.local.relation.ReceiptWithItems
import com.gastosph.app.domain.model.Receipt
import com.gastosph.app.domain.model.ReceiptItem
import com.gastosph.app.domain.model.ReceiptQuantity

fun ReceiptWithItems.toDomain(): Receipt {
    val currency = CurrencyCode.of(receipt.currencyCode)
    return Receipt(
        id = receipt.id,
        transactionId = receipt.transactionId,
        storeName = receipt.storeName,
        purchaseDate = receipt.purchaseDate,
        totalAmount = Money(receipt.totalAmountMinor, currency),
        imageRelativePath = receipt.imageRelativePath,
        items = items.map { it.toDomain(currency) },
    )
}

fun ReceiptItemEntity.toDomain(currency: CurrencyCode): ReceiptItem = ReceiptItem(
    id = id,
    receiptId = receiptId,
    itemName = itemName,
    quantity = ReceiptQuantity.parseOrNull(quantity) ?: ReceiptQuantity.ONE,
    unitPrice = Money(unitPriceMinor, currency),
)
