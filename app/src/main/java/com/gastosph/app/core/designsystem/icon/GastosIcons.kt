package com.gastosph.app.core.designsystem.icon

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Restrained outline icon set shared across GastosPH (spec §13.1, §13.2).
 *
 * Uses `material-icons-core` where available and lightweight custom stroked vectors
 * for domain icons so we avoid the very large `material-icons-extended` dependency.
 */
object GastosIcons {
    // Top-level navigation
    val Dashboard: ImageVector = Icons.Outlined.Home
    val Transactions: ImageVector = Icons.AutoMirrored.Outlined.List
    val Settings: ImageVector = Icons.Outlined.Settings

    // Standard UI actions
    val Add: ImageVector = Icons.Outlined.Add
    val ArrowBack: ImageVector = Icons.AutoMirrored.Outlined.ArrowBack
    val ChevronRight: ImageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight
    val Check: ImageVector = Icons.Outlined.Check
    val Close: ImageVector = Icons.Outlined.Close
    val Delete: ImageVector = Icons.Outlined.Delete
    val Edit: ImageVector = Icons.Outlined.Edit
    val Search: ImageVector = Icons.Outlined.Search
    val Lock: ImageVector = Icons.Outlined.Lock
    val Notifications: ImageVector = Icons.Outlined.Notifications
    val Restore: ImageVector = Icons.Outlined.Refresh
    val Warning: ImageVector = Icons.Outlined.Warning
    val Info: ImageVector = Icons.Outlined.Info

    // Domain outline vectors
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
            moveTo(12f, 3f)
            arcToRelative(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, dx1 = -0.01f, dy1 = 0f)
            close()
            moveTo(12f, 3f); lineTo(12f, 12f); lineTo(19.8f, 16.5f)
        }
    }

    val Wallet: ImageVector by lazy {
        outlineIcon("Wallet") {
            moveTo(4f, 7f); lineTo(19f, 7f); quadTo(21f, 7f, 21f, 9f)
            lineTo(21f, 18f); quadTo(21f, 20f, 19f, 20f)
            lineTo(5f, 20f); quadTo(3f, 20f, 3f, 18f)
            lineTo(3f, 8f); quadTo(3f, 6f, 5f, 5f); lineTo(16f, 3f); lineTo(17f, 7f)
            moveTo(16f, 12f); lineTo(21f, 12f); lineTo(21f, 16f); lineTo(16f, 16f)
            quadTo(14f, 16f, 14f, 14f); quadTo(14f, 12f, 16f, 12f)
        }
    }

    val IncomeArrow: ImageVector by lazy {
        outlineIcon("IncomeArrow") {
            moveTo(12f, 19f); lineTo(12f, 5f)
            moveTo(6f, 11f); lineTo(12f, 5f); lineTo(18f, 11f)
        }
    }

    val ExpenseArrow: ImageVector by lazy {
        outlineIcon("ExpenseArrow") {
            moveTo(12f, 5f); lineTo(12f, 19f)
            moveTo(6f, 13f); lineTo(12f, 19f); lineTo(18f, 13f)
        }
    }

    val Receipt: ImageVector by lazy {
        outlineIcon("Receipt") {
            moveTo(6f, 3f); lineTo(18f, 3f); lineTo(18f, 21f)
            lineTo(15f, 19f); lineTo(12f, 21f); lineTo(9f, 19f); lineTo(6f, 21f); close()
            moveTo(9f, 8f); lineTo(15f, 8f)
            moveTo(9f, 12f); lineTo(15f, 12f)
            moveTo(9f, 16f); lineTo(12f, 16f)
        }
    }

    val Camera: ImageVector by lazy {
        outlineIcon("Camera") {
            moveTo(4f, 8f); lineTo(7.5f, 8f); lineTo(9f, 5.5f); lineTo(15f, 5.5f)
            lineTo(16.5f, 8f); lineTo(20f, 8f); quadTo(21f, 8f, 21f, 9f)
            lineTo(21f, 18f); quadTo(21f, 19f, 20f, 19f); lineTo(4f, 19f)
            quadTo(3f, 19f, 3f, 18f); lineTo(3f, 9f); quadTo(3f, 8f, 4f, 8f); close()
            moveTo(12f, 10f)
            arcToRelative(3.5f, 3.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, dx1 = -0.01f, dy1 = 0f)
            close()
        }
    }

    val Savings: ImageVector by lazy {
        outlineIcon("Savings") {
            moveTo(12f, 4f)
            arcToRelative(7f, 7f, 0f, isMoreThanHalf = true, isPositiveArc = true, dx1 = -0.01f, dy1 = 0f)
            close()
            moveTo(12f, 8f); lineTo(12f, 14f)
            moveTo(9.5f, 11f); lineTo(14.5f, 11f)
            moveTo(7f, 20f); lineTo(17f, 20f)
        }
    }

    val Recurring: ImageVector by lazy {
        outlineIcon("Recurring") {
            moveTo(17f, 4f); lineTo(20f, 7f); lineTo(17f, 10f)
            moveTo(4f, 11f); lineTo(4f, 9f); quadTo(4f, 7f, 6f, 7f); lineTo(20f, 7f)
            moveTo(7f, 20f); lineTo(4f, 17f); lineTo(7f, 14f)
            moveTo(20f, 13f); lineTo(20f, 15f); quadTo(20f, 17f, 18f, 17f); lineTo(4f, 17f)
        }
    }

    val Filter: ImageVector by lazy {
        outlineIcon("Filter") {
            moveTo(4f, 6f); lineTo(20f, 6f)
            moveTo(7f, 12f); lineTo(17f, 12f)
            moveTo(10f, 18f); lineTo(14f, 18f)
        }
    }

    val Backup: ImageVector by lazy {
        outlineIcon("Backup") {
            moveTo(5f, 4f); lineTo(16f, 4f); lineTo(19f, 7f); lineTo(19f, 19f)
            quadTo(19f, 20f, 18f, 20f); lineTo(6f, 20f); quadTo(5f, 20f, 5f, 19f); close()
            moveTo(8f, 4f); lineTo(8f, 9f); lineTo(15f, 9f); lineTo(15f, 4f)
            moveTo(8f, 20f); lineTo(8f, 14f); lineTo(16f, 14f); lineTo(16f, 20f)
        }
    }

    val CategoryTag: ImageVector by lazy {
        outlineIcon("CategoryTag") {
            moveTo(4f, 11f); lineTo(4f, 5f); quadTo(4f, 4f, 5f, 4f)
            lineTo(11f, 4f); lineTo(20f, 13f); lineTo(13f, 20f); close()
            moveTo(8.5f, 8.5f); lineTo(8.51f, 8.5f)
        }
    }

    private fun outlineIcon(
        name: String,
        pathBuilder: PathBuilder.() -> Unit,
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
