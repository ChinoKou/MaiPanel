package io.github.chinokou.maipanel.feature.apps.learning.ui.expression

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 表达方式统一卡片骨架（查看表达方式、聚类详情、AI 审核记录共用）。
 *
 * 由上至下固定四层结构：
 * 1. 使用情境正文（直接作为标题左对齐）+ 右侧控件（精选切换按钮或审核结果徽标）
 * 2. 表达风格柔和微凹框（内嵌「风格」强调短标与正文基线齐平）
 * 3. 可选折叠详情区（如 AI 审核理由与操作按钮，位于风格块与底部元信息之间）
 * 4. 底部元信息行（归属聊天 + 时间/频次 + 可选最右折叠指示图标）
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ExpressionRecordCard(
    situation: String,
    style: String,
    metaLeft: String,
    metaRight: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    metaLeftTone: MaiTextTone = MaiTextTone.Secondary,
    titleTone: MaiTextTone = MaiTextTone.Content,
    situationMaxLines: Int = 2,
    styleMaxLines: Int = 2,
    expandable: Boolean = false,
    expanded: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    statusBadge: (@Composable () -> Unit)? = null,
    expandableContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val clickModifier =
        when {
            onClick != null && onLongClick != null -> {
                Modifier.combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                )
            }

            onClick != null -> {
                Modifier.clickable(role = Role.Button, onClick = onClick)
            }

            else -> {
                Modifier
            }
        }

    MaiCard(
        accentColor = accentColor,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        contentSpacing = 7.dp,
        modifier = modifier.fillMaxWidth().then(clickModifier),
    ) {
        // 第 1 层：使用情境正文 + 右侧控件
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (leading != null) {
                leading()
            }
            MaiText(
                text = situation.ifBlank { "（无情境说明）" },
                role = MaiTextRole.Subtitle,
                tone = titleTone,
                maxLines = situationMaxLines,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (statusBadge != null) {
                statusBadge()
            }
        }

        // 第 2 层：表达风格柔和微凹块
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaiColor.surfaceSunken)
                    .border(
                        width = 1.dp,
                        color = MaiColor.border.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(6.dp),
                    ).padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MaiText(
                text = "风格",
                role = MaiTextRole.Caption,
                tone = MaiTextTone.AccentText,
                maxLines = 1,
                modifier = Modifier.alignByBaseline(),
            )
            MaiText(
                text = style.ifBlank { "（无表达风格）" },
                role = MaiTextRole.Body,
                tone = MaiTextTone.Content,
                maxLines = styleMaxLines,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).alignByBaseline(),
            )
        }

        // 第 3 层（按需展开）：详情说明与动作按钮
        if (expandableContent != null) {
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MaiDivider(engraved = false)
                    expandableContent()
                }
            }
        }

        // 第 4 层：底部元信息行
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MaiText(
                text = metaLeft,
                role = MaiTextRole.Caption,
                tone = metaLeftTone,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (metaRight.isNotBlank()) {
                MaiText(
                    text = metaRight,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    maxLines = 1,
                )
            }
            if (expandable) {
                MaiIcon(
                    ref = if (expanded) MaiIcons.Navigation.collapse else MaiIcons.Navigation.expand,
                    contentDescription = if (expanded) "收起详情" else "展开详情",
                    tint = MaiColor.contentSecondary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

/**
 * 右上角一键切换的「精选 / 已精选」五角星控件。
 *
 * 未精选时为低饱和线框态（线框五角星 + 「精选」），点击后直接点亮为绿色高亮态（填充五角星 + 「已精选」）。
 */
@Composable
internal fun ExpressionCurateToggle(
    curated: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val motionShort = MaiMotion.short
    val containerColor by animateColorAsState(
        targetValue =
            if (curated) {
                MaiColor.success.copy(alpha = 0.14f)
            } else {
                MaiColor.surfaceSunken.copy(alpha = 0.55f)
            },
        animationSpec = tween(durationMillis = motionShort),
        label = "curateToggleBg",
    )
    val borderColor by animateColorAsState(
        targetValue =
            if (curated) {
                MaiColor.success
            } else {
                MaiColor.border.copy(alpha = 0.85f)
            },
        animationSpec = tween(durationMillis = motionShort),
        label = "curateToggleBorder",
    )
    val starColor by animateColorAsState(
        targetValue =
            if (curated) {
                MaiColor.successText
            } else {
                MaiColor.contentSecondary.copy(alpha = 0.78f)
            },
        animationSpec = tween(durationMillis = motionShort),
        label = "curateToggleStar",
    )
    val labelText = if (curated) "已精选" else "精选"
    val stateText = if (curated) "已精选，点按取消精选" else "未精选，点按设为精选"

    val badgeShape = RoundedCornerShape(4.dp)

    Row(
        modifier =
            modifier
                .clip(badgeShape)
                .background(containerColor)
                .border(width = 1.dp, color = borderColor, shape = badgeShape)
                .clickable(
                    enabled = enabled,
                    role = Role.Checkbox,
                    onClickLabel = if (curated) "取消精选" else "设为精选",
                    onClick = onToggle,
                ).semantics { stateDescription = stateText }
                .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        StarGlyph(
            filled = curated,
            tint = if (enabled) starColor else MaiColor.contentSecondary.copy(alpha = 0.45f),
            modifier = Modifier.size(12.dp),
        )
        MaiText(
            text = labelText,
            role = MaiTextRole.Caption,
            tone =
                when {
                    !enabled -> MaiTextTone.Disabled
                    curated -> MaiTextTone.SuccessText
                    else -> MaiTextTone.Secondary
                },
            maxLines = 1,
        )
    }
}

/** 表达浏览列表与聚类详情页的卡片左侧状态色：仅多选选中与人工精选点亮。 */
@Composable
internal fun expressionBrowseAccentColor(
    selected: Boolean,
    isUserCurated: Boolean,
): Color =
    when {
        selected -> MaiColor.accent
        isUserCurated -> MaiColor.success
        else -> MaiColor.border
    }

/** 极坐标绘制的清晰五角星矢量图形，支持线框与填充两种形态。 */
@Composable
private fun StarGlyph(
    filled: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerRadius = (size.minDimension / 2f) - 0.8.dp.toPx()
        val innerRadius = outerRadius * 0.44f
        val path = Path()
        for (index in 0 until 10) {
            val angleRad = (-90.0 + index * 36.0) * PI / 180.0
            val radius = if (index % 2 == 0) outerRadius else innerRadius
            val x = cx + (radius * cos(angleRad)).toFloat()
            val y = cy + (radius * sin(angleRad)).toFloat()
            if (index == 0) {
                path.moveTo(x, y)
            } else {
                path.lineTo(x, y)
            }
        }
        path.close()
        if (filled) {
            drawPath(path = path, color = tint, style = Fill)
        } else {
            drawPath(
                path = path,
                color = tint,
                style =
                    Stroke(
                        width = 1.25.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
            )
        }
    }
}
