package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 列表行的合并语义、角色与触摸尺寸（docs/ARCHITECTURE.md §11.9 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiListRowTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun listRowMergesSemantics() {
        composeRule.setContent {
            MaiTheme {
                MaiListRow(
                    title = "主文字",
                    subtitle = "副文字",
                    onClick = {},
                    modifier = Modifier.testTag("mai-list-row"),
                )
            }
        }

        // 标记放在可点击节点上，一行合并成一个节点；整行是一次操作，角色由 clickable 的 role 参数给出。
        val minPx: Float = with(composeRule.density) { 48.dp.toPx() }
        val row =
            composeRule
                .onNodeWithTag("mai-list-row")
                .assertHasClickAction()
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
                .assertTextContains("主文字")
                .assertTextContains("副文字")
                .assertHeightIsAtLeast(48.dp)
        assertTrue(
            "触摸高度不足 48dp",
            row
                .fetchSemanticsNode()
                .touchBoundsInRoot.size.height >= minPx,
        )
    }
}
