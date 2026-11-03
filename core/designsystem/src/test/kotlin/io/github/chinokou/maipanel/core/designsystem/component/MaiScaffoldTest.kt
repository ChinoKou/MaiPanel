package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 页面框架与顶部栏的语义（docs/ARCHITECTURE.md §11.3 第 3 条、§11.9 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiScaffoldTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun scaffoldPlacesTopBarAndContent() {
        composeRule.setContent {
            MaiTheme {
                MaiScaffold(
                    modifier = Modifier.fillMaxSize().testTag("mai-scaffold"),
                    topBar = { MaiTopBar(title = "实例概览", onBack = {}) },
                ) { padding ->
                    MaiText(
                        text = "内容区",
                        modifier = Modifier.padding(padding),
                    )
                }
            }
        }

        composeRule.onNodeWithTag("mai-scaffold").assertExists()
        // 顶部栏标题带 heading 语义，内容区文字留在内容槽内。
        composeRule
            .onNodeWithText("实例概览")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit))
        composeRule.onNodeWithText("内容区").assertExists()
    }
}
