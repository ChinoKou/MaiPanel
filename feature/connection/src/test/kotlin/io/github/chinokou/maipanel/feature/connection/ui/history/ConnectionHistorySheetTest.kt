package io.github.chinokou.maipanel.feature.connection.ui.history

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.feature.connection.ui.ConnectionTestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 历史连接面板的条目与选择（docs/ARCHITECTURE.md §10.1）。 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h800dp")
class ConnectionHistorySheetTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun selectingAnItemPassesItsProfileId() {
        var selected: String? = null
        val state =
            ConnectionHistoryUiState(
                items =
                    listOf(
                        ConnectionHistoryItemUi(
                            id = "profile-1",
                            displayName = "家里的 MaiBot",
                            address = "http://192.168.1.2:8001",
                            autoLogin = true,
                            current = true,
                        ),
                        ConnectionHistoryItemUi(
                            id = "profile-2",
                            displayName = "办公室的 MaiBot",
                            address = "https://maibot.example.com",
                            autoLogin = false,
                            current = false,
                        ),
                    ),
            )
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                MaiPreviewSurface {
                    ConnectionHistorySheet(
                        state = state,
                        onSelect = { id -> selected = id },
                        onDismiss = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("历史连接").assertIsDisplayed()
        composeRule.onNodeWithTag(ConnectionTestTags.HISTORY_ITEM_PREFIX + "profile-2").performClick()

        assertEquals("profile-2", selected, "选中条目应把实例 id 交给登录页")
    }

    @Test
    fun newConnectionPassesNull() {
        var selected: String? = "profile-1"
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                MaiPreviewSurface {
                    ConnectionHistorySheet(
                        state = ConnectionHistoryUiState(),
                        onSelect = { id -> selected = id },
                        onDismiss = {},
                    )
                }
            }
        }

        composeRule.onNodeWithTag(ConnectionTestTags.HISTORY_NEW).performClick()

        assertNull(selected, "新建连接应把 null 交给登录页")
    }
}
