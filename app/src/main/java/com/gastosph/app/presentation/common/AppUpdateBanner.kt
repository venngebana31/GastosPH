package com.gastosph.app.presentation.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.gastosph.app.core.designsystem.component.GastosCard
import com.gastosph.app.core.designsystem.component.GastosPrimaryButton
import com.gastosph.app.core.designsystem.component.GastosTextButton
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.core.update.AppUpdateState
import java.io.File

/**
 * Reusable GitHub release update banner shown on the Dashboard when a newer
 * release is detected, downloading, or ready to install.
 */
@Composable
fun AppUpdateBanner(
    updateState: AppUpdateState,
    onDownloadClick: () -> Unit,
    onInstallClick: (File) -> Unit,
    onDismissClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = GastosTheme.spacing

    when (updateState) {
        is AppUpdateState.UpdateAvailable -> {
            if (updateState.bannerDismissed) return
            GastosCard(modifier = modifier) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Text(
                        text = "Update available — v${updateState.update.versionName}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (updateState.update.releaseNotes.isNotBlank()) {
                        Text(
                            text = updateState.update.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Text(
                            text = "A new version of GastosPH is available on GitHub.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        GastosPrimaryButton(
                            text = "Update now",
                            onClick = onDownloadClick,
                            modifier = Modifier.weight(1f),
                        )
                        GastosTextButton(
                            text = "Later",
                            onClick = onDismissClick,
                        )
                    }
                }
            }
        }

        is AppUpdateState.Downloading -> {
            val pct = (updateState.progressFraction * 100f).toInt().coerceIn(0, 100)
            GastosCard(modifier = modifier) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Text(
                        text = "Downloading GastosPH v${updateState.update.versionName} ($pct%)",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    LinearProgressIndicator(
                        progress = { updateState.progressFraction.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        is AppUpdateState.ReadyToInstall -> {
            GastosCard(modifier = modifier) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Text(
                        text = "Update v${updateState.update.versionName} ready to install",
                        style = MaterialTheme.typography.titleSmall,
                        color = GastosTheme.colors.income,
                    )
                    Text(
                        text = "Download verified. Tap Install update to apply the new version without losing your local data.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    GastosPrimaryButton(
                        text = "Install update",
                        onClick = { onInstallClick(updateState.apkFile) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        is AppUpdateState.Error -> {
            if (updateState.update == null) return
            GastosCard(modifier = modifier) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Text(
                        text = updateState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    GastosPrimaryButton(
                        text = "Retry download",
                        onClick = onDownloadClick,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        else -> Unit
    }
}
