package io.github.chinokou.maipanel.feature.panel.connection.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.panel.connection.R
import io.github.chinokou.maipanel.feature.panel.connection.ui.ConnectionTestTags

/**
 * 历史连接面板的内容（docs/ARCHITECTURE.md §10.1）。
 *
 * 浮层容器、拖拽与收起动画由 `MaiOverlays.bottomSheet()` 的导航场景提供，这里不再嵌套底部面板。
 * 选中实例只交给登录页替换表单内容，不切换会话。
 *
 * @param state 面板状态。
 * @param onSelect 选中实例；null 表示新建连接。
 * @param onDismiss 关闭面板。
 * @param modifier 修饰符。
 */
@Composable
internal fun ConnectionHistorySheet(
    state: ConnectionHistoryUiState,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = MaiSpacing.inline),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MaiText(
                text = stringResource(R.string.connection_history_title),
                role = MaiTextRole.Subtitle,
                modifier = Modifier.weight(1f),
            )
            MaiButton(
                text = stringResource(R.string.connection_history_close),
                onClick = onDismiss,
                style = MaiButtonStyle.Text,
            )
        }
        MaiButton(
            text = stringResource(R.string.connection_history_new),
            onClick = { onSelect(null) },
            style = MaiButtonStyle.Secondary,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaiSpacing.page)
                    .testTag(ConnectionTestTags.HISTORY_NEW),
        )
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        ) {
            state.items.forEachIndexed { index, item ->
                MaiListRow(
                    title = item.displayName,
                    subtitle = item.address,
                    onClick = { onSelect(item.id) },
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                            if (item.autoLogin) {
                                MaiText(
                                    text = stringResource(R.string.connection_history_auto_login),
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                )
                            }
                            if (item.current) {
                                MaiText(
                                    text = stringResource(R.string.connection_history_current),
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.AccentText,
                                )
                            }
                        }
                    },
                    modifier = Modifier.testTag(ConnectionTestTags.HISTORY_ITEM_PREFIX + item.id),
                )
                if (index < state.items.lastIndex) {
                    MaiDivider(horizontalInset = MaiSpacing.page)
                }
            }
        }
    }
}
