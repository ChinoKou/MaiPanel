package io.github.chinokou.maipanel.core.contract.update

import io.github.chinokou.maipanel.core.common.update.AppUpdateChannel
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.contract.compat.CoreVersion
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** [ReleaseManifestParser] 与 [AppReleaseVersion] 的单元测试。 */
class ReleaseManifestTest {
    private val validSha: String = "a".repeat(64)

    @Test
    fun parsesValidManifestWithExcludedVersions() {
        val json =
            """
            {
              "schemaVersion": 1,
              "channel": "stable",
              "versionName": "0.2.0",
              "versionCode": 203000,
              "tagName": "v0.2.0",
              "commitSha": "0123456789abcdef",
              "publishedAt": "2026-12-09T00:00:00Z",
              "releaseUrl": "https://github.com/ChinoKou/MaiPanel/releases/tag/v0.2.0",
              "releaseNotes": "支持更多 Core 版本",
              "coreCompatibility": {
                "min": "1.3.19",
                "max": "1.4.5",
                "excluded": ["1.4.2"]
              },
              "assets": [
                {
                  "abi": "arm64-v8a",
                  "fileName": "MaiPanel-v0.2.0-arm64-v8a.apk",
                  "sha256": "$validSha",
                  "sizeBytes": 10485760
                },
                {
                  "abi": "universal",
                  "fileName": "MaiPanel-v0.2.0-universal.apk",
                  "sha256": "$validSha",
                  "sizeBytes": 31457280
                }
              ]
            }
            """.trimIndent()

        val parsed: ParsedReleaseManifest = assertNotNull(ReleaseManifestParser.parse(json))
        assertEquals(AppUpdateChannel.Stable, parsed.channel)
        assertEquals("0.2.0", parsed.versionName)
        assertEquals(203000L, parsed.versionCode)
        assertEquals(CoreSupport.Excluded, parsed.coreCompatibility.classify(CoreVersion.parse("1.4.2")))
        assertEquals(CoreSupport.Supported, parsed.coreCompatibility.classify(CoreVersion.parse("1.4.3")))
        assertEquals("arm64-v8a", parsed.selectAssetForAbis(listOf("arm64-v8a", "armeabi-v7a"))?.abi)
        assertEquals("universal", parsed.selectAssetForAbis(listOf("riscv64"))?.abi)
    }

    @Test
    fun rejectsHtmlErrorPageAndUnsafeAssets() {
        assertNull(ReleaseManifestParser.parse("<html><body>502 Bad Gateway</body></html>"))

        val traversalJson =
            """
            {
              "schemaVersion": 1,
              "channel": "nightly",
              "versionName": "0.0.1-nightly.20261209.abcd123",
              "versionCode": 13010,
              "tagName": "nightly",
              "releaseUrl": "https://github.com/ChinoKou/MaiPanel/releases/tag/nightly",
              "coreCompatibility": { "min": "1.3.19", "max": "1.3.19" },
              "assets": [
                { "abi": "arm64-v8a", "fileName": "MaiPanel-..evil.apk", "sha256": "$validSha", "sizeBytes": 100 }
              ]
            }
            """.trimIndent()
        assertNull(ReleaseManifestParser.parse(traversalJson))

        val badShaJson = traversalJson.replace("MaiPanel-..evil.apk", "MaiPanel-nightly-arm64-v8a.apk").replace(validSha, "not-a-sha")
        assertNull(ReleaseManifestParser.parse(badShaJson))
    }

    @Test
    fun comparesStableAndNightlyVersions() {
        assertNull(AppReleaseVersion.parse("0.0.2-alpha.1"))
        assertNull(AppReleaseVersion.parse("0.0.2-beta.1"))
        assertNull(AppReleaseVersion.parse("0.0.2-rc.1"))

        val release = assertNotNull(AppReleaseVersion.parse("0.0.2"))
        val nightly = assertNotNull(AppReleaseVersion.parse("0.0.2-nightly.20261209.0c9d4b7"))
        val nextRelease = assertNotNull(AppReleaseVersion.parse("0.0.3"))

        assertTrue(release < nightly)
        assertTrue(nightly < nextRelease)

        assertTrue(
            AppReleaseVersion.isRemoteNewer(
                currentVersionName = "0.0.1",
                currentVersionCode = 1992L,
                remoteVersionName = "0.0.1-nightly.20261209.0c9d4b7",
                remoteVersionCode = 10012L,
            ),
        )
        assertTrue(
            AppReleaseVersion.isRemoteNewer(
                currentVersionName = "0.0.1-nightly.20261209.ffffff0",
                currentVersionCode = 10012L,
                remoteVersionName = "0.0.1-nightly.20261209.0000001",
                remoteVersionCode = 10022L,
            ),
        )
        assertFalse(
            AppReleaseVersion.isRemoteNewer(
                currentVersionName = "0.0.2",
                currentVersionCode = 20002L,
                remoteVersionName = "0.0.1-nightly.20261209.0c9d4b7",
                remoteVersionCode = 10012L,
            ),
        )
    }
}
