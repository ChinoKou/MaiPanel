package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiElevation
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 卡片。
 *
 * 传入 [onClick] 时整张卡片可点击并带点击语义；标题使用 heading 语义。
 *
 * @param modifier 修饰符。
 * @param title 标题，可为空。
 * @param onClick 点击回调，为空表示静态卡片。
 * @param content 卡片内容。
 */
@Composable
public fun MaiCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    onClick: (() -> Unit)? = null,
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
    Surface(
        modifier = cardModifier,
        shape = MaiShape.card,
        color = MaiColor.surface,
        tonalElevation = MaiElevation.card,
        contentColor = MaiColor.content,
    ) {
        Column(modifier = Modifier.padding(MaiSpacing.card)) {
            if (title != null) {
                MaiText(
                    text = title,
                    role = MaiTextRole.Subtitle,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(modifier = Modifier.height(MaiSpacing.field))
            }
            content()
        }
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
 * @param content 分组内容。
 */
@Composable
public fun MaiSection(
    title: String,
    modifier: Modifier = Modifier,
    titleModifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier) {
        MaiText(
            text = title,
            role = MaiTextRole.Subtitle,
            modifier =
                titleModifier
                    .semantics { heading() }
                    .testTag(MaiTestTags.SECTION_TITLE),
        )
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
    val accent: Color = status.color()
    val borderWidth: Dp = LocalMaiThemeTokens.current.depth.lineWidth
    Row(
        modifier =
            modifier
                .background(
                    color = accent.copy(alpha = MaiComponentMetrics.STATUS_PILL_BACKGROUND_ALPHA),
                    shape = MaiShape.pill,
                ).border(
                    width = borderWidth,
                    color = accent.copy(alpha = MaiComponentMetrics.STATUS_PILL_BORDER_ALPHA),
                    shape = MaiShape.pill,
                ).padding(horizontal = MaiSpacing.inline, vertical = MaiSpacing.listItem / 2)
                .semantics(mergeDescendants = true) { stateDescription = text },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
    ) {
        MaiIcon(
            ref = status.icon(),
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(MaiComponentMetrics.statusPillIconSize).testTag(MaiTestTags.STATUS_PILL_ICON),
        )
        MaiText(text = text, role = MaiTextRole.Caption)
    }
}

@Composable
private fun MaiStatus.color(): Color =
    when (this) {
        MaiStatus.Success -> MaiColor.success
        MaiStatus.Warning -> MaiColor.warning
        MaiStatus.Danger -> MaiColor.danger
        MaiStatus.Info -> MaiColor.info
        MaiStatus.Neutral -> MaiColor.contentSecondary
    }

private fun MaiStatus.icon(): MaiIconRef =
    when (this) {
        MaiStatus.Success -> MaiIcons.Status.success
        MaiStatus.Warning -> MaiIcons.Status.warning
        MaiStatus.Danger -> MaiIcons.Status.error
        MaiStatus.Info -> MaiIcons.Status.info
        MaiStatus.Neutral -> MaiIcons.Status.info
    }

@MaiPreviews
@Composable
private fun MaiCardPreview() {
    MaiPreviewSurface {
        MaiCard(title = "实例状态") {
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
                MaiIcon(ref = MaiIcons.Navigation.expand, contentDescription = null)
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
