package io.github.chinokou.maipanel.feature.config.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/** 分区总控标题卡片的滚动折叠与吸顶状态。 */
@Stable
internal data class HubScrollProgress(
    val collapseProgress: Float,
    val sticky: Boolean,
)

/** 计算分区标题区块朝左上角缩小的折叠进度（0 为初始居中展示，1 为完全收进顶栏）。 */
internal fun computeHubCollapseProgress(
    firstVisibleItemIndex: Int,
    hubItemIndex: Int,
    hubOffsetPx: Int?,
    viewportStartOffsetPx: Int,
    hubSpanPx: Int,
    enabled: Boolean = true,
): Float {
    if (!enabled) {
        return 0f
    }
    if (firstVisibleItemIndex > hubItemIndex) {
        return 1f
    }
    if (hubOffsetPx == null) {
        return 0f
    }
    val spanPx: Int = hubSpanPx.coerceAtLeast(1)
    val cardTopToTopBarPx: Int = hubOffsetPx - viewportStartOffsetPx
    return (-cardTopToTopBarPx.toFloat() / spanPx.toFloat()).coerceIn(0f, 1f)
}

/** 判定分区标题区块底部（或紧接其下的控制行顶部）是否已贴近列表顶部并触发顶栏标题切换。 */
internal fun isHubHeaderSticky(
    firstVisibleItemIndex: Int,
    hubItemIndex: Int,
    hubOffsetPx: Int?,
    viewportStartOffsetPx: Int,
    hubSpanPx: Int,
    stickyTouchSlopPx: Int,
    enabled: Boolean = true,
): Boolean {
    if (!enabled) {
        return false
    }
    if (firstVisibleItemIndex > hubItemIndex) {
        return true
    }
    if (hubOffsetPx == null) {
        return false
    }
    val spanPx: Int = hubSpanPx.coerceAtLeast(1)
    val cardTopToTopBarPx: Int = hubOffsetPx - viewportStartOffsetPx
    return (cardTopToTopBarPx + spanPx) <= stickyTouchSlopPx
}

/** 追踪列表内居中标题卡片相对于列表顶部的折叠进度与吸顶状态。 */
@Composable
internal fun rememberHubScrollProgress(
    listState: LazyListState,
    hubKey: String,
    hubItemIndex: Int,
    headerHeightPx: Int,
    enabled: Boolean = true,
): HubScrollProgress {
    val density = LocalDensity.current
    val fallbackHubHeaderPx: Int = with(density) { DEFAULT_HUB_HEADER_HEIGHT_DP.dp.roundToPx() }
    val stickyTouchSlopPx: Int = with(density) { STICKY_TOUCH_SLOP_DP.dp.roundToPx() }

    val collapseProgress: Float by remember(hubKey, hubItemIndex, headerHeightPx, fallbackHubHeaderPx, enabled) {
        derivedStateOf {
            val hubInfo =
                listState.layoutInfo.visibleItemsInfo.firstOrNull { item -> item.key == hubKey }
            val spanPx: Int = if (headerHeightPx > 0) headerHeightPx else fallbackHubHeaderPx
            computeHubCollapseProgress(
                firstVisibleItemIndex = listState.firstVisibleItemIndex,
                hubItemIndex = hubItemIndex,
                hubOffsetPx = hubInfo?.offset,
                viewportStartOffsetPx = listState.layoutInfo.viewportStartOffset,
                hubSpanPx = spanPx,
                enabled = enabled,
            )
        }
    }

    val sticky: Boolean by remember(hubKey, hubItemIndex, headerHeightPx, fallbackHubHeaderPx, stickyTouchSlopPx, enabled) {
        derivedStateOf {
            val hubInfo =
                listState.layoutInfo.visibleItemsInfo.firstOrNull { item -> item.key == hubKey }
            val spanPx: Int = if (headerHeightPx > 0) headerHeightPx else fallbackHubHeaderPx
            isHubHeaderSticky(
                firstVisibleItemIndex = listState.firstVisibleItemIndex,
                hubItemIndex = hubItemIndex,
                hubOffsetPx = hubInfo?.offset,
                viewportStartOffsetPx = listState.layoutInfo.viewportStartOffset,
                hubSpanPx = spanPx,
                stickyTouchSlopPx = stickyTouchSlopPx,
                enabled = enabled,
            )
        }
    }

    return HubScrollProgress(
        collapseProgress = collapseProgress,
        sticky = sticky,
    )
}

/** 为标题容器或标题卡片附加朝左上角缩小、平移与渐隐的滚动变形效果。 */
internal fun Modifier.hubTitleCollapseGraphicsLayer(collapseProgress: Float): Modifier {
    val clampedCollapse: Float = collapseProgress.coerceIn(0f, 1f)
    return graphicsLayer {
        val shiftXPx: Float = HUB_TITLE_SHIFT_X_DP.dp.toPx()
        val shiftYPx: Float = HUB_TITLE_SHIFT_Y_DP.dp.toPx()
        transformOrigin = TransformOrigin(0f, 0f)
        val scale: Float = 1f - HUB_TITLE_MAX_SHRINK * clampedCollapse
        scaleX = scale
        scaleY = scale
        translationX = -shiftXPx * clampedCollapse
        translationY = -shiftYPx * clampedCollapse
        alpha = (1f - clampedCollapse * HUB_TITLE_FADE_SPEED).coerceIn(0f, 1f)
    }
}

/** 居中分区标题内容：图标、居中标题与居中说明文字。 */
@Composable
internal fun ConfigSectionHubHeaderContent(
    title: String,
    subtitle: String,
    icon: MaiIconRef,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(
                    horizontal = MaiSpacing.card,
                    vertical = MaiSpacing.field,
                ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 3),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2, Alignment.CenterHorizontally),
        ) {
            MaiIcon(
                ref = icon,
                contentDescription = null,
                tint = MaiColor.accentText,
                modifier = Modifier.size(HUB_ICON_SIZE_DP.dp),
            )
            MaiText(
                text = title,
                role = MaiTextRole.Subtitle,
                modifier = Modifier.semantics { heading() },
            )
        }
        MaiText(
            text = subtitle,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
            textAlign = TextAlign.Center,
        )
    }
}

private const val DEFAULT_HUB_HEADER_HEIGHT_DP: Int = 62
private const val STICKY_TOUCH_SLOP_DP: Int = 2
private const val HUB_TITLE_SHIFT_X_DP: Int = 72
private const val HUB_TITLE_SHIFT_Y_DP: Int = 14
private const val HUB_TITLE_MAX_SHRINK: Float = 0.36f
private const val HUB_TITLE_FADE_SPEED: Float = 1.15f
private const val HUB_ICON_SIZE_DP: Int = 18
