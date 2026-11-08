package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor

/**
 * 下拉刷新容器（docs/ARCHITECTURE.md §11.4 第 6 条）。
 *
 * 内容必须是可滚动布局；下拉未到触发距离时松手回弹，到达后松手开始刷新并显示指示器。指示器的容器色与
 * 进度色取自设计令牌，两个主题共用同一入口。
 *
 * @param isRefreshing 是否正在刷新。
 * @param onRefresh 达到触发距离并松手时调用。
 * @param modifier 修饰符。
 * @param content 可滚动内容。
 */
@Composable
public fun MaiPullToRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val state: PullToRefreshState = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        state = state,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = state,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = MaiColor.surface,
                color = MaiColor.accent,
            )
        },
        content = content,
    )
}
