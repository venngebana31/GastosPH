package com.gastosph.app.presentation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.domain.model.ReceiptField
import com.gastosph.app.domain.model.Wallet
import com.gastosph.app.domain.model.WalletKind
import com.gastosph.app.presentation.receipts.EditableReceiptItem
import com.gastosph.app.presentation.receipts.ReceiptReviewContent
import com.gastosph.app.presentation.receipts.ReceiptScannerStep
import com.gastosph.app.presentation.receipts.ReceiptScannerUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class ReceiptReviewUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun receiptReviewShowsWarningsAndAllowsAddingAndRemovingItems() {
        var added = false
        var removedUid: Long? = null
        val php = CurrencyCode.PHP
        val state = ReceiptScannerUiState(
            step = ReceiptScannerStep.REVIEW,
            wallets = listOf(
                Wallet(1L, "Cash", WalletKind.CASH, php, Money.zero(php), Money(100_000L, php), null, false, 0L, 0L),
            ),
            selectedWalletId = 1L,
            storeName = "Manila Grocer",
            purchaseDate = LocalDate.of(2026, 12, 15),
            totalAmountInput = "150.00",
            items = listOf(
                EditableReceiptItem(uid = 10L, itemName = "Milk", quantityText = "1", unitPriceText = "150.00"),
            ),
            uncertainFields = setOf(ReceiptField.PURCHASE_DATE),
            ocrWarnings = listOf("Date format may be ambiguous; please verify."),
        )

        composeRule.setContent {
            GastosTheme {
                ReceiptReviewContent(
                    state = state,
                    onRetakeClick = {},
                    onSelectWallet = {},
                    onSelectCategory = {},
                    onStoreNameChange = {},
                    onPurchaseDateChange = {},
                    onTotalAmountChange = {},
                    onDescriptionChange = {},
                    onAddItemClick = { added = true },
                    onUpdateItem = { _, _ -> },
                    onRemoveItem = { removedUid = it },
                    onSaveClick = {},
                )
            }
        }

        composeRule.onNodeWithText("Please verify extracted values").assertIsDisplayed()
        composeRule.onNodeWithText("Add item").performClick()
        assertTrue(added)

        composeRule.onNodeWithContentDescription("Remove item 1").performClick()
        assertEquals(10L, removedUid)
    }
}
