package com.gastosph.app.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.core.money.MoneyFormatter
import java.math.BigDecimal
import java.math.RoundingMode

/** Visual severity for progress bars (e.g. normal, near budget limit, over budget). */
enum class ProgressStatus {
    NORMAL,
    WARNING,
    EXCEEDED,
}

/**
 * Exact integer/BigDecimal derived progress metrics for budgets and savings goals.
 *
 * Monetary differences ([remaining]) remain exact integer [Money]; [visualFraction]
 * (`0f..1f`) is used solely for rendering bar width.
 */
@Immutable
data class FinancialProgressMetrics(
    val current: Money,
    val target: Money,
    val remaining: Money,
    val percentWhole: Int,
    val visualFraction: Float,
    val status: ProgressStatus,
) {
    val isExceeded: Boolean get() = current.amountMinor > target.amountMinor

    companion object {
        /**
         * Computes progress metrics from exact [Money] values in matching currency.
         * @param warningThresholdPercent percentage at or above which [ProgressStatus.WARNING] triggers.
         */
        fun compute(
            current: Money,
            target: Money,
            warningThresholdPercent: Int? = 80,
        ): FinancialProgressMetrics {
            val remaining = target - current // Also enforces same currency via Money.minus
            if (target.amountMinor <= 0L) {
                val exceeded = current.amountMinor > 0L
                return FinancialProgressMetrics(
                    current = current,
                    target = target,
                    remaining = remaining,
                    percentWhole = if (exceeded) 100 else 0,
                    visualFraction = if (exceeded) 1f else 0f,
                    status = if (exceeded) ProgressStatus.EXCEEDED else ProgressStatus.NORMAL,
                )
            }

            val clampedCurrent = current.amountMinor.coerceAtLeast(0L)
            val ratio = BigDecimal.valueOf(clampedCurrent)
                .divide(BigDecimal.valueOf(target.amountMinor), 4, RoundingMode.HALF_EVEN)
            val percent = ratio.movePointRight(2)
                .setScale(0, RoundingMode.HALF_EVEN)
                .toInt()
                .coerceAtLeast(0)
            val fraction = ratio.toFloat().coerceIn(0f, 1f)

            val status = when {
                current.amountMinor > target.amountMinor -> ProgressStatus.EXCEEDED
                warningThresholdPercent != null && percent >= warningThresholdPercent -> ProgressStatus.WARNING
                else -> ProgressStatus.NORMAL
            }

            return FinancialProgressMetrics(
                current = current,
                target = target,
                remaining = remaining,
                percentWhole = percent,
                visualFraction = fraction,
                status = status,
            )
        }
    }
}

/** Rounded linear progress indicator using muted green / amber / brick semantic fills (spec §13.1). */
@Composable
fun GastosProgressBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    status: ProgressStatus = ProgressStatus.NORMAL,
    height: Dp = 8.dp,
) {
    val clamped = fraction.coerceIn(0f, 1f)
    val extended = GastosTheme.colors
    val fillColor: Color = when (status) {
        ProgressStatus.NORMAL -> extended.progressActive
        ProgressStatus.WARNING -> extended.warning
        ProgressStatus.EXCEEDED -> extended.expense
    }
    val pillShape = RoundedCornerShape(percent = 50)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(pillShape)
            .background(extended.progressTrack)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f)
            },
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .clip(pillShape)
                    .background(fillColor),
            )
        }
    }
}

/** Reusable budget progress card showing spent vs limit, remaining amount, and status pill. */
@Composable
fun GastosBudgetProgressCard(
    name: String,
    periodLabel: String,
    spent: Money,
    limit: Money,
    modifier: Modifier = Modifier,
    warningThresholdPercent: Int = 80,
    onClick: (() -> Unit)? = null,
) {
    val metrics = FinancialProgressMetrics.compute(
        current = spent,
        target = limit,
        warningThresholdPercent = warningThresholdPercent,
    )
    val spacing = GastosTheme.spacing
    val extended = GastosTheme.colors

    GastosCard(modifier = modifier, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = periodLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusBadge(
                text = "${metrics.percentWhole}%",
                status = metrics.status,
            )
        }

        Spacer(modifier = Modifier.height(spacing.smd))
        GastosProgressBar(fraction = metrics.visualFraction, status = metrics.status)
        Spacer(modifier = Modifier.height(spacing.sm))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "${MoneyFormatter.formatWithCode(spent)} / ${MoneyFormatter.formatWithCode(limit)}",
                style = GastosTheme.textStyles.amountCaption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val remainingText = if (metrics.isExceeded) {
                "Over ${MoneyFormatter.formatWithCode(metrics.remaining.abs())}"
            } else {
                "${MoneyFormatter.formatWithCode(metrics.remaining)} left"
            }
            Text(
                text = remainingText,
                style = GastosTheme.textStyles.amountCaption,
                color = if (metrics.isExceeded) extended.expense else MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** Reusable savings goal progress card showing saved vs target and optional target date. */
@Composable
fun GastosSavingsGoalCard(
    name: String,
    saved: Money,
    target: Money,
    modifier: Modifier = Modifier,
    targetDateLabel: String? = null,
    onClick: (() -> Unit)? = null,
) {
    // Savings goals never show warning/exceeded red states; reaching 100% is positive.
    val metrics = FinancialProgressMetrics.compute(
        current = saved,
        target = target,
        warningThresholdPercent = null,
    )
    val spacing = GastosTheme.spacing

    GastosCard(modifier = modifier, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!targetDateLabel.isNullOrBlank()) {
                    Text(
                        text = targetDateLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            StatusBadge(
                text = "${metrics.percentWhole}%",
                status = ProgressStatus.NORMAL,
            )
        }

        Spacer(modifier = Modifier.height(spacing.smd))
        GastosProgressBar(fraction = metrics.visualFraction, status = ProgressStatus.NORMAL)
        Spacer(modifier = Modifier.height(spacing.sm))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = MoneyFormatter.formatWithCode(saved),
                style = GastosTheme.textStyles.amountCaption,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "Target ${MoneyFormatter.formatWithCode(target)}",
                style = GastosTheme.textStyles.amountCaption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatusBadge(
    text: String,
    status: ProgressStatus,
) {
    val extended = GastosTheme.colors
    val (bg, fg) = when (status) {
        ProgressStatus.NORMAL -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        ProgressStatus.WARNING -> extended.warningContainer to extended.warning
        ProgressStatus.EXCEEDED -> extended.expenseContainer to extended.expense
    }
    Box(
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .background(bg)
            .padding(horizontal = GastosTheme.spacing.sm, vertical = GastosTheme.spacing.xs),
    ) {
        Text(text = text, style = GastosTheme.textStyles.amountCaption, color = fg)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF8F4EA)
@Composable
private fun ProgressCardsPreview() {
    GastosTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GastosBudgetProgressCard(
                name = "Food & Dining",
                periodLabel = "Dec 1 – Dec 31, 2026",
                spent = Money(420_000L, CurrencyCode.PHP),
                limit = Money(500_000L, CurrencyCode.PHP),
            )
            GastosSavingsGoalCard(
                name = "Emergency Fund",
                saved = Money(650_000L, CurrencyCode.PHP),
                target = Money(1_000_000L, CurrencyCode.PHP),
                targetDateLabel = "Target: Jun 2027",
            )
        }
    }
}
