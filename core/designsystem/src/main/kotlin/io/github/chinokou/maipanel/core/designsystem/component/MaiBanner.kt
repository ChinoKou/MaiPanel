package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 页面顶部与模块内部的轻量提示横幅，包含状态识别条、图标、标题、说明与可选操作按钮。
 */
@Composable
public fun MaiBanner(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    status: MaiStatus = MaiStatus.Info,
    icon: MaiIconRef? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val accentColor = status.statusAccentColor()
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clip(MaiShape.field)
                .background(accentColor.copy(alpha = BANNER_BACKGROUND_ALPHA))
                .border(
                    width = MaiComponentMetrics.bannerBorderWidth,
                    color = accentColor.copy(alpha = BANNER_BORDER_ALPHA),
                    shape = MaiShape.field,
                ).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .width(MaiComponentMetrics.bannerAccentStripeWidth)
                    .fillMaxHeight()
                    .background(accentColor),
        )
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(
                        horizontal = MaiSpacing.listItem,
                        vertical = MaiComponentMetrics.bannerVerticalPadding,
                    ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            MaiIcon(
                ref = icon ?: status.statusIcon(),
                contentDescription = null,
                tint = status.statusForegroundTextColor(),
                modifier = Modifier.size(MaiComponentMetrics.bannerIconSize),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
            ) {
                MaiText(
                    text = title,
                    role = MaiTextRole.Label,
                    tone = status.statusTextTone(),
                )
                if (!message.isNullOrBlank()) {
                    MaiText(
                        text = message,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
            }
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.width(MaiSpacing.inline / 2))
                MaiButton(
                    text = actionLabel,
                    onClick = onAction,
                    style = MaiButtonStyle.Text,
                    size = MaiButtonSize.Small,
                )
            }
        }
    }
}

/**
 * 可折叠的多条提示横幅，用于页面顶部的配置提醒、校验汇总与可清理提示列表。
 */
@Composable
public fun MaiCollapsibleBanner(
    title: String,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    status: MaiStatus = MaiStatus.Warning,
    icon: MaiIconRef? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    toggleLabel: String? = null,
    expandedContent: @Composable ColumnScope.() -> Unit,
) {
    val accentColor = status.statusAccentColor()
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clip(MaiShape.field)
                .background(accentColor.copy(alpha = BANNER_BACKGROUND_ALPHA))
                .border(
                    width = MaiComponentMetrics.bannerBorderWidth,
                    color = accentColor.copy(alpha = BANNER_BORDER_ALPHA),
                    shape = MaiShape.field,
                ),
    ) {
        Box(
            modifier =
                Modifier
                    .width(MaiComponentMetrics.bannerAccentStripeWidth)
                    .fillMaxHeight()
                    .background(accentColor),
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            start = MaiSpacing.listItem,
                            end = MaiSpacing.inline,
                            top = MaiSpacing.inline / 2,
                            bottom = MaiSpacing.inline / 2,
                        ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                Row(
                    modifier =
                        Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .heightIn(min = MaiSize.touchTarget)
                            .clip(MaiShape.field)
                            .clickable(role = Role.Button, onClick = onToggleExpand)
                            .semantics(mergeDescendants = true) {}
                            .padding(vertical = MaiSpacing.inline / 2),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    MaiIcon(
                        ref = icon ?: status.statusIcon(),
                        contentDescription = null,
                        tint = status.statusForegroundTextColor(),
                        modifier = Modifier.size(MaiComponentMetrics.bannerIconSize),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 3),
                    ) {
                        MaiText(
                            text = title,
                            role = MaiTextRole.Label,
                            tone = status.statusTextTone(),
                        )
                        if (!message.isNullOrBlank()) {
                            MaiText(
                                text = message,
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                            )
                        }
                    }
                    MaiIcon(
                        ref = if (expanded) MaiIcons.Navigation.collapse else MaiIcons.Navigation.expand,
                        contentDescription = toggleLabel,
                        tint = MaiColor.contentSecondary,
                        modifier = Modifier.size(MaiComponentMetrics.summaryChevronSize),
                    )
                }
                if (actionLabel != null && onAction != null) {
                    MaiButton(
                        text = actionLabel,
                        onClick = onAction,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                    )
                }
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(
                                start = MaiSpacing.card,
                                end = MaiSpacing.card,
                                bottom = MaiSpacing.field,
                            ),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                ) {
                    MaiDivider(engraved = false)
                    Spacer(modifier = Modifier.height(MaiSpacing.inline / 4))
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = MaiComponentMetrics.bannerExpandedMaxHeight)
                                .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                        content = expandedContent,
                    )
                }
            }
        }
    }
}

private const val BANNER_BACKGROUND_ALPHA: Float = 0.10f

private const val BANNER_BORDER_ALPHA: Float = 0.30f

@MaiPreviews
@Composable
private fun MaiBannerPreview() {
    MaiPreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
            MaiBanner(
                title = "存在未保存的参数变更",
                message = "共 3 个分组待同步到运行中的实例。",
                status = MaiStatus.Warning,
                actionLabel = "立即查看",
                onAction = {},
            )
            MaiBanner(
                title = "当前配置已生效",
                status = MaiStatus.Success,
            )
            MaiCollapsibleBanner(
                title = "检测到 2 项配置提醒",
                expanded = true,
                onToggleExpand = {},
                actionLabel = "一键清理",
                onAction = {},
            ) {
                MaiText(
                    text = "vlm 没有配置模型，该任务不会执行",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                MaiText(
                    text = "a_memorix 没有配置模型，该任务不会执行",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
        }
    }
}
