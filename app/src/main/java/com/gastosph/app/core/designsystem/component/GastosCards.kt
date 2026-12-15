package com.gastosph.app.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.gastosph.app.core.designsystem.icon.GastosIcons
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.core.money.MoneyFormatter

/** Thin subtle hairline divider shared across cards and lists (spec §13.1). */
@Composable
fun GastosDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = GastosTheme.colors.divider,
    )
}

/** Warm-ivory rounded card with subtle border and generous internal padding (spec §13.1, §13.2). */
@Composable
fun GastosCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    val colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    )
    val border = BorderStroke(1.dp, GastosTheme.colors.divider)

    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            colors = colors,
            border = border,
            elevation = CardDefaults.cardElevation(defaultElevation = GastosTheme.elevation.none),
        ) {
            Column(
                modifier = Modifier.padding(GastosTheme.spacing.md),
                content = content,
            )
        }
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            colors = colors,
            border = border,
            elevation = CardDefaults.cardElevation(defaultElevation = GastosTheme.elevation.none),
        ) {
            Column(
                modifier = Modifier.padding(GastosTheme.spacing.md),
                content = content,
            )
        }
    }
}

/**
 * Editorial deep forest-green financial summary panel displaying a single-currency total,
 * reporting period label, and optional income/expense breakdown (spec §13.1, FR-DASH-002,
 * FR-DASH-007, FR-REP-008).
 *
 * Accepts [Money] values in one currency so unlike currencies are never summed.
 */
@Composable
fun GastosHeroSummaryCard(
    title: String,
    periodLabel: String,
    primaryAmount: Money,
    modifier: Modifier = Modifier,
    incomeTotal: Money? = null,
    expenseTotal: Money? = null,
    incomeLabel: String = "Income",
    expenseLabel: String = "Expenses",
) {
    val extended = GastosTheme.colors
    val spacing = GastosTheme.spacing

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = extended.heroSurface,
        contentColor = extended.onHeroSurface,
        tonalElevation = GastosTheme.elevation.none,
    ) {
        Column(modifier = Modifier.padding(spacing.lg)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = extended.onHeroMuted,
                )
                Box(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .background(extended.heroSurfaceDeep)
                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                ) {
                    Text(
                        text = periodLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.onHeroMuted,
                    )
                }
            }

            Spacer(modifier = Modifier.height(spacing.smd))

            Text(
                text = MoneyFormatter.formatWithCode(primaryAmount),
                style = GastosTheme.textStyles.amountHero,
                color = extended.onHeroSurface,
            )

            if (incomeTotal != null || expenseTotal != null) {
                Spacer(modifier = Modifier.height(spacing.md))
                HorizontalDivider(thickness = 1.dp, color = extended.heroDivider)
                Spacer(modifier = Modifier.height(spacing.md))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    if (incomeTotal != null) {
                        HeroMetricItem(
                            label = incomeLabel,
                            amount = incomeTotal,
                            isIncome = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (expenseTotal != null) {
                        HeroMetricItem(
                            label = expenseLabel,
                            amount = expenseTotal,
                            isIncome = false,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricItem(
    label: String,
    amount: Money,
    isIncome: Boolean,
    modifier: Modifier = Modifier,
) {
    val extended = GastosTheme.colors
    val spacing = GastosTheme.spacing
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Icon(
                imageVector = if (isIncome) GastosIcons.IncomeArrow else GastosIcons.ExpenseArrow,
                contentDescription = null,
                modifier = Modifier.size(GastosTheme.iconSize.xs),
                tint = MaterialTheme.colorScheme.secondary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = extended.onHeroMuted,
            )
        }
        Text(
            text = MoneyFormatter.formatWithCode(amount),
            style = GastosTheme.textStyles.amountRow,
            color = extended.onHeroSurface,
        )
    }
}

/** Section header with serif heading and optional right-aligned action link. */
@Composable
fun GastosSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (actionLabel != null && onActionClick != null) {
            TextButton(onClick = onActionClick) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF8F4EA)
@Composable
private fun HeroSummaryCardPreview() {
    GastosTheme {
        GastosHeroSummaryCard(
            title = "Net Balance",
            periodLabel = "Dec 2026",
            primaryAmount = Money(425_050L, CurrencyCode.PHP),
            incomeTotal = Money(650_000L, CurrencyCode.PHP),
            expenseTotal = Money(224_950L, CurrencyCode.PHP),
            modifier = Modifier.padding(16.dp),
        )
    }
}
