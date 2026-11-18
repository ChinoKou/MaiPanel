package io.github.chinokou.maipanel.feature.config.ui.model

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * 模型管理的 Route（docs/ARCHITECTURE.md §11.1）。
 *
 * 未保存修改只在页面内存保留，离开页面或进入后台时由页面弹出放弃确认。
 *
 * @param onBack 返回首页。
 * @param viewModel 页面 ViewModel。
 */
@Composable
internal fun ModelConfigRoute(
    onBack: () -> Unit,
    viewModel: ModelConfigViewModel = hiltViewModel(),
) {
    val state: ModelConfigUiState by viewModel.state.collectAsStateWithLifecycle()
    ModelConfigScreen(
        state = state,
        callbacks =
            ModelConfigCallbacks(
                onBack = { viewModel.requestExit(onBack) },
                onBackground = { viewModel.requestBackgroundLossCheck(onBack) },
                onSave = viewModel::save,
                onCapsuleStatusClick = viewModel::handleCapsuleStatusClick,
                onDiscardDraftChanges = viewModel::discardDraftChanges,
                onDismissUnsavedSummary = viewModel::dismissUnsavedSummary,
                onDismissSaveErrorDetail = viewModel::dismissSaveErrorDetail,
                onConfirmLoss = viewModel::confirmLoss,
                onCancelLoss = viewModel::cancelLoss,
                onOpenLibrary = viewModel::openLibrary,
                onCloseLibrary = viewModel::closeLibrary,
                onToggleProvider = viewModel::toggleProviderExpanded,
                onToggleInvalidProviderModels = viewModel::toggleInvalidProviderModelsExpanded,
                onToggleWebSection = viewModel::toggleWebSectionExpanded,
                onOpenProvider = viewModel::openProviderEditor,
                onTestProvider = viewModel::testConnectionByName,
                onDeleteProvider = { name -> viewModel.requestDelete(PendingDeleteUi.Provider(name)) },
                onProviderFieldChange = viewModel::updateProviderField,
                onApplyProviderTemplate = viewModel::applyProviderTemplate,
                onTestConnection = viewModel::testProviderConnection,
                onSaveProvider = viewModel::saveProvider,
                onCloseProvider = viewModel::closeProviderEditor,
                onOpenModel = viewModel::openModelEditor,
                onModelFieldChange = viewModel::updateModelField,
                onPullModels = viewModel::pullModels,
                onSelectPulledModel = viewModel::selectPulledModel,
                onSaveModel = viewModel::saveModel,
                onCloseModel = viewModel::closeModelEditor,
                onTestModel = viewModel::testModel,
                onOpenModelTestDetail = viewModel::openModelTestDetail,
                onCloseModelTestDetail = viewModel::closeModelTestDetail,
                onDeleteModel = { name -> viewModel.requestDelete(PendingDeleteUi.Model(name)) },
                onSearch = viewModel::updateModelSearch,
                onTypeFilter = viewModel::updateModelTypeFilter,
                onClearFilters = viewModel::clearModelFilters,
                onBatchDelete = viewModel::requestBatchDelete,
                onConfirmBatchDelete = viewModel::confirmBatchDelete,
                onDismissBatchDelete = viewModel::dismissBatchDelete,
                onOpenWebService = viewModel::openWebEditor,
                onOpenWebPreviewEditor = viewModel::openWebPreviewEditor,
                onWebPreviewCharsChange = viewModel::updateWebPreviewCharsInput,
                onSaveWebPreviewChars = viewModel::saveWebPreviewChars,
                onCloseWebPreviewEditor = viewModel::closeWebPreviewEditor,
                onDeleteWebService = { name -> viewModel.requestDelete(PendingDeleteUi.WebService(name)) },
                onWebFieldChange = viewModel::updateWebEditor,
                onWebApiKeyChange = viewModel::updateWebApiKey,
                onSaveWebService = viewModel::saveWebService,
                onCloseWebService = viewModel::closeWebEditor,
                onOpenTaskInfo = viewModel::openTaskInfo,
                onCloseTaskInfo = viewModel::closeTaskInfo,
                onOpenTaskParams = viewModel::openTaskParamEditor,
                onTaskStrategyChange = viewModel::updateTaskParamStrategy,
                onTaskTemperatureChange = viewModel::updateTaskParamTemperature,
                onTaskMaxTokensChange = viewModel::updateTaskParamMaxTokens,
                onTaskHardTimeoutChange = viewModel::updateTaskParamHardTimeout,
                onSaveTaskParams = viewModel::saveTaskParams,
                onCloseTaskParams = viewModel::closeTaskParamEditor,
                onOpenTaskModelPicker = viewModel::openTaskModelPicker,
                onCloseTaskModelPicker = viewModel::closeTaskModelPicker,
                onToggleTaskModel = viewModel::toggleTaskModelSelection,
                onRemoveTaskModel = viewModel::removeTaskModel,
                onRemoveTaskModels = viewModel::removeTaskModels,
                onReorderTaskModels = viewModel::reorderTaskModels,
                onCleanInvalid = viewModel::cleanInvalidReferences,
                onOpenVersionHub = viewModel::openVersionHub,
                onCloseVersionHub = viewModel::closeVersionHub,
                onVersionCreateLabelChange = viewModel::updateVersionCreateLabel,
                onCreateVersion = viewModel::createVersionFromHub,
                onOpenVersionDialog = viewModel::openVersionDialog,
                onVersionLabelChange = viewModel::updateVersionLabel,
                onToggleArchiveCurrent = viewModel::toggleArchiveCurrent,
                onSubmitVersionDialog = viewModel::submitVersionDialog,
                onDismissVersionDialog = viewModel::dismissVersionDialog,
                onConfirmDelete = viewModel::confirmDelete,
                onDismissDelete = viewModel::dismissDelete,
                onDismissViolation = viewModel::dismissViolation,
                onRefresh = viewModel::refresh,
                onDismissFeedback = viewModel::dismissFeedback,
            ),
    )
}
