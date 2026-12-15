package com.gastosph.app.core.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.gastosph.app.BuildConfig
import com.gastosph.app.core.common.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.HttpsURLConnection

/**
 * Read-only HTTPS client for public GitHub Releases and verified APK download/install
 * (owner decision ID-010).
 *
 * Privacy guarantee: never transmits any user, financial, or device data.
 */
@Singleton
class GitHubUpdateService @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    /**
     * Queries GitHub's public `/releases/latest` endpoint.
     * Returns [AppUpdateInfo] if a newer release with an `.apk` asset exists, or `null` if up to date.
     */
    suspend fun fetchLatestUpdate(
        installedVersion: String = BuildConfig.VERSION_NAME,
        owner: String = BuildConfig.GITHUB_OWNER,
        repo: String = BuildConfig.GITHUB_REPO,
    ): AppUpdateInfo? = withContext(ioDispatcher) {
        val endpoint = "https://api.github.com/repos/$owner/$repo/releases/latest"
        val connection = openHttpsGet(endpoint, acceptHeader = "application/vnd.github+json")
        try {
            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                // Repository exists but has no published releases yet.
                return@withContext null
            }
            if (code !in 200..299) {
                throw IOException("GitHub returned HTTP $code while checking for updates.")
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            GitHubReleaseParser.parseLatestRelease(body, installedVersion)
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Downloads the release APK into app-private `cacheDir/updates/`, verifies SHA-256
     * checksum if `sha256.txt` was published, and returns the verified APK file.
     */
    suspend fun downloadAndVerifyApk(
        update: AppUpdateInfo,
        onProgress: (Float) -> Unit,
    ): File = withContext(ioDispatcher) {
        require(update.apkDownloadUrl.startsWith("https://", ignoreCase = true)) {
            "Refusing insecure non-HTTPS update URL."
        }

        val updatesDir = File(context.cacheDir, UPDATES_DIR).apply { mkdirs() }
        // Clean previous partial/older update APKs.
        updatesDir.listFiles()?.forEach { it.delete() }

        val targetFile = File(updatesDir, "gastosph-${update.versionName}.apk")
        val tempFile = File(updatesDir, "gastosph-${update.versionName}.apk.part")

        val expectedSha256 = update.sha256AssetUrl?.let { shaUrl ->
            fetchTextFromHttps(shaUrl)?.let { text ->
                GitHubReleaseParser.parseSha256Checksum(text, update.apkFileName)
            }
        }

        val connection = openHttpsGet(update.apkDownloadUrl, acceptHeader = "application/octet-stream")
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IOException("Download failed with HTTP $code.")
            }
            val totalBytes = connection.contentLengthLong.takeIf { it > 0L } ?: update.apkSizeBytes
            var downloaded = 0L

            connection.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0L) {
                            onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                    output.flush()
                }
            }
        } catch (e: Throwable) {
            tempFile.delete()
            throw e
        } finally {
            connection.disconnect()
        }

        if (expectedSha256 != null) {
            val actualSha256 = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
            if (!actualSha256.equals(expectedSha256, ignoreCase = true)) {
                tempFile.delete()
                throw SecurityException("Downloaded APK failed SHA-256 integrity verification.")
            }
        }

        // Verify downloaded archive targets GastosPH release package ID before offering to install.
        val archiveInfo = readArchivePackageInfo(tempFile)
        if (archiveInfo != null && archiveInfo.packageName != RELEASE_PACKAGE_NAME) {
            tempFile.delete()
            throw SecurityException("Downloaded APK package (${archiveInfo.packageName}) does not match GastosPH.")
        }

        // If com.gastosph.app is already installed, verify signing key compatibility up front so we
        // show a clear message instead of Android's generic "package conflicts with an existing package".
        val installedReleaseInfo = readInstalledPackageInfo(RELEASE_PACKAGE_NAME)
        if (archiveInfo != null && installedReleaseInfo != null) {
            val archiveCerts = extractSigningCertSha256Set(archiveInfo)
            val installedCerts = extractSigningCertSha256Set(installedReleaseInfo)
            if (archiveCerts.isNotEmpty() && installedCerts.isNotEmpty() && archiveCerts != installedCerts) {
                tempFile.delete()
                throw SecurityException(
                    "Signing key mismatch: the installed GastosPH app was signed with a different key (for example, a debug or older test build). Export an encrypted backup in Settings, uninstall the current app, then install the latest release APK from GitHub.",
                )
            }
        }

        if (targetFile.exists()) targetFile.delete()
        if (!tempFile.renameTo(targetFile)) {
            tempFile.copyTo(targetFile, overwrite = true)
            tempFile.delete()
        }
        onProgress(1f)
        targetFile
    }

    /** Returns `true` if Android allows GastosPH to launch the APK installer directly. */
    fun canInstallPackages(): Boolean = context.packageManager.canRequestPackageInstalls()

    /** Opens Android's "Install unknown apps" permission screen specifically for GastosPH. */
    fun createUnknownSourcesPermissionIntent(): Intent = Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        Uri.parse("package:${context.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Builds the FileProvider-backed install intent for a downloaded, verified APK. */
    fun createInstallApkIntent(apkFile: File): Intent {
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.updatefileprovider",
            apkFile,
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun fetchTextFromHttps(urlString: String): String? = runCatching {
        val conn = openHttpsGet(urlString, acceptHeader = "text/plain")
        try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun openHttpsGet(urlString: String, acceptHeader: String): HttpsURLConnection {
        var currentUrl = urlString
        repeat(MAX_REDIRECTS) {
            require(currentUrl.startsWith("https://", ignoreCase = true)) {
                "Only HTTPS connections are permitted for updates."
            }
            val conn = (URL(currentUrl).openConnection() as HttpsURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("Accept", acceptHeader)
                setRequestProperty("User-Agent", "GastosPH-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code in 301..308) {
                val nextLocation = conn.getHeaderField("Location")
                conn.disconnect()
                if (nextLocation.isNullOrBlank()) {
                    throw IOException("Redirect response missing Location header.")
                }
                currentUrl = nextLocation
            } else {
                return conn
            }
        }
        throw IOException("Too many HTTP redirects while contacting GitHub.")
    }

    @Suppress("DEPRECATION")
    private fun readArchivePackageInfo(apkFile: File): PackageInfo? {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageArchiveInfo(
                apkFile.absolutePath,
                PackageManager.PackageInfoFlags.of(flags.toLong()),
            )
        } else {
            context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, flags)
        }
    }

    @Suppress("DEPRECATION")
    private fun readInstalledPackageInfo(packageName: String): PackageInfo? = runCatching {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(flags.toLong()),
            )
        } else {
            context.packageManager.getPackageInfo(packageName, flags)
        }
    }.getOrNull()

    @Suppress("DEPRECATION")
    private fun extractSigningCertSha256Set(packageInfo: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = packageInfo.signingInfo ?: return emptySet()
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
        } else {
            packageInfo.signatures
        } ?: return emptySet()

        val md = MessageDigest.getInstance("SHA-256")
        return signatures.map { sig ->
            md.reset()
            md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        }.toSet()
    }

    companion object {
        private const val RELEASE_PACKAGE_NAME = "com.gastosph.app"
        private const val UPDATES_DIR = "updates"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        private const val TIMEOUT_MS = 15_000
        private const val MAX_REDIRECTS = 5
    }
}
