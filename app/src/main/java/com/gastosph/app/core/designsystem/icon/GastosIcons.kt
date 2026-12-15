package com.gastosph.app.core.designsystem.icon

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Restrained outline icon set used across the app (spec §13.1).
 * Icons not available in material-icons-core are drawn here as simple stroked vectors,
 * avoiding the very large material-icons-extended artifact.
 */
object GastosIcons {
    val Dashboard: ImageVector = Icons.Outlined.Home
    val Transactions: ImageVector = Icons.AutoMirrored.Outlined.List
    val Settings: ImageVector = Icons.Outlined.Settings

    val Reports: ImageVector by lazy {
        outlineIcon("Reports") {
            moveTo(4f, 20f); lineTo(20f, 20f)
            moveTo(7f, 17f); lineTo(7f, 12f)
            moveTo(12f, 17f); lineTo(12f, 6f)
            moveTo(17f, 17f); lineTo(17f, 9f)
        }
    }

    val Budgets: ImageVector by lazy {
        outlineIcon("Budgets") {
            // Ring
            moveTo(12f, 3f)
            arcToRelative(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, dx1 = -0.01f, dy1 = 0f)
            close()
            // Segment marker
            moveTo(12f, 3f); lineTo(12f, 12f); lineTo(19.8f, 16.5f)
        }
    }

    private fun outlineIcon(
        name: String,
        pathBuilder: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).path(
        fill = null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = pathBuilder,
    ).build()
}
