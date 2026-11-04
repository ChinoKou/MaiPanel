package io.github.chinokou.maipanel.feature.connection.ui.setup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * 首次配置向导的 Route（docs/ARCHITECTURE.md §10.1、§11.1）。
 *
 * 从 ViewModel 取得状态；进入后台与离开页面时立即写入草稿。向导没有独立的 NavKey，由
 * `ConnectionGate` 在会话需要首次配置时显示。
 */
@Composable
internal fun SetupWizardRoute(viewModel: SetupWizardViewModel = hiltViewModel()) {
    val state: SetupWizardUiState by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.flushDraft() }
    DisposableEffect(viewModel) {
        onDispose { viewModel.flushDraft() }
    }
    SetupWizardScreen(
        state = state,
        callbacks =
            SetupWizardCallbacks(
                onTokenSubmit = viewModel::submitToken,
                onBotChange = viewModel::onBotFieldChange,
                onPersonalityChange = viewModel::onPersonalityFieldChange,
                onBotSave = viewModel::saveBot,
                onBotSkip = viewModel::skipBot,
                onModelsSave = viewModel::saveModels,
                onModelsSkip = viewModel::skipModels,
                onConfirmSavedNotApplied = viewModel::confirmSavedNotApplied,
                onTemplateSelect = viewModel::selectTemplate,
                onProviderNameChange = viewModel::onProviderNameChange,
                onBaseUrlChange = viewModel::onBaseUrlChange,
                onApiKeyChange = viewModel::onApiKeyChange,
                onPlannerChange = viewModel::onPlannerModelChange,
                onReplyerChange = viewModel::onReplyerModelChange,
                onFetchModels = viewModel::refreshModels,
                onRetry = viewModel::retry,
                onKeepDraft = viewModel::keepDraft,
                onDiscardDraft = viewModel::discardDraft,
                onConfirmDiff = viewModel::confirmDiff,
                onDismissDiff = viewModel::dismissDiff,
                onDismissFeedback = viewModel::dismissFeedback,
            ),
    )
}
