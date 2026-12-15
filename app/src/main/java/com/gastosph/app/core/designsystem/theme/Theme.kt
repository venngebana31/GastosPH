package com.gastosph.app.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val GastosLightColors = lightColorScheme(
    primary = ForestGreen,
    onPrimary = WarmIvory,
    primaryContainer = ForestGreenContainer,
    onPrimaryContainer = OnForestGreenContainer,
    secondary = MutedGreen,
    onSecondary = ForestGreenDark,
    secondaryContainer = MutedGreenContainer,
    onSecondaryContainer = OnMutedGreenContainer,
    tertiary = WarmBronze,
    onTertiary = WarmIvory,
    tertiaryContainer = WarmBronzeContainer,
    onTertiaryContainer = OnWarmBronzeContainer,
    background = WarmIvory,
    onBackground = Charcoal,
    surface = IvoryPanel,
    onSurface = Charcoal,
    surfaceVariant = IvoryPanelHigh,
    onSurfaceVariant = CharcoalMuted,
    surfaceContainerLowest = IvoryPanel,
    surfaceContainerLow = IvoryPanelLow,
    surfaceContainer = IvoryPanelHigh,
    surfaceContainerHigh = IvoryPanelHigh,
    outline = Outline,
    outlineVariant = SubtleDivider,
    error = ErrorRed,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer,
)

private val GastosShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

/** Shared spacing scale (spec §13.2, NFR-UX-002). */
@Immutable
data class GastosSpacing(
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val smd: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
    val xxl: Dp = 48.dp,
)

/** Subtle elevation tokens; cards primarily use hairline borders instead of heavy shadows. */
@Immutable
data class GastosElevation(
    val none: Dp = 0.dp,
    val subtle: Dp = 1.dp,
    val card: Dp = 2.dp,
    val sheet: Dp = 6.dp,
)

/** Consistent outline icon sizes (spec §13.2). */
@Immutable
data class GastosIconSize(
    val xs: Dp = 16.dp,
    val sm: Dp = 20.dp,
    val md: Dp = 24.dp,
    val lg: Dp = 32.dp,
    val emptyState: Dp = 48.dp,
)

val LocalGastosSpacing = staticCompositionLocalOf { GastosSpacing() }
val LocalGastosExtendedColors = staticCompositionLocalOf { GastosExtendedColors() }
val LocalGastosElevation = staticCompositionLocalOf { GastosElevation() }
val LocalGastosIconSize = staticCompositionLocalOf { GastosIconSize() }
val LocalGastosTextStyles = staticCompositionLocalOf { GastosTextStyles() }

/**
 * Application theme following the approved forest-green and warm-ivory visual direction.
 *
 * Dynamic wallpaper color is intentionally disabled to preserve brand consistency.
 */
@Composable
fun GastosTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalGastosSpacing provides GastosSpacing(),
        LocalGastosExtendedColors provides GastosExtendedColors(),
        LocalGastosElevation provides GastosElevation(),
        LocalGastosIconSize provides GastosIconSize(),
        LocalGastosTextStyles provides GastosTextStyles(),
    ) {
        MaterialTheme(
            colorScheme = GastosLightColors,
            typography = GastosTypography,
            shapes = GastosShapes,
            content = content,
        )
    }
}

/** Convenience accessor for custom tokens: `GastosTheme.spacing.md`, `GastosTheme.colors.income`. */
object GastosTheme {
    val spacing: GastosSpacing
        @Composable get() = LocalGastosSpacing.current

    val colors: GastosExtendedColors
        @Composable get() = LocalGastosExtendedColors.current

    val elevation: GastosElevation
        @Composable get() = LocalGastosElevation.current

    val iconSize: GastosIconSize
        @Composable get() = LocalGastosIconSize.current

    val textStyles: GastosTextStyles
        @Composable get() = LocalGastosTextStyles.current
}
