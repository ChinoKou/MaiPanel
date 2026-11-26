package io.github.chinokou.maipanel.feature.panel.connection.ui.switcher

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * 实例切换面板的 Route（docs/ARCHITECTURE.md §10.2）。
 *
 * 选择实例与管理实例后都先关闭面板：面板本身是浮层条目，关闭后才进入下一个页面。
 *
 * @param onClose 关闭面板。
 * @param onManageProfiles 关闭后进入实例列表。
 */
@Composable
internal fun ProfileSwitcherRoute(
    onClose: () -> Unit,
    onManageProfiles: () -> Unit,
    viewModel: ProfileSwitcherViewModel = hiltViewModel(),
) {
    val state: ProfileSwitcherUiState by viewModel.state.collectAsStateWithLifecycle()
    ProfileSwitcherScreen(
        state = state,
        onSelectProfile = { id: String ->
            viewModel.selectProfile(id)
            onClose()
        },
        onManageProfiles = {
            onClose()
            onManageProfiles()
        },
    )
}
