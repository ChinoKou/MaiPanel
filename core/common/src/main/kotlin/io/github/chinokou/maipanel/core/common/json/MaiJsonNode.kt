package io.github.chinokou.maipanel.core.common.json

/**
 * 界面层使用的 JSON 节点模型（docs/ARCHITECTURE.md §11.5、§11.6 第 9 条）。
 *
 * `core:ui` 与 feature 的公开签名不出现序列化库的 `JsonElement`（R10），解析结果由 `core:contract`
 * 的原始 JSON 解析入口转换成这个模型。对象保持文档顺序；原始值与键都只保存文本，不做数值转换。
 */
public sealed interface MaiJsonNode {
    /** JSON 对象；[entries] 保持文档顺序。 */
    public data class Object(
        public val entries: List<Entry>,
    ) : MaiJsonNode {
        /** 对象的一个键值对。 */
        public data class Entry(
            public val key: String,
            public val value: MaiJsonNode,
        )
    }

    /** JSON 数组；[items] 保持文档顺序。 */
    public data class Array(
        public val items: List<MaiJsonNode>,
    ) : MaiJsonNode

    /**
     * JSON 原始值；[text] 是响应中的原文。
     *
     * 数字保持输入写法，不经过 `Long` 或 `Double` 转换；字符串是解码后的内容（不含两侧引号）；
     * `null` 的 [text] 为 `"null"`。
     */
    public data class Primitive(
        public val text: String,
        public val kind: PrimitiveKind,
    ) : MaiJsonNode
}

/** [MaiJsonNode.Primitive] 的种类。 */
public enum class PrimitiveKind {
    /** 字符串。 */
    String,

    /** 数字。 */
    Number,

    /** 布尔值。 */
    Boolean,

    /** `null`。 */
    Null,
}
