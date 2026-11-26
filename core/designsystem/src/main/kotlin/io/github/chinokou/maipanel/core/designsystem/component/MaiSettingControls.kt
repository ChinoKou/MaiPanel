package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceStyled
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 分段切换栏条目定义。
 *
 * @param id 选项标识。
 * @param label 短标签文字。
 * @param icon 可选前置图标。
 * @param status 可选右侧小圆点状态。
 */
public data class MaiSegmentedOption(
    public val id: String,
    public val label: String,
    public val icon: MaiIconRef? = null,
    public val status: MaiStatus? = null,
)

/**
 * 拟物分段切换条：采用与模型管理分页切换条一致的外观，下沉屏幕底座配合高亮选中滑块。
 *
 * 适合 2 至 4 个互斥状态短选择（如外观明暗模式、存储范围切换、卡片内视图切换）。
 *
 * @param compact 为 true 时使用更紧凑的高度与内边距，适合嵌套在卡片正文顶部切换图表或视图。
 */
@Composable
public fun MaiSegmentedBar(
    options: List<MaiSegmentedOption>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val tokens = LocalMaiThemeTokens.current
    val hasTexture: Boolean = tokens.texture != null
    val minTabHeight: Dp = if (compact) 34.dp else MaiSize.touchTarget
    val innerPadding: PaddingValues =
        if (hasTexture) {
            PaddingValues(if (compact) 2.dp else 3.dp)
        } else if (compact) {
            PaddingValues(3.dp)
        } else {
            PaddingValues(MaiSpacing.inline / 2)
        }
    val screenPaddingOverride: PaddingValues =
        resolveSegmentedScreenPadding(
            hasTexture = hasTexture,
            lineWidth = tokens.depth.lineWidth,
        )
    MaiSurfaceStyled(
        kind = MaiSurfaceKind.Screen,
        shape = MaiShape.field,
        modifier = modifier.fillMaxWidth(),
        contentPadding = innerPadding,
        interactive = false,
        contentAlignment = Alignment.Center,
        screenContentPaddingOverride = screenPaddingOverride,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else MaiSpacing.inline / 2),
        ) {
            options.forEach { option ->
                val selected: Boolean = option.id == selectedId
                val bgColor: Color by animateColorAsState(
                    targetValue = if (selected) MaiColor.accent else Color.Transparent,
                    animationSpec = tween(durationMillis = MaiMotion.short),
                    label = "maiSegmentedBg",
                )
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .heightIn(min = minTabHeight)
                            .clip(MaiShape.field)
                            .background(bgColor)
                            .selectable(
                                selected = selected,
                                enabled = enabled,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = LocalIndication.current,
                                role = Role.Tab,
                                onClick = { onSelect(option.id) },
                            ).padding(horizontal = MaiSpacing.inline),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                    ) {
                        if (option.icon != null) {
                            MaiIcon(
                                ref = option.icon,
                                contentDescription = null,
                                tint =
                                    when {
                                        !enabled -> MaiColor.contentDisabled
                                        selected -> MaiColor.onAccent
                                        else -> MaiColor.contentSecondary
                                    },
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        MaiText(
                            text = option.label,
                            role = MaiTextRole.Label,
                            tone =
                                when {
                                    !enabled -> MaiTextTone.Disabled
                                    selected -> MaiTextTone.OnAccent
                                    else -> MaiTextTone.Content
                                },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (option.status != null) {
                            MaiStatusDot(status = option.status)
                        }
                    }
                }
            }
        }
    }
}

/**
 * 分段切换条的下沉屏幕内边距补偿。
 *
 * 带纹理主题的下沉屏幕在底边与右边额外绘制一条 `lineWidth` 宽的内斜面亮边，顶部与左侧仅绘制外沿结构线；
 * 在右、底两侧补齐 `lineWidth` 后，滑块距可见内槽上下左右四边完全等距。
 */
internal fun resolveSegmentedScreenPadding(
    hasTexture: Boolean,
    lineWidth: Dp,
): PaddingValues =
    if (hasTexture) {
        PaddingValues(
            start = 0.dp,
            top = 0.dp,
            end = lineWidth,
            bottom = lineWidth,
        )
    } else {
        PaddingValues(0.dp)
    }

/**
 * 卡片式布尔开关设置行：支持下沉边框盒或嵌入分组卡片内部使用，完整保留 `Role.Switch` 语义与长按说明。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
public fun MaiSettingSwitch(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    infoDetails: List<String> = emptyList(),
    enabled: Boolean = true,
    contained: Boolean = true,
    maxSubtitleLines: Int = 2,
    stateDescription: String? = null,
    containerModifier: Modifier? = null,
    leading: (@Composable () -> Unit)? = null,
    stateKey: String = title,
) {
    val validInfoDetails: List<String> = infoDetails.filter { line -> line.isNotBlank() }
    var infoDialogOpen: Boolean by remember(stateKey) { mutableStateOf(false) }
    val stateText: String =
        stateDescription
            ?: stringResource(if (checked) R.string.mai_switch_on else R.string.mai_switch_off)
    val lineWidth: Dp = LocalMaiThemeTokens.current.depth.lineWidth

    val resolvedContainerModifier: Modifier =
        when {
            containerModifier != null -> {
                containerModifier
            }

            contained -> {
                Modifier
                    .border(
                        width = lineWidth,
                        color = MaiColor.border.copy(alpha = 0.28f),
                        shape = MaiShape.field,
                    ).background(
                        color = MaiColor.surfaceSunken.copy(alpha = 0.38f),
                        shape = MaiShape.field,
                    )
            }

            else -> {
                Modifier
            }
        }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(MaiShape.field)
                .then(resolvedContainerModifier)
                .combinedClickable(
                    enabled = enabled,
                    role = Role.Switch,
                    onClick = { onCheckedChange(!checked) },
                    onLongClick =
                        if (validInfoDetails.isNotEmpty()) {
                            { infoDialogOpen = true }
                        } else {
                            null
                        },
                ).semantics(mergeDescendants = true) {
                    toggleableState = ToggleableState(checked)
                    this.stateDescription = stateText
                }.padding(horizontal = MaiSpacing.field, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        if (leading != null) {
            leading()
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            MaiText(
                text = title,
                role = MaiTextRole.Body,
                tone = if (enabled) MaiTextTone.Content else MaiTextTone.Disabled,
            )
            subtitle?.takeIf { text -> text.isNotBlank() }?.let { desc ->
                MaiText(
                    text = desc,
                    role = MaiTextRole.Caption,
                    tone = if (enabled) MaiTextTone.Secondary else MaiTextTone.Disabled,
                    maxLines = maxSubtitleLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        MaiSwitchControl(
            checked = checked,
            enabled = enabled,
        )
    }

    if (infoDialogOpen && validInfoDetails.isNotEmpty()) {
        MaiInfoDialog(
            title = title,
            details = validInfoDetails,
            onDismiss = { infoDialogOpen = false },
        )
    }
}

/**
 * 规整的属性键值对信息行：用于元数据字典、版本声明与统计参数展示。
 */
@Composable
public fun MaiKeyValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    monospaceValue: Boolean = false,
    valueTone: MaiTextTone = MaiTextTone.Content,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MaiText(
            text = label,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
            modifier = Modifier.weight(0.42f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        MaiText(
            text = value,
            role = if (monospaceValue) MaiTextRole.Code else MaiTextRole.Body,
            tone = valueTone,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.58f),
        )
    }
}
