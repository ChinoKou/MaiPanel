package io.github.chinokou.maipanel.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons

/**
 * 模块未装配或旧导航目标失配时显示的兜底占位页面（docs/ARCHITECTURE.md §10.2）。
 *
 * 当裁剪某个应用或 KSP 生成未就绪时，仍保持壳层完整可导航，绝不在 `entryProvider` 阶段抛出未注册异常。
 */
@Composable
internal fun UnavailableModuleScreen(
    moduleId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.unavailable_module_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.Center,
        ) {
            MaiEmptyState(
                title = stringResource(R.string.unavailable_module_title),
                description = stringResource(R.string.unavailable_module_summary, moduleId),
                actionLabel = stringResource(R.string.unavailable_module_back),
                onAction = onBack,
                icon = MaiIcons.BotSettings.debug,
            )
        }
    }
}
