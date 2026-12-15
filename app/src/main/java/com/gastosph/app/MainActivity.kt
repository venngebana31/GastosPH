package com.gastosph.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gastosph.app.core.designsystem.component.GastosLoadingState
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.core.security.BiometricAuthHelper
import com.gastosph.app.presentation.authentication.AppGateState
import com.gastosph.app.presentation.authentication.AppGateViewModel
import com.gastosph.app.presentation.authentication.LockScreen
import com.gastosph.app.presentation.navigation.GastosPhRoot
import com.gastosph.app.presentation.onboarding.OnboardingScreen
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Single [FragmentActivity] hosting the Compose UI, biometric prompt support,
 * first-launch local setup gate, and cold-start / manual PIN & biometric lock gate.
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var biometricAuthHelper: BiometricAuthHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GastosTheme {
                val gateViewModel: AppGateViewModel = hiltViewModel()
                val gateState by gateViewModel.gateState.collectAsStateWithLifecycle()

                when (val state = gateState) {
                    AppGateState.Loading -> GastosLoadingState()
                    AppGateState.NeedsOnboarding -> OnboardingScreen()
                    is AppGateState.Locked -> LockScreen(
                        fullName = state.fullName,
                        canUseBiometric = state.biometricEnabled && state.biometricAvailable,
                        onRequestBiometric = { onSuccess, onFallback ->
                            biometricAuthHelper.authenticate(
                                activity = this@MainActivity,
                                onSuccess = onSuccess,
                                onFallbackToPin = onFallback,
                            )
                        },
                    )
                    AppGateState.Unlocked -> GastosPhRoot()
                }
            }
        }
    }
}
