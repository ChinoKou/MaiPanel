package io.github.chinokou.maipanel.core.ui.template

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing

/**
 * 集合模板：筛选栏、列表与固定在底部的主要操作（docs/ARCHITECTURE.md §11.1、§11.2）。
 *
 * 筛选栏是列表的第一项，随内容滚动；列表为空时的显示由页面在 [items] 中给出。
 *
 * @param title 页面标题。
 * @param modifier 修饰符。
 * @param onBack 返回回调；为空时不显示返回按钮，用于没有上一页的状态说明页。
 * @param listState 列表的滚动状态；页面需要定位到某个分段时传入。
 * @param filterBar 筛选栏槽；为空时不显示。
 * @param primaryAction 主要操作槽；为空时不显示。
 * @param items 列表内容。
 */
@Composable
public fun MaiCollectionTemplate(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    filterBar: (@Composable () -> Unit)? = null,
    primaryAction: (@Composable () -> Unit)? = null,
    items: LazyListScope.() -> Unit,
) {
    val windowClass: MaiWindowClass = currentMaiWindowClass()
    val appendItems: LazyListScope.() -> Unit = items
    MaiScaffold(
        modifier = modifier,
        topBar = { MaiTopBar(title = title, onBack = onBack) },
        bottomBar = {
            if (primaryAction != null) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(MaiSpacing.page),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    primaryAction()
                }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            state = listState,
            contentPadding =
                PaddingValues(
                    top = windowClass.pageVerticalPadding,
                    bottom = MaiSpacing.page,
                ),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            if (filterBar != null) {
                item(key = "mai-collection-filter-bar") {
                    Box(modifier = Modifier.fillMaxWidth()) { filterBar() }
                }
            }
            this.appendItems()
        }
    }
}

@MaiPreviews
@Composable
private fun MaiCollectionTemplatePreview() {
    val options: List<MaiFilterOption> =
        listOf(
            MaiFilterOption(id = "all", label = "全部"),
            MaiFilterOption(id = "recent", label = "最近"),
        )
    MaiPreviewSurface {
        MaiCollectionTemplate(
            title = "记录",
            onBack = {},
            filterBar = {
                MaiFilterBar(options = options, selectedId = "all", onSelect = {})
            },
            primaryAction = { MaiButton(text = "新建记录", onClick = {}) },
            items = {
                items(3) { index ->
                    MaiListRow(title = "记录 ${index + 1}", subtitle = "说明文字", onClick = {})
                }
            },
        )
    }
}

@MaiPreviews
@Composable
private fun MaiCollectionTemplateEmptyPreview() {
    MaiPreviewSurface {
        MaiCollectionTemplate(
            title = "记录",
            items = {
                item {
                    MaiEmptyState(
                        title = "还没有记录",
                        description = "创建第一条记录后会显示在这里。",
                        actionLabel = "新建",
                        onAction = {},
                    )
                }
            },
        )
    }
}
