package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/**
 * 下拉选择的显示、选择、展开语义与尺寸（docs/ARCHITECTURE.md §11.9 第 3 条）。
 *
 * 状态描述设在根节点，展开与收起动作设在可点击的锚点；根节点合并后代语义，读屏软件在同一个
 * 节点上读到状态与动作。展开状态只存在于组合中，移除组合后重新出现时菜单是收起的。千禧主题下
 * 菜单项自己画方头焦点轮廓，键盘焦点可见。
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
        composeRule
            .onNodeWithTag(MaiTestTags.selectOption("gemini"), useUnmergedTree = true)
            .assertExists()
            .performClick()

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

    /**
     * 千禧下菜单项获得键盘焦点时画出方头焦点轮廓（docs/ARCHITECTURE.md §11.4 第 2 条）。
     *
     * 选项行由 [MaiSelectOptionItem] 渲染。可点击组件的焦点由输入方式决定：测试把输入方式声明为
     * 键盘，与连接硬件键盘后的状态一致；Robolectric 的弹层窗口不带键盘输入方式，焦点用例直接渲染
     * 该行，请求焦点后按边缘像素核对轮廓色。
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun millenniumMenuItemDrawsFocusRingWhenFocused() {
        var focusRing: Color = Color.Unspecified
        composeRule.setContent {
            CompositionLocalProvider(LocalInputModeManager provides KeyboardInputModeManager()) {
                MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                    focusRing = MaiColor.focusRing
                    Column {
                        MaiSelectOptionItem(
                            option = options[1],
                            onClick = {},
                            modifier = Modifier.testTag("menu-item"),
                        )
                    }
                }
            }
        }

        val menuItem = composeRule.onNodeWithTag("menu-item", useUnmergedTree = true)
        val before = menuItem.captureToImage().toPixelMap()
        val beforeEdge: Color = before[0, before.height / 2]
        assertNotEquals("未获得焦点时菜单项边缘不画轮廓", focusRing, beforeEdge)

        menuItem.performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.waitForIdle()
        menuItem.assertIsFocused()

        val after = menuItem.captureToImage().toPixelMap()
        val edgePixels: List<Color> = (0..3).map { column -> after[column, after.height / 2] }
        assertTrue("菜单项获得焦点后边缘出现焦点轮廓色：$edgePixels", focusRing in edgePixels)
    }

    /** 测试用输入方式管理器：声明当前是键盘输入。 */
    private class KeyboardInputModeManager : InputModeManager {
        override val inputMode: InputMode = InputMode.Keyboard

        override fun requestInputMode(inputMode: InputMode): Boolean = inputMode == InputMode.Keyboard
    }
}
