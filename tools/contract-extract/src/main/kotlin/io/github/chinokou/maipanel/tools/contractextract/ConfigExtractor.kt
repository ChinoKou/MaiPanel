package io.github.chinokou.maipanel.tools.contractextract

/**
 * 从配置类源码里提取类、父类、类文档、`__ui_*__` 与字段声明。
 *
 * 配置类文件的写法固定：类在文件顶层，字段是类体内的带注解赋值，字段说明是赋值语句后紧跟的字符串。
 * 方法体与注释不参与解析；带不需要解析进模型的方法（`model_post_init`）按块整体跳过。
 */
internal class ConfigExtractor(
    private val sources: List<PythonSource>,
) {
    fun extract(): List<ExtractedConfigClass> {
        val rawClasses: List<RawClass> = sources.flatMap(::parseClasses)
        val configClassNames: Set<String> =
            rawClasses
                .map { it.name }
                .filter { name -> isConfigClass(name, rawClasses) }
                .toSet()
        return rawClasses.map { raw ->
            ExtractedConfigClass(
                file = raw.file,
                line = raw.line,
                name = raw.name,
                parents = raw.parents,
                docstring = raw.docstring,
                ui = raw.ui,
                fields = raw.fields.map { field -> buildField(field, configClassNames) },
            )
        }
    }

    private fun parseClasses(source: PythonSource): List<RawClass> {
        val result: MutableList<RawClass> = mutableListOf()
        var index = 0
        while (index < source.lineCount) {
            val line: String = source.sanitizedLine(index)
            val match: MatchResult? = CLASS_DECLARATION.find(line.trimStart())
            if (match == null) {
                index++
                continue
            }
            if (source.indentOf(index) != 0) {
                index++
                continue
            }
            val name: String = match.groupValues[1]
            val parents: List<String> =
                match.groupValues[2]
                    .split(',')
                    .map { part -> part.substringBefore('=').trim() }
                    .filter { part -> part.isNotEmpty() }
            var cursor: Int = nextContentLine(source, index + 1)
            if (cursor < 0) {
                result += RawClass(source.relativePath, index + 1, name, parents, null, emptyMap(), emptyList())
                break
            }
            val bodyIndent: Int = source.indentOf(cursor)
            var docstring: String? = null
            val triple: TripleDocument? = tripleDocumentAt(source, cursor)
            if (triple != null) {
                docstring = triple.content
                cursor = nextContentLine(source, triple.endLine + 1)
            }
            val ui: MutableMap<String, String> = mutableMapOf()
            val fields: MutableList<RawField> = mutableListOf()
            while (cursor in 0 until source.lineCount) {
                val currentIndent: Int = source.indentOf(cursor)
                if (currentIndent < bodyIndent) break
                if (currentIndent > bodyIndent) {
                    cursor++
                    continue
                }
                val sanitized: String = source.sanitizedLine(cursor).trim()
                if (sanitized.isEmpty()) {
                    cursor++
                    continue
                }
                if (sanitized.startsWith("def ") || sanitized.startsWith("async def ")) {
                    cursor = skipBlock(source, cursor, bodyIndent)
                    continue
                }
                if (sanitized.startsWith("__ui_")) {
                    ui[uiAttributeName(sanitized)] = parseValue(source, cursor)
                    cursor = nextContentLine(source, cursor + 1)
                    continue
                }
                val fieldMatch: MatchResult? = FIELD_ASSIGNMENT.find(sanitized)
                if (fieldMatch == null) {
                    cursor = nextContentLine(source, cursor + 1)
                    continue
                }
                val parsed: ParsedField = parseField(source, cursor, fieldMatch)
                var docEnd: Int = parsed.endLine
                val fieldDoc: TripleDocument? = tripleDocumentAt(source, nextContentLine(source, parsed.endLine + 1))
                if (fieldDoc != null) {
                    docEnd = fieldDoc.endLine
                }
                fields +=
                    RawField(
                        name = fieldMatch.groupValues[1],
                        annotation = parsed.annotation,
                        required = parsed.required,
                        defaultRaw = parsed.defaultRaw,
                        jsonSchemaExtraRaw = parsed.jsonSchemaExtraRaw,
                        docstring = fieldDoc?.content,
                    )
                cursor = nextContentLine(source, docEnd + 1)
            }
            result += RawClass(source.relativePath, index + 1, name, parents, docstring, ui, fields)
            index = nextClassLine(source, index + 1)
        }
        return result
    }

    /** 读取 `__ui_*__` 属性名：可能带注解（`__ui_parent__: ClassVar[str] = …`）或直接赋值。 */
    private fun uiAttributeName(sanitizedLine: String): String {
        val annotated: String = sanitizedLine.substringBefore(':').trim()
        if (annotated.startsWith("__ui_")) return annotated
        return sanitizedLine.substringBefore('=').trim()
    }

    private fun parseValue(
        source: PythonSource,
        lineIndex: Int,
    ): String {
        val sanitizedLine: String = source.sanitizedLine(lineIndex)
        val equals: Int = sanitizedLine.indexOf('=')
        if (equals < 0) return ""
        val valueText: String =
            source.text.substring(source.lineStart(lineIndex) + equals + 1, source.lineEnd(lineIndex)).trim()
        return PythonText.parseScalarLiteral(valueText) ?: valueText
    }

    private fun parseField(
        source: PythonSource,
        lineIndex: Int,
        match: MatchResult,
    ): ParsedField {
        val lineStart: Int = source.lineStart(lineIndex)
        val lineEnd: Int = source.lineEnd(lineIndex)
        val sanitizedLine: String = source.sanitizedLine(lineIndex)
        val colon: Int = sanitizedLine.indexOf(':')
        val equals: Int = findAssignment(sanitizedLine, colon + 1)
        val annotation: String =
            if (equals < 0) {
                source.text.substring(lineStart + colon + 1, lineEnd).trim()
            } else {
                source.text.substring(lineStart + colon + 1, lineStart + equals).trim()
            }
        if (equals < 0) {
            return ParsedField(annotation, required = true, defaultRaw = null, jsonSchemaExtraRaw = null, endLine = lineIndex)
        }
        val valueStart: Int = lineStart + equals + 1
        val valueTrimmed: String = source.text.substring(valueStart, lineEnd).trim()
        if (!valueTrimmed.startsWith("Field")) {
            return ParsedField(
                annotation = annotation,
                required = false,
                defaultRaw = valueTrimmed,
                jsonSchemaExtraRaw = null,
                endLine = lineIndex,
            )
        }
        val open: Int = source.sanitized.indexOf('(', valueStart)
        val close: Int = if (open < 0) -1 else source.findClosing(open)
        if (open < 0 || close < 0) {
            return ParsedField(annotation, required = true, defaultRaw = null, jsonSchemaExtraRaw = null, endLine = lineIndex)
        }
        val arguments: CallArguments = source.callArguments(open)
        val requiresValue: Boolean =
            !arguments.keywords.containsKey("default") && !arguments.keywords.containsKey("default_factory")
        val defaultRaw: String? = arguments.keywords["default"]?.let { range -> source.original(range) }
        val extraRaw: String? = arguments.keywords["json_schema_extra"]?.let { range -> source.original(range) }
        return ParsedField(
            annotation = annotation,
            required = requiresValue,
            defaultRaw = defaultRaw,
            jsonSchemaExtraRaw = extraRaw,
            endLine = source.lineOf(close),
        )
    }

    /** 在注解之后找顶层的赋值号；`==`、`>=` 等不算。 */
    private fun findAssignment(
        sanitizedLine: String,
        start: Int,
    ): Int {
        var depth = 0
        var index = start
        while (index < sanitizedLine.length) {
            val character: Char = sanitizedLine[index]
            when {
                character == '(' || character == '[' || character == '{' -> {
                    depth++
                }

                character == ')' || character == ']' || character == '}' -> {
                    depth--
                }

                character == '=' && depth == 0 -> {
                    val previous: Char = if (index > 0) sanitizedLine[index - 1] else ' '
                    val next: Char = if (index + 1 < sanitizedLine.length) sanitizedLine[index + 1] else ' '
                    if (previous !in "=!<>" && next != '=') return index
                }
            }
            index++
        }
        return -1
    }

    /** 从 [lineIndex] 开始的三引号字符串；不是三引号字符串时返回 null。 */
    private fun tripleDocumentAt(
        source: PythonSource,
        lineIndex: Int,
    ): TripleDocument? {
        if (lineIndex !in 0 until source.lineCount) return null
        val start: Int = source.contentStart(lineIndex)
        val quote: String =
            when {
                source.text.startsWith("\"\"\"", start) -> "\"\"\""
                source.text.startsWith("'''", start) -> "'''"
                else -> return null
            }
        val contentStart: Int = start + 3
        val close: Int = source.text.indexOf(quote, contentStart)
        if (close < 0) return null
        val endOffset: Int = close + 3
        return TripleDocument(
            content = source.text.substring(contentStart, close),
            endLine = source.lineOf(endOffset),
        )
    }

    /** 返回下一个原始内容非空的行号；没有则返回 -1。 */
    private fun nextContentLine(
        source: PythonSource,
        from: Int,
    ): Int {
        var index = from
        while (index < source.lineCount) {
            if (source.line(index).isNotBlank()) return index
            index++
        }
        return -1
    }

    /** 跳过从 [lineIndex] 开始的方法体，返回下一个类体语句的行号。 */
    private fun skipBlock(
        source: PythonSource,
        lineIndex: Int,
        bodyIndent: Int,
    ): Int {
        var index = lineIndex + 1
        while (index < source.lineCount) {
            if (source.line(index).isNotBlank() && source.indentOf(index) <= bodyIndent) return index
            index++
        }
        return index
    }

    /** 跳过当前类，返回下一个顶层类声明的行号。 */
    private fun nextClassLine(
        source: PythonSource,
        from: Int,
    ): Int {
        var index = from
        while (index < source.lineCount) {
            if (source.line(index).isNotBlank() && source.indentOf(index) == 0) return index
            index++
        }
        return index
    }

    private fun isConfigClass(
        name: String,
        classes: List<RawClass>,
    ): Boolean {
        val byName: Map<String, RawClass> = classes.associateBy { raw -> raw.name }
        val visited: MutableSet<String> = mutableSetOf()
        var current: String? = name
        while (current != null && visited.add(current)) {
            if (current == CONFIG_BASE) return true
            current = byName[current]?.parents?.firstOrNull()
        }
        return false
    }

    private fun buildField(
        field: RawField,
        configClassNames: Set<String>,
    ): ExtractedConfigField {
        val (type, itemsType) = mapType(field.annotation, configClassNames)
        val options: List<String>? = literalOptions(field.annotation)
        return ExtractedConfigField(
            name = field.name,
            annotation = field.annotation,
            type = type,
            itemsType = itemsType,
            options = options,
            required = field.required,
            defaultRaw = field.defaultRaw,
            jsonSchemaExtraRaw = field.jsonSchemaExtraRaw,
            docstring = field.docstring,
        )
    }

    private fun mapType(
        annotation: String,
        configClassNames: Set<String>,
    ): Pair<String, String?> {
        // 注解可能写成前向引用的字符串形式（list["ExtraPromptItem"]），去掉引号再判断。
        val text: String = annotation.replace(" ", "").replace("\"", "").replace("'", "")
        return when {
            text.startsWith("Literal[") -> {
                "select" to null
            }

            text == "bool" -> {
                "boolean" to null
            }

            text == "int" -> {
                "integer" to null
            }

            text == "float" -> {
                "number" to null
            }

            text == "str" -> {
                "string" to null
            }

            text.startsWith("dict[") || text.startsWith("Dict[") || text == "dict" || text == "Dict" -> {
                "object" to null
            }

            text.startsWith("Optional[") -> {
                "string" to null
            }

            isSequenceType(text) -> {
                val inner: String = text.substringAfter('[').substringBeforeLast(']')
                "array" to mapElementType(inner, configClassNames)
            }

            text in configClassNames -> {
                "object" to null
            }

            else -> {
                "string" to null
            }
        }
    }

    private fun mapElementType(
        inner: String,
        configClassNames: Set<String>,
    ): String {
        val text: String = inner.trim().replace("\"", "").replace("'", "")
        return when {
            text.startsWith("Literal[") -> "select"
            text == "bool" -> "boolean"
            text == "int" -> "integer"
            text == "float" -> "number"
            text == "str" -> "string"
            text.startsWith("dict[") || text == "dict" -> "object"
            text in configClassNames -> "object"
            else -> "string"
        }
    }

    private fun isSequenceType(text: String): Boolean = LIST_PREFIXES.any { prefix -> text.startsWith(prefix) }

    private fun literalOptions(annotation: String): List<String>? {
        val text: String = annotation.replace(" ", "")
        if (!text.startsWith("Literal[")) return null
        val inner: String = text.substringBeforeLast(']').removePrefix("Literal[")
        val options: List<String> =
            splitTopLevelCommas(inner).mapNotNull { part ->
                val trimmed: String = part.trim()
                PythonText.parseStringLiteral(trimmed) ?: trimmed.ifEmpty { null }
            }
        return options.ifEmpty { null }
    }

    private fun splitTopLevelCommas(text: String): List<String> {
        val parts: MutableList<String> = mutableListOf()
        var depth = 0
        var start = 0
        text.forEachIndexed { index, character ->
            when (character) {
                '(', '[', '{' -> {
                    depth++
                }

                ')', ']', '}' -> {
                    depth--
                }

                ',' -> {
                    if (depth == 0) {
                        parts += text.substring(start, index)
                        start = index + 1
                    }
                }
            }
        }
        parts += text.substring(start)
        return parts
    }

    private data class RawClass(
        val file: String,
        val line: Int,
        val name: String,
        val parents: List<String>,
        val docstring: String?,
        val ui: Map<String, String>,
        val fields: List<RawField>,
    )

    private data class RawField(
        val name: String,
        val annotation: String,
        val required: Boolean,
        val defaultRaw: String?,
        val jsonSchemaExtraRaw: String?,
        val docstring: String?,
    )

    private data class ParsedField(
        val annotation: String,
        val required: Boolean,
        val defaultRaw: String?,
        val jsonSchemaExtraRaw: String?,
        val endLine: Int,
    )

    private data class TripleDocument(
        val content: String,
        val endLine: Int,
    )

    private companion object {
        private const val CONFIG_BASE: String = "ConfigBase"
        private val CLASS_DECLARATION: Regex = Regex("^class\\s+(\\w+)\\s*(?:\\((.*?)\\))?\\s*:")
        private val FIELD_ASSIGNMENT: Regex = Regex("^([a-z_][A-Za-z0-9_]*)\\s*:")
        private val UI_ASSIGNMENT: Regex = Regex("^(__ui_\\w+__)\\s*=\\s*")
        private val LIST_PREFIXES: List<String> = listOf("list[", "List[", "set[", "Set[", "tuple[", "Tuple[")
    }
}
