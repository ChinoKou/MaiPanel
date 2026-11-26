package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.common.platform.TextDocumentExporter
import io.github.chinokou.maipanel.core.common.platform.TextExportResult

/** 记录文本导出请求并返回预设结果的 [TextDocumentExporter] 测试替身。 */
public class FakeTextDocumentExporter(
    public var nextResult: TextExportResult = TextExportResult.Exported,
) : TextDocumentExporter {
    /** 一条被请求的导出内容。 */
    public data class ExportCall(
        public val suggestedFileName: String,
        public val mimeType: String,
        public val content: String,
    )

    private val mutableCalls: MutableList<ExportCall> = mutableListOf()

    /** 全部导出调用记录。 */
    public val calls: List<ExportCall>
        get() = mutableCalls.toList()

    override suspend fun exportText(
        suggestedFileName: String,
        mimeType: String,
        content: Sequence<String>,
    ): TextExportResult {
        mutableCalls += ExportCall(suggestedFileName = suggestedFileName, mimeType = mimeType, content = content.joinToString("\n"))
        return nextResult
    }
}
