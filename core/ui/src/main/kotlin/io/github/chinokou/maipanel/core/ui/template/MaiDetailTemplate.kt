package io.github.chinokou.maipanel.core.ui.template

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiSection
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing

/**
 * 详情模板：对象摘要、分组内容与固定在底部的主要操作（docs/ARCHITECTURE.md §11.2）。
 *
 * @param title 页面标题。
 * @param onBack 返回回调；为空时不显示返回按钮，用于没有上一页的状态说明页。
 * @param modifier 修饰符。
 * @param summary 对象摘要槽。
 * @param primaryAction 主要操作槽；为空时不显示。
 * @param sections 分组内容。
 */
@Composable
public fun MaiDetailTemplate(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    summary: @Composable () -> Unit = {},
    primaryAction: (@Composable () -> Unit)? = null,
    sections: LazyListScope.() -> Unit,
) {
    val windowClass: MaiWindowClass = currentMaiWindowClass()
    val appendSections: LazyListScope.() -> Unit = sections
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
            contentPadding =
                PaddingValues(
                    top = windowClass.pageVerticalPadding,
                    bottom = MaiSpacing.page,
                ),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.section),
        ) {
            item(key = "mai-detail-summary") {
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page)) {
                    summary()
                }
            }
            this.appendSections()
        }
    }
}

@MaiPreviews
@Composable
private fun MaiDetailTemplatePreview() {
    MaiPreviewSurface {
        MaiDetailTemplate(
            title = "记录详情",
            onBack = {},
            summary = { MaiText(text = "记录摘要：创建于今天，来源为本地。") },
            primaryAction = { MaiButton(text = "删除记录", onClick = {}) },
            sections = {
                item {
                    MaiSection(title = "基本属性") {
                        MaiListRow(title = "标识", subtitle = "record-1")
                        MaiListRow(title = "状态", subtitle = "可用")
                    }
                }
            },
        )
    }
}
