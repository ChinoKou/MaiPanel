package io.github.chinokou.maipanel.core.ui.template

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.R.string.mai_action_back
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 监控模板的布局（docs/ARCHITECTURE.md §11.2）。
 *
 * 顶部是标题与返回，过滤器槽与内容区按调用方给出；没有返回回调时不显示返回按钮。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class MaiMonitorTemplateTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun titleFilterAndContentAreShown() {
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                MaiMonitorTemplate(
                    title = "实时日志",
                    onBack = {},
                    filterBar = { MaiText(text = "筛选栏") },
                    content = { MaiText(text = "内容区") },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("实时日志").assertIsDisplayed()
        composeRule.onNodeWithText("筛选栏").assertIsDisplayed()
        composeRule.onNodeWithText("内容区").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(context.getString(mai_action_back)).assertIsDisplayed()
    }

    @Test
    fun backButtonAndFilterSlotAreOptional() {
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                MaiMonitorTemplate(
                    title = "实时日志",
                    content = { MaiText(text = "内容区") },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("实时日志").assertIsDisplayed()
        composeRule.onNodeWithText("内容区").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(context.getString(mai_action_back)).assertDoesNotExist()
    }
}
