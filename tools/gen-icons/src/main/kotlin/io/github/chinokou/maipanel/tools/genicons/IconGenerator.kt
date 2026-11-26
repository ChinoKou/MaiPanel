package io.github.chinokou.maipanel.tools.genicons

import java.security.MessageDigest

/** 圆头变体的线宽。 */
internal const val ROUND_STROKE_WIDTH: Float = 1.8f

/** 方头变体的线宽。 */
internal const val SQUARE_STROKE_WIDTH: Float = 2.5f

private const val GENERATED_PACKAGE: String = "io.github.chinokou.maipanel.core.designsystem.icon.generated"

private const val GENERATED_FILE_COMMENT: String =
    "由 core:designsystem/src/main/icons 的 SVG 源文件生成，禁止手改；重新生成的方法见 docs/ARCHITECTURE.md §11.4"

/**
 * 生成 `MaiIconsGenerated.kt` 的源码文本（docs/ARCHITECTURE.md R12）。
 *
 * 两套变体共用同一批路径数据，分别给出线宽、端点与连接方式；文件头部与文件末尾各写一次内容
 * 校验值，校验值按图标数据计算，与排版无关。
 */
internal fun generateIconFile(
    sources: List<IconSource>,
    checksum: String = iconChecksum(sources),
): String {
    val builder: StringBuilder = StringBuilder()
    builder.appendLine("// $GENERATED_FILE_COMMENT")
    builder.appendLine("// 内容校验值（SHA-256）：$checksum")
    builder.appendLine("package $GENERATED_PACKAGE")
    builder.appendLine()
    builder.appendLine("import androidx.compose.ui.graphics.StrokeCap")
    builder.appendLine("import androidx.compose.ui.graphics.StrokeJoin")
    builder.appendLine()
    appendDeclarations(builder)
    appendVariant(
        builder = builder,
        propertyName = "roundIconVectors",
        kdoc = "圆头变体：线宽 $ROUND_STROKE_WIDTH、圆头端点与圆角连接。",
        strokeWidth = ROUND_STROKE_WIDTH,
        strokeCap = "StrokeCap.Round",
        strokeJoin = "StrokeJoin.Round",
        sources = sources,
    )
    appendVariant(
        builder = builder,
        propertyName = "squareIconVectors",
        kdoc = "方头变体：线宽 $SQUARE_STROKE_WIDTH、方头端点与尖角连接。",
        strokeWidth = SQUARE_STROKE_WIDTH,
        strokeCap = "StrokeCap.Square",
        strokeJoin = "StrokeJoin.Miter",
        sources = sources,
    )
    builder.appendLine("/** 图标源数据的内容校验值（docs/ARCHITECTURE.md R12）。 */")
    builder.appendLine("internal const val ICON_CONTENT_SHA256: String = \"$checksum\"")
    return builder.toString()
}

/** 按标识排序，把每个图标写成一行 `id\\t镜像\\t填充标记与路径`，对 UTF-8 字节取 SHA-256。 */
internal fun iconChecksum(sources: List<IconSource>): String {
    val payload: String =
        sources
            .sortedBy { source -> source.id }
            .joinToString(separator = "\n") { source ->
                val paths: String =
                    source.paths.joinToString(separator = ";") { path ->
                        (if (path.filled) "fill:" else "stroke:") + path.pathData
                    }
                "${source.id}\t${source.autoMirror}\t$paths"
            }
    val digest: ByteArray = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
    return digest.joinToString(separator = "") { byte -> (byte.toInt() and 0xFF).toString(16).padStart(2, '0') }
}

private fun appendDeclarations(builder: StringBuilder) {
    builder.appendLine("/** 图标的一条路径；`filled` 为 true 时使用填充而不是描边。 */")
    builder.appendLine("internal data class MaiIconPath(")
    builder.appendLine("    val pathData: String,")
    builder.appendLine("    val filled: Boolean,")
    builder.appendLine(")")
    builder.appendLine()
    builder.appendLine("/** 一个图标在一个变体下的矢量数据。 */")
    builder.appendLine("internal data class MaiIconVector(")
    builder.appendLine("    val id: String,")
    builder.appendLine("    val autoMirror: Boolean,")
    builder.appendLine("    val strokeLineWidth: Float,")
    builder.appendLine("    val strokeLineCap: StrokeCap,")
    builder.appendLine("    val strokeLineJoin: StrokeJoin,")
    builder.appendLine("    val paths: List<MaiIconPath>,")
    builder.appendLine(")")
    builder.appendLine()
}

private fun appendVariant(
    builder: StringBuilder,
    propertyName: String,
    kdoc: String,
    strokeWidth: Float,
    strokeCap: String,
    strokeJoin: String,
    sources: List<IconSource>,
) {
    builder.appendLine("/** $kdoc */")
    builder.appendLine("internal val $propertyName: List<MaiIconVector> =")
    builder.appendLine("    listOf(")
    sources.forEach { source ->
        builder.appendLine("        MaiIconVector(")
        builder.appendLine("            id = \"${source.id}\",")
        builder.appendLine("            autoMirror = ${source.autoMirror},")
        builder.appendLine("            strokeLineWidth = ${strokeWidth}f,")
        builder.appendLine("            strokeLineCap = $strokeCap,")
        builder.appendLine("            strokeLineJoin = $strokeJoin,")
        builder.appendLine("            paths =")
        builder.appendLine("                listOf(")
        source.paths.forEach { path ->
            builder.appendLine("                    MaiIconPath(")
            appendPathData(builder = builder, indent = "                        ", pathData = path.pathData)
            builder.appendLine("                        filled = ${path.filled},")
            builder.appendLine("                    ),")
        }
        builder.appendLine("                ),")
        builder.appendLine("        ),")
    }
    builder.appendLine("    )")
    builder.appendLine()
}

/** 路径数据来自 SVG，只含数字、字母与空格；字符串字面量仍转义反斜杠与引号。 */
private fun escape(value: String): String = value.replace("\\", "\\\\").replace("\"", "\\\"")

/**
 * 写一条路径数据。单行放得下时写一行，放不下时按空格切成多段，用 `+` 连接；每行不超过 140 字符
 * （ktlint 的 `standard:max-line-length`）。
 */
private fun appendPathData(
    builder: StringBuilder,
    indent: String,
    pathData: String,
) {
    val escaped: String = escape(pathData)
    val singleLine: String = "${indent}pathData = \"$escaped\","
    if (singleLine.length <= MAX_LINE_LENGTH) {
        builder.appendLine(singleLine)
        return
    }
    builder.appendLine("${indent}pathData =")
    val chunks: List<String> = splitIntoChunks(escaped, PATH_CHUNK_LENGTH)
    chunks.forEachIndexed { index, chunk ->
        val suffix: String = if (index == chunks.lastIndex) "," else " +"
        val lineIndent: String = if (index == 0) "$indent    " else "$indent        "
        builder.appendLine("$lineIndent\"$chunk\"$suffix")
    }
}

/** 按空格把路径数据切成不超过 [limit] 字符的片段，尽量落在空格处。 */
private fun splitIntoChunks(
    value: String,
    limit: Int,
): List<String> {
    val chunks: MutableList<String> = mutableListOf()
    var rest: String = value
    while (rest.length > limit) {
        val spaceIndex: Int = rest.lastIndexOf(' ', startIndex = limit)
        val cut: Int = if (spaceIndex > 0) spaceIndex else limit
        chunks += rest.substring(0, cut)
        rest = rest.substring(cut)
    }
    if (rest.isNotEmpty()) {
        chunks += rest
    }
    return chunks
}

private const val MAX_LINE_LENGTH: Int = 140

private const val PATH_CHUNK_LENGTH: Int = 100
