package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 卡片的标题语义与可点击卡片的触摸尺寸（docs/ARCHITECTURE.md §11.9 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun cardTitleIsHeadingAndClickableCardMeetsTouchTarget() {
        var clickCount: Int = 0
        composeRule.setContent {
            MaiTheme {
                Column {
                    MaiCard(title = "静态卡片") {
                        MaiText(text = "卡片内容")
                    }
                    MaiCard(
                        title = "可点击卡片",
                        onClick = { clickCount++ },
                        modifier = Modifier.testTag("mai-card"),
                    ) {
                        MaiText(text = "进入详情")
                    }
                }
            }
        }

        composeRule
            .onNodeWithText("静态卡片")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit))
        composeRule.onNodeWithText("卡片内容").assertExists()

        // 标记放在可点击节点上：角色由 clickable 的 role 参数给出，布局与触摸高度都不小于 48dp。
        val minPx: Float = with(composeRule.density) { 48.dp.toPx() }
        val card =
            composeRule
                .onNodeWithTag("mai-card")
                .assertHasClickAction()
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
                .assertHeightIsAtLeast(48.dp)
        assertTrue(
            "触摸高度不足 48dp",
            card
                .fetchSemanticsNode()
                .touchBoundsInRoot.size.height >= minPx,
        )
        card.performClick()
        assertEquals(1, clickCount)
        composeRule.onNodeWithText("进入详情").assertExists()
    }
}
