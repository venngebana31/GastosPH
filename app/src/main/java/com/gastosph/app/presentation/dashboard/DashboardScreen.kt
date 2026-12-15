package com.gastosph.app.presentation.dashboard

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gastosph.app.R
import com.gastosph.app.core.designsystem.component.FeaturePlaceholder

/** Navigation-skeleton placeholder. Feature implementation is scheduled in a later phase. */
@Composable
fun DashboardScreen(modifier: Modifier = Modifier) {
    FeaturePlaceholder(
        title = stringResource(R.string.nav_dashboard),
        modifier = modifier,
        testTag = "screen_dashboard",
    )
}