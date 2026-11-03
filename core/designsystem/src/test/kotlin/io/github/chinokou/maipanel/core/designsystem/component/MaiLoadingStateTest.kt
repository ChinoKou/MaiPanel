package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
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

/** 加载状态的播报（docs/ARCHITECTURE.md §11.9 第 4 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiLoadingStateTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun loadingStateIsLiveRegion() {
        composeRule.setContent {
            MaiTheme {
                MaiLoadingState(
                    description = "正在加载实例列表",
                    modifier = Modifier.testTag("mai-loading-state"),
                )
            }
        }

        composeRule
            .onNodeWithTag("mai-loading-state")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }
}
