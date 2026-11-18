package io.github.chinokou.maipanel.core.contract.config

/**
 * 字段标签的来源（docs/ARCHITECTURE.md §11.8）。
 *
 * 占位标签（等于字段名）视为缺失，测试据此区分“真实本地化标签”“覆盖表条目”与“只有字段名”。
 */
public enum class LabelSource {
    /** 服务端提供的本地化标签。 */
    Localized,

    /** 客户端覆盖表补足的标签。 */
    Override,

    /** 退回到服务端字段说明。 */
    Docstring,

    /** 只有字段名，等于缺失。 */
    Placeholder,
}

/**
 * 字段呈现：标签、标签来源、控件类别与可见性。
 *
 * 契约层只描述“字段是什么”，控件如何绘制由 `core:form` 决定；[kind] 复用 [ConfigFieldKind]，
 * 不新增第二套控件类型。
 */
public data class FieldPresentation(
    public val label: String,
    public val labelSource: LabelSource,
    public val kind: ConfigFieldKind,
    public val advanced: Boolean = false,
    public val hidden: Boolean = false,
)
