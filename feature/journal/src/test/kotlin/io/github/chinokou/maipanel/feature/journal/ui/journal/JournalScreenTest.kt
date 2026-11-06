package io.github.chinokou.maipanel.feature.journal.ui.journal

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.R.string.mai_action_back
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.feature.journal.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 日志骨架的页面行为（docs/ARCHITECTURE.md §7.2、§11.2）。
 *
 * 顶部是标题与返回，内容区显示空状态；骨架不出现输入框与筛选操作。
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class JournalScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun titleAndEmptyStateAreShown() {
        render()

        composeRule.onNodeWithText(context.getString(R.string.journal_area_title)).assertIsDisplayed()
        composeRule
            .onNode(hasText("日志端点接入后显示实时日志、筛选与跟随", substring = true))
            .assertIsDisplayed()
    }

    @Test
    fun skeletonHasNoInputFieldOrFilterAction() {
        render()

        assertTrue(
            composeRule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty(),
            "骨架不应出现输入框",
        )
        assertTrue(
            composeRule.onAllNodes(hasText("筛选") and hasClickAction()).fetchSemanticsNodes().isEmpty(),
            "骨架不应出现筛选操作",
        )
    }

    @Test
    fun backButtonInvokesTheCallback() {
        var backCount: Int = 0
        render(onBack = { backCount += 1 })

        composeRule
            .onNodeWithContentDescription(context.getString(mai_action_back))
            .performClick()

        assertEquals(1, backCount, "普通页面形态的返回按钮调用回调")
    }

    @Test
    fun topLevelFormHasNoBackButton() {
        render(onBack = null)

        composeRule.onNodeWithContentDescription(context.getString(mai_action_back)).assertDoesNotExist()
    }

    private fun render(onBack: (() -> Unit)? = {}) {
        composeRule.setContent {
            MaiTheme(darkTheme = false, dynamicColor = false) {
                JournalScreen(state = JournalUiState(), onBack = onBack)
            }
        }
        composeRule.waitForIdle()
    }
}
