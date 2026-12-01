package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography

/**
 * 页面框架：机壳底色、顶部栏、底部操作区与内容区。
 *
 * 页面根是机壳承载面，点阵铺满整页；顶部栏与内容区透明，机壳纹理连续（docs/ARCHITECTURE.md
 * §11.4 第 2 条）。顶栏、内容与底部操作区共享同一份剩余 `safeDrawing`：外层已经通过
 * `consumeWindowInsets` 声明消费过的边缘不再重复留白，下发的 [PaddingValues] 只由内容区应用一次。
 * 键盘与系统导航栏重叠的底部空间取两者所需的最大值，不相加。
 *
 * @param modifier 修饰符。
 * @param topBar 顶部栏。
 * @param bottomBar 底部操作区。
 * @param content 内容区，接收页面内边距。
 */
@Composable
public fun MaiScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    transparentShell: Boolean = false,
    content: @Composable (PaddingValues) -> Unit,
) {
    val scaffoldContent: @Composable () -> Unit = {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = topBar,
            bottomBar = bottomBar,
            containerColor = Color.Transparent,
            contentColor = MaiColor.content,
            contentWindowInsets = WindowInsets.safeDrawing.union(WindowInsets.ime),
            content = content,
        )
    }
    if (transparentShell) {
        Box(modifier = modifier.fillMaxSize()) {
            scaffoldContent()
        }
    } else {
        MaiSurface(
            kind = MaiSurfaceKind.Shell,
            modifier = modifier.fillMaxSize(),
        ) {
            scaffoldContent()
        }
    }
}

/**
 * 由应用外壳统一托管的常驻根顶栏高度（docs/ARCHITECTURE.md §10.2）。
 *
 * 非空时表示外层已经渲染登录页与首页共用的常驻顶栏，根页面省略自身重复顶栏并保留同等高度的顶部留白；
 * 为空时（例如预览或独立测试）页面自行渲染顶栏。
 */
public val LocalShellManagedTopBarHeight: ProvidableCompositionLocal<Dp?> = compositionLocalOf { null }

/**
 * 页面顶栏的前导槽（docs/ARCHITECTURE.md §10.2）。
 *
 * 连接流程根页面等没有返回按钮的页面用它把应用菜单入口放进同一个顶栏，页面因此只有一个顶栏：
 * [MaiTopBar] 在没有 [MaiTopBar.onBack] 时取这里的内容。外层没有提供时顶栏不显示前导图标。
 */
public val LocalMaiTopBarLeading: ProvidableCompositionLocal<(@Composable () -> Unit)?> = staticCompositionLocalOf { null }

/**
 * 页面顶栏的右侧操作槽（docs/ARCHITECTURE.md §10.2）。
 *
 * 未登录根页面用它承接外壳提供的通知中心入口（带未读徽标），进入二级页时外壳将其置空。
 */
public val LocalMaiTopBarTrailing: ProvidableCompositionLocal<(@Composable () -> Unit)?> = staticCompositionLocalOf { null }

/**
 * 顶部栏：标题、返回或前导图标与一至两个操作。
 *
 * 容器色、标题与图标颜色来自 token；底部画一条主题线宽的分隔线，不提供折叠行为。[onBack] 非空时
 * 显示返回按钮，否则显示 [leading]；两者只会出现一个，页面只有一个顶栏。
 *
 * @param title 标题，使用 heading 语义。
 * @param modifier 修饰符。
 * @param onBack 返回回调；为空时改看 [leading]。
 * @param backContentDescription 返回按钮的内容描述。
 * @param leading 没有返回按钮时放在同一位置的内容，默认取 [LocalMaiTopBarLeading]。
 * @param actions 右侧操作槽，放一至两个操作。
 * @param animateTitle 标题切换时是否播放纵向过渡动画。
 * @param titleSuffix 紧贴标题右侧的附加槽（例如条目计数与同步状态图标）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun MaiTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backContentDescription: String = stringResource(R.string.mai_action_back),
    leading: (@Composable () -> Unit)? = LocalMaiTopBarLeading.current,
    actions: @Composable RowScope.() -> Unit = {},
    animateTitle: Boolean = false,
    titleSuffix: (@Composable RowScope.() -> Unit)? = null,
) {
    val dividerWidth: Dp = LocalMaiThemeTokens.current.depth.lineWidth
    val dividerColor = MaiColor.divider
    val motionShort: Int = MaiMotion.short
    val shortEasing = MaiMotion.shortEasing
    val renderTitle: @Composable () -> Unit = {
        if (animateTitle) {
            AnimatedContent(
                targetState = title,
                transitionSpec = {
                    val origin = TransformOrigin(0f, 0.5f)
                    val enter =
                        fadeIn(tween(durationMillis = motionShort, easing = shortEasing)) +
                            slideInVertically(tween(durationMillis = motionShort, easing = shortEasing)) { height ->
                                height / 3
                            } +
                            scaleIn(
                                initialScale = 0.90f,
                                transformOrigin = origin,
                                animationSpec = tween(durationMillis = motionShort, easing = shortEasing),
                            )
                    val exit =
                        fadeOut(tween(durationMillis = motionShort, easing = shortEasing)) +
                            slideOutVertically(tween(durationMillis = motionShort, easing = shortEasing)) { height ->
                                -height / 3
                            } +
                            scaleOut(
                                targetScale = 0.90f,
                                transformOrigin = origin,
                                animationSpec = tween(durationMillis = motionShort, easing = shortEasing),
                            )
                    enter togetherWith exit
                },
                label = "maiTopBarTitle",
            ) { targetTitle ->
                TopBarTitleText(title = targetTitle)
            }
        } else {
            TopBarTitleText(title = title)
        }
    }
    TopAppBar(
        modifier =
            modifier.drawBehind {
                drawRect(
                    color = dividerColor,
                    topLeft = Offset(0f, size.height - dividerWidth.toPx()),
                    size = Size(size.width, dividerWidth.toPx()),
                )
            },
        title = {
            if (titleSuffix == null) {
                renderTitle()
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    Box(modifier = Modifier.weight(1f, fill = false)) {
                        renderTitle()
                    }
                    titleSuffix()
                }
            }
        },
        navigationIcon = {
            if (onBack != null) {
                MaiIconButton(
                    icon = MaiIcons.Navigation.back,
                    contentDescription = backContentDescription,
                    onClick = onBack,
                )
            } else if (leading != null) {
                leading()
            }
        },
        actions = actions,
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                titleContentColor = MaiColor.content,
                navigationIconContentColor = MaiColor.content,
                actionIconContentColor = MaiColor.content,
            ),
    )
}

@Composable
private fun TopBarTitleText(title: String) {
    Text(
        text = title,
        modifier = Modifier.semantics { heading() },
        style = MaiTypography.title,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@MaiPreviews
@Composable
private fun MaiScaffoldPreview() {
    MaiPreviewSurface {
        MaiScaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                MaiTopBar(
                    title = "实例概览",
                    onBack = {},
                    actions = {
                        MaiIconButton(icon = MaiIcons.Action.refresh, contentDescription = "刷新", onClick = {})
                    },
                )
            },
            content = { padding ->
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(MaiSpacing.page),
                ) {
                    MaiSection(title = "摘要") {
                        MaiText(text = "页面内容")
                    }
                }
            },
        )
    }
}
