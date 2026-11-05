package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 图标的语义（docs/ARCHITECTURE.md §11.9 第 3 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiIconTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun iconCarriesDescriptionOrStaysDecorative() {
        composeRule.setContent {
            MaiTheme {
                Column {
                    MaiIcon(
                        ref = MaiIcons.Action.refresh,
                        contentDescription = "刷新",
                        modifier = Modifier.testTag("mai-icon"),
                    )
                    MaiIcon(
                        ref = MaiIcons.Domain.chat,
                        contentDescription = null,
                        modifier = Modifier.testTag("mai-decorative-icon"),
                    )
                }
            }
        }

        composeRule.onNodeWithTag("mai-icon").assertContentDescriptionEquals("刷新")
        composeRule
            .onNodeWithTag("mai-decorative-icon")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
    }
}
