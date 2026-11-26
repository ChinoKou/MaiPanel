package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiFieldLabelPlacement
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiSecretField
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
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
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.ConfigViolation
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_ADAPTER_ANYSEARCH
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_ADAPTER_DEEPSEEK
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_ADAPTER_EXA
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_ADAPTER_FIRECRAWL
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_ADAPTER_STEPSEARCH_MCP
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_ADAPTER_TAVILY
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_CONNECTION_CUSTOM
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_CONNECTION_PROVIDER_PREFIX
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.webAdapterOfficialBaseUrl

/** 联网服务编辑浮层的回调。 */
internal data class WebSearchEditorCallbacks(
    val onFieldChange: (WebEditorField, String) -> Unit,
    val onApiKeyChange: (String) -> Unit,
    val onSave: () -> Unit,
    val onDismiss: () -> Unit,
    val onDismissFeedback: () -> Unit,
)

/** 联网服务编辑浮层：直接沿用设置项列表排版，并在顶栏完成按钮左侧提供高级开关。 */
@Composable
internal fun WebSearchEditorSheet(
    editor: WebEditorUiState,
    callbacks: WebSearchEditorCallbacks,
) {
    val submitting: Boolean = editor.submitState is SubmitState.Submitting
    var showAdvanced: Boolean by rememberSaveable(editor.originalName ?: "new") { mutableStateOf(false) }

    LaunchedEffect(editor.violation) {
        if (editor.violation == ConfigViolation.InvalidWebTimeout) {
            showAdvanced = true
        }
    }

    val violation: ConfigViolation? = editor.violation
    val nameError: String? =
        if (violation is ConfigViolation.InvalidWebServiceName || violation is ConfigViolation.WebServiceInUse) {
            violationText(violation)
        } else {
            null
        }
    val serverRefError: String? =
        if (violation == ConfigViolation.InvalidWebServerRef) {
            violationText(violation)
        } else {
            null
        }
    val apiKeyError: String? =
        if (violation is ConfigViolation.InvalidWebApiKey && !violation.fromProvider) {
            violationText(violation)
        } else {
            null
        }
    val baseUrlError: String? =
        if (violation == ConfigViolation.InvalidWebBaseUrl) {
            violationText(violation)
        } else {
            null
        }
    val timeoutError: String? =
        if (violation == ConfigViolation.InvalidWebTimeout) {
            violationText(violation)
        } else {
            null
        }
    val unmappedViolation: ConfigViolation? =
        if (violation != null &&
            nameError == null &&
            serverRefError == null &&
            apiKeyError == null &&
            baseUrlError == null &&
            timeoutError == null
        ) {
            violation
        } else {
            null
        }

    MaiEditorSheet(
        visible = true,
        title =
            stringResource(
                if (editor.isNew) R.string.config_model_web_new else R.string.config_model_web_edit,
            ),
        onDismiss = callbacks.onDismiss,
        confirmLabel = stringResource(R.string.config_model_apply),
        onConfirm = callbacks.onSave,
        confirmEnabled = !submitting,
        dismissOnConfirm = false,
        dirty = editor.dirty,
        headerActions = {
            MaiInlineSwitch(
                checked = showAdvanced,
                onCheckedChange = { checked -> showAdvanced = checked },
                label = stringResource(io.github.chinokou.maipanel.core.ui.R.string.mai_editor_advanced),
                enabled = !submitting,
                compact = true,
                modifier = Modifier.testTag(ConfigTestTags.MODEL_WEB_ADVANCED),
            )
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            MaiTextField(
                value = editor.name,
                onValueChange = { value -> callbacks.onFieldChange(WebEditorField.OriginalName, value) },
                label = stringResource(R.string.config_model_web_name),
                placeholder = stringResource(R.string.config_model_web_name_placeholder),
                errorText = nameError,
                enabled = !submitting && !editor.isAssigned,
                labelPlacement = MaiFieldLabelPlacement.Above,
            )

            MaiExpandableSelect(
                title = stringResource(R.string.config_model_web_adapter),
                options = webAdapterOptions(),
                selectedId = editor.adapter,
                onSelect = { value -> callbacks.onFieldChange(WebEditorField.Adapter, value) },
                enabled = !submitting,
                stateKey = "web_editor_adapter_${editor.originalName ?: "new"}",
            )

            if (editor.adapter == WEB_ADAPTER_STEPSEARCH_MCP) {
                WebMcpConnectionSection(
                    editor = editor,
                    serverRefError = serverRefError,
                    submitting = submitting,
                    onServerRefChange = { value -> callbacks.onFieldChange(WebEditorField.ServerRef, value) },
                )
            } else {
                if (editor.adapter == WEB_ADAPTER_DEEPSEEK) {
                    WebDeepSeekSourceSection(
                        editor = editor,
                        submitting = submitting,
                        onSourceChange = { value -> callbacks.onFieldChange(WebEditorField.ConnectionSource, value) },
                    )
                }
                if (editor.adapter != WEB_ADAPTER_DEEPSEEK || editor.selectedDeepSeekProvider == null) {
                    WebHttpCredentialsFields(
                        editor = editor,
                        submitting = submitting,
                        apiKeyError = apiKeyError,
                        baseUrlError = baseUrlError,
                        onApiKeyChange = callbacks.onApiKeyChange,
                        onBaseUrlChange = { value -> callbacks.onFieldChange(WebEditorField.BaseUrl, value) },
                    )
                }
            }

            AnimatedVisibility(
                visible = showAdvanced,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                ) {
                    MaiTextField(
                        value = editor.timeout,
                        onValueChange = { raw ->
                            callbacks.onFieldChange(WebEditorField.Timeout, filterTimeoutInput(raw))
                        },
                        label = stringResource(R.string.config_model_web_timeout),
                        placeholder = DEFAULT_TIMEOUT_PLACEHOLDER,
                        helperText = stringResource(R.string.config_model_web_timeout_hint),
                        errorText = timeoutError,
                        enabled = !submitting,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        labelPlacement = MaiFieldLabelPlacement.Above,
                    )

                    if (editor.adapter == WEB_ADAPTER_TAVILY) {
                        MaiExpandableSelect(
                            title = stringResource(R.string.config_model_web_search_depth),
                            options = tavilySearchDepthOptions(),
                            selectedId = editor.searchDepth,
                            onSelect = { value -> callbacks.onFieldChange(WebEditorField.SearchDepth, value) },
                            enabled = !submitting,
                            advanced = true,
                            stateKey = "web_editor_search_depth_${editor.originalName ?: "new"}",
                        )

                        MaiExpandableSelect(
                            title = stringResource(R.string.config_model_web_extract_depth),
                            options = tavilyExtractDepthOptions(),
                            selectedId = editor.extractDepth,
                            onSelect = { value -> callbacks.onFieldChange(WebEditorField.ExtractDepth, value) },
                            enabled = !submitting,
                            advanced = true,
                            stateKey = "web_editor_extract_depth_${editor.originalName ?: "new"}",
                        )
                    }
                }
            }

            if (unmappedViolation != null) {
                MaiBanner(
                    title = violationText(unmappedViolation),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WebMcpConnectionSection(
    editor: WebEditorUiState,
    serverRefError: String?,
    submitting: Boolean,
    onServerRefChange: (String) -> Unit,
) {
    MaiTextField(
        value = editor.serverRef,
        onValueChange = onServerRefChange,
        label = stringResource(R.string.config_model_web_server_ref),
        placeholder = stringResource(R.string.config_model_web_server_ref_placeholder),
        helperText = stringResource(R.string.config_model_web_mcp_hint),
        errorText = serverRefError,
        enabled = !submitting,
        labelPlacement = MaiFieldLabelPlacement.Above,
    )

    if (editor.mcpServersLoading) {
        MaiText(
            text = stringResource(R.string.config_model_web_mcp_loading),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
    }

    if (editor.mcpServerOptions.isNotEmpty()) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
        ) {
            MaiText(
                text = stringResource(R.string.config_model_web_mcp_candidates),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                editor.mcpServerOptions.forEach { option ->
                    val selected: Boolean = option == editor.serverRef.trim()
                    MaiSurface(
                        kind = MaiSurfaceKind.Screen,
                        shape = MaiShape.pill,
                        modifier =
                            Modifier
                                .clip(MaiShape.pill)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) MaiColor.accent else MaiColor.border,
                                    shape = MaiShape.pill,
                                ).clickable(enabled = !submitting, role = Role.Button) {
                                    onServerRefChange(option)
                                },
                        contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = MaiSpacing.inline / 2),
                    ) {
                        MaiText(
                            text = option,
                            role = MaiTextRole.Caption,
                            tone = if (selected) MaiTextTone.AccentText else MaiTextTone.Content,
                        )
                    }
                }
            }
        }
    }

    editor.mcpNoticeKind?.let { noticeKind ->
        val baseMessage: String =
            stringResource(
                when (noticeKind) {
                    WebMcpNoticeKind.Disabled -> R.string.config_model_web_mcp_disabled
                    WebMcpNoticeKind.NoServers -> R.string.config_model_web_mcp_empty
                    WebMcpNoticeKind.LoadFailed -> R.string.config_model_web_mcp_failed
                },
            )
        val message: String =
            if (noticeKind == WebMcpNoticeKind.LoadFailed && !editor.mcpNoticeDetail.isNullOrBlank()) {
                "$baseMessage（${editor.mcpNoticeDetail}）"
            } else {
                baseMessage
            }
        MaiBanner(
            title = message,
            status = MaiStatus.Warning,
        )
    }
}

@Composable
private fun WebDeepSeekSourceSection(
    editor: WebEditorUiState,
    submitting: Boolean,
    onSourceChange: (String) -> Unit,
) {
    val customLabel: String = stringResource(R.string.config_model_web_source_custom)
    val customDesc: String = stringResource(R.string.config_model_web_source_custom_desc)
    val officialUrl: String = webAdapterOfficialBaseUrl(WEB_ADAPTER_DEEPSEEK)
    val missingKeySuffix: String = stringResource(R.string.config_model_key_absent)

    val sourceOptions: List<MaiSelectOption> =
        buildList {
            editor.deepSeekProviders.forEach { provider ->
                val urlText: String = provider.baseUrl.ifBlank { officialUrl }
                val desc: String = if (provider.hasApiKey) urlText else "$urlText · $missingKeySuffix"
                add(
                    MaiSelectOption(
                        id = "$WEB_CONNECTION_PROVIDER_PREFIX${provider.name}",
                        label = provider.name,
                        description = desc,
                    ),
                )
            }
            add(
                MaiSelectOption(
                    id = WEB_CONNECTION_CUSTOM,
                    label = customLabel,
                    description = customDesc,
                ),
            )
        }

    MaiExpandableSelect(
        title = stringResource(R.string.config_model_web_connection_source),
        options = sourceOptions,
        selectedId = editor.connectionSource,
        onSelect = onSourceChange,
        enabled = !submitting,
        stateKey = "web_editor_deepseek_source_${editor.originalName ?: "new"}",
    )

    val selectedProvider: DeepSeekWebProviderOptionUi? = editor.selectedDeepSeekProvider
    if (selectedProvider != null) {
        MaiSurface(
            kind = MaiSurfaceKind.Screen,
            shape = MaiShape.field,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(MaiSpacing.field),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
                MaiText(
                    text = selectedProvider.baseUrl.ifBlank { officialUrl },
                    role = MaiTextRole.Code,
                    tone = MaiTextTone.Content,
                )
                MaiText(
                    text = stringResource(R.string.config_model_web_provider_copy_hint),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
        }
        if (!selectedProvider.hasApiKey) {
            MaiBanner(
                title = stringResource(R.string.config_model_violation_web_provider_key),
                status = MaiStatus.Warning,
            )
        }
    } else if (editor.deepSeekProviders.isEmpty()) {
        MaiText(
            text = stringResource(R.string.config_model_web_no_deepseek_provider),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
    }
}

@Composable
private fun WebHttpCredentialsFields(
    editor: WebEditorUiState,
    submitting: Boolean,
    apiKeyError: String?,
    baseUrlError: String?,
    onApiKeyChange: (String) -> Unit,
    onBaseUrlChange: (String) -> Unit,
) {
    val keyState: TextFieldState = remember(editor.keyInputGeneration) { TextFieldState() }
    LaunchedEffect(keyState) {
        snapshotFlow { keyState.text.toString() }.collect(onApiKeyChange)
    }

    MaiSecretField(
        state = keyState,
        label = stringResource(R.string.config_model_web_api_key),
        placeholder =
            stringResource(
                if (editor.hasStoredKey) {
                    R.string.config_model_provider_key_hint
                } else {
                    R.string.config_model_web_api_key_placeholder
                },
            ),
        errorText = apiKeyError,
        enabled = !submitting,
        labelPlacement = MaiFieldLabelPlacement.Above,
    )

    MaiTextField(
        value = editor.baseUrl,
        onValueChange = onBaseUrlChange,
        label = stringResource(R.string.config_model_web_base_url),
        placeholder = webAdapterOfficialBaseUrl(editor.adapter),
        helperText = stringResource(R.string.config_model_web_base_url_hint),
        errorText = baseUrlError,
        enabled = !submitting,
        labelPlacement = MaiFieldLabelPlacement.Above,
    )
}

@Composable
private fun webAdapterOptions(): List<MaiSelectOption> =
    listOf(
        MaiSelectOption(
            id = WEB_ADAPTER_DEEPSEEK,
            label = webAdapterLabel(WEB_ADAPTER_DEEPSEEK),
            description = stringResource(R.string.config_model_web_adapter_desc_deepseek),
        ),
        MaiSelectOption(
            id = WEB_ADAPTER_TAVILY,
            label = webAdapterLabel(WEB_ADAPTER_TAVILY),
            description = stringResource(R.string.config_model_web_adapter_desc_tavily),
        ),
        MaiSelectOption(
            id = WEB_ADAPTER_STEPSEARCH_MCP,
            label = webAdapterLabel(WEB_ADAPTER_STEPSEARCH_MCP),
            description = stringResource(R.string.config_model_web_adapter_desc_stepsearch_mcp),
        ),
        MaiSelectOption(
            id = WEB_ADAPTER_ANYSEARCH,
            label = webAdapterLabel(WEB_ADAPTER_ANYSEARCH),
            description = stringResource(R.string.config_model_web_adapter_desc_anysearch),
        ),
        MaiSelectOption(
            id = WEB_ADAPTER_EXA,
            label = webAdapterLabel(WEB_ADAPTER_EXA),
            description = stringResource(R.string.config_model_web_adapter_desc_exa),
        ),
        MaiSelectOption(
            id = WEB_ADAPTER_FIRECRAWL,
            label = webAdapterLabel(WEB_ADAPTER_FIRECRAWL),
            description = stringResource(R.string.config_model_web_adapter_desc_firecrawl),
        ),
    )

@Composable
private fun tavilySearchDepthOptions(): List<MaiSelectOption> =
    listOf("basic", "advanced", "fast", "ultra-fast").map { id ->
        MaiSelectOption(id = id, label = webDepthLabel(id))
    }

@Composable
private fun tavilyExtractDepthOptions(): List<MaiSelectOption> =
    listOf("basic", "advanced").map { id ->
        MaiSelectOption(id = id, label = webDepthLabel(id))
    }

private fun filterTimeoutInput(raw: String): String = raw.filter { ch -> ch.isDigit() || ch == '.' }

private const val DEFAULT_TIMEOUT_PLACEHOLDER: String = "60"
