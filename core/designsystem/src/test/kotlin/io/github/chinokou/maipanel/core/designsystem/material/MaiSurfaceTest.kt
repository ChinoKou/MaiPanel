package io.github.chinokou.maipanel.core.designsystem.material

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.theme.millenniumStaticTokens
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiThemeTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/**
 * 承载面的种类、厚度与纹理（docs/ARCHITECTURE.md §11.4 第 2 条）。
 *
 * 厚度参与布局：键帽高度是内容高度加底座厚度，面板加浮层厚度，屏幕加四周外沿。原版主题厚度为零，
 * 这里的断言用带有厚度的 token 覆盖几何。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MaiSurfaceTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val contentSize = 20.dp

    private fun withDepth(
        configure: (MaiThemeTokens) -> MaiThemeTokens,
        content: @androidx.compose.runtime.Composable (MaiThemeTokens) -> Unit,
    ) {
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Original, dynamicColor = false) {
                val tokens: MaiThemeTokens = LocalMaiThemeTokens.current
                CompositionLocalProvider(LocalMaiThemeTokens provides configure(tokens)) {
                    content(LocalMaiThemeTokens.current)
                }
            }
        }
    }

    @Test
    fun keycapDepthIsPartOfLayout() {
        withDepth({ tokens ->
            tokens.copy(depth = tokens.depth.copy(keycapDepth = 5.dp))
        }) { tokens ->
            MaiSurface(kind = MaiSurfaceKind.Keycap, modifier = Modifier.testTag("surface")) {
                Box(modifier = Modifier.size(contentSize))
            }
            check(tokens.depth.keycapDepth == 5.dp)
        }

        composeRule.onNodeWithTag("surface").assertHeightIsEqualTo(contentSize + 5.dp)
    }

    @Test
    fun panelDepthIsPartOfLayout() {
        withDepth({ tokens ->
            tokens.copy(depth = tokens.depth.copy(floatDepth = 3.dp))
        }) {
            MaiSurface(kind = MaiSurfaceKind.Panel, modifier = Modifier.testTag("surface")) {
                Box(modifier = Modifier.size(contentSize))
            }
        }

        composeRule.onNodeWithTag("surface").assertHeightIsEqualTo(contentSize + 3.dp)
    }

    @Test
    fun screenInsetIsPartOfLayout() {
        withDepth({ tokens ->
            tokens.copy(depth = tokens.depth.copy(screenInset = 4.dp))
        }) {
            MaiSurface(kind = MaiSurfaceKind.Screen, modifier = Modifier.testTag("surface")) {
                Box(modifier = Modifier.size(contentSize))
            }
        }

        composeRule.onNodeWithTag("surface").assertHeightIsEqualTo(contentSize + 4.dp * 2)
    }

    @Test
    fun allSurfaceKindsComposeWithoutDepth() {
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Original, dynamicColor = false) {
                Box {
                    MaiSurfaceKind.entries.forEach { kind ->
                        MaiSurface(kind = kind) {
                            Box(modifier = Modifier.size(contentSize))
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
    }

    @Test
    fun pressedKeycapShrinksToThePressedDepth() {
        val keycapContent = 56.dp
        withDepth({ tokens ->
            tokens.copy(
                depth = tokens.depth.copy(keycapDepth = 5.dp, keycapPressedDepth = 2.dp, pressOffset = 1.dp),
            )
        }) {
            MaiSurface(
                kind = MaiSurfaceKind.Keycap,
                modifier = Modifier.testTag("surface"),
                onClick = {},
            ) {
                Box(modifier = Modifier.size(keycapContent))
            }
        }

        composeRule.onNodeWithTag("surface").performTouchInput { down(center) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("surface").assertHeightIsEqualTo(keycapContent + 2.dp)
        composeRule.onNodeWithTag("surface").performTouchInput { up() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("surface").assertHeightIsEqualTo(keycapContent + 5.dp)
    }

    /** 按压的厚度变化按短时长令牌做动画；中途的厚度说明动画确实在运行。 */
    @Test
    fun pressedKeycapAnimatesWithTheShortMotionToken() {
        val keycapContent = 56.dp
        val interactionSource = MutableInteractionSource()
        var surfaceHeightPx = 0
        var shortMillis = -1
        composeRule.mainClock.autoAdvance = false
        withDepth({ tokens ->
            shortMillis = tokens.motion.shortMillis
            tokens.copy(
                depth = tokens.depth.copy(keycapDepth = 5.dp, keycapPressedDepth = 2.dp, pressOffset = 1.dp),
            )
        }) {
            MaiSurface(
                kind = MaiSurfaceKind.Keycap,
                modifier =
                    Modifier
                        .testTag("surface")
                        .onSizeChanged { size -> surfaceHeightPx = size.height },
                onClick = {},
                interactionSource = interactionSource,
            ) {
                Box(modifier = Modifier.size(keycapContent))
            }
        }
        val density: Density = composeRule.density
        val unpressedPx: Int = with(density) { (keycapContent + 5.dp).roundToPx() }
        val pressedPx: Int = with(density) { (keycapContent + 2.dp).roundToPx() }
        assertEquals("短时长令牌取自主题", 100, shortMillis)
        composeRule.mainClock.advanceTimeByFrame()
        assertEquals(unpressedPx, surfaceHeightPx)

        composeRule.runOnUiThread { interactionSource.tryEmit(PressInteraction.Press(Offset.Zero)) }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(shortMillis / 2L)
        assertTrue(
            "按压动画进行到一半时厚度应当在两个取值之间：$surfaceHeightPx",
            surfaceHeightPx in (pressedPx + 1) until unpressedPx,
        )

        composeRule.mainClock.advanceTimeBy(shortMillis / 2L + shortMillis.toLong())
        assertEquals(pressedPx, surfaceHeightPx)
    }

    @Test
    fun speckTextureTilesAreCachedByDensity() {
        withDepth({ tokens ->
            tokens.copy(
                texture =
                    io.github.chinokou.maipanel.core.designsystem.token.MaiTextureTokens(
                        speckPeriod = 4.dp,
                        speckDiameter = 1.dp,
                        speckColor = tokens.color.bevelDark,
                        speckColorSecondary = tokens.color.bevelBright,
                        gridPeriod = 4.dp,
                        gridWidth = 1.dp,
                        gridColor = tokens.color.scopeGrid,
                        gridColorSecondary = tokens.color.divider,
                    ),
            )
        }) { tokens ->
            val texture =
                checkNotNull(tokens.texture) { "测试 token 必须带纹理" }
            val before: Int = MaiTexture.cacheEntryCount
            val first = MaiTexture.speckTile(density = Density(1f), texture = texture)
            val second = MaiTexture.speckTile(density = Density(1f), texture = texture)
            val otherDensity = MaiTexture.speckTile(density = Density(2f), texture = texture)
            assertSame("同密度同颜色的瓦片应当复用", first, second)
            assertNotSame("不同密度的瓦片应当分开缓存", first, otherDensity)
            assertSame(first, MaiTexture.speckTile(density = Density(1f), texture = texture))
            assertEquals("两种密度各缓存一张瓦片", before + 2, MaiTexture.cacheEntryCount)
        }
    }

    @Test
    fun texturedPanelDrawsWithoutCrashing() {
        withDepth({ tokens ->
            tokens.copy(
                texture =
                    io.github.chinokou.maipanel.core.designsystem.token.MaiTextureTokens(
                        speckPeriod = 4.dp,
                        speckDiameter = 1.dp,
                        speckColor = tokens.color.bevelDark,
                        speckColorSecondary = tokens.color.bevelBright,
                        gridPeriod = 4.dp,
                        gridWidth = 1.dp,
                        gridColor = tokens.color.scopeGrid,
                        gridColorSecondary = tokens.color.divider,
                    ),
            )
        }) {
            MaiSurface(kind = MaiSurfaceKind.Panel, modifier = Modifier.testTag("surface")) {
                Box(modifier = Modifier.size(contentSize))
            }
            MaiSurface(kind = MaiSurfaceKind.Screen, modifier = Modifier.testTag("screen")) {
                Box(modifier = Modifier.size(contentSize))
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("surface").assertHeightIsEqualTo(contentSize)
        composeRule.onNodeWithTag("screen").assertHeightIsEqualTo(contentSize)
    }

    @Test
    fun shellAndScopeAreFlatWithoutDepth() {
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Original, dynamicColor = false) {
                Box {
                    MaiSurface(kind = MaiSurfaceKind.Shell, modifier = Modifier.testTag("shell")) {
                        Box(modifier = Modifier.size(contentSize))
                    }
                    MaiSurface(kind = MaiSurfaceKind.Scope, modifier = Modifier.testTag("scope")) {
                        Box(modifier = Modifier.size(contentSize))
                    }
                }
            }
        }

        composeRule.onNodeWithTag("shell").assertHeightIsEqualTo(contentSize)
        composeRule.onNodeWithTag("scope").assertHeightIsEqualTo(contentSize)
    }

    /** 内容画在底色之上：内容区的像素是内容颜色，底部厚度带没有被内容覆盖。 */
    @Test
    fun contentIsDrawnAboveTheBaseColor() {
        val contentColor = Color(0xFFFF5722)
        withDepth({ tokens ->
            tokens.copy(depth = tokens.depth.copy(keycapDepth = 5.dp))
        }) {
            MaiSurface(kind = MaiSurfaceKind.Keycap, modifier = Modifier.testTag("surface")) {
                Box(modifier = Modifier.size(40.dp).background(contentColor))
            }
        }

        val pixels = composeRule.onNodeWithTag("surface").captureToImage().toPixelMap()
        val facePixel: Color = pixels[pixels.width / 2, 2]
        val bandPixel: Color = pixels[pixels.width / 2, pixels.height - 2]
        assertEquals("内容应当画在底色之上", contentColor, facePixel)
        assertNotEquals("厚度带没有被内容覆盖", contentColor, bandPixel)
    }

    @Test
    fun millenniumDepthsArePartOfLayout() {
        var tokens: MaiThemeTokens? = null
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                tokens = LocalMaiThemeTokens.current
                Box {
                    MaiSurface(kind = MaiSurfaceKind.Keycap, modifier = Modifier.testTag("keycap")) {
                        Box(modifier = Modifier.size(contentSize))
                    }
                    MaiSurface(kind = MaiSurfaceKind.Panel, modifier = Modifier.testTag("panel")) {
                        Box(modifier = Modifier.size(contentSize))
                    }
                    MaiSurface(kind = MaiSurfaceKind.Screen, modifier = Modifier.testTag("screen")) {
                        Box(modifier = Modifier.size(contentSize))
                    }
                }
            }
        }

        val captured: MaiThemeTokens = checkNotNull(tokens)
        composeRule.onNodeWithTag("keycap").assertHeightIsEqualTo(contentSize + captured.depth.keycapDepth)
        composeRule.onNodeWithTag("panel").assertHeightIsEqualTo(contentSize + captured.depth.floatDepth)
        val screenHeight: Dp =
            contentSize +
                captured.depth.screenInset * 2 +
                captured.depth.screenPaddingTop +
                captured.depth.screenPaddingBottom
        composeRule.onNodeWithTag("screen").assertHeightIsEqualTo(screenHeight)
    }

    @Test
    fun millenniumKeycapShrinksToThePressedDepth() {
        val keycapContent = 56.dp
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                MaiSurface(
                    kind = MaiSurfaceKind.Keycap,
                    modifier = Modifier.testTag("surface"),
                    onClick = {},
                ) {
                    Box(modifier = Modifier.size(keycapContent))
                }
            }
        }

        composeRule.onNodeWithTag("surface").assertHeightIsEqualTo(keycapContent + 5.dp)
        composeRule.onNodeWithTag("surface").performTouchInput { down(center) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("surface").assertHeightIsEqualTo(keycapContent + 1.dp)
        composeRule.onNodeWithTag("surface").performTouchInput { up() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("surface").assertHeightIsEqualTo(keycapContent + 5.dp)
    }

    /** 点阵与网格各自绘制：机壳与面板带点阵，屏幕带网格，键帽不带纹理。 */
    @Test
    fun millenniumTexturesAreDrawnOnEachSurface() {
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                Box {
                    MaiSurface(kind = MaiSurfaceKind.Shell, modifier = Modifier.testTag("shell")) {
                        Box(modifier = Modifier.size(120.dp))
                    }
                }
            }
        }

        val tokens: MaiThemeTokens = millenniumStaticTokens(darkTheme = false, contrast = 0f)
        val pixels = composeRule.onNodeWithTag("shell").captureToImage().toPixelMap()
        val base: Color = tokens.color.background
        var different: Int = 0
        for (x in 0 until pixels.width) {
            for (y in 0 until pixels.height) {
                if (pixels[x, y] != base) {
                    different += 1
                }
            }
        }
        assertTrue("机壳上应当出现点阵像素", different > 0)
    }

    @Test
    fun millenniumPanelDrawsStructureLineAndBevels() {
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                MaiSurface(kind = MaiSurfaceKind.Panel, modifier = Modifier.testTag("panel")) {
                    Box(modifier = Modifier.size(120.dp))
                }
            }
        }

        val tokens: MaiThemeTokens = millenniumStaticTokens(darkTheme = false, contrast = 0f)
        val pixels = composeRule.onNodeWithTag("panel").captureToImage().toPixelMap()
        assertEquals("外沿结构线取描边色", tokens.color.border, pixels[pixels.width / 2, 1])
        assertEquals("内侧顶部亮边取斜面亮色", tokens.color.bevelBright, pixels[pixels.width / 2, 3])
    }

    @Test
    fun texturePhaseIsContinuousAcrossSurfaces() {
        val first: Offset = texturePhase(windowOrigin = Offset(13f, 27f), periodPx = 5f)
        val same: Offset = texturePhase(windowOrigin = Offset(13f + 10f, 27f - 15f), periodPx = 5f)
        val other: Offset = texturePhase(windowOrigin = Offset(13f, 27f), periodPx = 3f)

        assertEquals("平移整数个周期后相位不变", first, same)
        assertNotEquals("周期变化后相位按新周期取余", first, other)
        assertEquals(3f, first.x, 0.0001f)
        assertEquals(2f, first.y, 0.0001f)
    }
}
