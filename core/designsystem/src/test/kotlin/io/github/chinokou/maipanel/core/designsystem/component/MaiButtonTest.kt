package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 按钮的触摸尺寸与角色（docs/ARCHITECTURE.md §11.4 第 3 条、§11.9 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiButtonTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun buttonMeetsMinimumTouchTarget() {
        composeRule.setContent {
            MaiTheme {
                MaiButton(
                    text = "保存",
                    onClick = {},
                    modifier = Modifier.testTag("mai-button"),
                )
            }
        }

        // 标记放在可点击节点上，尺寸断言针对同一个节点；角色由 Material3 的 Button 给出。
        composeRule
            .onNodeWithTag("mai-button")
            .assertHasClickAction()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assertHeightIsAtLeast(48.dp)
            .assertTouchHeightIsEqualTo(48.dp)
    }
}
