package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormFieldView
import io.github.chinokou.maipanel.core.form.model.FormViewState
import io.github.chinokou.maipanel.core.form.ui.MaiExpandableSelect
import io.github.chinokou.maipanel.core.form.ui.MaiForm
import io.github.chinokou.maipanel.core.ui.state.MaiSubmitFeedback
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.apps.modelmanager.ConfigTestTags
import io.github.chinokou.maipanel.feature.apps.modelmanager.R
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.ConfigViolation
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

/** 提供商编辑二级页的回调。 */
internal data class ProviderEditorCallbacks(
    val onChange: (FieldPath, JsonElement) -> Unit,
    val onApplyTemplate: (String) -> Unit,
    val onTestConnection: () -> Unit,
    val onSave: () -> Unit,
    val onDismiss: () -> Unit,
    val onDismissFeedback: () -> Unit,
)

private enum class ProviderEditorTab(
    val id: String,
) {
    Basic("basic"),
    Advanced("advanced"),
}

/**
 * 提供商独立二级编辑页（docs/ARCHITECTURE.md §11.2）。
 *
 * 紧凑宽度按「基础配置」与「高级设置」双分页展示，宽窗口改为双栏并排；
 * 下拉与开关沿用表单页的可展开卡片样式，按模板约束锁定基础地址与单一协议的客户端类型，
 * 客户端类型只接受内置与服务端注册列表。
 */
@Composable
internal fun ProviderEditorPage(
    editor: ProviderEditorUiState,
    wide: Boolean,
    callbacks: ProviderEditorCallbacks,
    modifier: Modifier = Modifier,
    backGuardEnabled: Boolean = true,
) {
    val form: FormViewState = editor.form
    val pageTitle: String =
        if (editor.isNew) {
            stringResource(R.string.config_model_provider_new)
        } else {
            val base: String = stringResource(R.string.config_model_provider_edit)
            val targetName: String = editor.originalName.orEmpty().trim()
            if (targetName.isEmpty()) base else "$base · $targetName"
        }
    val hasChanges: Boolean = form.fields.any { field -> field.modified }

    val extraSchemaPaths: List<FieldPath> =
        remember(form.fields) {
            form.fields.map { it.field.path }.filter { path -> path !in CURATED_PROVIDER_PATHS }
        }
    val basicTabPaths: List<FieldPath> = PROVIDER_BASIC_PATHS
    val advancedTabPaths: List<FieldPath> = PROVIDER_RETRY_AND_ADVANCED_PATHS + extraSchemaPaths
    val hasAdvancedContent: Boolean = advancedTabPaths.any { form.fieldView(it) != null }

    var activeTabId: String by rememberSaveable(editor.originalName) { mutableStateOf(ProviderEditorTab.Basic.id) }
    if (!hasAdvancedContent && activeTabId != ProviderEditorTab.Basic.id) {
        activeTabId = ProviderEditorTab.Basic.id
    }

    var validationAttempted: Boolean by rememberSaveable(editor.originalName) { mutableStateOf(false) }
    var headersJsonValid: Boolean by remember(editor.originalName) { mutableStateOf(true) }
    var queryJsonValid: Boolean by remember(editor.originalName) { mutableStateOf(true) }

    val nameViolationError: String? =
        when (val violation: ConfigViolation? = editor.violation) {
            ConfigViolation.EmptyProviderName,
            is ConfigViolation.DuplicateProviderName,
            -> violationText(violation)

            else -> null
        }
    val baseUrlViolationError: String? =
        when (val violation: ConfigViolation? = editor.violation) {
            ConfigViolation.InvalidProviderInput -> violationText(violation)
            else -> null
        }
    val bannerViolation: ConfigViolation? =
        editor.violation?.takeUnless { violation ->
            violation is ConfigViolation.EmptyProviderName ||
                violation is ConfigViolation.DuplicateProviderName ||
                violation is ConfigViolation.InvalidProviderInput
        }

    val showRequiredError: Boolean = !editor.isNew || validationAttempted
    val hasBasicError: Boolean =
        nameViolationError != null ||
            baseUrlViolationError != null ||
            form.anyError(basicTabPaths, includeInitialRequired = showRequiredError)
    val hasAdvancedError: Boolean =
        !headersJsonValid ||
            !queryJsonValid ||
            form.anyError(advancedTabPaths, includeInitialRequired = showRequiredError)

    val basicTabLabel: String = stringResource(R.string.config_model_editor_tab_basic)
    val advancedTabLabel: String = stringResource(R.string.config_model_editor_tab_advanced)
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
                        id = ProviderEditorTab.Basic.id,
                        label = basicTabLabel,
                        modified = form.anyModified(basicTabPaths),
                        hasError = hasBasicError,
                    ),
                )
                if (hasAdvancedContent) {
                    add(
                        EditorTabOption(
                            id = ProviderEditorTab.Advanced.id,
                            label = advancedTabLabel,
                            modified = form.anyModified(advancedTabPaths),
                            hasError = hasAdvancedError,
                        ),
                    )
                }
            }
        }

    val attemptSave: () -> Unit = {
        validationAttempted = true
        val basicInvalid: Boolean = form.anyError(basicTabPaths, includeInitialRequired = true)
        val advancedInvalid: Boolean =
            !headersJsonValid || !queryJsonValid || form.anyError(advancedTabPaths, includeInitialRequired = true)
        when {
            basicInvalid -> {
                if (!wide) {
                    activeTabId = ProviderEditorTab.Basic.id
                }
            }

            advancedInvalid -> {
                if (!wide && hasAdvancedContent) {
                    activeTabId = ProviderEditorTab.Advanced.id
                }
            }

            else -> {
                callbacks.onSave()
            }
        }
    }

    LaunchedEffect(editor.violation) {
        if ((nameViolationError != null || baseUrlViolationError != null) && !wide) {
            activeTabId = ProviderEditorTab.Basic.id
        }
    }

    ModelEditorSubPageScaffold(
        title = pageTitle,
        dirty = hasChanges,
        applyLabel = stringResource(R.string.config_model_apply),
        submitting = editor.submitState is SubmitState.Submitting,
        pageTag = ConfigTestTags.MODEL_PROVIDER_EDITOR_PAGE,
        onApply = attemptSave,
        onDismiss = callbacks.onDismiss,
        modifier = modifier,
        backGuardEnabled = backGuardEnabled,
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
                    ProviderBasicTabContent(
                        editor = editor,
                        nameViolationError = nameViolationError,
                        baseUrlViolationError = baseUrlViolationError,
                        showRequiredError = showRequiredError,
                        errorPulse = validationAttempted || nameViolationError != null || baseUrlViolationError != null,
                        callbacks = callbacks,
                    )
                },
                secondaryContent = {
                    if (hasAdvancedContent) {
                        ProviderAdvancedTabContent(
                            editorKey = editor.originalName ?: "new",
                            form = form,
                            extraSchemaPaths = extraSchemaPaths,
                            headersJsonValid = headersJsonValid,
                            queryJsonValid = queryJsonValid,
                            errorPulse = validationAttempted,
                            showRequiredError = showRequiredError,
                            onHeadersValidityChange = { valid -> headersJsonValid = valid },
                            onQueryValidityChange = { valid -> queryJsonValid = valid },
                            onChange = callbacks.onChange,
                        )
                    }
                },
            )
        } else if (activeTabId == ProviderEditorTab.Advanced.id && hasAdvancedContent) {
            ProviderAdvancedTabContent(
                editorKey = editor.originalName ?: "new",
                form = form,
                extraSchemaPaths = extraSchemaPaths,
                headersJsonValid = headersJsonValid,
                queryJsonValid = queryJsonValid,
                errorPulse = validationAttempted,
                showRequiredError = showRequiredError,
                onHeadersValidityChange = { valid -> headersJsonValid = valid },
                onQueryValidityChange = { valid -> queryJsonValid = valid },
                onChange = callbacks.onChange,
            )
        } else {
            ProviderBasicTabContent(
                editor = editor,
                nameViolationError = nameViolationError,
                baseUrlViolationError = baseUrlViolationError,
                showRequiredError = showRequiredError,
                errorPulse = validationAttempted || nameViolationError != null || baseUrlViolationError != null,
                callbacks = callbacks,
            )
        }
    }
}

@Composable
private fun ProviderBasicTabContent(
    editor: ProviderEditorUiState,
    nameViolationError: String?,
    baseUrlViolationError: String?,
    showRequiredError: Boolean,
    errorPulse: Boolean,
    callbacks: ProviderEditorCallbacks,
) {
    val form: FormViewState = editor.form

    if (editor.templates.isNotEmpty()) {
        EditorGroupSection(
            title = stringResource(R.string.config_model_provider_section_template_title),
        ) {
            ProviderTemplateSelectorBar(
                originalName = editor.originalName,
                templates = editor.templates,
                selectedTemplateId = editor.selectedTemplateId,
                onApplyTemplate = callbacks.onApplyTemplate,
            )
        }
    }

    val connectionPaths: List<FieldPath> = listOf(PATH_NAME, PATH_CLIENT_TYPE, PATH_BASE_URL, PATH_API_KEY)
    val connectionHasError: Boolean =
        nameViolationError != null ||
            baseUrlViolationError != null ||
            form.anyError(connectionPaths, includeInitialRequired = showRequiredError)
    EditorGroupSection(
        title = stringResource(R.string.config_model_provider_section_basic_title),
        modified = form.anyModified(connectionPaths),
        hasError = connectionHasError,
        trailing =
            if (!editor.isNew) {
                {
                    MaiCompactActionButton(
                        icon = MaiIcons.Action.test,
                        contentDescription = stringResource(R.string.config_model_test_connection),
                        onClick = callbacks.onTestConnection,
                        loading = editor.connection is ConnectionTestUiState.Running,
                        tint = MaiColor.accentText,
                    )
                }
            } else {
                null
            },
    ) {
        EditorTextField(
            view = form.fieldView(PATH_NAME),
            label = stringResource(R.string.config_model_provider_name_label),
            onChange = callbacks.onChange,
            placeholder = stringResource(R.string.config_model_provider_name_placeholder),
            errorOverride = nameViolationError,
            errorPulse = errorPulse,
            showRequiredError = showRequiredError,
        )

        ProviderClientTypeControl(
            editor = editor,
            errorPulse = errorPulse,
            showRequiredError = showRequiredError,
            onChange = callbacks.onChange,
        )

        EditorTextField(
            view = form.fieldView(PATH_BASE_URL),
            label = stringResource(R.string.config_model_provider_base_url_label),
            onChange = callbacks.onChange,
            placeholder = stringResource(R.string.config_model_provider_base_url_placeholder),
            helperText =
                if (editor.isBaseUrlLocked) {
                    stringResource(R.string.config_model_provider_base_url_locked_hint)
                } else {
                    null
                },
            enabledOverride = !editor.isBaseUrlLocked && form.fieldView(PATH_BASE_URL)?.state?.editable != false,
            errorOverride = baseUrlViolationError,
            errorPulse = errorPulse,
            showRequiredError = showRequiredError,
        )

        EditorSecretField(
            view = form.fieldView(PATH_API_KEY),
            label = stringResource(R.string.config_model_provider_api_key_label),
            hasStoredSecret = editor.hasStoredKey,
            resetKey = editor.originalName,
            onChange = callbacks.onChange,
            placeholder = stringResource(R.string.config_model_provider_api_key_placeholder),
            errorPulse = errorPulse,
            showRequiredError = showRequiredError,
        )

        if (!editor.isNew) {
            ConnectionTestResult(editor.connection)
        }
    }

    val hasAuthFields: Boolean =
        listOf(PATH_AUTH_TYPE, PATH_AUTH_HEADER_NAME, PATH_AUTH_HEADER_PREFIX, PATH_AUTH_QUERY_NAME)
            .any { form.fieldView(it) != null }
    if (hasAuthFields) {
        ProviderAuthSection(
            form = form,
            errorPulse = errorPulse,
            showRequiredError = showRequiredError,
            onChange = callbacks.onChange,
        )
    }
}

@Composable
private fun ProviderTemplateSelectorBar(
    originalName: String?,
    templates: List<ProviderTemplateUi>,
    selectedTemplateId: String?,
    onApplyTemplate: (String) -> Unit,
) {
    val customOptionLabel: String = stringResource(R.string.config_model_provider_template_none)
    val customOptionDesc: String = stringResource(R.string.config_model_provider_template_none_desc)
    val options: List<MaiSelectOption> =
        remember(templates, customOptionLabel, customOptionDesc) {
            listOf(
                MaiSelectOption(
                    id = "",
                    label = customOptionLabel,
                    description = customOptionDesc,
                ),
            ) +
                templates.map { template ->
                    MaiSelectOption(
                        id = template.id,
                        label = "${template.displayName} (${template.clientType})",
                        description = template.baseUrl,
                    )
                }
        }
    val selectedTemplate: ProviderTemplateUi? =
        selectedTemplateId?.let { id -> templates.firstOrNull { template -> template.id == id } }
    val subtitleText: String =
        selectedTemplate?.baseUrl ?: stringResource(R.string.config_model_provider_template_custom_hint)

    MaiExpandableSelect(
        title = stringResource(R.string.config_model_provider_template),
        subtitle = subtitleText,
        options = options,
        selectedId = selectedTemplateId ?: "",
        onSelect = onApplyTemplate,
        summaryMaxWidth = 180.dp,
        stateKey = "provider_template_${originalName ?: "new"}",
    )
}

@Composable
private fun ProviderClientTypeControl(
    editor: ProviderEditorUiState,
    errorPulse: Boolean,
    showRequiredError: Boolean,
    onChange: (FieldPath, JsonElement) -> Unit,
) {
    val view: FormFieldView = editor.form.fieldView(PATH_CLIENT_TYPE) ?: return
    val openAiDesc: String = stringResource(R.string.config_model_provider_client_type_desc_openai)
    val openAiResponsesDesc: String = stringResource(R.string.config_model_provider_client_type_desc_openai_responses)
    val geminiDesc: String = stringResource(R.string.config_model_provider_client_type_desc_gemini)
    val options: List<MaiSelectOption> =
        editor.clientTypeOptions.map { item ->
            val label: String =
                if (item.ownerPluginId != null) {
                    "${item.id} (${item.ownerPluginId})"
                } else {
                    item.id
                }
            val resolvedDescription: String? =
                item.description?.takeIf { it.isNotBlank() }
                    ?: when {
                        item.ownerPluginId != null -> {
                            stringResource(R.string.config_model_provider_client_type_desc_plugin, item.ownerPluginId)
                        }

                        item.id == "openai" -> {
                            openAiDesc
                        }

                        item.id == "openai_responses" -> {
                            openAiResponsesDesc
                        }

                        item.id == "gemini" -> {
                            geminiDesc
                        }

                        else -> {
                            null
                        }
                    }
            MaiSelectOption(
                id = item.id,
                label = label,
                description = resolvedDescription,
            )
        }
    val currentClientType: String = (view.state.current as? JsonPrimitive)?.content.orEmpty()
    val selectedDescription: String? = options.firstOrNull { it.id == currentClientType }?.description
    val locked: Boolean = editor.isClientTypeLocked
    val lockedHint: String = stringResource(R.string.config_model_provider_client_type_locked_hint)
    val subtitleText: String? =
        if (locked) {
            selectedDescription?.let { desc -> "$lockedHint · $desc" } ?: lockedHint
        } else {
            selectedDescription
        }
    val infoDetails: List<String> =
        buildList {
            selectedDescription?.let(::add)
            if (locked) {
                add(lockedHint)
            }
            view.field.description?.let(::add)
        }

    EditorExpandableSelectField(
        view = view,
        label = stringResource(R.string.config_model_provider_client_type_label),
        options = options,
        onChange = onChange,
        subtitle = subtitleText,
        infoDetails = infoDetails,
        enabledOverride = !locked && view.state.editable,
        allowCurrentFallback = editor.selectedTemplateId == null,
        errorPulse = errorPulse,
        showRequiredError = showRequiredError,
    )
}

@Composable
private fun ProviderAuthSection(
    form: FormViewState,
    errorPulse: Boolean,
    showRequiredError: Boolean,
    onChange: (FieldPath, JsonElement) -> Unit,
) {
    val currentAuthType: String =
        (form.fieldState(PATH_AUTH_TYPE)?.current as? JsonPrimitive)?.content.orEmpty().ifBlank { DEFAULT_AUTH_TYPE }
    val authOptions: List<MaiSelectOption> =
        listOf(
            MaiSelectOption(
                id = "bearer",
                label = stringResource(R.string.config_model_provider_auth_bearer_short),
                description = stringResource(R.string.config_model_provider_auth_bearer_desc),
            ),
            MaiSelectOption(
                id = "header",
                label = stringResource(R.string.config_model_provider_auth_header_short),
                description = stringResource(R.string.config_model_provider_auth_header_desc),
            ),
            MaiSelectOption(
                id = "query",
                label = stringResource(R.string.config_model_provider_auth_query_short),
                description = stringResource(R.string.config_model_provider_auth_query_desc),
            ),
            MaiSelectOption(
                id = "none",
                label = stringResource(R.string.config_model_provider_auth_none_short),
                description = stringResource(R.string.config_model_provider_auth_none_desc),
            ),
        )

    val authPaths: List<FieldPath> =
        listOf(PATH_AUTH_TYPE, PATH_AUTH_HEADER_NAME, PATH_AUTH_HEADER_PREFIX, PATH_AUTH_QUERY_NAME)
    EditorGroupSection(
        title = stringResource(R.string.config_model_provider_section_auth_title),
        modified = form.anyModified(authPaths),
        hasError = form.anyError(authPaths, includeInitialRequired = showRequiredError),
    ) {
        EditorExpandableSelectField(
            view = form.fieldView(PATH_AUTH_TYPE),
            label = stringResource(R.string.config_model_provider_auth_type_label),
            options = authOptions,
            onChange = onChange,
            errorPulse = errorPulse,
            showRequiredError = showRequiredError,
        )
        AnimatedVisibility(visible = currentAuthType == "header") {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                EditorTextField(
                    view = form.fieldView(PATH_AUTH_HEADER_NAME),
                    label = stringResource(R.string.config_model_provider_auth_header_name_label),
                    onChange = onChange,
                    errorPulse = errorPulse,
                    showRequiredError = showRequiredError,
                )
                EditorTextField(
                    view = form.fieldView(PATH_AUTH_HEADER_PREFIX),
                    label = stringResource(R.string.config_model_provider_auth_header_prefix_label),
                    onChange = onChange,
                    helperText = stringResource(R.string.config_model_provider_auth_header_prefix_hint),
                    errorPulse = errorPulse,
                    showRequiredError = showRequiredError,
                )
            }
        }
        AnimatedVisibility(visible = currentAuthType == "query") {
            EditorTextField(
                view = form.fieldView(PATH_AUTH_QUERY_NAME),
                label = stringResource(R.string.config_model_provider_auth_query_name_label),
                onChange = onChange,
                errorPulse = errorPulse,
                showRequiredError = showRequiredError,
            )
        }
    }
}

@Composable
private fun ProviderAdvancedTabContent(
    editorKey: String,
    form: FormViewState,
    extraSchemaPaths: List<FieldPath>,
    headersJsonValid: Boolean,
    queryJsonValid: Boolean,
    errorPulse: Boolean,
    showRequiredError: Boolean,
    onHeadersValidityChange: (Boolean) -> Unit,
    onQueryValidityChange: (Boolean) -> Unit,
    onChange: (FieldPath, JsonElement) -> Unit,
) {
    val retryPaths: List<FieldPath> = listOf(PATH_TIMEOUT, PATH_MAX_RETRY, PATH_RETRY_INTERVAL)
    val protocolPaths: List<FieldPath> =
        listOf(
            PATH_MODEL_LIST_ENDPOINT,
            PATH_REASONING_PARSE_MODE,
            PATH_TOOL_ARGUMENT_PARSE_MODE,
            PATH_ORGANIZATION,
            PATH_PROJECT,
        )
    val paramPaths: List<FieldPath> = listOf(PATH_DEFAULT_HEADERS, PATH_DEFAULT_QUERY)

    if (retryPaths.any { form.fieldView(it) != null }) {
        EditorGroupSection(
            title = stringResource(R.string.config_model_provider_section_retry_title),
            modified = form.anyModified(retryPaths),
            hasError = form.anyError(retryPaths, includeInitialRequired = showRequiredError),
        ) {
            if (form.fieldView(PATH_TIMEOUT) != null || form.fieldView(PATH_MAX_RETRY) != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    EditorNumberField(
                        view = form.fieldView(PATH_TIMEOUT),
                        label = stringResource(R.string.config_model_provider_timeout_label),
                        onChange = onChange,
                        errorPulse = errorPulse,
                        showRequiredError = showRequiredError,
                        modifier = Modifier.weight(1f),
                    )
                    EditorNumberField(
                        view = form.fieldView(PATH_MAX_RETRY),
                        label = stringResource(R.string.config_model_provider_max_retry_label),
                        onChange = onChange,
                        errorPulse = errorPulse,
                        showRequiredError = showRequiredError,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            EditorNumberField(
                view = form.fieldView(PATH_RETRY_INTERVAL),
                label = stringResource(R.string.config_model_provider_retry_interval_label),
                onChange = onChange,
                errorPulse = errorPulse,
                showRequiredError = showRequiredError,
            )
        }
    }

    if (protocolPaths.any { form.fieldView(it) != null }) {
        val reasoningOptions: List<MaiSelectOption> = reasoningModeSelectOptions(form)
        val toolOptions: List<MaiSelectOption> = toolModeSelectOptions(form)

        EditorGroupSection(
            title = stringResource(R.string.config_model_provider_section_advanced_title),
            modified = form.anyModified(protocolPaths),
            hasError = form.anyError(protocolPaths, includeInitialRequired = showRequiredError),
        ) {
            EditorTextField(
                view = form.fieldView(PATH_MODEL_LIST_ENDPOINT),
                label = stringResource(R.string.config_model_provider_model_list_endpoint_label),
                onChange = onChange,
                errorPulse = errorPulse,
                showRequiredError = showRequiredError,
            )
            EditorExpandableSelectField(
                view = form.fieldView(PATH_REASONING_PARSE_MODE),
                label = stringResource(R.string.config_model_provider_reasoning_mode_label),
                options = reasoningOptions,
                onChange = onChange,
                errorPulse = errorPulse,
                showRequiredError = showRequiredError,
            )
            EditorExpandableSelectField(
                view = form.fieldView(PATH_TOOL_ARGUMENT_PARSE_MODE),
                label = stringResource(R.string.config_model_provider_tool_mode_label),
                options = toolOptions,
                onChange = onChange,
                errorPulse = errorPulse,
                showRequiredError = showRequiredError,
            )
            if (form.fieldView(PATH_ORGANIZATION) != null || form.fieldView(PATH_PROJECT) != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    EditorTextField(
                        view = form.fieldView(PATH_ORGANIZATION),
                        label = stringResource(R.string.config_model_provider_organization_label),
                        onChange = onChange,
                        errorPulse = errorPulse,
                        showRequiredError = showRequiredError,
                        modifier = Modifier.weight(1f),
                    )
                    EditorTextField(
                        view = form.fieldView(PATH_PROJECT),
                        label = stringResource(R.string.config_model_provider_project_label),
                        onChange = onChange,
                        errorPulse = errorPulse,
                        showRequiredError = showRequiredError,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    if (paramPaths.any { form.fieldView(it) != null } || extraSchemaPaths.isNotEmpty()) {
        val allParamPaths: List<FieldPath> = paramPaths + extraSchemaPaths
        EditorGroupSection(
            title = stringResource(R.string.config_model_provider_section_params_title),
            modified = form.anyModified(allParamPaths),
            hasError =
                !headersJsonValid ||
                    !queryJsonValid ||
                    form.anyError(allParamPaths, includeInitialRequired = showRequiredError),
        ) {
            EditorKeyValueSection(
                form = form,
                path = PATH_DEFAULT_HEADERS,
                label = stringResource(R.string.config_model_provider_default_headers_label),
                onChange = onChange,
                errorPulse = errorPulse,
                onRawValidityChange = onHeadersValidityChange,
                stateKey = "provider_headers_$editorKey",
            )
            EditorKeyValueSection(
                form = form,
                path = PATH_DEFAULT_QUERY,
                label = stringResource(R.string.config_model_provider_default_query_label),
                onChange = onChange,
                errorPulse = errorPulse,
                onRawValidityChange = onQueryValidityChange,
                stateKey = "provider_query_$editorKey",
            )
            if (extraSchemaPaths.isNotEmpty()) {
                MaiText(
                    text = stringResource(R.string.config_model_provider_extra_section_title),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                MaiForm(
                    state = form,
                    showAdvanced = true,
                    onChange = onChange,
                    fieldFilter = { candidate -> candidate.field.path !in CURATED_PROVIDER_PATHS },
                )
            }
        }
    }
}

@Composable
private fun reasoningModeSelectOptions(form: FormViewState): List<MaiSelectOption> {
    val schemaOptions: List<MaiSelectOption> =
        form
            .fieldView(PATH_REASONING_PARSE_MODE)
            ?.field
            ?.options
            .orEmpty()
    val rawIds: List<String> =
        if (schemaOptions.isNotEmpty()) schemaOptions.map { it.id } else DEFAULT_REASONING_MODES
    val autoDesc: String = stringResource(R.string.config_model_provider_reasoning_auto_desc)
    val nativeDesc: String = stringResource(R.string.config_model_provider_reasoning_native_desc)
    val thinkTagDesc: String = stringResource(R.string.config_model_provider_reasoning_think_tag_desc)
    val noneDesc: String = stringResource(R.string.config_model_provider_reasoning_none_desc)
    return rawIds.distinct().map { id ->
        val schemaOption: MaiSelectOption? = schemaOptions.firstOrNull { it.id == id }
        val fallbackDesc: String? =
            when (id) {
                "auto" -> autoDesc
                "native" -> nativeDesc
                "think_tag" -> thinkTagDesc
                "none" -> noneDesc
                else -> null
            }
        MaiSelectOption(
            id = id,
            label = schemaOption?.label ?: id,
            description = schemaOption?.description?.takeIf { it.isNotBlank() } ?: fallbackDesc,
        )
    }
}

@Composable
private fun toolModeSelectOptions(form: FormViewState): List<MaiSelectOption> {
    val schemaOptions: List<MaiSelectOption> =
        form
            .fieldView(PATH_TOOL_ARGUMENT_PARSE_MODE)
            ?.field
            ?.options
            .orEmpty()
    val rawIds: List<String> =
        if (schemaOptions.isNotEmpty()) schemaOptions.map { it.id } else DEFAULT_TOOL_MODES
    val autoDesc: String = stringResource(R.string.config_model_provider_tool_auto_desc)
    val strictDesc: String = stringResource(R.string.config_model_provider_tool_strict_desc)
    val repairDesc: String = stringResource(R.string.config_model_provider_tool_repair_desc)
    val doubleDecodeDesc: String = stringResource(R.string.config_model_provider_tool_double_decode_desc)
    return rawIds.distinct().map { id ->
        val schemaOption: MaiSelectOption? = schemaOptions.firstOrNull { it.id == id }
        val fallbackDesc: String? =
            when (id) {
                "auto" -> autoDesc
                "strict" -> strictDesc
                "repair" -> repairDesc
                "double_decode" -> doubleDecodeDesc
                else -> null
            }
        MaiSelectOption(
            id = id,
            label = schemaOption?.label ?: id,
            description = schemaOption?.description?.takeIf { it.isNotBlank() } ?: fallbackDesc,
        )
    }
}

private const val PROVIDER_ROOT: String = "provider"
private const val DEFAULT_AUTH_TYPE: String = "bearer"

private val PATH_NAME: FieldPath = FieldPath(listOf(PROVIDER_ROOT, "name"))
private val PATH_CLIENT_TYPE: FieldPath = FieldPath(listOf(PROVIDER_ROOT, "client_type"))
private val PATH_BASE_URL: FieldPath = FieldPath(listOf(PROVIDER_ROOT, "base_url"))
private val PATH_API_KEY: FieldPath = FieldPath(listOf(PROVIDER_ROOT, "api_key"))
private val PATH_AUTH_TYPE: FieldPath = FieldPath(listOf(PROVIDER_ROOT, "auth_type"))
private val PATH_AUTH_HEADER_NAME: FieldPath = FieldPath(listOf(PROVIDER_ROOT, "auth_header_name"))
private val PATH_AUTH_HEADER_PREFIX: FieldPath = FieldPath(listOf(PROVIDER_ROOT, "auth_header_prefix"))
private val PATH_AUTH_QUERY_NAME: FieldPath = FieldPath(listOf(PROVIDER_ROOT, "auth_query_name"))
private val PATH_TIMEOUT: FieldPath = FieldPath(listOf(PROVIDER_ROOT, "timeout"))
private val PATH_MAX_RETRY: FieldPath = FieldPath(listOf(PROVIDER_ROOT, "max_retry"))
private val PATH_RETRY_INTERVAL: FieldPath = FieldPath(listOf(PROVIDER_ROOT, "retry_interval"))
private val PATH_MODEL_LIST_ENDPOINT: FieldPath = FieldPath(listOf(PROVIDER_ROOT, "model_list_endpoint"))
private val PATH_REASONING_PARSE_MODE: FieldPath = FieldPath(listOf(PROVIDER_ROOT, "reasoning_parse_mode"))
private val PATH_TOOL_ARGUMENT_PARSE_MODE: FieldPath = FieldPath(listOf(PROVIDER_ROOT, "tool_argument_parse_mode"))
private val PATH_ORGANIZATION: FieldPath = FieldPath(listOf(PROVIDER_ROOT, "organization"))
private val PATH_PROJECT: FieldPath = FieldPath(listOf(PROVIDER_ROOT, "project"))
private val PATH_DEFAULT_HEADERS: FieldPath = FieldPath(listOf(PROVIDER_ROOT, "default_headers"))
private val PATH_DEFAULT_QUERY: FieldPath = FieldPath(listOf(PROVIDER_ROOT, "default_query"))

private val PROVIDER_BASIC_PATHS: List<FieldPath> =
    listOf(
        PATH_NAME,
        PATH_CLIENT_TYPE,
        PATH_BASE_URL,
        PATH_API_KEY,
        PATH_AUTH_TYPE,
        PATH_AUTH_HEADER_NAME,
        PATH_AUTH_HEADER_PREFIX,
        PATH_AUTH_QUERY_NAME,
    )

private val PROVIDER_RETRY_AND_ADVANCED_PATHS: List<FieldPath> =
    listOf(
        PATH_TIMEOUT,
        PATH_MAX_RETRY,
        PATH_RETRY_INTERVAL,
        PATH_MODEL_LIST_ENDPOINT,
        PATH_REASONING_PARSE_MODE,
        PATH_TOOL_ARGUMENT_PARSE_MODE,
        PATH_ORGANIZATION,
        PATH_PROJECT,
        PATH_DEFAULT_HEADERS,
        PATH_DEFAULT_QUERY,
    )

private val CURATED_PROVIDER_PATHS: Set<FieldPath> =
    (PROVIDER_BASIC_PATHS + PROVIDER_RETRY_AND_ADVANCED_PATHS).toSet()

private val DEFAULT_REASONING_MODES: List<String> = listOf("auto", "native", "think_tag", "none")
private val DEFAULT_TOOL_MODES: List<String> = listOf("auto", "strict", "repair", "double_decode")
