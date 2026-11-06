package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography

/**
 * 页面框架：机壳底色、顶部栏、底部操作区与内容区。
 *
 * 页面根是机壳承载面，点阵铺满整页；顶部栏与内容区透明，机壳纹理连续（docs/ARCHITECTURE.md
 * §11.4 第 2 条）。内容区内边距由 [Scaffold] 按系统栏的 `WindowInsets` 给出（§11.3 第 3 条）。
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
    content: @Composable (PaddingValues) -> Unit,
) {
    MaiSurface(
        kind = MaiSurfaceKind.Shell,
        modifier = modifier.fillMaxSize(),
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = topBar,
            bottomBar = bottomBar,
            containerColor = Color.Transparent,
            contentColor = MaiColor.content,
            contentWindowInsets = WindowInsets.safeDrawing,
            content = content,
        )
    }
}

/**
 * 顶部栏：标题、返回与一至两个操作。
 *
 * 容器色、标题与图标颜色来自 token；底部画一条主题线宽的分隔线，不提供折叠行为。
 *
 * @param title 标题，使用 heading 语义。
 * @param modifier 修饰符。
 * @param onBack 返回回调；为空时不显示返回按钮。
 * @param backContentDescription 返回按钮的内容描述。
 * @param actions 右侧操作槽，放一至两个操作。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun MaiTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backContentDescription: String = stringResource(R.string.mai_action_back),
    actions: @Composable RowScope.() -> Unit = {},
) {
    val dividerWidth: Dp = LocalMaiThemeTokens.current.depth.lineWidth
    val dividerColor = MaiColor.divider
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
            Text(
                text = title,
                modifier = Modifier.semantics { heading() },
                style = MaiTypography.title,
            )
        },
        navigationIcon = {
            if (onBack != null) {
                MaiIconButton(
                    icon = MaiIcons.Navigation.back,
                    contentDescription = backContentDescription,
                    onClick = onBack,
                )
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
