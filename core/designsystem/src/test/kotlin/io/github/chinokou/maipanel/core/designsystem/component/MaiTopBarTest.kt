package io.github.chinokou.maipanel.core.designsystem.component

import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 顶部栏的标题、返回与操作语义（docs/ARCHITECTURE.md §11.9 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiTopBarTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun topBarExposesHeadingBackAndActions() {
        var backCount: Int = 0
        composeRule.setContent {
            MaiTheme {
                MaiTopBar(
                    title = "连接设置",
                    modifier = Modifier.testTag("mai-top-bar"),
                    onBack = { backCount++ },
                    actions = { Text(text = "保存") },
                )
            }
        }

        val backDescription: String = ApplicationProvider.getApplicationContext<Context>().getString(R.string.mai_action_back)

        composeRule
            .onNodeWithText("连接设置")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit))
        composeRule.onNodeWithContentDescription(backDescription).assertExists().performClick()
        assertEquals(1, backCount)
        composeRule.onNodeWithText("保存").assertExists()
    }
}
