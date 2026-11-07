package io.github.chinokou.maipanel.feature.home.ui.cards

import androidx.compose.runtime.Composable
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkData
import io.github.chinokou.maipanel.core.ui.state.ContentState

/** 当前组合内的生产卡片声明自己的终止状态，轮询不会要求整个页面永久静止。 */
@Composable
internal fun HomeBenchmarkData(
    producerId: String,
    state: ContentState<*>,
    itemCount: Int,
) {
    val failed: Boolean = state is ContentState.Failed || (state is ContentState.Content && state.partialErrors.isNotEmpty())
    BenchmarkData(
        targetId = "home",
        producerId = producerId,
        ready = state != ContentState.Loading,
        metadata =
            mapOf(
                "state" to
                    when (state) {
                        ContentState.Loading -> "Loading"
                        ContentState.Empty -> "Empty"
                        is ContentState.Content -> if (failed) "PartialFailure" else "Content"
                        is ContentState.Failed -> "Failed"
                    },
                "itemCount" to itemCount.toString(),
                "scope" to "composed-card",
            ),
        failureReason = if (failed) "首页数据读取失败：$producerId" else null,
    )
}
