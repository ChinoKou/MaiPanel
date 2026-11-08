package io.github.chinokou.maipanel.tools.genicons

import org.dom4j.Document
import org.dom4j.Element
import org.dom4j.io.SAXReader
import java.nio.file.Files
import java.nio.file.Path

/** 一条图标的路径：`pathData` 是 SVG 的 `d` 属性，`filled` 表示该路径使用填充而不是描边。 */
internal data class IconPath(
    val pathData: String,
    val filled: Boolean,
)

/** 一个图标：标识、是否镜像与路径列表。 */
internal data class IconSource(
    val id: String,
    val autoMirror: Boolean,
    val paths: List<IconPath>,
)

/** 图标源文件的格式问题；写出全部问题后由入口以非零状态退出。 */
internal class IconSourceException(
    val problems: List<String>,
) : Exception(problems.joinToString(separator = "\n"))

/**
 * 读取一个图标源文件（docs/ARCHITECTURE.md §11.4）。
 *
 * 只接受 24×24 视口、只含 `path` 元素的 SVG；其他元素、缺少 `d`、视口不符都算格式问题。
 * 路径的填充由 `data-fill="true"` 标注。
 */
internal fun parseIconSource(
    file: Path,
    autoMirror: Boolean,
): IconSource {
    val document: Document =
        try {
            SAXReader().read(file.toFile())
        } catch (exception: Exception) {
            throw IconSourceException(listOf("${file.fileName}：XML 解析失败：${exception.message}"))
        }
    val root: Element = document.rootElement
    val problems: MutableList<String> = mutableListOf()
    if (root.name != "svg") {
        throw IconSourceException(listOf("${file.fileName}：根元素必须是 svg，实际是 ${root.name}"))
    }
    val viewBox: String = root.attributeValue("viewBox").orEmpty()
    if (viewBox != ICON_VIEW_BOX) {
        throw IconSourceException(listOf("${file.fileName}：viewBox 必须是 $ICON_VIEW_BOX，实际是 $viewBox"))
    }
    val paths: List<IconPath> =
        root.elements().mapNotNull { element ->
            when {
                element.name != "path" -> {
                    problems += "${file.fileName}：只允许 path 元素，发现 ${element.name}"

                    null
                }

                element.attributeValue("d").isNullOrBlank() -> {
                    problems += "${file.fileName}：path 缺少 d 属性"
                    null
                }

                else -> {
                    IconPath(
                        pathData = element.attributeValue("d").trim(),
                        filled = element.attributeValue("data-fill") == "true",
                    )
                }
            }
        }
    if (paths.isEmpty()) {
        problems += "${file.fileName}：没有 path 元素"
    }
    if (problems.isNotEmpty()) {
        throw IconSourceException(problems)
    }
    return IconSource(
        id = file.fileName.toString().removeSuffix(".svg"),
        autoMirror = autoMirror,
        paths = paths,
    )
}

/** 读取源目录下的全部 SVG；标识取文件名，镜像清单缺失的条目算格式问题。 */
internal fun parseIconSources(
    directory: Path,
    mirroredIds: Set<String>,
): List<IconSource> {
    check(Files.isDirectory(directory)) { "图标源目录不存在：$directory" }
    val files: List<Path> =
        Files.newDirectoryStream(directory, "*.svg").use { stream ->
            stream.toList().sortedBy { path -> path.fileName.toString() }
        }
    if (files.isEmpty()) {
        throw IconSourceException(listOf("图标源目录没有 SVG 文件：$directory"))
    }
    val sources: List<IconSource> =
        files.map { file ->
            val id: String = file.fileName.toString().removeSuffix(".svg")
            if (!ICON_ID_PATTERN.matches(id)) {
                throw IconSourceException(listOf("${file.fileName}：文件名只能用小写字母、数字与连字符"))
            }
            parseIconSource(file = file, autoMirror = id in mirroredIds)
        }
    val unknownMirrors: List<String> = mirroredIds.filter { id -> sources.none { source -> source.id == id } }
    if (unknownMirrors.isNotEmpty()) {
        throw IconSourceException(unknownMirrors.map { id -> "镜像清单里的 $id 没有对应源文件" })
    }
    return sources
}

private val ICON_ID_PATTERN: Regex = Regex("[a-z][a-z0-9-]*")

/** 图标源文件的视口。 */
internal const val ICON_VIEW_BOX: String = "0 0 24 24"

/** 需要镜像的方向性图标。 */
internal val MIRRORED_ICON_IDS: Set<String> = setOf("back", "forward", "close", "menu", "expand", "collapse", "sort")
