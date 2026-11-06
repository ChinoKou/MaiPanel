package io.github.chinokou.maipanel.core.designsystem.material

import androidx.compose.foundation.Indication
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import kotlinx.coroutines.launch

/**
 * 可点击元素的反馈方式（docs/ARCHITECTURE.md §11.4 第 2 条）。
 *
 * [Ripple] 沿用 Material 涟漪；[SquareFocus] 画方头焦点轮廓并禁用涟漪，供千禧主题使用。
 */
public sealed interface MaiIndication {
    /** Material 涟漪。 */
    public data object Ripple : MaiIndication

    /** 方头焦点轮廓：不画涟漪，只在获得焦点时描一圈线。 */
    public data object SquareFocus : MaiIndication {
        /** 焦点轮廓的线宽。 */
        public val focusRingWidth: Dp = 2.dp
    }
}

/** 取当前主题的反馈方式对应的 [Indication]。 */
@Composable
internal fun rememberMaiIndication(indication: MaiIndication): Indication =
    when (indication) {
        MaiIndication.Ripple -> ripple()
        MaiIndication.SquareFocus -> SquareFocusIndication
    }

/** 方头焦点轮廓的实现；无状态，节点按可点击元素各自创建。 */
internal object SquareFocusIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = SquareFocusNode(interactionSource)

    override fun hashCode(): Int = SQUARE_FOCUS_HASH

    override fun equals(other: Any?): Boolean = other === this
}

private const val SQUARE_FOCUS_HASH: Int = 0x5A17

private class SquareFocusNode(
    private val interactionSource: InteractionSource,
) : Modifier.Node(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode {
    private var focused: Boolean = false

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is FocusInteraction.Focus -> {
                        focused = true
                        invalidateDraw()
                    }

                    is FocusInteraction.Unfocus -> {
                        focused = false
                        invalidateDraw()
                    }

                    else -> {
                        // 其他交互不影响焦点轮廓的绘制。
                    }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (!focused) {
            return
        }
        val focusRing = currentValueOf(LocalMaiThemeTokens).color.focusRing
        drawRect(
            color = focusRing,
            style = Stroke(width = MaiIndication.SquareFocus.focusRingWidth.toPx()),
        )
    }
}

/**
 * 在控件上补画方头焦点轮廓（docs/ARCHITECTURE.md §11.4 第 2 条）。
 *
 * Material3 的组件在内部使用自己的涟漪，拿不到主题提供的 [LocalIndication]；需要焦点轮廓时由
 * 调用方在这类控件上叠加本修饰符。千禧以外的主题不使用它。
 */
@Composable
public fun Modifier.maiFocusRing(): Modifier {
    var focused: Boolean by remember { mutableStateOf(false) }
    val focusRing: Color = LocalMaiThemeTokens.current.color.focusRing
    val width: Dp = MaiIndication.SquareFocus.focusRingWidth
    return this
        .onFocusChanged { state -> focused = state.isFocused }
        .drawBehind {
            if (focused) {
                drawRect(color = focusRing, style = Stroke(width = width.toPx()))
            }
        }
}
