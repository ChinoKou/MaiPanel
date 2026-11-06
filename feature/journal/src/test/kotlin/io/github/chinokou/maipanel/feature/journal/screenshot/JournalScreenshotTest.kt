package io.github.chinokou.maipanel.feature.journal.screenshot

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.feature.journal.ui.journal.JournalScreen
import io.github.chinokou.maipanel.feature.journal.ui.journal.JournalUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 日志骨架的截图基线（docs/ARCHITECTURE.md §13 的界面测试行、§11.10 第 2 条）。
 *
 * compact 宽度下的 Monitor 模板：标题、返回与内容区的空状态。
 */
@RunWith(AndroidJUnit4::class)
class JournalScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun compactJournal() {
        capture(name = "compact-zh/journal")
    }

    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumCompactJournal() {
        capture(name = "millennium-compact-zh/journal", style = MaiThemeStyle.Millennium)
    }

    private fun capture(
        name: String,
        style: MaiThemeStyle = MaiThemeStyle.Original,
    ) {
        composeRule.setContent {
            Host(style = style) {
                JournalScreen(state = JournalUiState(), onBack = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("$name.png")
    }

    @Composable
    private fun Host(
        style: MaiThemeStyle,
        content: @Composable () -> Unit,
    ) {
        MaiTheme(style = style, darkTheme = false, dynamicColor = false) {
            content()
        }
    }

    private companion object {
        private const val COMPACT_ZH: String = "zh-rCN-w360dp-h900dp-mdpi"
    }
}
