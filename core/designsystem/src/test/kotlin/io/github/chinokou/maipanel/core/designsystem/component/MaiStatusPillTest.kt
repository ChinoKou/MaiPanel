package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 状态标签的状态语义与图标（docs/ARCHITECTURE.md §11.4 第 2 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiStatusPillTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun statusPillCarriesState() {
        composeRule.setContent {
            MaiTheme {
                MaiStatusPill(
                    text = "运行中",
                    status = MaiStatus.Success,
                    modifier = Modifier.testTag("mai-status-pill"),
                )
            }
        }

        composeRule
            .onNodeWithTag("mai-status-pill")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "运行中"))
        composeRule
            .onNodeWithTag(MaiTestTags.STATUS_PILL_ICON, useUnmergedTree = true)
            .assertIsDisplayed()
    }
}
