package io.github.chinokou.maipanel.core.contract.update

import io.github.chinokou.maipanel.core.common.update.AppUpdateChannel
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibilityRule
import io.github.chinokou.maipanel.core.contract.compat.CoreVersion
import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** [ReleaseManifestGenerator] 生成产物与 [ReleaseManifestParser] 往返一致性测试。 */
class ReleaseManifestGeneratorTest {
    @Test
    fun generatesValidManifestAndSha256Sums() {
        val tempDir: Path = Files.createTempDirectory("maipanel-manifest-test")
        try {
            Files.write(tempDir.resolve("MaiPanel-v0.2.0-arm64-v8a.apk"), "arm64-bytes".toByteArray())
            Files.write(tempDir.resolve("MaiPanel-v0.2.0-universal.apk"), "universal-bytes".toByteArray())

            val rule =
                CoreCompatibilityRule(
                    minSupported = requireNotNull(CoreVersion.parse("1.3.19")),
                    maxSupported = requireNotNull(CoreVersion.parse("1.4.5")),
                    excludedVersions = setOf(requireNotNull(CoreVersion.parse("1.4.2"))),
                )
            val artifacts: GeneratedReleaseArtifacts =
                ReleaseManifestGenerator.generate(
                    ReleaseManifestGenerationInput(
                        channel = "stable",
                        versionName = "0.2.0",
                        baseVersionCode = 2_003_000L,
                        tagName = "v0.2.0",
                        commitSha = "0c9d4b7",
                        publishedAt = "2026-12-09T00:00:00Z",
                        releaseUrl = "https://github.com/ChinoKou/MaiPanel/releases/tag/v0.2.0",
                        distDir = tempDir,
                        compatibilityRule = rule,
                    ),
                )

            val parsed: ParsedReleaseManifest = assertNotNull(ReleaseManifestParser.parse(artifacts.manifestJson))
            assertEquals(AppUpdateChannel.Stable, parsed.channel)
            assertEquals("0.2.0", parsed.versionName)
            assertEquals(2_003_000L, parsed.versionCode)
            assertEquals(2, parsed.assets.size)
            assertEquals(2_003_002L, parsed.assets.first { it.abi == "arm64-v8a" }.versionCode)
            assertEquals(2_003_000L, parsed.assets.first { it.abi == "universal" }.versionCode)
            assertEquals(rule, parsed.coreCompatibility)

            assertTrue(artifacts.sha256SumsText.contains("MaiPanel-v0.2.0-arm64-v8a.apk"))
            assertTrue(artifacts.sha256SumsText.contains("MaiPanel-v0.2.0-universal.apk"))
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }
}
