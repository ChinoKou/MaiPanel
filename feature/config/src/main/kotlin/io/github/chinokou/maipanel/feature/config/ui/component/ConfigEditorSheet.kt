package io.github.chinokou.maipanel.feature.config.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.layout.SIDE_PANEL_MIN_WIDTH_DP
import io.github.chinokou.maipanel.core.designsystem.component.MaiBottomSheet
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.config.R

/**
 * 页面内的编辑浮层（docs/ARCHITECTURE.md §11.2）。
 *
 * wide 宽度从右侧滑入面板，其余宽度用底部面板；两者都覆盖内容区，点击遮罩关闭。浮层内容自带滚动，
 * 标题固定在顶部。
 *
 * @param title 标题。
 * @param onDismiss 关闭回调。
 * @param content 内容。
 */
@Composable
internal fun ConfigEditorSheet(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val wide: Boolean = LocalConfiguration.current.screenWidthDp >= SIDE_PANEL_MIN_WIDTH_DP
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaiColor.floatShadow)
                .pointerInput(onDismiss) { detectTapGestures { onDismiss() } },
    ) {
        val contentModifier: Modifier =
            Modifier
                .fillMaxWidth()
                .then(if (wide) Modifier.width(420.dp).fillMaxHeight() else Modifier)
                .pointerInput(Unit) { detectTapGestures { } }
        if (wide) {
            MaiSurface(
                kind = MaiSurfaceKind.Panel,
                modifier = contentModifier.align(Alignment.CenterEnd),
            ) {
                SheetContent(title = title, onDismiss = onDismiss, content = content)
            }
        } else {
            MaiBottomSheet(
                expanded = true,
                onExpandedChange = { expanded -> if (!expanded) onDismiss() },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                SheetContent(title = title, onDismiss = onDismiss, content = content)
            }
        }
    }
}

@Composable
private fun SheetContent(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
    ) {
        androidx.compose.foundation.layout.Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            MaiText(text = title, role = MaiTextRole.Subtitle, modifier = Modifier.weight(1f))
            MaiIconButton(
                icon = MaiIcons.Navigation.close,
                contentDescription = stringResource(R.string.config_bot_shared_close),
                onClick = onDismiss,
            )
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            content()
        }
    }
}
