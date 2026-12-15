package com.gastosph.app.presentation.reports

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gastosph.app.core.designsystem.component.GastosDivider
import com.gastosph.app.core.designsystem.component.GastosMoneyText
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.domain.model.CategoryExpenseSlice
import com.gastosph.app.domain.model.ReportTimeBucket

private val BreakdownPalette = listOf(
    Color(0xFF1F3D2B), // Deep forest green
    Color(0xFF53755E), // Muted pine
    Color(0xFF8C6D3F), // Warm bronze
    Color(0xFFA63A2B), // Terracotta
    Color(0xFF7FA38A), // Sage
    Color(0xFF4A6B7C), // Slate teal
    Color(0xFFB08A4F), // Ochre
    Color(0xFF6F7A6D), // Moss grey
)

/**
 * Grouped bar chart comparing income vs expenses per time bucket in the forest-green &
 * warm-ivory palette (spec FR-REP-007).
 */
@Composable
fun IncomeVsExpenseBarChart(
    buckets: List<ReportTimeBucket>,
    modifier: Modifier = Modifier,
) {
    val extended = GastosTheme.colors
    val spacing = GastosTheme.spacing
    val maxMinor = buckets.maxOfOrNull { maxOf(it.income.amountMinor, it.expense.amountMinor) } ?: 0L

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LegendDot(color = extended.income, label = "Income")
            LegendDot(color = extended.expense, label = "Expenses")
        }

        Spacer(modifier = Modifier.height(spacing.md))

        if (maxMinor <= 0L || buckets.isEmpty()) {
            Text(
                text = "No income or expense activity in this period.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp),
        ) {
            val gridLines = 3
            val gridColor = extended.divider
            for (i in 0..gridLines) {
                val y = size.height * (i.toFloat() / gridLines)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            val groupWidth = size.width / buckets.size
            val barGap = 4.dp.toPx()
            val barWidth = ((groupWidth * 0.62f) / 2f).coerceIn(6.dp.toPx(), 24.dp.toPx())
            val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())

            buckets.forEachIndexed { index, bucket ->
                val centerX = groupWidth * index + groupWidth / 2f
                val incomeFraction = (bucket.income.amountMinor.toDouble() / maxMinor.toDouble()).toFloat().coerceIn(0f, 1f)
                val expenseFraction = (bucket.expense.amountMinor.toDouble() / maxMinor.toDouble()).toFloat().coerceIn(0f, 1f)

                if (incomeFraction > 0f) {
                    val h = (size.height * incomeFraction).coerceAtLeast(4.dp.toPx())
                    drawRoundRect(
                        color = extended.income,
                        topLeft = Offset(centerX - barGap / 2f - barWidth, size.height - h),
                        size = Size(barWidth, h),
                        cornerRadius = corner,
                    )
                }
                if (expenseFraction > 0f) {
                    val h = (size.height * expenseFraction).coerceAtLeast(4.dp.toPx())
                    drawRoundRect(
                        color = extended.expense,
                        topLeft = Offset(centerX + barGap / 2f, size.height - h),
                        size = Size(barWidth, h),
                        cornerRadius = corner,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(spacing.xs))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            buckets.forEach { bucket ->
                Text(
                    text = bucket.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
            }
        }
    }
}

/**
 * Donut chart + ranked category breakdown list (spec FR-REP-006).
 */
@Composable
fun CategoryExpenseBreakdownChart(
    slices: List<CategoryExpenseSlice>,
    modifier: Modifier = Modifier,
) {
    val spacing = GastosTheme.spacing

    if (slices.isEmpty()) {
        Text(
            text = "No expense transactions recorded in this period.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier,
        )
        return
    }

    val totalMinor = slices.sumOf { it.amount.amountMinor }.coerceAtLeast(1L)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(152.dp)) {
                val strokeWidth = 22.dp.toPx()
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                var startAngle = -90f
                slices.forEachIndexed { index, slice ->
                    val sweep = (slice.amount.amountMinor.toDouble() / totalMinor.toDouble() * 360.0).toFloat()
                    if (sweep > 0f) {
                        drawArc(
                            color = BreakdownPalette[index % BreakdownPalette.size],
                            startAngle = startAngle,
                            sweepAngle = (sweep - 1.5f).coerceAtLeast(1f),
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                        )
                        startAngle += sweep
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${slices.size}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (slices.size == 1) "category" else "categories",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Column {
            slices.forEachIndexed { index, slice ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(BreakdownPalette[index % BreakdownPalette.size]),
                        )
                        Column {
                            Text(
                                text = slice.categoryName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${slice.transactionCount} txn • ${slice.sharePercent}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    GastosMoneyText(
                        money = slice.amount,
                        style = GastosTheme.textStyles.amountRow,
                    )
                }
                if (index < slices.lastIndex) {
                    GastosDivider()
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GastosTheme.spacing.xs),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
