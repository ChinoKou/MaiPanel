package io.github.chinokou.maipanel.feature.apps.logs.domain

import io.github.chinokou.maipanel.feature.apps.logs.data.StoredLogEntry
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 模块别名映射、配色兜底与文本格式化测试。 */
class LogsModuleAliasesTest {
    @Test
    fun resolveDisplayNamePrefersDistinctBackendNameThenAliasesAndPrefixes() {
        assertEquals(
            "自定义插件名称",
            LogsModuleAliases.resolveDisplayName(module = "replyer", backendDisplayName = "自定义插件名称"),
        )
        assertEquals(
            "言语",
            LogsModuleAliases.resolveDisplayName(module = "replyer", backendDisplayName = null),
        )
        assertEquals(
            "言语",
            LogsModuleAliases.resolveDisplayName(module = "replyer", backendDisplayName = "replyer"),
        )
        assertEquals(
            "文件变更监控",
            LogsModuleAliases.resolveDisplayName(module = "venv.lib.site-packages.watchfiles.main", backendDisplayName = null),
        )
        assertEquals(
            "插件运行器",
            LogsModuleAliases.resolveDisplayName(module = "_maibot_plugin_custom_mod", backendDisplayName = ""),
        )
        assertEquals(
            "插件运行器",
            LogsModuleAliases.resolveDisplayName(module = "<runner>", backendDisplayName = null),
        )
        assertEquals(
            "unknown_mod",
            LogsModuleAliases.resolveDisplayName(module = "unknown_mod", backendDisplayName = null),
        )
    }

    @Test
    fun resolveColorAndBoldFallsBackToBackendPresets() {
        assertEquals("#123456", LogsModuleAliases.resolveColorHex(module = "main", backendColorHex = "#123456"))
        assertEquals("#ffffff", LogsModuleAliases.resolveColorHex(module = "main", backendColorHex = null))
        assertTrue(LogsModuleAliases.resolveBold(module = "main", backendBold = null))
        assertFalse(LogsModuleAliases.resolveBold(module = "main", backendBold = false))
        assertNull(LogsModuleAliases.resolveColorHex(module = "unregistered_mod", backendColorHex = null))
    }

    @Test
    fun extractTimeOnlyAndFormatExportTextMatchDashboardFormat() {
        assertEquals("14:05:09", LogsModuleAliases.extractTimeOnly("2026-11-18 14:05:09"))
        assertEquals("09:00:01", LogsModuleAliases.extractTimeOnly("2026-11-18T09:00:01.123"))

        val formatted: String =
            LogsModuleAliases.formatExportText(
                listOf(
                    StoredLogEntry(
                        id = "1",
                        timestamp = "2026-11-18 14:05:09",
                        level = "info",
                        module = "replyer",
                        message = "已发送回复",
                    ),
                    StoredLogEntry(
                        id = "2",
                        timestamp = "2026-11-18 14:05:10",
                        level = "ERROR",
                        module = "llm_api",
                        message = "模型请求超时",
                    ),
                ),
            )
        assertEquals(
            "2026-11-18 14:05:09 [INFO    ] [replyer] 已发送回复\n" +
                "2026-11-18 14:05:10 [ERROR   ] [llm_api] 模型请求超时",
            formatted,
        )
    }
}
