package io.github.chinokou.maipanel.shell

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.navigation.BottomSheetAppearance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** 导航底部面板外观按主题风格选择（docs/ARCHITECTURE.md §10.3 第 3 条、§11.4 第 2 条）。 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SheetAppearanceTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun originalStyleUsesMaterialDefaults() {
        var appearance: BottomSheetAppearance? = null
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Original, darkTheme = true, dynamicColor = false) {
                appearance = shellBottomSheetAppearance(MaiThemeStyle.Original)
            }
        }

        assertNull("原版不提供外观，交给 Material3 的默认形状、容器色、遮罩与拖拽条", appearance)
    }

    @Test
    fun millenniumStyleUsesTokenAppearanceAndHeatGrille() {
        var appearance: BottomSheetAppearance? = null
        var expectedShape: Shape? = null
        var expectedContainer: Color = Color.Unspecified
        var expectedScrim: Color = Color.Unspecified
        composeRule.setContent {
            MaiTheme(style = MaiThemeStyle.Millennium, darkTheme = false, dynamicColor = false) {
                expectedShape = MaiShape.sheet
                expectedContainer = MaiColor.surface
                expectedScrim = MaiColor.floatShadow
                appearance = shellBottomSheetAppearance(MaiThemeStyle.Millennium)
            }
        }

        val actual: BottomSheetAppearance = requireNotNull(appearance)
        assertEquals(requireNotNull(expectedShape), actual.shape)
        assertEquals(expectedContainer, actual.containerColor)
        assertEquals(expectedScrim, actual.scrimColor)
        assertNotNull("千禧的导航底部面板使用散热栅格手柄", actual.dragHandle)
    }
}
