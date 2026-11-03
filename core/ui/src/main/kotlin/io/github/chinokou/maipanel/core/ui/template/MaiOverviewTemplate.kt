package io.github.chinokou.maipanel.core.ui.template

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing

/**
 * 概览模板：摘要、快捷操作与卡片（docs/ARCHITECTURE.md §11.2）。
 *
 * 卡片列数按窗口宽度：compact 单列，medium 两列，expanded 三列。
 *
 * @param title 页面标题。
 * @param modifier 修饰符。
 * @param summary 摘要槽。
 * @param actions 快捷操作槽。
 * @param cards 卡片槽。
 */
@Composable
public fun MaiOverviewTemplate(
    title: String,
    modifier: Modifier = Modifier,
    summary: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    cards: LazyGridScope.() -> Unit,
) {
    val windowClass: MaiWindowClass = currentMaiWindowClass()
    val columns: Int =
        when (windowClass.width) {
            MaiWidthClass.Compact -> 1
            MaiWidthClass.Medium -> 2
            MaiWidthClass.Expanded -> 3
        }
    MaiScaffold(
        modifier = modifier,
        topBar = { MaiTopBar(title = title) },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding =
                PaddingValues(
                    start = MaiSpacing.page,
                    end = MaiSpacing.page,
                    top = windowClass.pageVerticalPadding,
                    bottom = MaiSpacing.page,
                ),
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.card),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.card),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                    summary()
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                        content = actions,
                    )
                }
            }
            cards()
        }
    }
}

@MaiPreviews
@Composable
private fun MaiOverviewTemplatePreview() {
    MaiPreviewSurface {
        MaiOverviewTemplate(
            title = "概览",
            summary = { MaiText(text = "实例已连接，版本在支持范围内。") },
            actions = {
                MaiButton(text = "刷新", onClick = {})
                MaiButton(text = "切换实例", onClick = {}, style = MaiButtonStyle.Secondary)
            },
            cards = {
                items(3) { index ->
                    MaiCard(title = "卡片 ${index + 1}") {
                        MaiText(text = "卡片内容")
                    }
                }
            },
        )
    }
}
