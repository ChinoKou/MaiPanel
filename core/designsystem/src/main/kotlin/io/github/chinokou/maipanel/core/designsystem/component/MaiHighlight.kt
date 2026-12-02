package io.github.chinokou.maipanel.core.designsystem.component

import android.graphics.Matrix
import android.graphics.Shader
import android.graphics.SweepGradient
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.mascot.rememberReduceMotionEnabled
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 卡片或内嵌子卡片的状态高亮类型。
 *
 * 用于连通性测试、草稿改动与诊断执行等操作反馈，通过边缘描边、淡色染色与呼吸脉冲传达当前阶段。
 */
public enum class MaiHighlightState {
    /** 无额外高亮。 */
    None,

    /** 正在测试或执行，呈现信息色呼吸脉冲。 */
    Running,

    /** 存在未保存修改，呈现警告色呼吸脉冲。 */
    Modified,

    /** 测试通过或执行成功，呈现绿色静态描边与浅色染色。 */
    Success,

    /** 测试失败或发生错误，呈现红色静态描边与浅色染色。 */
    Error,
}

/**
 * 由 [MaiHighlightState] 解析得到的边框颜色、线宽与浅底染色。
 *
 * @param borderColor 边框颜色；为空时表示不绘制高亮边框。
 * @param borderWidth 边框线宽。
 * @param tintColor 背景叠加浅色染色。
 */
public data class MaiHighlightStyle(
    public val borderColor: Color?,
    public val borderWidth: Dp,
    public val tintColor: Color,
)

/**
 * 连续呼吸脉冲透明度；[active] 为 false 或系统开启减少动画时返回 `1f` 且不启动动画。
 */
@Composable
public fun rememberMaiPulseAlpha(active: Boolean): Float {
    val reduceMotion: Boolean = rememberReduceMotionEnabled()
    if (!active || reduceMotion) {
        return 1f
    }
    val transition = rememberInfiniteTransition(label = "maiHighlightPulse")
    val alpha: Float by
        transition.animateFloat(
            initialValue = PULSE_MIN_ALPHA,
            targetValue = PULSE_MAX_ALPHA,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis = PULSE_DURATION_MS, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
            label = "maiHighlightPulseAlpha",
        )
    return alpha
}

/**
 * 根据 [highlight] 计算实时边缘高亮样式；[MaiHighlightState.Running] 与 [MaiHighlightState.Modified]
 * 会自动附带呼吸脉冲动效。
 */
@Composable
public fun rememberMaiHighlightStyle(highlight: MaiHighlightState): MaiHighlightStyle {
    val pulsing: Boolean =
        highlight == MaiHighlightState.Running || highlight == MaiHighlightState.Modified
    val pulseAlpha: Float = rememberMaiPulseAlpha(active = pulsing)
    return when (highlight) {
        MaiHighlightState.Running -> {
            MaiHighlightStyle(
                borderColor = MaiColor.info.copy(alpha = pulseAlpha),
                borderWidth = HIGHLIGHT_BORDER_WIDTH,
                tintColor = MaiColor.info.copy(alpha = ANIMATED_TINT_ALPHA * pulseAlpha),
            )
        }

        MaiHighlightState.Modified -> {
            MaiHighlightStyle(
                borderColor = MaiColor.warning.copy(alpha = pulseAlpha),
                borderWidth = HIGHLIGHT_BORDER_WIDTH,
                tintColor = MaiColor.warning.copy(alpha = ANIMATED_TINT_ALPHA * pulseAlpha),
            )
        }

        MaiHighlightState.Success -> {
            MaiHighlightStyle(
                borderColor = MaiColor.success.copy(alpha = STATIC_BORDER_ALPHA),
                borderWidth = STATIC_BORDER_WIDTH,
                tintColor = MaiColor.success.copy(alpha = STATIC_TINT_ALPHA),
            )
        }

        MaiHighlightState.Error -> {
            MaiHighlightStyle(
                borderColor = MaiColor.danger.copy(alpha = STATIC_BORDER_ALPHA),
                borderWidth = STATIC_BORDER_WIDTH,
                tintColor = MaiColor.danger.copy(alpha = STATIC_TINT_ALPHA),
            )
        }

        MaiHighlightState.None -> {
            MaiHighlightStyle(
                borderColor = null,
                borderWidth = 0.dp,
                tintColor = Color.Transparent,
            )
        }
    }
}

/**
 * 为外层面板卡片应用边缘高亮描边；[highlight] 为 [MaiHighlightState.None] 时不附加边框。
 */
@Composable
public fun Modifier.maiHighlightBorder(
    highlight: MaiHighlightState,
    shape: Shape = MaiShape.card,
): Modifier {
    val style: MaiHighlightStyle = rememberMaiHighlightStyle(highlight)
    val borderColor: Color = style.borderColor ?: return this
    return this.border(width = style.borderWidth, color = borderColor, shape = shape)
}

/**
 * 为卡片外轮廓绘制不改变布局尺寸的环绕扫光边框；用于实例登录连接与远程隧道握手过程。
 *
 * 系统开启减少动画时自动切换为柔和静态描边，避免持续运动刺激。
 */
@Composable
public fun Modifier.maiOrbitHighlightBorder(
    active: Boolean,
    shape: Shape = MaiShape.card,
    accentColor: Color = MaiColor.accent,
    strokeWidth: Dp = ORBIT_BORDER_WIDTH,
): Modifier {
    if (!active) {
        return this
    }
    val reduceMotion: Boolean = rememberReduceMotionEnabled()
    if (reduceMotion) {
        return this.border(
            width = strokeWidth,
            color = accentColor.copy(alpha = STATIC_BORDER_ALPHA),
            shape = shape,
        )
    }
    val transition = rememberInfiniteTransition(label = "maiOrbitHighlight")
    val sweepAngle: Float by
        transition.animateFloat(
            initialValue = 0f,
            targetValue = FULL_TURN_DEGREES,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis = ORBIT_DURATION_MS, easing = LinearEasing),
                ),
            label = "maiOrbitHighlightAngle",
        )
    val baseTrackColor: Color = accentColor.copy(alpha = ORBIT_BASE_TRACK_ALPHA)
    val glowPrimaryArgb: Int = accentColor.toArgb()
    val glowTrailArgb: Int = MaiColor.info.copy(alpha = ORBIT_TRAIL_ALPHA).toArgb()
    val transparentArgb: Int = Color.Transparent.toArgb()
    return this.drawWithContent {
        drawContent()
        val strokePx: Float = strokeWidth.toPx()
        val outline: Outline = shape.createOutline(size, layoutDirection, this)
        drawOutline(
            outline = outline,
            color = baseTrackColor,
            style = Stroke(width = strokePx),
        )
        val cx: Float = size.width * 0.5f
        val cy: Float = size.height * 0.5f
        val sweepBrush =
            object : ShaderBrush() {
                override fun createShader(size: Size): Shader =
                    SweepGradient(
                        cx,
                        cy,
                        intArrayOf(
                            transparentArgb,
                            transparentArgb,
                            glowTrailArgb,
                            glowPrimaryArgb,
                            transparentArgb,
                        ),
                        floatArrayOf(0.00f, 0.58f, 0.78f, 0.93f, 1.00f),
                    ).apply {
                        val matrix = Matrix()
                        matrix.setRotate(sweepAngle, cx, cy)
                        setLocalMatrix(matrix)
                    }
            }
        drawOutline(
            outline = outline,
            brush = sweepBrush,
            style = Stroke(width = strokePx * ORBIT_GLOW_WIDTH_FACTOR, cap = StrokeCap.Round),
        )
    }
}

/**
 * 卡片内部使用的下沉子卡片容器，支持连接测试、诊断结果与草稿改动的状态边缘反馈。
 *
 * @param highlight 状态高亮类型。
 * @param modifier 修饰符。
 * @param surfaceColor 基础背景色，默认使用下沉面板底色。
 * @param contentPadding 内容内边距。
 * @param content 子卡片内容。
 */
@Composable
public fun MaiRecessedCard(
    modifier: Modifier = Modifier,
    highlight: MaiHighlightState = MaiHighlightState.None,
    surfaceColor: Color = MaiColor.surfaceSunken,
    contentPadding: PaddingValues = PaddingValues(horizontal = MaiSpacing.listItem, vertical = MaiSpacing.inline),
    content: @Composable ColumnScope.() -> Unit,
) {
    val style: MaiHighlightStyle = rememberMaiHighlightStyle(highlight)
    val borderColor: Color = style.borderColor ?: MaiColor.border.copy(alpha = DEFAULT_SUBCARD_BORDER_ALPHA)
    val borderWidth: Dp = if (style.borderColor != null) style.borderWidth else DEFAULT_SUBCARD_BORDER_WIDTH

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(MaiShape.field)
                .background(surfaceColor)
                .background(style.tintColor)
                .border(width = borderWidth, color = borderColor, shape = MaiShape.field)
                .padding(contentPadding),
        content = content,
    )
}

/**
 * 紧贴卡片标题栏或条目右侧的紧凑操作键帽。
 *
 * 具备明确轮廓与按压态；[loading] 为 true 时在按钮内部平滑切换为持续旋转的加载图标，
 * 也可经 [highlight] 呈现成功或错误边缘着色。传入 [label] 时自动扩展为带短文字标签的紧凑胶囊按钮。
 *
 * @param icon 默认图标。
 * @param contentDescription 无障碍动作描述。
 * @param onClick 点击回调。
 * @param modifier 修饰符。
 * @param enabled 是否可点击。
 * @param loading 是否正在执行中。
 * @param tint 图标与文字着色。
 * @param highlight 可选边缘与底色状态高亮。
 * @param label 可选紧凑短文字标签；为空时渲染为纯图标按钮。
 */
@Composable
public fun MaiCompactActionButton(
    icon: MaiIconRef,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    tint: Color = MaiColor.contentSecondary,
    highlight: MaiHighlightState = MaiHighlightState.None,
    label: String? = null,
) {
    val interactive: Boolean = enabled && !loading
    val alphaFactor: Float = if (interactive || loading) 1f else COMPACT_ACTION_DISABLED_FACTOR
    val resolvedHighlight: MaiHighlightState =
        if (loading) MaiHighlightState.Running else highlight
    val style: MaiHighlightStyle = rememberMaiHighlightStyle(resolvedHighlight)
    val borderColor: Color =
        style.borderColor ?: MaiColor.border.copy(alpha = COMPACT_ACTION_BORDER_ALPHA * alphaFactor)
    val borderWidth: Dp =
        if (style.borderColor != null) STATIC_BORDER_WIDTH else COMPACT_ACTION_BORDER_WIDTH
    val motionShort: Int = MaiMotion.short
    val sizeModifier: Modifier =
        if (label.isNullOrBlank()) {
            Modifier.size(COMPACT_ACTION_SIZE)
        } else {
            Modifier.heightIn(min = COMPACT_ACTION_SIZE)
        }
    val contentPaddingModifier: Modifier =
        if (label.isNullOrBlank()) {
            Modifier
        } else {
            Modifier.padding(horizontal = COMPACT_LABELED_HORIZONTAL_PADDING, vertical = COMPACT_LABELED_VERTICAL_PADDING)
        }

    val resolvedContentColor: Color = resolveReadableForegroundTint(tint)
    val baseFillColor: Color = MaiColor.keycap.copy(alpha = if (interactive || loading) 1f else COMPACT_ACTION_DISABLED_FACTOR)

    Box(
        modifier =
            modifier
                .then(sizeModifier)
                .semantics { this.contentDescription = contentDescription }
                .clip(MaiShape.field)
                .background(baseFillColor)
                .background(style.tintColor)
                .border(width = borderWidth, color = borderColor, shape = MaiShape.field)
                .clickable(
                    enabled = interactive,
                    role = Role.Button,
                    onClick = onClick,
                ).then(contentPaddingModifier),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(COMPACT_LABELED_ICON_SPACING),
        ) {
            AnimatedContent(
                targetState = loading to icon,
                transitionSpec = {
                    (fadeIn(tween(durationMillis = motionShort)) + scaleIn(tween(durationMillis = motionShort), initialScale = 0.8f))
                        .togetherWith(
                            fadeOut(tween(durationMillis = motionShort)) +
                                scaleOut(tween(durationMillis = motionShort), targetScale = 0.8f),
                        )
                },
                label = "maiCompactActionIcon",
            ) { (isLoading, currentIcon) ->
                if (isLoading) {
                    val spinTransition = rememberInfiniteTransition(label = "maiCompactActionSpin")
                    val spinDegrees: Float by
                        spinTransition.animateFloat(
                            initialValue = 0f,
                            targetValue = FULL_TURN_DEGREES,
                            animationSpec =
                                infiniteRepeatable(
                                    animation = tween(durationMillis = SPIN_DURATION_MS, easing = LinearEasing),
                                ),
                            label = "maiCompactActionSpinDegrees",
                        )
                    MaiIcon(
                        ref = MaiIcons.Status.loading,
                        contentDescription = null,
                        tint = MaiColor.infoText,
                        modifier =
                            Modifier
                                .size(COMPACT_ICON_SIZE)
                                .graphicsLayer { rotationZ = spinDegrees },
                    )
                } else {
                    MaiIcon(
                        ref = currentIcon,
                        contentDescription = null,
                        tint = if (enabled) resolvedContentColor else MaiColor.contentDisabled,
                        modifier = Modifier.size(COMPACT_ICON_SIZE),
                    )
                }
            }
            if (!label.isNullOrBlank()) {
                val textColor: Color =
                    when {
                        loading -> MaiColor.infoText
                        !enabled -> MaiColor.contentDisabled
                        else -> resolvedContentColor
                    }
                MaiColoredText(
                    text = label,
                    color = textColor,
                    role = MaiTextRole.Caption,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * 将前景语义色收口为承载面上具备足够对比度的文字/图标色，避免浅色主题下直接把浅填充色用作前景导致难以辨认。
 */
@Composable
internal fun resolveReadableForegroundTint(tint: Color): Color =
    when (tint) {
        MaiColor.accent -> MaiColor.accentText
        MaiColor.danger -> MaiColor.dangerText
        MaiColor.success -> MaiColor.successText
        MaiColor.warning -> MaiColor.warningText
        MaiColor.info -> MaiColor.infoText
        else -> tint
    }

/**
 * 胶囊或状态行前缀使用的微型指示灯；[active] 为 true 时带呼吸光晕，否则显示静态空心环。
 *
 * 非活跃态或系统开启减少动画时不启动无限帧动画。
 */
@Composable
public fun MaiStatusLed(
    active: Boolean,
    activeColor: Color,
    modifier: Modifier = Modifier,
) {
    val reduceMotion: Boolean = rememberReduceMotionEnabled()
    Box(
        modifier = modifier.size(LED_FRAME_SIZE),
        contentAlignment = Alignment.Center,
    ) {
        if (active) {
            val pulseFraction: Float =
                if (reduceMotion) {
                    LED_STATIC_HALO_FRACTION
                } else {
                    val transition = rememberInfiniteTransition(label = "maiTagStatusLed")
                    val animated: Float by
                        transition.animateFloat(
                            initialValue = 0f,
                            targetValue = 1f,
                            animationSpec =
                                infiniteRepeatable(
                                    animation = tween(durationMillis = LED_BREATH_DURATION_MS, easing = FastOutSlowInEasing),
                                    repeatMode = RepeatMode.Reverse,
                                ),
                            label = "maiTagStatusLedFraction",
                        )
                    animated
                }
            val haloScale: Float = LED_HALO_MIN_SCALE + (LED_HALO_MAX_SCALE - LED_HALO_MIN_SCALE) * pulseFraction
            val haloAlpha: Float = LED_HALO_MIN_ALPHA + (LED_HALO_MAX_ALPHA - LED_HALO_MIN_ALPHA) * pulseFraction
            Box(
                modifier =
                    Modifier
                        .size(LED_FRAME_SIZE)
                        .graphicsLayer {
                            scaleX = haloScale
                            scaleY = haloScale
                        }.clip(MaiShape.pill)
                        .background(activeColor.copy(alpha = haloAlpha)),
            )
            Box(
                modifier =
                    Modifier
                        .size(LED_CORE_SIZE)
                        .clip(MaiShape.pill)
                        .background(activeColor),
            )
        } else {
            Box(
                modifier =
                    Modifier
                        .size(LED_CORE_SIZE)
                        .clip(MaiShape.pill)
                        .border(
                            width = UNUSED_RING_WIDTH,
                            color = MaiColor.contentSecondary.copy(alpha = UNUSED_RING_ALPHA),
                            shape = MaiShape.pill,
                        ),
            )
        }
    }
}

private const val PULSE_MIN_ALPHA: Float = 0.35f
private const val PULSE_MAX_ALPHA: Float = 1.0f
private const val PULSE_DURATION_MS: Int = 950
private const val ANIMATED_TINT_ALPHA: Float = 0.06f
private const val STATIC_BORDER_ALPHA: Float = 0.85f
private const val STATIC_TINT_ALPHA: Float = 0.03f
private const val DEFAULT_SUBCARD_BORDER_ALPHA: Float = 0.55f
private const val COMPACT_ACTION_BORDER_ALPHA: Float = 0.45f
private const val COMPACT_ACTION_DISABLED_FACTOR: Float = 0.45f
private const val UNUSED_RING_ALPHA: Float = 0.45f

private val HIGHLIGHT_BORDER_WIDTH: Dp = 1.5.dp
private val ORBIT_BORDER_WIDTH: Dp = 1.75.dp
private const val ORBIT_DURATION_MS: Int = 1800
private const val ORBIT_BASE_TRACK_ALPHA: Float = 0.24f
private const val ORBIT_TRAIL_ALPHA: Float = 0.65f
private const val ORBIT_GLOW_WIDTH_FACTOR: Float = 1.15f
private val STATIC_BORDER_WIDTH: Dp = 1.25.dp
private val DEFAULT_SUBCARD_BORDER_WIDTH: Dp = 0.75.dp
private val COMPACT_ACTION_BORDER_WIDTH: Dp = 0.75.dp
private val COMPACT_ACTION_SIZE: Dp = 30.dp
private val COMPACT_ICON_SIZE: Dp = 15.dp
private val COMPACT_LABELED_HORIZONTAL_PADDING: Dp = 10.dp
private val COMPACT_LABELED_VERTICAL_PADDING: Dp = 5.dp
private val COMPACT_LABELED_ICON_SPACING: Dp = 5.dp
private val UNUSED_RING_WIDTH: Dp = 1.5.dp

private const val FULL_TURN_DEGREES: Float = 360f
private const val SPIN_DURATION_MS: Int = 900
private const val LED_BREATH_DURATION_MS: Int = 1400
private const val LED_STATIC_HALO_FRACTION: Float = 0.5f
private const val LED_HALO_MIN_SCALE: Float = 0.82f
private const val LED_HALO_MAX_SCALE: Float = 1.15f
private const val LED_HALO_MIN_ALPHA: Float = 0.16f
private const val LED_HALO_MAX_ALPHA: Float = 0.42f
private val LED_FRAME_SIZE: Dp = 12.dp
private val LED_CORE_SIZE: Dp = 6.5.dp
