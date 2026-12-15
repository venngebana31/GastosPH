package com.gastosph.app.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Approved forest-green and warm-ivory palette (spec §13.1, NFR-UX-001).

// Primary — deep forest green
internal val ForestGreen = Color(0xFF1F3D2B)
internal val ForestGreenDark = Color(0xFF142A1D)
internal val ForestGreenContainer = Color(0xFFD6E5D9)
internal val OnForestGreenContainer = Color(0xFF0E2316)

// Secondary — muted sage green
internal val MutedGreen = Color(0xFF7FA38A)
internal val MutedGreenDark = Color(0xFF53755E)
internal val MutedGreenContainer = Color(0xFFE3EDE5)
internal val OnMutedGreenContainer = Color(0xFF213628)

// Tertiary — warm muted gold/bronze accent for subtle highlights
internal val WarmBronze = Color(0xFF8C6D3F)
internal val WarmBronzeContainer = Color(0xFFF3EAD8)
internal val OnWarmBronzeContainer = Color(0xFF33240D)

// Surfaces — warm ivory & off-white panels
internal val WarmIvory = Color(0xFFF8F4EA)
internal val IvoryPanel = Color(0xFFFFFDF7)
internal val IvoryPanelLow = Color(0xFFF5F0E4)
internal val IvoryPanelHigh = Color(0xFFEFE9DB)

// Text — dark charcoal & muted stone
internal val Charcoal = Color(0xFF232622)
internal val CharcoalMuted = Color(0xFF5D615B)

// Borders & dividers — thin subtle lines
internal val SubtleDivider = Color(0xFFE3DDCF)
internal val Outline = Color(0xFFC2BBA9)

// Semantic finance colors (accessible contrast on ivory panels)
internal val IncomeGreen = Color(0xFF266341)
internal val IncomeContainer = Color(0xFFDFEFE4)
internal val ExpenseBrick = Color(0xFFA63A2B)
internal val ExpenseContainer = Color(0xFFF7E2DF)
internal val WarningAmber = Color(0xFF9C5E14)
internal val WarningContainer = Color(0xFFF8ECDA)

// Error
internal val ErrorRed = Color(0xFFB3261E)
internal val ErrorContainer = Color(0xFFF9DEDC)
internal val OnErrorContainer = Color(0xFF410E0B)

/**
 * Domain-specific semantic color tokens beyond Material 3 [androidx.compose.material3.ColorScheme].
 */
@Immutable
data class GastosExtendedColors(
    val heroSurface: Color = ForestGreen,
    val heroSurfaceDeep: Color = ForestGreenDark,
    val onHeroSurface: Color = WarmIvory,
    val onHeroMuted: Color = Color(0xFFCAD9CE),
    val heroDivider: Color = Color(0xFF335540),
    val income: Color = IncomeGreen,
    val incomeContainer: Color = IncomeContainer,
    val expense: Color = ExpenseBrick,
    val expenseContainer: Color = ExpenseContainer,
    val warning: Color = WarningAmber,
    val warningContainer: Color = WarningContainer,
    val progressActive: Color = MutedGreenDark,
    val progressTrack: Color = Color(0xFFE4EAE0),
    val divider: Color = SubtleDivider,
)
