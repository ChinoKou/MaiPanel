package io.github.chinokou.maipanel.core.designsystem.material

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiNavigationItem
import io.github.chinokou.maipanel.core.designsystem.component.MaiNavigationSuite
import io.github.chinokou.maipanel.core.designsystem.component.MaiSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 触控反馈（docs/ARCHITECTURE.md §11.4 第 2 条）。 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MaiIndicationTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** 原版主题提供 Material 涟漪，不使用方头焦点轮廓。 */
    @Test
    fun originalThemeProvidesRipple() {
        var rippleConfiguration: Any? = null
        var indication: Any? = null
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Original, dynamicColor = false) {
                rippleConfiguration = LocalRippleConfiguration.current
                indication = LocalIndication.current
            }
        }

        assertNotNull("原版主题应当提供 Material 涟漪配置", rippleConfiguration)
        assertNotSame("原版主题不使用方头焦点轮廓", SquareFocusIndication, indication)
    }

    /** 千禧主题关闭涟漪，改为方头焦点轮廓。 */
    @Test
    fun millenniumThemeProvidesSquareFocusWithoutRipple() {
        var rippleConfiguration: Any? = null
        var indication: Any? = null
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                rippleConfiguration = LocalRippleConfiguration.current
                indication = LocalIndication.current
            }
        }

        assertNull("千禧主题不提供 Material 涟漪", rippleConfiguration)
        assertEquals(SquareFocusIndication, indication)
    }

    /** 方头焦点轮廓的线宽是 2dp。 */
    @Test
    fun squareFocusRingIsTwoDp() {
        assertEquals(2.dp, MaiIndication.SquareFocus.focusRingWidth)
    }

    /** 方头焦点轮廓能创建绘制节点。 */
    @Test
    fun squareFocusIndicationCreatesADrawingNode() {
        val node = SquareFocusIndication.create(MutableInteractionSource())

        assertTrue("方头焦点轮廓必须能绘制", node is DrawModifierNode)
    }

    /** 获得焦点时在控件边缘画出焦点轮廓色。 */
    @Test
    fun squareFocusDrawsTheFocusRingWhenFocused() {
        val interactionSource = MutableInteractionSource()
        var focusRing: Color = Color.Unspecified
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                focusRing = MaiColor.focusRing
                Box(
                    modifier =
                        Modifier
                            .testTag("focus-box")
                            .size(80.dp)
                            .background(MaiColor.surface)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = SquareFocusIndication,
                                onClick = {},
                            ),
                )
            }
        }

        val before = composeRule.onNodeWithTag("focus-box").captureToImage().toPixelMap()
        val beforeEdge: Color = before[0, before.height / 2]
        assertNotEquals("未获得焦点时边缘不画轮廓", focusRing, beforeEdge)

        composeRule.runOnUiThread { interactionSource.tryEmit(FocusInteraction.Focus()) }
        composeRule.waitForIdle()

        val after = composeRule.onNodeWithTag("focus-box").captureToImage().toPixelMap()
        val edgePixels: List<Color> = (0..3).map { column -> after[column, after.height / 2] }
        assertTrue("获得焦点后边缘出现焦点轮廓色：$edgePixels", focusRing in edgePixels)
    }

    /** 千禧下 Material3 的残留组件拿到的是关闭涟漪的环境。 */
    @Test
    fun millenniumDisablesRippleForMaterialComponents() {
        var rippleConfiguration: Any? = null
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                rippleConfiguration = LocalRippleConfiguration.current
                Column {
                    TabRow(selectedTabIndex = 0) {
                        Tab(selected = true, onClick = {}, text = { Text(text = "标签") })
                    }
                    Switch(checked = true, onCheckedChange = {})
                    FilterChip(selected = true, onClick = {}, label = { Text(text = "芯片") })
                    NavigationBar {
                        NavigationBarItem(
                            selected = true,
                            onClick = {},
                            icon = { Text(text = "图标") },
                            label = { Text(text = "条目") },
                        )
                    }
                }
            }
        }

        assertNull(rippleConfiguration)
        composeRule.onNodeWithText("标签").assertExists()
        composeRule.onNodeWithText("芯片").assertExists()
        composeRule.onNodeWithText("条目").assertExists()
    }

    /** 千禧下重写后的按钮、开关、筛选芯片与导航条目都继承方头焦点轮廓并关闭涟漪。 */
    @Test
    fun millenniumRewrittenComponentsUseSquareFocusWithoutRipple() {
        var rippleConfiguration: Any? = null
        var indication: Any? = null
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                Column {
                    MaiButton(text = "主要操作", onClick = {})
                    MaiSwitch(checked = true, onCheckedChange = {}, label = "启用自动保存")
                    MaiFilterBar(
                        options = listOf(MaiFilterOption(id = "all", label = "全部")),
                        selectedId = "all",
                        onSelect = {},
                    )
                    MaiNavigationSuite(
                        items = listOf(MaiNavigationItem(id = "home", label = "首页", icon = MaiIcons.Navigation.home)),
                        selectedId = "home",
                        onSelect = {},
                    )
                }
                rippleConfiguration = LocalRippleConfiguration.current
                indication = LocalIndication.current
            }
        }

        assertNull("千禧下重写后的组件不提供 Material 涟漪", rippleConfiguration)
        assertEquals(SquareFocusIndication, indication)
        listOf("主要操作", "启用自动保存", "全部", "首页").forEach { text ->
            composeRule.onNodeWithText(text).assertExists()
        }
    }

    /** 重写组件共用的键帽承载面：获得焦点时在边缘画出焦点轮廓。 */
    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h800dp-mdpi")
    fun millenniumKeycapSurfaceDrawsFocusRingOnFocus() {
        val interactionSource = MutableInteractionSource()
        var focusRing: Color = Color.Unspecified
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                focusRing = MaiColor.focusRing
                MaiSurface(
                    kind = MaiSurfaceKind.Keycap,
                    modifier = Modifier.testTag("focus-keycap").size(width = 120.dp, height = 56.dp),
                    onClick = {},
                    interactionSource = interactionSource,
                ) {
                    MaiText(text = "主要操作")
                }
            }
        }

        composeRule.runOnUiThread { interactionSource.tryEmit(FocusInteraction.Focus()) }
        composeRule.waitForIdle()

        val pixels = composeRule.onNodeWithTag("focus-keycap").captureToImage().toPixelMap()
        val middleY: Int = pixels.height / 2
        val middleX: Int = pixels.width / 2
        val edgePixels: List<Color> =
            (0..2).map { offset -> pixels[offset, middleY] } +
                (0..2).map { offset -> pixels[middleX, offset] }
        assertTrue("键帽获得焦点后边缘出现焦点轮廓色：$edgePixels", focusRing in edgePixels)
    }
}
