package io.github.chinokou.maipanel.core.form.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.config.ConfigFieldKind
import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.contract.config.fieldKind
import io.github.chinokou.maipanel.core.contract.config.widgetHint
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiNumberField
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiSecretField
import io.github.chinokou.maipanel.core.designsystem.component.MaiSection
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectField
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiSlider
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusPill
import io.github.chinokou.maipanel.core.designsystem.component.MaiSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiSwitchControl
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.form.R
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FieldState
import io.github.chinokou.maipanel.core.form.model.FormControl
import io.github.chinokou.maipanel.core.form.model.FormError
import io.github.chinokou.maipanel.core.form.model.FormField
import io.github.chinokou.maipanel.core.form.model.FormFieldView
import io.github.chinokou.maipanel.core.form.model.FormState
import io.github.chinokou.maipanel.core.form.model.FormViewState
import io.github.chinokou.maipanel.core.form.model.displayText
import io.github.chinokou.maipanel.core.form.model.numberValue
import io.github.chinokou.maipanel.core.form.model.sliderSteps
import io.github.chinokou.maipanel.core.form.model.stringList
import io.github.chinokou.maipanel.core.form.model.textValue
import io.github.chinokou.maipanel.core.form.model.viewState
import io.github.chinokou.maipanel.core.form.model.wrapInRoot
import io.github.chinokou.maipanel.core.form.schema.ELEMENT_SEGMENT
import io.github.chinokou.maipanel.core.form.schema.formFieldsOf
import io.github.chinokou.maipanel.core.ui.editor.CodeLanguage
import io.github.chinokou.maipanel.core.ui.editor.MaiCodeEditor
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.roundToInt

/** 专用编辑器的上下文键；相同键取出相同类型的值。 */
public open class FormEditorKey<T>(
    public val name: String,
)

/**
 * 专用编辑器的只读上下文。
 *
 * 编辑器按 [FormEditorKey] 读取页面准备的数据；没有提供的键读出为空。
 */
public class FormEditorContext internal constructor(
    private val values: Map<FormEditorKey<*>, Any?>,
) {
    /** 读取键对应的值；缺失或类型不匹配时为空。 */
    public operator fun <T> get(key: FormEditorKey<T>): T? {
        // 值只经泛型 put 写入同一个键，键的类型固定，读取时按 T 还原。
        @Suppress("UNCHECKED_CAST")
        return values[key] as T?
    }

    public companion object {
        /** 空上下文。 */
        public val Empty: FormEditorContext = FormEditorContext(emptyMap())
    }
}

/** 构造 [FormEditorContext]。 */
public class FormEditorContextBuilder {
    private val values: MutableMap<FormEditorKey<*>, Any?> = mutableMapOf()

    /** 放入一个键值；同名键覆盖旧值。 */
    public fun <T> put(
        key: FormEditorKey<T>,
        value: T,
    ): FormEditorContextBuilder {
        values[key] = value
        return this
    }

    /** 生成不可变上下文。 */
    public fun build(): FormEditorContext = FormEditorContext(values.toMap())
}

/**
 * 配置模块为字段注册的专用编辑器（docs/ARCHITECTURE.md §11.8 第 2 条）。
 *
 * 按字段路径（`FieldPath.toString()`）注册；未注册的字段走通用控件。实现方只读写一个字段的值，
 * 提交形状与通用控件一致。
 */
public fun interface FormFieldEditor {
    /**
     * 绘制一个字段；[onChange] 提交该字段的新值，[context] 提供页面准备的数据，
     * [showAdvanced] 表示页面是否显示高级字段。
     */
    @Composable
    public fun Editor(
        view: FormFieldView,
        onChange: (JsonElement) -> Unit,
        context: FormEditorContext,
        showAdvanced: Boolean,
    )
}

/**
 * 动态表单（docs/ARCHITECTURE.md §11.8）。
 *
 * 按字段描述渲染设计系统的输入组件；字段错误显示在字段下方并以 live region 播报。
 * [showAdvanced] 控制标记为高级的字段是否显示，页面顶部的高级开关传入该状态；表单内部不再提供折叠入口。
 *
 * @param state 表单状态。
 * @param onChange 字段变化回调。
 * @param modifier 修饰符。
 * @param showAdvanced 是否显示高级字段。
 * @param fieldEditors 按字段路径注册的专用编辑器。
 * @param editorContext 专用编辑器读取的页面上下文。
 * @param passwordResetKey 密码输入的重置标识；取值变化时清空已输入的密码。
 * @param fieldFilter 额外的字段过滤；为空时显示当前层级的所有字段。
 * @param fieldEditorPrefix 专用编辑器的路径前缀；元素层表单传入“父路径 + []”，空表示表单根。
 */
@Composable
public fun MaiForm(
    state: FormState,
    onChange: (FieldPath, JsonElement) -> Unit,
    modifier: Modifier = Modifier,
    showAdvanced: Boolean = true,
    fieldEditors: Map<String, FormFieldEditor> = emptyMap(),
    editorContext: FormEditorContext = FormEditorContext.Empty,
    passwordResetKey: Any? = null,
    fieldFilter: ((FormFieldView) -> Boolean)? = null,
    focusFieldToken: Long = 0L,
    fieldEditorPrefix: String = "",
) {
    MaiForm(
        state = state.viewState(),
        onChange = onChange,
        modifier = modifier,
        showAdvanced = showAdvanced,
        fieldEditors = fieldEditors,
        editorContext = editorContext,
        passwordResetKey = passwordResetKey,
        fieldFilter = fieldFilter,
        focusFieldToken = focusFieldToken,
        fieldEditorPrefix = fieldEditorPrefix,
    )
}

/**
 * 动态表单，输入是 [FormState] 的投影（不含密码值）。
 *
 * @param state 表单投影。
 * @param onChange 字段变化回调。
 * @param modifier 修饰符。
 * @param showAdvanced 是否显示高级字段。
 * @param fieldEditors 按字段路径注册的专用编辑器。
 * @param editorContext 专用编辑器读取的页面上下文。
 * @param passwordResetKey 密码输入的重置标识；取值变化时清空已输入的密码。
 * @param fieldFilter 额外的字段过滤；为空时显示当前层级的所有字段。
 * @param focusFieldToken 定位首个已修改项的触发信号。
 * @param fieldEditorPrefix 专用编辑器的路径前缀；元素层表单传入“父路径 + []”，空表示表单根。
 */
@Composable
public fun MaiForm(
    state: FormViewState,
    onChange: (FieldPath, JsonElement) -> Unit,
    modifier: Modifier = Modifier,
    showAdvanced: Boolean = true,
    fieldEditors: Map<String, FormFieldEditor> = emptyMap(),
    editorContext: FormEditorContext = FormEditorContext.Empty,
    passwordResetKey: Any? = null,
    fieldFilter: ((FormFieldView) -> Boolean)? = null,
    focusFieldToken: Long = 0L,
    fieldEditorPrefix: String = "",
) {
    // 修改描边的呼吸动画在整个表单里只有一个实例，各字段只读取当前透明度。
    val anyModified: Boolean = state.fields.any { view -> view.state.modified }
    val pulseAlpha: Float =
        if (anyModified) {
            val transition = rememberInfiniteTransition(label = "formFieldModifiedPulse")
            val animated by transition.animateFloat(
                initialValue = 0.4f,
                targetValue = 1.0f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse,
                    ),
                label = "pulseAlpha",
            )
            animated
        } else {
            1f
        }
    CompositionLocalProvider(LocalFormFieldPulseAlpha provides pulseAlpha) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            state.topErrors.forEach { message ->
                MaiText(
                    text = message,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Danger,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            val visibleFields: List<FormFieldView> =
                state.fields.filter { view ->
                    (showAdvanced || !view.field.advanced) && (fieldFilter?.invoke(view) ?: true)
                }
            val firstModifiedPath = visibleFields.firstOrNull { it.state.modified }?.field?.path
            FieldGroups(
                fields = visibleFields,
                state = state,
                onChange = onChange,
                fieldEditors = fieldEditors,
                editorContext = editorContext,
                passwordResetKey = passwordResetKey,
                firstModifiedPath = firstModifiedPath,
                focusFieldToken = focusFieldToken,
                showAdvanced = showAdvanced,
                fieldEditorPrefix = fieldEditorPrefix,
            )
        }
    }
}

/** 表单内修改描边的呼吸透明度；由 [MaiForm] 用单个无限动画提供。 */
private val LocalFormFieldPulseAlpha = compositionLocalOf { 1f }

/** 当前字段是否处于定位/错误高亮状态；供内置控件与专用编辑器共用。 */
public val LocalFormFieldFocusEnhanced: ProvidableCompositionLocal<Boolean> =
    compositionLocalOf { false }

@Composable
private fun FieldGroups(
    fields: List<FormFieldView>,
    state: FormViewState,
    onChange: (FieldPath, JsonElement) -> Unit,
    fieldEditors: Map<String, FormFieldEditor>,
    editorContext: FormEditorContext,
    passwordResetKey: Any?,
    firstModifiedPath: FieldPath?,
    focusFieldToken: Long,
    showAdvanced: Boolean,
    fieldEditorPrefix: String,
) {
    val groups = groupedBySection(fields)
    val suppressSingleSectionHeader = groups.size == 1 && groups.first().first != null
    groups.forEach { (section, sectionFields) ->
        if (section == null || suppressSingleSectionHeader) {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                sectionFields.forEach { view ->
                    FormFieldItem(
                        view = view,
                        state = state,
                        onChange = onChange,
                        fieldEditors = fieldEditors,
                        editorContext = editorContext,
                        passwordResetKey = passwordResetKey,
                        isFirstModified = view.field.path == firstModifiedPath,
                        focusFieldToken = focusFieldToken,
                        showAdvanced = showAdvanced,
                        fieldEditorPrefix = fieldEditorPrefix,
                    )
                }
            }
        } else {
            ExpandableSectionItem(
                sectionTitle = section,
                sectionFields = sectionFields,
                state = state,
                onChange = onChange,
                fieldEditors = fieldEditors,
                editorContext = editorContext,
                passwordResetKey = passwordResetKey,
                firstModifiedPath = firstModifiedPath,
                focusFieldToken = focusFieldToken,
                showAdvanced = showAdvanced,
                fieldEditorPrefix = fieldEditorPrefix,
            )
        }
    }
}

@Composable
private fun ExpandableSectionItem(
    sectionTitle: String,
    sectionFields: List<FormFieldView>,
    state: FormViewState,
    onChange: (FieldPath, JsonElement) -> Unit,
    fieldEditors: Map<String, FormFieldEditor>,
    editorContext: FormEditorContext,
    passwordResetKey: Any?,
    firstModifiedPath: FieldPath?,
    focusFieldToken: Long,
    showAdvanced: Boolean,
    fieldEditorPrefix: String,
) {
    val visibleFields = sectionFields
    if (visibleFields.isEmpty()) {
        return
    }

    val hasModified = visibleFields.any { it.state.modified }
    val containsFocusField = firstModifiedPath != null && visibleFields.any { it.field.path == firstModifiedPath }
    val isAllAdvanced = visibleFields.all { it.field.advanced }

    var expanded by remember(sectionTitle) {
        mutableStateOf(hasModified || containsFocusField)
    }

    LaunchedEffect(focusFieldToken, containsFocusField) {
        if (containsFocusField && focusFieldToken > 0L) {
            expanded = true
        }
    }

    MaiExpandableField(
        title = sectionTitle,
        subtitle = stringResource(R.string.form_section_field_count, visibleFields.size),
        expanded = expanded,
        onToggleExpanded = { expanded = !expanded },
        modified = hasModified,
        advanced = isAllAdvanced,
        focusEnhanced = containsFocusField && hasModified,
        trailingSummary =
            if (hasModified) {
                {
                    MaiText(
                        text = stringResource(R.string.form_unsaved_indicator),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.AccentText,
                    )
                }
            } else {
                null
            },
        contentPaddingTop = 4.dp,
        contentSpacing = MaiSpacing.field,
    ) {
        visibleFields.forEach { view ->
            FormFieldItem(
                view = view,
                state = state,
                onChange = onChange,
                fieldEditors = fieldEditors,
                editorContext = editorContext,
                passwordResetKey = passwordResetKey,
                isFirstModified = view.field.path == firstModifiedPath,
                focusFieldToken = focusFieldToken,
                showAdvanced = showAdvanced,
            )
        }
    }
}

@Composable
private fun FormFieldItem(
    view: FormFieldView,
    state: FormViewState,
    onChange: (FieldPath, JsonElement) -> Unit,
    fieldEditors: Map<String, FormFieldEditor>,
    editorContext: FormEditorContext,
    passwordResetKey: Any?,
    isFirstModified: Boolean = false,
    focusFieldToken: Long = 0L,
    showAdvanced: Boolean = true,
    fieldEditorPrefix: String = "",
) {
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    var focusEnhanced by remember { mutableStateOf(false) }

    LaunchedEffect(focusFieldToken) {
        if (focusFieldToken > 0L && isFirstModified) {
            focusEnhanced = true
            bringIntoViewRequester.bringIntoView()
            kotlinx.coroutines.delay(2000)
            focusEnhanced = false
        }
    }

    val field: FormField = view.field
    val fieldState = view.state
    val errorText: String? = formFieldErrorText(fieldState)

    Box(modifier = Modifier.fillMaxWidth().bringIntoViewRequester(bringIntoViewRequester)) {
        val editor: FormFieldEditor? = resolveFieldEditor(fieldEditors, fieldEditorPrefix, view.field.path)
        if (editor != null) {
            CompositionLocalProvider(LocalFormFieldFocusEnhanced provides focusEnhanced) {
                key(view.field.path.toString()) {
                    editor.Editor(
                        view = view,
                        onChange = { value -> onChange(view.field.path, value) },
                        context = editorContext,
                        showAdvanced = showAdvanced,
                    )
                }
            }
        } else {
            when (val control = field.control) {
                is FormControl.ObjectList -> {
                    ObjectListEditor(
                        view = view,
                        errorText = errorText,
                        onChange = { value -> onChange(field.path, value) },
                        focusEnhanced = focusEnhanced,
                        showAdvanced = showAdvanced,
                        fieldEditorPrefix = fieldEditorPrefix,
                        editorContext = editorContext,
                    )
                }

                FormControl.KeyValuePairs -> {
                    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
                        KeyValueEditor(view = view, onChange = { value -> onChange(field.path, value) })
                        ErrorLine(errorText = errorText)
                    }
                }

                FormControl.Switch -> {
                    SwitchFieldRow(
                        view = view,
                        onChange = { checked -> onChange(field.path, JsonPrimitive(checked)) },
                        errorText = errorText,
                        focusEnhanced = focusEnhanced,
                    )
                }

                FormControl.Select,
                FormControl.DiscreteSlider,
                -> {
                    SelectFieldRow(
                        view = view,
                        onChange = { selectedId -> onChange(field.path, JsonPrimitive(selectedId)) },
                        errorText = errorText,
                        focusEnhanced = focusEnhanced,
                    )
                }

                FormControl.Tags -> {
                    MaiStringListEditor(
                        view = view,
                        errorText = errorText,
                        onChange = { value -> onChange(field.path, value) },
                        focusEnhanced = focusEnhanced,
                    )
                }

                else -> {
                    var editDialogOpen by remember(view.field.path) { mutableStateOf(false) }

                    FieldPreferenceRow(
                        view = view,
                        errorText = errorText,
                        onClick = { editDialogOpen = true },
                        focusEnhanced = focusEnhanced,
                    )

                    if (editDialogOpen) {
                        FieldEditDialog(
                            view = view,
                            errorText = errorText,
                            passwordResetKey = passwordResetKey,
                            onConfirm = { value ->
                                onChange(field.path, value)
                                editDialogOpen = false
                            },
                            onDismiss = { editDialogOpen = false },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun formFieldBorder(
    isModified: Boolean,
    isAdvanced: Boolean,
    fallbackBorder: Boolean = false,
    focusEnhanced: Boolean = false,
): Modifier {
    val pulseAlpha: Float = if (isModified) LocalFormFieldPulseAlpha.current else 1f

    return when {
        focusEnhanced -> {
            Modifier
                .border(
                    width = 2.5.dp,
                    color = MaiColor.warning,
                    shape = MaiShape.field,
                ).background(
                    color = MaiColor.warning.copy(alpha = 0.18f),
                    shape = MaiShape.field,
                )
        }

        isModified -> {
            Modifier
                .border(
                    width = 1.5.dp,
                    color = MaiColor.warning.copy(alpha = pulseAlpha),
                    shape = MaiShape.field,
                ).background(
                    color = MaiColor.warning.copy(alpha = 0.05f * pulseAlpha),
                    shape = MaiShape.field,
                )
        }

        isAdvanced -> {
            Modifier.border(
                width = 1.dp,
                color = MaiColor.accent.copy(alpha = 0.55f),
                shape = MaiShape.field,
            )
        }

        fallbackBorder -> {
            Modifier.border(
                width = 1.dp,
                color = MaiColor.border.copy(alpha = 0.25f),
                shape = MaiShape.field,
            )
        }

        else -> {
            Modifier
        }
    }
}

@Composable
private fun SwitchFieldRow(
    view: FormFieldView,
    onChange: (Boolean) -> Unit,
    errorText: String?,
    focusEnhanced: Boolean = false,
) {
    val field = view.field
    val fieldState = view.state
    val checked = fieldState.current.textValue() == "true"
    val description = distinctDescription(field)

    MaiSwitchField(
        title = field.label,
        checked = checked,
        onCheckedChange = onChange,
        subtitle = description,
        infoDetails = listOfNotNull(description),
        enabled = fieldState.editable,
        modified = fieldState.modified,
        advanced = field.advanced,
        focusEnhanced = focusEnhanced,
        errorText = errorText,
        stateKey = field.path.toString(),
    )
}

/**
 * 表单风格的布尔开关行（docs/ARCHITECTURE.md §11.8）。
 *
 * 下沉底色卡片承载标题、单行截断说明与右侧开关；点击整行切换，长按存在说明时弹出详情对话框。
 *
 * @param title 开关标题。
 * @param checked 是否开启。
 * @param onCheckedChange 状态切换回调。
 * @param modifier 修饰符。
 * @param subtitle 标题下方的单行说明。
 * @param infoDetails 长按弹出的详细说明列表；全为空白时不响应长按。
 * @param enabled 是否可点击切换。
 * @param modified 是否存在未保存修改。
 * @param advanced 是否为高级字段。
 * @param focusEnhanced 是否处于定位或错误高亮状态。
 * @param errorText 开关下方显示的错误文字。
 * @param stateKey 记忆弹窗状态的键值。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
public fun MaiSwitchField(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    infoDetails: List<String> = listOfNotNull(subtitle?.takeIf { it.isNotBlank() }),
    enabled: Boolean = true,
    modified: Boolean = false,
    advanced: Boolean = false,
    focusEnhanced: Boolean = LocalFormFieldFocusEnhanced.current,
    errorText: String? = null,
    stateKey: String = title,
) {
    val validInfoDetails: List<String> = infoDetails.filter { it.isNotBlank() }
    var infoDialogOpen by remember(stateKey) { mutableStateOf(false) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(MaiShape.field)
                    .then(
                        formFieldBorder(
                            isModified = modified,
                            isAdvanced = advanced,
                            focusEnhanced = focusEnhanced,
                        ),
                    ).background(MaiColor.surfaceSunken.copy(alpha = if (advanced) 0.5f else 0.35f))
                    .combinedClickable(
                        enabled = enabled,
                        onClick = { onCheckedChange(!checked) },
                        onLongClick =
                            if (validInfoDetails.isNotEmpty()) {
                                { infoDialogOpen = true }
                            } else {
                                null
                            },
                    ).padding(horizontal = MaiSpacing.field, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                MaiText(
                    text = title,
                    role = MaiTextRole.Body,
                    tone = if (enabled) MaiTextTone.Content else MaiTextTone.Disabled,
                )
                subtitle?.takeIf { it.isNotBlank() }?.let { desc ->
                    MaiText(
                        text = desc,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            MaiSwitchControl(
                checked = checked,
                enabled = enabled,
            )
        }
        ErrorLine(errorText = errorText)
    }

    if (infoDialogOpen && validInfoDetails.isNotEmpty()) {
        MaiFieldInfoDialog(
            title = title,
            details = validInfoDetails,
            onDismiss = { infoDialogOpen = false },
        )
    }
}

/**
 * 表单字段详细说明对话框，在设置项长按时弹出（docs/ARCHITECTURE.md §11.8）。
 *
 * @param title 字段标题。
 * @param details 按段展示的说明文本，空串会被忽略。
 * @param onDismiss 关闭回调。
 */
@Composable
public fun MaiFieldInfoDialog(
    title: String,
    details: List<String>,
    onDismiss: () -> Unit,
) {
    val lines: List<String> = details.filter { it.isNotBlank() }
    MaiDialogContent(
        title = title,
        onDismiss = onDismiss,
        body = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                lines.forEach { text ->
                    MaiText(text = text, role = MaiTextRole.Body, tone = MaiTextTone.Secondary)
                }
            }
        },
        buttons = {
            MaiButton(
                text = stringResource(R.string.form_field_info_close),
                onClick = onDismiss,
                style = MaiButtonStyle.Secondary,
                size = MaiButtonSize.Small,
            )
        },
    )
}

/**
 * 可展开的下拉设置项容器（docs/ARCHITECTURE.md §11.8）。
 *
 * 统一承载下拉选择、对象列表、嵌套分组与自定义集合编辑器的交互与视觉外框：
 * 收起时显示标题、单行截断说明、右侧摘要与展开箭头；长按标题行弹出详细说明对话框；
 * 展开时滑出内容区域，并在外层展示修改描边与错误提示。
 *
 * @param title 设置项标题。
 * @param expanded 是否处于展开状态。
 * @param onToggleExpanded 点击标题行切换展开的回调。
 * @param modifier 修饰符。
 * @param subtitle 标题下方的简短说明，只显示单行截断预览。
 * @param infoDetails 长按弹出的详细说明列表；全为空白时不响应长按。
 * @param enabled 标题行是否可点击展开。
 * @param modified 是否存在未保存修改。
 * @param advanced 是否为高级字段。
 * @param focusEnhanced 是否处于定位或错误高亮状态。
 * @param errorText 字段下方显示的校验或服务端错误文字。
 * @param contentPaddingTop 展开内容顶部留白。
 * @param contentSpacing 展开内容子项垂直间距。
 * @param trailingSummary 展开箭头左侧的摘要槽。
 * @param content 展开后的内容区。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
public fun MaiExpandableField(
    title: String,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    infoDetails: List<String> = emptyList(),
    enabled: Boolean = true,
    modified: Boolean = false,
    advanced: Boolean = false,
    focusEnhanced: Boolean = LocalFormFieldFocusEnhanced.current,
    errorText: String? = null,
    contentPaddingTop: Dp = 6.dp,
    contentSpacing: Dp = 8.dp,
    trailingSummary: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val validInfoDetails: List<String> = infoDetails.filter { it.isNotBlank() }
    var infoDialogOpen by remember(title) { mutableStateOf(false) }
    val motionMedium: Int = MaiMotion.medium
    val motionShort: Int = MaiMotion.short

    val expandRotation: Float by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = motionMedium, easing = MaiMotion.mediumEasing),
        label = "expandableFieldRotation",
    )

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(MaiShape.field)
                    .then(
                        formFieldBorder(
                            isModified = modified,
                            isAdvanced = advanced,
                            fallbackBorder = true,
                            focusEnhanced = focusEnhanced,
                        ),
                    ).background(MaiColor.surfaceSunken.copy(alpha = if (advanced) 0.5f else 0.35f))
                    .padding(all = 4.dp),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(MaiShape.field)
                        .combinedClickable(
                            enabled = enabled,
                            onClick = onToggleExpanded,
                            onLongClick =
                                if (validInfoDetails.isNotEmpty()) {
                                    { infoDialogOpen = true }
                                } else {
                                    null
                                },
                        ).padding(horizontal = MaiSpacing.field, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    MaiText(
                        text = title,
                        role = MaiTextRole.Body,
                        tone = if (enabled) MaiTextTone.Content else MaiTextTone.Disabled,
                    )
                    subtitle?.takeIf { it.isNotBlank() }?.let { desc ->
                        MaiText(
                            text = desc,
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    trailingSummary?.invoke(this)
                    MaiIcon(
                        ref = MaiIcons.Navigation.expand,
                        contentDescription = null,
                        tint = if (enabled) MaiColor.contentSecondary else MaiColor.contentDisabled,
                        modifier =
                            Modifier
                                .size(16.dp)
                                .rotate(expandRotation),
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter =
                    expandVertically(
                        animationSpec = tween(durationMillis = motionMedium, easing = MaiMotion.mediumEasing),
                        expandFrom = Alignment.Top,
                    ) + fadeIn(animationSpec = tween(durationMillis = motionMedium, easing = MaiMotion.mediumEasing)),
                exit =
                    shrinkVertically(
                        animationSpec = tween(durationMillis = motionShort, easing = MaiMotion.mediumEasing),
                        shrinkTowards = Alignment.Top,
                    ) + fadeOut(animationSpec = tween(durationMillis = motionShort, easing = MaiMotion.mediumEasing)),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(top = contentPaddingTop, start = 4.dp, end = 4.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(contentSpacing),
                    content = content,
                )
            }
        }
        ErrorLine(errorText = errorText)
    }

    if (infoDialogOpen && validInfoDetails.isNotEmpty()) {
        MaiFieldInfoDialog(
            title = title,
            details = validInfoDetails,
            onDismiss = { infoDialogOpen = false },
        )
    }
}

@Composable
private fun SelectFieldRow(
    view: FormFieldView,
    onChange: (String) -> Unit,
    errorText: String?,
    focusEnhanced: Boolean = false,
) {
    val field = view.field
    val fieldState = view.state
    val currentText = fieldState.current.textValue()
    val description = distinctDescription(field)

    MaiExpandableSelect(
        title = field.label,
        options = field.options,
        selectedId = currentText,
        onSelect = onChange,
        subtitle = description,
        infoDetails = listOfNotNull(description),
        enabled = fieldState.editable,
        modified = fieldState.modified,
        advanced = field.advanced,
        focusEnhanced = focusEnhanced,
        errorText = errorText,
        stateKey = field.path.toString(),
    )
}

/**
 * 表单风格的可展开下拉选择行（docs/ARCHITECTURE.md §11.8）。
 *
 * 收起时在标题行显示标题、单行截断说明、当前选中项摘要与展开箭头；长按标题行弹出详情对话框；
 * 点击后以纵向下拉动画扩展卡片高度并展示全部选项，选项卡片内同时显示名称与说明。
 *
 * @param title 设置项标题。
 * @param options 全部可选项；每项支持可选的 [MaiSelectOption.description]。
 * @param selectedId 当前选中的选项标识；为空或未命中时按原文本或占位文字展示。
 * @param onSelect 选中某个选项后的回调。
 * @param modifier 修饰符。
 * @param subtitle 标题行下方显示的简短说明；为空时显示当前选中项的说明。
 * @param infoDetails 长按弹出的详细说明列表；为空时取当前选中项或字段说明。
 * @param placeholder 未选择或当前值为空白时的右侧占位文字。
 * @param enabled 是否允许展开切换。
 * @param modified 是否存在未保存修改。
 * @param advanced 是否为高级字段。
 * @param focusEnhanced 是否处于定位或错误高亮状态。
 * @param errorText 控件下方显示的校验或服务端错误文字。
 * @param summaryMaxWidth 标题行右侧当前值摘要的最大宽度。
 * @param stateKey 记忆展开状态的键值。
 */
@Composable
public fun MaiExpandableSelect(
    title: String,
    options: List<MaiSelectOption>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    infoDetails: List<String> = emptyList(),
    placeholder: String = stringResource(R.string.form_field_not_set),
    enabled: Boolean = true,
    modified: Boolean = false,
    advanced: Boolean = false,
    focusEnhanced: Boolean = LocalFormFieldFocusEnhanced.current,
    errorText: String? = null,
    summaryMaxWidth: Dp = DEFAULT_SELECT_SUMMARY_MAX_WIDTH,
    stateKey: String = title,
) {
    val currentText: String = selectedId.orEmpty()
    val selectedOption: MaiSelectOption? = options.firstOrNull { option -> option.id == currentText }
    val displayLabel: String = selectedOption?.label ?: currentText.ifBlank { placeholder }
    val resolvedSubtitle: String? =
        subtitle?.takeIf { it.isNotBlank() } ?: selectedOption?.description?.takeIf { it.isNotBlank() }
    val resolvedInfoDetails: List<String> =
        infoDetails.filter { it.isNotBlank() }.ifEmpty { listOfNotNull(resolvedSubtitle) }
    var menuExpanded: Boolean by remember(stateKey) { mutableStateOf(false) }
    val motionShort: Int = MaiMotion.short

    LaunchedEffect(enabled) {
        if (!enabled) {
            menuExpanded = false
        }
    }

    MaiExpandableField(
        title = title,
        subtitle = resolvedSubtitle,
        infoDetails = resolvedInfoDetails,
        expanded = menuExpanded && enabled,
        onToggleExpanded = { menuExpanded = !menuExpanded },
        modifier = modifier,
        enabled = enabled,
        modified = modified,
        advanced = advanced,
        focusEnhanced = focusEnhanced,
        errorText = errorText,
        trailingSummary = {
            AnimatedContent(
                targetState = displayLabel,
                transitionSpec = {
                    fadeIn(tween(durationMillis = motionShort)) togetherWith
                        fadeOut(tween(durationMillis = motionShort))
                },
                label = "selectDisplayLabelAnimation",
            ) { label ->
                MaiText(
                    text = label,
                    role = MaiTextRole.Body,
                    tone =
                        when {
                            !enabled -> MaiTextTone.Disabled
                            currentText.isBlank() -> MaiTextTone.Secondary
                            else -> MaiTextTone.Content
                        },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = summaryMaxWidth),
                )
            }
        },
    ) {
        options.forEach { option ->
            val isSelected: Boolean = option.id == currentText
            val optionEnabled: Boolean = enabled && option.enabled
            val itemShape = RoundedCornerShape(8.dp)
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(itemShape)
                        .background(
                            if (isSelected) {
                                MaiColor.accent.copy(alpha = 0.12f)
                            } else {
                                MaiColor.surface
                            },
                        ).border(
                            width = 1.dp,
                            color =
                                if (isSelected) {
                                    MaiColor.accent
                                } else {
                                    MaiColor.border.copy(alpha = 0.6f)
                                },
                            shape = itemShape,
                        ).clickable(enabled = optionEnabled) {
                            onSelect(option.id)
                            menuExpanded = false
                        }.padding(horizontal = MaiSpacing.field, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        MaiText(
                            text = option.label,
                            role = MaiTextRole.Body,
                            tone =
                                when {
                                    isSelected -> MaiTextTone.AccentText
                                    !optionEnabled -> MaiTextTone.Disabled
                                    else -> MaiTextTone.Content
                                },
                        )
                        option.description?.takeIf { it.isNotBlank() }?.let { desc ->
                            MaiText(
                                text = desc,
                                role = MaiTextRole.Caption,
                                tone = if (optionEnabled) MaiTextTone.Secondary else MaiTextTone.Disabled,
                            )
                        }
                    }
                    if (isSelected) {
                        Spacer(modifier = Modifier.width(MaiSpacing.inline))
                        MaiIcon(
                            ref = MaiIcons.Status.success,
                            contentDescription = null,
                            tint = MaiColor.accent,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FieldPreferenceRow(
    view: FormFieldView,
    errorText: String?,
    onClick: () -> Unit,
    focusEnhanced: Boolean = false,
) {
    val field = view.field
    val fieldState = view.state
    val preview = formatValuePreview(view)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(MaiShape.field)
                    .then(
                        formFieldBorder(
                            isModified = fieldState.modified,
                            isAdvanced = field.advanced,
                            focusEnhanced = focusEnhanced,
                        ),
                    ).background(MaiColor.surfaceSunken.copy(alpha = if (field.advanced) 0.5f else 0.35f))
                    .clickable(enabled = fieldState.editable, onClick = onClick)
                    .padding(horizontal = MaiSpacing.field, vertical = MaiSpacing.inline),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                MaiText(
                    text = field.label,
                    role = MaiTextRole.Body,
                    tone = if (fieldState.editable) MaiTextTone.Content else MaiTextTone.Disabled,
                )
                distinctDescription(field)?.let { desc ->
                    MaiText(
                        text = desc,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.width(MaiSpacing.inline))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                MaiText(
                    text = preview.ifBlank { stringResource(R.string.form_field_not_set) },
                    role = MaiTextRole.Body,
                    tone = if (preview.isBlank()) MaiTextTone.Secondary else MaiTextTone.Content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 140.dp),
                )
                MaiIcon(
                    ref = MaiIcons.Navigation.forward,
                    contentDescription = null,
                    tint = MaiColor.contentSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        ErrorLine(errorText = errorText)
    }
}

@Composable
private fun FieldEditDialog(
    view: FormFieldView,
    errorText: String?,
    passwordResetKey: Any?,
    onConfirm: (JsonElement) -> Unit,
    onDismiss: () -> Unit,
) {
    val field = view.field
    val description: String? = distinctDescription(field)

    when (val control = field.control) {
        FormControl.Text,
        is FormControl.TextArea,
        FormControl.CommaList,
        -> {
            var draftText by remember(view.state.current) {
                mutableStateOf(
                    if (control == FormControl.CommaList && field.schemaType != SCHEMA_TYPE_STRING) {
                        view.state.current
                            .stringList()
                            .joinToString(separator = ", ")
                    } else {
                        view.state.current.textValue()
                    },
                )
            }
            MaiDialogContent(
                title = field.label,
                onDismiss = onDismiss,
                body = {
                    Column(
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                    ) {
                        description?.let { desc ->
                            MaiText(text = desc, role = MaiTextRole.Body, tone = MaiTextTone.Secondary)
                        }
                        MaiTextField(
                            value = draftText,
                            onValueChange = { draftText = it },
                            label = stringResource(R.string.form_dialog_input_label),
                            labelPlacement = io.github.chinokou.maipanel.core.designsystem.component.MaiFieldLabelPlacement.Above,
                            minLines = if (control is FormControl.TextArea) control.rows.coerceAtLeast(3) else 1,
                            maxLines = if (control is FormControl.TextArea) 10 else 1,
                            errorText = errorText,
                        )
                    }
                },
                buttons = {
                    MaiButton(
                        text = stringResource(R.string.form_dialog_cancel),
                        onClick = onDismiss,
                        style = MaiButtonStyle.Text,
                    )
                    MaiButton(
                        text = stringResource(R.string.form_dialog_confirm),
                        onClick = { onConfirm(JsonPrimitive(draftText)) },
                        style = MaiButtonStyle.Primary,
                    )
                },
            )
        }

        is FormControl.Number -> {
            var draftNumber by remember(view.state.current) { mutableStateOf(view.state.current.textValue()) }
            MaiDialogContent(
                title = field.label,
                onDismiss = onDismiss,
                body = {
                    Column(
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                    ) {
                        description?.let { desc ->
                            MaiText(text = desc, role = MaiTextRole.Body, tone = MaiTextTone.Secondary)
                        }
                        MaiNumberField(
                            value = draftNumber,
                            onValueChange = { draftNumber = it },
                            label = stringResource(R.string.form_dialog_input_label),
                            allowDecimal = !control.integer,
                            errorText = errorText,
                        )
                    }
                },
                buttons = {
                    MaiButton(
                        text = stringResource(R.string.form_dialog_cancel),
                        onClick = onDismiss,
                        style = MaiButtonStyle.Text,
                    )
                    MaiButton(
                        text = stringResource(R.string.form_dialog_confirm),
                        onClick = { onConfirm(JsonPrimitive(draftNumber)) },
                        style = MaiButtonStyle.Primary,
                    )
                },
            )
        }

        FormControl.Select,
        FormControl.DiscreteSlider,
        -> {
            var draftSelected by remember(view.state.current) {
                mutableStateOf(
                    view.state.current.textValue().ifBlank {
                        field.options
                            .firstOrNull()
                            ?.id
                            .orEmpty()
                    },
                )
            }
            MaiDialogContent(
                title = field.label,
                onDismiss = onDismiss,
                body = {
                    Column(
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                    ) {
                        description?.let { desc ->
                            MaiText(text = desc, role = MaiTextRole.Body, tone = MaiTextTone.Secondary)
                        }
                        if (field.options.size in 2..4) {
                            MaiFilterBar(
                                options =
                                    field.options.map { option ->
                                        MaiFilterOption(
                                            id = option.id,
                                            label = option.label,
                                        )
                                    },
                                selectedId = draftSelected,
                                onSelect = { draftSelected = it },
                            )
                        } else {
                            MaiSelectField(
                                options = field.options,
                                selectedId = draftSelected,
                                onSelect = { draftSelected = it },
                                label = stringResource(R.string.form_dialog_select_label),
                            )
                        }
                    }
                },
                buttons = {
                    MaiButton(
                        text = stringResource(R.string.form_dialog_cancel),
                        onClick = onDismiss,
                        style = MaiButtonStyle.Text,
                    )
                    MaiButton(
                        text = stringResource(R.string.form_dialog_confirm),
                        onClick = { onConfirm(JsonPrimitive(draftSelected)) },
                        style = MaiButtonStyle.Primary,
                    )
                },
            )
        }

        FormControl.Slider -> {
            val range: ClosedFloatingPointRange<Double> = field.range ?: DEFAULT_SLIDER_RANGE
            var draftValue by remember(view.state.current) {
                mutableFloatStateOf(
                    view.state.current
                        .numberValue(fallback = range.start)
                        .toFloat()
                        .coerceIn(range.start.toFloat(), range.endInclusive.toFloat()),
                )
            }
            MaiDialogContent(
                title = field.label,
                onDismiss = onDismiss,
                body = {
                    Column(
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                    ) {
                        description?.let { desc ->
                            MaiText(text = desc, role = MaiTextRole.Body, tone = MaiTextTone.Secondary)
                        }
                        MaiSlider(
                            value = draftValue,
                            onValueChange = { draftValue = it },
                            range = range.start.toFloat()..range.endInclusive.toFloat(),
                            steps = field.sliderSteps(),
                            label = stringResource(R.string.form_dialog_value_label),
                            valueText = draftValue.toDouble().displayText(),
                        )
                    }
                },
                buttons = {
                    MaiButton(
                        text = stringResource(R.string.form_dialog_cancel),
                        onClick = onDismiss,
                        style = MaiButtonStyle.Text,
                    )
                    MaiButton(
                        text = stringResource(R.string.form_dialog_confirm),
                        onClick = { onConfirm(JsonPrimitive(draftValue.toDouble())) },
                        style = MaiButtonStyle.Primary,
                    )
                },
            )
        }

        FormControl.Tags -> {
            StringArrayEditDialog(
                view = view,
                errorText = errorText,
                onConfirm = onConfirm,
                onDismiss = onDismiss,
            )
        }

        FormControl.Password -> {
            MaiDialogContent(
                title = field.label,
                onDismiss = onDismiss,
                body = {
                    Column(
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                    ) {
                        description?.let { desc ->
                            MaiText(text = desc, role = MaiTextRole.Body, tone = MaiTextTone.Secondary)
                        }
                        PasswordFieldItem(
                            view = view,
                            onChange = { _, value -> onConfirm(value) },
                            resetKey = passwordResetKey,
                            labelOverride = stringResource(R.string.form_dialog_input_label),
                        )
                    }
                },
                buttons = {
                    MaiButton(
                        text = stringResource(R.string.form_dialog_confirm),
                        onClick = onDismiss,
                        style = MaiButtonStyle.Primary,
                    )
                },
            )
        }

        FormControl.RawJson -> {
            val current = view.state.current
            val isStringArray: Boolean =
                current is JsonArray &&
                    current.all { item -> item is JsonPrimitive && item.isString }
            if (isStringArray) {
                StringArrayEditDialog(
                    view = view,
                    errorText = errorText,
                    onConfirm = onConfirm,
                    onDismiss = onDismiss,
                )
            } else {
                val textState =
                    remember(field.path) {
                        val raw: String =
                            view.state.current
                                ?.takeUnless { element -> element is JsonNull }
                                ?.toString()
                                .orEmpty()
                        TextFieldState(raw.ifBlank { "[]" })
                    }
                var parseError by remember(field.path) { mutableStateOf<String?>(null) }
                val invalidJsonMessage: String = stringResource(R.string.form_json_invalid)
                MaiDialogContent(
                    title = field.label,
                    onDismiss = onDismiss,
                    body = {
                        Column(
                            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                        ) {
                            description?.let { desc ->
                                MaiText(text = desc, role = MaiTextRole.Body, tone = MaiTextTone.Secondary)
                            }
                            MaiCodeEditor(
                                state = textState,
                                language = CodeLanguage.Json,
                                readOnly = !view.state.editable,
                            )
                            parseError?.let { message ->
                                MaiText(text = message, role = MaiTextRole.Caption, tone = MaiTextTone.Danger)
                            }
                        }
                    },
                    buttons = {
                        MaiButton(
                            text = stringResource(R.string.form_dialog_cancel),
                            onClick = onDismiss,
                            style = MaiButtonStyle.Text,
                        )
                        MaiButton(
                            text = stringResource(R.string.form_dialog_confirm),
                            onClick = {
                                val parsed: JsonElement? =
                                    try {
                                        ContractJson.parseToJsonElement(textState.text.toString())
                                    } catch (error: SerializationException) {
                                        null
                                    }
                                if (parsed == null) {
                                    parseError = invalidJsonMessage
                                } else {
                                    parseError = null
                                    onConfirm(parsed)
                                }
                            },
                            style = MaiButtonStyle.Primary,
                        )
                    },
                )
            }
        }

        else -> {
            onDismiss()
        }
    }
}

@Composable
private fun StringArrayEditDialog(
    view: FormFieldView,
    errorText: String?,
    onConfirm: (JsonElement) -> Unit,
    onDismiss: () -> Unit,
) {
    val field = view.field
    val initialList = view.state.current.stringList()
    val initialRaw: String =
        view.state.current
            ?.takeUnless { element -> element is JsonNull }
            ?.toString()
            .orEmpty()

    var isRawMode by remember(field.path) { mutableStateOf(false) }
    var draftTags by remember(view.state.current) { mutableStateOf(initialList) }
    var rawError by remember(field.path) { mutableStateOf<String?>(null) }
    val invalidArrayMessage: String = stringResource(R.string.form_tags_raw_invalid_array)
    val rawTextState =
        remember(field.path) {
            val text = initialRaw.ifBlank { "[]" }
            TextFieldState(text)
        }

    val description: String? = distinctDescription(field)

    MaiDialogContent(
        title = field.label,
        onDismiss = onDismiss,
        body = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                description?.let { desc ->
                    MaiText(text = desc, role = MaiTextRole.Body, tone = MaiTextTone.Secondary)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MaiText(
                        text = if (isRawMode) "代码编辑方式" else "标签芯片方式",
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                    MaiButton(
                        text = if (isRawMode) "切换至标签编辑" else "切换至原始编辑",
                        onClick = {
                            if (!isRawMode) {
                                rawTextState.setTextAndPlaceCursorAtEnd(formatStringListJson(draftTags))
                                rawError = null
                                isRawMode = true
                            } else {
                                val parsed: List<String>? = parseStringArrayJson(rawTextState.text.toString())
                                if (parsed == null) {
                                    rawError = invalidArrayMessage
                                } else {
                                    draftTags = parsed
                                    rawError = null
                                    isRawMode = false
                                }
                            }
                        },
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                    )
                }

                if (!isRawMode) {
                    StringListGridBody(
                        fieldLabel = field.label,
                        items = draftTags,
                        editable = view.state.editable,
                        onItemsChange = { updated -> draftTags = updated },
                        draftResetKey = field.path,
                    )
                    ErrorLine(errorText = errorText)
                } else {
                    MaiCodeEditor(
                        state = rawTextState,
                        language = CodeLanguage.Json,
                        readOnly = !view.state.editable,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp, max = 280.dp),
                    )
                    rawError?.let { message ->
                        MaiText(text = message, role = MaiTextRole.Caption, tone = MaiTextTone.Danger)
                    }
                }
            }
        },
        buttons = {
            MaiButton(
                text = stringResource(R.string.form_dialog_cancel),
                onClick = onDismiss,
                style = MaiButtonStyle.Text,
            )
            MaiButton(
                text = stringResource(R.string.form_dialog_confirm),
                onClick = {
                    if (isRawMode) {
                        val parsed: List<String>? = parseStringArrayJson(rawTextState.text.toString())
                        if (parsed == null) {
                            rawError = invalidArrayMessage
                        } else {
                            rawError = null
                            onConfirm(JsonArray(parsed.map { item -> JsonPrimitive(item) }))
                        }
                    } else {
                        onConfirm(JsonArray(draftTags.map { JsonPrimitive(it) }))
                    }
                },
                style = MaiButtonStyle.Primary,
            )
        },
    )
}

@Composable
private fun formatValuePreview(view: FormFieldView): String {
    val field = view.field
    val current = view.state.current
    return when (field.control) {
        FormControl.Text,
        is FormControl.TextArea,
        FormControl.CommaList,
        -> {
            val text = current.textValue()
            if (text.isBlank()) "" else text.replace("\n", " ").trim()
        }

        is FormControl.Number -> {
            current.textValue()
        }

        FormControl.Password -> {
            if (current.textValue().isNotEmpty() || view.modified) "••••••••" else ""
        }

        FormControl.Select,
        FormControl.DiscreteSlider,
        -> {
            val selectedId = current.textValue()
            val option = field.options.firstOrNull { it.id == selectedId }
            option?.label ?: selectedId
        }

        FormControl.Slider -> {
            val range = field.range ?: DEFAULT_SLIDER_RANGE
            current.numberValue(fallback = range.start).displayText()
        }

        FormControl.Tags -> {
            val list = current.stringList()
            if (list.isEmpty()) "" else list.joinToString(separator = ", ")
        }

        is FormControl.ObjectList -> {
            val count = (current as? JsonArray)?.size ?: 0
            if (count > 0) "$count 项" else ""
        }

        FormControl.KeyValuePairs -> {
            val count = (current as? JsonObject)?.size ?: 0
            if (count > 0) "$count 对" else ""
        }

        FormControl.RawJson -> {
            when (current) {
                is JsonArray -> if (current.isEmpty()) "" else "${current.size} 项"
                is JsonObject -> if (current.isEmpty()) "" else "${current.size} 对"
                is JsonPrimitive -> if (current.content == "[]" || current.content == "{}") "" else current.content
                else -> ""
            }
        }

        FormControl.Switch -> {
            if (current.textValue() == "true") "开" else "关"
        }
    }
}

/**
 * 按路径作用域查找专用编辑器：根表单直接匹配完整路径，元素层表单匹配“父路径 + []”前缀。
 */
internal fun resolveFieldEditor(
    fieldEditors: Map<String, FormFieldEditor>,
    prefix: String,
    path: FieldPath,
): FormFieldEditor? {
    val direct: FormFieldEditor? = fieldEditors[path.toString()]
    if (prefix.isBlank()) {
        return direct
    }
    val relative: String = path.segments.drop(1).joinToString(separator = ".")
    return fieldEditors["$prefix.$relative"] ?: direct
}

/** 元素层表单的前缀：父路径后追加 `[]` 段；嵌套时去掉元素根段。 */
internal fun elementEditorPrefix(
    parentPrefix: String,
    path: FieldPath,
): String {
    val relative: String =
        if (parentPrefix.isBlank()) {
            path.toString()
        } else {
            path.segments.drop(1).joinToString(separator = ".")
        }
    return if (parentPrefix.isBlank()) "$relative$ELEMENT_SEGMENT" else "$parentPrefix.$relative$ELEMENT_SEGMENT"
}

/**
 * 对象列表字段编辑器（docs/ARCHITECTURE.md §11.8）。
 *
 * 主视图呈现管理卡片与条目摘要；点击条目或添加按钮时打开自适应二级编辑浮层（MaiEditorSheet），
 * 在独立浮层中编辑单条对象字段，避免展开挤占垂直空间与输入键盘滚动冲突。
 */
@Composable
private fun ObjectListEditor(
    view: FormFieldView,
    errorText: String?,
    onChange: (JsonElement) -> Unit,
    focusEnhanced: Boolean = false,
    showAdvanced: Boolean = true,
    fieldEditorPrefix: String = "",
    editorContext: FormEditorContext = FormEditorContext.Empty,
) {
    val field: FormField = view.field
    val fieldState = view.state
    val elementSchema = (field.control as FormControl.ObjectList).elementSchema
    val items: JsonArray = fieldState.current as? JsonArray ?: JsonArray(emptyList())

    var editingIndex: Int? by remember(field.path) { mutableStateOf(null) }

    var currentItemForm: FormState? by remember(field.path, editingIndex) {
        val editingIndexSnapshot: Int? = editingIndex
        mutableStateOf(
            if (editingIndexSnapshot != null) {
                val initialJson: JsonObject =
                    if (editingIndexSnapshot < items.size) {
                        items[editingIndexSnapshot] as? JsonObject ?: JsonObject(emptyMap())
                    } else {
                        io.github.chinokou.maipanel.core.form.model
                            .schemaDefaults(elementSchema)
                    }
                FormState(
                    baseline = wrapInRoot(ITEM_ROOT, initialJson),
                    fields = formFieldsOf(elementSchema, FieldPath(listOf(ITEM_ROOT))),
                )
            } else {
                null
            },
        )
    }

    fun commitItem() {
        val form = currentItemForm ?: return
        val updatedItem: JsonElement = form.toSubmission()[ITEM_ROOT] ?: JsonObject(emptyMap())
        val list = items.toMutableList()
        val index = editingIndex ?: return
        if (index < list.size) {
            list[index] = updatedItem
        } else {
            list.add(updatedItem)
        }
        editingIndex = null
        onChange(JsonArray(list))
    }

    fun deleteItem(index: Int) {
        val list = items.toMutableList()
        if (index in list.indices) {
            list.removeAt(index)
            if (editingIndex == index) {
                editingIndex = null
            }
            onChange(JsonArray(list))
        }
    }

    val fieldLabel =
        field.label.ifBlank {
            field.path.segments
                .lastOrNull()
                .orEmpty()
        }
    val description: String? = distinctDescription(field)
    var expanded by remember(field.path) { mutableStateOf(false) }

    MaiExpandableField(
        title = fieldLabel,
        subtitle = description,
        infoDetails = listOfNotNull(description),
        expanded = expanded && fieldState.editable,
        onToggleExpanded = { expanded = !expanded },
        enabled = fieldState.editable,
        modified = fieldState.modified,
        advanced = field.advanced,
        focusEnhanced = focusEnhanced,
        errorText = errorText,
        trailingSummary = {
            MaiText(
                text = stringResource(R.string.form_object_count, items.size),
                role = MaiTextRole.Caption,
                tone = if (items.isEmpty()) MaiTextTone.Secondary else MaiTextTone.AccentText,
            )
        },
    ) {
        if (items.isEmpty()) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = MaiSpacing.inline),
                contentAlignment = Alignment.Center,
            ) {
                MaiText(
                    text = stringResource(R.string.form_object_empty, fieldLabel),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
        } else {
            items.forEachIndexed { index, element ->
                ObjectItemSummaryRow(
                    index = index,
                    element = element,
                    elementSchema = elementSchema,
                    onEdit = { editingIndex = index },
                )
            }
        }

        MaiButton(
            text = stringResource(R.string.form_object_add_named, fieldLabel),
            onClick = { editingIndex = items.size },
            style = MaiButtonStyle.Secondary,
            size = MaiButtonSize.Small,
            icon = MaiIcons.Action.add,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    val editingIndexSnapshot: Int? = editingIndex
    val isEditing = editingIndexSnapshot != null
    val isEditingExisting = editingIndexSnapshot != null && editingIndexSnapshot < items.size
    val sheetTitle =
        if (isEditingExisting) {
            stringResource(
                R.string.form_object_edit_title,
                fieldLabel.ifBlank { stringResource(R.string.form_object_default_item) },
            )
        } else {
            stringResource(
                R.string.form_object_add_title,
                fieldLabel.ifBlank { stringResource(R.string.form_object_default_item) },
            )
        }

    val isDirty: Boolean = currentItemForm?.modifiedPaths()?.isNotEmpty() == true

    MaiEditorSheet(
        visible = isEditing,
        title = sheetTitle,
        onDismiss = { editingIndex = null },
        confirmLabel = stringResource(R.string.form_object_done),
        onConfirm = ::commitItem,
        dirty = isDirty,
    ) {
        val form = currentItemForm
        if (form != null) {
            MaiForm(
                state = form,
                showAdvanced = showAdvanced,
                fieldEditorPrefix = elementEditorPrefix(fieldEditorPrefix, field.path),
                editorContext = editorContext,
                onChange = { path, value ->
                    currentItemForm = form.update(path, value)
                },
            )

            if (isEditingExisting) {
                Spacer(modifier = Modifier.height(MaiSpacing.inline))
                MaiButton(
                    text = stringResource(R.string.form_object_remove),
                    onClick = {
                        val targetIndex = editingIndex
                        if (targetIndex != null) {
                            deleteItem(targetIndex)
                        }
                    },
                    style = MaiButtonStyle.Danger,
                    icon = MaiIcons.Action.delete,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ObjectItemSummaryRow(
    index: Int,
    element: JsonElement,
    elementSchema: ConfigSchemaDto,
    onEdit: () -> Unit,
) {
    val title =
        objectItemSummary(
            element = element,
            elementSchema = elementSchema,
            fallback = stringResource(R.string.form_object_item, index + 1),
        )

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(MaiShape.field)
                .background(MaiColor.surface)
                .border(
                    width = 1.dp,
                    color = MaiColor.border.copy(alpha = 0.5f),
                    shape = MaiShape.field,
                ).clickable(onClick = onEdit)
                .padding(horizontal = MaiSpacing.field, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        Box(
            modifier =
                Modifier
                    .size(22.dp)
                    .clip(MaiShape.pill)
                    .background(MaiColor.surfaceSunken),
            contentAlignment = Alignment.Center,
        ) {
            MaiText(
                text = "${index + 1}",
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        }

        MaiText(
            text = title,
            role = MaiTextRole.Body,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        MaiIcon(
            ref = MaiIcons.Navigation.forward,
            contentDescription = null,
            tint = MaiColor.contentSecondary,
            modifier = Modifier.size(16.dp),
        )
    }
}

/**
 * 对象列表每个条目的摘要：按元素 schema 取前几个基础类型字段的可读值。
 *
 * 跳过对象、数组与未知类型，跳过密码字段与空值；数组只取字符串元素。
 */
private fun objectItemSummary(
    element: JsonElement,
    elementSchema: ConfigSchemaDto,
    fallback: String,
): String {
    val item: JsonObject = element as? JsonObject ?: return fallback
    val parts = mutableListOf<String>()
    elementSchema.fields.forEach { field ->
        if (parts.size >= OBJECT_SUMMARY_PART_LIMIT) {
            return@forEach
        }
        val kind: ConfigFieldKind = field.fieldKind()
        if (kind is ConfigFieldKind.ObjectKind || kind is ConfigFieldKind.UnknownKind) {
            return@forEach
        }
        if (field.widgetHint() == PASSWORD_WIDGET) {
            return@forEach
        }
        val value: JsonElement = item[field.name] ?: return@forEach
        if (kind is ConfigFieldKind.ArrayKind) {
            val strings: List<String> =
                (value as? JsonArray)
                    .orEmpty()
                    .mapNotNull { item ->
                        (item as? JsonPrimitive)?.takeIf { primitive -> primitive.isString }?.content?.takeIf { text -> text.isNotBlank() }
                    }
            if (strings.isNotEmpty()) {
                parts.add(strings.take(OBJECT_SUMMARY_ARRAY_LIMIT).joinToString(separator = ", "))
            }
            return@forEach
        }
        (value as? JsonPrimitive)
            ?.content
            ?.takeIf { text -> text.isNotBlank() }
            ?.let { text -> parts.add(text) }
    }
    return parts
        .distinct()
        .take(OBJECT_SUMMARY_PART_LIMIT)
        .joinToString(separator = " · ")
        .ifBlank { fallback }
}

private const val OBJECT_SUMMARY_PART_LIMIT: Int = 3
private const val OBJECT_SUMMARY_ARRAY_LIMIT: Int = 2
private const val PASSWORD_WIDGET: String = "password"

/** 字符串键值对的逐行编辑；键与值都以文本编辑。 */
@Composable
private fun KeyValueEditor(
    view: FormFieldView,
    onChange: (JsonElement) -> Unit,
) {
    val current: JsonObject = view.state.current as? JsonObject ?: JsonObject(emptyMap())
    var revision: Int by remember(view.field.path) { mutableIntStateOf(0) }
    val rows: MutableList<Pair<String, String>> =
        remember(view.field.path, current, revision) {
            current.entries.map { (key, value) -> key to value.textValue() }.toMutableList()
        }

    fun emit() {
        revision += 1
        onChange(JsonObject(rows.associate { (key, value) -> key to JsonPrimitive(value) }))
    }

    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
        rows.forEachIndexed { index, (key, value) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                MaiTextField(
                    value = key,
                    onValueChange = { text ->
                        rows[index] = text to rows[index].second
                        emit()
                    },
                    label = stringResource(R.string.form_key_value_key),
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(MaiSpacing.inline))
                MaiTextField(
                    value = value,
                    onValueChange = { text ->
                        rows[index] = rows[index].first to text
                        emit()
                    },
                    label = stringResource(R.string.form_key_value_value),
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(MaiSpacing.inline))
                MaiIconButton(
                    icon = MaiIcons.Action.delete,
                    contentDescription = stringResource(R.string.form_key_value_remove),
                    size = MaiButtonSize.Small,
                    style = MaiButtonStyle.Text,
                    tint = MaiColor.dangerText,
                    onClick = {
                        rows.removeAt(index)
                        emit()
                    },
                )
            }
        }
        MaiButton(
            text = stringResource(R.string.form_key_value_add),
            onClick = {
                rows += "" to ""
                emit()
            },
            style = MaiButtonStyle.Secondary,
        )
    }
}

@Composable
private fun PasswordFieldItem(
    view: FormFieldView,
    onChange: (FieldPath, JsonElement) -> Unit,
    resetKey: Any?,
    labelOverride: String? = null,
) {
    val field: FormField = view.field
    val textState: TextFieldState = remember(field.path) { TextFieldState() }
    var edited: Boolean by remember(field.path) { mutableStateOf(false) }
    var suppressEmpty: Boolean by remember(field.path) { mutableStateOf(false) }
    LaunchedEffect(resetKey) {
        if (textState.text.isNotEmpty()) {
            suppressEmpty = true
            textState.setTextAndPlaceCursorAtEnd("")
        }
    }
    LaunchedEffect(field.path) {
        androidx.compose.runtime.snapshotFlow { textState.text.toString() }.collect { text ->
            if (text.isEmpty()) {
                if (suppressEmpty) {
                    suppressEmpty = false
                    edited = false
                } else if (edited) {
                    onChange(field.path, JsonPrimitive(""))
                }
            } else {
                edited = true
                suppressEmpty = false
                onChange(field.path, JsonPrimitive(text))
            }
        }
    }
    MaiSecretField(
        state = textState,
        label = labelOverride ?: field.label,
        enabled = view.state.editable,
        errorText = formFieldErrorText(view.state),
    )
    if (view.modified) {
        MaiText(
            text = stringResource(R.string.form_password_modified),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
    }
}

/** 仅当字段说明与标题不同步重复时返回非空文本。 */
internal fun distinctDescription(field: FormField): String? {
    val desc: String = field.description?.trim().orEmpty()
    if (desc.isEmpty()) {
        return null
    }
    return desc.takeUnless { it == field.label.trim() }
}

@Composable
private fun ErrorLine(errorText: String?) {
    if (errorText == null) {
        return
    }
    MaiText(
        text = errorText,
        role = MaiTextRole.Caption,
        tone = MaiTextTone.Danger,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** 字段当前的本地校验或服务端 422 错误文字；无错误时返回空。 */
@Composable
public fun formFieldErrorText(fieldState: FieldState): String? = fieldState.localError?.message() ?: fieldState.serverError

@Composable
private fun FormError.message(): String =
    when (this) {
        FormError.Required -> stringResource(R.string.form_error_required)
        is FormError.BelowMinimum -> stringResource(R.string.form_error_minimum, minimum.displayText())
        is FormError.AboveMaximum -> stringResource(R.string.form_error_maximum, maximum.displayText())
        FormError.NotInteger -> stringResource(R.string.form_error_integer)
        is FormError.InvalidNumber -> stringResource(R.string.form_error_number, text)
        is FormError.NotInOptions -> stringResource(R.string.form_error_options, options.joinToString(separator = "、"))
        is FormError.NotMultiple -> stringResource(R.string.form_error_step, step.displayText())
        FormError.TalkTimeFormat -> stringResource(R.string.form_error_talk_time)
        is FormError.InvalidJson -> stringResource(R.string.form_error_json, reason)
    }

private fun groupedBySection(fields: List<FormFieldView>): List<Pair<String?, List<FormFieldView>>> {
    val groups: MutableList<Pair<String?, MutableList<FormFieldView>>> = mutableListOf()
    fields.forEach { field ->
        val existingIndex: Int = groups.indexOfFirst { group -> group.first == field.field.section }
        if (existingIndex >= 0) {
            groups[existingIndex].second += field
        } else {
            groups += field.field.section to mutableListOf(field)
        }
    }
    return groups.map { (section, sectionFields) -> section to sectionFields.toList() }
}

private const val ITEM_ROOT: String = "item"

/** schema 声明的字符串类型；逗号列表字段按它决定提交形状。 */
private const val SCHEMA_TYPE_STRING: String = "string"

/**
 * 解析代码编辑里的字符串数组；空文本、非法 JSON、非数组与含非字符串元素都返回 null。
 *
 * 返回 null 表示输入不成立，调用方保留对话框并显示错误，不把失败伪装成可提交的值。
 */
internal fun parseStringArrayJson(text: String): List<String>? {
    if (text.isBlank()) return null
    val element: JsonElement =
        try {
            ContractJson.parseToJsonElement(text)
        } catch (error: SerializationException) {
            return null
        }
    val array: JsonArray = element as? JsonArray ?: return null
    return array.map { item ->
        val primitive: JsonPrimitive = item as? JsonPrimitive ?: return null
        if (!primitive.isString) return null
        primitive.content
    }
}

private val DEFAULT_SLIDER_RANGE: ClosedFloatingPointRange<Double> = 0.0..100.0
private val DEFAULT_SELECT_SUMMARY_MAX_WIDTH: Dp = 140.dp

@MaiPreviews
@Composable
private fun MaiFormPreview() {
    MaiPreviewSurface {
        MaiForm(state = previewFormState(error = false), onChange = { _, _ -> })
    }
}

@MaiPreviews
@Composable
private fun MaiFormErrorPreview() {
    MaiPreviewSurface {
        MaiForm(state = previewFormState(error = true), onChange = { _, _ -> })
    }
}

private fun previewFormState(error: Boolean): FormState {
    val fields: List<FormField> =
        listOf(
            FormField(
                path = FieldPath(listOf("bot", "nickname")),
                label = "机器人昵称",
                control = FormControl.Text,
                required = true,
            ),
            FormField(path = FieldPath(listOf("bot", "api_key")), label = "访问密钥", control = FormControl.Password),
            FormField(path = FieldPath(listOf("bot", "advanced")), label = "高级选项", control = FormControl.Text, advanced = true),
        )
    val baseline: JsonObject =
        JsonObject(
            mapOf(
                "bot" to
                    JsonObject(
                        mapOf(
                            "nickname" to JsonPrimitive("麦麦"),
                            "api_key" to JsonPrimitive("saved"),
                            "advanced" to JsonPrimitive("x"),
                        ),
                    ),
            ),
        )
    val state: FormState = FormState(baseline = baseline, fields = fields)
    return if (error) state.update(FieldPath(listOf("bot", "nickname")), JsonPrimitive("")) else state
}
