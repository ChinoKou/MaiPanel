package io.github.chinokou.maipanel.core.form.model

/**
 * 表单在界面状态中的投影（docs/ARCHITECTURE.md §11.6 第 1 条、§11.8）。
 *
 * 只含字段描述、非密码的字段状态与原始 JSON 控件的文本；[FormState] 与密码输入留在 ViewModel。
 */
public data class FormViewState(
    /** 按字段定义顺序排列的字段视图。 */
    public val fields: List<FormFieldView>,
    /** 定位不到字段的服务端错误。 */
    public val topErrors: List<String> = emptyList(),
    /** 原始 JSON 控件的展示文本，键是 `FieldPath.toString()`。 */
    public val rawTexts: Map<String, String> = emptyMap(),
) {
    /** 按路径取字段视图；路径不在表单中时为 null。 */
    public fun fieldView(path: FieldPath): FormFieldView? = fields.firstOrNull { view -> view.field.path == path }

    /** 按路径取字段状态；路径不在表单中时为 null。 */
    public fun fieldState(path: FieldPath): FieldState? = fieldView(path)?.state

    /** 原始 JSON 控件的展示文本；没有该字段时为空串。 */
    public fun rawText(path: FieldPath): String = rawTexts[path.toString()].orEmpty()
}

/** 一个字段在界面状态中的视图；密码字段的 [FieldState.current] 恒为 null。 */
public data class FormFieldView(
    public val field: FormField,
    public val state: FieldState,
    /** 字段相对基线是否修改；密码字段按是否收到输入判断。 */
    public val modified: Boolean = false,
)

/** 从 [FormState] 投影出不含密码值的界面状态。 */
public fun FormState.viewState(): FormViewState =
    FormViewState(
        fields =
            fields.map { field ->
                FormFieldView(
                    field = field,
                    state = fieldState(field.path) ?: FieldState(),
                    modified = isModified(field.path),
                )
            },
        topErrors = topErrors,
        rawTexts = fields.associate { field -> field.path.toString() to rawText(field.path) },
    )
