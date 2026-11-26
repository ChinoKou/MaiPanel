package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiFieldLabelPlacement
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormViewState
import io.github.chinokou.maipanel.core.form.ui.MaiForm
import io.github.chinokou.maipanel.core.ui.state.MaiSubmitFeedback
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.apps.modelmanager.ConfigTestTags
import io.github.chinokou.maipanel.feature.apps.modelmanager.R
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
 * 模型类型与能力开关沿用表单页的可展开下拉与下沉开关样式，拉取可用模型后以可搜索列表弹窗选择。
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
        ) {
            buildList {
                add(
                    EditorTabOption(
                        id = ModelEditorTab.Basic.id,
                        label = basicTabLabel,
                        modified = form.anyModified(basicTabPaths),
                        hasError = form.anyError(basicTabPaths),
                    ),
                )
                if (hasAdvancedContent) {
                    add(
                        EditorTabOption(
                            id = ModelEditorTab.Advanced.id,
                            label = advancedTabLabel,
                            modified = form.anyModified(advancedTabPaths),
                            hasError = form.anyError(advancedTabPaths),
                        ),
                    )
                }
            }
        }

    val requestPullModels: () -> Unit = {
        awaitPullResult = true
        callbacks.onPullModels()
    }

    ModelEditorSubPageScaffold(
        title = pageTitle,
        dirty = hasChanges,
        applyLabel = stringResource(R.string.config_model_apply),
        submitting = editor.submitState is SubmitState.Submitting,
        pageTag = ConfigTestTags.MODEL_EDITOR_PAGE,
        onApply = callbacks.onSave,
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

        if (wide) {
            EditorResponsiveColumns(
                wide = true,
                primaryContent = {
                    ModelBasicTabContent(
                        editor = editor,
                        isEmbeddingModel = isEmbeddingModel,
                        onChange = callbacks.onChange,
                        onPullModels = requestPullModels,
                        onOpenPicker = { pickerOpen = true },
                        onDismissFeedback = callbacks.onDismissFeedback,
                    )
                },
                secondaryContent = {
                    if (hasAdvancedContent) {
                        ModelAdvancedTabContent(
                            form = form,
                            isEmbeddingModel = isEmbeddingModel,
                            extraSchemaPaths = extraSchemaPaths,
                            onChange = callbacks.onChange,
                        )
                    }
                },
            )
        } else if (activeTabId == ModelEditorTab.Advanced.id && hasAdvancedContent) {
            ModelAdvancedTabContent(
                form = form,
                isEmbeddingModel = isEmbeddingModel,
                extraSchemaPaths = extraSchemaPaths,
                onChange = callbacks.onChange,
            )
        } else {
            ModelBasicTabContent(
                editor = editor,
                isEmbeddingModel = isEmbeddingModel,
                onChange = callbacks.onChange,
                onPullModels = requestPullModels,
                onOpenPicker = { pickerOpen = true },
                onDismissFeedback = callbacks.onDismissFeedback,
            )
        }
    }

    if (pickerOpen) {
        val currentIdentifier: String =
            (form.fieldState(PATH_MODEL_IDENTIFIER)?.current as? JsonPrimitive)?.content.orEmpty()
        PulledModelPickerDialog(
            models = editor.pulledModels,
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
    onChange: (FieldPath, JsonElement) -> Unit,
    onPullModels: () -> Unit,
    onOpenPicker: () -> Unit,
    onDismissFeedback: () -> Unit,
) {
    val form: FormViewState = editor.form
    val modelTypeOptions: List<MaiSelectOption> = modelTypeSelectOptions(form)

    EditorGroupSection(
        title = stringResource(R.string.config_model_model_section_basic_title),
        modified = form.anyModified(MODEL_IDENTITY_PATHS),
        hasError = form.anyError(MODEL_IDENTITY_PATHS),
    ) {
        EditorExpandableSelectField(
            view = form.fieldView(PATH_MODEL_TYPE),
            label = stringResource(R.string.config_model_model_type_label),
            options = modelTypeOptions,
            onChange = onChange,
        )

        EditorTextField(
            view = form.fieldView(PATH_NAME),
            label = stringResource(R.string.config_model_model_name_label),
            onChange = onChange,
            placeholder = stringResource(R.string.config_model_model_name_placeholder),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            verticalAlignment = Alignment.Top,
        ) {
            EditorTextField(
                view = form.fieldView(PATH_MODEL_IDENTIFIER),
                label = stringResource(R.string.config_model_model_identifier_label),
                onChange = onChange,
                placeholder = stringResource(R.string.config_model_model_identifier_placeholder),
                modifier = Modifier.weight(1f),
            )
            MaiButton(
                text = stringResource(R.string.config_model_model_pull_short),
                onClick = onPullModels,
                style = MaiButtonStyle.Secondary,
                size = MaiButtonSize.Medium,
                enabled = editor.pullState !is SubmitState.Submitting,
                loading = editor.pullState is SubmitState.Submitting,
                modifier = Modifier.padding(top = MaiSpacing.card + MaiSpacing.inline),
            )
        }

        MaiSubmitFeedback(
            state = editor.pullState,
            onDismiss = onDismissFeedback,
            contentPadding = PaddingValues(0.dp),
            submittingText = stringResource(R.string.config_model_model_pulling),
        )

        if (editor.pulledModels.isNotEmpty()) {
            MaiButton(
                text = stringResource(R.string.config_model_model_pull_choose, editor.pulledModels.size),
                onClick = onOpenPicker,
                style = MaiButtonStyle.Text,
                size = MaiButtonSize.Small,
            )
        }
    }

    if (!isEmbeddingModel && MODEL_BASIC_CAPABILITY_PATHS.any { form.fieldView(it) != null }) {
        ModelCapabilitiesSection(form = form, onChange = onChange)
    }

    if (MODEL_PRICING_PATHS.any { form.fieldView(it) != null }) {
        ModelPricingSection(form = form, onChange = onChange)
    }
}

@Composable
private fun ModelCapabilitiesSection(
    form: FormViewState,
    onChange: (FieldPath, JsonElement) -> Unit,
) {
    EditorGroupSection(
        title = stringResource(R.string.config_model_model_section_capabilities_title),
        modified = form.anyModified(MODEL_BASIC_CAPABILITY_PATHS),
        hasError = form.anyError(MODEL_BASIC_CAPABILITY_PATHS),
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
                    modifier = Modifier.weight(1f),
                )
                EditorNumberField(
                    view = form.fieldView(PATH_MAX_TOKENS),
                    label = stringResource(R.string.config_model_model_max_tokens_label),
                    onChange = onChange,
                    allowDecimal = false,
                    placeholder = stringResource(R.string.config_model_model_max_tokens_placeholder),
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
        hasError = form.anyError(MODEL_PRICING_PATHS),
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
                    modifier = Modifier.weight(1f),
                )
                EditorNumberField(
                    view = form.fieldView(PATH_PRICE_OUT),
                    label = stringResource(R.string.config_model_model_price_out_label),
                    onChange = onChange,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        EditorNumberField(
            view = form.fieldView(PATH_CACHE_PRICE_IN),
            label = stringResource(R.string.config_model_model_cache_price_in_label),
            onChange = onChange,
            helperText = stringResource(R.string.config_model_model_cache_price_hint),
        )
        ModelPricePeriodsEditor(
            view = form.fieldView(PATH_PRICE_PERIODS),
            onChange = onChange,
        )
    }
}

@Composable
private fun ModelAdvancedTabContent(
    form: FormViewState,
    isEmbeddingModel: Boolean,
    extraSchemaPaths: List<FieldPath>,
    onChange: (FieldPath, JsonElement) -> Unit,
) {
    val hasAdvancedOptions: Boolean =
        !isEmbeddingModel && MODEL_ADVANCED_OPTION_PATHS.any { form.fieldView(it) != null }
    val hasExtra: Boolean = form.fieldView(PATH_EXTRA_PARAMS) != null || extraSchemaPaths.isNotEmpty()

    if (hasAdvancedOptions) {
        EditorGroupSection(
            title = stringResource(R.string.config_model_model_section_advanced_options_title),
            modified = form.anyModified(MODEL_ADVANCED_OPTION_PATHS),
            hasError = form.anyError(MODEL_ADVANCED_OPTION_PATHS),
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
            hasError = form.anyError(extraGroupPaths),
        ) {
            if (form.fieldView(PATH_EXTRA_PARAMS) != null) {
                MaiForm(
                    state = form,
                    showAdvanced = true,
                    onChange = onChange,
                    fieldFilter = { candidate -> candidate.field.path == PATH_EXTRA_PARAMS },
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

/** 远端可用模型搜索与选择弹窗：支持关键词筛选、列表滚动与单选回填。 */
@Composable
private fun PulledModelPickerDialog(
    models: List<String>,
    selectedIdentifier: String,
    loading: Boolean,
    onRefresh: () -> Unit,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var filterQuery: String by rememberSaveable { mutableStateOf("") }
    val filtered: List<String> =
        remember(models, filterQuery) {
            val tokens: List<String> =
                filterQuery
                    .trim()
                    .split(' ')
                    .filter { token -> token.isNotEmpty() }
            if (tokens.isEmpty()) {
                models
            } else {
                models.filter { identifier ->
                    tokens.all { token -> identifier.contains(token, ignoreCase = true) }
                }
            }
        }

    MaiDialogContent(
        title = stringResource(R.string.config_model_model_pull_dialog_title),
        onDismiss = onDismiss,
        body = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                MaiTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    label = stringResource(R.string.config_model_model_pull_filter),
                    labelPlacement = MaiFieldLabelPlacement.Above,
                )
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = PICKER_LIST_MAX_HEIGHT)
                            .verticalScroll(rememberScrollState()),
                ) {
                    if (filtered.isEmpty()) {
                        MaiText(
                            text = stringResource(R.string.config_model_model_pull_empty),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                            modifier = Modifier.padding(vertical = MaiSpacing.field),
                        )
                    } else {
                        filtered.forEach { identifier ->
                            val selected: Boolean = identifier == selectedIdentifier
                            MaiListRow(
                                title = identifier,
                                trailing =
                                    if (selected) {
                                        {
                                            MaiIcon(
                                                ref = MaiIcons.Status.success,
                                                contentDescription = null,
                                                tint = MaiColor.accentText,
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                onClick = { onSelect(identifier) },
                            )
                        }
                    }
                }
            }
        },
        buttons = {
            MaiButton(
                text = stringResource(R.string.config_model_model_pull_refresh),
                onClick = onRefresh,
                style = MaiButtonStyle.Text,
                enabled = !loading,
                loading = loading,
            )
            MaiButton(
                text = stringResource(R.string.config_model_close),
                onClick = onDismiss,
                style = MaiButtonStyle.Secondary,
            )
        },
    )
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
private val PICKER_LIST_MAX_HEIGHT = 320.dp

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
    listOf(PATH_MODEL_TYPE, PATH_NAME, PATH_MODEL_IDENTIFIER)

private val MODEL_BASIC_CAPABILITY_PATHS: List<FieldPath> =
    listOf(PATH_VISUAL, PATH_TEMPERATURE, PATH_MAX_TOKENS)

private val MODEL_PRICING_PATHS: List<FieldPath> =
    listOf(PATH_PRICE_IN, PATH_PRICE_OUT, PATH_CACHE_PRICE_IN, PATH_PRICE_PERIODS)

private val MODEL_ADVANCED_OPTION_PATHS: List<FieldPath> =
    listOf(PATH_SEND_TEMPERATURE, PATH_FORCE_STREAM_MODE)

private val MODEL_EXTRA_PATHS: List<FieldPath> =
    listOf(PATH_EXTRA_PARAMS)

private val HIDDEN_MODEL_PATHS: Set<FieldPath> = setOf(PATH_API_PROVIDER)

private val CURATED_MODEL_PATHS: Set<FieldPath> =
    (
        MODEL_IDENTITY_PATHS +
            MODEL_BASIC_CAPABILITY_PATHS +
            MODEL_PRICING_PATHS +
            MODEL_ADVANCED_OPTION_PATHS +
            MODEL_EXTRA_PATHS +
            HIDDEN_MODEL_PATHS
    ).toSet()

private val DEFAULT_MODEL_TYPES: List<String> = listOf("llm", "embedding", "image_embedding")
