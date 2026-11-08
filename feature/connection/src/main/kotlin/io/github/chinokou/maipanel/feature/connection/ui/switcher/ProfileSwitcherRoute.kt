package io.github.chinokou.maipanel.feature.connection.ui.switcher

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkData

/**
 * 实例切换面板的 Route（docs/ARCHITECTURE.md §10.2）。
 *
 * 选择实例、添加实例与管理实例后都先关闭面板：面板本身是浮层条目，关闭后才进入下一个页面。
 *
 * @param onClose 关闭面板。
 * @param onAddProfile 关闭后进入实例编辑页。
 * @param onManageProfiles 关闭后进入实例列表。
 */
@Composable
internal fun ProfileSwitcherRoute(
    onClose: () -> Unit,
    onAddProfile: () -> Unit,
    onManageProfiles: () -> Unit,
    viewModel: ProfileSwitcherViewModel = hiltViewModel(),
) {
    val state: ProfileSwitcherUiState by viewModel.state.collectAsStateWithLifecycle()
    BenchmarkData(
        "instances",
        "profiles",
        state.loaded,
        mapOf(
            "itemCount" to state.items.size.toString(),
            "input" to "production-profile-store",
        ),
    )
    ProfileSwitcherScreen(
        state = state,
        onSelectProfile = { id: String ->
            viewModel.selectProfile(id)
            onClose()
        },
        onAddProfile = {
            onClose()
            onAddProfile()
        },
        onManageProfiles = {
            onClose()
            onManageProfiles()
        },
    )
}
