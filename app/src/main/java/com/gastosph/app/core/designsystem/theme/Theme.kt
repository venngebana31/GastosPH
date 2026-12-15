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
    background = WarmIvory,
    onBackground = Charcoal,
    surface = IvoryPanel,
    onSurface = Charcoal,
    surfaceVariant = IvoryPanelHigh,
    onSurfaceVariant = CharcoalMuted,
    surfaceContainer = IvoryPanelHigh,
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
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Spacing scale shared by all screens (NFR-UX-002). */
@Immutable
data class GastosSpacing(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
)

val LocalGastosSpacing = staticCompositionLocalOf { GastosSpacing() }

/**
 * Application theme.
 *
 * Dynamic (wallpaper) color is intentionally not used so the approved brand palette
 * stays consistent. A dark theme has not been specified and is not provided yet.
 */
@Composable
fun GastosTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalGastosSpacing provides GastosSpacing()) {
        MaterialTheme(
            colorScheme = GastosLightColors,
            typography = GastosTypography,
            shapes = GastosShapes,
            content = content,
        )
    }
}

/** Convenience accessor: `GastosTheme.spacing.md`. */
object GastosTheme {
    val spacing: GastosSpacing
        @Composable get() = LocalGastosSpacing.current
}
