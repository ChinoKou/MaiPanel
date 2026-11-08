package io.github.chinokou.maipanel.feature.connection.ui.profiles

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.feature.connection.ui.ConnectionTestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 实例列表页的入口与状态表达（docs/ARCHITECTURE.md §6.1）。
 *
 * 删除集中在实例编辑页底部，列表只提供编辑入口与状态标签；已连接高亮要求实例是当前实例且会话
 * `Ready`，因此这里同时核对"当前但未连接"不出现已连接图标。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h800dp")
class ProfileListTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun addProfileOpensNewEditor() {
        var added: Boolean = false
        composeRule.setContent {
            MaiPreviewSurface {
                ProfileListScreen(
                    state = ProfileListUiState(items = listOf(item(id = "profile-1", isCurrent = true))),
                    onAddProfile = { added = true },
                    onEditProfile = {},
                    onSelectProfile = {},
                    onDismissFeedback = {},
                )
            }
        }

        composeRule.onNodeWithTag(ConnectionTestTags.PROFILE_ADD).performClick()

        assertTrue(added, "已有实例时仍能添加第二个实例")
    }

    @Test
    fun editEntryOpensEditorOfThatProfile() {
        var editedProfileId: String? = null
        composeRule.setContent {
            MaiPreviewSurface {
                ProfileListScreen(
                    state = ProfileListUiState(items = listOf(item(id = "profile-2"))),
                    onAddProfile = {},
                    onEditProfile = { id -> editedProfileId = id },
                    onSelectProfile = {},
                    onDismissFeedback = {},
                )
            }
        }

        composeRule.onNodeWithTag(ConnectionTestTags.PROFILE_EDIT_PREFIX + "profile-2").performClick()

        assertEquals("profile-2", editedProfileId, "编辑入口应带上对应实例 id")
    }

    @Test
    fun listHasNoDeleteEntry() {
        composeRule.setContent {
            MaiPreviewSurface {
                ProfileListScreen(
                    state = ProfileListUiState(items = listOf(item(id = "profile-3"))),
                    onAddProfile = {},
                    onEditProfile = {},
                    onSelectProfile = {},
                    onDismissFeedback = {},
                )
            }
        }

        composeRule.onNodeWithText("删除").assertDoesNotExist()
    }

    @Test
    fun emptyListShowsEmptyState() {
        composeRule.setContent {
            MaiPreviewSurface {
                ProfileListScreen(
                    state = ProfileListUiState(items = emptyList()),
                    onAddProfile = {},
                    onEditProfile = {},
                    onSelectProfile = {},
                    onDismissFeedback = {},
                )
            }
        }

        composeRule.onNodeWithText("还没有实例").assertIsDisplayed()
    }

    @Test
    fun connectedProfileShowsConnectedIcon() {
        composeRule.setContent {
            MaiPreviewSurface {
                ProfileListScreen(
                    state = ProfileListUiState(items = listOf(item(id = "profile-6", isCurrent = true))),
                    onAddProfile = {},
                    onEditProfile = {},
                    onSelectProfile = {},
                    onDismissFeedback = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("当前实例").assertIsDisplayed()
        composeRule.onNodeWithTag(ConnectionTestTags.PROFILE_STATUS_PREFIX + "profile-6", useUnmergedTree = true).assertExists()
    }

    @Test
    fun currentButNotReadyProfileShowsStatusTextOnly() {
        composeRule.setContent {
            MaiPreviewSurface {
                ProfileListScreen(
                    state =
                        ProfileListUiState(
                            items =
                                listOf(
                                    item(id = "profile-7", isCurrent = true, status = ProfileStatusUi.NeedsLogin),
                                ),
                        ),
                    onAddProfile = {},
                    onEditProfile = {},
                    onSelectProfile = {},
                    onDismissFeedback = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("当前实例").assertDoesNotExist()
        composeRule.onNodeWithText("等待登录").assertIsDisplayed()
    }

    @Test
    fun localWriteFailureIsShown() {
        composeRule.setContent {
            MaiPreviewSurface {
                ProfileListScreen(
                    state = ProfileListUiState(items = listOf(item(id = "profile-5")), localWriteFailed = true),
                    onAddProfile = {},
                    onEditProfile = {},
                    onSelectProfile = {},
                    onDismissFeedback = {},
                )
            }
        }

        composeRule.onNodeWithText("本机数据写入失败，请重试。页面上的输入已保留。").assertIsDisplayed()
    }

    private fun item(
        id: String,
        isCurrent: Boolean = false,
        status: ProfileStatusUi = if (isCurrent) ProfileStatusUi.Ready else ProfileStatusUi.NotCurrent,
    ): ProfileListItem =
        ProfileListItem(
            id = id,
            displayName = "实例 $id",
            address = "http://127.0.0.1:8001",
            isCurrent = isCurrent,
            status = status,
        )
}
