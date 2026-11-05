package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 下拉选择的显示、选择、展开语义与尺寸（docs/ARCHITECTURE.md §11.9 第 3 条）。
 *
 * 状态描述设在根节点，展开与收起动作设在可点击的锚点；根节点合并后代语义，读屏软件在同一个
 * 节点上读到状态与动作。展开状态只存在于组合中，移除组合后重新出现时菜单是收起的。
 */
@RunWith(AndroidJUnit4::class)
class MaiSelectFieldTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val options: List<MaiSelectOption> =
        listOf(
            MaiSelectOption(id = "openai", label = "OpenAI", description = "兼容 OpenAI 接口"),
            MaiSelectOption(id = "gemini", label = "Gemini", description = "Google Gemini 接口"),
        )

    @Test
    fun selectFieldShowsOptionsAndReturnsSelection() {
        val selectedId = mutableStateOf("openai")
        composeRule.setContent {
            MaiTheme {
                MaiSelectField(
                    options = options,
                    selectedId = selectedId.value,
                    onSelect = { id -> selectedId.value = id },
                    label = "客户端类型",
                    modifier = Modifier.testTag("mai-select"),
                )
            }
        }

        composeRule.onNodeWithText("OpenAI").assertExists()
        composeRule.onNodeWithTag("mai-select").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("OpenAI").performClick()
        composeRule.onNodeWithText("Gemini").performClick()

        assertEquals("gemini", selectedId.value)
        composeRule.onNodeWithText("Gemini").assertExists()
        composeRule.onNodeWithText("Google Gemini 接口").assertDoesNotExist()
    }

    @Test
    fun stateDescriptionAnnouncesCurrentValue() {
        composeRule.setContent {
            MaiTheme {
                MaiSelectField(
                    options = options,
                    selectedId = "gemini",
                    onSelect = {},
                    label = "客户端类型",
                    modifier = Modifier.testTag("mai-select"),
                    stateDescription = "Gemini",
                )
            }
        }

        composeRule
            .onNodeWithTag("mai-select")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Gemini"))
    }

    @Test
    fun expandAndCollapseActionsFollowTheMenuState() {
        composeRule.setContent {
            MaiTheme {
                MaiSelectField(
                    options = options,
                    selectedId = "openai",
                    onSelect = {},
                    label = "客户端类型",
                    modifier = Modifier.testTag("mai-select"),
                )
            }
        }

        composeRule
            .onNodeWithText("客户端类型")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.Expand))
        composeRule.onNodeWithText("OpenAI").performClick()
        composeRule
            .onNodeWithText("客户端类型")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.Collapse))
    }

    @Test
    fun disabledSelectFieldDoesNotOpen() {
        composeRule.setContent {
            MaiTheme {
                MaiSelectField(
                    options = options,
                    selectedId = "openai",
                    onSelect = {},
                    label = "客户端类型",
                    modifier = Modifier.testTag("mai-select"),
                    enabled = false,
                )
            }
        }

        composeRule.onNodeWithText("OpenAI").assertIsNotEnabled()
        composeRule.onNodeWithText("OpenAI").performClick()
        composeRule.onNodeWithText("Gemini").assertDoesNotExist()
    }

    @Test
    fun errorTextIsDisplayed() {
        composeRule.setContent {
            MaiTheme {
                MaiSelectField(
                    options = options,
                    selectedId = "openai",
                    onSelect = {},
                    label = "客户端类型",
                    modifier = Modifier.testTag("mai-select"),
                    errorText = "该选项不可用于当前提供商",
                )
            }
        }

        composeRule.onNodeWithText("该选项不可用于当前提供商").assertExists()
        composeRule.onNodeWithTag("mai-select").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun menuWidthMatchesTheAnchor() {
        composeRule.setContent {
            MaiTheme {
                MaiSelectField(
                    options = options,
                    selectedId = "openai",
                    onSelect = {},
                    label = "客户端类型",
                    modifier = Modifier.testTag("mai-select"),
                )
            }
        }

        val anchorWidth: Int =
            composeRule
                .onNodeWithTag("mai-select")
                .fetchSemanticsNode()
                .size.width
        composeRule.onNodeWithText("OpenAI").performClick()
        val menuWidth: Int =
            composeRule
                .onNodeWithTag(MaiTestTags.SELECT_MENU, useUnmergedTree = true)
                .fetchSemanticsNode()
                .size.width
        assertEquals(anchorWidth, menuWidth)
    }

    @Test
    fun expandedStateIsNotSavedAcrossCompositionChanges() {
        var show: Boolean by mutableStateOf(true)
        composeRule.setContent {
            MaiTheme {
                if (show) {
                    MaiSelectField(
                        options = options,
                        selectedId = "openai",
                        onSelect = {},
                        label = "客户端类型",
                        modifier = Modifier.testTag("mai-select"),
                    )
                }
            }
        }

        composeRule.onNodeWithText("OpenAI").performClick()
        composeRule.onNodeWithText("Gemini").assertExists()

        show = false
        composeRule.waitForIdle()
        show = true
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Gemini").assertDoesNotExist()
    }
}
