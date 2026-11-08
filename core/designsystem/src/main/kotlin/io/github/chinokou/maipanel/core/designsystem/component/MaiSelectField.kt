package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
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
 * 目标。展开状态只存在于组合中，滚出视口或禁用时重置；菜单宽度取锚点宽度，从锚点上沿向下展开，
 * 下方空间不足时改到上方展开，超出窗口时在菜单内部滚动。菜单项是 Material3 的 `DropdownMenuItem`，
 * 拿不到主题提供的触控反馈；千禧主题在菜单项上补绘方头焦点轮廓（docs/ARCHITECTURE.md §11.4 第 3 条）。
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
    var expanded: Boolean by remember { mutableStateOf(false) }
    var anchorWidthPx: Int by remember { mutableIntStateOf(0) }
    var anchorHeightPx: Int by remember { mutableIntStateOf(0) }
    var anchorBottomPx: Int by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val screenHeightPx: Float =
        with(density) {
            LocalConfiguration.current.screenHeightDp.dp
                .toPx()
        }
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
                        .onSizeChanged { size ->
                            anchorWidthPx = size.width
                            anchorHeightPx = size.height
                        }.onGloballyPositioned { coordinates ->
                            anchorBottomPx = (coordinates.positionInWindow().y + coordinates.size.height).toInt()
                        }.minimumInteractiveComponentSize()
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
            MaiSelectMenu(
                expanded = expanded && enabled,
                width = with(density) { anchorWidthPx.toDp() },
                maxHeight =
                    with(density) {
                        val spaceAbovePx: Float = (anchorBottomPx - anchorHeightPx).toFloat()
                        val spaceBelowPx: Float = screenHeightPx - anchorBottomPx
                        (maxOf(spaceAbovePx, spaceBelowPx) - MenuScreenMargin.toPx() * 2)
                            .coerceIn(MenuMinHeight.toPx(), MenuMaxHeight.toPx())
                            .toDp()
                    },
                onDismiss = { expanded = false },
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
 * 下拉菜单的浮层（docs/ARCHITECTURE.md §11.4 第 3 条）。
 *
 * 菜单默认从锚点上沿向下展开：缩放的原点在左上角，收起时缩回左上角，不做整块居中放大。下方空间不足时
 * 改为在锚点上方展开，并由位置计算把菜单限制在窗口内；菜单宽度取锚点宽度，高度取上下空间中较大的一侧，
 * 超出时在菜单内部滚动。空白处点击与返回键关闭。
 *
 * @param expanded 是否展开。
 * @param width 菜单宽度。
 * @param maxHeight 菜单的最大高度。
 * @param onDismiss 关闭回调。
 * @param content 菜单内容。
 */
@Composable
private fun MaiSelectMenu(
    expanded: Boolean,
    width: Dp,
    maxHeight: Dp,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val transition: MutableTransitionState<Boolean> = remember { MutableTransitionState(false) }
    transition.targetState = expanded
    if (transition.currentState || transition.targetState) {
        val motionMillis: Int = MaiMotion.medium
        val motionEasing: Easing = MaiMotion.mediumEasing
        val marginPx: Int = with(LocalDensity.current) { MenuScreenMargin.roundToPx() }
        val positionProvider: PopupPositionProvider = remember(marginPx) { MaiSelectMenuPositionProvider(marginPx) }
        Popup(
            popupPositionProvider = positionProvider,
            onDismissRequest = onDismiss,
            properties = PopupProperties(focusable = true),
        ) {
            AnimatedVisibility(
                visibleState = transition,
                enter =
                    fadeIn(animationSpec = tween(durationMillis = motionMillis, easing = motionEasing)) +
                        scaleIn(
                            initialScale = MENU_START_SCALE,
                            transformOrigin = MenuTransformOrigin,
                            animationSpec = tween(durationMillis = motionMillis, easing = motionEasing),
                        ),
                exit =
                    fadeOut(animationSpec = tween(durationMillis = motionMillis, easing = motionEasing)) +
                        scaleOut(
                            targetScale = MENU_START_SCALE,
                            transformOrigin = MenuTransformOrigin,
                            animationSpec = tween(durationMillis = motionMillis, easing = motionEasing),
                        ),
            ) {
                MaiSurface(
                    kind = MaiSurfaceKind.Panel,
                    shape = MaiShape.field,
                    modifier =
                        Modifier
                            .width(width)
                            .testTag(MaiTestTags.SELECT_MENU),
                ) {
                    Column(
                        modifier =
                            Modifier
                                .heightIn(max = maxHeight)
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = MaiSpacing.inline),
                        content = content,
                    )
                }
            }
        }
    }
}

/** 菜单展开与收起的起始缩放。 */
private const val MENU_START_SCALE: Float = 0.92f

/** 菜单缩放的原点：锚点左上角。 */
private val MenuTransformOrigin: TransformOrigin = TransformOrigin(pivotFractionX = 0f, pivotFractionY = 0f)

/** 菜单与屏幕底边的留白。 */
private val MenuScreenMargin: Dp = 8.dp

/** 菜单的最大高度。 */
private val MenuMaxHeight: Dp = 360.dp

/** 菜单的最小高度。 */
private val MenuMinHeight: Dp = 160.dp

/**
 * 下拉菜单的位置计算（docs/ARCHITECTURE.md §11.4 第 3 条）。
 *
 * 优先在锚点下方展开；下方放不下且上方空间更大时改到上方展开。纵向位置最终限制在窗口内，避免窗口把
 * 菜单顶回锚点位置、遮住字段本身。
 *
 * @param marginPx 与窗口边缘、锚点之间的留白，单位像素。
 */
internal class MaiSelectMenuPositionProvider(
    private val marginPx: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val spaceBelow: Int = windowSize.height - anchorBounds.bottom
        val spaceAbove: Int = anchorBounds.top
        val placeBelow: Boolean = spaceBelow >= popupContentSize.height + marginPx || spaceBelow >= spaceAbove
        val desiredY: Int =
            if (placeBelow) {
                anchorBounds.bottom + marginPx
            } else {
                anchorBounds.top - popupContentSize.height - marginPx
            }
        val maxY: Int = (windowSize.height - popupContentSize.height - marginPx).coerceAtLeast(marginPx)
        return IntOffset(anchorBounds.left, desiredY.coerceIn(marginPx, maxY))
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
