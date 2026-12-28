package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialog
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiFieldLabelPlacement
import io.github.chinokou.maipanel.core.designsystem.component.MaiHighlightState
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineFeedbackStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiSecretField
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceDock
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormControl
import io.github.chinokou.maipanel.core.form.model.FormError
import io.github.chinokou.maipanel.core.form.model.FormFieldView
import io.github.chinokou.maipanel.core.form.model.FormViewState
import io.github.chinokou.maipanel.core.form.ui.MaiExpandableSelect
import io.github.chinokou.maipanel.core.form.ui.MaiKeyValueJsonEditor
import io.github.chinokou.maipanel.core.form.ui.MaiSwitchField
import io.github.chinokou.maipanel.core.form.ui.formFieldErrorText
import io.github.chinokou.maipanel.feature.apps.modelmanager.R
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import io.github.chinokou.maipanel.core.ui.R as EditorR

/** 编辑子页面的标签页描述。 */
internal data class EditorTabOption(
    val id: String,
    val label: String,
    val modified: Boolean = false,
    val hasError: Boolean = false,
)

/** 全屏配置编辑子页面的通用框架：固定顶部栏与分页条、滚动正文区、底部固定操作栏与返回拦截。 */
@Composable
internal fun ModelEditorSubPageScaffold(
    title: String,
    dirty: Boolean,
    applyLabel: String,
    submitting: Boolean,
    pageTag: String,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    backGuardEnabled: Boolean = true,
    scrollKey: Any = Unit,
    tabsBar: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var discardConfirmOpen: Boolean by rememberSaveable(title) { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    LaunchedEffect(scrollKey) {
        scrollState.scrollTo(0)
    }

    val attemptBack: () -> Unit = {
        if (dirty) {
            discardConfirmOpen = true
        } else {
            onDismiss()
        }
    }

    BackHandler(enabled = backGuardEnabled && !discardConfirmOpen) {
        attemptBack()
    }

    MaiScaffold(
        modifier = modifier.testTag(pageTag),
        topBar = {
            MaiTopBar(
                title = title,
                onBack = attemptBack,
            )
        },
        bottomBar = {
            MaiSurface(
                kind = MaiSurfaceKind.Panel,
                dock = MaiSurfaceDock.Bottom,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(0.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
                ) {
                    MaiButton(
                        text = applyLabel,
                        onClick = onApply,
                        enabled = !submitting,
                        loading = submitting,
                        style = MaiButtonStyle.Primary,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (tabsBar != null) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
                ) {
                    tabsBar()
                }
                MaiDivider(engraved = false)
            }
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.field),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.card),
                content = content,
            )
        }
    }

    if (discardConfirmOpen) {
        MaiDialog(
            title = stringResource(EditorR.string.mai_editor_discard_confirm_title),
            text = stringResource(EditorR.string.mai_editor_discard_confirm_message),
            confirmLabel = stringResource(EditorR.string.mai_editor_discard_confirm_button),
            dismissLabel = stringResource(EditorR.string.mai_editor_continue_editing),
            onConfirm = {
                discardConfirmOpen = false
                onDismiss()
            },
            onDismiss = {
                discardConfirmOpen = false
            },
        )
    }
}

/** 固定在编辑页顶部的分段标签栏；不增加系统返回记录，修改与报错在标签上用圆点提示。 */
@Composable
internal fun EditorTabBar(
    tabs: List<EditorTabOption>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options: List<MaiSegmentedOption> =
        tabs.map { tab ->
            val selected: Boolean = tab.id == selectedId
            val indicatorStatus: MaiStatus? =
                when {
                    tab.hasError -> MaiStatus.Danger
                    tab.modified -> if (selected) MaiStatus.Info else MaiStatus.Warning
                    else -> null
                }
            MaiSegmentedOption(
                id = tab.id,
                label = tab.label,
                status = indicatorStatus,
            )
        }
    MaiSegmentedBar(
        options = options,
        selectedId = selectedId,
        onSelect = onSelect,
        modifier = modifier,
    )
}

/** 宽窗口双栏、紧凑窗口单栏的编辑分组容器。 */
@Composable
internal fun EditorResponsiveColumns(
    wide: Boolean,
    primaryContent: @Composable ColumnScope.() -> Unit,
    secondaryContent: @Composable ColumnScope.() -> Unit,
) {
    if (wide) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.card),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.card),
                content = primaryContent,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.card),
                content = secondaryContent,
            )
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.card),
        ) {
            primaryContent()
            secondaryContent()
        }
    }
}

/** 卡片化编辑分组容器：以面板卡片承载标题、副标题、左侧状态色带与字段区。 */
@Composable
internal fun EditorGroupSection(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    modified: Boolean = false,
    hasError: Boolean = false,
    accentColor: Color = MaiColor.accent,
    content: @Composable ColumnScope.() -> Unit,
) {
    val resolvedAccentColor: Color =
        when {
            hasError -> MaiColor.danger
            modified -> MaiColor.warning
            else -> accentColor
        }
    MaiCard(
        title = title,
        subtitle = subtitle,
        accentColor = resolvedAccentColor,
        headerTrailing = trailing,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            content = content,
        )
    }
}

/** 解析字段应展示的错误文案：优先外部校验错误，新建未触碰且未触发提交时抑制过早的必填提示。 */
@Composable
internal fun resolveEditorFieldError(
    view: FormFieldView,
    errorOverride: String? = null,
    showRequiredError: Boolean = true,
): String? {
    if (!errorOverride.isNullOrBlank()) {
        return errorOverride
    }
    if (!showRequiredError && !view.modified && view.state.localError == FormError.Required && view.state.serverError.isNullOrBlank()) {
        return null
    }
    return formFieldErrorText(view.state)
}

/** 表单绑定文本输入框：标题置顶于输入框上方，出错红框脉冲与已修改黄框就地提示。 */
@Composable
internal fun EditorTextField(
    view: FormFieldView?,
    label: String,
    onChange: (FieldPath, JsonElement) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    helperText: String? = null,
    enabledOverride: Boolean? = null,
    errorOverride: String? = null,
    errorPulse: Boolean = false,
    showRequiredError: Boolean = true,
) {
    if (view == null) return
    val currentText: String = (view.state.current as? JsonPrimitive)?.takeUnless { view.state.current is JsonNull }?.content.orEmpty()
    val errorText: String? =
        resolveEditorFieldError(
            view = view,
            errorOverride = errorOverride,
            showRequiredError = showRequiredError,
        )
    val warningText: String? = if (errorText == null && view.modified) stringResource(R.string.config_model_field_modified) else null

    MaiTextField(
        value = currentText,
        onValueChange = { text -> onChange(view.field.path, JsonPrimitive(text)) },
        label = label,
        modifier = modifier,
        placeholder = placeholder,
        helperText = helperText,
        warningText = warningText,
        errorText = errorText,
        errorPulse = errorPulse && errorText != null,
        enabled = enabledOverride ?: view.state.editable,
        labelPlacement = MaiFieldLabelPlacement.Above,
    )
}

/** 表单绑定数字输入框：标题置顶于输入框上方，保留正在编辑的小数前缀。 */
@Composable
internal fun EditorNumberField(
    view: FormFieldView?,
    label: String,
    onChange: (FieldPath, JsonElement) -> Unit,
    modifier: Modifier = Modifier,
    allowDecimal: Boolean? = null,
    placeholder: String? = null,
    helperText: String? = null,
    errorOverride: String? = null,
    errorPulse: Boolean = false,
    showRequiredError: Boolean = true,
) {
    if (view == null) return
    val decimalAllowed: Boolean =
        allowDecimal ?: ((view.field.control as? FormControl.Number)?.integer == false)
    val externalDouble: Double? =
        (view.state.current as? JsonPrimitive)
            ?.takeUnless { view.state.current is JsonNull }
            ?.content
            ?.toDoubleOrNull()
    var localText: String by remember(view.field.path) {
        mutableStateOf(formatFormNumber(view.state.current, allowDecimal = decimalAllowed))
    }

    LaunchedEffect(view.state.current) {
        val localDouble: Double? = localText.trim().toDoubleOrNull()
        if (externalDouble == null) {
            if (localDouble != null) {
                localText = ""
            }
        } else if (localDouble != externalDouble) {
            localText = formatFormNumber(view.state.current, allowDecimal = decimalAllowed)
        }
    }

    val errorText: String? =
        resolveEditorFieldError(
            view = view,
            errorOverride = errorOverride,
            showRequiredError = showRequiredError,
        )
    val warningText: String? = if (errorText == null && view.modified) stringResource(R.string.config_model_field_modified) else null

    MaiTextField(
        value = localText,
        onValueChange = { rawInput ->
            val filtered: String =
                rawInput.filter { ch ->
                    ch.isDigit() || ch == '+' || ch == '-' || (decimalAllowed && ch == '.')
                }
            localText = filtered
            onChange(view.field.path, JsonPrimitive(filtered))
        },
        label = label,
        modifier = modifier,
        placeholder = placeholder,
        helperText = helperText,
        warningText = warningText,
        errorText = errorText,
        errorPulse = errorPulse && errorText != null,
        enabled = view.state.editable,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        labelPlacement = MaiFieldLabelPlacement.Above,
    )
}

/** 表单绑定可展开下拉选择控件：复用表单页的行内展开动画、选项说明卡片与红黄状态描边。 */
@Composable
internal fun EditorExpandableSelectField(
    view: FormFieldView?,
    label: String,
    options: List<MaiSelectOption>,
    onChange: (FieldPath, JsonElement) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    infoDetails: List<String> = emptyList(),
    enabledOverride: Boolean? = null,
    allowCurrentFallback: Boolean = true,
    summaryMaxWidth: Dp = 160.dp,
    errorOverride: String? = null,
    errorPulse: Boolean = false,
    showRequiredError: Boolean = true,
) {
    if (view == null) return
    val currentText: String = (view.state.current as? JsonPrimitive)?.content.orEmpty()
    val mergedOptions: List<MaiSelectOption> =
        remember(options, currentText, allowCurrentFallback) {
            if (allowCurrentFallback && currentText.isNotBlank() && options.none { it.id == currentText }) {
                options + MaiSelectOption(id = currentText, label = currentText)
            } else {
                options
            }
        }
    val selectedOption: MaiSelectOption? = mergedOptions.firstOrNull { it.id == currentText }
    val resolvedSubtitle: String? =
        subtitle?.takeIf { it.isNotBlank() }
            ?: selectedOption?.description?.takeIf { it.isNotBlank() }
            ?: view.field.description?.takeIf { it.isNotBlank() }
    val resolvedInfoDetails: List<String> =
        buildList {
            addAll(infoDetails)
            selectedOption?.description?.let(::add)
            view.field.description?.let(::add)
        }.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    val errorText: String? =
        resolveEditorFieldError(
            view = view,
            errorOverride = errorOverride,
            showRequiredError = showRequiredError,
        )
    val enabled: Boolean = enabledOverride ?: view.state.editable

    MaiExpandableSelect(
        title = label,
        options = mergedOptions,
        selectedId = currentText,
        onSelect = { selected -> onChange(view.field.path, JsonPrimitive(selected)) },
        modifier = modifier,
        subtitle = resolvedSubtitle,
        infoDetails = resolvedInfoDetails,
        enabled = enabled,
        modified = view.modified,
        advanced = view.field.advanced,
        errorText = errorText,
        errorPulse = errorPulse && errorText != null,
        summaryMaxWidth = summaryMaxWidth,
        stateKey = view.field.path.toString(),
    )
}

/** 表单绑定开关行：复用表单页的下沉卡片开关样式，长按存在说明时弹出详情。 */
@Composable
internal fun EditorSwitchRow(
    view: FormFieldView?,
    label: String,
    onChange: (FieldPath, JsonElement) -> Unit,
    modifier: Modifier = Modifier,
    helperText: String? = null,
) {
    if (view == null) return
    val checked: Boolean = (view.state.current as? JsonPrimitive)?.booleanOrNull == true
    val resolvedSubtitle: String? =
        view.field.description?.takeIf { it.isNotBlank() }
            ?: helperText?.takeIf { it.isNotBlank() }
    val infoDetails: List<String> =
        listOfNotNull(
            view.field.description?.takeIf { it.isNotBlank() },
            helperText?.takeIf { it.isNotBlank() },
        ).distinct()

    MaiSwitchField(
        title = label,
        checked = checked,
        onCheckedChange = { next -> onChange(view.field.path, JsonPrimitive(next)) },
        modifier = modifier,
        subtitle = resolvedSubtitle,
        infoDetails = infoDetails,
        enabled = view.state.editable,
        modified = view.modified,
        advanced = view.field.advanced,
        errorText = formFieldErrorText(view.state),
        stateKey = view.field.path.toString(),
    )
}

/** 表单绑定密钥输入框：标题置顶、不回填已保存密钥，输入后才写入草稿变更。 */
@Composable
internal fun EditorSecretField(
    view: FormFieldView?,
    label: String,
    hasStoredSecret: Boolean,
    resetKey: Any?,
    onChange: (FieldPath, JsonElement) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    errorOverride: String? = null,
    errorPulse: Boolean = false,
    showRequiredError: Boolean = true,
) {
    if (view == null) return
    val textState: TextFieldState = remember(view.field.path) { TextFieldState() }
    var edited: Boolean by remember(view.field.path) { mutableStateOf(false) }
    var suppressEmpty: Boolean by remember(view.field.path) { mutableStateOf(false) }

    LaunchedEffect(resetKey) {
        if (textState.text.isNotEmpty()) {
            suppressEmpty = true
            textState.setTextAndPlaceCursorAtEnd("")
        }
    }

    LaunchedEffect(view.field.path) {
        snapshotFlow { textState.text.toString() }.collect { text ->
            if (text.isEmpty()) {
                if (suppressEmpty) {
                    suppressEmpty = false
                    edited = false
                } else if (edited) {
                    onChange(view.field.path, JsonPrimitive(""))
                }
            } else {
                edited = true
                suppressEmpty = false
                onChange(view.field.path, JsonPrimitive(text))
            }
        }
    }

    val errorText: String? =
        resolveEditorFieldError(
            view = view,
            errorOverride = errorOverride,
            showRequiredError = showRequiredError,
        )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
    ) {
        MaiSecretField(
            state = textState,
            label = label,
            enabled = view.state.editable,
            errorText = errorText,
            errorPulse = errorPulse && errorText != null,
            labelPlacement = MaiFieldLabelPlacement.Above,
            placeholder = placeholder,
        )
        val hintText: String? =
            when {
                view.modified -> stringResource(R.string.config_model_field_modified)
                hasStoredSecret -> stringResource(R.string.config_model_provider_key_hint)
                else -> null
            }
        if (hintText != null) {
            MaiText(
                text = hintText,
                role = MaiTextRole.Caption,
                tone = if (view.modified) MaiTextTone.WarningText else MaiTextTone.Secondary,
                modifier = Modifier.padding(start = MaiSpacing.card),
            )
        }
    }
}

/** 嵌入对象参数字段（如 `default_headers`、`default_query`、`extra_params`），支持键值与纯 JSON 双模编辑。 */
@Composable
internal fun EditorKeyValueSection(
    form: FormViewState,
    path: FieldPath,
    label: String?,
    onChange: (FieldPath, JsonElement) -> Unit,
    modifier: Modifier = Modifier,
    errorPulse: Boolean = false,
    onRawValidityChange: ((Boolean) -> Unit)? = null,
    stateKey: String = path.toString(),
) {
    val view: FormFieldView = form.fieldView(path) ?: return
    val errorText: String? = formFieldErrorText(view.state)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        if (!label.isNullOrBlank()) {
            MaiText(
                text = label,
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        }
        MaiKeyValueJsonEditor(
            value = view.state.current as? JsonObject ?: JsonObject(emptyMap()),
            onChange = { updated -> onChange(path, updated) },
            editable = view.state.editable,
            errorText = errorText,
            errorPulse = errorPulse,
            onRawValidityChange = onRawValidityChange,
            stateKey = stateKey,
        )
    }
}

/** 统计指定字段路径列表是否存在修改。 */
internal fun FormViewState.anyModified(paths: List<FieldPath>): Boolean = paths.any { path -> fieldView(path)?.modified == true }

/** 统计指定字段路径列表是否存在可见的本地或服务端错误。 */
internal fun FormViewState.anyError(
    paths: List<FieldPath>,
    includeInitialRequired: Boolean = true,
): Boolean =
    paths.any { path ->
        val view = fieldView(path) ?: return@any false
        val state = view.state
        if (!state.serverError.isNullOrBlank()) {
            return@any true
        }
        val localError: FormError = state.localError ?: return@any false
        includeInitialRequired || view.modified || localError != FormError.Required
    }

/** 格式化连通性测试的核心指标摘要，不含错误详情后缀。 */
@Composable
internal fun connectionTestSummaryText(state: ConnectionTestUiState.Result): String =
    buildString {
        append(
            if (state.networkOk) {
                stringResource(R.string.config_model_connection_ok)
            } else {
                stringResource(R.string.config_model_connection_failed)
            },
        )
        state.latencyMillis?.let { latency -> append(" · $latency ms") }
        state.httpStatus?.let { status -> append(" · HTTP $status") }
        state.apiKeyValid?.let { valid ->
            append(
                if (valid) {
                    " · " + stringResource(R.string.config_model_key_valid)
                } else {
                    " · " + stringResource(R.string.config_model_key_invalid)
                },
            )
        }
    }

/** 连接测试结果的紧凑内联反馈条。 */
@Composable
internal fun ConnectionTestResult(state: ConnectionTestUiState?) {
    if (state == null) {
        return
    }
    when (state) {
        ConnectionTestUiState.Running -> {
            MaiInlineFeedbackStrip(
                text = stringResource(R.string.config_model_testing),
                status = MaiStatus.Info,
                highlight = MaiHighlightState.Running,
                useStatusLed = true,
            )
        }

        is ConnectionTestUiState.Result -> {
            val summary: String = connectionTestSummaryText(state)
            val text: String =
                state.error?.takeIf { error -> error.isNotBlank() }?.let { error ->
                    "$summary · $error"
                } ?: summary
            val ok: Boolean = state.networkOk && state.apiKeyValid != false
            MaiInlineFeedbackStrip(
                text = text,
                status = if (ok) MaiStatus.Success else MaiStatus.Danger,
                highlight = if (ok) MaiHighlightState.Success else MaiHighlightState.Error,
            )
        }
    }
}

private fun formatFormNumber(
    element: JsonElement?,
    allowDecimal: Boolean,
): String {
    val primitive: JsonPrimitive = element as? JsonPrimitive ?: return ""
    if (element is JsonNull) return ""
    if (!allowDecimal) {
        primitive.intOrNull?.let { return it.toString() }
        primitive.doubleOrNull?.let { doubleVal ->
            if (doubleVal % 1.0 == 0.0) {
                return doubleVal.toInt().toString()
            }
        }
    }
    return primitive.content
}
