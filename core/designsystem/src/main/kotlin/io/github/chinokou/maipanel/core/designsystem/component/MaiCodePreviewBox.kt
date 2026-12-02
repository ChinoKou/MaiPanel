package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography

/** [MaiCodePreviewBox] 的承载材质类型。 */
public enum class MaiCodePreviewSurface {
    /** 下沉屏幕材质，适用于 JSON 片段、路径、许可正文与常规原始文本。 */
    Screen,

    /** 示波屏材质，适用于深色日志详情与终端输出片段。 */
    Scope,
}

/**
 * 只读等宽代码与原始文本展示容器：统一 [MaiSurface] 材质、等宽排版、可选最大高度滚动与文本选择复制。
 *
 * @param text 展示内容。
 * @param modifier 修饰符。
 * @param surface 承载材质，默认 [MaiCodePreviewSurface.Screen]。
 * @param maxHeight 可选最大高度；非空时限制容器高度并启用纵向滚动。
 * @param horizontalScroll 是否启用横向滚动（为 true 时关闭自动换行）。
 * @param selectable 是否允许用户长按选择复制文本。
 * @param contentPadding 容器内边距。
 * @param textColor 可选文字覆盖色；为空时按 [surface] 自动选取对应文字色。
 */
@Composable
public fun MaiCodePreviewBox(
    text: String,
    modifier: Modifier = Modifier,
    surface: MaiCodePreviewSurface = MaiCodePreviewSurface.Screen,
    maxHeight: Dp? = null,
    horizontalScroll: Boolean = false,
    selectable: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(MaiSpacing.card),
    textColor: Color? = null,
) {
    val surfaceKind: MaiSurfaceKind =
        when (surface) {
            MaiCodePreviewSurface.Screen -> MaiSurfaceKind.Screen
            MaiCodePreviewSurface.Scope -> MaiSurfaceKind.Scope
        }
    val resolvedTextColor: Color =
        textColor
            ?: when (surface) {
                MaiCodePreviewSurface.Screen -> MaiColor.screenText
                MaiCodePreviewSurface.Scope -> MaiColor.scopeText
            }
    val scrollContainerModifier: Modifier =
        Modifier
            .fillMaxWidth()
            .then(
                if (maxHeight != null) {
                    Modifier
                        .heightIn(max = maxHeight)
                        .verticalScroll(rememberScrollState())
                } else {
                    Modifier
                },
            ).then(
                if (horizontalScroll) {
                    Modifier.horizontalScroll(rememberScrollState())
                } else {
                    Modifier
                },
            )

    MaiSurface(
        kind = surfaceKind,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(0.dp),
    ) {
        Box(modifier = scrollContainerModifier) {
            if (selectable) {
                SelectionContainer {
                    Text(
                        text = text,
                        color = resolvedTextColor,
                        style = MaiTypography.code,
                        softWrap = !horizontalScroll,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.fillMaxWidth().padding(contentPadding),
                    )
                }
            } else {
                Text(
                    text = text,
                    color = resolvedTextColor,
                    style = MaiTypography.code,
                    softWrap = !horizontalScroll,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.fillMaxWidth().padding(contentPadding),
                )
            }
        }
    }
}

@MaiPreviews
@Composable
private fun MaiCodePreviewBoxPreview() {
    MaiPreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
            MaiCodePreviewBox(
                text = "{\n  \"status\": \"ok\",\n  \"latency_ms\": 42\n}",
                surface = MaiCodePreviewSurface.Screen,
            )
            MaiCodePreviewBox(
                text = "2026-12-02 12:00:00 [INFO] heartflow: active session synced",
                surface = MaiCodePreviewSurface.Scope,
                maxHeight = 120.dp,
            )
        }
    }
}
