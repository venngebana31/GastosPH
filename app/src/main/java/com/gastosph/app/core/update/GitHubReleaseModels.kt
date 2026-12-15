package com.gastosph.app.core.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String,
    @SerialName("name") val name: String? = null,
    @SerialName("body") val body: String? = null,
    @SerialName("draft") val draft: Boolean = false,
    @SerialName("prerelease") val prerelease: Boolean = false,
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("assets") val assets: List<GitHubAssetDto> = emptyList(),
)

@Serializable
data class GitHubAssetDto(
    @SerialName("name") val name: String,
    @SerialName("browser_download_url") val browserDownloadUrl: String,
    @SerialName("size") val size: Long = 0L,
)

/** Verified metadata for an available GitHub Release APK update. */
data class AppUpdateInfo(
    val tagName: String,
    val versionName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val apkFileName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val sha256AssetUrl: String?,
    val releasePageUrl: String,
)

/** Immutable state observed by Dashboard and Settings update UI. */
sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data class UpToDate(val currentVersion: String) : AppUpdateState
    data class UpdateAvailable(
        val update: AppUpdateInfo,
        val bannerDismissed: Boolean = false,
    ) : AppUpdateState

    data class Downloading(
        val update: AppUpdateInfo,
        val progressFraction: Float,
    ) : AppUpdateState

    data class ReadyToInstall(
        val update: AppUpdateInfo,
        val apkFile: File,
    ) : AppUpdateState

    data class Error(
        val message: String,
        val update: AppUpdateInfo? = null,
    ) : AppUpdateState
}

/** Parses GitHub Releases JSON and extracts strictly HTTPS `.apk` + optional `sha256.txt` assets. */
object GitHubReleaseParser {

    private val json = Json {
        ignoreUnknownKeys = true
    }

    fun parseLatestRelease(
        responseJson: String,
        installedVersion: String,
    ): AppUpdateInfo? {
        val dto = json.decodeFromString(GitHubReleaseDto.serializer(), responseJson)
        if (dto.draft || dto.prerelease) return null
        if (!AppVersionComparator.isNewer(dto.tagName, installedVersion)) return null

        val apkAsset = dto.assets.firstOrNull { asset ->
            asset.name.endsWith(".apk", ignoreCase = true) &&
                asset.browserDownloadUrl.startsWith("https://", ignoreCase = true)
        } ?: return null

        val shaAsset = dto.assets.firstOrNull { asset ->
            (asset.name.equals("sha256.txt", ignoreCase = true) ||
                asset.name.endsWith(".sha256", ignoreCase = true)) &&
                asset.browserDownloadUrl.startsWith("https://", ignoreCase = true)
        }

        return AppUpdateInfo(
            tagName = dto.tagName,
            versionName = AppVersionComparator.displayVersion(dto.tagName),
            releaseTitle = dto.name?.takeIf { it.isNotBlank() } ?: dto.tagName,
            releaseNotes = dto.body?.trim().orEmpty(),
            apkFileName = apkAsset.name,
            apkDownloadUrl = apkAsset.browserDownloadUrl,
            apkSizeBytes = apkAsset.size,
            sha256AssetUrl = shaAsset?.browserDownloadUrl,
            releasePageUrl = dto.htmlUrl,
        )
    }

    /** Extracts a 64-character lowercase SHA-256 hex digest from a `sha256.txt` checksum file. */
    fun parseSha256Checksum(checksumText: String, targetApkFileName: String): String? {
        val lines = checksumText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        // Prefer the line matching the APK filename if multiple entries exist.
        val matchingLine = lines.firstOrNull { it.contains(targetApkFileName, ignoreCase = true) }
            ?: lines.firstOrNull()
            ?: return null
        val match = SHA256_HEX_REGEX.find(matchingLine) ?: return null
        return match.value.lowercase()
    }

    private val SHA256_HEX_REGEX = Regex("\\b[0-9a-fA-F]{64}\\b")
}
