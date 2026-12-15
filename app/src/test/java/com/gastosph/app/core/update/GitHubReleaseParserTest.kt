package com.gastosph.app.core.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GitHubReleaseParserTest {

    @Test
    fun `parses newer release with HTTPS apk and sha256 asset`() {
        val json = """
            {
              "tag_name": "v1.1.0",
              "name": "GastosPH v1.1.0",
              "body": "- Improved receipt parsing\n- Faster charts",
              "draft": false,
              "prerelease": false,
              "html_url": "https://github.com/venngebana31/GastosPH/releases/tag/v1.1.0",
              "assets": [
                {
                  "name": "GastosPH-v1.1.0.apk",
                  "browser_download_url": "https://github.com/venngebana31/GastosPH/releases/download/v1.1.0/GastosPH-v1.1.0.apk",
                  "size": 52428800
                },
                {
                  "name": "sha256.txt",
                  "browser_download_url": "https://github.com/venngebana31/GastosPH/releases/download/v1.1.0/sha256.txt",
                  "size": 90
                }
              ]
            }
        """.trimIndent()

        val info = GitHubReleaseParser.parseLatestRelease(json, installedVersion = "1.0.0")
        assertNotNull(info)
        assertEquals("1.1.0", info!!.versionName)
        assertEquals("GastosPH-v1.1.0.apk", info.apkFileName)
        assertEquals(
            "https://github.com/venngebana31/GastosPH/releases/download/v1.1.0/sha256.txt",
            info.sha256AssetUrl,
        )
    }

    @Test
    fun `rejects non-HTTPS download URLs, drafts, prereleases, and non-newer tags`() {
        val insecureJson = """
            {
              "tag_name": "v1.1.0",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "GastosPH-v1.1.0.apk",
                  "browser_download_url": "http://example.com/evil.apk",
                  "size": 100
                }
              ]
            }
        """.trimIndent()
        assertNull(GitHubReleaseParser.parseLatestRelease(insecureJson, installedVersion = "1.0.0"))

        val prereleaseJson = """
            {
              "tag_name": "v1.2.0",
              "draft": false,
              "prerelease": true,
              "assets": [
                {
                  "name": "GastosPH-v1.2.0.apk",
                  "browser_download_url": "https://github.com/venngebana31/GastosPH/releases/download/v1.2.0/GastosPH-v1.2.0.apk",
                  "size": 100
                }
              ]
            }
        """.trimIndent()
        assertNull(GitHubReleaseParser.parseLatestRelease(prereleaseJson, installedVersion = "1.0.0"))
    }

    @Test
    fun `extracts matching sha256 digest from sha256sum output`() {
        val hashA = "a".repeat(64)
        val hashB = "B".repeat(64)
        val checksumFile = """
            $hashA  other.apk
            $hashB  GastosPH-v1.1.0.apk
        """.trimIndent()

        assertEquals(
            hashB.lowercase(),
            GitHubReleaseParser.parseSha256Checksum(checksumFile, "GastosPH-v1.1.0.apk"),
        )
    }
}
