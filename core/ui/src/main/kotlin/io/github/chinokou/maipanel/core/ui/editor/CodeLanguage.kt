package io.github.chinokou.maipanel.core.ui.editor

/** 编辑器支持的语言（docs/ARCHITECTURE.md §11.6 第 6 条）。 */
public enum class CodeLanguage {
    /** JSON。 */
    Json,

    /** 纯文本，不做语法分类。 */
    PlainText,
    ;

    /** 语言在词法分析器注册表中的标识。 */
    internal val tag: String
        get() =
            when (this) {
                Json -> "json"
                PlainText -> "plaintext"
            }
}
