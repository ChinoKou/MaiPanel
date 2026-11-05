package io.github.chinokou.maipanel.core.designsystem.icon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing

/**
 * 图标（docs/ARCHITECTURE.md §11.4 第 3 条）。
 *
 * 按标识从 [LocalMaiIconSet] 取矢量；纯装饰时 [contentDescription] 传 null，描述由可点击的父级给出。
 *
 * @param ref 图标标识。
 * @param contentDescription 内容描述。
 * @param modifier 修饰符。
 * @param tint 着色。
 */
@Composable
public fun MaiIcon(
    ref: MaiIconRef,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = MaiColor.content,
) {
    Icon(
        imageVector = LocalMaiIconSet.current.vector(ref),
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint,
    )
}

@MaiPreviews
@Composable
private fun MaiIconPreview() {
    MaiPreviewSurface {
        Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
            MaiIcon(ref = MaiIcons.Status.success, contentDescription = "成功")
            MaiIcon(ref = MaiIcons.Status.warning, contentDescription = "警告")
            MaiIcon(ref = MaiIcons.Status.error, contentDescription = "错误")
            MaiIcon(ref = MaiIcons.Status.info, contentDescription = "信息")
            MaiIcon(ref = MaiIcons.Navigation.back, contentDescription = "返回")
            MaiIcon(ref = MaiIcons.Action.search, contentDescription = "搜索")
        }
    }
}
