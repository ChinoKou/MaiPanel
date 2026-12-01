package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.LocalNavigationLeaveHost
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.NavigationLeaveEffect
import io.github.chinokou.maipanel.core.navigation.NavigationLeaveHost
import io.github.chinokou.maipanel.core.navigation.TopLevelNavigation
import io.github.chinokou.maipanel.core.navigation.apps.AppLaunchKeys
import io.github.chinokou.maipanel.core.navigation.apps.LocalAppLaunchArgs
import io.github.chinokou.maipanel.feature.apps.modelmanager.ModelManagerModule

/**
 * 模型管理的 Route（docs/ARCHITECTURE.md §11.1）。
 *
 * 未保存修改只在页面内存保留，离开、切换应用或宿主退入后台时由离场守卫确认放弃。
 *
 * @param onBack 顶部返回按钮回调；作为顶层页面挂载时为空。
 * @param viewModel 页面 ViewModel。
 */
@Composable
internal fun ModelConfigRoute(
    onBack: (() -> Unit)?,
    viewModel: ModelConfigViewModel = hiltViewModel(),
) {
    val state: ModelConfigUiState by viewModel.state.collectAsStateWithLifecycle()
    val launchArgs: Map<String, String> = LocalAppLaunchArgs.current
    val navigator: MaiNavigator = LocalMaiNavigator.current
    val leaveHost: NavigationLeaveHost? = LocalNavigationLeaveHost.current
    val hasPendingWork: Boolean =
        state.hasUnsavedChanges || state.hasPendingSubEditorDraft || state.saveCapsule == ModelSaveCapsule.Submitting
    val backgroundExitAction: () -> Unit = onBack ?: { leaveHost?.leaveBack() }

    var consumedLaunchKey: String? by rememberSaveable { mutableStateOf(null) }
    val launchTaskName: String? = launchArgs[AppLaunchKeys.TASK_NAME]?.takeIf { it.isNotBlank() }
    val launchToken: String? = launchArgs[AppLaunchKeys.LAUNCH_TOKEN]?.takeIf { it.isNotBlank() }
    LaunchedEffect(launchTaskName, launchToken) {
        val taskName: String = launchTaskName ?: return@LaunchedEffect
        val signature: String = "$taskName|${launchToken.orEmpty()}"
        if (consumedLaunchKey == signature) {
            return@LaunchedEffect
        }
        consumedLaunchKey = signature
        viewModel.focusTask(taskName)
        (navigator as? TopLevelNavigation)?.clearLaunchArgs(ModelManagerModule.APP_ID)
    }

    NavigationLeaveEffect(
        enabled = hasPendingWork,
        onRequestLeave = viewModel::requestExit,
    )

    ModelConfigScreen(
        state = state,
        callbacks =
            ModelConfigCallbacks(
                onBack =
                    if (leaveHost != null) {
                        onBack
                    } else {
                        onBack?.let { back -> { viewModel.requestExit(back) } }
                    },
                onBackground = { viewModel.requestBackgroundLossCheck(backgroundExitAction) },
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
