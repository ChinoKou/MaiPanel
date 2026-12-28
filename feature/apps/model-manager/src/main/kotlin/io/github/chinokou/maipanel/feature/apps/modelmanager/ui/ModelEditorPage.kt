package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiHighlightState
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineFeedbackStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSearchField
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiRefreshIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormViewState
import io.github.chinokou.maipanel.core.form.ui.MaiForm
import io.github.chinokou.maipanel.core.ui.state.MaiSubmitFeedback
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.core.ui.state.summaryText
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.feature.apps.modelmanager.ConfigTestTags
import io.github.chinokou.maipanel.feature.apps.modelmanager.R
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.ConfigViolation
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

/** 模型编辑二级页的回调。 */
internal data class ModelEditorCallbacks(
    val onChange: (FieldPath, JsonElement) -> Unit,
    val onPullModels: () -> Unit,
    val onSelectPulledModel: (String) -> Unit,
    val onSave: () -> Unit,
    val onDismiss: () -> Unit,
    val onDismissFeedback: () -> Unit,
)

private enum class ModelEditorTab(
    val id: String,
) {
    Basic("basic"),
    Advanced("advanced"),
}

/**
 * 模型独立二级编辑页（docs/ARCHITECTURE.md §11.2）。
 *
 * 紧凑宽度分为「基本设置」与「高级设置」双分页，宽窗口并排展示；
 * 远端模型拉取通过内联状态条反馈进度与结果，并在自适应抽屉中完成搜索与点选；
 * `extra_params` 支持键值与纯 JSON 双模编辑，表单校验错误通过红框脉冲与修改黄框就地反馈。
 */
@Composable
internal fun ModelEditorPage(
    editor: ModelEditorUiState,
    wide: Boolean,
    callbacks: ModelEditorCallbacks,
    modifier: Modifier = Modifier,
    backGuardEnabled: Boolean = true,
) {
    val form: FormViewState = editor.form
    val pageTitle: String =
        stringResource(
            if (editor.isNew) R.string.config_model_model_new else R.string.config_model_model_edit,
        )
    val hasChanges: Boolean = form.fields.any { field -> field.modified }
    val currentModelType: String =
        (form.fieldState(PATH_MODEL_TYPE)?.current as? JsonPrimitive)?.content.orEmpty().ifBlank { "llm" }
    val isEmbeddingModel: Boolean = currentModelType == "embedding" || currentModelType == "image_embedding"

    val extraSchemaPaths: List<FieldPath> =
        remember(form.fields) {
            form.fields.map { it.field.path }.filter { path -> path !in CURATED_MODEL_PATHS }
        }
    val basicTabPaths: List<FieldPath> =
        if (isEmbeddingModel) {
            MODEL_IDENTITY_PATHS + MODEL_PRICING_PATHS
        } else {
            MODEL_IDENTITY_PATHS + MODEL_BASIC_CAPABILITY_PATHS + MODEL_PRICING_PATHS
        }
    val advancedTabPaths: List<FieldPath> =
        if (isEmbeddingModel) {
            MODEL_EXTRA_PATHS + extraSchemaPaths
        } else {
            MODEL_ADVANCED_OPTION_PATHS + MODEL_EXTRA_PATHS + extraSchemaPaths
        }
    val hasAdvancedContent: Boolean = advancedTabPaths.any { form.fieldView(it) != null }

    var activeTabId: String by rememberSaveable(editor.originalName) { mutableStateOf(ModelEditorTab.Basic.id) }
    if (!hasAdvancedContent && activeTabId != ModelEditorTab.Basic.id) {
        activeTabId = ModelEditorTab.Basic.id
    }

    var validationAttempted: Boolean by rememberSaveable(editor.originalName) { mutableStateOf(false) }
    var extraParamsJsonValid: Boolean by remember(editor.originalName) { mutableStateOf(true) }
    var pickerOpen: Boolean by rememberSaveable(editor.originalName) { mutableStateOf(false) }
    var awaitPullResult: Boolean by rememberSaveable(editor.originalName) { mutableStateOf(false) }
    LaunchedEffect(editor.pullState, editor.pulledModels) {
        if (awaitPullResult && editor.pullState !is SubmitState.Submitting) {
            awaitPullResult = false
            if (editor.pulledModels.isNotEmpty()) {
                pickerOpen = true
            }
        }
    }

    val nameViolationError: String? =
        when (val violation: ConfigViolation? = editor.violation) {
            ConfigViolation.EmptyModelName,
            is ConfigViolation.DuplicateModelName,
            -> violationText(violation)

            else -> null
        }
    val bannerViolation: ConfigViolation? =
        editor.violation?.takeUnless { violation ->
            violation is ConfigViolation.EmptyModelName || violation is ConfigViolation.DuplicateModelName
        }

    val showRequiredError: Boolean = !editor.isNew || validationAttempted
    val hasBasicError: Boolean =
        nameViolationError != null || form.anyError(basicTabPaths, includeInitialRequired = showRequiredError)
    val hasAdvancedError: Boolean =
        !extraParamsJsonValid || form.anyError(advancedTabPaths, includeInitialRequired = showRequiredError)

    val basicTabLabel: String = stringResource(R.string.config_model_model_tab_basic)
    val advancedTabLabel: String = stringResource(R.string.config_model_model_tab_advanced)
    val tabs: List<EditorTabOption> =
        remember(
            basicTabLabel,
            advancedTabLabel,
            hasAdvancedContent,
            form,
            basicTabPaths,
            advancedTabPaths,
            hasBasicError,
            hasAdvancedError,
        ) {
            buildList {
                add(
                    EditorTabOption(
                        id = ModelEditorTab.Basic.id,
                        label = basicTabLabel,
                        modified = form.anyModified(basicTabPaths),
                        hasError = hasBasicError,
                    ),
                )
                if (hasAdvancedContent) {
                    add(
                        EditorTabOption(
                            id = ModelEditorTab.Advanced.id,
                            label = advancedTabLabel,
                            modified = form.anyModified(advancedTabPaths),
                            hasError = hasAdvancedError,
                        ),
                    )
                }
            }
        }

    val requestPullModels: () -> Unit = {
        awaitPullResult = true
        callbacks.onPullModels()
    }

    val attemptSave: () -> Unit = {
        validationAttempted = true
        val basicInvalid: Boolean = form.anyError(basicTabPaths, includeInitialRequired = true)
        val advancedInvalid: Boolean =
            !extraParamsJsonValid || form.anyError(advancedTabPaths, includeInitialRequired = true)
        when {
            basicInvalid -> {
                if (!wide) {
                    activeTabId = ModelEditorTab.Basic.id
                }
            }

            advancedInvalid -> {
                if (!wide && hasAdvancedContent) {
                    activeTabId = ModelEditorTab.Advanced.id
                }
            }

            else -> {
                callbacks.onSave()
            }
        }
    }

    LaunchedEffect(editor.violation) {
        if (nameViolationError != null && !wide) {
            activeTabId = ModelEditorTab.Basic.id
        }
    }

    ModelEditorSubPageScaffold(
        title = pageTitle,
        dirty = hasChanges,
        applyLabel = stringResource(R.string.config_model_apply),
        submitting = editor.submitState is SubmitState.Submitting,
        pageTag = ConfigTestTags.MODEL_EDITOR_PAGE,
        onApply = attemptSave,
        onDismiss = callbacks.onDismiss,
        modifier = modifier,
        backGuardEnabled = backGuardEnabled && !pickerOpen,
        scrollKey = if (wide) "wide" else activeTabId,
        tabsBar =
            if (!wide && tabs.size > 1) {
                {
                    EditorTabBar(
                        tabs = tabs,
                        selectedId = activeTabId,
                        onSelect = { activeTabId = it },
                    )
                }
            } else {
                null
            },
    ) {
        bannerViolation?.let { violation ->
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

        if (wide) {
            EditorResponsiveColumns(
                wide = true,
                primaryContent = {
                    ModelBasicTabContent(
                        editor = editor,
                        isEmbeddingModel = isEmbeddingModel,
                        nameViolationError = nameViolationError,
                        showRequiredError = showRequiredError,
                        errorPulse = validationAttempted || nameViolationError != null,
                        onChange = callbacks.onChange,
                        onPullModels = requestPullModels,
                        onOpenPicker = { pickerOpen = true },
                    )
                },
                secondaryContent = {
                    if (hasAdvancedContent) {
                        ModelAdvancedTabContent(
                            editorKey = editor.originalName ?: "new",
                            form = form,
                            isEmbeddingModel = isEmbeddingModel,
                            extraSchemaPaths = extraSchemaPaths,
                            extraParamsJsonValid = extraParamsJsonValid,
                            errorPulse = validationAttempted,
                            showRequiredError = showRequiredError,
                            onExtraParamsValidityChange = { valid -> extraParamsJsonValid = valid },
                            onChange = callbacks.onChange,
                        )
                    }
                },
            )
        } else if (activeTabId == ModelEditorTab.Advanced.id && hasAdvancedContent) {
            ModelAdvancedTabContent(
                editorKey = editor.originalName ?: "new",
                form = form,
                isEmbeddingModel = isEmbeddingModel,
                extraSchemaPaths = extraSchemaPaths,
                extraParamsJsonValid = extraParamsJsonValid,
                errorPulse = validationAttempted,
                showRequiredError = showRequiredError,
                onExtraParamsValidityChange = { valid -> extraParamsJsonValid = valid },
                onChange = callbacks.onChange,
            )
        } else {
            ModelBasicTabContent(
                editor = editor,
                isEmbeddingModel = isEmbeddingModel,
                nameViolationError = nameViolationError,
                showRequiredError = showRequiredError,
                errorPulse = validationAttempted || nameViolationError != null,
                onChange = callbacks.onChange,
                onPullModels = requestPullModels,
                onOpenPicker = { pickerOpen = true },
            )
        }
    }

    if (pickerOpen) {
        val currentIdentifier: String =
            (form.fieldState(PATH_MODEL_IDENTIFIER)?.current as? JsonPrimitive)?.content.orEmpty()
        val currentProvider: String =
            (form.fieldState(PATH_API_PROVIDER)?.current as? JsonPrimitive)?.content.orEmpty()
        PulledModelPickerSheet(
            models = editor.pulledModels,
            providerName = currentProvider,
            selectedIdentifier = currentIdentifier,
            loading = editor.pullState is SubmitState.Submitting,
            onRefresh = requestPullModels,
            onSelect = { identifier ->
                callbacks.onSelectPulledModel(identifier)
                pickerOpen = false
            },
            onDismiss = { pickerOpen = false },
        )
    }
}

@Composable
private fun ModelBasicTabContent(
    editor: ModelEditorUiState,
    isEmbeddingModel: Boolean,
    nameViolationError: String?,
    showRequiredError: Boolean,
    errorPulse: Boolean,
    onChange: (FieldPath, JsonElement) -> Unit,
    onPullModels: () -> Unit,
    onOpenPicker: () -> Unit,
) {
    val form: FormViewState = editor.form
    val modelTypeOptions: List<MaiSelectOption> = modelTypeSelectOptions(form)
    val providerName: String =
        (form.fieldState(PATH_API_PROVIDER)?.current as? JsonPrimitive)?.content.orEmpty().trim()
    val providerOptions: List<MaiSelectOption> =
        remember(editor.providers) {
            editor.providers.distinct().map { provider -> MaiSelectOption(id = provider, label = provider) }
        }
    val identityHasError: Boolean =
        nameViolationError != null || form.anyError(MODEL_IDENTITY_PATHS, includeInitialRequired = showRequiredError)

    EditorGroupSection(
        title = stringResource(R.string.config_model_model_section_basic_title),
        modified = form.anyModified(MODEL_IDENTITY_PATHS),
        hasError = identityHasError,
    ) {
        if (providerOptions.isNotEmpty() && form.fieldView(PATH_API_PROVIDER) != null) {
            EditorExpandableSelectField(
                view = form.fieldView(PATH_API_PROVIDER),
                label = stringResource(R.string.config_model_model_provider_label),
                subtitle = stringResource(R.string.config_model_model_provider_hint),
                options = providerOptions,
                onChange = onChange,
                enabledOverride = providerOptions.size > 1 && form.fieldView(PATH_API_PROVIDER)?.state?.editable != false,
                errorPulse = errorPulse,
                showRequiredError = showRequiredError,
            )
        }

        EditorExpandableSelectField(
            view = form.fieldView(PATH_MODEL_TYPE),
            label = stringResource(R.string.config_model_model_type_label),
            options = modelTypeOptions,
            onChange = onChange,
            errorPulse = errorPulse,
            showRequiredError = showRequiredError,
        )

        EditorTextField(
            view = form.fieldView(PATH_NAME),
            label = stringResource(R.string.config_model_model_name_label),
            onChange = onChange,
            placeholder = stringResource(R.string.config_model_model_name_placeholder),
            errorOverride = nameViolationError,
            errorPulse = errorPulse,
            showRequiredError = showRequiredError,
        )

        EditorTextField(
            view = form.fieldView(PATH_MODEL_IDENTIFIER),
            label = stringResource(R.string.config_model_model_identifier_label),
            onChange = onChange,
            placeholder = stringResource(R.string.config_model_model_identifier_placeholder),
            errorPulse = errorPulse,
            showRequiredError = showRequiredError,
        )

        ModelRemotePullStrip(
            providerName = providerName,
            pullState = editor.pullState,
            pulledCount = editor.pulledModels.size,
            onPullModels = onPullModels,
            onOpenPicker = onOpenPicker,
        )
    }

    if (!isEmbeddingModel && MODEL_BASIC_CAPABILITY_PATHS.any { form.fieldView(it) != null }) {
        ModelCapabilitiesSection(
            form = form,
            errorPulse = errorPulse,
            showRequiredError = showRequiredError,
            onChange = onChange,
        )
    }

    if (MODEL_PRICING_PATHS.any { form.fieldView(it) != null }) {
        ModelPricingSection(
            form = form,
            errorPulse = errorPulse,
            showRequiredError = showRequiredError,
            onChange = onChange,
        )
    }
}

/** 远端模型拉取内联状态条：以统一的下沉反馈条承接拉取入口、进行中呼吸灯、失败重试与列表打开。 */
@Composable
private fun ModelRemotePullStrip(
    providerName: String,
    pullState: SubmitState,
    pulledCount: Int,
    onPullModels: () -> Unit,
    onOpenPicker: () -> Unit,
) {
    val resources = LocalResources.current
    when (pullState) {
        SubmitState.Submitting -> {
            val pullingText: String =
                if (providerName.isNotEmpty()) {
                    stringResource(R.string.config_model_model_pulling_from, providerName)
                } else {
                    stringResource(R.string.config_model_model_pulling)
                }
            MaiInlineFeedbackStrip(
                text = pullingText,
                status = MaiStatus.Info,
                highlight = MaiHighlightState.Running,
                useStatusLed = true,
            )
        }

        is SubmitState.Failed -> {
            val detail: String = pullState.error.summaryText(resources)
            if (detail.isNotBlank()) {
                MaiInlineFeedbackStrip(
                    text = detail,
                    status = MaiStatus.Danger,
                    highlight = MaiHighlightState.Error,
                    actionLabel = stringResource(R.string.config_model_model_pull_retry),
                    onAction = onPullModels,
                    actionStyle = MaiButtonStyle.Secondary,
                )
            }
        }

        SubmitState.Succeeded -> {
            if (pulledCount > 0) {
                val readyText: String =
                    if (providerName.isNotEmpty()) {
                        stringResource(R.string.config_model_model_pull_ready_summary, pulledCount, providerName)
                    } else {
                        stringResource(R.string.config_model_model_pull_ready_summary_generic, pulledCount)
                    }
                MaiInlineFeedbackStrip(
                    text = readyText,
                    status = MaiStatus.Success,
                    actionLabel = stringResource(R.string.config_model_model_pull_open_picker),
                    onAction = onOpenPicker,
                    actionStyle = MaiButtonStyle.Secondary,
                )
            } else {
                MaiInlineFeedbackStrip(
                    text = stringResource(R.string.config_model_model_pull_empty_remote),
                    status = MaiStatus.Warning,
                    actionLabel = stringResource(R.string.config_model_model_pull_retry),
                    onAction = onPullModels,
                    actionStyle = MaiButtonStyle.Secondary,
                )
            }
        }

        SubmitState.Idle -> {
            if (pulledCount > 0) {
                val readyText: String =
                    if (providerName.isNotEmpty()) {
                        stringResource(R.string.config_model_model_pull_ready_summary, pulledCount, providerName)
                    } else {
                        stringResource(R.string.config_model_model_pull_ready_summary_generic, pulledCount)
                    }
                MaiInlineFeedbackStrip(
                    text = readyText,
                    status = MaiStatus.Success,
                    actionLabel = stringResource(R.string.config_model_model_pull_open_picker),
                    onAction = onOpenPicker,
                    actionStyle = MaiButtonStyle.Secondary,
                )
            } else {
                val promptText: String =
                    if (providerName.isNotEmpty()) {
                        stringResource(R.string.config_model_model_pull_prompt_provider, providerName)
                    } else {
                        stringResource(R.string.config_model_model_pull_prompt_generic)
                    }
                MaiInlineFeedbackStrip(
                    text = promptText,
                    status = MaiStatus.Neutral,
                    icon = MaiIcons.Domain.models,
                    actionLabel = stringResource(R.string.config_model_model_pull_short),
                    onAction = onPullModels,
                    actionStyle = MaiButtonStyle.Secondary,
                )
            }
        }
    }
}

@Composable
private fun ModelCapabilitiesSection(
    form: FormViewState,
    errorPulse: Boolean,
    showRequiredError: Boolean,
    onChange: (FieldPath, JsonElement) -> Unit,
) {
    EditorGroupSection(
        title = stringResource(R.string.config_model_model_section_capabilities_title),
        modified = form.anyModified(MODEL_BASIC_CAPABILITY_PATHS),
        hasError = form.anyError(MODEL_BASIC_CAPABILITY_PATHS, includeInitialRequired = showRequiredError),
    ) {
        if (form.fieldView(PATH_TEMPERATURE) != null || form.fieldView(PATH_MAX_TOKENS) != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                EditorNumberField(
                    view = form.fieldView(PATH_TEMPERATURE),
                    label = stringResource(R.string.config_model_model_temperature_label),
                    onChange = onChange,
                    placeholder = stringResource(R.string.config_model_model_temperature_placeholder),
                    errorPulse = errorPulse,
                    showRequiredError = showRequiredError,
                    modifier = Modifier.weight(1f),
                )
                EditorNumberField(
                    view = form.fieldView(PATH_MAX_TOKENS),
                    label = stringResource(R.string.config_model_model_max_tokens_label),
                    onChange = onChange,
                    allowDecimal = false,
                    placeholder = stringResource(R.string.config_model_model_max_tokens_placeholder),
                    errorPulse = errorPulse,
                    showRequiredError = showRequiredError,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        EditorSwitchRow(
            view = form.fieldView(PATH_VISUAL),
            label = stringResource(R.string.config_model_model_visual_label),
            helperText = stringResource(R.string.config_model_model_visual_hint),
            onChange = onChange,
        )
    }
}

@Composable
private fun ModelPricingSection(
    form: FormViewState,
    errorPulse: Boolean,
    showRequiredError: Boolean,
    onChange: (FieldPath, JsonElement) -> Unit,
) {
    val priceIn: Double? = (form.fieldState(PATH_PRICE_IN)?.current as? JsonPrimitive)?.doubleOrNull
    val priceOut: Double? = (form.fieldState(PATH_PRICE_OUT)?.current as? JsonPrimitive)?.doubleOrNull
    val hasConfiguredPrice: Boolean =
        priceIn != null && priceOut != null && (priceIn > 0.0 || priceOut > 0.0)
    val summaryText: String =
        if (hasConfiguredPrice) {
            stringResource(
                R.string.config_model_price_tag,
                formatCompactPriceValue(checkNotNull(priceIn)),
                formatCompactPriceValue(checkNotNull(priceOut)),
            )
        } else {
            stringResource(R.string.config_model_price_unconfigured)
        }

    EditorGroupSection(
        title = stringResource(R.string.config_model_model_section_pricing_title),
        subtitle = summaryText,
        modified = form.anyModified(MODEL_PRICING_PATHS),
        hasError = form.anyError(MODEL_PRICING_PATHS, includeInitialRequired = showRequiredError),
    ) {
        MaiText(
            text = stringResource(R.string.config_model_model_pricing_unit_hint),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
        if (form.fieldView(PATH_PRICE_IN) != null || form.fieldView(PATH_PRICE_OUT) != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                EditorNumberField(
                    view = form.fieldView(PATH_PRICE_IN),
                    label = stringResource(R.string.config_model_model_price_in_label),
                    onChange = onChange,
                    errorPulse = errorPulse,
                    showRequiredError = showRequiredError,
                    modifier = Modifier.weight(1f),
                )
                EditorNumberField(
                    view = form.fieldView(PATH_PRICE_OUT),
                    label = stringResource(R.string.config_model_model_price_out_label),
                    onChange = onChange,
                    errorPulse = errorPulse,
                    showRequiredError = showRequiredError,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        EditorNumberField(
            view = form.fieldView(PATH_CACHE_PRICE_IN),
            label = stringResource(R.string.config_model_model_cache_price_in_label),
            onChange = onChange,
            helperText = stringResource(R.string.config_model_model_cache_price_hint),
            errorPulse = errorPulse,
            showRequiredError = showRequiredError,
        )
        ModelPricePeriodsEditor(
            view = form.fieldView(PATH_PRICE_PERIODS),
            onChange = onChange,
        )
    }
}

@Composable
private fun ModelAdvancedTabContent(
    editorKey: String,
    form: FormViewState,
    isEmbeddingModel: Boolean,
    extraSchemaPaths: List<FieldPath>,
    extraParamsJsonValid: Boolean,
    errorPulse: Boolean,
    showRequiredError: Boolean,
    onExtraParamsValidityChange: (Boolean) -> Unit,
    onChange: (FieldPath, JsonElement) -> Unit,
) {
    val hasAdvancedOptions: Boolean =
        !isEmbeddingModel && MODEL_ADVANCED_OPTION_PATHS.any { form.fieldView(it) != null }
    val hasExtra: Boolean = form.fieldView(PATH_EXTRA_PARAMS) != null || extraSchemaPaths.isNotEmpty()

    if (hasAdvancedOptions) {
        EditorGroupSection(
            title = stringResource(R.string.config_model_model_section_advanced_options_title),
            modified = form.anyModified(MODEL_ADVANCED_OPTION_PATHS),
            hasError = form.anyError(MODEL_ADVANCED_OPTION_PATHS, includeInitialRequired = showRequiredError),
        ) {
            EditorSwitchRow(
                view = form.fieldView(PATH_SEND_TEMPERATURE),
                label = stringResource(R.string.config_model_model_send_temperature_label),
                helperText = stringResource(R.string.config_model_model_send_temperature_hint),
                onChange = onChange,
            )
            EditorSwitchRow(
                view = form.fieldView(PATH_FORCE_STREAM_MODE),
                label = stringResource(R.string.config_model_model_force_stream_label),
                helperText = stringResource(R.string.config_model_model_force_stream_hint),
                onChange = onChange,
            )
        }
    }

    if (hasExtra) {
        val extraGroupPaths: List<FieldPath> = MODEL_EXTRA_PATHS + extraSchemaPaths
        EditorGroupSection(
            title = stringResource(R.string.config_model_model_section_extra_title),
            subtitle = stringResource(R.string.config_model_model_extra_subtitle),
            modified = form.anyModified(extraGroupPaths),
            hasError = !extraParamsJsonValid || form.anyError(extraGroupPaths, includeInitialRequired = showRequiredError),
        ) {
            if (form.fieldView(PATH_EXTRA_PARAMS) != null) {
                EditorKeyValueSection(
                    form = form,
                    path = PATH_EXTRA_PARAMS,
                    label = null,
                    onChange = onChange,
                    errorPulse = errorPulse,
                    onRawValidityChange = onExtraParamsValidityChange,
                    stateKey = "model_extra_params_$editorKey",
                )
            }
            if (extraSchemaPaths.isNotEmpty()) {
                MaiText(
                    text = stringResource(R.string.config_model_model_other_section_title),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                MaiForm(
                    state = form,
                    showAdvanced = true,
                    onChange = onChange,
                    fieldFilter = { candidate -> candidate.field.path !in CURATED_MODEL_PATHS },
                )
            }
        }
    }
}

/**
 * 远端可用模型自适应选择抽屉：窄屏底部弹出、宽屏右侧滑入，固定顶部搜索框与惰性列表。
 *
 * 点选条目立即回填并收起抽屉，不附带冗余关闭按钮（docs/construction/ui-design-guide.md §5.2 第 1 条）。
 */
@Composable
private fun PulledModelPickerSheet(
    models: List<String>,
    providerName: String,
    selectedIdentifier: String,
    loading: Boolean,
    onRefresh: () -> Unit,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var filterQuery: String by rememberSaveable { mutableStateOf("") }
    val filtered: List<String> =
        remember(models, filterQuery) {
            filterPulledModelIdentifiers(models = models, query = filterQuery)
        }
    val sheetTitle: String =
        if (providerName.isNotEmpty()) {
            "${stringResource(R.string.config_model_model_pull_dialog_title)} · $providerName"
        } else {
            stringResource(R.string.config_model_model_pull_dialog_title)
        }

    MaiEditorSheet(
        visible = true,
        title = sheetTitle,
        onDismiss = onDismiss,
        scrollable = false,
        headerActions = {
            MaiRefreshIconButton(
                refreshing = loading,
                onClick = onRefresh,
                contentDescription = stringResource(R.string.config_model_model_pull_refresh),
                enabled = !loading,
            )
        },
    ) {
        MaiInlineSearchField(
            value = filterQuery,
            onValueChange = { filterQuery = it },
            placeholder = stringResource(R.string.config_model_model_pull_filter),
        )
        MaiText(
            text = stringResource(R.string.config_model_model_pull_count, filtered.size, models.size),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
        if (filtered.isEmpty()) {
            MaiRecessedCard {
                MaiText(
                    text = stringResource(R.string.config_model_model_pull_empty),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                contentPadding = PaddingValues(bottom = MaiSpacing.section),
            ) {
                items(items = filtered, key = { identifier -> identifier }) { identifier ->
                    PulledModelChoiceItem(
                        identifier = identifier,
                        selected = identifier == selectedIdentifier,
                        onClick = { onSelect(identifier) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PulledModelChoiceItem(
    identifier: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val lineWidth = LocalMaiThemeTokens.current.depth.lineWidth
    val (vendorPrefix, shortName) = remember(identifier) { splitModelIdentifier(identifier) }
    val background = if (selected) MaiColor.accent.copy(alpha = 0.12f) else MaiColor.surfaceSunken.copy(alpha = 0.45f)
    val borderColor = if (selected) MaiColor.accent else MaiColor.border.copy(alpha = 0.45f)

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(MaiShape.field)
                .background(background)
                .border(width = lineWidth, color = borderColor, shape = MaiShape.field)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = MaiSpacing.field, vertical = MaiSpacing.inline + 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (vendorPrefix != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MaiTag(
                        text = vendorPrefix,
                        tone = if (selected) MaiTagTone.Accent else MaiTagTone.Muted,
                    )
                    MaiText(
                        text = shortName,
                        role = MaiTextRole.Body,
                        tone = MaiTextTone.Content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                MaiText(
                    text = identifier,
                    role = MaiTextRole.Code,
                    tone = MaiTextTone.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                MaiText(
                    text = identifier,
                    role = MaiTextRole.Code,
                    tone = MaiTextTone.Content,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (selected) {
            MaiIcon(
                ref = MaiIcons.Status.success,
                contentDescription = null,
                tint = MaiColor.accentText,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** 按空格分词不区分大小写筛选远端模型标识。 */
internal fun filterPulledModelIdentifiers(
    models: List<String>,
    query: String,
): List<String> {
    val tokens: List<String> =
        query
            .trim()
            .split(' ')
            .filter { token -> token.isNotEmpty() }
    if (tokens.isEmpty()) {
        return models
    }
    return models.filter { identifier ->
        tokens.all { token -> identifier.contains(token, ignoreCase = true) }
    }
}

/** 将含 `/` 的模型标识分离为厂商前缀与短名称；不含 `/` 时前缀返回 null。 */
internal fun splitModelIdentifier(identifier: String): Pair<String?, String> {
    val slashIndex: Int = identifier.indexOf('/')
    if (slashIndex <= 0 || slashIndex >= identifier.lastIndex) {
        return null to identifier
    }
    return identifier.substring(0, slashIndex) to identifier.substring(slashIndex + 1)
}

@Composable
private fun modelTypeSelectOptions(form: FormViewState): List<MaiSelectOption> {
    val schemaOptions: List<MaiSelectOption> =
        form
            .fieldView(PATH_MODEL_TYPE)
            ?.field
            ?.options
            .orEmpty()
    val llmLabel: String = stringResource(R.string.config_model_type_llm)
    val embeddingLabel: String = stringResource(R.string.config_model_type_embedding)
    val imageEmbeddingLabel: String = stringResource(R.string.config_model_type_image_embedding)
    val vlmLabel: String = stringResource(R.string.config_model_type_vlm)
    val llmDesc: String = stringResource(R.string.config_model_type_llm_desc)
    val embeddingDesc: String = stringResource(R.string.config_model_type_embedding_desc)
    val imageEmbeddingDesc: String = stringResource(R.string.config_model_type_image_embedding_desc)
    val vlmDesc: String = stringResource(R.string.config_model_type_vlm_desc)
    val rawIds: List<String> =
        if (schemaOptions.isNotEmpty()) {
            schemaOptions.map { it.id }
        } else {
            DEFAULT_MODEL_TYPES
        }
    return rawIds.distinct().map { id ->
        val schemaOption: MaiSelectOption? = schemaOptions.firstOrNull { it.id == id }
        val (label, fallbackDesc) =
            when (id) {
                "llm" -> llmLabel to llmDesc
                "embedding" -> embeddingLabel to embeddingDesc
                "image_embedding" -> imageEmbeddingLabel to imageEmbeddingDesc
                "vlm" -> vlmLabel to vlmDesc
                else -> (schemaOption?.label ?: id) to null
            }
        MaiSelectOption(
            id = id,
            label = label,
            description = schemaOption?.description?.takeIf { it.isNotBlank() } ?: fallbackDesc,
        )
    }
}

private const val MODEL_ROOT: String = "model"

private val PATH_API_PROVIDER: FieldPath = FieldPath(listOf(MODEL_ROOT, "api_provider"))
private val PATH_MODEL_TYPE: FieldPath = FieldPath(listOf(MODEL_ROOT, "model_type"))
private val PATH_MODEL_IDENTIFIER: FieldPath = FieldPath(listOf(MODEL_ROOT, "model_identifier"))
private val PATH_NAME: FieldPath = FieldPath(listOf(MODEL_ROOT, "name"))
private val PATH_VISUAL: FieldPath = FieldPath(listOf(MODEL_ROOT, "visual"))
private val PATH_TEMPERATURE: FieldPath = FieldPath(listOf(MODEL_ROOT, "temperature"))
private val PATH_MAX_TOKENS: FieldPath = FieldPath(listOf(MODEL_ROOT, "max_tokens"))
private val PATH_SEND_TEMPERATURE: FieldPath = FieldPath(listOf(MODEL_ROOT, "send_temperature"))
private val PATH_FORCE_STREAM_MODE: FieldPath = FieldPath(listOf(MODEL_ROOT, "force_stream_mode"))
private val PATH_PRICE_IN: FieldPath = FieldPath(listOf(MODEL_ROOT, "price_in"))
private val PATH_PRICE_OUT: FieldPath = FieldPath(listOf(MODEL_ROOT, "price_out"))
private val PATH_CACHE_PRICE_IN: FieldPath = FieldPath(listOf(MODEL_ROOT, "cache_price_in"))
private val PATH_PRICE_PERIODS: FieldPath = FieldPath(listOf(MODEL_ROOT, "price_periods"))
private val PATH_EXTRA_PARAMS: FieldPath = FieldPath(listOf(MODEL_ROOT, "extra_params"))

private val MODEL_IDENTITY_PATHS: List<FieldPath> =
    listOf(PATH_API_PROVIDER, PATH_MODEL_TYPE, PATH_NAME, PATH_MODEL_IDENTIFIER)

private val MODEL_BASIC_CAPABILITY_PATHS: List<FieldPath> =
    listOf(PATH_VISUAL, PATH_TEMPERATURE, PATH_MAX_TOKENS)

private val MODEL_PRICING_PATHS: List<FieldPath> =
    listOf(PATH_PRICE_IN, PATH_PRICE_OUT, PATH_CACHE_PRICE_IN, PATH_PRICE_PERIODS)

private val MODEL_ADVANCED_OPTION_PATHS: List<FieldPath> =
    listOf(PATH_SEND_TEMPERATURE, PATH_FORCE_STREAM_MODE)

private val MODEL_EXTRA_PATHS: List<FieldPath> =
    listOf(PATH_EXTRA_PARAMS)

private val CURATED_MODEL_PATHS: Set<FieldPath> =
    (
        MODEL_IDENTITY_PATHS +
            MODEL_BASIC_CAPABILITY_PATHS +
            MODEL_PRICING_PATHS +
            MODEL_ADVANCED_OPTION_PATHS +
            MODEL_EXTRA_PATHS
    ).toSet()

private val DEFAULT_MODEL_TYPES: List<String> = listOf("llm", "embedding", "image_embedding")
