package com.gastosph.app

import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gastosph.app.core.designsystem.component.GastosLoadingState
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.core.security.BiometricAuthHelper
import com.gastosph.app.core.security.SessionLockManager
import com.gastosph.app.presentation.authentication.AppGateState
import com.gastosph.app.presentation.authentication.AppGateViewModel
import com.gastosph.app.presentation.authentication.LockScreen
import com.gastosph.app.presentation.navigation.GastosPhRoot
import com.gastosph.app.presentation.onboarding.OnboardingScreen
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import javax.inject.Inject

/**
 * Single [FragmentActivity] hosting the Compose UI, biometric prompt support,
 * first-launch local setup gate, PIN/biometric lock gate, 60-second inactivity lock
 * (FR-AUTH-004), and immediate background lock (FR-AUTH-005).
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var sessionLockManager: SessionLockManager

    @Inject
    lateinit var biometricAuthHelper: BiometricAuthHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GastosTheme {
                val gateViewModel: AppGateViewModel = hiltViewModel()
                val gateState by gateViewModel.gateState.collectAsStateWithLifecycle()

                // Enforce 1-minute inactivity auto-lock while unlocked (FR-AUTH-004).
                LaunchedEffect(gateState) {
                    if (gateState is AppGateState.Unlocked) {
                        while (isActive) {
                            delay(1_000L)
                            if (sessionLockManager.checkInactivityTimeout()) {
                                break
                            }
                        }
                    }
                }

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

    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
        sessionLockManager.recordUserActivity()
        return super.dispatchTouchEvent(ev)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        sessionLockManager.recordUserActivity()
        return super.dispatchKeyEvent(event)
    }

    override fun onStop() {
        super.onStop()
        // Ignore configuration changes (e.g. screen rotation); lock on true background transition (FR-AUTH-005).
        if (!isChangingConfigurations) {
            sessionLockManager.onAppBackgrounded()
        }
    }
}
