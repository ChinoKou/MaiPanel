package io.github.chinokou.maipanel.core.designsystem.component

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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiDomain
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 面向资源条目与任务分工项的通用结构化卡片组件，统一标题、图标徽章、标签与底部操作栏布局。
 *
 * 标题区域通过权重列与流式尾标隔离短标签，避免窄屏下主名称被挤压为单字换行；扩展摘要放入内凹
 * [MaiSurfaceKind.Screen] 表面中，底部操作区以标准分割线与流式按钮排布承接触摸目标。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
public fun MaiResourceCard(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    titleBadge: (@Composable FlowRowScope.() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    accentColor: Color? = null,
    onClick: (() -> Unit)? = null,
    tags: (@Composable FlowRowScope.() -> Unit)? = null,
    detailContent: (@Composable ColumnScope.() -> Unit)? = null,
    actions: (@Composable FlowRowScope.() -> Unit)? = null,
) {
    MaiCard(
        modifier = modifier,
        onClick = onClick,
        accentColor = accentColor,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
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
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 3),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        MaiText(
                            text = title,
                            role = MaiTextRole.Subtitle,
                            maxLines = 2,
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
                }
                if (trailing != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                        content = trailing,
                    )
                }
            }

            if (tags != null) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                    itemVerticalAlignment = Alignment.CenterVertically,
                    content = tags,
                )
            }

            if (detailContent != null) {
                MaiSurface(
                    kind = MaiSurfaceKind.Screen,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(MaiSpacing.inline),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                        content = detailContent,
                    )
                }
            }

            if (actions != null) {
                MaiDivider()
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                    itemVerticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@MaiPreviews
@Composable
private fun MaiResourceCardPreview() {
    MaiPreviewSurface {
        MaiResourceCard(
            title = "deepseek-reasoner",
            subtitle = "deepseek/deepseek-reasoner",
            leading = {
                MaiIconBadge(
                    icon = MaiIcons.Domain.models,
                    size = MaiIconBadgeSize.Medium,
                    tone = MaiIconBadgeTone.Domain(MaiDomain.Plugins),
                )
            },
            titleBadge = {
                MaiStatusDot(status = MaiStatus.Success)
            },
            trailing = {
                MaiStatusPill(text = "已使用", status = MaiStatus.Success)
            },
            tags = {
                MaiKeyValueTag(label = "厂商", value = "DeepSeek")
                MaiKeyValueTag(label = "类型", value = "文本生成")
                MaiTag(text = "视觉", tone = MaiTagTone.Accent)
            },
            detailContent = {
                MaiText(
                    text = "能力测试通过 · 320 ms · 文本与工具调用正常",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.ScreenContent,
                )
            },
            actions = {
                MaiButton(
                    text = "测试",
                    onClick = {},
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                )
                MaiButton(
                    text = "编辑",
                    onClick = {},
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                )
                MaiButton(
                    text = "删除",
                    onClick = {},
                    style = MaiButtonStyle.Text,
                    size = MaiButtonSize.Small,
                )
            },
        )
    }
}
