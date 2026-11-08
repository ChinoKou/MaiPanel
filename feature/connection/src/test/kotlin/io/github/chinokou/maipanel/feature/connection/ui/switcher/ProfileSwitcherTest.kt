package io.github.chinokou.maipanel.feature.connection.ui.switcher

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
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

/**
 * 实例切换面板的条目与两个入口（docs/ARCHITECTURE.md §10.2）。
 *
 * 面板提供添加实例与管理实例，服务器维护在实例编辑页完成，因此面板不再有访问令牌管理入口。
 */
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
                    onManageProfiles = {},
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
                    onManageProfiles = {},
                )
            }
        }

        composeRule.onNodeWithText("已连接").assertIsDisplayed()
    }

    @Test
    fun manageProfilesEntryOpensInstanceList() {
        var opened: Boolean = false
        composeRule.setContent {
            MaiPreviewSurface {
                ProfileSwitcherScreen(
                    state = ProfileSwitcherUiState(items = listOf(item(id = "profile-1"))),
                    onSelectProfile = {},
                    onAddProfile = {},
                    onManageProfiles = { opened = true },
                )
            }
        }

        composeRule.onNodeWithTag(ConnectionTestTags.SWITCHER_MANAGE_PROFILES).performClick()

        assertTrue(opened, "面板应能打开管理实例")
    }

    @Test
    fun addProfileIsAlwaysAvailable() {
        var added: Boolean = false
        composeRule.setContent {
            MaiPreviewSurface {
                ProfileSwitcherScreen(
                    state = ProfileSwitcherUiState(items = emptyList()),
                    onSelectProfile = {},
                    onAddProfile = { added = true },
                    onManageProfiles = {},
                )
            }
        }

        composeRule.onNodeWithTag(ConnectionTestTags.SWITCHER_ADD).performClick()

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
