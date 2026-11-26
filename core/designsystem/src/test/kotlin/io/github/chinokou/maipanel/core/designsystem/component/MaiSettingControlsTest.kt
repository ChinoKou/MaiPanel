package io.github.chinokou.maipanel.core.designsystem.component

import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** [MaiChoiceOption] 转换与分段条目纯逻辑测试。 */
class MaiSettingControlsTest {
    @Test
    fun selectOptionConvertsToChoiceOptionPreservingMetadata() {
        val raw =
            listOf(
                MaiSelectOption(id = "7", label = "最近 7 天", description = "仅保留最近一周记录", enabled = true),
                MaiSelectOption(id = "0", label = "永久", description = null, enabled = false),
            )

        val converted = raw.toChoiceOptions()

        assertEquals(2, converted.size)
        assertEquals("7", converted[0].id)
        assertEquals("最近 7 天", converted[0].label)
        assertEquals("仅保留最近一周记录", converted[0].description)
        assertTrue(converted[0].enabled)
        assertEquals("0", converted[1].id)
        assertFalse(converted[1].enabled)
    }

    @Test
    fun segmentedOptionHoldsOptionalIconAndStatus() {
        val option =
            MaiSegmentedOption(
                id = "dark",
                label = "深色",
                icon = MaiIcons.Domain.theme,
                status = MaiStatus.Info,
            )

        assertEquals("dark", option.id)
        assertEquals("深色", option.label)
        assertEquals(MaiStatus.Info, option.status)
    }
}
