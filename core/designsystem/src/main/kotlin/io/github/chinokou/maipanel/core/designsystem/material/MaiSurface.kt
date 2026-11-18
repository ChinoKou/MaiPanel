package io.github.chinokou.maipanel.core.designsystem.material

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextureTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiThemeTokens

/** 承载面的种类（docs/ARCHITECTURE.md §11.4 第 2 条）。 */
public enum class MaiSurfaceKind {
    /** 机壳：页面最底层，直角，可带点阵。 */
    Shell,

    /** 凸起面板：卡片、浮层与底栏的承载面。 */
    Panel,

    /** 下沉屏幕：输入类控件与内容区。 */
    Screen,

    /** 示波屏：图表与实时数据。 */
    Scope,

    /** 键帽：可点击控件，厚度参与布局。 */
    Keycap,
}

/**
 * 承载面（docs/ARCHITECTURE.md §11.4 第 2 条）。
 *
 * 按种类画底色、纹理、结构线、斜面与厚度。厚度参与布局：键帽厚度记入控件高度，面板与浮层的
 * 厚度作为底部内边距，屏幕的外沿与内容内边距作为四周留白；底色画在内容之下，父级裁剪不参与。
 *
 * [onClick] 非空时整块承载面可点击，按下时键帽的底座高度与内容位置一起变化，并由
 * [LocalIndication] 给出反馈。原版的厚度与纹理为空，只是平面加描边。
 *
 * @param kind 承载面种类。
 * @param modifier 修饰符。
 * @param shape 形状，默认按种类取 [MaiShape.surface]。
 * @param onClick 点击回调；为空表示静态承载面。
 * @param enabled 是否可点击。
 * @param interactionSource 按压与反馈的交互来源。
 * @param contentPadding 内容的额外内边距。
 * @param contentAlignment 内容在承载面内的对齐方式。
 * @param content 内容。
 */
@Composable
public fun MaiSurface(
    kind: MaiSurfaceKind,
    modifier: Modifier = Modifier,
    shape: Shape = MaiShape.surface(kind),
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    contentPadding: PaddingValues = PaddingValues(0.dp),
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable () -> Unit,
) {
    MaiSurfaceStyled(
        kind = kind,
        modifier = modifier,
        shape = shape,
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        contentPadding = contentPadding,
        interactive = onClick != null,
        contentAlignment = contentAlignment,
        content = content,
    )
}

/**
 * 带样式覆盖的承载面，供同一模块内的组件使用。
 *
 * 覆盖只表达组件自身的语义状态（选中键帽、选中芯片），公开的 [MaiSurface] 不暴露颜色与厚度参数。
 *
 * @param fillColor 顶面底色，为空时按种类取 token。
 * @param sideColor 底座颜色，为空时按种类取 token。
 * @param extraDepth 额外底座厚度，加到 token 厚度上。
 * @param interactive 是否收集按压状态；点击由调用方的修饰符负责时仍能驱动键帽位移。
 * @param showIndication 点击由外层承载时，是否在承载面形状内绘制触控与焦点反馈。
 * @param contentAlignment 内容在承载面内的对齐方式。
 * @param screenContentPaddingOverride 屏幕内容内边距的替换值；输入框等控件用它让内容垂直居中。
 */
@Composable
internal fun MaiSurfaceStyled(
    kind: MaiSurfaceKind,
    modifier: Modifier = Modifier,
    shape: Shape = MaiShape.surface(kind),
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    contentPadding: PaddingValues = PaddingValues(0.dp),
    interactive: Boolean,
    showIndication: Boolean = false,
    fillColor: Color? = null,
    sideColor: Color? = null,
    extraDepth: Dp = 0.dp,
    contentAlignment: Alignment = Alignment.TopStart,
    screenContentPaddingOverride: PaddingValues? = null,
    content: @Composable () -> Unit,
) {
    val tokens: MaiThemeTokens = LocalMaiThemeTokens.current
    val pressedState: State<Boolean> =
        if (!interactive) {
            remember { mutableStateOf(false) }
        } else {
            interactionSource.collectIsPressedAsState()
        }
    val pressed: Boolean by pressedState
    val shortMillis: Int = MaiMotion.short
    val shortEasing: Easing = MaiMotion.shortEasing
    val pressSpec = tween<Dp>(durationMillis = shortMillis, easing = shortEasing)
    val depth: Dp by
        animateDpAsState(
            targetValue = surfaceDepth(kind = kind, tokens = tokens, pressed = pressed) + extraDepth,
            animationSpec = pressSpec,
            label = "surfaceDepth",
        )
    val inset: Dp =
        if (kind == MaiSurfaceKind.Screen || kind == MaiSurfaceKind.Scope) {
            tokens.depth.screenInset
        } else {
            0.dp
        }
    val screenContentPadding: PaddingValues =
        screenContentPaddingOverride
            ?: if (kind == MaiSurfaceKind.Screen || kind == MaiSurfaceKind.Scope) {
                PaddingValues(
                    start = tokens.depth.screenPaddingStart,
                    top = tokens.depth.screenPaddingTop,
                    end = tokens.depth.screenPaddingEnd,
                    bottom = tokens.depth.screenPaddingBottom,
                )
            } else {
                PaddingValues(0.dp)
            }
    var windowOrigin: Offset by remember { mutableStateOf(Offset.Zero) }
    val pressShift: Dp by
        animateDpAsState(
            targetValue = if (pressed) tokens.depth.pressOffset else 0.dp,
            animationSpec = pressSpec,
            label = "surfacePressShift",
        )
    val clickModifier: Modifier =
        if (onClick == null) {
            Modifier
        } else {
            Modifier
                .minimumInteractiveComponentSize()
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                )
        }
    val elevationModifier: Modifier =
        if (kind == MaiSurfaceKind.Panel && tokens.depth.floatDepth == 0.dp) {
            Modifier.shadow(elevation = tokens.depth.elevationCard, shape = shape, clip = false)
        } else {
            Modifier
        }
    // 纹理相位只由带纹理的主题写入；无纹理主题不安装这次状态写入。
    val textured: Boolean = tokens.texture != null
    val outlineModifier: Modifier =
        if (!textured && (kind == MaiSurfaceKind.Screen || kind == MaiSurfaceKind.Scope)) {
            // 外沿描边与底色、裁剪使用同一个 Shape：线宽整体落在形状内部，不被裁剪层削薄。
            Modifier.maiInsetOutline(width = tokens.depth.lineWidth, color = tokens.color.border, shape = shape)
        } else {
            Modifier
        }
    Box(
        modifier =
            modifier
                .onGloballyPositioned { coordinates ->
                    if (textured) {
                        windowOrigin = coordinates.positionInWindow()
                    }
                }.then(elevationModifier)
                .clip(shape)
                .then(
                    if (onClick == null && showIndication) {
                        Modifier.indication(interactionSource = interactionSource, indication = LocalIndication.current)
                    } else {
                        Modifier
                    },
                ).then(clickModifier)
                .then(outlineModifier)
                .drawBehind {
                    drawMaiSurface(
                        kind = kind,
                        tokens = tokens,
                        depth = depth,
                        windowOrigin = windowOrigin,
                        fillColor = fillColor,
                        sideColor = sideColor,
                    )
                }.padding(inset)
                .padding(screenContentPadding)
                .padding(bottom = depth)
                .offset { IntOffset(x = 0, y = pressShift.roundToPx()) }
                .padding(contentPadding),
        contentAlignment = contentAlignment,
    ) {
        content()
    }
}

/** 承载面计入布局的厚度：键帽取当前按压状态，面板取浮层厚度，其余为零。 */
private fun surfaceDepth(
    kind: MaiSurfaceKind,
    tokens: MaiThemeTokens,
    pressed: Boolean,
): Dp =
    when (kind) {
        MaiSurfaceKind.Keycap -> {
            if (pressed) tokens.depth.keycapPressedDepth else tokens.depth.keycapDepth
        }

        MaiSurfaceKind.Panel -> {
            tokens.depth.floatDepth
        }

        MaiSurfaceKind.Shell, MaiSurfaceKind.Screen, MaiSurfaceKind.Scope -> {
            0.dp
        }
    }

/** 按种类画底色、纹理、结构线、斜面与厚度。 */
private fun DrawScope.drawMaiSurface(
    kind: MaiSurfaceKind,
    tokens: MaiThemeTokens,
    depth: Dp,
    windowOrigin: Offset,
    fillColor: Color?,
    sideColor: Color?,
) {
    val colors = tokens.color
    val depthTokens = tokens.depth
    val texture: MaiTextureTokens? = tokens.texture
    val bandPx: Float = depth.toPx()
    val faceHeight: Float = (size.height - bandPx).coerceAtLeast(0f)
    drawRect(color = fillColor ?: baseColor(kind = kind, tokens = tokens))
    when (kind) {
        MaiSurfaceKind.Shell, MaiSurfaceKind.Panel -> {
            if (texture != null) {
                drawSpeckTexture(texture = texture, windowOrigin = windowOrigin)
            }
        }

        MaiSurfaceKind.Screen, MaiSurfaceKind.Scope -> {
            if (texture != null) {
                drawGridTexture(texture = texture, windowOrigin = windowOrigin)
            }
        }

        MaiSurfaceKind.Keycap -> {
            // 键帽不使用纹理。
        }
    }
    val lineWidth: Float = depthTokens.lineWidth.toPx()
    if (kind == MaiSurfaceKind.Screen || kind == MaiSurfaceKind.Scope) {
        drawScreenRecess(texture = texture, faceHeight = faceHeight)
        if (texture != null && lineWidth > 0f) {
            drawStructureLine(color = colors.border, lineWidth = lineWidth, height = faceHeight)
        }
        if (texture != null && lineWidth > 0f) {
            drawScreenBevels(tokens = tokens, lineWidth = lineWidth, faceHeight = faceHeight)
        }
    }
    if (bandPx > 0f) {
        drawRect(
            color = sideColor ?: sideColor(kind = kind, tokens = tokens),
            topLeft = Offset(0f, faceHeight),
            size = Size(size.width, bandPx),
        )
    }
    if (kind == MaiSurfaceKind.Panel) {
        if (texture != null && lineWidth > 0f) {
            drawStructureLine(color = colors.border, lineWidth = lineWidth, height = faceHeight)
            drawPanelBevels(tokens = tokens, lineWidth = lineWidth, faceHeight = faceHeight)
        }
    }
    if (kind == MaiSurfaceKind.Keycap) {
        if (texture != null && lineWidth > 0f) {
            drawStructureLine(color = colors.border, lineWidth = lineWidth, height = size.height)
            drawKeycapHighlight(tokens = tokens, lineWidth = lineWidth)
        }
    }
}

/** 承载面的底色。 */
private fun baseColor(
    kind: MaiSurfaceKind,
    tokens: MaiThemeTokens,
): Color =
    when (kind) {
        MaiSurfaceKind.Shell -> tokens.color.background
        MaiSurfaceKind.Panel -> tokens.color.surface
        MaiSurfaceKind.Screen -> tokens.color.screen
        MaiSurfaceKind.Scope -> tokens.color.scope
        MaiSurfaceKind.Keycap -> tokens.color.keycap
    }

/** 厚度部分与底座的颜色。 */
private fun sideColor(
    kind: MaiSurfaceKind,
    tokens: MaiThemeTokens,
): Color =
    when (kind) {
        MaiSurfaceKind.Keycap -> tokens.color.keycapSide
        MaiSurfaceKind.Panel -> tokens.color.bevelDark
        MaiSurfaceKind.Shell, MaiSurfaceKind.Screen, MaiSurfaceKind.Scope -> tokens.color.drop
    }

/** 结构线：沿外沿画一圈 2dp 线，线宽决定内缩量。 */
private fun DrawScope.drawStructureLine(
    color: Color,
    lineWidth: Float,
    height: Float,
) {
    val half: Float = lineWidth / 2f
    drawRect(
        color = color,
        topLeft = Offset(half, half),
        size = Size((size.width - lineWidth).coerceAtLeast(0f), (height - lineWidth).coerceAtLeast(0f)),
        style = Stroke(width = lineWidth),
    )
}

/** 面板的斜面：左上亮边、右下暗边，按线宽内缩。 */
private fun DrawScope.drawPanelBevels(
    tokens: MaiThemeTokens,
    lineWidth: Float,
    faceHeight: Float,
) {
    val bevel: Float = lineWidth
    val innerWidth: Float = (size.width - 2 * lineWidth).coerceAtLeast(0f)
    drawRect(
        color = tokens.color.bevelBright,
        topLeft = Offset(lineWidth, lineWidth),
        size = Size(innerWidth, bevel),
    )
    drawRect(
        color = tokens.color.bevelBright,
        topLeft = Offset(lineWidth, lineWidth),
        size = Size(bevel, (faceHeight - 2 * lineWidth).coerceAtLeast(0f)),
    )
    drawRect(
        color = tokens.color.bevelDark,
        topLeft = Offset(lineWidth, (faceHeight - 2 * lineWidth).coerceAtLeast(0f)),
        size = Size(innerWidth, bevel),
    )
    drawRect(
        color = tokens.color.bevelDark,
        topLeft = Offset((size.width - 2 * lineWidth).coerceAtLeast(0f), lineWidth),
        size = Size(bevel, (faceHeight - 2 * lineWidth).coerceAtLeast(0f)),
    )
}

/** 屏幕的内凹阴影：上边 40% 黑、左边 16% 黑，向内 3dp 渐隐。 */
private fun DrawScope.drawScreenRecess(
    texture: MaiTextureTokens?,
    faceHeight: Float,
) {
    if (texture == null) {
        return
    }
    val recess: Float = SCREEN_RECESS_WIDTH.toPx()
    drawRect(
        brush =
            Brush.verticalGradient(
                colors = listOf(SCREEN_RECESS_DARK, Color.Transparent),
                startY = 0f,
                endY = recess,
            ),
        size = Size(size.width, recess),
    )
    drawRect(
        brush =
            Brush.horizontalGradient(
                colors = listOf(SCREEN_RECESS_LIGHT, Color.Transparent),
                startX = 0f,
                endX = recess,
            ),
        size = Size(recess, faceHeight),
    )
}

/** 屏幕的斜面：底部与右侧亮边。 */
private fun DrawScope.drawScreenBevels(
    tokens: MaiThemeTokens,
    lineWidth: Float,
    faceHeight: Float,
) {
    val innerWidth: Float = (size.width - 2 * lineWidth).coerceAtLeast(0f)
    val innerHeight: Float = (faceHeight - 2 * lineWidth).coerceAtLeast(0f)
    drawRect(
        color = tokens.color.bevelBright,
        topLeft = Offset(lineWidth, (faceHeight - 2 * lineWidth).coerceAtLeast(0f)),
        size = Size(innerWidth, lineWidth),
    )
    drawRect(
        color = tokens.color.bevelBright,
        topLeft = Offset((size.width - 2 * lineWidth).coerceAtLeast(0f), lineWidth),
        size = Size(lineWidth, innerHeight),
    )
}

/** 键帽的左上高光。 */
private fun DrawScope.drawKeycapHighlight(
    tokens: MaiThemeTokens,
    lineWidth: Float,
) {
    val highlightHeight: Float = (size.height * 0.5f).coerceAtMost(KEYCAP_HIGHLIGHT_HEIGHT.toPx())
    drawRect(
        color = tokens.color.keycapHighlight,
        topLeft = Offset(lineWidth, lineWidth),
        size = Size((size.width - 2 * lineWidth).coerceAtLeast(0f), lineWidth),
    )
    drawRect(
        color = tokens.color.keycapHighlight,
        topLeft = Offset(lineWidth, lineWidth),
        size = Size(lineWidth, highlightHeight),
    )
}

/** 点阵纹理：以窗口原点为相位，按缓存瓦片平铺。 */
private fun DrawScope.drawSpeckTexture(
    texture: MaiTextureTokens,
    windowOrigin: Offset,
) {
    val periodPx: Float = texture.speckPeriod.toPx()
    if (periodPx <= 0f) {
        return
    }
    val brush: Brush = MaiTexture.speckBrush(density = this, texture = texture)
    val phase: Offset = texturePhase(windowOrigin = windowOrigin, periodPx = periodPx)
    translate(left = phase.x, top = phase.y) {
        drawRect(
            brush = brush,
            topLeft = Offset(-periodPx, -periodPx),
            size = Size(size.width + 2 * periodPx, size.height + 2 * periodPx),
        )
    }
}

/** 网格纹理：以窗口原点为相位，按缓存瓦片平铺。 */
private fun DrawScope.drawGridTexture(
    texture: MaiTextureTokens,
    windowOrigin: Offset,
) {
    val periodPx: Float = texture.gridPeriod.toPx()
    if (periodPx <= 0f) {
        return
    }
    val brush: Brush = MaiTexture.gridBrush(density = this, texture = texture)
    val phase: Offset = texturePhase(windowOrigin = windowOrigin, periodPx = periodPx)
    translate(left = phase.x, top = phase.y) {
        drawRect(
            brush = brush,
            topLeft = Offset(-periodPx, -periodPx),
            size = Size(size.width + 2 * periodPx, size.height + 2 * periodPx),
        )
    }
}

/** 把窗口原点换算成平铺相位，使相邻承载面的点阵连续。 */
internal fun texturePhase(
    windowOrigin: Offset,
    periodPx: Float,
): Offset =
    Offset(
        x = ((windowOrigin.x % periodPx) + periodPx) % periodPx,
        y = ((windowOrigin.y % periodPx) + periodPx) % periodPx,
    )

/** 屏幕内凹阴影的宽度。 */
private val SCREEN_RECESS_WIDTH: Dp = 3.dp

/** 屏幕内凹阴影的两种底色。 */
private val SCREEN_RECESS_DARK: Color = Color.Black.copy(alpha = 0.40f)

private val SCREEN_RECESS_LIGHT: Color = Color.Black.copy(alpha = 0.16f)

/** 键帽左上高光的高度。 */
private val KEYCAP_HIGHLIGHT_HEIGHT: Dp = 16.dp
