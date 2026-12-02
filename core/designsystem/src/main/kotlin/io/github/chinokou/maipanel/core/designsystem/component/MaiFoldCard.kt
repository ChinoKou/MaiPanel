package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/** 计算折叠卡片箭头旋转角度：展开时朝上，收起时朝下。 */
internal fun foldChevronRotation(expanded: Boolean): Float = if (expanded) 180f else 0f

/**
 * 可折叠展开的分组面板卡片（docs/ARCHITECTURE.md §11.4）。
 *
 * 常显头部支持图标徽章、主标题、副标题、标题附属徽标以及右侧统计和状态操作，点击头部切换展开；
 * [compact] 模式减小垂直内边距，用于列表底部聚合提示等次要条目。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
public fun MaiFoldCard(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    accentColor: Color? = null,
    compact: Boolean = false,
    titleMaxLines: Int = if (compact) 2 else 1,
    contentPadding: PaddingValues =
        if (compact) {
            PaddingValues(horizontal = MaiSpacing.card, vertical = MaiSpacing.inline)
        } else {
            PaddingValues(MaiSpacing.card)
        },
    enforceHeaderTouchMinHeight: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    titleBadge: (@Composable FlowRowScope.() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    headerExtra: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    MaiFoldCardContainer(
        expanded = expanded,
        onToggle = onToggle,
        modifier = modifier,
        accentColor = accentColor,
        contentPadding = contentPadding,
        showDivider = true,
        enforceHeaderTouchMinHeight = enforceHeaderTouchMinHeight,
        trailing = trailing,
        header = {
            if (leading != null) {
                leading()
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 3),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 4),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    MaiText(
                        text = title,
                        role = if (compact) MaiTextRole.Body else MaiTextRole.Subtitle,
                        maxLines = titleMaxLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (titleBadge != null) {
                        titleBadge()
                    }
                }
                if (!subtitle.isNullOrBlank()) {
                    MaiText(
                        text = subtitle,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (headerExtra != null) {
                    headerExtra()
                }
            }
        },
        content = content,
    )
}

@Composable
private fun MaiFoldCardContainer(
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier,
    accentColor: Color?,
    contentPadding: PaddingValues,
    showDivider: Boolean,
    enforceHeaderTouchMinHeight: Boolean,
    trailing: (@Composable RowScope.() -> Unit)?,
    header: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val chevronRotation: Float by animateFloatAsState(
        targetValue = foldChevronRotation(expanded = expanded),
        animationSpec = tween(durationMillis = MaiMotion.medium, easing = MaiMotion.mediumEasing),
        label = "maiFoldChevronRotation",
    )
    val headerModifier: Modifier =
        Modifier
            .fillMaxWidth()
            .let { base -> if (enforceHeaderTouchMinHeight) base.minimumInteractiveComponentSize() else base }
            .clip(MaiShape.field)
            .clickable(role = Role.Button, onClick = onToggle)

    MaiCard(
        modifier = modifier.fillMaxWidth(),
        accentColor = accentColor,
        contentPadding = contentPadding,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = headerModifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                header()
                if (trailing != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                    ) {
                        trailing()
                        MaiIcon(
                            ref = MaiIcons.Navigation.expand,
                            contentDescription = null,
                            tint = MaiColor.contentSecondary,
                            modifier = Modifier.size(16.dp).rotate(chevronRotation),
                        )
                    }
                } else {
                    MaiIcon(
                        ref = MaiIcons.Navigation.expand,
                        contentDescription = null,
                        tint = MaiColor.contentSecondary,
                        modifier = Modifier.size(16.dp).rotate(chevronRotation),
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
                            .padding(top = MaiSpacing.inline),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    if (showDivider) {
                        MaiDivider(engraved = false)
                    }
                    content()
                }
            }
        }
    }
}

@MaiPreviews
@Composable
private fun MaiFoldCardPreview() {
    MaiPreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
            MaiFoldCard(
                title = "DeepSeek",
                subtitle = "openai · 已保存密钥",
                expanded = true,
                onToggle = {},
                accentColor = MaiColor.success,
                leading = {
                    MaiIconBadge(
                        icon = MaiIcons.Domain.connection,
                        size = MaiIconBadgeSize.Medium,
                        tone = MaiIconBadgeTone.Accent,
                    )
                },
                trailing = {
                    MaiTag(text = "3 个模型", tone = MaiTagTone.Accent)
                },
            ) {
                MaiText(text = "deepseek-chat", role = MaiTextRole.Body)
            }
            MaiFoldCard(
                title = "8 项功能未分配模型（可选）",
                expanded = false,
                compact = true,
                onToggle = {},
            ) {
                MaiText(text = "展开后列出各个条目", role = MaiTextRole.Caption)
            }
        }
    }
}
