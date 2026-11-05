package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing

/** 导航栏的布局形态，由调用方按窗口宽度与场景给出。 */
public enum class MaiNavigationLayout {
    /** 底部导航栏。 */
    Bottom,

    /** 侧边导航栏。 */
    Rail,
}

/**
 * 导航条目：标识、文字与图标。
 *
 * @param id 条目标识，用于与选中项比较。
 * @param label 显示文字。
 * @param icon 图标。
 */
public data class MaiNavigationItem(
    public val id: String,
    public val label: String,
    public val icon: MaiIconRef,
)

/**
 * 导航栏：条目列表与当前项。
 *
 * 组件不读窗口尺寸，布局形态由 [layout] 给出；不接收 NavKey，只接收条目与回调；
 * 选中项由 Material3 的可选择语义表达。
 *
 * @param items 条目列表。
 * @param selectedId 当前条目标识。
 * @param onSelect 选择回调。
 * @param modifier 修饰符。
 * @param layout 布局形态。
 */
@Composable
public fun MaiNavigation(
    items: List<MaiNavigationItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    layout: MaiNavigationLayout = MaiNavigationLayout.Bottom,
) {
    when (layout) {
        MaiNavigationLayout.Bottom -> {
            NavigationBar(modifier = modifier) {
                items.forEach { item ->
                    NavigationBarItem(
                        selected = item.id == selectedId,
                        onClick = { onSelect(item.id) },
                        icon = { MaiIcon(ref = item.icon, contentDescription = null) },
                        label = { Text(text = item.label) },
                    )
                }
            }
        }

        MaiNavigationLayout.Rail -> {
            NavigationRail(modifier = modifier) {
                items.forEach { item ->
                    NavigationRailItem(
                        selected = item.id == selectedId,
                        onClick = { onSelect(item.id) },
                        icon = { MaiIcon(ref = item.icon, contentDescription = null) },
                        label = { Text(text = item.label) },
                    )
                }
            }
        }
    }
}

private val previewItems: List<MaiNavigationItem> =
    listOf(
        MaiNavigationItem(id = "overview", label = "概览", icon = MaiIcons.Domain.statistics),
        MaiNavigationItem(id = "connection", label = "连接", icon = MaiIcons.Domain.connection),
        MaiNavigationItem(id = "chat", label = "聊天", icon = MaiIcons.Domain.chat),
    )

@MaiPreviews
@Composable
private fun MaiNavigationBottomPreview() {
    MaiPreviewSurface {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MaiNavigation(items = previewItems, selectedId = "connection", onSelect = {})
        }
    }
}

@MaiPreviews
@Composable
private fun MaiNavigationRailPreview() {
    MaiPreviewSurface {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            MaiNavigation(
                items = previewItems,
                selectedId = "overview",
                onSelect = {},
                layout = MaiNavigationLayout.Rail,
            )
        }
    }
}
