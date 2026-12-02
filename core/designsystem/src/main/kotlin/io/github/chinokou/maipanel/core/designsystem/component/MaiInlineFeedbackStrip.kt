package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 紧凑内联状态反馈条：以内凹容器承载单条操作反馈、连接探测结果或轻量提醒，附带 [LiveRegionMode.Polite] 播报。
 *
 * 与整块色带的页面级 [MaiBanner] 分层，适合嵌在表单、登录卡片、设置子项与工具页内部。
 *
 * @param text 反馈正文。
 * @param modifier 修饰符。
 * @param status 状态语义，决定左侧指示色与文字颜色。
 * @param highlight 可选外框高亮状态。
 * @param icon 自定义图标；为空时按 [status] 取默认图标。
 * @param iconSize 左侧图标尺寸。
 * @param useStatusLed 为 true 时用 [MaiStatusLed] 呼吸灯取代图标（适用于进行中或在线探测态）。
 * @param ledActive 指示灯是否启用脉冲呼吸。
 * @param contentPadding 容器内边距。
 * @param horizontalGap 行内元素水平间距。
 * @param actionLabel 可选右侧小号按钮文案。
 * @param onAction 可选右侧小号按钮回调。
 * @param actionStyle 右侧按钮样式，默认 [MaiButtonStyle.Text]。
 */
@Composable
public fun MaiInlineFeedbackStrip(
    text: String,
    modifier: Modifier = Modifier,
    status: MaiStatus = MaiStatus.Info,
    highlight: MaiHighlightState = MaiHighlightState.None,
    icon: MaiIconRef? = null,
    iconSize: Dp = FEEDBACK_STRIP_ICON_SIZE,
    useStatusLed: Boolean = false,
    ledActive: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = MaiSpacing.card, vertical = MaiSpacing.inline),
    horizontalGap: Dp = MaiSpacing.inline,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionStyle: MaiButtonStyle = MaiButtonStyle.Text,
) {
    val textTone: MaiTextTone =
        if (status == MaiStatus.Neutral) {
            MaiTextTone.Secondary
        } else {
            status.statusTextTone()
        }
    MaiRecessedCard(
        highlight = highlight,
        modifier =
            modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite },
        contentPadding = contentPadding,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(horizontalGap),
        ) {
            if (useStatusLed) {
                MaiStatusLed(
                    active = ledActive,
                    activeColor = status.statusAccentColor(),
                )
            } else {
                MaiIcon(
                    ref = icon ?: status.statusIcon(),
                    contentDescription = null,
                    tint = status.statusForegroundTextColor(),
                    modifier = Modifier.size(iconSize),
                )
            }
            MaiText(
                text = text,
                role = MaiTextRole.Caption,
                tone = textTone,
                modifier = Modifier.weight(1f),
            )
            if (actionLabel != null && onAction != null) {
                MaiButton(
                    text = actionLabel,
                    onClick = onAction,
                    style = actionStyle,
                    size = MaiButtonSize.Small,
                )
            }
        }
    }
}

private val FEEDBACK_STRIP_ICON_SIZE: Dp = 16.dp

@MaiPreviews
@Composable
private fun MaiInlineFeedbackStripPreview() {
    MaiPreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
            MaiInlineFeedbackStrip(
                text = "正在探测实例连通性...",
                status = MaiStatus.Info,
                useStatusLed = true,
            )
            MaiInlineFeedbackStrip(
                text = "已清理 14.2 MB 缓存文件",
                status = MaiStatus.Success,
                actionLabel = "知道了",
                onAction = {},
            )
            MaiInlineFeedbackStrip(
                text = "连接超时，请检查主机地址与端口",
                status = MaiStatus.Danger,
            )
        }
    }
}
