package io.github.chinokou.maipanel.feature.expert.domain

import java.nio.charset.StandardCharsets
import java.util.Locale

/** 路径模板中的一个参数。 */
internal data class PathParameter(
    val name: String,
    val wildcard: Boolean,
)

/** 已替换路径参数的路径：[display] 供显示与 DELETE 确认，[encoded] 用于发出请求。 */
internal data class ResolvedPath(
    val display: String,
    val encoded: String,
)

/**
 * 路径模板的解析与替换（docs/ARCHITECTURE.md §7.4 第 2 条）。
 *
 * 模板里的参数写成 `{name}` 或 `{name:path}`；`:path` 参数保留 `/`，其余参数按路径段规则做百分号编码，
 * 只保留 RFC 3986 的非保留字符。
 */
internal object PathTemplate {
    private val parameterPattern: Regex = Regex("\\{([A-Za-z0-9_]+)(:path)?\\}")

    /** 模板中的参数，按出现顺序去重。 */
    fun parameters(template: String): List<PathParameter> =
        parameterPattern
            .findAll(template)
            .map { match ->
                PathParameter(name = match.groupValues[1], wildcard = match.groupValues[2].isNotEmpty())
            }.distinctBy { parameter -> parameter.name }
            .toList()

    /** 用 [values] 替换模板中的全部参数；没有给出的参数按空串处理。 */
    fun resolve(
        template: String,
        values: Map<String, String>,
    ): ResolvedPath {
        val display: String =
            parameterPattern.replace(template) { match ->
                values[match.groupValues[1]].orEmpty()
            }
        val encoded: String =
            parameterPattern.replace(template) { match ->
                encodePathValue(
                    value = values[match.groupValues[1]].orEmpty(),
                    keepSlash = match.groupValues[2].isNotEmpty(),
                )
            }
        return ResolvedPath(display = display, encoded = encoded)
    }
}

private const val PERCENT: String = "%"
private const val SLASH: Char = '/'

/** 非保留字符以外的字符按 UTF-8 字节编码；[keepSlash] 为 true 时保留 `/`。 */
private fun encodePathValue(
    value: String,
    keepSlash: Boolean,
): String {
    val builder: StringBuilder = StringBuilder()
    var index: Int = 0
    while (index < value.length) {
        val codePoint: Int = value.codePointAt(index)
        index += Character.charCount(codePoint)
        val character: Char = codePoint.toChar()
        if (codePoint < ASCII_MAX && (character.isUnreserved() || (keepSlash && character == SLASH))) {
            builder.append(character)
            continue
        }
        val bytes: ByteArray = String(Character.toChars(codePoint)).toByteArray(StandardCharsets.UTF_8)
        bytes.forEach { byte ->
            builder.append(PERCENT).append(String.format(Locale.ROOT, "%02X", byte.toInt() and BYTE_MASK))
        }
    }
    return builder.toString()
}

private const val ASCII_MAX: Int = 0x7F
private const val BYTE_MASK: Int = 0xFF

/** RFC 3986 的非保留字符。 */
private fun Char.isUnreserved(): Boolean =
    this in 'a'..'z' ||
        this in 'A'..'Z' ||
        this in '0'..'9' ||
        this == '-' ||
        this == '.' ||
        this == '_' ||
        this == '~'
