package io.github.chinokou.maipanel.core.designsystem.material

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 触控反馈（docs/ARCHITECTURE.md §11.4 第 2 条）。 */
@RunWith(AndroidJUnit4::class)
class MaiIndicationTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** 原版主题提供 Material 涟漪，不使用方头焦点轮廓。 */
    @Test
    fun originalThemeProvidesRipple() {
        var rippleConfiguration: Any? = null
        var indication: Any? = null
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                rippleConfiguration = LocalRippleConfiguration.current
                indication = LocalIndication.current
            }
        }

        assertNotNull("原版主题应当提供 Material 涟漪配置", rippleConfiguration)
        assertNotSame("原版主题不使用方头焦点轮廓", SquareFocusIndication, indication)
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
}
