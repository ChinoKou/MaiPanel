package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCheckbox
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiFieldLabelPlacement
import io.github.chinokou.maipanel.core.designsystem.component.MaiHighlightState
import io.github.chinokou.maipanel.core.designsystem.component.MaiProgress
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiSlider
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.form.ui.MaiExpandableSelect
import io.github.chinokou.maipanel.core.ui.state.MaiSubmitFeedback
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.feature.apps.modelmanager.ConfigTestTags
import io.github.chinokou.maipanel.feature.apps.modelmanager.R
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.TaskRuntimeModelSummary
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_SEARCH_TASK
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WebServiceSummary
import java.text.NumberFormat
import java.util.Locale

/** 任务运行参数编辑浮层的回调。 */
internal data class TaskParamEditorCallbacks(
    val onStrategyChange: (String) -> Unit,
    val onTemperatureChange: (Float) -> Unit,
    val onMaxTokensChange: (String) -> Unit,
    val onHardTimeoutChange: (String) -> Unit,
    val onSave: () -> Unit,
    val onDismiss: () -> Unit,
    val onDismissFeedback: () -> Unit,
)

/** 任务参数编辑浮层：沿用扁平设置项排版，右上角放置完成按钮。 */
@Composable
internal fun TaskParamSheet(
    editor: TaskParamEditorUiState,
    callbacks: TaskParamEditorCallbacks,
) {
    val submitting: Boolean = editor.submitState is SubmitState.Submitting
    val strategyOptions: List<MaiSelectOption> =
        listOf(
            MaiSelectOption(
                id = "balance",
                label = stringResource(R.string.config_model_strategy_balance),
                description = stringResource(R.string.config_model_strategy_balance_desc),
            ),
            MaiSelectOption(
                id = "random",
                label = stringResource(R.string.config_model_strategy_random),
                description = stringResource(R.string.config_model_strategy_random_desc),
            ),
            MaiSelectOption(
                id = "sequential",
                label = stringResource(R.string.config_model_strategy_sequential),
                description = stringResource(R.string.config_model_strategy_sequential_desc),
            ),
        )
    val maxTokensError: String? =
        if (editor.paramError == TaskParamError.MaxTokensRequired) {
            stringResource(R.string.config_model_violation_task_max_tokens)
        } else {
            null
        }
    val hardTimeoutError: String? =
        if (editor.paramError == TaskParamError.HardTimeoutRequired) {
            stringResource(R.string.config_model_violation_task_timeout)
        } else {
            null
        }
    val temperatureError: String? =
        if (editor.paramError == TaskParamError.TemperatureRange) {
            stringResource(R.string.config_model_violation_task_temp)
        } else {
            null
        }

    MaiEditorSheet(
        visible = true,
        title = stringResource(R.string.config_model_task_edit_title, taskLabel(editor.taskName)),
        onDismiss = callbacks.onDismiss,
        confirmLabel = stringResource(R.string.config_model_apply),
        onConfirm = callbacks.onSave,
        confirmEnabled = !submitting,
        dismissOnConfirm = false,
        dirty = editor.dirty,
        modifier = Modifier.testTag(ConfigTestTags.TASK_PARAM_EDITOR),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            val description: String = taskDescription(editor.taskName)
            if (description.isNotBlank()) {
                MaiText(
                    text = description,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }

            if (editor.showSelectionStrategy) {
                MaiExpandableSelect(
                    title = stringResource(R.string.config_model_strategy_label),
                    options = strategyOptions,
                    selectedId = resolveTaskSelectionStrategy(editor.selectionStrategy),
                    onSelect = callbacks.onStrategyChange,
                    enabled = !submitting,
                    stateKey = "task_param_strategy_${editor.taskName}",
                )
            }

            if (editor.showTemperature) {
                MaiSlider(
                    value = editor.temperature.coerceIn(0f, MAX_TASK_TEMPERATURE),
                    onValueChange = callbacks.onTemperatureChange,
                    range = 0f..MAX_TASK_TEMPERATURE,
                    steps = TEMPERATURE_SLIDER_STEPS,
                    label = stringResource(R.string.config_model_task_temperature_label),
                    valueText = String.format(Locale.US, "%.1f", editor.temperature),
                    minLabel = TEMPERATURE_MIN_LABEL,
                    maxLabel = TEMPERATURE_MAX_LABEL,
                    enabled = !submitting,
                )
                temperatureError?.let { message ->
                    MaiText(
                        text = message,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.DangerText,
                    )
                }
            }

            if (editor.showMaxTokens) {
                MaiTextField(
                    value = editor.maxTokensInput,
                    onValueChange = callbacks.onMaxTokensChange,
                    label = stringResource(R.string.config_model_task_max_tokens_label),
                    helperText = stringResource(R.string.config_model_task_max_tokens_hint),
                    errorText = maxTokensError,
                    enabled = !submitting,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    labelPlacement = MaiFieldLabelPlacement.Above,
                )
            }

            if (editor.showHardTimeout) {
                MaiTextField(
                    value = editor.hardTimeoutInput,
                    onValueChange = callbacks.onHardTimeoutChange,
                    label = stringResource(R.string.config_model_task_timeout_label),
                    helperText = stringResource(R.string.config_model_task_timeout_hint),
                    errorText = hardTimeoutError,
                    enabled = !submitting,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    labelPlacement = MaiFieldLabelPlacement.Above,
                )
            }

            editor.violation?.let { violation ->
                MaiBanner(
                    title = violationText(violation),
                    status = MaiStatus.Danger,
                )
            }

            MaiSubmitFeedback(
                state = editor.submitState,
                onDismiss = callbacks.onDismissFeedback,
                contentPadding = PaddingValues(0.dp),
            )

            Spacer(modifier = Modifier.padding(bottom = MaiSpacing.inline))
        }
    }
}

/** 任务状态与用量只读信息弹窗。 */
@Composable
internal fun TaskInfoDialog(
    info: TaskInfoUiState,
    onDismiss: () -> Unit,
) {
    MaiDialogContent(
        title = stringResource(R.string.config_model_task_info_title, taskLabel(info.taskName)),
        onDismiss = onDismiss,
        modifier = Modifier.testTag(ConfigTestTags.TASK_INFO_DIALOG),
        body = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = DIALOG_BODY_MAX_HEIGHT_DP.dp)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                val hasAnySection: Boolean = info.isEmbedding || info.showRuntime || info.showUsage
                if (!hasAnySection) {
                    MaiText(
                        text = stringResource(R.string.config_model_task_info_empty),
                        role = MaiTextRole.Body,
                        tone = MaiTextTone.Secondary,
                    )
                }

                if (info.isEmbedding) {
                    MaiBanner(
                        title = stringResource(R.string.config_model_embedding_warning),
                        status = MaiStatus.Warning,
                    )
                    ModelStatusCards(
                        expression = info.expressionProgress,
                        expressionFailed = info.expressionFailed,
                        memory = info.memoryProgress,
                        memoryFailed = info.memoryFailed,
                    )
                }

                if (info.showRuntime) {
                    RuntimeSummary(info.runtime)
                }

                if (info.showUsage) {
                    TaskUsageCard(
                        usage = info.usage,
                        loading = info.usageLoading,
                        failed = !info.usageLoading && info.usage == null,
                    )
                }
            }
        },
        buttons = {
            MaiButton(
                text = stringResource(R.string.config_model_close),
                onClick = onDismiss,
                style = MaiButtonStyle.Secondary,
            )
        },
    )
}

/** 任务配置模型 / 联网服务对话框：变更直接写入草稿。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TaskModelPickerDialog(
    picker: TaskModelPickerUiState,
    state: ModelConfigUiState,
    onToggleTarget: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val task: TaskUi? = state.tasks.firstOrNull { candidate -> candidate.name == picker.taskName }
    val selectedNames: Set<String> = task?.modelNames.orEmpty().toSet()
    val title: String =
        stringResource(
            if (picker.isWebSearch) {
                R.string.config_model_task_select_web_title
            } else {
                R.string.config_model_task_select_models_title
            },
            taskLabel(picker.taskName),
        )

    MaiDialogContent(
        title = title,
        onDismiss = onDismiss,
        modifier = Modifier.testTag(ConfigTestTags.TASK_MODEL_PICKER_DIALOG),
        body = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = DIALOG_BODY_MAX_HEIGHT_DP.dp)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                MaiText(
                    text =
                        stringResource(
                            if (picker.isSingleSelect) {
                                R.string.config_model_task_picker_single_hint
                            } else {
                                R.string.config_model_task_picker_multi_hint
                            },
                        ),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )

                if (picker.isWebSearch) {
                    WebServicePickerList(
                        services = state.webServices,
                        selectedNames = selectedNames,
                        onSelect = { serviceName -> onToggleTarget(WEB_SEARCH_TASK, serviceName) },
                    )
                } else {
                    ModelProviderPickerGroups(
                        taskName = picker.taskName,
                        isSingleSelect = picker.isSingleSelect,
                        providers = state.providers,
                        models = state.allModels,
                        selectedNames = selectedNames,
                        onToggleModel = { modelName -> onToggleTarget(picker.taskName, modelName) },
                    )
                }
            }
        },
        buttons = {
            MaiButton(
                text = stringResource(R.string.config_model_apply),
                onClick = onDismiss,
                style = MaiButtonStyle.Primary,
            )
        },
    )
}

@Composable
private fun WebServicePickerList(
    services: List<WebServiceSummary>,
    selectedNames: Set<String>,
    onSelect: (String) -> Unit,
) {
    if (services.isEmpty()) {
        MaiText(
            text = stringResource(R.string.config_model_web_empty),
            role = MaiTextRole.Body,
            tone = MaiTextTone.Secondary,
        )
        return
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        services.forEach { service ->
            val selected: Boolean = service.name in selectedNames
            PickerSelectableRow(
                selected = selected,
                enabled = true,
                dimWhenUnselected = true,
                onClick = { onSelect(service.name) },
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 4),
                ) {
                    MaiText(
                        text = service.name,
                        role = MaiTextRole.Body,
                        tone = if (selected) MaiTextTone.Content else MaiTextTone.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val endpoint: String =
                        service.serverRef.ifBlank { service.baseUrl }.ifBlank { "official" }
                    MaiText(
                        text = "${webAdapterLabel(service.adapter)} · $endpoint",
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private data class ProviderModelGroupUi(
    val providerName: String,
    val models: List<ModelUi>,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelProviderPickerGroups(
    taskName: String,
    isSingleSelect: Boolean,
    providers: List<ProviderUi>,
    models: List<ModelUi>,
    selectedNames: Set<String>,
    onToggleModel: (String) -> Unit,
) {
    if (models.isEmpty()) {
        MaiText(
            text = stringResource(R.string.config_model_task_picker_no_models),
            role = MaiTextRole.Body,
            tone = MaiTextTone.Secondary,
        )
        return
    }
    val isEmbeddingTask: Boolean = taskName == TASK_EMBEDDING || taskName == TASK_IMAGE_EMBEDDING
    val showVisionBadge: Boolean = taskShowsVisionBadgeInPicker(taskName)
    val showTypeBadge: Boolean = taskShowsModelTypeBadgeInPicker(taskName)

    val groups: List<ProviderModelGroupUi> =
        remember(taskName, providers, models) {
            buildPickerProviderGroups(
                taskName = taskName,
                providers = providers,
                models = models,
            )
        }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        groups.forEach { group ->
            MaiRecessedCard(
                highlight = MaiHighlightState.None,
                surfaceColor = MaiColor.surfaceSunken,
                contentPadding = PaddingValues(MaiSpacing.field),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        MaiText(
                            text = group.providerName,
                            role = MaiTextRole.Subtitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        MaiTag(
                            text = group.models.size.toString(),
                            tone = MaiTagTone.Neutral,
                        )
                    }

                    group.models.forEach { model ->
                        val compatible: Boolean = isModelCompatibleWithTask(taskName = taskName, modelType = model.modelType)
                        val selected: Boolean = model.name in selectedNames
                        val visionEnabled: Boolean = model.visual || model.modelType == MODEL_TYPE_VLM
                        PickerSelectableRow(
                            selected = selected,
                            enabled = compatible,
                            dimWhenUnselected = isSingleSelect,
                            onClick = { onToggleModel(model.name) },
                        ) {
                            if (!isSingleSelect) {
                                MaiCheckbox(
                                    checked = selected,
                                    enabled = compatible,
                                    onCheckedChange = { onToggleModel(model.name) },
                                    contentDescription =
                                        stringResource(R.string.config_model_task_select_desc, group.providerName, model.name),
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 4)) {
                                    MaiText(
                                        text = model.name,
                                        role = MaiTextRole.Body,
                                        tone =
                                            when {
                                                !compatible -> MaiTextTone.Disabled
                                                isSingleSelect && !selected -> MaiTextTone.Secondary
                                                else -> MaiTextTone.Content
                                            },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (model.modelIdentifier.isNotBlank() && model.modelIdentifier != model.name) {
                                        MaiText(
                                            text = model.modelIdentifier,
                                            role = MaiTextRole.Caption,
                                            tone = if (compatible) MaiTextTone.Secondary else MaiTextTone.Disabled,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (!compatible) {
                                        MaiText(
                                            text =
                                                stringResource(
                                                    if (isEmbeddingTask) {
                                                        R.string.config_model_task_picker_incompatible_embedding
                                                    } else {
                                                        R.string.config_model_task_picker_incompatible_llm
                                                    },
                                                ),
                                            role = MaiTextRole.Caption,
                                            tone = MaiTextTone.Disabled,
                                        )
                                    }
                                }

                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                                ) {
                                    if (showVisionBadge) {
                                        ModelVisionTag(enabled = visionEnabled)
                                    }
                                    if (showTypeBadge) {
                                        MaiTag(
                                            text = modelTypeLabel(model.modelType),
                                            icon = modelTypeIcon(model.modelType),
                                        )
                                    }
                                    ModelPriceTag(
                                        priceIn = model.priceIn,
                                        priceOut = model.priceOut,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerSelectableRow(
    selected: Boolean,
    enabled: Boolean,
    dimWhenUnselected: Boolean,
    onClick: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val backgroundColor: Color =
        when {
            !enabled -> MaiColor.surfaceSunken
            selected -> MaiColor.accent.copy(alpha = PICKER_SELECTED_TINT_ALPHA)
            else -> MaiColor.surface
        }
    val borderColor: Color =
        when {
            !enabled -> MaiColor.border.copy(alpha = PICKER_DISABLED_BORDER_ALPHA)
            selected -> MaiColor.accent
            else -> MaiColor.border.copy(alpha = PICKER_NORMAL_BORDER_ALPHA)
        }
    val borderWidth: Dp = if (selected && enabled) 1.5.dp else 0.75.dp
    val rowAlpha: Float =
        when {
            !enabled -> PICKER_DISABLED_ALPHA
            dimWhenUnselected && !selected -> PICKER_UNSELECTED_SINGLE_ALPHA
            else -> 1f
        }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .alpha(rowAlpha)
                .clip(MaiShape.field)
                .background(backgroundColor)
                .border(width = borderWidth, color = borderColor, shape = MaiShape.field)
                .clickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                ).padding(horizontal = MaiSpacing.field, vertical = MaiSpacing.inline),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        content = content,
    )
}

private fun buildPickerProviderGroups(
    taskName: String,
    providers: List<ProviderUi>,
    models: List<ModelUi>,
): List<ProviderModelGroupUi> {
    val byProvider: Map<String, List<ModelUi>> = models.groupBy { model -> model.providerName }
    val providerNames: Set<String> = providers.map { provider -> provider.name }.toSet()
    val rawGroups: List<ProviderModelGroupUi> =
        buildList {
            providers.forEach { provider ->
                val providerModels: List<ModelUi> = byProvider[provider.name].orEmpty()
                if (providerModels.isNotEmpty()) {
                    add(ProviderModelGroupUi(providerName = provider.name, models = providerModels))
                }
            }
            byProvider.forEach { (owner, ownerModels) ->
                if (owner !in providerNames && ownerModels.isNotEmpty()) {
                    add(ProviderModelGroupUi(providerName = owner, models = ownerModels))
                }
            }
        }
    if (taskName != TASK_EMBEDDING && taskName != TASK_IMAGE_EMBEDDING) {
        return rawGroups
    }
    val sortedModelGroups: List<ProviderModelGroupUi> =
        rawGroups.map { group ->
            val orderedModels: List<ModelUi> =
                group.models.sortedWith(
                    compareBy<ModelUi>(
                        { model ->
                            if (model.modelType == taskName) {
                                0
                            } else if (isEmbeddingModelType(model.modelType)) {
                                1
                            } else {
                                2
                            }
                        },
                    ),
                )
            group.copy(models = orderedModels)
        }
    return sortedModelGroups.sortedWith(
        compareBy<ProviderModelGroupUi>(
            { group ->
                when {
                    group.models.any { model -> model.modelType == taskName } -> 0
                    group.models.any { model -> isEmbeddingModelType(model.modelType) } -> 1
                    else -> 2
                }
            },
        ),
    )
}

/** 两路向量构建进度；失败显示未知。 */
@Composable
internal fun ModelStatusCards(
    expression: VectorProgressUi?,
    expressionFailed: Boolean,
    memory: VectorProgressUi?,
    memoryFailed: Boolean,
) {
    MaiCard(
        title = stringResource(R.string.config_model_embedding_progress),
        modifier = Modifier.fillMaxWidth(),
    ) {
        ProgressLine(
            label = stringResource(R.string.config_model_expression_progress),
            progress = expression,
            failed = expressionFailed,
        )
        ProgressLine(
            label = stringResource(R.string.config_model_memory_progress),
            progress = memory,
            failed = memoryFailed,
        )
    }
}

@Composable
private fun ProgressLine(
    label: String,
    progress: VectorProgressUi?,
    failed: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
    ) {
        MaiText(
            text =
                when {
                    failed || progress == null -> {
                        "$label：${stringResource(R.string.config_model_unknown)}"
                    }

                    else -> {
                        stringResource(
                            R.string.config_model_progress_value,
                            label,
                            vectorStatusLabel(progress.status),
                            progress.completed,
                            progress.total,
                        )
                    }
                },
            role = MaiTextRole.Body,
        )
        if (!failed && progress != null) {
            MaiProgress(
                progress = (progress.percent / 100.0).toFloat(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** 任务最近 24 小时的用量；采用与上游前端一致的状态表格层级。 */
@Composable
internal fun TaskUsageCard(
    usage: TaskUsageUi?,
    loading: Boolean = false,
    failed: Boolean = false,
) {
    MaiCard(
        title = stringResource(R.string.config_model_task_usage),
        modifier = Modifier.fillMaxWidth(),
        headerTrailing = {
            MaiText(
                text = stringResource(R.string.config_model_task_usage_window),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        },
    ) {
        when {
            loading -> {
                MaiText(
                    text = stringResource(R.string.config_model_task_usage_loading),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }

            failed || usage == null -> {
                MaiText(
                    text = stringResource(R.string.config_model_unknown),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }

            else -> {
                val formattedTotal: String = NumberFormat.getIntegerInstance().format(usage.requestCount)
                MaiSurface(
                    kind = MaiSurfaceKind.Screen,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = MaiSpacing.inline),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MaiText(
                            text = stringResource(R.string.config_model_task_usage_requests_label),
                            role = MaiTextRole.Body,
                            tone = MaiTextTone.ScreenSecondary,
                        )
                        MaiText(
                            text = formattedTotal,
                            role = MaiTextRole.Title,
                            tone = MaiTextTone.ScreenContent,
                        )
                    }
                }

                if (usage.models.isEmpty()) {
                    MaiText(
                        text = stringResource(R.string.config_model_no_usage),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = MaiSpacing.inline / 2),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MaiText(
                                text = stringResource(R.string.config_model_task_usage_col_model),
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                                modifier = Modifier.weight(1f),
                            )
                            Box(
                                modifier = Modifier.width(USAGE_COL_LATENCY_DP.dp),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                MaiText(
                                    text = stringResource(R.string.config_model_task_usage_col_duration),
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                    maxLines = 1,
                                )
                            }
                            Box(
                                modifier = Modifier.width(USAGE_COL_FAILURE_DP.dp),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                MaiText(
                                    text = stringResource(R.string.config_model_task_usage_col_failure),
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                    maxLines = 1,
                                )
                            }
                        }
                        MaiDivider(engraved = false)
                        usage.models.forEachIndexed { index, model ->
                            TaskUsageModelRow(model = model)
                            if (index < usage.models.lastIndex) {
                                MaiDivider(engraved = false)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskUsageModelRow(model: TaskUsageModelUi) {
    val requestSummary: String = stringResource(R.string.config_model_task_usage_model_requests, model.requestCount)
    val providerLine: String =
        buildString {
            append(model.providerName)
            if (model.modelIdentifier.isNotBlank() && model.modelIdentifier != model.modelName) {
                append(" · ")
                append(model.modelIdentifier)
            }
            append(" · ")
            append(requestSummary)
        }
    val durationText: String =
        model.avgDurationSeconds?.let { seconds ->
            stringResource(
                R.string.config_model_task_usage_duration_sec,
                String.format(Locale.US, "%.2f", seconds),
            )
        } ?: "—"
    val failureText: String = String.format(Locale.US, "%.1f%%", model.failureRate * PERCENT_SCALE)

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = MaiSpacing.inline),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 4),
        ) {
            MaiText(
                text = model.modelName,
                role = MaiTextRole.Body,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            MaiText(
                text = providerLine,
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier.width(USAGE_COL_LATENCY_DP.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            MaiText(
                text = durationText,
                role = MaiTextRole.Number,
                maxLines = 1,
            )
        }
        Box(
            modifier = Modifier.width(USAGE_COL_FAILURE_DP.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            MaiText(
                text = failureText,
                role = MaiTextRole.Number,
                tone = if (model.failureRate > 0.0) MaiTextTone.DangerText else MaiTextTone.Content,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun RuntimeSummary(runtime: List<TaskRuntimeModelSummary>) {
    MaiCard(
        title = stringResource(R.string.config_model_runtime_summary),
        modifier = Modifier.fillMaxWidth(),
        headerTrailing = {
            if (runtime.isNotEmpty()) {
                MaiTag(
                    text = runtime.size.toString(),
                    tone = MaiTagTone.Neutral,
                )
            }
        },
    ) {
        if (runtime.isEmpty()) {
            MaiText(
                text = stringResource(R.string.config_model_unknown),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
            return@MaiCard
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            runtime.forEachIndexed { index, model ->
                val metaText: String =
                    if (model.modelIdentifier.isNotBlank() && model.modelIdentifier != model.modelName) {
                        "${model.providerName} · ${model.modelIdentifier}"
                    } else {
                        model.providerName
                    }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = MaiSpacing.inline),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 4),
                    ) {
                        MaiText(
                            text = model.modelName,
                            role = MaiTextRole.Body,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        MaiText(
                            text = metaText,
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    MaiTag(
                        text = modelTypeLabel(model.modelType),
                        tone = MaiTagTone.Neutral,
                    )
                }
                if (index < runtime.lastIndex) {
                    MaiDivider(engraved = false)
                }
            }
        }
    }
}

private const val MODEL_TYPE_VLM: String = "vlm"
private const val TEMPERATURE_MIN_LABEL: String = "0.0"
private const val TEMPERATURE_MAX_LABEL: String = "2.0"
private const val DIALOG_BODY_MAX_HEIGHT_DP: Int = 460
private const val MAX_TASK_TEMPERATURE: Float = 2f
private const val TEMPERATURE_SLIDER_STEPS: Int = 19
private const val USAGE_COL_LATENCY_DP: Int = 72
private const val USAGE_COL_FAILURE_DP: Int = 54
private const val PERCENT_SCALE: Double = 100.0
private const val PICKER_SELECTED_TINT_ALPHA: Float = 0.08f
private const val PICKER_DISABLED_BORDER_ALPHA: Float = 0.35f
private const val PICKER_NORMAL_BORDER_ALPHA: Float = 0.55f
private const val PICKER_DISABLED_ALPHA: Float = 0.42f
private const val PICKER_UNSELECTED_SINGLE_ALPHA: Float = 0.68f
