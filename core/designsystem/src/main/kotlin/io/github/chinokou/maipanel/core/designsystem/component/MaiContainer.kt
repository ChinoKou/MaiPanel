package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 卡片。
 *
 * 卡片是凸起面板：底色、点阵、结构线与斜面由 [MaiSurface] 绘制（docs/ARCHITECTURE.md §11.4
 * 第 2 条）。传入 [onClick] 时整张卡片可点击并带点击语义；标题使用 heading 语义。
 * 可选搭配副标题、标题徽标、右侧尾标、左侧识别色带与底部附加区域。
 *
 * @param modifier 修饰符。
 * @param title 标题，可为空。
 * @param onClick 点击回调，为空表示静态卡片。
 * @param subtitle 副标题说明文字，可为空。
 * @param icon 标题左侧图标，可为空。
 * @param accentColor 左侧识别色带颜色，为空时不显示色带。
 * @param headerTrailing 标题行右侧扩展区，可为空。
 * @param footer 卡片底部分区内容，可为空。
 * @param contentPadding 卡片内部边距。
 * @param contentSpacing 卡片正文多个子块之间的默认垂直间距；默认 `0.dp`，适用于内部自管间距或行间分割线的列表卡片。
 * @param content 卡片内容。
 */
@Composable
public fun MaiCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    onClick: (() -> Unit)? = null,
    subtitle: String? = null,
    icon: MaiIconRef? = null,
    accentColor: Color? = null,
    headerTrailing: (@Composable RowScope.() -> Unit)? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(MaiSpacing.card),
    contentSpacing: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    // 可点击卡片把 48dp 触摸目标放在自己的可点击节点上，调用方的标记与尺寸修饰符排在其后；
    // 整张卡片是一次操作，角色按按钮给出（docs/ARCHITECTURE.md §11.4 第 3 条）。
    val cardModifier: Modifier =
        if (onClick == null) {
            modifier
        } else {
            Modifier
                .minimumInteractiveComponentSize()
                .heightIn(min = MaiSize.touchTarget)
                .then(modifier)
                .clickable(onClick = onClick, role = Role.Button)
        }
    val innerPadding = if (accentColor != null) PaddingValues(0.dp) else contentPadding
    val layoutDirection = LocalLayoutDirection.current
    val hasHorizontalCardPadding: Boolean =
        contentPadding.calculateStartPadding(layoutDirection) > 0.dp ||
            contentPadding.calculateEndPadding(layoutDirection) > 0.dp
    val childListRowPadding: PaddingValues =
        if (hasHorizontalCardPadding) {
            PaddingValues(horizontal = 0.dp, vertical = MaiSpacing.listItem)
        } else {
            PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.listItem)
        }
    MaiSurface(
        kind = MaiSurfaceKind.Panel,
        modifier = cardModifier,
        contentPadding = innerPadding,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides MaiColor.content,
            LocalMaiListRowContentPadding provides childListRowPadding,
        ) {
            if (accentColor != null) {
                val tokens = LocalMaiThemeTokens.current
                val stripeWidth: Dp = MaiComponentMetrics.cardAccentStripeWidth
                val stripeInset: Dp = if (tokens.texture != null) tokens.depth.lineWidth else 0.dp
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .drawBehind {
                                val insetPx: Float = stripeInset.toPx()
                                drawRect(
                                    color = accentColor,
                                    topLeft = Offset(x = insetPx, y = insetPx),
                                    size =
                                        Size(
                                            width = stripeWidth.toPx(),
                                            height = (size.height - insetPx * 2f).coerceAtLeast(0f),
                                        ),
                                )
                            }.padding(start = stripeInset + stripeWidth)
                            .padding(contentPadding),
                ) {
                    MaiCardBody(
                        title = title,
                        subtitle = subtitle,
                        icon = icon,
                        accentColor = accentColor,
                        headerTrailing = headerTrailing,
                        footer = footer,
                        contentSpacing = contentSpacing,
                        content = content,
                    )
                }
            } else {
                Column {
                    MaiCardBody(
                        title = title,
                        subtitle = subtitle,
                        icon = icon,
                        accentColor = null,
                        headerTrailing = headerTrailing,
                        footer = footer,
                        contentSpacing = contentSpacing,
                        content = content,
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.MaiCardBody(
    title: String?,
    subtitle: String?,
    icon: MaiIconRef?,
    accentColor: Color?,
    headerTrailing: (@Composable RowScope.() -> Unit)?,
    footer: (@Composable ColumnScope.() -> Unit)?,
    contentSpacing: Dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val hasHeader = title != null || subtitle != null || icon != null || headerTrailing != null
    if (hasHeader) {
        if (subtitle == null && icon == null && headerTrailing == null && title != null) {
            MaiText(
                text = title,
                role = MaiTextRole.Subtitle,
                modifier = Modifier.semantics { heading() },
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) {
                    MaiIconBadge(
                        icon = icon,
                        size = MaiIconBadgeSize.Small,
                        tone = if (accentColor != null) MaiIconBadgeTone.Custom(accentColor) else MaiIconBadgeTone.Neutral,
                    )
                    Spacer(modifier = Modifier.width(MaiSpacing.inline))
                }
                Column(modifier = Modifier.weight(1f)) {
                    if (title != null) {
                        MaiText(
                            text = title,
                            role = MaiTextRole.Subtitle,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                    if (!subtitle.isNullOrBlank()) {
                        MaiText(
                            text = subtitle,
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                    }
                }
                if (headerTrailing != null) {
                    Spacer(modifier = Modifier.width(MaiSpacing.inline))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                        content = headerTrailing,
                    )
                }
            }
        }
        val tokens = LocalMaiThemeTokens.current
        if (tokens.texture != null) {
            Spacer(modifier = Modifier.height(MaiSpacing.field))
            MaiDivider(engraved = true)
        }
        Spacer(modifier = Modifier.height(if (contentSpacing > 0.dp) contentSpacing else MaiSpacing.field))
    }
    if (contentSpacing > 0.dp) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(contentSpacing),
            content = content,
        )
    } else {
        content()
    }
    if (footer != null) {
        Spacer(modifier = Modifier.height(if (contentSpacing > 0.dp) contentSpacing else MaiSpacing.field))
        MaiDivider(engraved = LocalMaiThemeTokens.current.texture != null)
        Spacer(modifier = Modifier.height(MaiSpacing.field))
        Column(content = footer)
    }
}

/**
 * 水平分割线。
 *
 * 默认绘制 1dp 轻量分隔线，适合列表项与紧凑行间分隔；[engraved] 为 true 且处于带纹理的拟物主题时，
 * 绘制 1dp 暗线加 1dp 亮线的刻槽，用于卡片头部、脚部与大区块的结构分界。
 *
 * @param modifier 修饰符。
 * @param engraved 是否绘制拟物刻槽样式；默认 false。
 * @param horizontalInset 左右水平内缩留白；在零水平边距容器内分隔列表行时使用，避免紧贴容器边框。
 */
@Composable
public fun MaiDivider(
    modifier: Modifier = Modifier,
    engraved: Boolean = false,
    horizontalInset: Dp = 0.dp,
) {
    val tokens = LocalMaiThemeTokens.current
    val insetModifier: Modifier =
        if (horizontalInset > 0.dp) {
            modifier.padding(horizontal = horizontalInset)
        } else {
            modifier
        }
    if (engraved && tokens.texture != null) {
        Column(modifier = insetModifier.fillMaxWidth()) {
            Spacer(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(MaiComponentMetrics.engravedDividerLineHeight)
                        .background(tokens.color.bevelDark),
            )
            Spacer(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(MaiComponentMetrics.engravedDividerLineHeight)
                        .background(tokens.color.bevelBright),
            )
        }
    } else {
        Spacer(
            modifier =
                insetModifier
                    .fillMaxWidth()
                    .height(MaiComponentMetrics.subtleDividerHeight)
                    .background(tokens.color.divider),
        )
    }
}

/**
 * 分组：标题加内容槽，标题使用 heading 语义。
 *
 * 页面要让标题与列表行使用相同的左边界时，用 [titleModifier] 给标题加页面边距；内容槽的边距由内容自己给出。
 *
 * @param title 分组标题。
 * @param modifier 修饰符。
 * @param titleModifier 标题的修饰符。
 * @param subtitle 副标题说明文字，可为空。
 * @param icon 标题前置图标，可为空。
 * @param trailing 标题行右侧扩展区，可为空。
 * @param content 分组内容。
 */
@Composable
public fun MaiSection(
    title: String,
    modifier: Modifier = Modifier,
    titleModifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: MaiIconRef? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier) {
        if (subtitle == null && icon == null && trailing == null) {
            MaiText(
                text = title,
                role = MaiTextRole.Subtitle,
                modifier =
                    titleModifier
                        .semantics { heading() }
                        .testTag(MaiTestTags.SECTION_TITLE),
            )
        } else {
            Row(
                modifier = titleModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) {
                    MaiIcon(
                        ref = icon,
                        contentDescription = null,
                        tint = MaiColor.accentText,
                        modifier = Modifier.size(MaiComponentMetrics.statusPillIconSize),
                    )
                    Spacer(modifier = Modifier.width(MaiSpacing.inline))
                }
                Column(modifier = Modifier.weight(1f)) {
                    MaiText(
                        text = title,
                        role = MaiTextRole.Subtitle,
                        modifier =
                            Modifier
                                .semantics { heading() }
                                .testTag(MaiTestTags.SECTION_TITLE),
                    )
                    if (!subtitle.isNullOrBlank()) {
                        MaiText(
                            text = subtitle,
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                    }
                }
                if (trailing != null) {
                    Spacer(modifier = Modifier.width(MaiSpacing.inline))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                        content = trailing,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(MaiSpacing.field))
        content()
    }
}

/** 状态标签的状态取值；颜色之外另有图标与文字表达。 */
public enum class MaiStatus {
    /** 正常与成功。 */
    Success,

    /** 需要注意。 */
    Warning,

    /** 失败与危险。 */
    Danger,

    /** 一般信息。 */
    Info,

    /** 没有状态含义。 */
    Neutral,
}

/**
 * 状态标签：文字加图标，状态用 stateDescription 表达。
 *
 * 方角徽标按变体取底色：成功为强调色、警告为主操作色、危险为危险色、信息与中性为键帽底色；
 * 文字与图标使用对应底色上的前景色。
 *
 * @param text 状态文字。
 * @param modifier 修饰符。
 * @param status 状态取值。
 */
@Composable
public fun MaiStatusPill(
    text: String,
    modifier: Modifier = Modifier,
    status: MaiStatus = MaiStatus.Neutral,
) {
    val lineColor = LocalMaiThemeTokens.current.color.border
    val lineWidth = LocalMaiThemeTokens.current.depth.lineWidth
    val borderedModifier =
        if (status == MaiStatus.Info || status == MaiStatus.Neutral) {
            Modifier.border(width = lineWidth, color = lineColor, shape = MaiShape.pill)
        } else {
            Modifier
        }
    Row(
        modifier =
            modifier
                .background(color = status.fill(), shape = MaiShape.pill)
                .then(borderedModifier)
                .padding(horizontal = MaiSpacing.inline, vertical = MaiSpacing.listItem / 2)
                .semantics(mergeDescendants = true) { stateDescription = text },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
    ) {
        MaiIcon(
            ref = status.statusIcon(),
            contentDescription = null,
            tint = status.foreground(),
            modifier = Modifier.size(MaiComponentMetrics.statusPillIconSize).testTag(MaiTestTags.STATUS_PILL_ICON),
        )
        MaiText(
            text = text,
            role = MaiTextRole.Caption,
            tone = status.pillTextTone(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun MaiStatus.statusAccentColor(): Color =
    when (this) {
        MaiStatus.Success -> MaiColor.success
        MaiStatus.Warning -> MaiColor.warning
        MaiStatus.Danger -> MaiColor.danger
        MaiStatus.Info -> MaiColor.info
        MaiStatus.Neutral -> MaiColor.contentSecondary
    }

@Composable
internal fun MaiStatus.statusForegroundTextColor(): Color =
    when (this) {
        MaiStatus.Success -> MaiColor.successText
        MaiStatus.Warning -> MaiColor.warningText
        MaiStatus.Danger -> MaiColor.dangerText
        MaiStatus.Info -> MaiColor.infoText
        MaiStatus.Neutral -> MaiColor.contentSecondary
    }

internal fun MaiStatus.statusTextTone(): MaiTextTone =
    when (this) {
        MaiStatus.Success -> MaiTextTone.SuccessText
        MaiStatus.Warning -> MaiTextTone.WarningText
        MaiStatus.Danger -> MaiTextTone.DangerText
        MaiStatus.Info -> MaiTextTone.InfoText
        MaiStatus.Neutral -> MaiTextTone.Secondary
    }

internal fun MaiStatus.statusIcon(): MaiIconRef =
    when (this) {
        MaiStatus.Success -> MaiIcons.Status.success
        MaiStatus.Warning -> MaiIcons.Status.warning
        MaiStatus.Danger -> MaiIcons.Status.error
        MaiStatus.Info -> MaiIcons.Status.info
        MaiStatus.Neutral -> MaiIcons.Status.info
    }

@Composable
private fun MaiStatus.fill(): Color =
    when (this) {
        MaiStatus.Success -> MaiColor.accent
        MaiStatus.Warning -> MaiColor.primaryAction
        MaiStatus.Danger -> MaiColor.danger
        MaiStatus.Info, MaiStatus.Neutral -> MaiColor.keycap
    }

@Composable
private fun MaiStatus.foreground(): Color =
    when (this) {
        MaiStatus.Success -> MaiColor.onAccent
        MaiStatus.Warning -> MaiColor.onPrimaryAction
        MaiStatus.Danger -> MaiColor.onDanger
        MaiStatus.Info -> MaiColor.infoText
        MaiStatus.Neutral -> MaiColor.contentSecondary
    }

private fun MaiStatus.pillTextTone(): MaiTextTone =
    when (this) {
        MaiStatus.Success -> MaiTextTone.OnAccent
        MaiStatus.Warning -> MaiTextTone.OnPrimaryAction
        MaiStatus.Danger -> MaiTextTone.OnDanger
        MaiStatus.Info -> MaiTextTone.InfoText
        MaiStatus.Neutral -> MaiTextTone.Secondary
    }

@MaiPreviews
@Composable
private fun MaiCardPreview() {
    MaiPreviewSurface {
        MaiCard(
            title = "实例状态",
            subtitle = "主节点连接与心跳",
            icon = MaiIcons.Domain.connection,
            accentColor = MaiColor.success,
            headerTrailing = { MaiStatusPill(text = "在线", status = MaiStatus.Success) },
        ) {
            MaiText(text = "已连接，版本 1.0.0。")
        }
        Spacer(modifier = Modifier.height(MaiSpacing.field))
        MaiCard(title = "可点击卡片", onClick = {}) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MaiIcon(ref = MaiIcons.Domain.connection, contentDescription = null)
                Spacer(modifier = Modifier.width(MaiSpacing.inline))
                MaiText(text = "打开连接设置", modifier = Modifier.weight(1f))
                MaiIcon(ref = MaiIcons.Navigation.forward, contentDescription = null)
            }
        }
    }
}

@MaiPreviews
@Composable
private fun MaiSectionPreview() {
    MaiPreviewSurface {
        MaiSection(title = "基础设置") {
            MaiText(text = "第一项")
            MaiText(text = "第二项")
        }
        Spacer(modifier = Modifier.height(MaiSpacing.section))
        MaiSection(title = "关于") {
            MaiText(text = "版本与许可信息。", tone = MaiTextTone.Secondary)
        }
    }
}

@MaiPreviews
@Composable
private fun MaiStatusPillPreview() {
    MaiPreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
            MaiStatusPill(text = "运行中", status = MaiStatus.Success)
            MaiStatusPill(text = "需要注意", status = MaiStatus.Warning)
            MaiStatusPill(text = "已断开", status = MaiStatus.Danger)
            MaiStatusPill(text = "等待确认", status = MaiStatus.Info)
            MaiStatusPill(text = "未知")
        }
    }
}
