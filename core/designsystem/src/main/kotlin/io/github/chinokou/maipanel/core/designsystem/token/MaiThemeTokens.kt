package io.github.chinokou.maipanel.core.designsystem.token

import androidx.compose.animation.core.Easing
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import io.github.chinokou.maipanel.core.designsystem.material.MaiIndication

/**
 * 主题的全部取值（docs/ARCHITECTURE.md §11.4 第 1 条）。
 *
 * 主题装配产出一份 [MaiThemeTokens]，组件经 [LocalMaiThemeTokens] 读取；组件不直接读
 * Material 方案，两套主题因此共用同一批组件。
 *
 * @param color 颜色角色。
 * @param spacing 页面与卡片间距。
 * @param depth 线宽、圆角、厚度与阴影。
 * @param texture 点阵与网格纹理；主题不使用纹理时为 null。
 * @param type 文字样式与字体族。
 * @param motion 时长与曲线。
 * @param feedback 触控反馈方式。
 */
public data class MaiThemeTokens(
    public val color: MaiColorTokens,
    public val spacing: MaiSpacingTokens,
    public val depth: MaiDepthTokens,
    public val texture: MaiTextureTokens?,
    public val type: MaiTypeTokens,
    public val motion: MaiMotionTokens,
    public val feedback: MaiFeedbackTokens,
)

/**
 * 颜色角色（docs/ARCHITECTURE.md §11.4 第 1 条）。
 *
 * 角色名按用途命名：底色、内容、描边、强调、状态、材质与领域色。材质色供承载面原语使用，
 * 业务页面只使用语义角色。
 */
public data class MaiColorTokens(
    public val background: Color,
    public val surface: Color,
    public val surfaceSunken: Color,
    public val content: Color,
    public val contentSecondary: Color,
    public val contentDisabled: Color,
    public val border: Color,
    public val divider: Color,
    public val accent: Color,
    public val onAccent: Color,
    public val accentText: Color,
    public val selectionIndicator: Color,
    public val primaryAction: Color,
    public val onPrimaryAction: Color,
    public val danger: Color,
    public val onDanger: Color,
    public val dangerText: Color,
    public val focusRing: Color,
    public val success: Color,
    public val successText: Color,
    public val warning: Color,
    public val warningText: Color,
    public val info: Color,
    public val infoText: Color,
    public val keycap: Color,
    public val keycapSide: Color,
    public val keycapHighlight: Color,
    public val keycapHover: Color,
    public val accentSide: Color,
    public val primaryActionSide: Color,
    public val dangerSide: Color,
    public val screen: Color,
    public val screenText: Color,
    public val screenTextSecondary: Color,
    public val scope: Color,
    public val scopeText: Color,
    public val scopeGrid: Color,
    public val drop: Color,
    public val floatShadow: Color,
    public val bevelBright: Color,
    public val bevelDark: Color,
    public val domains: List<Color>,
)

/** 间距角色（docs/ARCHITECTURE.md §11.4 第 1 条）。 */
public data class MaiSpacingTokens(
    public val page: Dp,
    public val section: Dp,
    public val card: Dp,
    public val field: Dp,
    public val listItem: Dp,
    public val inline: Dp,
)

/**
 * 线宽、圆角、厚度与阴影（docs/ARCHITECTURE.md §11.4 第 1 条）。
 *
 * 厚度参与布局：`keycapDepth` 与 `keycapPressedDepth` 记入键帽高度，`floatDepth` 作为面板与
 * 浮层的底部内边距，`screenInset` 作为屏幕的外沿。`screenPadding*` 是屏幕内容相对外沿的内边距，
 * 四边分开给出，原版全为零、千禧为 12/12/12/4。
 */
public data class MaiDepthTokens(
    public val lineWidth: Dp,
    public val cornerSmall: Dp,
    public val cornerMedium: Dp,
    public val cornerLarge: Dp,
    public val cornerExtraLarge: Dp,
    public val pillPercent: Int,
    public val keycapDepth: Dp,
    public val keycapPressedDepth: Dp,
    public val pressOffset: Dp,
    public val floatDepth: Dp,
    public val screenInset: Dp,
    public val screenPaddingStart: Dp,
    public val screenPaddingTop: Dp,
    public val screenPaddingEnd: Dp,
    public val screenPaddingBottom: Dp,
    public val elevationCard: Dp,
    public val elevationSheet: Dp,
    public val elevationDialog: Dp,
    public val elevationPressed: Dp,
)

/**
 * 纹理取值（docs/ARCHITECTURE.md §11.4 第 1 条）；周期与直径按 dp 给出。
 *
 * 每种纹理有暗色与亮色两层，亮层相对暗层偏移半个周期；两层画在同一张缓存瓦片里。
 */
public data class MaiTextureTokens(
    public val speckPeriod: Dp,
    public val speckDiameter: Dp,
    public val speckColor: Color,
    public val speckColorSecondary: Color,
    public val gridPeriod: Dp,
    public val gridWidth: Dp,
    public val gridColor: Color,
    public val gridColorSecondary: Color,
)

/** 时长与曲线（docs/ARCHITECTURE.md §11.4 第 1 条）。 */
public data class MaiMotionTokens(
    public val shortMillis: Int,
    public val mediumMillis: Int,
    public val longMillis: Int,
    public val shortEasing: Easing,
    public val mediumEasing: Easing,
    public val longEasing: Easing,
)

/**
 * 触控反馈（docs/ARCHITECTURE.md §11.4 第 1 条）。
 *
 * @param indication 可点击元素的反馈方式。
 * @param rippleEnabled 是否提供 Material 涟漪；为 false 时主题把 `LocalRippleConfiguration`
 *   置为 null，涟漪由 `indication` 取代。
 */
public data class MaiFeedbackTokens(
    public val indication: MaiIndication,
    public val rippleEnabled: Boolean,
)

/**
 * 文字样式与字体族（docs/ARCHITECTURE.md §11.4 第 1 条）。
 *
 * `latin` 是展示用拉丁字体族，为 null 时沿用系统字体；中文一律由系统字体回退。
 * `input` 是输入控件的文字样式，比正文略大；`number` 是正文尺寸的等宽数字，`numeric` 是大号
 * 展示数字，`code` 是等宽字体。
 */
public data class MaiTypeTokens(
    public val latin: FontFamily?,
    public val mono: FontFamily,
    public val display: TextStyle,
    public val title: TextStyle,
    public val subtitle: TextStyle,
    public val body: TextStyle,
    /** 输入控件的文字：比正文略大，填满输入框的内容区。 */
    public val input: TextStyle,
    public val caption: TextStyle,
    public val label: TextStyle,
    public val number: TextStyle,
    public val numeric: TextStyle,
    public val code: TextStyle,
)

/**
 * 当前主题的取值。
 *
 * 不提供静默默认值：组件必须在 `MaiTheme` 之内使用，缺失主题属于编程错误，读取时就地抛出。
 */
public val LocalMaiThemeTokens: ProvidableCompositionLocal<MaiThemeTokens> =
    staticCompositionLocalOf {
        throw IllegalStateException("读取设计令牌时没有 MaiTheme，组件必须包在 MaiTheme 之内")
    }
