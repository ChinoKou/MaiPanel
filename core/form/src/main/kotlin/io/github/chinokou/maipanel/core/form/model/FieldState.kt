package io.github.chinokou.maipanel.core.form.model

import kotlinx.serialization.json.JsonElement

/** 一个字段的状态（docs/ARCHITECTURE.md §11.8 第 3 条）。 */
public data class FieldState(
    /** 当前值；密码控件为 null。 */
    public val current: JsonElement? = null,
    /** 服务端基线值。 */
    public val baseline: JsonElement? = null,
    /** 本地校验错误；没有错误时为 null。 */
    public val localError: FormError? = null,
    /** 服务端 422 的错误文字；没有错误时为 null。 */
    public val serverError: String? = null,
    /** 是否可编辑。 */
    public val editable: Boolean = true,
) {
    /** 值相对基线是否修改；密码控件另经 `FormState.isModified` 判断。 */
    public val modified: Boolean
        get() = current != baseline
}

/** 本地校验错误；文案按界面语言在界面层选择（docs/ARCHITECTURE.md §11.9 第 1 条）。 */
public sealed interface FormError {
    /** 必填字段没有值。 */
    public data object Required : FormError

    /** 低于最小值。 */
    public data class BelowMinimum(
        public val minimum: Double,
    ) : FormError

    /** 高于最大值。 */
    public data class AboveMaximum(
        public val maximum: Double,
    ) : FormError

    /** 需要整数但输入带小数。 */
    public data object NotInteger : FormError

    /** 数字字段的输入不是数值。 */
    public data class InvalidNumber(
        public val text: String,
    ) : FormError

    /** 不在字段的选项内。 */
    public data class NotInOptions(
        public val options: List<String>,
    ) : FormError

    /** 不是步长的整数倍。 */
    public data class NotMultiple(
        public val step: Double,
    ) : FormError

    /** 不是聊天时间格式。 */
    public data object TalkTimeFormat : FormError

    /** 原始 JSON 无法解析；[reason] 带位置信息，[offset] 是可标出的字符下标（未知时为 -1）。 */
    public data class InvalidJson(
        public val reason: String,
        public val offset: Int = -1,
    ) : FormError
}

/**
 * 差异面板的一项（docs/ARCHITECTURE.md §11.6 第 7 条）。
 *
 * @param path 字段路径。
 * @param label 字段标签；服务端 schema 提供的本地化标签。
 * @param labelRes 界面文案的资源 id；非 null 时优先于 [label]。
 * @param baseline 编辑开始时的服务端基线值。
 * @param current 当前值。
 * @param server 重新读取后的服务端新基线；没有重新读取时为 null。
 * @param secret 是否为密码字段；为 true 时只显示“已修改”。
 * @param changedOnly 值无法以文字表达时只显示“已保存的值”与“新的值”。
 */
public data class FieldDiff(
    public val path: FieldPath,
    public val label: String,
    public val baseline: JsonElement?,
    public val current: JsonElement?,
    public val server: JsonElement? = null,
    public val secret: Boolean = false,
    public val labelRes: Int? = null,
    public val changedOnly: Boolean = false,
)
