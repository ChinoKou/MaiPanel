package io.github.chinokou.maipanel.core.form.model

/**
 * 字段使用的控件（docs/ARCHITECTURE.md §11.8 第 2 条）。
 *
 * 控件按 schema 的 `x-widget` 选择；不识别的建议按字段类型退回到文本、数字、开关或原始 JSON。
 */
public sealed interface FormControl {
    /** 单行文本。 */
    public data object Text : FormControl

    /** 数字；[integer] 为 true 时只接受整数。 */
    public data class Number(
        public val integer: Boolean,
    ) : FormControl

    /** 密码输入；值不进入界面状态。 */
    public data object Password : FormControl

    /** 开关。 */
    public data object Switch : FormControl

    /** 多行文本；[rows] 是建议的显示行数。 */
    public data class TextArea(
        public val rows: Int = DEFAULT_TEXTAREA_ROWS,
    ) : FormControl

    /** 下拉选择。 */
    public data object Select : FormControl

    /** 数值滑块。 */
    public data object Slider : FormControl

    /** 离散滑块，取值来自字段的选项。 */
    public data object DiscreteSlider : FormControl

    /** 字符串数组的标签编辑器。 */
    public data object Tags : FormControl

    /** 以逗号分隔的字符串列表。 */
    public data object CommaList : FormControl

    /** 对象列表：按元素 schema 生成子表单，支持增删与排序。 */
    public data class ObjectList(
        public val elementSchema: io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto,
    ) : FormControl

    /** 字符串键值对：按行编辑键与值。 */
    public data object KeyValuePairs : FormControl

    /** 原始 JSON 文本。 */
    public data object RawJson : FormControl
}

/** 多行文本的默认行数。 */
public const val DEFAULT_TEXTAREA_ROWS: Int = 4

/** 文本字段的格式校验（docs/ARCHITECTURE.md §11.8 第 2 条）。 */
public enum class FieldFormat {
    /** 没有额外格式要求。 */
    Plain,

    /** 聊天时间：空、`*` 或 `HH:MM-HH:MM`。 */
    TalkTime,
}
