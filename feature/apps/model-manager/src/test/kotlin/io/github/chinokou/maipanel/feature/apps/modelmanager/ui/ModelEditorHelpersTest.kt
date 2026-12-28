package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 模型编辑页远端标识筛选与前缀分离测试。 */
class ModelEditorHelpersTest {
    @Test
    fun filterPulledModelIdentifiersMatchesMultiTokenCaseInsensitive() {
        val models =
            listOf(
                "deepseek-ai/DeepSeek-V4.1-Flash",
                "MiniMaxAI/MiniMax-H3",
                "zai-org/GLM-5.3-Flash",
                "zai-org/GLM-5.3",
            )
        assertEquals(models, filterPulledModelIdentifiers(models, "   "))
        assertEquals(
            listOf("deepseek-ai/DeepSeek-V4.1-Flash", "zai-org/GLM-5.3-Flash"),
            filterPulledModelIdentifiers(models, "flash"),
        )
        assertEquals(
            listOf("zai-org/GLM-5.3-Flash"),
            filterPulledModelIdentifiers(models, "zai flash"),
        )
        assertEquals(emptyList(), filterPulledModelIdentifiers(models, "gpt-5"))
    }

    @Test
    fun splitModelIdentifierExtractsVendorPrefixWhenPresent() {
        assertEquals("deepseek-ai" to "DeepSeek-V4.1-Flash", splitModelIdentifier("deepseek-ai/DeepSeek-V4.1-Flash"))
        assertEquals("org" to "group/model-v1", splitModelIdentifier("org/group/model-v1"))
        val (noPrefix, plain) = splitModelIdentifier("gpt-4o")
        assertNull(noPrefix)
        assertEquals("gpt-4o", plain)
        val (leadingSlashPrefix, leadingSlash) = splitModelIdentifier("/invalid")
        assertNull(leadingSlashPrefix)
        assertEquals("/invalid", leadingSlash)
    }
}
