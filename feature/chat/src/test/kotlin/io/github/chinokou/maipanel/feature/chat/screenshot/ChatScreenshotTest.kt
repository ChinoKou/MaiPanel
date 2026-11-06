package io.github.chinokou.maipanel.feature.chat.screenshot

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.feature.chat.ui.chat.ChatScreen
import io.github.chinokou.maipanel.feature.chat.ui.chat.ChatUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 聊天骨架的截图基线（docs/ARCHITECTURE.md §13 的界面测试行、§11.10 第 2 条）。
 *
 * compact 宽度下三个窗格显示同一空状态；基线同时覆盖深色主题。
 */
@RunWith(AndroidJUnit4::class)
class ChatScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactChat() {
        capture(darkTheme = false, name = "compact-zh/chat")
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactChatDark() {
        capture(darkTheme = true, name = "compact-zh/chat-dark")
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumCompactChat() {
        capture(darkTheme = false, name = "millennium-compact-zh/chat", style = MaiThemeStyle.Millennium)
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumCompactChatDark() {
        capture(darkTheme = true, name = "millennium-compact-dark/chat-dark", style = MaiThemeStyle.Millennium)
    }

    private fun capture(
        darkTheme: Boolean,
        name: String,
        style: MaiThemeStyle = MaiThemeStyle.Original,
    ) {
        composeRule.setContent {
            Host(darkTheme = darkTheme, style = style) {
                ChatScreen(state = ChatUiState(), onBack = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("$name.png")
    }

    @Composable
    private fun Host(
        darkTheme: Boolean,
        style: MaiThemeStyle,
        content: @Composable () -> Unit,
    ) {
        MaiTheme(style = style, darkTheme = darkTheme, dynamicColor = false) {
            content()
        }
    }

    private companion object {
        private const val COMPACT_ZH: String = "zh-rCN-w360dp-h900dp-mdpi"
    }
}
