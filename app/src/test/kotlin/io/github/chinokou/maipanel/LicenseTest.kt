package io.github.chinokou.maipanel

import io.github.chinokou.maipanel.feature.panel.settings.ui.legal.LicenseCatalog
import io.github.chinokou.maipanel.feature.panel.settings.ui.legal.RuntimeLicense
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.test.assertContentEquals

/**
 * 运行时依赖清单与许可映射（docs/ARCHITECTURE.md §11.5）。
 *
 * 清单由 `:app` 的 `generateRuntimeLibraries` 任务生成到构建目录，测试读取任务输出；每个构件都必须有
 * 映射，每种被引用的许可都有非空文本。
 */
class LicenseTest {
    private val root: File = File(checkNotNull(System.getProperty("maipanel.rootDir")) { "缺少 maipanel.rootDir 系统属性" })

    private val runtimeLibraries: File =
        File(checkNotNull(System.getProperty("maipanel.runtimeLibraries")) { "缺少 maipanel.runtimeLibraries 系统属性" })

    @Test
    fun generatedListContainsSortedUniqueArtifactsWithoutVersions() {
        val artifacts: List<String> = artifacts()

        assertTrue("运行时依赖清单不能为空", artifacts.isNotEmpty())
        assertEquals("清单不能有重复项", artifacts.distinct(), artifacts)
        assertContentEquals(artifacts.sorted(), artifacts, "清单按字母顺序排列")
        artifacts.forEach { artifact ->
            assertTrue(
                "构件 $artifact 只应写成 group:name，不含版本号",
                Regex("^[a-z0-9_.\\-]+:[a-z0-9_.\\-]+$").matches(artifact),
            )
        }
    }

    @Test
    fun everyArtifactHasALicenseMapping() {
        artifacts().forEach { artifact ->
            assertNotNull("构件 $artifact 没有许可映射", LicenseCatalog.licenseFor(artifact))
        }
    }

    @Test
    fun licenseMappingUsesGroupDefaults() {
        assertEquals(RuntimeLicense.Mit, LicenseCatalog.licenseFor("io.github.huarangmeng:codehighlight-parser-android"))
        assertEquals(RuntimeLicense.Bsd2, LicenseCatalog.licenseFor("org.commonmark:commonmark"))
        assertEquals(RuntimeLicense.Apache2, LicenseCatalog.licenseFor("androidx.core:core"))
    }

    @Test
    fun everyReferencedLicenseHasANonEmptyText() {
        val licenses: Set<RuntimeLicense> =
            LicenseCatalog
                .groupByLicense(artifacts())
                .mapNotNull { (license, _) -> license }
                .toSet()

        assertTrue("至少引用一种许可", licenses.isNotEmpty())
        licenses.forEach { license ->
            val text: File = File(root, "feature/panel/settings/src/main/assets/${license.textAsset}")
            assertTrue("${license.licenseName} 的授权文本缺失：${text.path}", text.isFile)
            assertTrue("${license.licenseName} 的授权文本为空", text.readText().isNotBlank())
        }
    }

    private fun artifacts(): List<String> =
        runtimeLibraries
            .readLines()
            .map { line -> line.trim() }
            .filter { line -> line.isNotEmpty() }
}
