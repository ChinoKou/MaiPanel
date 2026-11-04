package io.github.chinokou.maipanel.core.ui.hex

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 十六进制查看（docs/ARCHITECTURE.md §7.4 第 2 条、§11.5）。
 *
 * 有符号字节按无符号整数格式化；每行宽度一致；空数组显示空状态。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN")
class MaiHexViewTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun negativeBytesUseTwoHexDigitsAndPrintableAscii() {
        val bytes: ByteArray = byteArrayOf(0x00, 0x41, 0xFF.toByte(), 0x7F, 0x80.toByte())

        val lines: List<String> = hexDumpText(bytes).split('\n')

        assertEquals(1, lines.size)
        assertEquals("00000000", lines.single().take(8))
        assertEquals("00 41 FF 7F 80", lines.single().substring(10, 24))
        assertTrue("ASCII 列与字节内容不一致：${lines.single()}", lines.single().trimEnd().endsWith(".A..."))
        assertTrue("负值的字节没有先与 0xFF 求与", !lines.single().contains("FFFFFFFF"))
    }

    @Test
    fun everyRowHasTheSameWidth() {
        val bytes: ByteArray = ByteArray(20) { index -> index.toByte() }

        val lines: List<String> = hexDumpText(bytes).split('\n')

        assertEquals(2, lines.size)
        assertEquals(lines[0].length, lines[1].length)
        assertTrue(lines[0].startsWith("00000000  "))
        assertTrue(lines[1].startsWith("00000010  "))
    }

    @Test
    fun emptyBytesGiveEmptyText() {
        assertEquals("", hexDumpText(ByteArray(0)))
    }

    @Test
    fun emptyViewShowsEmptyState() {
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                MaiHexView(bytes = ByteArray(0))
            }
        }

        composeRule.onNodeWithText("没有可显示的字节").assertExists()
    }

    @Test
    fun viewRendersRows() {
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                MaiHexView(bytes = "MaiPanel".encodeToByteArray())
            }
        }

        composeRule.onRoot().assertExists()
        composeRule.onNodeWithText("00000000  4D 61 69 50 61 6E 65 6C", substring = true).assertExists()
    }
}
