package io.github.chinokou.maipanel.core.common.platform

/** 纯文本文件导出结果（docs/ARCHITECTURE.md §5.1）。 */
public enum class TextExportResult {
    /** 已成功写入目标文档。 */
    Exported,

    /** 用户取消了文件选择。 */
    Cancelled,

    /** 写入或创建文件失败。 */
    Failed,
}

/** 将生成的文本内容导出到用户选择的目标文件。 */
public fun interface TextDocumentExporter {
    /**
     * 请求用户选取保存位置并写入 [content]。
     *
     * @param suggestedFileName 建议文件名，例如 `maibot-logs-20261118.txt`。
     * @param mimeType 文件 MIME 类型，例如 `text/plain`。
     * @param content 待写出的文本内容。
     */
    public suspend fun exportText(
        suggestedFileName: String,
        mimeType: String,
        content: Sequence<String>,
    ): TextExportResult
}
