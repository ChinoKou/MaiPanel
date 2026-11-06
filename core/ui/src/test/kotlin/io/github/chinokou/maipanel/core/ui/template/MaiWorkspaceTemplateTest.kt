package io.github.chinokou.maipanel.core.ui.template

import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 工作区模板的窗格切换（docs/ARCHITECTURE.md §11.2、§11.9 第 3 条）。
 *
 * compact 宽度用窗格切换按钮逐级进入，初始窗格是列表；按钮以 `selected` 语义表达当前窗格。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class MaiWorkspaceTemplateTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun paneSelectorStartsAtTheListAndMarksTheCurrentPane() {
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                MaiWorkspaceTemplate(
                    title = "工作区",
                    list = { MaiText(text = "目录内容") },
                    editor = { MaiText(text = "编辑器内容") },
                    detail = { MaiText(text = "详情内容") },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNode(hasText("目录") and hasClickAction()).assertIsSelected()
        composeRule.onNode(hasText("编辑器") and hasClickAction()).assertIsNotSelected()
        composeRule.onNode(hasText("目录内容")).assertExists()

        composeRule.onNode(hasText("编辑器") and hasClickAction()).performClick()
        composeRule.waitForIdle()

        composeRule.onNode(hasText("编辑器") and hasClickAction()).assertIsSelected()
        composeRule.onNode(hasText("目录") and hasClickAction()).assertIsNotSelected()
        composeRule.onNode(hasText("编辑器内容")).assertExists()
    }

    @Test
    fun initialPaneCanBeTheEditor() {
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                MaiWorkspaceTemplate(
                    title = "工作区",
                    initialPane = MaiWorkspacePane.Editor,
                    list = { MaiText(text = "目录内容") },
                    editor = { MaiText(text = "编辑器内容") },
                    detail = { MaiText(text = "详情内容") },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNode(hasText("编辑器") and hasClickAction()).assertIsSelected()
        composeRule.onNode(hasText("编辑器内容")).assertExists()
    }
}
