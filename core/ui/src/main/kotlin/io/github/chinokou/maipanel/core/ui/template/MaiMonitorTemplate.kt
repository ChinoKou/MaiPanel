package io.github.chinokou.maipanel.core.ui.template

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing

/**
 * 监控模板：顶部标题与返回、过滤器槽与内容区（docs/ARCHITECTURE.md §11.2）。
 *
 * 内容区由页面给出实时流、暂停与跟随、条目详情；模板只负责布局与返回。过滤器槽为空时不显示。
 *
 * @param title 页面标题。
 * @param modifier 修饰符。
 * @param onBack 返回回调；为空时不显示返回按钮，用于顶层页面。
 * @param filterBar 过滤器槽；为空时不显示。
 * @param content 内容区。
 */
@Composable
public fun MaiMonitorTemplate(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    filterBar: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val windowClass: MaiWindowClass = currentMaiWindowClass()
    MaiScaffold(
        modifier = modifier,
        topBar = { MaiTopBar(title = title, onBack = onBack) },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(top = windowClass.pageVerticalPadding),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            if (filterBar != null) {
                Box(modifier = Modifier.fillMaxWidth()) { filterBar() }
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) { content() }
        }
    }
}

@MaiPreviews
@Composable
private fun MaiMonitorTemplatePreview() {
    val options: List<MaiFilterOption> =
        listOf(
            MaiFilterOption(id = "all", label = "全部"),
            MaiFilterOption(id = "warning", label = "警告"),
        )
    MaiPreviewSurface {
        MaiMonitorTemplate(
            title = "实时日志",
            onBack = {},
            filterBar = {
                MaiFilterBar(options = options, selectedId = "all", onSelect = {})
            },
            content = {
                MaiText(
                    text = "日志条目在接入日志端点后显示在这里。",
                    modifier = Modifier.padding(horizontal = MaiSpacing.page),
                )
            },
        )
    }
}
