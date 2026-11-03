package io.github.chinokou.maipanel.feature.connection.ui.switcher

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.feature.connection.ui.ConnectionTestTags
import io.github.chinokou.maipanel.feature.connection.ui.profiles.ProfileListItem
import io.github.chinokou.maipanel.feature.connection.ui.profiles.ProfileStatusUi
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 实例切换面板的条目与访问令牌入口（docs/ARCHITECTURE.md §10.2）。 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h800dp")
class ProfileSwitcherTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun clickingEntrySelectsThatProfile() {
        var selectedId: String? = null
        composeRule.setContent {
            MaiPreviewSurface {
                ProfileSwitcherScreen(
                    state = ProfileSwitcherUiState(items = listOf(item(id = "profile-1"), item(id = "profile-2"))),
                    onSelectProfile = { id -> selectedId = id },
                    onAddProfile = {},
                    onManageToken = {},
                )
            }
        }

        composeRule.onNodeWithTag(ConnectionTestTags.SWITCHER_ITEM_PREFIX + "profile-2").performClick()

        assertEquals("profile-2", selectedId, "点击条目切换到该实例")
    }

    @Test
    fun currentProfileShowsStatus() {
        composeRule.setContent {
            MaiPreviewSurface {
                ProfileSwitcherScreen(
                    state =
                        ProfileSwitcherUiState(
                            items = listOf(item(id = "profile-1", isCurrent = true, status = ProfileStatusUi.Ready)),
                        ),
                    onSelectProfile = {},
                    onAddProfile = {},
                    onManageToken = {},
                )
            }
        }

        composeRule.onNodeWithText("已连接").assertIsDisplayed()
    }

    @Test
    fun tokenEntryIsHiddenWithoutAuthenticatedSession() {
        composeRule.setContent {
            MaiPreviewSurface {
                ProfileSwitcherScreen(
                    state = ProfileSwitcherUiState(items = listOf(item(id = "profile-1")), canManageToken = false),
                    onSelectProfile = {},
                    onAddProfile = {},
                    onManageToken = {},
                )
            }
        }

        composeRule.onAllNodesWithTag(ConnectionTestTags.SWITCHER_MANAGE_TOKEN).assertCountEquals(0)
    }

    @Test
    fun tokenEntryOpensManagement() {
        var opened: Boolean = false
        composeRule.setContent {
            MaiPreviewSurface {
                ProfileSwitcherScreen(
                    state = ProfileSwitcherUiState(items = listOf(item(id = "profile-1")), canManageToken = true),
                    onSelectProfile = {},
                    onAddProfile = {},
                    onManageToken = { opened = true },
                )
            }
        }

        composeRule.onNodeWithTag(ConnectionTestTags.SWITCHER_MANAGE_TOKEN).performClick()

        assertTrue(opened, "已鉴权时应能打开访问令牌管理")
    }

    @Test
    fun addProfileIsAlwaysAvailable() {
        var added: Boolean = false
        composeRule.setContent {
            MaiPreviewSurface {
                ProfileSwitcherScreen(
                    state = ProfileSwitcherUiState(items = emptyList(), canManageToken = false),
                    onSelectProfile = {},
                    onAddProfile = { added = true },
                    onManageToken = {},
                )
            }
        }

        composeRule.onNodeWithText("添加实例").performClick()

        assertTrue(added, "切换器始终提供添加实例")
    }

    private fun item(
        id: String,
        isCurrent: Boolean = false,
        status: ProfileStatusUi = ProfileStatusUi.NotCurrent,
    ): ProfileListItem =
        ProfileListItem(
            id = id,
            displayName = "实例 $id",
            address = "http://127.0.0.1:8001",
            isCurrent = isCurrent,
            status = status,
        )
}
