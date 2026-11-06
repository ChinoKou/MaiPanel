package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 千禧的机壳与卡片材质在产品页面根与卡片组件中真实绘制（docs/ARCHITECTURE.md §11.4 第 2 条）。 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MaiMaterialUsageTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** 页面根是机壳承载面，空白区域出现点阵的多档颜色。 */
    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumPageRootPaintsShellTexture() {
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                MaiScaffold(modifier = Modifier.testTag(TAG_PAGE)) {}
            }
        }

        val pixels = composeRule.onNodeWithTag(TAG_PAGE).captureToImage().toPixelMap()
        val colors =
            buildSet {
                for (y in 200 until 320) {
                    for (x in 20 until 320) {
                        add(pixels[x, y].toArgb())
                    }
                }
            }
        assertTrue("机壳空白区域应出现点阵的多档颜色，实际 ${colors.size} 种", colors.size > 1)
    }

    /** 卡片使用面板材质：边缘是结构线，内部出现点阵。 */
    @Test
    @Config(qualifiers = COMPACT_ZH)
    fun millenniumCardPaintsPanelTextureAndStructureLine() {
        var border: Color = Color.Unspecified
        var background: Color = Color.Unspecified
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                border = MaiColor.border
                background = MaiColor.background
                ShellAroundCard()
            }
        }

        val cardPixels = composeRule.onNodeWithTag(TAG_CARD).captureToImage().toPixelMap()
        assertEquals("卡片边缘是面板结构线", border, cardPixels[0, 0])
        val insideColors =
            buildSet {
                for (y in cardPixels.height - 24 until cardPixels.height - 8) {
                    for (x in 8 until cardPixels.width - 8) {
                        add(cardPixels[x, y].toArgb())
                    }
                }
            }
        assertTrue("卡片内部应出现点阵的多档颜色，实际 ${insideColors.size} 种", insideColors.size > 1)
        assertTrue("卡片内部不应是机壳底色", background.toArgb() !in insideColors)
    }

    /** 机壳上的卡片：卡片外留出页面边距，便于逐像素检查结构线。 */
    @Composable
    private fun ShellAroundCard() {
        MaiSurface(
            kind = MaiSurfaceKind.Shell,
            modifier = Modifier.size(width = 360.dp, height = 240.dp),
        ) {
            MaiCard(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(MaiSpacing.page)
                        .testTag(TAG_CARD),
                title = "实例状态",
            ) {
                MaiText(text = "已连接")
            }
        }
    }

    private companion object {
        private const val COMPACT_ZH: String = "zh-rCN-w360dp-h900dp-mdpi"
        private const val TAG_PAGE: String = "page-root"
        private const val TAG_CARD: String = "card-panel"
    }
}
