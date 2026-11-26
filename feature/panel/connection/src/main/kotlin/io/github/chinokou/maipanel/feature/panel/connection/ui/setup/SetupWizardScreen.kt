package io.github.chinokou.maipanel.feature.panel.connection.ui.setup

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.feature.panel.connection.R

/**
 * 首次配置向导占位页面（docs/ARCHITECTURE.md §10.1）。
 *
 * 顶栏保留应用菜单入口，便于在施工期间切换或管理实例。
 */
@Composable
internal fun SetupWizardScreen(modifier: Modifier = Modifier) {
    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(title = stringResource(R.string.connection_setup_placeholder_title))
        },
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.Center,
        ) {
            MaiEmptyState(
                title = stringResource(R.string.connection_setup_placeholder_title),
                description = stringResource(R.string.connection_setup_placeholder_body),
                icon = MaiIcons.Domain.connection,
            )
        }
    }
}

@MaiPreviews
@Composable
private fun SetupWizardPlaceholderPreview() {
    MaiPreviewSurface {
        SetupWizardScreen()
    }
}
