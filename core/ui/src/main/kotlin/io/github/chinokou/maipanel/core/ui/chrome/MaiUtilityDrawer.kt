package io.github.chinokou.maipanel.core.ui.chrome

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing

/**
 * 顶栏下方可展开的轻量工具与筛选抽屉。
 *
 * 用于承接高频但不必常驻顶栏的搜索输入、快捷操作按钮与次级筛选标签，通过平滑纵向展开动画与
 * 底部无刻槽分隔线同下方内容区衔接。
 *
 * @param expanded 是否展开。
 * @param modifier 修饰符（应用于外层动画容器）。
 * @param contentModifier 应用于展开后内部容器的修饰符（如测试标记，收起时不进入语义树）。
 * @param showBottomDivider 是否在底部绘制分隔线。
 * @param contentPadding 内容区留白。
 * @param contentSpacing 内容纵向间距。
 * @param content 抽屉内部控件。
 */
@Composable
public fun MaiUtilityDrawer(
    expanded: Boolean,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
    showBottomDivider: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
    contentSpacing: Dp = MaiSpacing.inline,
    content: @Composable ColumnScope.() -> Unit,
) {
    val enterDuration: Int = MaiMotion.medium
    val exitDuration: Int = MaiMotion.short
    AnimatedVisibility(
        visible = expanded,
        enter =
            expandVertically(
                animationSpec = tween(durationMillis = enterDuration),
                expandFrom = Alignment.Top,
            ) + fadeIn(animationSpec = tween(durationMillis = exitDuration)),
        exit =
            shrinkVertically(
                animationSpec = tween(durationMillis = exitDuration),
                shrinkTowards = Alignment.Top,
            ) + fadeOut(animationSpec = tween(durationMillis = exitDuration)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier =
                contentModifier
                    .fillMaxWidth()
                    .background(MaiColor.surface),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(contentSpacing),
                content = content,
            )
            if (showBottomDivider) {
                MaiDivider(engraved = false)
            }
        }
    }
}
