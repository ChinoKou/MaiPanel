package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography
import kotlin.math.roundToInt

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
 * 分段切换条：采用「凹槽滑轨 + 连续滑动键帽」造型，与下沉网格显示屏清晰区分。
 *
 * 千禧主题下呈现暖色内凹轨道与带高光和底边厚度的滑动键帽；原版主题下呈现柔和槽底与圆角滑块。
 * 适合 2 至 4 个互斥页面或视图切换，相邻未选中槽位之间绘制淡刻度分隔线并在滑块靠近时自动隐去。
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
    if (options.isEmpty()) return

    val tokens = LocalMaiThemeTokens.current
    val hasTexture: Boolean = tokens.texture != null
    val selectedIndex: Int = resolveSegmentedSelectedIndex(options = options, selectedId = selectedId)
    val trackPadding: Dp = if (compact) 3.dp else 4.dp
    val thumbHeight: Dp = if (compact) 30.dp else 36.dp
    val trackHeight: Dp = thumbHeight + trackPadding * 2
    val dividerHeight: Dp = if (compact) 12.dp else 14.dp
    val thumbBottomDepth: Dp = if (hasTexture) 2.dp else 0.dp

    val trackBgColor: Color =
        if (hasTexture) {
            lerp(tokens.color.surface, tokens.color.background, 0.72f)
        } else {
            tokens.color.surfaceSunken
        }
    val trackBorderColor: Color =
        if (hasTexture) {
            tokens.color.border.copy(alpha = 0.58f)
        } else {
            tokens.color.border.copy(alpha = 0.22f)
        }
    val bevelDarkColor: Color = tokens.color.bevelDark.copy(alpha = 0.42f)
    val bevelBrightColor: Color = tokens.color.bevelBright.copy(alpha = 0.58f)
    val dividerColor: Color = tokens.color.border.copy(alpha = 0.22f)

    val thumbFillColor: Color =
        if (enabled) tokens.color.accent else tokens.color.accent.copy(alpha = 0.45f)
    val thumbTopHighlight: Color = lerp(thumbFillColor, Color.White, if (hasTexture) 0.14f else 0.04f)
    val thumbSideColor: Color =
        if (enabled) tokens.color.accentSide else tokens.color.accentSide.copy(alpha = 0.45f)
    val thumbBorderColor: Color =
        if (hasTexture) {
            tokens.color.border.copy(alpha = if (enabled) 0.85f else 0.38f)
        } else {
            Color.Transparent
        }

    val baseLabelStyle =
        MaiTypography.label.copy(
            lineHeightStyle =
                LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.None,
                ),
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(MaiShape.field)
                .background(trackBgColor)
                .drawWithContent {
                    drawContent()
                    val strokePx = 1.dp.toPx()
                    if (hasTexture) {
                        // 内凹槽顶边与左侧微阴影，底边与右侧微亮边
                        drawRect(
                            color = bevelDarkColor,
                            topLeft = Offset(strokePx, strokePx),
                            size = Size(size.width - strokePx * 2f, strokePx),
                        )
                        drawRect(
                            color = bevelDarkColor,
                            topLeft = Offset(strokePx, strokePx),
                            size = Size(strokePx, size.height - strokePx * 2f),
                        )
                        drawRect(
                            color = bevelBrightColor,
                            topLeft = Offset(strokePx, size.height - strokePx * 2f),
                            size = Size(size.width - strokePx * 2f, strokePx),
                        )
                        drawRect(
                            color = bevelBrightColor,
                            topLeft = Offset(size.width - strokePx * 2f, strokePx),
                            size = Size(strokePx, size.height - strokePx * 2f),
                        )
                    }
                }.border(
                    width = 1.dp,
                    color = trackBorderColor,
                    shape = MaiShape.field,
                ).padding(trackPadding),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val slotCount: Int = options.size
            val slotWidth: Dp = maxWidth / slotCount

            // 1. 相邻未选中项之间的淡刻度分隔线
            for (dividerIdx in 0 until (slotCount - 1)) {
                val visible = resolveSegmentedDividerVisible(dividerIndex = dividerIdx, selectedIndex = selectedIndex)
                val dividerAlpha by animateFloatAsState(
                    targetValue = if (visible) 1f else 0f,
                    animationSpec =
                        tween(
                            durationMillis = tokens.motion.shortMillis,
                            easing = tokens.motion.shortEasing,
                        ),
                    label = "maiSegmentedDividerAlpha",
                )
                if (dividerAlpha > 0.01f) {
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.CenterStart)
                                .offset {
                                    IntOffset(
                                        x = ((slotWidth * (dividerIdx + 1)).toPx() - 0.5.dp.toPx()).roundToInt(),
                                        y = 0,
                                    )
                                }.width(1.dp)
                                .height(dividerHeight)
                                .background(dividerColor.copy(alpha = dividerColor.alpha * dividerAlpha)),
                    )
                }
            }

            // 2. 连续平滑滑动的实体键帽滑块
            if (selectedIndex >= 0) {
                val thumbOffsetX by animateDpAsState(
                    targetValue = slotWidth * selectedIndex,
                    animationSpec =
                        tween(
                            durationMillis = tokens.motion.mediumMillis,
                            easing = tokens.motion.mediumEasing,
                        ),
                    label = "maiSegmentedThumbOffset",
                )
                Box(
                    modifier =
                        Modifier
                            .offset { IntOffset(x = thumbOffsetX.toPx().roundToInt(), y = 0) }
                            .width(slotWidth)
                            .fillMaxHeight()
                            .clip(MaiShape.field)
                            .background(
                                brush = Brush.verticalGradient(colors = listOf(thumbTopHighlight, thumbFillColor)),
                                shape = MaiShape.field,
                            ).drawWithContent {
                                drawContent()
                                if (hasTexture) {
                                    val sidePx = thumbBottomDepth.toPx()
                                    val linePx = 1.dp.toPx()
                                    // 顶边柔和高光
                                    drawRect(
                                        color = Color.White.copy(alpha = 0.34f),
                                        topLeft = Offset(linePx, linePx),
                                        size = Size(size.width - linePx * 2f, linePx),
                                    )
                                    // 底边物理键帽侧壁厚度
                                    drawRect(
                                        color = thumbSideColor,
                                        topLeft = Offset(0f, size.height - sidePx),
                                        size = Size(size.width, sidePx),
                                    )
                                }
                            }.then(
                                if (thumbBorderColor.alpha > 0f) {
                                    Modifier.border(
                                        width = 1.dp,
                                        color = thumbBorderColor,
                                        shape = MaiShape.field,
                                    )
                                } else {
                                    Modifier
                                },
                            ),
                )
            }

            // 3. 槽位交互与居中文字图标层
            Row(modifier = Modifier.fillMaxSize()) {
                options.forEach { option ->
                    val selected: Boolean = option.id == selectedId
                    val contentColor: Color by animateColorAsState(
                        targetValue =
                            when {
                                !enabled -> tokens.color.contentDisabled
                                selected -> tokens.color.onAccent
                                else -> tokens.color.contentSecondary
                            },
                        animationSpec =
                            tween(
                                durationMillis = tokens.motion.shortMillis,
                                easing = tokens.motion.shortEasing,
                            ),
                        label = "maiSegmentedContentColor",
                    )
                    val opticalBottomPadding: Dp = if (selected && hasTexture) thumbBottomDepth else 0.dp
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(MaiShape.field)
                                .selectable(
                                    selected = selected,
                                    enabled = enabled,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = LocalIndication.current,
                                    role = Role.Tab,
                                    onClick = { onSelect(option.id) },
                                ).padding(
                                    start = MaiSpacing.inline,
                                    end = MaiSpacing.inline,
                                    bottom = opticalBottomPadding,
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            if (option.icon != null) {
                                MaiIcon(
                                    ref = option.icon,
                                    contentDescription = null,
                                    tint = contentColor,
                                    modifier = Modifier.size(if (compact) 14.dp else 15.dp),
                                )
                            }
                            Text(
                                text = option.label,
                                style =
                                    baseLabelStyle.copy(
                                        color = contentColor,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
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
}

/** 解析分段切换条当前选中的槽位索引；未匹配或空列表时返回 -1。 */
internal fun resolveSegmentedSelectedIndex(
    options: List<MaiSegmentedOption>,
    selectedId: String?,
): Int {
    if (selectedId == null || options.isEmpty()) return -1
    return options.indexOfFirst { option -> option.id == selectedId }
}

/** 判定槽位 `dividerIndex` 与 `dividerIndex + 1` 之间的刻度分隔线是否可见（任一侧选中时隐藏）。 */
internal fun resolveSegmentedDividerVisible(
    dividerIndex: Int,
    selectedIndex: Int,
): Boolean = selectedIndex != dividerIndex && selectedIndex != dividerIndex + 1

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
            modifier = Modifier.weight(0.36f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        MaiText(
            text = value,
            role = if (monospaceValue) MaiTextRole.Code else MaiTextRole.Body,
            tone = valueTone,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.64f),
        )
    }
}
