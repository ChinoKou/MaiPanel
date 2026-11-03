package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 导航栏的选中语义与选择回调（docs/ARCHITECTURE.md §11.9 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val items: List<MaiNavigationItem> =
        listOf(
            MaiNavigationItem(id = "overview", label = "概览", icon = MaiIcons.Domain.statistics),
            MaiNavigationItem(id = "connection", label = "连接", icon = MaiIcons.Domain.connection),
            MaiNavigationItem(id = "chat", label = "聊天", icon = MaiIcons.Domain.chat),
        )

    @Test
    fun navigationMarksSelectedItemAndReportsSelection() {
        var selectedId: String = "connection"
        composeRule.setContent {
            MaiTheme {
                MaiNavigation(
                    items = items,
                    selectedId = selectedId,
                    onSelect = { id -> selectedId = id },
                    modifier = Modifier.testTag("mai-navigation"),
                )
            }
        }

        composeRule.onNodeWithText("连接").assertIsSelected().assertHasClickAction()
        composeRule.onNodeWithText("概览").assertIsNotSelected()
        composeRule.onNodeWithText("聊天").performClick()
        assertEquals("chat", selectedId)
    }
}
