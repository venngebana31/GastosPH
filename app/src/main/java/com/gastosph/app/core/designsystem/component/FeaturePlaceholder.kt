package com.gastosph.app.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
 * not implemented yet. It states this explicitly so no unfinished feature appears complete.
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
            .padding(spacing.md)
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = MaterialTheme.shapes.large,
        ) {
            Text(
                text = stringResource(R.string.placeholder_not_implemented),
                modifier = Modifier.padding(spacing.md),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF8F4EA)
@Composable
private fun FeaturePlaceholderPreview() {
    GastosTheme { FeaturePlaceholder(title = "Dashboard") }
}
