package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 图标按钮与装饰图标的内容描述与触摸尺寸（docs/ARCHITECTURE.md §11.9 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiIconButtonTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun iconButtonMeetsMinimumTouchTarget() {
        composeRule.setContent {
            MaiTheme {
                Column {
                    MaiIconButton(
                        icon = MaiIcons.Action.delete,
                        contentDescription = "删除",
                        onClick = {},
                        modifier = Modifier.testTag("mai-icon-button"),
                    )
                    MaiIconButton(
                        icon = MaiIcons.Navigation.close,
                        contentDescription = "关闭",
                        onClick = {},
                        size = MaiButtonSize.Small,
                        style = MaiButtonStyle.Text,
                        modifier = Modifier.testTag("mai-text-icon-button"),
                    )
                    MaiInlineIconButton(
                        icon = MaiIcons.Navigation.close,
                        contentDescription = "行内关闭",
                        onClick = {},
                        modifier = Modifier.testTag("mai-inline-icon-button"),
                    )
                    MaiIcon(
                        ref = MaiIcons.Status.info,
                        contentDescription = null,
                        modifier = Modifier.testTag("mai-decorative-icon"),
                    )
                }
            }
        }

        // 标记放在可点击节点上，尺寸断言针对同一个节点；角色由 Material3 的 Button/clickable 给出。
        composeRule
            .onNodeWithTag("mai-icon-button")
            .assertHasClickAction()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertContentDescriptionEquals("删除")
            .assertHeightIsAtLeast(48.dp)
            .assertTouchHeightIsEqualTo(48.dp)
        composeRule
            .onNodeWithTag("mai-text-icon-button")
            .assertHasClickAction()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertContentDescriptionEquals("关闭")
            .assertHeightIsAtLeast(48.dp)
            .assertTouchHeightIsEqualTo(48.dp)
        composeRule
            .onNodeWithTag("mai-inline-icon-button", useUnmergedTree = true)
            .assertWidthIsEqualTo(22.dp)
            .assertHeightIsEqualTo(22.dp)
        composeRule
            .onNode(hasClickAction() and hasAnyDescendant(hasContentDescription("行内关闭")), useUnmergedTree = true)
            .assertHeightIsAtLeast(48.dp)
            .assertTouchHeightIsEqualTo(48.dp)
        composeRule
            .onNodeWithTag("mai-decorative-icon")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
    }
}
