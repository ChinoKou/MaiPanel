package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.navigation.LocalNavigationLeaveHost
import io.github.chinokou.maipanel.core.navigation.NavigationLeaveEffect
import io.github.chinokou.maipanel.core.navigation.NavigationLeaveHost
import io.github.chinokou.maipanel.core.navigation.apps.AppLaunchKeys
import io.github.chinokou.maipanel.core.navigation.apps.ConsumeAppLaunchArgsEffect
import io.github.chinokou.maipanel.feature.apps.botsettings.BotSettingsModule
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.CapsuleState

/**
 * 麦麦设置的 Route（docs/ARCHITECTURE.md §11.1）。
 *
 * 从 ViewModel 取得状态；未保存修改只在内存中，离开或切换页面由离场守卫确认是否放弃。
 *
 * @param onBack 顶部返回按钮回调；作为顶层页面挂载时为空。
 * @param viewModel 页面 ViewModel。
 */
@Composable
internal fun BotSettingsRoute(
    onBack: (() -> Unit)?,
    viewModel: BotSettingsViewModel = hiltViewModel(),
) {
    val state: BotSettingsUiState by viewModel.state.collectAsStateWithLifecycle()
    val leaveHost: NavigationLeaveHost? = LocalNavigationLeaveHost.current
    val hasPendingWork: Boolean =
        state.scope?.hasDraft == true || state.scope?.capsule == CapsuleState.Submitting
    val backgroundExitAction: () -> Unit = onBack ?: { leaveHost?.leaveBack() }

    ConsumeAppLaunchArgsEffect(appId = BotSettingsModule.APP_ID) { launchArgs ->
        val tabId: String = launchArgs[AppLaunchKeys.TAB_ID]?.takeIf { it.isNotBlank() } ?: return@ConsumeAppLaunchArgsEffect
        viewModel.applyLaunchTarget(
            tabId = tabId,
            pageId = launchArgs[AppLaunchKeys.PAGE_ID]?.takeIf { it.isNotBlank() },
            blockId = launchArgs[AppLaunchKeys.BLOCK_ID]?.takeIf { it.isNotBlank() },
        )
    }

    NavigationLeaveEffect(
        enabled = hasPendingWork,
        onRequestLeave = viewModel::requestExit,
    )

    BotSettingsScreen(
        state = state,
        callbacks =
            BotSettingsCallbacks(
                onBack =
                    if (leaveHost != null) {
                        onBack
                    } else {
                        onBack?.let { back -> { viewModel.requestExit(back) } }
                    },
                onOpenDrawer = viewModel::openDrawer,
                onCloseDrawer = viewModel::closeDrawer,
                onToggleGroup = viewModel::toggleGroup,
                onToggleTab = viewModel::toggleTab,
                onSelectTab = viewModel::selectTab,
                onSelectOverview = viewModel::selectOverview,
                onSelectOverviewTab = viewModel::selectOverviewTab,
                onSelectOverviewTarget = viewModel::selectOverviewTarget,
                onSelectPage = viewModel::selectPage,
                onToggleExpanded = viewModel::toggleExpanded,
                onToggleAdvanced = viewModel::toggleAdvanced,
                onConfirmLoss = viewModel::confirmLoss,
                onCancelLoss = viewModel::cancelLoss,
                onBackground = { viewModel.requestBackgroundLossCheck(backgroundExitAction) },
                onRetryLoad = viewModel::retryLoad,
                onSave = viewModel::save,
                onStatusClick = viewModel::handleStatusClick,
                onRefresh = viewModel::refresh,
                onChange = viewModel::updateField,
                onConfirmDiff = viewModel::confirmPendingSave,
                onDismissDiff = viewModel::dismissPendingSave,
                onDismissFeedback = viewModel::dismissFeedback,
                onSourceTextChange = viewModel::updateSourceText,
                onSelectSharedKind = viewModel::selectSharedKind,
                onSharedSearch = viewModel::updateSharedSearch,
                onOpenAddTarget = viewModel::openAddTarget,
                onCloseAddTarget = viewModel::closeAddTarget,
                onAddTarget = viewModel::addTarget,
                onRemoveTarget = viewModel::removeTarget,
                onAddGroup = viewModel::addGroup,
                onRemoveGroup = viewModel::removeGroup,
            ),
    )
}
