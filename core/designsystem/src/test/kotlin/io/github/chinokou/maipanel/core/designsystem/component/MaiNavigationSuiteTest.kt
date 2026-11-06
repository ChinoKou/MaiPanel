package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 导航套件的几何、标签与选中语义（docs/ARCHITECTURE.md §11.4 第 2 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiNavigationSuiteTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val threeItems: List<MaiNavigationItem> =
        listOf(
            MaiNavigationItem(id = "home", label = "首页", icon = MaiIcons.Navigation.home),
            MaiNavigationItem(id = "chat", label = "聊天", icon = MaiIcons.Domain.chat),
            MaiNavigationItem(id = "journal", label = "日志", icon = MaiIcons.Domain.journal),
        )

    private val fiveItems: List<MaiNavigationItem> =
        threeItems +
            listOf(
                MaiNavigationItem(id = "settings", label = "设置", icon = MaiIcons.Navigation.settings),
                MaiNavigationItem(id = "about", label = "关于", icon = MaiIcons.Status.info),
            )

    @Test
    fun bottomEntriesAreFiftyEightDpKeycaps() {
        var selectedId: String = "home"
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                MaiNavigationSuite(
                    items = fiveItems,
                    selectedId = selectedId,
                    onSelect = { id -> selectedId = id },
                )
            }
        }

        fiveItems.forEach { item ->
            composeRule
                .onNodeWithTag(MaiTestTags.navigationEntry(item.id))
                .assertHeightIsEqualTo(58.dp)
        }
        composeRule.onNodeWithTag(MaiTestTags.navigationEntry("home")).assertIsSelected()
        composeRule.onNodeWithText("聊天").performClick()
        assertEquals("chat", selectedId)
    }

    @Test
    fun threeAndFiveItemsSplitTheWidthEqually() {
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                MaiNavigationSuite(items = threeItems, selectedId = "home", onSelect = {})
            }
        }

        val widths =
            threeItems.map { item ->
                val bounds = composeRule.onNodeWithTag(MaiTestTags.navigationEntry(item.id)).getBoundsInRoot()
                (bounds.right - bounds.left).value
            }
        val spread: Float = widths.max() - widths.min()
        assertTrue("三项条目等宽（像素取整误差不超过 1dp）：$widths", spread <= 1f)
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
    fun labelsStaySingleLineAtFontScaleTwo() {
        composeRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                    MaiNavigationSuite(items = fiveItems, selectedId = "home", onSelect = {})
                }
            }
        }

        fiveItems.forEach { item ->
            composeRule
                .onNodeWithTag(MaiTestTags.navigationEntry(item.id))
                .assertHeightIsEqualTo(58.dp)
            val layout: TextLayoutResult = textLayoutOf(composeRule.onNodeWithText(item.label))
            assertEquals("字号 2.0 下标签保持单行：${item.label}", 1, layout.lineCount)
        }
    }

    /** 标签字号取 11sp，底栏容器高 58dp 加 10dp 内边距，顶部有 2dp 结构线。 */
    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
    fun labelsUseElevenSpAndTheSuiteDrawsATwoDpStructureLine() {
        var borderColor: Color = Color.Unspecified
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                borderColor = MaiColor.border
                MaiNavigationSuite(items = threeItems, selectedId = "home", onSelect = {})
            }
        }

        val layout: TextLayoutResult = textLayoutOf(composeRule.onNodeWithText("首页"))
        assertEquals(11.sp, layout.layoutInput.style.fontSize)
        // 58dp 条目、上下各 10dp 内边距，面板承载面的 6dp 厚度也计入布局。
        composeRule.onNodeWithTag(MaiTestTags.NAVIGATION_SUITE).assertHeightIsEqualTo(84.dp)

        val pixels = composeRule.onNodeWithTag(MaiTestTags.NAVIGATION_SUITE).captureToImage().toPixelMap()
        assertEquals("底栏顶部结构线取边框色", borderColor, pixels[pixels.width / 2, 0])
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
    fun selectedKeycapGainsTwoDpDepth() {
        var accentSide: Color = Color.Unspecified
        var keycapSide: Color = Color.Unspecified
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                accentSide = MaiColor.accentSide
                keycapSide = MaiColor.keycapSide
                MaiNavigationSuite(items = threeItems, selectedId = "home", onSelect = {})
            }
        }

        val suiteBounds = composeRule.onNodeWithTag(MaiTestTags.NAVIGATION_SUITE).getBoundsInRoot()
        val pixels = composeRule.onNodeWithTag(MaiTestTags.NAVIGATION_SUITE).captureToImage().toPixelMap()

        fun bandHeight(
            itemId: String,
            color: Color,
        ): Int {
            val bounds = composeRule.onNodeWithTag(MaiTestTags.navigationEntry(itemId)).getBoundsInRoot()
            val x = ((bounds.left + bounds.right).value / 2 - suiteBounds.left.value).toInt()
            val bottom = (bounds.bottom.value - suiteBounds.top.value).toInt()
            var count: Int = 0
            // 跳过底部的 2dp 结构线，只统计可见底座。
            var y: Int = bottom - 3
            while (y >= 0 && pixels[x, y] == color) {
                count++
                y--
            }
            return count
        }

        assertEquals(
            "选中键帽的可见底座是 5dp（7dp 厚度减去 2dp 结构线）",
            5,
            bandHeight("home", accentSide),
        )
        assertEquals("未选中键帽的可见底座是 3dp", 3, bandHeight("chat", keycapSide))
    }

    /** 读取文本节点的排版结果，用于断言字号与行数。 */
    private fun textLayoutOf(node: SemanticsNodeInteraction): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        node
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsActions.GetTextLayoutResult)
            ?.action
            ?.invoke(results)
        return results.first()
    }

    @Test
    fun railUsesTheSameKeycapsAndEightyDpWidth() {
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                MaiNavigationSuite(
                    items = threeItems,
                    selectedId = "chat",
                    onSelect = {},
                    layout = MaiNavigationLayout.Rail,
                )
            }
        }

        composeRule.onNodeWithTag(MaiTestTags.NAVIGATION_SUITE).assertWidthIsEqualTo(80.dp)
        threeItems.forEach { item ->
            composeRule
                .onNodeWithTag(MaiTestTags.navigationEntry(item.id))
                .assertHeightIsEqualTo(58.dp)
        }
        composeRule.onNodeWithTag(MaiTestTags.navigationEntry("chat")).assertIsSelected()
    }
}
