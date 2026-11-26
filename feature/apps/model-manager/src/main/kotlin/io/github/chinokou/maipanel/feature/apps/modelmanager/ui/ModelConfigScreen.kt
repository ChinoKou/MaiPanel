package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import android.content.res.Resources
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.layout.SIDE_PANEL_MIN_WIDTH_DP
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiConfirmPanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialog
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiFieldLabelPlacement
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiPullToRefresh
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusDot
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.safe.MaiRiskLevel
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.navigation.AppBackgroundEffect
import io.github.chinokou.maipanel.core.navigation.LocalNavigationLeaveHost
import io.github.chinokou.maipanel.core.ui.editor.ConfigCapsuleStatus
import io.github.chinokou.maipanel.core.ui.editor.ConfigSaveCapsule
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.core.ui.state.MaiSubmitFeedback
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.core.ui.state.summaryTitle
import io.github.chinokou.maipanel.feature.apps.modelmanager.ConfigTestTags
import io.github.chinokou.maipanel.feature.apps.modelmanager.R
import kotlinx.coroutines.isActive
import kotlinx.serialization.json.JsonElement
import io.github.chinokou.maipanel.core.ui.R as EditorR

/** 模型管理页的回调。 */
internal data class ModelConfigCallbacks(
    val onBack: (() -> Unit)?,
    val onBackground: () -> Unit,
    val onSave: () -> Unit,
    val onCapsuleStatusClick: () -> Unit,
    val onDiscardDraftChanges: () -> Unit,
    val onDismissUnsavedSummary: () -> Unit,
    val onDismissSaveErrorDetail: () -> Unit,
    val onConfirmLoss: () -> Unit,
    val onCancelLoss: () -> Unit,
    val onOpenLibrary: (ModelLibrarySection, String?, Boolean) -> Unit,
    val onCloseLibrary: () -> Unit,
    val onToggleProvider: (String) -> Unit,
    val onToggleInvalidProviderModels: () -> Unit,
    val onToggleWebSection: () -> Unit,
    val onOpenProvider: (String?) -> Unit,
    val onTestProvider: (String) -> Unit,
    val onDeleteProvider: (String) -> Unit,
    val onProviderFieldChange: (FieldPath, JsonElement) -> Unit,
    val onApplyProviderTemplate: (String) -> Unit,
    val onTestConnection: () -> Unit,
    val onSaveProvider: () -> Unit,
    val onCloseProvider: () -> Unit,
    val onOpenModel: (String?, String?) -> Unit,
    val onModelFieldChange: (FieldPath, JsonElement) -> Unit,
    val onPullModels: () -> Unit,
    val onSelectPulledModel: (String) -> Unit,
    val onSaveModel: () -> Unit,
    val onCloseModel: () -> Unit,
    val onTestModel: (String) -> Unit,
    val onOpenModelTestDetail: (String) -> Unit,
    val onCloseModelTestDetail: () -> Unit,
    val onDeleteModel: (String) -> Unit,
    val onSearch: (String) -> Unit,
    val onTypeFilter: (String?) -> Unit,
    val onClearFilters: () -> Unit,
    val onBatchDelete: (Set<String>) -> Unit,
    val onConfirmBatchDelete: () -> Unit,
    val onDismissBatchDelete: () -> Unit,
    val onOpenWebService: (String?) -> Unit,
    val onOpenWebPreviewEditor: () -> Unit,
    val onWebPreviewCharsChange: (String) -> Unit,
    val onSaveWebPreviewChars: () -> Unit,
    val onCloseWebPreviewEditor: () -> Unit,
    val onDeleteWebService: (String) -> Unit,
    val onWebFieldChange: (WebEditorField, String) -> Unit,
    val onWebApiKeyChange: (String) -> Unit,
    val onSaveWebService: () -> Unit,
    val onCloseWebService: () -> Unit,
    val onOpenTaskInfo: (String) -> Unit,
    val onCloseTaskInfo: () -> Unit,
    val onOpenTaskParams: (String) -> Unit,
    val onTaskStrategyChange: (String) -> Unit,
    val onTaskTemperatureChange: (Float) -> Unit,
    val onTaskMaxTokensChange: (String) -> Unit,
    val onTaskHardTimeoutChange: (String) -> Unit,
    val onSaveTaskParams: () -> Unit,
    val onCloseTaskParams: () -> Unit,
    val onOpenTaskModelPicker: (String) -> Unit,
    val onCloseTaskModelPicker: () -> Unit,
    val onToggleTaskModel: (String, String) -> Unit,
    val onRemoveTaskModel: (String, String) -> Unit,
    val onRemoveTaskModels: (Set<TaskModelSelectionKey>) -> Unit,
    val onReorderTaskModels: (String, List<String>) -> Unit,
    val onCleanInvalid: () -> Unit,
    val onOpenVersionHub: () -> Unit,
    val onCloseVersionHub: () -> Unit,
    val onVersionCreateLabelChange: (String) -> Unit,
    val onCreateVersion: () -> Unit,
    val onOpenVersionDialog: (VersionDialogType, String?) -> Unit,
    val onVersionLabelChange: (String) -> Unit,
    val onToggleArchiveCurrent: (Boolean) -> Unit,
    val onSubmitVersionDialog: () -> Unit,
    val onDismissVersionDialog: () -> Unit,
    val onConfirmDelete: () -> Unit,
    val onDismissDelete: () -> Unit,
    val onDismissViolation: () -> Unit,
    val onRefresh: () -> Unit,
    val onDismissFeedback: () -> Unit,
)

/**
 * 模型管理模块主容器（docs/ARCHITECTURE.md §11.2）。
 *
 * 在单一导航入口内承载概览与任务页、厂商与模型管理页及全屏提供商/模型编辑二级页，
 * 顶栏常驻保存状态胶囊支持点击统一保存与长按配置副本；联网服务与任务详情使用页内浮层。
 */
@Composable
internal fun ModelConfigScreen(
    state: ModelConfigUiState,
    callbacks: ModelConfigCallbacks,
) {
    val resources: Resources = LocalResources.current
    var selection: Set<String> by rememberSaveable { mutableStateOf(emptySet()) }
    var pullingRefresh: Boolean by rememberSaveable { mutableStateOf(false) }
    var overviewTasksSticky: Boolean by remember { mutableStateOf(false) }
    val refreshRotation = remember { Animatable(0f) }
    val wide: Boolean = LocalConfiguration.current.screenWidthDp >= SIDE_PANEL_MIN_WIDTH_DP

    LaunchedEffect(state.page) {
        if (state.page != ModelConfigPage.Overview) {
            overviewTasksSticky = false
        }
    }

    LaunchedEffect(state.content, state.refreshing) {
        if (state.content !is ContentState.Loading && !state.refreshing) {
            pullingRefresh = false
        }
    }

    LaunchedEffect(state.refreshing) {
        if (state.refreshing) {
            while (isActive) {
                refreshRotation.animateTo(
                    targetValue = refreshRotation.value + REFRESH_DEGREES,
                    animationSpec = tween(durationMillis = REFRESH_ANIM_MILLIS, easing = LinearEasing),
                )
            }
        } else {
            val current: Float = refreshRotation.value
            val remainder: Float = current % REFRESH_DEGREES
            if (remainder > 0f) {
                refreshRotation.animateTo(
                    targetValue = current + (REFRESH_DEGREES - remainder),
                    animationSpec = tween(durationMillis = REFRESH_SETTLE_MILLIS, easing = FastOutSlowInEasing),
                )
            }
            refreshRotation.snapTo(0f)
        }
    }

    // 宿主应用进入后台时检查未保存草稿，不随页内切页触发。
    AppBackgroundEffect {
        callbacks.onBackground()
    }

    val activeProviderEditor: ProviderEditorUiState? = state.providerEditor
    val activeModelEditor: ModelEditorUiState? = state.modelEditor
    val hasEditorSubPage: Boolean = activeProviderEditor != null || activeModelEditor != null
    val hasOverlayOpen: Boolean =
        state.webEditor != null ||
            state.webPreviewEditor != null ||
            state.taskInfo != null ||
            state.taskParamEditor != null ||
            state.taskModelPicker != null ||
            state.versionDialog != null ||
            state.versionHubOpen ||
            state.unsavedSummaryOpen ||
            state.saveErrorDetail != null ||
            state.confirmLossAction != null ||
            state.pendingDelete != null ||
            state.pendingBatchDelete.isNotEmpty() ||
            state.selectedModelTestName != null

    val hasLeaveHost: Boolean = LocalNavigationLeaveHost.current != null

    BackHandler(enabled = state.confirmLossAction != null) {
        callbacks.onCancelLoss()
    }

    BackHandler(enabled = !hasEditorSubPage && state.page == ModelConfigPage.Library && !hasOverlayOpen) {
        callbacks.onCloseLibrary()
    }

    BackHandler(
        enabled =
            !hasLeaveHost && callbacks.onBack != null && !hasEditorSubPage && state.page == ModelConfigPage.Overview && !hasOverlayOpen,
    ) {
        callbacks.onBack?.invoke()
    }

    state.confirmLossAction?.let { action ->
        MaiDialog(
            title = stringResource(EditorR.string.mai_editor_discard_confirm_title),
            text =
                stringResource(
                    when (action) {
                        ModelLossAction.Exit -> EditorR.string.mai_editor_discard_confirm_message
                        ModelLossAction.Refresh -> R.string.config_model_discard_refresh_message
                    },
                ),
            confirmLabel = stringResource(EditorR.string.mai_editor_discard_confirm_button),
            dismissLabel = stringResource(EditorR.string.mai_editor_continue_editing),
            onConfirm = callbacks.onConfirmLoss,
            onDismiss = callbacks.onCancelLoss,
        )
    }

    io.github.chinokou.maipanel.core.navigation.MaiPageHost(
        targetState = state,
        label = "modelManager",
        keyOf = { page ->
            when {
                page.providerEditor != null -> "provider:${page.providerEditor.originalName}"
                page.modelEditor != null -> "model:${page.modelEditor.originalName}"
                else -> page.page.name
            }
        },
    ) { visible ->
        val providerEditor = visible.providerEditor
        val modelEditor = visible.modelEditor
        if (providerEditor != null) {
            ProviderEditorPage(
                editor = providerEditor,
                wide = wide,
                callbacks =
                    ProviderEditorCallbacks(
                        onChange = callbacks.onProviderFieldChange,
                        onApplyTemplate = callbacks.onApplyProviderTemplate,
                        onTestConnection = callbacks.onTestConnection,
                        onSave = callbacks.onSaveProvider,
                        onDismiss = callbacks.onCloseProvider,
                        onDismissFeedback = callbacks.onDismissFeedback,
                    ),
                backGuardEnabled = state.confirmLossAction == null,
            )
            return@MaiPageHost
        }

        if (modelEditor != null) {
            ModelEditorPage(
                editor = modelEditor,
                wide = wide,
                callbacks =
                    ModelEditorCallbacks(
                        onChange = callbacks.onModelFieldChange,
                        onPullModels = callbacks.onPullModels,
                        onSelectPulledModel = callbacks.onSelectPulledModel,
                        onSave = callbacks.onSaveModel,
                        onDismiss = callbacks.onCloseModel,
                        onDismissFeedback = callbacks.onDismissFeedback,
                    ),
                backGuardEnabled = state.confirmLossAction == null,
            )
            return@MaiPageHost
        }

        val libraryCallbacks: ModelLibraryCallbacks =
            remember(callbacks) {
                ModelLibraryCallbacks(
                    onToggleProvider = callbacks.onToggleProvider,
                    onToggleInvalidProviderModels = callbacks.onToggleInvalidProviderModels,
                    onToggleWebSection = callbacks.onToggleWebSection,
                    onOpenProvider = callbacks.onOpenProvider,
                    onTestProvider = callbacks.onTestProvider,
                    onDeleteProvider = callbacks.onDeleteProvider,
                    onOpenWebService = callbacks.onOpenWebService,
                    onOpenWebPreviewEditor = callbacks.onOpenWebPreviewEditor,
                    onDeleteWebService = callbacks.onDeleteWebService,
                    onOpenModel = callbacks.onOpenModel,
                    onTestModel = callbacks.onTestModel,
                    onOpenModelTestDetail = callbacks.onOpenModelTestDetail,
                    onDeleteModel = callbacks.onDeleteModel,
                    onSearch = callbacks.onSearch,
                    onTypeFilter = callbacks.onTypeFilter,
                    onClearFilters = callbacks.onClearFilters,
                    onBatchDelete = callbacks.onBatchDelete,
                )
            }

        MaiScaffold(
            topBar = {
                MaiTopBar(
                    title =
                        stringResource(
                            when {
                                state.page == ModelConfigPage.Library -> R.string.config_model_library_title
                                overviewTasksSticky -> R.string.config_model_tasks
                                else -> R.string.config_model_title
                            },
                        ),
                    animateTitle = state.page == ModelConfigPage.Overview,
                    onBack =
                        if (state.page == ModelConfigPage.Library) {
                            callbacks.onCloseLibrary
                        } else {
                            callbacks.onBack
                        },
                    actions = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                        ) {
                            if (state.content is ContentState.Content) {
                                ConfigSaveCapsule(
                                    status = state.saveCapsule.toCapsuleStatus(resources),
                                    onStatusClick = callbacks.onCapsuleStatusClick,
                                    onSaveClick = callbacks.onSave,
                                    onLongClick = callbacks.onOpenVersionHub,
                                    modifier = Modifier.testTag(ConfigTestTags.MODEL_SAVE_CAPSULE),
                                )
                            }
                            MaiIconButton(
                                icon = MaiIcons.Action.refresh,
                                contentDescription = stringResource(R.string.config_model_refresh),
                                enabled = !state.refreshing,
                                onClick = callbacks.onRefresh,
                                modifier = Modifier.graphicsLayer { rotationZ = refreshRotation.value % REFRESH_DEGREES },
                            )
                        }
                    },
                )
            },
        ) { padding ->
            Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                FeedbackArea(state = state, callbacks = callbacks)
                state.violation?.let { violation ->
                    MaiBanner(
                        title = violationText(violation),
                        status = MaiStatus.Danger,
                        actionLabel = stringResource(R.string.config_model_dismiss),
                        onAction = callbacks.onDismissViolation,
                        modifier = Modifier.padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline / 2),
                    )
                }
                MaiStateContainer(
                    state = state.content,
                    onRetry = callbacks.onRefresh,
                    modifier = Modifier.fillMaxSize(),
                    empty = { MaiText(text = stringResource(R.string.config_model_empty)) },
                ) {
                    MaiPullToRefresh(
                        isRefreshing = pullingRefresh,
                        onRefresh = {
                            if (!state.hasUnsavedChanges) {
                                pullingRefresh = true
                            }
                            callbacks.onRefresh()
                        },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        when (visible.page) {
                            ModelConfigPage.Overview -> {
                                ModelOverviewView(
                                    state = visible,
                                    wide = wide,
                                    onOpenLibrary = callbacks.onOpenLibrary,
                                    onOpenTaskInfo = callbacks.onOpenTaskInfo,
                                    onOpenTaskParams = callbacks.onOpenTaskParams,
                                    onOpenTaskModelPicker = callbacks.onOpenTaskModelPicker,
                                    onRemoveTaskModel = callbacks.onRemoveTaskModel,
                                    onRemoveTaskModels = callbacks.onRemoveTaskModels,
                                    onReorderTaskModels = callbacks.onReorderTaskModels,
                                    onCleanInvalid = callbacks.onCleanInvalid,
                                    onOpenVersionHub = callbacks.onOpenVersionHub,
                                    onTaskStickyChanged = { sticky -> overviewTasksSticky = sticky },
                                )
                            }

                            ModelConfigPage.Library -> {
                                ModelLibraryView(
                                    state = visible,
                                    wide = wide,
                                    selection = selection,
                                    onSelectionChange = { selection = it },
                                    callbacks = libraryCallbacks,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    state.webEditor?.let { editor ->
        WebSearchEditorSheet(
            editor = editor,
            callbacks =
                WebSearchEditorCallbacks(
                    onFieldChange = callbacks.onWebFieldChange,
                    onApiKeyChange = callbacks.onWebApiKeyChange,
                    onSave = callbacks.onSaveWebService,
                    onDismiss = callbacks.onCloseWebService,
                    onDismissFeedback = callbacks.onDismissFeedback,
                ),
        )
    }

    state.webPreviewEditor?.let { previewEditor ->
        WebPreviewCharsDialog(
            editor = previewEditor,
            onValueChange = callbacks.onWebPreviewCharsChange,
            onSave = callbacks.onSaveWebPreviewChars,
            onDismiss = callbacks.onCloseWebPreviewEditor,
        )
    }

    state.taskInfo?.let { info ->
        TaskInfoDialog(
            info = info,
            onDismiss = callbacks.onCloseTaskInfo,
        )
    }

    state.taskParamEditor?.let { editor ->
        TaskParamSheet(
            editor = editor,
            callbacks =
                TaskParamEditorCallbacks(
                    onStrategyChange = callbacks.onTaskStrategyChange,
                    onTemperatureChange = callbacks.onTaskTemperatureChange,
                    onMaxTokensChange = callbacks.onTaskMaxTokensChange,
                    onHardTimeoutChange = callbacks.onTaskHardTimeoutChange,
                    onSave = callbacks.onSaveTaskParams,
                    onDismiss = callbacks.onCloseTaskParams,
                    onDismissFeedback = callbacks.onDismissFeedback,
                ),
        )
    }

    state.taskModelPicker?.let { picker ->
        TaskModelPickerDialog(
            picker = picker,
            state = state,
            onToggleTarget = callbacks.onToggleTaskModel,
            onDismiss = callbacks.onCloseTaskModelPicker,
        )
    }

    state.selectedModelTestName?.let { modelName ->
        val testState: ModelTestUiState? = state.modelTests[modelName]
        if (testState != null) {
            ModelTestDetailDialog(
                modelName = modelName,
                testState = testState,
                onDismiss = callbacks.onCloseModelTestDetail,
            )
        }
    }

    if (state.unsavedSummaryOpen) {
        UnsavedSummaryDialog(
            areas = state.unsavedAreas,
            onSave = callbacks.onSave,
            onDiscard = callbacks.onDiscardDraftChanges,
            onDismiss = callbacks.onDismissUnsavedSummary,
        )
    }

    state.saveErrorDetail?.let { error ->
        SaveFailedDetailDialog(
            error = error,
            onRetry = callbacks.onSave,
            onDismiss = callbacks.onDismissSaveErrorDetail,
        )
    }

    if (state.versionHubOpen && state.versionDialog == null) {
        VersionHubDialog(
            state = state,
            onCreateLabelChange = callbacks.onVersionCreateLabelChange,
            onCreateVersion = callbacks.onCreateVersion,
            onActivateVersion = { id -> callbacks.onOpenVersionDialog(VersionDialogType.Activate, id) },
            onRenameVersion = { id -> callbacks.onOpenVersionDialog(VersionDialogType.Rename, id) },
            onDeleteVersion = { id -> callbacks.onOpenVersionDialog(VersionDialogType.Delete, id) },
            onDismiss = callbacks.onCloseVersionHub,
        )
    }

    state.versionDialog?.let { dialog ->
        VersionActionDialog(
            dialog = dialog,
            onLabelChange = callbacks.onVersionLabelChange,
            onToggleArchiveCurrent = callbacks.onToggleArchiveCurrent,
            onSubmit = callbacks.onSubmitVersionDialog,
            onDismiss = callbacks.onDismissVersionDialog,
        )
    }

    state.pendingDelete?.let { target ->
        if (target is PendingDeleteUi.Provider) {
            ProviderDeleteConfirmDialog(
                target = target,
                onConfirm = {
                    if (target.affectedModels.isNotEmpty()) {
                        selection = selection - target.affectedModels.toSet()
                    }
                    callbacks.onConfirmDelete()
                },
                onDismiss = callbacks.onDismissDelete,
            )
        } else {
            val summary: String =
                when (target) {
                    is PendingDeleteUi.Model -> stringResource(R.string.config_model_delete_model_confirm, target.name)
                    is PendingDeleteUi.WebService -> stringResource(R.string.config_model_delete_web_confirm, target.name)
                }
            MaiConfirmPanel(
                riskLevel = MaiRiskLevel.Irreversible,
                title = stringResource(R.string.config_model_delete),
                summary = summary,
                confirmLabel = stringResource(R.string.config_model_delete),
                onConfirm = {
                    if (target is PendingDeleteUi.Model) {
                        selection = selection - target.name
                    }
                    callbacks.onConfirmDelete()
                },
                onDismiss = callbacks.onDismissDelete,
            )
        }
    }

    if (state.pendingBatchDelete.isNotEmpty()) {
        MaiConfirmPanel(
            riskLevel = MaiRiskLevel.Destructive,
            title = stringResource(R.string.config_model_batch_delete, state.pendingBatchDelete.size),
            summary = stringResource(R.string.config_model_batch_delete_confirm, state.pendingBatchDelete.size),
            confirmLabel = stringResource(R.string.config_model_delete),
            onConfirm = {
                selection = selection - state.pendingBatchDelete
                callbacks.onConfirmBatchDelete()
            },
            onDismiss = callbacks.onDismissBatchDelete,
        )
    }
}

@Composable
private fun FeedbackArea(
    state: ModelConfigUiState,
    callbacks: ModelConfigCallbacks,
) {
    state.feedback?.let { feedback ->
        val text: String =
            when (feedback) {
                is ModelConfigFeedback.SavedNotApplied -> {
                    stringResource(R.string.config_model_saved_not_applied, feedback.serverMessage.orEmpty())
                }

                ModelConfigFeedback.Saved -> {
                    stringResource(R.string.config_model_saved)
                }

                ModelConfigFeedback.VersionActivated -> {
                    stringResource(R.string.config_model_version_activated)
                }
            }
        val status: MaiStatus =
            if (feedback is ModelConfigFeedback.SavedNotApplied) MaiStatus.Danger else MaiStatus.Success
        MaiBanner(
            title = text,
            status = status,
            actionLabel =
                stringResource(
                    if (feedback is ModelConfigFeedback.SavedNotApplied) {
                        R.string.config_model_refresh
                    } else {
                        R.string.config_model_dismiss
                    },
                ),
            onAction =
                if (feedback is ModelConfigFeedback.SavedNotApplied) {
                    callbacks.onRefresh
                } else {
                    callbacks.onDismissFeedback
                },
            modifier = Modifier.padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline / 2),
        )
    }
    state.submitState.let { submit ->
        if (submit is SubmitState.Failed) {
            MaiSubmitFeedback(state = submit, onDismiss = callbacks.onDismissFeedback)
        }
    }
}

@Composable
private fun UnsavedSummaryDialog(
    areas: List<ModelUnsavedArea>,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
    onDismiss: () -> Unit,
) {
    MaiDialogContent(
        title = stringResource(R.string.config_model_unsaved_summary_title),
        onDismiss = onDismiss,
        body = {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                MaiText(
                    text = stringResource(R.string.config_model_unsaved_summary_hint),
                    role = MaiTextRole.Body,
                    tone = MaiTextTone.Secondary,
                )
                areas.forEach { area ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        MaiStatusDot(status = MaiStatus.Warning)
                        MaiText(
                            text =
                                stringResource(
                                    when (area) {
                                        ModelUnsavedArea.Providers -> R.string.config_model_unsaved_section_providers
                                        ModelUnsavedArea.Models -> R.string.config_model_unsaved_section_models
                                        ModelUnsavedArea.Tasks -> R.string.config_model_unsaved_section_tasks
                                        ModelUnsavedArea.WebServices -> R.string.config_model_unsaved_section_web
                                    },
                                ),
                            role = MaiTextRole.Body,
                        )
                    }
                }
            }
        },
        buttons = {
            MaiButton(
                text = stringResource(EditorR.string.mai_editor_discard_confirm_button),
                onClick = onDiscard,
                style = MaiButtonStyle.Text,
            )
            MaiButton(
                text = stringResource(EditorR.string.mai_editor_continue_editing),
                onClick = onDismiss,
                style = MaiButtonStyle.Secondary,
            )
            MaiButton(
                text = stringResource(R.string.config_model_unsaved_save_now),
                onClick = onSave,
                style = MaiButtonStyle.Primary,
            )
        },
    )
}

@Composable
private fun WebPreviewCharsDialog(
    editor: WebPreviewEditorUiState,
    onValueChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    MaiDialogContent(
        title = stringResource(R.string.config_model_web_preview_title),
        onDismiss = onDismiss,
        body = {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                MaiText(
                    text = stringResource(R.string.config_model_web_preview_hint),
                    role = MaiTextRole.Body,
                    tone = MaiTextTone.Secondary,
                )
                MaiTextField(
                    value = editor.valueInput,
                    onValueChange = onValueChange,
                    label = stringResource(R.string.config_model_web_preview_chars),
                    errorText = editor.violation?.let { violationText(it) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    labelPlacement = MaiFieldLabelPlacement.Above,
                )
            }
        },
        buttons = {
            MaiButton(
                text = stringResource(R.string.config_model_cancel),
                onClick = onDismiss,
                style = MaiButtonStyle.Secondary,
            )
            MaiButton(
                text = stringResource(R.string.config_model_save),
                onClick = onSave,
                style = MaiButtonStyle.Primary,
            )
        },
    )
}

@Composable
private fun SaveFailedDetailDialog(
    error: ApiError,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val resources: Resources = LocalResources.current
    val summary: String = error.summaryTitle(resources).ifBlank { stringResource(R.string.config_model_save_failed_title) }
    MaiDialogContent(
        title = summary,
        onDismiss = onDismiss,
        body = {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                MaiText(
                    text = stringResource(R.string.config_model_save_failed_detail),
                    role = MaiTextRole.Body,
                    tone = MaiTextTone.Secondary,
                )
                MaiSubmitFeedback(
                    state = SubmitState.Failed(error),
                    onDismiss = onDismiss,
                    contentPadding = PaddingValues(0.dp),
                )
            }
        },
        buttons = {
            MaiButton(
                text = stringResource(R.string.config_model_close),
                onClick = onDismiss,
                style = MaiButtonStyle.Secondary,
            )
            MaiButton(
                text = stringResource(EditorR.string.mai_editor_retry),
                onClick = {
                    onDismiss()
                    onRetry()
                },
                style = MaiButtonStyle.Primary,
            )
        },
    )
}

@Composable
private fun ProviderDeleteConfirmDialog(
    target: PendingDeleteUi.Provider,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    MaiDialogContent(
        title = stringResource(R.string.config_model_delete_provider_title, target.name),
        onDismiss = onDismiss,
        body = {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                val summary: String =
                    when {
                        target.affectedModels.isEmpty() -> {
                            stringResource(R.string.config_model_delete_provider_confirm_empty, target.name)
                        }

                        target.affectedTasks.isEmpty() -> {
                            stringResource(
                                R.string.config_model_delete_provider_cascade_models_only,
                                target.name,
                                target.affectedModels.size,
                            )
                        }

                        else -> {
                            stringResource(
                                R.string.config_model_delete_provider_cascade_with_tasks,
                                target.name,
                                target.affectedModels.size,
                                target.affectedTasks.size,
                            )
                        }
                    }
                MaiText(
                    text = summary,
                    role = MaiTextRole.Body,
                    tone = MaiTextTone.Secondary,
                )

                if (target.affectedModels.isNotEmpty()) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = PROVIDER_DELETE_DETAILS_MAX_HEIGHT)
                                .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        CascadeImpactSection(
                            title =
                                stringResource(
                                    R.string.config_model_delete_provider_cascade_models_title,
                                    target.affectedModels.size,
                                ),
                            items = target.affectedModels,
                        )
                        if (target.affectedTasks.isNotEmpty()) {
                            CascadeImpactSection(
                                title =
                                    stringResource(
                                        R.string.config_model_delete_provider_cascade_tasks_title,
                                        target.affectedTasks.size,
                                    ),
                                items = target.affectedTasks.map { taskName -> taskLabel(taskName) },
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    MaiStatusDot(
                        status = MaiStatus.Warning,
                        modifier = Modifier.padding(top = PROVIDER_DELETE_NOTICE_DOT_TOP_PADDING),
                    )
                    MaiText(
                        text = stringResource(R.string.config_model_delete_draft_only_hint),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
            }
        },
        buttons = {
            MaiButton(
                text = stringResource(R.string.config_model_cancel),
                onClick = onDismiss,
                style = MaiButtonStyle.Text,
            )
            Spacer(modifier = Modifier.width(MaiSpacing.inline))
            MaiButton(
                text = stringResource(R.string.config_model_delete),
                onClick = onConfirm,
                style = MaiButtonStyle.Danger,
            )
        },
    )
}

@Composable
private fun CascadeImpactSection(
    title: String,
    items: List<String>,
) {
    MaiSurface(
        kind = MaiSurfaceKind.Screen,
        shape = MaiShape.card,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(MaiSpacing.field),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(PROVIDER_DELETE_ITEM_SPACING)) {
            MaiText(
                text = title,
                role = MaiTextRole.Caption,
                tone = MaiTextTone.ScreenContent,
            )
            items.forEach { item ->
                MaiText(
                    text = "• $item",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.ScreenSecondary,
                )
            }
        }
    }
}

private fun ModelSaveCapsule.toCapsuleStatus(resources: Resources): ConfigCapsuleStatus =
    when (this) {
        is ModelSaveCapsule.Failed -> {
            ConfigCapsuleStatus.Failed(
                errorTitle = error.summaryTitle(resources).ifBlank { resources.getString(EditorR.string.mai_editor_save_failed) },
            )
        }

        ModelSaveCapsule.Submitting -> {
            ConfigCapsuleStatus.Submitting
        }

        ModelSaveCapsule.Unsaved -> {
            ConfigCapsuleStatus.Unsaved
        }

        ModelSaveCapsule.Saved -> {
            ConfigCapsuleStatus.Saved
        }

        ModelSaveCapsule.Synced -> {
            ConfigCapsuleStatus.Synced
        }
    }

private const val REFRESH_DEGREES: Float = 360f
private const val REFRESH_ANIM_MILLIS: Int = 800
private const val REFRESH_SETTLE_MILLIS: Int = 250
private val PROVIDER_DELETE_DETAILS_MAX_HEIGHT: Dp = 220.dp
private val PROVIDER_DELETE_ITEM_SPACING: Dp = 4.dp
private val PROVIDER_DELETE_NOTICE_DOT_TOP_PADDING: Dp = 5.dp
