package com.gastosph.app.presentation.reports

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gastosph.app.R
import com.gastosph.app.core.designsystem.component.FeaturePlaceholder

/** Navigation-skeleton placeholder. Feature implementation is scheduled in a later phase. */
@Composable
fun ReportsScreen(modifier: Modifier = Modifier) {
    FeaturePlaceholder(
        title = stringResource(R.string.nav_reports),
        modifier = modifier,
        testTag = "screen_reports",
    )
}