package io.github.chinokou.maipanel.feature.settings.ui.diagnostics

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiSection
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.ui.template.MaiCollectionTemplate
import io.github.chinokou.maipanel.feature.settings.R

/**
 * 开发者工具页（docs/ARCHITECTURE.md §11.2 的集合模板）。
 *
 * 只提供诊断与性能基准入口；报告本身在性能基准页面读取与导出。
 *
 * @param onBack 返回设置页。
 * @param onOpenBenchmarks 打开性能基准。
 */
@Composable
internal fun DeveloperToolsScreen(
    onBack: () -> Unit,
    onOpenBenchmarks: () -> Unit,
) {
    MaiCollectionTemplate(
        title = stringResource(R.string.settings_developer_tools),
        onBack = onBack,
        items = {
            item(key = "developer-tools-benchmarks") {
                MaiSection(
                    title = stringResource(R.string.settings_developer_tools_section),
                    titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
                ) {
                    MaiListRow(
                        title = stringResource(R.string.benchmark_title),
                        subtitle = stringResource(R.string.benchmark_entry_description),
                        leading = { MaiIcon(ref = MaiIcons.Domain.statistics, contentDescription = null) },
                        trailing = { MaiIcon(ref = MaiIcons.Navigation.expand, contentDescription = null) },
                        onClick = onOpenBenchmarks,
                        modifier = Modifier.testTag(DeveloperToolsTestTags.BENCHMARKS),
                    )
                }
            }
            item(key = "developer-tools-hint") {
                BenchmarkParagraph(text = stringResource(R.string.settings_developer_tools_hint))
            }
        },
    )
}

/** 开发者工具页面的界面测试标记（docs/ARCHITECTURE.md §11.10）。 */
internal object DeveloperToolsTestTags {
    /** 性能基准入口。 */
    const val BENCHMARKS: String = "settings-developer-tools-benchmarks"
}
