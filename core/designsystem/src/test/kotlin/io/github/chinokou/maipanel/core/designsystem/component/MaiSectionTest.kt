package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 分组的标题语义（docs/ARCHITECTURE.md §11.9 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiSectionTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun sectionTitleIsHeading() {
        composeRule.setContent {
            MaiTheme {
                MaiSection(
                    title = "基础设置",
                    modifier = Modifier.testTag("mai-section"),
                ) {
                    MaiText(text = "内容")
                }
            }
        }

        composeRule
            .onNodeWithTag(MaiTestTags.SECTION_TITLE)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit))
    }
}
