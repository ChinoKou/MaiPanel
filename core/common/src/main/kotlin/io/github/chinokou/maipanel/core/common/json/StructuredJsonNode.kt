package io.github.chinokou.maipanel.core.common.json

/**
 * 与具体序列化库解耦的结构化 JSON 不可变节点模型。
 *
 * 由 `:core:contract` 负责解析生成，供领域模型、界面状态与 `:core:ui` 渲染组件安全传递与展示。
 */
public sealed interface StructuredJsonNode {
    /** JSON 对象节点，保留成员原始顺序。 */
    public data class ObjectNode(
        public val entries: List<Pair<String, StructuredJsonNode>>,
    ) : StructuredJsonNode

    /** JSON 数组节点。 */
    public data class ArrayNode(
        public val items: List<StructuredJsonNode>,
    ) : StructuredJsonNode

    /** 字符串标量节点。 */
    public data class StringNode(
        public val value: String,
    ) : StructuredJsonNode

    /** 数值标量节点，保留原始数字文本展示精度。 */
    public data class NumberNode(
        public val raw: String,
    ) : StructuredJsonNode

    /** 布尔标量节点。 */
    public data class BooleanNode(
        public val value: Boolean,
    ) : StructuredJsonNode

    /** 空值节点。 */
    public data object NullNode : StructuredJsonNode
}

/**
 * 已预处理完成的 JSON 展示文档。
 *
 * @param root 解析后的结构化节点树；当原始文本非合法 JSON 时为 `null`。
 * @param prettyText 经两空格缩进美化后的文本；解析失败时保留原始文本用于源码回退显示。
 */
public data class StructuredJsonDocument(
    public val root: StructuredJsonNode?,
    public val prettyText: String,
) {
    /** 当前文档是否具备可图形化渲染的结构化节点树。 */
    public val hasStructuredTree: Boolean
        get() = root != null
}
