package io.github.chinokou.maipanel.tools.contractextract

import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertTrue

/**
 * 保护所有消费服务端契约的业务模块均已接入 `prepareCoreReplay` 回放注册表，
 * 并且对应的测试类真实存在且消费了入库 `Fixtures.read(...)` 样本。
 */
class ReplayCoverageGuardTest {
    @Test
    fun allServerConsumingFeatureModulesAreRegisteredInPrepareCoreReplay() {
        val root = locateRepoRoot()
        val settingsText = Files.readString(root.resolve("settings.gradle.kts"))
        val buildScriptText = Files.readString(root.resolve("tools/contract-extract/build.gradle.kts"))

        val includedModules =
            Regex("""include\(\s*"([^"]+)"\s*\)""")
                .findAll(settingsText)
                .map { it.groupValues[1] }
                .toList()

        val requiredFeatureModules =
            includedModules.filter { module ->
                (module.startsWith(":feature:apps:") || module.startsWith(":feature:panel:")) &&
                    module !in LOCAL_ONLY_FEATURE_MODULES
            }
        assertTrue(requiredFeatureModules.isNotEmpty(), "未从 settings.gradle.kts 解析出业务模块")

        val registeredPairs =
            Regex(""""(:[^"]+)"\s+to\s+"([^"]+)"""")
                .findAll(buildScriptText)
                .map { it.groupValues[1] to it.groupValues[2] }
                .toList()
        val registeredByModule = registeredPairs.groupBy(keySelector = { it.first }, valueTransform = { it.second })

        val missingModules = requiredFeatureModules.filter { it !in registeredByModule }
        assertTrue(
            missingModules.isEmpty(),
            "以下业务模块尚未在 tools/contract-extract/build.gradle.kts 的 replaySuites 中登记回放测试：$missingModules",
        )

        registeredPairs.forEach { (module, relativeClassName) ->
            val moduleDir = root.resolve(module.removePrefix(":").replace(':', '/'))
            val expectedTestFile: Path =
                moduleDir.resolve(
                    "src/test/kotlin/io/github/chinokou/maipanel/${relativeClassName.replace('.', '/')}.kt",
                )
            assertTrue(
                Files.isRegularFile(expectedTestFile),
                "prepareCoreReplay 登记的测试类不存在：$module -> $relativeClassName（期望文件：$expectedTestFile）",
            )
            val source = Files.readString(expectedTestFile)
            assertTrue(
                source.contains("Fixtures.read("),
                "回放测试类必须通过 Fixtures.read(...) 消费真实采集样本：$expectedTestFile",
            )
            assertTrue(
                source.contains("-real\""),
                "回放测试类至少应消费一份 *-real 真实样本：$expectedTestFile",
            )
        }
    }

    private companion object {
        /** 纯本机面板模块，不直接消费 MaiBotCore 服务端契约。 */
        private val LOCAL_ONLY_FEATURE_MODULES: Set<String> = setOf(":feature:panel:settings")
    }
}
