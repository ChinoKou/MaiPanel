package io.github.chinokou.maipanel.feature.expert.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiSection
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.safe.MaiRiskLevel
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.editor.CodeLanguage
import io.github.chinokou.maipanel.core.ui.editor.MaiCodeEditor
import io.github.chinokou.maipanel.core.ui.hex.MaiHexView
import io.github.chinokou.maipanel.core.ui.hex.hexDumpText
import io.github.chinokou.maipanel.core.ui.json.MaiJsonTree
import io.github.chinokou.maipanel.core.ui.media.LocalMaiImageLoader
import io.github.chinokou.maipanel.core.ui.media.MaiMediaView
import io.github.chinokou.maipanel.core.ui.media.MediaSource
import io.github.chinokou.maipanel.core.ui.media.rememberMaiImageLoader
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.core.ui.risk.RiskAction
import io.github.chinokou.maipanel.core.ui.risk.RiskConfirmation
import io.github.chinokou.maipanel.core.ui.risk.rememberRiskConfirmation
import io.github.chinokou.maipanel.core.ui.secure.SecureWindow
import io.github.chinokou.maipanel.core.ui.secure.SensitiveClipboard
import io.github.chinokou.maipanel.core.ui.secure.rememberSensitiveClipboard
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.core.ui.template.MaiWorkspacePane
import io.github.chinokou.maipanel.core.ui.template.MaiWorkspaceTemplate
import io.github.chinokou.maipanel.feature.expert.R
import io.github.chinokou.maipanel.feature.expert.domain.EndpointCatalogEntry
import io.github.chinokou.maipanel.feature.expert.domain.PathTemplate
import io.github.chinokou.maipanel.feature.expert.domain.RequestConfirmation
import io.github.chinokou.maipanel.feature.expert.domain.executionPlan
import io.github.chinokou.maipanel.feature.expert.ui.ExpertTestTags
import io.github.chinokou.maipanel.feature.expert.ui.catalog.EndpointCatalogPane
import io.github.chinokou.maipanel.feature.expert.ui.response.ResponseBodyUi
import io.github.chinokou.maipanel.feature.expert.ui.response.ResponseView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.Base64

/** 请求编辑器的页面回调。 */
internal data class RequestEditorCallbacks(
    val onPathParameterChange: (String, String) -> Unit,
    val onQueryParameterChange: (Int, String, String) -> Unit,
    val onAddQueryParameter: () -> Unit,
    val onRemoveQueryParameter: (Int) -> Unit,
    val onExecute: (String) -> Unit,
    val onSelectView: (ResponseView) -> Unit,
)

/**
 * 请求编辑器页（docs/ARCHITECTURE.md §7.4 第 2 条、§11.2 的 Workspace 模板）。
 *
 * 目录、编辑器与响应三个窗格；整页包在 `SecureWindow` 中。GET 与 HEAD 直接执行，POST、PUT、PATCH
 * 确认后执行，DELETE 要求输入完整路径确认。复制一律走敏感剪贴板。
 *
 * @param state 页面状态。
 * @param onOpenEndpoint 从目录窗格打开另一个端点。
 * @param callbacks 页面回调。
 * @param modifier 修饰符。
 */
@Composable
internal fun RequestEditorScreen(
    state: RequestEditorUiState,
    onOpenEndpoint: (EndpointCatalogEntry) -> Unit,
    callbacks: RequestEditorCallbacks,
    modifier: Modifier = Modifier,
) {
    val imageLoader = rememberMaiImageLoader()
    CompositionLocalProvider(LocalMaiImageLoader provides imageLoader) {
        SecureWindow {
            val clipboard: SensitiveClipboard = rememberSensitiveClipboard()
            val scope: CoroutineScope = rememberCoroutineScope()
            val confirmation: RiskConfirmation = rememberRiskConfirmation()
            val bodyState: TextFieldState = remember(state.method, state.initialBody) { TextFieldState(state.initialBody) }
            val resolvedPath =
                remember(state.pathTemplate, state.pathParameters) {
                    PathTemplate.resolve(
                        template = state.pathTemplate,
                        values = state.pathParameters.associate { parameter -> parameter.name to parameter.value },
                    )
                }
            val plan = remember(state.method, resolvedPath) { executionPlan(method = state.method, resolvedPath = resolvedPath) }
            val irreversibleRisk: RiskAction = irreversibleRequestRisk()
            val destructiveRisk: RiskAction = destructiveRequestRisk(plan.confirmText.orEmpty())
            val onSend: () -> Unit = {
                val body: String = bodyState.text.toString()
                when (plan.confirmation) {
                    RequestConfirmation.None -> {
                        callbacks.onExecute(body)
                    }

                    RequestConfirmation.Irreversible -> {
                        confirmation.request(irreversibleRisk) { callbacks.onExecute(body) }
                    }

                    RequestConfirmation.Destructive -> {
                        confirmation.request(destructiveRisk) { callbacks.onExecute(body) }
                    }
                }
            }
            MaiWorkspaceTemplate(
                title = stringResource(R.string.expert_editor_title),
                modifier = modifier,
                initialPane = MaiWorkspacePane.Editor,
                list = { EndpointCatalogPane(onOpenEndpoint = onOpenEndpoint) },
                editor = {
                    EditorPane(state = state, bodyState = bodyState, callbacks = callbacks, onSend = onSend)
                },
                detail = {
                    ResponsePane(
                        state = state,
                        callbacks = callbacks,
                        clipboard = clipboard,
                        scope = scope,
                        onSend = onSend,
                    )
                },
            )
            confirmation.Host()
        }
    }
}

@Composable
private fun EditorPane(
    state: RequestEditorUiState,
    bodyState: TextFieldState,
    callbacks: RequestEditorCallbacks,
    onSend: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(MaiSpacing.page),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        MaiText(text = "${state.method} ${state.pathTemplate}", role = MaiTextRole.Code)
        state.pathParameters.forEach { parameter ->
            MaiTextField(
                value = parameter.value,
                onValueChange = { value -> callbacks.onPathParameterChange(parameter.name, value) },
                label =
                    if (parameter.wildcard) {
                        stringResource(R.string.expert_editor_path_parameter_wildcard, parameter.name)
                    } else {
                        parameter.name
                    },
                modifier = Modifier.testTag(ExpertTestTags.pathParameter(parameter.name)),
            )
        }
        MaiSection(title = stringResource(R.string.expert_editor_query_title)) {
            state.queryParameters.forEachIndexed { index, parameter ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    MaiTextField(
                        value = parameter.name,
                        onValueChange = { name -> callbacks.onQueryParameterChange(index, name, parameter.value) },
                        label = stringResource(R.string.expert_editor_query_name),
                        modifier = Modifier.weight(1f).testTag(ExpertTestTags.queryName(index)),
                    )
                    MaiTextField(
                        value = parameter.value,
                        onValueChange = { value -> callbacks.onQueryParameterChange(index, parameter.name, value) },
                        label = stringResource(R.string.expert_editor_query_value),
                        modifier = Modifier.weight(1f).testTag(ExpertTestTags.queryValue(index)),
                    )
                    MaiIconButton(
                        icon = MaiIcons.Action.delete,
                        contentDescription = stringResource(R.string.expert_editor_query_remove),
                        onClick = { callbacks.onRemoveQueryParameter(index) },
                        modifier = Modifier.testTag(ExpertTestTags.removeQuery(index)),
                    )
                }
            }
            MaiButton(
                text = stringResource(R.string.expert_editor_query_add),
                onClick = callbacks.onAddQueryParameter,
                style = MaiButtonStyle.Text,
                modifier = Modifier.testTag(ExpertTestTags.ADD_QUERY),
            )
        }
        if (state.bodyEnabled) {
            MaiSection(title = stringResource(R.string.expert_editor_body_title)) {
                MaiCodeEditor(
                    state = bodyState,
                    language = CodeLanguage.Json,
                    modifier = Modifier.fillMaxWidth().testTag(ExpertTestTags.EDITOR_BODY),
                )
            }
        } else {
            MaiText(
                text = stringResource(R.string.expert_editor_body_unavailable),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        }
        MaiButton(
            text = stringResource(R.string.expert_editor_send),
            onClick = onSend,
            loading = state.executing,
            enabled = !state.executing,
            modifier = Modifier.testTag(ExpertTestTags.EDITOR_SEND),
        )
    }
}

@Composable
private fun ResponsePane(
    state: RequestEditorUiState,
    callbacks: RequestEditorCallbacks,
    clipboard: SensitiveClipboard,
    scope: CoroutineScope,
    onSend: () -> Unit,
) {
    val contentState: ContentState<ResponseBodyUi> =
        when {
            state.executing -> ContentState.Loading
            state.error != null -> ContentState.Failed(state.error)
            state.response != null -> ContentState.Content(value = state.response)
            else -> ContentState.Empty
        }
    MaiStateContainer(
        state = contentState,
        onRetry = onSend,
        empty = {
            MaiEmptyState(
                title = stringResource(R.string.expert_response_empty_title),
                description = stringResource(R.string.expert_response_empty_description),
                actionLabel = stringResource(R.string.expert_editor_send),
                onAction = onSend,
            )
        },
    ) { response ->
        ResponseContent(
            response = response,
            selectedView = state.selectedView ?: response.defaultView,
            callbacks = callbacks,
            clipboard = clipboard,
            scope = scope,
        )
    }
}

@Composable
private fun ResponseContent(
    response: ResponseBodyUi,
    selectedView: ResponseView,
    callbacks: RequestEditorCallbacks,
    clipboard: SensitiveClipboard,
    scope: CoroutineScope,
) {
    val copy: (label: String, text: String) -> Unit = { label, text ->
        scope.launch { clipboard.copy(label = label, text = text) }
    }
    val bodyLabel: String = stringResource(R.string.expert_response_copy_body)
    val hexLabel: String = stringResource(R.string.expert_response_copy_hex)
    val imageLabel: String = stringResource(R.string.expert_response_copy_image)
    val headersLabel: String = stringResource(R.string.expert_response_copy_headers)
    Column(
        modifier = Modifier.fillMaxSize().padding(MaiSpacing.page),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        MaiText(
            text =
                stringResource(
                    R.string.expert_response_summary,
                    response.status,
                    response.elapsed.toMillis(),
                    response.bytes.size,
                ),
            role = MaiTextRole.Code,
            modifier = Modifier.testTag(ExpertTestTags.RESPONSE_SUMMARY),
        )
        if (response.truncated) {
            MaiText(
                text = stringResource(R.string.expert_response_truncated),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Danger,
                modifier = Modifier.testTag(ExpertTestTags.RESPONSE_TRUNCATED),
            )
        }
        if (response.bytes.size > COPY_MAX_BYTES) {
            MaiText(
                text =
                    stringResource(
                        R.string.expert_response_copy_truncated,
                        COPY_MAX_TEXT_CHARS,
                        COPY_MAX_BYTES / KIB_BYTES,
                    ),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                modifier = Modifier.testTag(ExpertTestTags.RESPONSE_COPY_TRUNCATED),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
            response.availableViews.forEach { view ->
                MaiButton(
                    text = stringResource(view.labelRes()),
                    onClick = { callbacks.onSelectView(view) },
                    style = if (view == selectedView) MaiButtonStyle.Primary else MaiButtonStyle.Secondary,
                    modifier = Modifier.testTag(ExpertTestTags.viewToggle(view)),
                )
            }
        }
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            when (selectedView) {
                ResponseView.Json -> {
                    val root = response.jsonRoot
                    if (root != null) {
                        MaiJsonTree(root = root, onCopy = copy)
                    }
                }

                ResponseView.Text -> {
                    val textState = remember(response) { TextFieldState(response.bytes.decodeToString()) }
                    Column(modifier = Modifier.fillMaxSize()) {
                        MaiCodeEditor(
                            state = textState,
                            language = CodeLanguage.PlainText,
                            readOnly = true,
                            errorOffset = response.jsonError?.offset,
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        )
                        MaiButton(
                            text = bodyLabel,
                            onClick = { copy(bodyLabel, copyText(response.bytes)) },
                            style = MaiButtonStyle.Text,
                        )
                    }
                }

                ResponseView.Hex -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        MaiHexView(bytes = response.bytes, modifier = Modifier.fillMaxWidth().weight(1f))
                        MaiButton(
                            text = hexLabel,
                            onClick = { copy(hexLabel, copyHex(response.bytes)) },
                            style = MaiButtonStyle.Text,
                        )
                    }
                }

                ResponseView.Image -> {
                    MaiMediaView(
                        source = MediaSource.Inline(bytes = response.bytes, contentType = response.contentType.orEmpty()),
                        onCopy = { copy(imageLabel, copyImageBytes(response.bytes)) },
                    )
                }
            }
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = MaiSpacing.page * HEADERS_MAX_HEIGHT_UNITS)
                    .verticalScroll(rememberScrollState()),
        ) {
            MaiSection(title = stringResource(R.string.expert_response_headers_title)) {
                response.headers.forEach { header ->
                    MaiText(text = "${header.name}: ${header.value}", role = MaiTextRole.Code)
                }
            }
        }
        MaiButton(
            text = headersLabel,
            onClick = {
                val text: String = response.headers.joinToString(separator = "\n") { header -> "${header.name}: ${header.value}" }
                copy(headersLabel, text)
            },
            style = MaiButtonStyle.Text,
            modifier = Modifier.testTag(ExpertTestTags.COPY_HEADERS),
        )
    }
}

/** 执行不可撤销请求前的确认动作。 */
@Composable
private fun irreversibleRequestRisk(): RiskAction =
    RiskAction(
        level = MaiRiskLevel.Irreversible,
        title = stringResource(R.string.expert_confirm_send_title),
        summary = stringResource(R.string.expert_confirm_send_summary),
        confirmLabel = stringResource(R.string.expert_confirm_send_action),
    )

/** 执行 DELETE 前的确认动作；确认文字是完整路径。 */
@Composable
private fun destructiveRequestRisk(path: String): RiskAction =
    RiskAction(
        level = MaiRiskLevel.Destructive,
        title = stringResource(R.string.expert_confirm_delete_title),
        summary = stringResource(R.string.expert_confirm_delete_summary),
        confirmLabel = path,
    )

@Composable
private fun ResponseView.labelRes(): Int =
    when (this) {
        ResponseView.Json -> R.string.expert_response_view_json
        ResponseView.Text -> R.string.expert_response_view_text
        ResponseView.Hex -> R.string.expert_response_view_hex
        ResponseView.Image -> R.string.expert_response_view_image
    }

/** 响应头区域的最大高度，以页面外边距为单位。 */
private const val HEADERS_MAX_HEIGHT_UNITS: Int = 8

/** 文本复制的上限：剪贴板事务不能承载整个 8 MiB 响应体。 */
private const val COPY_MAX_TEXT_CHARS: Int = 100_000

/** 十六进制与图片字节复制的上限。 */
private const val COPY_MAX_BYTES: Int = 64 * 1024

/** 字节与 KiB 的换算。 */
private const val KIB_BYTES: Int = 1024

private fun copyText(bytes: ByteArray): String {
    val text: String = bytes.decodeToString()
    return if (text.length <= COPY_MAX_TEXT_CHARS) text else text.take(COPY_MAX_TEXT_CHARS)
}

private fun copyHex(bytes: ByteArray): String = hexDumpText(bytes.copyOf(minOf(bytes.size, COPY_MAX_BYTES)))

private fun copyImageBytes(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes.copyOf(minOf(bytes.size, COPY_MAX_BYTES)))
