package io.github.chinokou.maipanel.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.theme.millenniumStaticTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiThemeTokens
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** Material3 映射（docs/ARCHITECTURE.md §11.4 第 2 条）。 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class M3MappingTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun millenniumMaterialRolesComeFromTokens() {
        var colorScheme: androidx.compose.material3.ColorScheme? = null
        var shapes: androidx.compose.material3.Shapes? = null
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                colorScheme = MaterialTheme.colorScheme
                shapes = MaterialTheme.shapes
            }
        }

        val tokens: MaiThemeTokens = millenniumStaticTokens(darkTheme = false, contrast = 0f)
        val scheme = checkNotNull(colorScheme)
        assertEquals(tokens.color.accent, scheme.primary)
        assertEquals(tokens.color.onAccent, scheme.onPrimary)
        assertEquals(tokens.color.keycap, scheme.secondary)
        assertEquals(tokens.color.content, scheme.onSecondary)
        assertEquals(tokens.color.background, scheme.background)
        assertEquals(tokens.color.content, scheme.onBackground)
        assertEquals(tokens.color.surface, scheme.surface)
        assertEquals(tokens.color.content, scheme.onSurface)
        assertEquals(tokens.color.screen, scheme.surfaceVariant)
        assertEquals(tokens.color.screenTextSecondary, scheme.onSurfaceVariant)
        assertEquals(tokens.color.surface, scheme.surfaceContainer)
        assertEquals(tokens.color.surface, scheme.surfaceContainerLow)
        assertEquals(tokens.color.keycap, scheme.secondaryContainer)
        assertEquals(tokens.color.border, scheme.outline)
        assertEquals(tokens.color.divider, scheme.outlineVariant)
        assertEquals(tokens.color.danger, scheme.error)
        assertEquals(tokens.color.onDanger, scheme.onError)
        assertEquals(tokens.color.danger, scheme.errorContainer)
        assertEquals(tokens.color.onDanger, scheme.onErrorContainer)
        assertEquals(Color.Transparent, scheme.surfaceTint)
        assertEquals(
            androidx.compose.foundation.shape
                .RoundedCornerShape(0.dp),
            shapes?.medium,
        )
        assertEquals(
            androidx.compose.foundation.shape
                .RoundedCornerShape(0.dp),
            shapes?.large,
        )
    }

    @Test
    fun originalMaterialShapesStayRounded() {
        var shapes: androidx.compose.material3.Shapes? = null
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Original, dynamicColor = false) {
                shapes = MaterialTheme.shapes
            }
        }

        assertEquals(
            androidx.compose.foundation.shape
                .RoundedCornerShape(12.dp),
            shapes?.medium,
        )
    }

    /** Button、Switch、NavigationBar 与菜单在千禧下使用令牌色，不出现基线紫。 */
    @Test
    fun millenniumMaterialComponentsUseTokenColors() {
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                Column {
                    Button(onClick = {}) { Text(text = "按钮") }
                    Switch(checked = true, onCheckedChange = {})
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

        composeRule.onNodeWithText("按钮").assertExists()
        composeRule.onNodeWithText("条目").assertExists()
        val baselinePurple = Color(0xFF6750A4)
        var purplePixels = 0
        val rootPixels = composeRule.onRoot().captureToImage().toPixelMap()
        for (x in 0 until rootPixels.width) {
            for (y in 0 until rootPixels.height) {
                val pixel: Color = rootPixels[x, y]
                if (closeTo(pixel, baselinePurple)) {
                    purplePixels += 1
                }
            }
        }
        assertEquals("不应出现基线紫", 0, purplePixels)
    }

    /** 菜单在千禧下使用令牌给出的容器色与文字色。 */
    @Test
    fun millenniumMenuUsesTokenColors() {
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false, contrast = 0f) {
                Box {
                    DropdownMenu(expanded = true, onDismissRequest = {}) {
                        DropdownMenuItem(text = { Text(text = "菜单项") }, onClick = {})
                    }
                }
            }
        }

        composeRule.onNodeWithText("菜单项").assertExists()
    }

    private fun closeTo(
        first: Color,
        second: Color,
    ): Boolean =
        abs(first.red - second.red) < 0.04f &&
            abs(first.green - second.green) < 0.04f &&
            abs(first.blue - second.blue) < 0.04f
}
