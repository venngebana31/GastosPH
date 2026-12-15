package com.gastosph.app.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.gastosph.app.core.designsystem.icon.GastosIcons
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.core.money.MoneyFormatter

/** Semantic visual tone for monetary text. */
enum class MoneyTone {
    NEUTRAL,
    INCOME,
    EXPENSE,
}

/**
 * Displays an exact [Money] value formatted with its ISO currency code and tabular numerals
 * (spec §4.1, FR-REP-008).
 */
@Composable
fun GastosMoneyText(
    money: Money,
    modifier: Modifier = Modifier,
    tone: MoneyTone = MoneyTone.NEUTRAL,
    showExplicitSign: Boolean = false,
    style: TextStyle = GastosTheme.textStyles.amountRow,
) {
    val color = when (tone) {
        MoneyTone.NEUTRAL -> MaterialTheme.colorScheme.onSurface
        MoneyTone.INCOME -> GastosTheme.colors.income
        MoneyTone.EXPENSE -> GastosTheme.colors.expense
    }
    val formatted = MoneyFormatter.formatWithCode(money.abs())
    val prefix = when {
        money.isNegative -> "-"
        showExplicitSign && tone == MoneyTone.INCOME && money.isPositive -> "+"
        showExplicitSign && tone == MoneyTone.EXPENSE && money.isPositive -> "-"
        else -> ""
    }
    Text(
        text = "$prefix$formatted",
        modifier = modifier,
        style = style,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * Reusable transaction list item with accessible touch height, category outline badge,
 * wallet/date metadata, optional receipt badge, and right-aligned currency amount
 * (spec §13.2).
 */
@Composable
fun GastosTransactionRow(
    title: String,
    subtitle: String,
    amount: Money,
    isIncome: Boolean,
    modifier: Modifier = Modifier,
    categoryIcon: ImageVector = if (isIncome) GastosIcons.IncomeArrow else GastosIcons.ExpenseArrow,
    hasReceipt: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val spacing = GastosTheme.spacing
    val extended = GastosTheme.colors
    val badgeBg = if (isIncome) extended.incomeContainer else extended.expenseContainer
    val badgeTint = if (isIncome) extended.income else extended.expense

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = spacing.md, vertical = spacing.smd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(badgeBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = categoryIcon,
                contentDescription = null,
                modifier = Modifier.size(GastosTheme.iconSize.sm),
                tint = badgeTint,
            )
        }

        Spacer(modifier = Modifier.width(spacing.smd))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (hasReceipt) {
                    Icon(
                        imageVector = GastosIcons.Receipt,
                        contentDescription = "Has receipt",
                        modifier = Modifier.size(GastosTheme.iconSize.xs),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.width(spacing.sm))

        GastosMoneyText(
            money = amount,
            tone = if (isIncome) MoneyTone.INCOME else MoneyTone.EXPENSE,
            showExplicitSign = true,
            style = GastosTheme.textStyles.amountRow,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFFDF7)
@Composable
private fun TransactionRowPreview() {
    GastosTheme {
        Column {
            GastosTransactionRow(
                title = "Groceries — Local Market",
                subtitle = "Cash Wallet • Dec 15",
                amount = Money(35_000L, CurrencyCode.PHP),
                isIncome = false,
                hasReceipt = true,
            )
            GastosDivider()
            GastosTransactionRow(
                title = "Monthly Salary",
                subtitle = "BPI Bank • Dec 15",
                amount = Money(250_000L, CurrencyCode.PHP),
                isIncome = true,
            )
        }
    }
}
