package io.github.chinokou.maipanel.core.ui.log

import androidx.compose.ui.graphics.Color
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 日志模块颜色解析与对比度保障测试（docs/ARCHITECTURE.md §11.5）。 */
class LogContrastColorTest {
    @Test
    fun parsesHexVariantsAndRejectsInvalidInput() {
        assertEquals(Color(0xFF00FFAA), parseHexColorOrNull("#00FFAA"))
        assertEquals(Color(0xFFAA5500), parseHexColorOrNull("a50"))
        assertEquals(Color(0x80123456), parseHexColorOrNull("#80123456"))
        assertNull(parseHexColorOrNull("not-a-color"))
        assertNull(parseHexColorOrNull(""))
    }

    @Test
    fun extremeColorsAreAdjustedToMeetMinimumContrastOnDarkAndLightSurfaces() {
        val darkScope = Color(0xFF12161E)
        val lightScope = Color(0xFFF3F6FA)

        val darkBlue = Color(0xFF0E1433)
        val brightYellow = Color(0xFFFFFF66)

        val adjustedOnDark: Color = ensureContrastOnSurface(darkBlue, darkScope)
        assertTrue(contrastRatio(adjustedOnDark, darkScope) >= 4.5f)

        val adjustedOnLight: Color = ensureContrastOnSurface(brightYellow, lightScope)
        assertTrue(contrastRatio(adjustedOnLight, lightScope) >= 4.5f)
    }
}
