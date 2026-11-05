package io.github.chinokou.maipanel.core.designsystem.material

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
 * 按种类画底色、描边、厚度与纹理。厚度参与布局：键帽厚度记入控件高度，面板与浮层的厚度作为
 * 底部内边距，屏幕的外沿作为四周内边距；底色画在内容之下，父级裁剪不会截掉厚度。
 *
 * [onClick] 非空时整块承载面可点击，按下时键帽的底座高度与内容位置一起变化，并由
 * [LocalIndication] 给出涟漪。原版的厚度与纹理为空，只是平面加描边。
 *
 * @param kind 承载面种类。
 * @param modifier 修饰符。
 * @param shape 形状，默认按种类取 [MaiShape.surface]。
 * @param onClick 点击回调；为空表示静态承载面。
 * @param enabled 是否可点击。
 * @param interactionSource 按压与涟漪的交互来源。
 * @param contentPadding 内容的额外内边距。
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
    content: @Composable () -> Unit,
) {
    val tokens: MaiThemeTokens = LocalMaiThemeTokens.current
    val pressedState: State<Boolean> =
        if (onClick == null) {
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
            targetValue = surfaceDepth(kind = kind, tokens = tokens, pressed = pressed),
            animationSpec = pressSpec,
            label = "surfaceDepth",
        )
    val inset: Dp =
        if (kind == MaiSurfaceKind.Screen || kind == MaiSurfaceKind.Scope) {
            tokens.depth.screenInset
        } else {
            0.dp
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
                .heightIn(min = MaiSize.touchTarget)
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
    Box(
        modifier =
            modifier
                .onGloballyPositioned { coordinates -> windowOrigin = coordinates.positionInWindow() }
                .then(elevationModifier)
                .clip(shape)
                .then(clickModifier)
                .padding(inset)
                .drawBehind {
                    drawMaiSurface(
                        kind = kind,
                        tokens = tokens,
                        depth = depth,
                        windowOrigin = windowOrigin,
                    )
                }.padding(bottom = depth)
                .offset { IntOffset(x = 0, y = pressShift.roundToPx()) }
                .padding(contentPadding),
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

        MaiSurfaceKind.Shell -> {
            0.dp
        }

        MaiSurfaceKind.Screen -> {
            0.dp
        }

        MaiSurfaceKind.Scope -> {
            0.dp
        }
    }

/** 按种类画底色、纹理、描边、斜面与厚度。 */
private fun DrawScope.drawMaiSurface(
    kind: MaiSurfaceKind,
    tokens: MaiThemeTokens,
    depth: Dp,
    windowOrigin: Offset,
) {
    val colors = tokens.color
    val depthTokens = tokens.depth
    val band: Dp = depth
    val bandPx: Float = band.toPx()
    val faceHeight: Float = (size.height - bandPx).coerceAtLeast(0f)
    drawRect(color = baseColor(kind = kind, tokens = tokens))
    val texture = tokens.texture
    if (texture != null && kind != MaiSurfaceKind.Keycap) {
        if (kind == MaiSurfaceKind.Shell || kind == MaiSurfaceKind.Panel) {
            drawSpeckTexture(texture = texture, windowOrigin = windowOrigin)
        } else {
            drawGridTexture(texture = texture, windowOrigin = windowOrigin)
        }
    }
    if (bandPx > 0f) {
        drawRect(
            color = sideColor(kind = kind, tokens = tokens),
            topLeft = Offset(0f, faceHeight),
            size = Size(size.width, bandPx),
        )
    }
    val lineWidth: Float = depthTokens.lineWidth.toPx()
    if (lineWidth > 0f && drawsBorder(kind = kind, tokens = tokens)) {
        val half: Float = lineWidth / 2f
        drawRect(
            color = colors.border,
            topLeft = Offset(half, half),
            size = Size((size.width - lineWidth).coerceAtLeast(0f), (faceHeight - lineWidth).coerceAtLeast(0f)),
            style = Stroke(width = lineWidth),
        )
    }
    if (texture != null && kind != MaiSurfaceKind.Keycap) {
        drawBevels(kind = kind, tokens = tokens, faceHeight = faceHeight)
    }
}

/** 承载面的底色。 */
private fun baseColor(
    kind: MaiSurfaceKind,
    tokens: MaiThemeTokens,
): androidx.compose.ui.graphics.Color =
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
): androidx.compose.ui.graphics.Color =
    when (kind) {
        MaiSurfaceKind.Keycap -> tokens.color.keycapSide
        MaiSurfaceKind.Panel -> tokens.color.floatShadow
        MaiSurfaceKind.Shell -> tokens.color.drop
        MaiSurfaceKind.Screen -> tokens.color.drop
        MaiSurfaceKind.Scope -> tokens.color.drop
    }

/** 是否画结构描边：面板与键帽只在有厚度时画，屏幕始终画，示波屏只在有纹理的风格里画。 */
private fun drawsBorder(
    kind: MaiSurfaceKind,
    tokens: MaiThemeTokens,
): Boolean =
    when (kind) {
        MaiSurfaceKind.Shell -> false
        MaiSurfaceKind.Panel -> tokens.depth.floatDepth > 0.dp
        MaiSurfaceKind.Screen -> true
        MaiSurfaceKind.Scope -> tokens.texture != null
        MaiSurfaceKind.Keycap -> tokens.depth.keycapDepth > 0.dp
    }

/** 内斜面的两条线：顶部亮边与底部暗边。 */
private fun DrawScope.drawBevels(
    kind: MaiSurfaceKind,
    tokens: MaiThemeTokens,
    faceHeight: Float,
) {
    val lineWidth: Float = tokens.depth.lineWidth.toPx()
    if (lineWidth <= 0f) {
        return
    }
    drawRect(
        color = tokens.color.bevelBright,
        topLeft = Offset(lineWidth, lineWidth),
        size = Size((size.width - 2 * lineWidth).coerceAtLeast(0f), lineWidth),
    )
    val bevelBottom: Float = (faceHeight - 2 * lineWidth).coerceAtLeast(0f)
    drawRect(
        color = tokens.color.bevelDark,
        topLeft = Offset(lineWidth, bevelBottom),
        size = Size((size.width - 2 * lineWidth).coerceAtLeast(0f), lineWidth),
    )
    if (kind == MaiSurfaceKind.Panel) {
        drawRect(
            color = tokens.color.bevelDark,
            topLeft = Offset(0f, faceHeight - lineWidth),
            size = Size(lineWidth, lineWidth),
        )
    }
}

/** 点阵纹理：以窗口原点为相位，按缓存瓦片平铺。 */
private fun DrawScope.drawSpeckTexture(
    texture: io.github.chinokou.maipanel.core.designsystem.token.MaiTextureTokens,
    windowOrigin: Offset,
) {
    val periodPx: Float = texture.speckPeriod.toPx()
    if (periodPx <= 0f) {
        return
    }
    val tile = MaiTexture.speckTile(density = this, texture = texture)
    val phase: Offset = phaseOf(windowOrigin = windowOrigin, periodPx = periodPx)
    translate(left = phase.x, top = phase.y) {
        drawRect(
            brush = repeatedTileBrush(tile),
            topLeft = Offset(-periodPx, -periodPx),
            size = Size(size.width + 2 * periodPx, size.height + 2 * periodPx),
        )
    }
}

/** 网格纹理：以窗口原点为相位，按缓存瓦片平铺。 */
private fun DrawScope.drawGridTexture(
    texture: io.github.chinokou.maipanel.core.designsystem.token.MaiTextureTokens,
    windowOrigin: Offset,
) {
    val periodPx: Float = texture.gridPeriod.toPx()
    if (periodPx <= 0f) {
        return
    }
    val tile = MaiTexture.gridTile(density = this, texture = texture)
    val phase: Offset = phaseOf(windowOrigin = windowOrigin, periodPx = periodPx)
    translate(left = phase.x, top = phase.y) {
        drawRect(
            brush = repeatedTileBrush(tile),
            topLeft = Offset(-periodPx, -periodPx),
            size = Size(size.width + 2 * periodPx, size.height + 2 * periodPx),
        )
    }
}

/** 把缓存瓦片包成可重复平铺的画刷。 */
private fun repeatedTileBrush(tile: ImageBitmap): Brush =
    object : ShaderBrush() {
        private val shader: Shader = ImageShader(tile, TileMode.Repeated, TileMode.Repeated)

        override fun createShader(size: Size): Shader = shader
    }

/** 把窗口原点换算成平铺相位，使相邻承载面的点阵连续。 */
private fun phaseOf(
    windowOrigin: Offset,
    periodPx: Float,
): Offset =
    Offset(
        x = ((windowOrigin.x % periodPx) + periodPx) % periodPx,
        y = ((windowOrigin.y % periodPx) + periodPx) % periodPx,
    )
