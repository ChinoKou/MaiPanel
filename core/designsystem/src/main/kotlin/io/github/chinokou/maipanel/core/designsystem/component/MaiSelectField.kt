package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.material.maiFieldOutline
import io.github.chinokou.maipanel.core.designsystem.material.maiFocusRing
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 下拉选择的一个选项。
 *
 * @param id 选项标识，回调返回它。
 * @param label 显示文字。
 * @param description 可选的说明。
 * @param enabled 是否可选。
 */
public data class MaiSelectOption(
    public val id: String,
    public val label: String,
    public val description: String? = null,
    public val enabled: Boolean = true,
)

/**
 * 下拉选择：只读的一行显示当前选项，展开后列出全部选项（docs/ARCHITECTURE.md §11.4 第 3 条）。
 *
 * 锚点是下沉屏幕材质的一行：左侧标签、中间当前值、右侧展开图标，视觉高度 46dp，外包最小触摸
 * 目标。展开状态只存在于组合中，滚出视口或禁用时重置；菜单宽度取锚点宽度，展开时不读取每帧的
 * 窗口位置。菜单项是 Material3 的 `DropdownMenuItem`，拿不到主题提供的触控反馈；千禧主题在菜单项
 * 上补绘方头焦点轮廓（docs/ARCHITECTURE.md §11.4 第 3 条）。
 *
 * @param options 可选项。
 * @param selectedId 当前选项标识；为空时不显示选中项。
 * @param onSelect 选择回调。
 * @param label 标签。
 * @param modifier 修饰符；应用于整体节点，调用方的标记、尺寸与权重修饰符都落在这里。
 * @param errorText 错误文字；非空时显示错误状态。
 * @param enabled 是否可用。
 * @param stateDescription 当前值的状态描述；非空时由读屏软件在控件上读出。
 */
@Composable
public fun MaiSelectField(
    options: List<MaiSelectOption>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    enabled: Boolean = true,
    stateDescription: String? = null,
) {
    val selectedLabel: String = options.firstOrNull { option -> option.id == selectedId }?.label.orEmpty()
    val description: String? = stateDescription
    val tokens = LocalMaiThemeTokens.current
    val borderWidth: Dp = tokens.depth.lineWidth
    // 展开菜单：原版沿用 Material 的浮层外观，千禧按 token 画一圈方角描边。
    val millennium: Boolean = tokens.texture != null
    var expanded: Boolean by remember { mutableStateOf(false) }
    var anchorWidthPx: Int by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val expandRotation: Float by
        animateFloatAsState(
            targetValue = if (expanded) 180f else 0f,
            animationSpec =
                tween(
                    durationMillis = MaiMotion.medium,
                    easing = MaiMotion.mediumEasing,
                ),
            label = "selectExpandRotation",
        )
    LaunchedEffect(enabled) {
        if (!enabled) {
            expanded = false
        }
    }
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {
                    if (description != null) {
                        this.stateDescription = description
                    }
                },
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            MaiSurface(
                kind = MaiSurfaceKind.Screen,
                shape = MaiShape.field,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .maiFieldOutline(if (errorText != null) MaiColor.danger else null)
                        .onSizeChanged { size -> anchorWidthPx = size.width }
                        .minimumInteractiveComponentSize()
                        .heightIn(min = MaiSize.touchTarget)
                        .clip(MaiShape.field)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = LocalIndication.current,
                            enabled = enabled,
                            role = Role.Button,
                        ) { expanded = !expanded }
                        .semantics {
                            if (expanded) {
                                collapse {
                                    expanded = false
                                    true
                                }
                            } else {
                                expand {
                                    expanded = true
                                    true
                                }
                            }
                        },
                contentPadding = PaddingValues(horizontal = MaiSpacing.card),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = MaiSize.control),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                ) {
                    MaiText(
                        text = label,
                        role = MaiTextRole.Caption,
                        tone = if (enabled) MaiTextTone.Secondary else MaiTextTone.Disabled,
                        modifier = Modifier.weight(1f),
                    )
                    MaiText(
                        text = selectedLabel,
                        role = MaiTextRole.Body,
                        tone = if (enabled) MaiTextTone.Content else MaiTextTone.Disabled,
                    )
                    MaiIcon(
                        ref = MaiIcons.Navigation.expand,
                        contentDescription = null,
                        modifier = Modifier.rotate(expandRotation),
                        tint = MaiColor.screenTextSecondary,
                    )
                }
            }
            DropdownMenu(
                expanded = expanded && enabled,
                onDismissRequest = { expanded = false },
                shape = MaiShape.field,
                containerColor = MaiColor.surface,
                border = if (millennium) BorderStroke(borderWidth, MaiColor.border) else null,
                modifier =
                    Modifier
                        .width(with(density) { anchorWidthPx.toDp() })
                        .testTag(MaiTestTags.SELECT_MENU),
            ) {
                options.forEach { option ->
                    MaiSelectOptionItem(
                        option = option,
                        onClick = {
                            expanded = false
                            onSelect(option.id)
                        },
                        modifier = Modifier.testTag(MaiTestTags.selectOption(option.id)),
                    )
                }
            }
        }
        if (errorText != null) {
            MaiText(
                text = errorText,
                role = MaiTextRole.Caption,
                tone = MaiTextTone.DangerText,
                modifier =
                    Modifier.padding(start = MaiSpacing.card, top = MaiSpacing.inline / 2).semantics {
                        liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite
                    },
            )
        }
    }
}

/**
 * 下拉菜单的一个选项行（docs/ARCHITECTURE.md §11.4 第 3 条）。
 *
 * 菜单项是 Material3 的 `DropdownMenuItem`，拿不到主题提供的触控反馈；千禧主题在行上补绘方头焦点
 * 轮廓，原版沿用菜单项自己的涟漪。
 *
 * @param option 选项。
 * @param onClick 选择回调。
 * @param modifier 修饰符。
 */
@Composable
internal fun MaiSelectOptionItem(
    option: MaiSelectOption,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRing: Modifier =
        if (LocalMaiThemeTokens.current.feedback.rippleEnabled) {
            Modifier
        } else {
            Modifier.maiFocusRing()
        }
    DropdownMenuItem(
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
                MaiText(text = option.label, role = MaiTextRole.Body)
                option.description?.let { optionDescription ->
                    MaiText(
                        text = optionDescription,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
            }
        },
        onClick = onClick,
        enabled = option.enabled,
        modifier = modifier.then(focusRing),
    )
}

@MaiPreviews
@Composable
private fun MaiSelectFieldPreview() {
    val options: List<MaiSelectOption> =
        remember {
            listOf(
                MaiSelectOption(id = "openai", label = "OpenAI", description = "兼容 OpenAI 接口"),
                MaiSelectOption(id = "gemini", label = "Gemini", description = "Google Gemini 接口"),
                MaiSelectOption(id = "custom", label = "自定义", enabled = false),
            )
        }
    MaiPreviewSurface {
        Column(
            modifier = Modifier.padding(MaiSpacing.page),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            MaiSelectField(
                options = options,
                selectedId = "openai",
                onSelect = {},
                label = "客户端类型",
            )
            MaiSelectField(
                options = options,
                selectedId = "gemini",
                onSelect = {},
                label = "接口协议",
                errorText = "该选项不可用于当前提供商",
            )
            MaiSelectField(
                options = options,
                selectedId = null,
                onSelect = {},
                label = "未选择",
                enabled = false,
            )
            Spacer(modifier = Modifier.width(MaiSpacing.inline))
        }
    }
}
