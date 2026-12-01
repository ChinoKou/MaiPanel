package io.github.chinokou.maipanel.feature.panel.connection.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusLed
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.panel.connection.R
import io.github.chinokou.maipanel.feature.panel.connection.ui.ConnectionTestTags

/**
 * 历史连接面板的内容（docs/ARCHITECTURE.md §10.1）。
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
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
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
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaiSpacing.page)
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            state.items.forEach { item ->
                MaiCard(
                    accentColor = if (item.current) MaiColor.accent else null,
                    contentPadding = PaddingValues(horizontal = MaiSpacing.card, vertical = 12.dp),
                    onClick = { onSelect(item.id) },
                    modifier = Modifier.fillMaxWidth().testTag(ConnectionTestTags.HISTORY_ITEM_PREFIX + item.id),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        MaiStatusLed(active = item.current, activeColor = MaiColor.accent)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            MaiText(
                                text = item.displayName,
                                role = MaiTextRole.Subtitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (item.isBridge) {
                                MaiTag(
                                    text = stringResource(R.string.connection_badge_bridge),
                                    tone = MaiTagTone.Status(MaiStatus.Info),
                                )
                            } else {
                                MaiText(
                                    text = item.address,
                                    role = MaiTextRole.Code,
                                    tone = MaiTextTone.Secondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            if (item.current) {
                                MaiText(
                                    text = stringResource(R.string.connection_history_current),
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.AccentText,
                                )
                            }
                            if (item.autoLogin) {
                                MaiText(
                                    text = stringResource(R.string.connection_history_auto_login),
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
