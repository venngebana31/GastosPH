package com.gastosph.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.presentation.navigation.GastosPhRoot
import dagger.hilt.android.AndroidEntryPoint

/**
 * Single activity hosting the Compose UI.
 *
 * Foundation phase: shows the top-level navigation skeleton only. The local setup
 * flow (FR-SET-*) and PIN/biometric lock gate (FR-AUTH-*) will be placed in front
 * of this content in the security phase.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GastosTheme {
                GastosPhRoot()
            }
        }
    }
}
