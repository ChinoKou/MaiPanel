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

/** 实例列表页的入口与操作（docs/ARCHITECTURE.md §6.1）。 */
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
                    onRequestDelete = {},
                    onConfirmDelete = {},
                    onDismissDelete = {},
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
                    onRequestDelete = {},
                    onConfirmDelete = {},
                    onDismissDelete = {},
                    onDismissFeedback = {},
                )
            }
        }

        composeRule.onNodeWithTag(ConnectionTestTags.PROFILE_EDIT_PREFIX + "profile-2").performClick()

        assertEquals("profile-2", editedProfileId, "编辑入口应带上对应实例 id")
    }

    @Test
    fun deleteEntryAsksForConfirmation() {
        var deleteRequestedId: String? = null
        composeRule.setContent {
            MaiPreviewSurface {
                ProfileListScreen(
                    state = ProfileListUiState(items = listOf(item(id = "profile-3"))),
                    onAddProfile = {},
                    onEditProfile = {},
                    onSelectProfile = {},
                    onRequestDelete = { id -> deleteRequestedId = id },
                    onConfirmDelete = {},
                    onDismissDelete = {},
                    onDismissFeedback = {},
                )
            }
        }

        composeRule.onNodeWithTag(ConnectionTestTags.PROFILE_DELETE_PREFIX + "profile-3").performClick()

        assertEquals("profile-3", deleteRequestedId, "删除入口应带上对应实例 id")
    }

    @Test
    fun deleteConfirmationIsShown() {
        composeRule.setContent {
            MaiPreviewSurface {
                ProfileListScreen(
                    state = ProfileListUiState(items = listOf(item(id = "profile-4")), pendingDeleteId = "profile-4"),
                    onAddProfile = {},
                    onEditProfile = {},
                    onSelectProfile = {},
                    onRequestDelete = {},
                    onConfirmDelete = {},
                    onDismissDelete = {},
                    onDismissFeedback = {},
                )
            }
        }

        composeRule.onNodeWithText("删除实例").assertIsDisplayed()
        composeRule.onNodeWithText("删除后该实例的凭证与本机记录会被清除，服务端数据不受影响。").assertIsDisplayed()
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
                    onRequestDelete = {},
                    onConfirmDelete = {},
                    onDismissDelete = {},
                    onDismissFeedback = {},
                )
            }
        }

        composeRule.onNodeWithText("还没有实例").assertIsDisplayed()
    }

    @Test
    fun currentProfileIconHasDescription() {
        composeRule.setContent {
            MaiPreviewSurface {
                ProfileListScreen(
                    state = ProfileListUiState(items = listOf(item(id = "profile-6", isCurrent = true))),
                    onAddProfile = {},
                    onEditProfile = {},
                    onSelectProfile = {},
                    onRequestDelete = {},
                    onConfirmDelete = {},
                    onDismissDelete = {},
                    onDismissFeedback = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("当前实例").assertIsDisplayed()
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
                    onRequestDelete = {},
                    onConfirmDelete = {},
                    onDismissDelete = {},
                    onDismissFeedback = {},
                )
            }
        }

        composeRule.onNodeWithText("本机数据写入失败，请重试。页面上的输入已保留。").assertIsDisplayed()
    }

    private fun item(
        id: String,
        isCurrent: Boolean = false,
    ): ProfileListItem =
        ProfileListItem(
            id = id,
            displayName = "实例 $id",
            address = "http://127.0.0.1:8001",
            isCurrent = isCurrent,
            status = if (isCurrent) ProfileStatusUi.Ready else ProfileStatusUi.NotCurrent,
        )
}
