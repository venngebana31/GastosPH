package com.gastosph.app.core.update

import android.content.Context
import com.gastosph.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Application-scoped coordinator for GitHub Release update detection, download progress,
 * and Android installer launch (owner decision ID-010).
 *
 * Keeps automatic launch checks completely silent when offline so core offline usage
 * is never interrupted.
 */
@Singleton
class AppUpdateManager @Inject constructor(
    private val updateService: GitHubUpdateService,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val hasCheckedOnLaunch = AtomicBoolean(false)

    private val _state = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    val currentVersionName: String = BuildConfig.VERSION_NAME
    val githubRepoDisplay: String = "${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}"

    /** Runs a silent, once-per-process check on app launch; ignores offline errors silently. */
    fun checkForUpdatesOnLaunch() {
        if (!hasCheckedOnLaunch.compareAndSet(false, true)) return
        runCheck(silentOnFailure = true)
    }

    /** Triggered manually by the user in Settings; reports up-to-date or offline status clearly. */
    fun checkForUpdatesManually() {
        runCheck(silentOnFailure = false)
    }

    private fun runCheck(silentOnFailure: Boolean) {
        val current = _state.value
        if (current is AppUpdateState.Checking || current is AppUpdateState.Downloading) return

        scope.launch {
            if (!silentOnFailure) {
                _state.value = AppUpdateState.Checking
            }
            runCatching {
                updateService.fetchLatestUpdate()
            }.fold(
                onSuccess = { updateInfo ->
                    _state.value = if (updateInfo != null) {
                        AppUpdateState.UpdateAvailable(update = updateInfo)
                    } else if (silentOnFailure) {
                        AppUpdateState.Idle
                    } else {
                        AppUpdateState.UpToDate(currentVersionName)
                    }
                },
                onFailure = { error ->
                    if (silentOnFailure) {
                        _state.value = AppUpdateState.Idle
                    } else {
                        val message = when (error) {
                            is UnknownHostException ->
                                "Offline — connect to the internet to check GitHub for updates."
                            else ->
                                "Could not check for updates: ${error.message ?: "network error"}"
                        }
                        _state.value = AppUpdateState.Error(message)
                    }
                },
            )
        }
    }

    /** Downloads the latest APK with progress updates and marks it ready to install. */
    fun downloadUpdate() {
        val update = when (val current = _state.value) {
            is AppUpdateState.UpdateAvailable -> current.update
            is AppUpdateState.Error -> current.update
            else -> null
        } ?: return

        scope.launch {
            _state.value = AppUpdateState.Downloading(update = update, progressFraction = 0f)
            runCatching {
                updateService.downloadAndVerifyApk(update) { fraction ->
                    _state.value = AppUpdateState.Downloading(
                        update = update,
                        progressFraction = fraction,
                    )
                }
            }.fold(
                onSuccess = { apkFile ->
                    _state.value = AppUpdateState.ReadyToInstall(update = update, apkFile = apkFile)
                },
                onFailure = { error ->
                    val message = when (error) {
                        is UnknownHostException ->
                            "Connection lost while downloading update. Please try again when online."
                        else ->
                            "Update download failed: ${error.message ?: "unexpected error"}"
                    }
                    _state.value = AppUpdateState.Error(message = message, update = update)
                },
            )
        }
    }

    /**
     * Launches Android's package installer for [apkFile], or directs the user to
     * Android's "Install unknown apps" setting if permission has not yet been granted.
     *
     * @return `true` if the installer launched directly, `false` if Settings was opened first.
     */
    fun launchInstallerOrPermissionSettings(context: Context, apkFile: File): Boolean {
        return if (updateService.canInstallPackages()) {
            context.startActivity(updateService.createInstallApkIntent(apkFile))
            true
        } else {
            context.startActivity(updateService.createUnknownSourcesPermissionIntent())
            false
        }
    }

    fun dismissBanner() {
        val current = _state.value
        if (current is AppUpdateState.UpdateAvailable) {
            _state.value = current.copy(bannerDismissed = true)
        }
    }
}
