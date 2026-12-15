package com.gastosph.app.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.gastosph.app.R
import com.gastosph.app.core.designsystem.theme.GastosTheme

/**
 * Temporary screen body for destinations that exist in the navigation skeleton but are
 * not implemented yet. States this explicitly so no unfinished feature appears complete.
 */
@Composable
fun FeaturePlaceholder(
    title: String,
    modifier: Modifier = Modifier,
    testTag: String = "placeholder_$title",
) {
    val spacing = GastosTheme.spacing
    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag(testTag),
    ) {
        GastosTopBar(title = title)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            GastosCard {
                Text(
                    text = stringResource(R.string.placeholder_not_implemented),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF8F4EA)
@Composable
private fun FeaturePlaceholderPreview() {
    GastosTheme { FeaturePlaceholder(title = "Dashboard") }
}
