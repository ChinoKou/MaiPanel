package io.github.chinokou.maipanel.tools.contractextract

/**
 * 一份 Python 源码，以及把字符串与注释内容替换为空格后的等长副本。
 *
 * 结构解析（类、字段、装饰器、括号配对）只看去字符串副本；需要原文的取值（路径、标题、文档字符串）
 * 用原文偏移量截取。两份文本长度相同，偏移量可以互换。
 */
internal class PythonSource(
    val relativePath: String,
    val text: String,
) {
    val sanitized: String = PythonText.sanitize(text)

    private val lineStarts: IntArray
    private val lineEnds: IntArray

    init {
        val starts: MutableList<Int> = mutableListOf()
        val ends: MutableList<Int> = mutableListOf()
        var start = 0
        var index = 0
        while (index <= text.length) {
            if (index == text.length || text[index] == '\n') {
                starts += start
                ends += index
                start = index + 1
            }
            index++
        }
        lineStarts = starts.toIntArray()
        lineEnds = ends.toIntArray()
    }

    val lineCount: Int
        get() = lineStarts.size

    /** 模块路径，形如 `src.webui.routers.config`；`__init__.py` 归到包路径。 */
    val moduleName: String =
        relativePath
            .removeSuffix(".py")
            .replace('\\', '/')
            .replace('/', '.')
            .removeSuffix(".__init__")

    fun lineStart(index: Int): Int = lineStarts[index]

    fun lineEnd(index: Int): Int = lineEnds[index]

    /** 原始行内容，去掉行尾换行符与回车符。 */
    fun line(index: Int): String {
        var end: Int = lineEnds[index]
        if (end > lineStarts[index] && text[end - 1] == '\r') end -= 1
        return text.substring(lineStarts[index], end)
    }

    /** 去字符串副本的对应行。 */
    fun sanitizedLine(index: Int): String = sanitized.substring(lineStarts[index], lineEnds[index])

    /** 原始行的缩进空格数。 */
    fun indentOf(index: Int): Int {
        var count = 0
        var offset = lineStarts[index]
        while (offset < lineEnds[index] && text[offset] == ' ') {
            count++
            offset++
        }
        return count
    }

    /** 原始行去掉缩进后的起始偏移量。 */
    fun contentStart(index: Int): Int = lineStarts[index] + indentOf(index)

    /** 偏移量所在的行号（从 0 开始）。 */
    fun lineOf(offset: Int): Int {
        var low = 0
        var high = lineStarts.size - 1
        val target: Int = offset.coerceIn(0, text.length)
        while (low < high) {
            val middle: Int = (low + high + 1) / 2
            if (lineStarts[middle] <= target) low = middle else high = middle - 1
        }
        return low
    }

    /** 从 [openOffset] 的开括号开始，返回与之配对的闭括号偏移量；找不到返回 -1。 */
    fun findClosing(openOffset: Int): Int {
        var depth = 0
        var index = openOffset
        while (index < sanitized.length) {
            when (sanitized[index]) {
                '(', '[', '{' -> {
                    depth++
                }

                ')', ']', '}' -> {
                    depth--
                    if (depth == 0) return index
                }
            }
            if (depth < 0) return -1
            index++
        }
        return -1
    }

    /**
     * 解析从 [openOffset] 开始的一次调用：返回按顺序的位置参数范围与关键字参数范围。
     *
     * 关键字参数的名字与值以 `name=value` 分割，值范围不含 `name=` 前缀。
     */
    fun callArguments(openOffset: Int): CallArguments {
        val close: Int = findClosing(openOffset)
        require(close > openOffset) { "$relativePath：括号不配对，偏移 $openOffset" }
        val positional: MutableList<IntRange> = mutableListOf()
        val keywords: MutableMap<String, IntRange> = mutableMapOf()
        var depth = 0
        var start = openOffset + 1
        var index = openOffset + 1
        while (index <= close) {
            val character: Char = if (index == close) ',' else sanitized[index]
            when (character) {
                '(', '[', '{' -> {
                    depth++
                }

                ')', ']', '}' -> {
                    depth--
                }

                ',' -> {
                    if (depth == 0) {
                        addArgument(this, start, index, positional, keywords)
                        start = index + 1
                    }
                }
            }
            index++
        }
        return CallArguments(positional = positional, keywords = keywords)
    }

    /** 列表字面量的元素范围；[openOffset] 指向 `[`。 */
    fun listElements(openOffset: Int): List<IntRange> {
        val close: Int = findClosing(openOffset)
        require(close > openOffset) { "$relativePath：方括号不配对，偏移 $openOffset" }
        val elements: MutableList<IntRange> = mutableListOf()
        var depth = 0
        var start = openOffset + 1
        var index = openOffset + 1
        while (index <= close) {
            val character: Char = if (index == close) ',' else sanitized[index]
            when (character) {
                '(', '[', '{' -> {
                    depth++
                }

                ')', ']', '}' -> {
                    depth--
                }

                ',' -> {
                    if (depth == 0) {
                        if (original(start until index).isNotEmpty()) elements += start until index
                        start = index + 1
                    }
                }
            }
            index++
        }
        return elements
    }

    /** 原文截取并去掉首尾空白。 */
    fun original(range: IntRange): String = text.substring(range.first, range.last + 1).trim()

    private fun addArgument(
        source: PythonSource,
        start: Int,
        end: Int,
        positional: MutableList<IntRange>,
        keywords: MutableMap<String, IntRange>,
    ) {
        if (source.original(start until end).isEmpty()) return
        val equals: Int = findKeywordEquals(source, start, end)
        if (equals < 0) {
            positional += start until end
            return
        }
        val name: String = source.sanitized.substring(start, equals).trim()
        keywords[name] = (equals + 1) until end
    }

    /** 在参数范围内找顶层的单个 `=`（排除 `==`、`>=` 等）；找不到返回 -1。 */
    private fun findKeywordEquals(
        source: PythonSource,
        start: Int,
        end: Int,
    ): Int {
        var depth = 0
        var index = start
        while (index < end) {
            val character: Char = source.sanitized[index]
            when {
                character == '(' || character == '[' || character == '{' -> {
                    depth++
                }

                character == ')' || character == ']' || character == '}' -> {
                    depth--
                }

                character == '=' && depth == 0 -> {
                    val previous: Char = if (index > start) source.sanitized[index - 1] else ' '
                    val next: Char = if (index + 1 < end) source.sanitized[index + 1] else ' '
                    if (previous !in "=!<>" && next != '=') return index
                }
            }
            index++
        }
        return -1
    }
}

/** 一次调用的参数：位置参数按出现顺序，关键字参数按名字。 */
internal data class CallArguments(
    val positional: List<IntRange>,
    val keywords: Map<String, IntRange>,
)

/** Python 源码的文本级操作。 */
internal object PythonText {
    private val STRING_PREFIX_LETTERS: Set<Char> = setOf('r', 'R', 'b', 'B', 'u', 'U', 'f', 'F')

    /**
     * 把注释与字符串字面量的内容替换为空格，换行符保留，长度与原文相同。
     *
     * 三引号字符串整段替换；转义符后的字符一并替换，避免把转义引号当成结束符。
     */
    fun sanitize(text: String): String {
        val builder: StringBuilder = StringBuilder(text.length)
        var index = 0
        while (index < text.length) {
            val character: Char = text[index]
            when {
                character == '#' -> {
                    while (index < text.length && text[index] != '\n') {
                        builder.append(' ')
                        index++
                    }
                }

                character == '\'' || character == '"' -> {
                    val triple: Boolean =
                        index + 2 < text.length && text[index + 1] == character && text[index + 2] == character
                    if (triple) {
                        builder.append("   ")
                        index += 3
                        index = blankUntilTripleQuote(text, index, character, builder)
                    } else {
                        builder.append(' ')
                        index++
                        index = blankUntilQuote(text, index, character, builder)
                    }
                }

                else -> {
                    builder.append(character)
                    index++
                }
            }
        }
        return builder.toString()
    }

    private fun blankUntilTripleQuote(
        text: String,
        start: Int,
        quote: Char,
        builder: StringBuilder,
    ): Int {
        var index = start
        while (index < text.length) {
            val triple: Boolean =
                index + 2 < text.length && text[index] == quote && text[index + 1] == quote && text[index + 2] == quote
            if (triple) {
                builder.append("   ")
                return index + 3
            }
            val character: Char = text[index]
            builder.append(if (character == '\n') '\n' else ' ')
            index++
        }
        return index
    }

    private fun blankUntilQuote(
        text: String,
        start: Int,
        quote: Char,
        builder: StringBuilder,
    ): Int {
        var index = start
        while (index < text.length) {
            val character: Char = text[index]
            when {
                character == '\\' -> {
                    builder.append(' ')
                    if (index + 1 < text.length) {
                        builder.append(if (text[index + 1] == '\n') '\n' else ' ')
                        index += 2
                    } else {
                        index++
                    }
                }

                character == quote -> {
                    builder.append(' ')
                    return index + 1
                }

                character == '\n' -> {
                    builder.append('\n')
                    return index + 1
                }

                else -> {
                    builder.append(' ')
                    index++
                }
            }
        }
        return index
    }

    /**
     * 解析一个只由单个字符串字面量组成的片段；不是字面量（标识符、拼接、f-string 插值以外的情况）
     * 时返回 null。
     */
    fun parseStringLiteral(raw: String): String? {
        var text: String = raw.trim()
        if (text.isEmpty()) return null
        var prefixLength = 0
        while (prefixLength < 2 && prefixLength < text.length && text[prefixLength] in STRING_PREFIX_LETTERS) {
            prefixLength++
        }
        text = text.substring(prefixLength)
        if (text.length >= 6 && (text.startsWith("\"\"\"") || text.startsWith("'''"))) {
            val quote: String = text.substring(0, 3)
            if (!text.endsWith(quote)) return null
            return text.substring(3, text.length - 3)
        }
        if (text.length < 2) return null
        val quote: Char = text.first()
        if ((quote != '"' && quote != '\'') || text.last() != quote) return null
        return unescape(text.substring(1, text.length - 1))
    }

    /** 解析一个整数或布尔字面量，用于 `__ui_*__` 的取值。 */
    fun parseScalarLiteral(raw: String): String? {
        val text: String = raw.trim()
        val literal: String? = parseStringLiteral(text)
        if (literal != null) return literal
        if (text == "True" || text == "False" || text.toIntOrNull() != null) return text
        return null
    }

    private fun unescape(text: String): String {
        val builder: StringBuilder = StringBuilder(text.length)
        var index = 0
        while (index < text.length) {
            val character: Char = text[index]
            if (character == '\\' && index + 1 < text.length) {
                when (val escaped: Char = text[index + 1]) {
                    'n' -> builder.append('\n')
                    't' -> builder.append('\t')
                    'r' -> builder.append('\r')
                    else -> builder.append(escaped)
                }
                index += 2
            } else {
                builder.append(character)
                index++
            }
        }
        return builder.toString()
    }
}
