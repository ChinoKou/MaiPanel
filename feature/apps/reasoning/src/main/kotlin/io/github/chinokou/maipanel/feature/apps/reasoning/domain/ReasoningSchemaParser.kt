package io.github.chinokou.maipanel.feature.apps.reasoning.domain

import io.github.chinokou.maipanel.core.common.json.StructuredJsonDocument
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.formatPrettyJson
import io.github.chinokou.maipanel.core.contract.formatPrettyJsonElement
import io.github.chinokou.maipanel.core.contract.parseStructuredJsonDocument
import io.github.chinokou.maipanel.core.contract.parseStructuredJsonFromElement
import io.github.chinokou.maipanel.core.contract.reasoning.ContextItemSnapshotDto
import io.github.chinokou.maipanel.core.contract.reasoning.GenerationAttemptSnapshotDto
import io.github.chinokou.maipanel.core.contract.reasoning.JargonLearningCallDto
import io.github.chinokou.maipanel.core.contract.reasoning.PromptHtmlUriParser
import io.github.chinokou.maipanel.core.contract.reasoning.ReasoningStructuredPromptParser
import io.github.chinokou.maipanel.core.contract.reasoning.StructuredPromptDocumentDto
import io.github.chinokou.maipanel.core.contract.reasoning.ToolDefinitionSnapshotDto
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * 推理记录的界面期领域映射与展示辅助。
 *
 * 协议层的多态 `ContextItem` 编解码与 v1-v5 旧格式迁移由 `core:contract` 的
 * [ReasoningStructuredPromptParser] 负责；本对象负责将协议快照映射为界面领域模型、
 * 阶段分组卡片、`<message>` 文本块、调度说明规整、重放草稿同步与导出昵称匿名化。
 */
public object ReasoningSchemaParser {
    private val STAGE_LABELS: Map<String, String> =
        mapOf(
            "emotion" to "表情包发送",
            "expression_learner" to "表达学习",
            "expression_selection" to "表达选择",
            "expression_selector" to "表达选择",
            "jargon_learner" to "黑话抽取",
            "jargon_learning_update" to "黑话含义推断",
            "llm_error" to "LLM 请求异常",
            "planner" to "规划器",
            "replyer" to "回复器",
            "timing_gate" to "时机判断",
        )

    private val CORE_STAGE_NAMES: List<String> = listOf("planner", "replyer")
    private val LLM_ERROR_STAGE_NAMES: List<String> = listOf("llm_error")
    private val REMOVED_STAGE_NAMES: List<String> = listOf("timing_gate", "reply_effect_judge")

    private val MESSAGE_TAG_REGEX: Regex = Regex("<message\\b([^>]*)>", RegexOption.IGNORE_CASE)
    private val MESSAGE_CLOSE_TAIL_REGEX: Regex = Regex("</message>\\s*$", RegexOption.IGNORE_CASE)
    private val ATTR_REGEX: Regex = Regex("([A-Za-z_][\\w:-]*)\\s*=\\s*\"([^\"]*)\"")
    private val SENT_CONTEXT_REGEX: Regex =
        Regex("^实际发送\\s*(\\d+)\\s*条(?:上下文|消息)(?:[（(].*[)）])?$")
    private val CHAT_MESSAGE_COUNT_REGEX: Regex = Regex("^聊天消息\\s*(\\d+)\\s*条$")
    private val TOOL_MESSAGE_COUNT_REGEX: Regex = Regex("^tool\\s*(\\d+)\\s*条$", RegexOption.IGNORE_CASE)
    private val TOOL_OVERFLOW_REGEX: Regex = Regex("^tool_turn_overflow\\s*([+-]?\\d+)$", RegexOption.IGNORE_CASE)
    private val COLON_KV_REGEX: Regex = Regex("^([^:：]{1,18})[:：]\\s*(.+)$")
    private val FENCED_JSON_REGEX: Regex =
        Regex("^```(?:json)?\\s*\\r?\\n([\\s\\S]*?)\\r?\\n?```$", RegexOption.IGNORE_CASE)

    public fun formatStageName(stage: String): String = STAGE_LABELS[stage] ?: stage

    /** 清理列表摘要中的 `动作：` 固定前缀，保留实际动作或工具序列。 */
    public fun normalizeActionPreview(raw: String): String =
        raw
            .trim()
            .removePrefix("动作：")
            .removePrefix("动作:")
            .trim()

    /** 按 MaiBotCore 规则把全部阶段卡片整理为 5 组（主流程、学习器、其余、默认折叠的 LLM 请求与不再使用）。 */
    public fun buildStageGroups(stages: List<ReasoningStageCard>): List<ReasoningStageGroup> {
        val byName: Map<String, ReasoningStageCard> = stages.associateBy { it.name }
        val used: MutableSet<String> = LinkedHashSet()

        fun takeNamed(names: List<String>): List<ReasoningStageCard> =
            names.mapNotNull { name ->
                val item: ReasoningStageCard = byName[name] ?: return@mapNotNull null
                used += name
                item
            }

        fun takeMatching(predicate: (String) -> Boolean): List<ReasoningStageCard> =
            stages.filter { item ->
                if (item.name in used || !predicate(item.name)) {
                    false
                } else {
                    used += item.name
                    true
                }
            }

        val core = takeNamed(CORE_STAGE_NAMES)
        val learners = takeMatching { it.contains("learner") || it.contains("learning") }
        val llmErrors = takeNamed(LLM_ERROR_STAGE_NAMES)
        val removed = takeNamed(REMOVED_STAGE_NAMES)
        val others = takeMatching { true }

        return listOf(
            ReasoningStageGroup("core", "主流程", collapsedByDefault = false, stages = core),
            ReasoningStageGroup("learners", "学习器", collapsedByDefault = false, stages = learners),
            ReasoningStageGroup("others", "其余", collapsedByDefault = false, stages = others),
            ReasoningStageGroup("llm-errors", "LLM 请求", collapsedByDefault = true, stages = llmErrors),
            ReasoningStageGroup("removed", "不再使用", collapsedByDefault = true, stages = removed),
        ).filter { it.stages.isNotEmpty() }
    }

    /** 委托 `core:contract` 的 [PromptHtmlUriParser] 解析 `prompt_html_uri`。 */
    public fun parsePromptHtmlUri(uri: String?): PromptRecordTarget? =
        PromptHtmlUriParser.parse(uri)?.let { parsed ->
            PromptRecordTarget(stage = parsed.stage, session = parsed.session, stem = parsed.stem)
        }

    /** 经 `core:contract` 解析单条推理记录 JSON，并映射为界面领域模型 [ParsedStructuredPrompt]。 */
    public fun parseStructuredPrompt(rawJson: String): ParsedStructuredPrompt? =
        ReasoningStructuredPromptParser.parseStructuredPrompt(rawJson)?.let(::mapDocument)

    /** 合并 `jargon_learning_update` 多个相关 JSON 文件的调用链。 */
    public fun mergeJargonLearningPayloads(
        primary: ParsedStructuredPrompt,
        relatedRawJsons: List<String>,
    ): ParsedStructuredPrompt {
        if (relatedRawJsons.isEmpty()) return primary
        val calls: MutableList<JargonLearningSubCall> = primary.jargonLearningCalls.toMutableList()
        relatedRawJsons.forEachIndexed { idx, json ->
            val parsed: ParsedStructuredPrompt = parseStructuredPrompt(json) ?: return@forEachIndexed
            if (parsed.jargonLearningCalls.isNotEmpty()) {
                calls += parsed.jargonLearningCalls
            } else {
                val resolvedStage: String =
                    parsed.outputTitle.takeIf { it.isNotBlank() && it != "输出结果" }
                        ?: parsed.requestKind.takeIf { it.isNotBlank() && it != "jargon_learning_update" }
                        ?: parsed.selectionReason.takeIf(String::isNotBlank)
                        ?: parsed.requestKind.ifBlank { "step_${idx + 1}" }
                calls +=
                    JargonLearningSubCall(
                        inferenceStage = resolvedStage,
                        modelName = parsed.modelName,
                        durationMs = parsed.durationMs,
                        requestItems = parsed.requestItems,
                        outputItems = parsed.outputItems,
                        attempts = parsed.generationAttempts,
                    )
            }
        }
        return primary.copy(jargonLearningCalls = calls)
    }

    /** 解析正文中的 `<message ...>body</message>` 属性块。 */
    public fun parseNaturalTextBlocks(text: String): List<ParsedNaturalBlock> {
        val matches: List<MatchResult> = MESSAGE_TAG_REGEX.findAll(text).toList()
        if (matches.isEmpty()) {
            return if (text.isBlank()) emptyList() else listOf(ParsedNaturalBlock.PlainText(text))
        }
        val blocks: MutableList<ParsedNaturalBlock> = ArrayList()
        var cursor = 0
        matches.forEachIndexed { idx, match ->
            val start: Int = match.range.first
            if (start > cursor) {
                val lead: String = text.substring(cursor, start)
                if (lead.isNotBlank()) blocks += ParsedNaturalBlock.PlainText(lead.trim())
            }
            val bodyStart: Int = match.range.last + 1
            val nextStart: Int = matches.getOrNull(idx + 1)?.range?.first ?: text.length
            val body: String =
                text
                    .substring(bodyStart, nextStart)
                    .replace(MESSAGE_CLOSE_TAIL_REGEX, "")
                    .trim()
            val attrs: Map<String, String> = parseAttributes(match.groupValues[1])
            if (body.isNotEmpty() || attrs.isNotEmpty()) {
                blocks +=
                    ParsedNaturalBlock.MessageBlock(
                        user = attrs["user"].orEmpty(),
                        time = attrs["time"].orEmpty(),
                        msgId = attrs["msg_id"].orEmpty(),
                        chatId = attrs["chat_id"].orEmpty(),
                        body = body,
                        attributes = attrs,
                    )
            }
            cursor = nextStart
        }
        if (cursor < text.length) {
            val tail: String = text.substring(cursor)
            if (tail.isNotBlank()) blocks += ParsedNaturalBlock.PlainText(tail.trim())
        }
        return blocks
    }

    /** 递归收集并匿名化推理 JSON 内的用户昵称（按长度降序替换为 `用户A`、`用户B`…）。 */
    public fun eraseNicknamesInJson(rawJson: String): String {
        val root: JsonElement =
            try {
                ContractJson.parseToJsonElement(rawJson)
            } catch (_: SerializationException) {
                return rawJson
            } catch (_: IllegalArgumentException) {
                return rawJson
            }
        val nameMap: LinkedHashMap<String, String> = LinkedHashMap()
        collectNicknameCandidates(root, nameMap)
        if (nameMap.isEmpty()) return rawJson
        val sortedPairs: List<Pair<String, String>> =
            nameMap.entries
                .filter { it.key.isNotEmpty() }
                .sortedByDescending { it.key.length }
                .map { it.key to it.value }
        val replaced: JsonElement = replaceElementNicknames(root, sortedPairs)
        return ContractJson.encodeToString(JsonElement.serializer(), replaced)
    }

    /** 把单个 [JsonObject] 转为 [ReasoningContextItem]（也用于解析重放返回 `output_items`）。 */
    public fun parseContextItemObject(
        obj: JsonObject,
        index: Int,
        prefix: String,
    ): ReasoningContextItem? = ReasoningStructuredPromptParser.parseContextItemSnapshot(obj, index, prefix)?.let(::mapContextItem)

    /** 若整段正文（含单层 Markdown JSON 围栏）为合法 JSON 对象或数组，则返回已美化的结构化文档。 */
    public fun extractStandaloneJsonDocument(rawText: String): StructuredJsonDocument? {
        val trimmed: String = rawText.trim()
        if (trimmed.isEmpty()) return null
        val candidate: String =
            FENCED_JSON_REGEX
                .matchEntire(trimmed)
                ?.groupValues
                ?.getOrNull(1)
                ?.trim() ?: trimmed
        if (!(candidate.startsWith("{") && candidate.endsWith("}")) &&
            !(candidate.startsWith("[") && candidate.endsWith("]"))
        ) {
            return null
        }
        return parseStructuredJsonDocument(candidate).takeIf { it.hasStructuredTree }
    }

    /** 解析生成尝试快照列表（也用于重放返回 `generation_attempts`）。 */
    public fun parseGenerationAttempts(
        elements: List<JsonObject>,
        baseRequestItemCount: Int,
    ): List<ReasoningGenerationAttempt> =
        ReasoningStructuredPromptParser
            .parseGenerationAttempts(elements)
            .map { snapshot -> mapGenerationAttempt(snapshot, baseRequestItemCount) }

    /** 将 `selection_reason` 按阶段格式规整为结构化键值项与纯文字说明（过滤内部参数与重复模型行）。 */
    public fun parseOverviewSelectionInfo(
        raw: String,
        modelName: String,
    ): ParsedSelectionSummary {
        if (raw.isBlank()) return ParsedSelectionSummary(emptyList(), emptyList())
        val shortModel: String = modelName.substringAfterLast('/').trim()
        val specMap: LinkedHashMap<String, String> = LinkedHashMap()
        val notes: LinkedHashSet<String> = LinkedHashSet()

        raw
            .split('\n', '|')
            .map(String::trim)
            .filter(String::isNotEmpty)
            .forEach { segment ->
                val lower: String = segment.lowercase()
                if (isIgnoredSelectionSegment(segment, lower, modelName, shortModel)) {
                    return@forEach
                }

                SENT_CONTEXT_REGEX.matchEntire(segment)?.let { match ->
                    specMap.putIfAbsent("发送上下文", "${match.groupValues[1]} 条")
                    return@forEach
                }
                CHAT_MESSAGE_COUNT_REGEX.matchEntire(segment)?.let { match ->
                    specMap.putIfAbsent("聊天消息", "${match.groupValues[1]} 条")
                    return@forEach
                }
                TOOL_MESSAGE_COUNT_REGEX.matchEntire(segment)?.let { match ->
                    specMap.putIfAbsent("工具消息", "${match.groupValues[1]} 条")
                    return@forEach
                }
                TOOL_OVERFLOW_REGEX.matchEntire(segment)?.let { match ->
                    specMap.putIfAbsent("轮次溢出", "${match.groupValues[1]} 条")
                    return@forEach
                }

                val kvMatch: MatchResult? = COLON_KV_REGEX.matchEntire(segment)
                if (kvMatch != null) {
                    val key: String = kvMatch.groupValues[1].trim()
                    val value: String = kvMatch.groupValues[2].trim()
                    if (value.isNotEmpty()) {
                        if (key == "用途" || value.length > 24) {
                            notes += if (key == "用途") value else segment
                        } else {
                            specMap.putIfAbsent(key, value)
                        }
                    }
                } else {
                    notes += segment
                }
            }

        return ParsedSelectionSummary(
            specs = specMap.entries.map { (k, v) -> ReasoningOverviewSpec(label = k, value = v) },
            notes = notes.toList(),
        )
    }

    /** 将调度选择说明整理为去重后的结构化短标签列表。 */
    public fun parseSelectionReasonChips(
        raw: String,
        modelName: String,
    ): List<String> {
        if (raw.isBlank()) return emptyList()
        val shortModel: String = modelName.substringAfterLast('/').trim()
        val seen: LinkedHashSet<String> = LinkedHashSet()
        raw
            .split('\n', '|')
            .map(String::trim)
            .filter(String::isNotEmpty)
            .forEach { segment ->
                val lower: String = segment.lowercase()
                val isCallIdLine: Boolean =
                    lower.startsWith("call_id:") ||
                        lower.startsWith("call_id：") ||
                        segment.startsWith("调用ID") ||
                        segment.startsWith("调用 ID")
                val isRedundantModelLine: Boolean =
                    segment.equals(modelName.trim(), ignoreCase = true) ||
                        (shortModel.isNotEmpty() && segment.equals(shortModel, ignoreCase = true)) ||
                        (
                            (
                                lower.startsWith("请求模型:") ||
                                    lower.startsWith("请求模型：") ||
                                    lower.startsWith("model:") ||
                                    lower.startsWith("request_model:")
                            ) &&
                                (
                                    (modelName.isNotBlank() && segment.contains(modelName, ignoreCase = true)) ||
                                        (shortModel.isNotEmpty() && segment.contains(shortModel, ignoreCase = true))
                                )
                        )
                if (!isCallIdLine && !isRedundantModelLine) {
                    seen += segment
                }
            }
        return seen.toList()
    }

    /** 将 [ParsedStructuredPrompt.requestItems] 转换为重放工作台可编辑项。 */
    public fun createEditableReplayItems(items: List<ReasoningContextItem>): List<EditableReplayItem> =
        items.mapIndexed { idx, item ->
            toEditableReplayItem(item = item, fallbackId = "edit-${idx + 1}", enabled = true)
        }

    /** 将 [ParsedStructuredPrompt.toolDefinitions] 转换为可编辑重放工具定义。 */
    public fun createEditableReplayToolDefs(defs: List<ReasoningToolDefinitionView>): List<EditableReplayToolDef> =
        defs.mapIndexed { idx, def ->
            EditableReplayToolDef(
                id = "tool-$idx-${def.name.ifBlank { "fn" }}",
                name = def.name,
                description = def.description,
                rawJson = def.schemaDoc.prettyText.ifBlank { formatPrettyJson(def.rawJson) },
                enabled = true,
                parameters = def.parameters,
            )
        }

    /** 根据条目类型创建一条预填充模板的重放草稿项。 */
    public fun createTemplateReplayItem(
        itemType: String,
        id: String,
    ): EditableReplayItem {
        val role: String = ReasoningStructuredPromptParser.roleForItemType(itemType)
        val draft =
            when (itemType) {
                "UserMessageItem" -> {
                    EditableReplayItem(
                        id = id,
                        itemType = itemType,
                        roleLabel = role,
                        textContent = "<message user=\"测试用户\" time=\"12:00\" msg_id=\"$id\">你好</message>",
                        rawJson = "",
                    )
                }

                "FunctionCallItem" -> {
                    EditableReplayItem(
                        id = id,
                        itemType = itemType,
                        roleLabel = role,
                        textContent = "",
                        rawJson = "",
                        toolCallId = "call_$id",
                        toolName = "reply",
                        toolArgsJson = "{\n  \"text\": \"\"\n}",
                    )
                }

                "FunctionCallOutputItem" -> {
                    EditableReplayItem(
                        id = id,
                        itemType = itemType,
                        roleLabel = role,
                        textContent = "{\"ok\": true}",
                        rawJson = "",
                        toolCallId = "call_$id",
                        toolName = "reply",
                        toolOutputSuccess = true,
                    )
                }

                else -> {
                    EditableReplayItem(
                        id = id,
                        itemType = itemType,
                        roleLabel = role,
                        textContent = "",
                        rawJson = "",
                    )
                }
            }
        return draft.copy(rawJson = syncReplayItemToPrettyJson(draft))
    }

    /** 创建新增重放自定义工具定义模板。 */
    public fun createTemplateReplayToolDef(id: String): EditableReplayToolDef {
        val obj =
            JsonObject(
                mapOf(
                    "type" to JsonPrimitive("function"),
                    "function" to
                        JsonObject(
                            mapOf(
                                "name" to JsonPrimitive("custom_tool_$id"),
                                "description" to JsonPrimitive("自定义工具说明"),
                                "parameters" to
                                    JsonObject(
                                        mapOf(
                                            "type" to JsonPrimitive("object"),
                                            "properties" to
                                                JsonObject(
                                                    mapOf(
                                                        "query" to
                                                            JsonObject(
                                                                mapOf(
                                                                    "type" to JsonPrimitive("string"),
                                                                    "description" to JsonPrimitive("输入参数"),
                                                                ),
                                                            ),
                                                    ),
                                                ),
                                            "required" to JsonArray(listOf(JsonPrimitive("query"))),
                                        ),
                                    ),
                            ),
                        ),
                ),
            )
        return EditableReplayToolDef(
            id = id,
            name = "custom_tool_$id",
            description = "自定义工具说明",
            rawJson = formatPrettyJsonElement(obj),
            enabled = true,
            parameters = listOf(ReasoningToolParamView(name = "query", type = "string", required = true, description = "输入参数")),
        )
    }

    /** 将表单编辑字段同步写回格式化的两空格缩进 JSON。 */
    public fun syncReplayItemToPrettyJson(item: EditableReplayItem): String = formatPrettyJsonElement(buildJsonObjectFromEditableItem(item))

    /** 解析并验证编辑区 JSON 字符串，生成回填结构化字段的 [EditableReplayItem]。 */
    public fun parseReplayItemFromJson(
        rawJson: String,
        fallbackId: String,
        enabled: Boolean = true,
    ): Result<EditableReplayItem> {
        val obj: JsonObject =
            parseJsonObject(rawJson).getOrElse { err ->
                return Result.failure(err)
            }
        val itemType: String = (obj["item_type"] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()
        if (itemType.isEmpty()) {
            return Result.failure(IllegalArgumentException("缺少 item_type 字段"))
        }
        val parsed: ReasoningContextItem =
            parseContextItemObject(obj, 0, fallbackId)
                ?: return Result.failure(IllegalArgumentException("无法解析该 Context Item"))
        return Result.success(
            toEditableReplayItem(item = parsed, fallbackId = fallbackId, enabled = enabled),
        )
    }

    /** 解析并验证工具定义 JSON 字符串。 */
    public fun parseReplayToolDefFromJson(
        rawJson: String,
        fallbackId: String,
        enabled: Boolean = true,
    ): Result<EditableReplayToolDef> {
        val obj: JsonObject =
            parseJsonObject(rawJson).getOrElse { err ->
                return Result.failure(err)
            }
        val parsed: ToolDefinitionSnapshotDto =
            ReasoningStructuredPromptParser.parseToolDefinition(obj)
                ?: return Result.failure(IllegalArgumentException("工具定义缺少 name 字段"))
        return Result.success(
            EditableReplayToolDef(
                id = fallbackId,
                name = parsed.name,
                description = parsed.description,
                rawJson = formatPrettyJsonElement(obj),
                enabled = enabled,
                parameters =
                    parsed.parameters.map { p ->
                        ReasoningToolParamView(
                            name = p.name,
                            type = p.type,
                            required = p.required,
                            description = p.description,
                        )
                    },
            ),
        )
    }

    /** 校验并格式化编辑器内的任意 JSON 文本为两空格缩进形式。 */
    public fun formatJsonForEditor(rawJson: String): Result<String> {
        val trimmed: String = rawJson.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("JSON 内容不能为空"))
        return try {
            val elem = ContractJson.parseToJsonElement(trimmed)
            Result.success(formatPrettyJsonElement(elem))
        } catch (err: SerializationException) {
            Result.failure(IllegalArgumentException("JSON 语法错误：${err.message}", err))
        } catch (err: IllegalArgumentException) {
            Result.failure(err)
        }
    }

    /** 将重放工作台的启用编辑项序列化为请求 `JsonObject` 列表，若某项 JSON 非法或全被屏蔽则抛出 [IllegalArgumentException]。 */
    public fun buildReplayRequestJsonObjects(items: List<EditableReplayItem>): List<JsonObject> {
        val activeItems: List<EditableReplayItem> = items.filter { it.enabled }
        if (activeItems.isEmpty()) {
            throw IllegalArgumentException("请至少启用 1 条请求 Context Item")
        }
        return activeItems.map { item ->
            if (item.jsonMode) {
                val elem: JsonElement =
                    try {
                        ContractJson.parseToJsonElement(item.rawJson)
                    } catch (err: SerializationException) {
                        throw IllegalArgumentException("项 ${item.id} 的 JSON 语法错误：${err.message}", err)
                    }
                elem as? JsonObject ?: throw IllegalArgumentException("项 ${item.id} 必须是 JSON 对象")
            } else {
                buildJsonObjectFromEditableItem(item)
            }
        }
    }

    /** 按重放工具策略构造请求体 `tool_definitions`（`null` 表示继承源日志，`emptyList()` 表示禁用全部工具）。 */
    public fun buildReplayToolDefinitionObjects(
        mode: ReplayToolMode,
        tools: List<EditableReplayToolDef>,
    ): List<JsonObject>? =
        when (mode) {
            ReplayToolMode.InheritSource -> {
                null
            }

            ReplayToolMode.Disabled -> {
                emptyList()
            }

            ReplayToolMode.Custom -> {
                tools
                    .filter { it.enabled }
                    .map { tool ->
                        parseJsonObject(tool.rawJson).getOrElse { err ->
                            throw IllegalArgumentException("工具「${tool.name}」的 JSON 无效：${err.message}", err)
                        }
                    }
            }
        }

    private fun mapDocument(doc: StructuredPromptDocumentDto): ParsedStructuredPrompt {
        val requestItems: List<ReasoningContextItem> = doc.requestItems.map(::mapContextItem)
        val outputItems: List<ReasoningContextItem> = doc.outputItems.map(::mapContextItem)
        val toolDefs: List<ReasoningToolDefinitionView> = doc.toolDefinitions.map(::mapToolDefinition)
        val attempts: List<ReasoningGenerationAttempt> =
            doc.generationAttempts.map { snapshot -> mapGenerationAttempt(snapshot, requestItems.size) }
        val jargonCalls: List<JargonLearningSubCall> = doc.jargonLearningCalls.map(::mapJargonCall)

        return ParsedStructuredPrompt(
            schemaVersion = doc.schemaVersion,
            requestKind = doc.requestKind,
            taskName = doc.taskName,
            selectionReason = doc.selectionReason,
            modelName = doc.modelName,
            providerName = doc.providerName,
            status = doc.status,
            durationMs = doc.durationMs,
            outputTitle = doc.outputTitle,
            headerCallId = doc.headerCallId,
            requestItems = requestItems,
            outputItems = outputItems,
            toolDefinitions = toolDefs,
            generationAttempts = attempts,
            jargonLearningCalls = jargonCalls,
            normalizedJson = ContractJson.encodeToString(JsonObject.serializer(), doc.normalizedRoot),
            promptTokens = doc.promptTokens,
            completionTokens = doc.completionTokens,
            totalTokens = doc.totalTokens,
            cacheHitTokens = doc.cacheHitTokens,
            cacheMissTokens = doc.cacheMissTokens,
            cacheReported = doc.cacheReported,
            requestSource = doc.requestSource,
            clientType = doc.clientType,
            requestId = doc.requestId,
            createdAt = doc.createdAt,
            requestParameters = extractRequestParameters(doc.requestParameters),
            modelInfoSummary = formatParamsSummary(doc.modelInfo),
            toolChoice = doc.toolChoice,
        )
    }

    private fun mapContextItem(snapshot: ContextItemSnapshotDto): ReasoningContextItem {
        val rawJson: String = formatPrettyJsonElement(snapshot.rawObject)
        val images: List<ContextImageRef> =
            snapshot.images.map { img ->
                ContextImageRef(path = img.path, mimeType = img.mimeType, sizeBytes = img.sizeBytes)
            }
        val toolCallView: ReasoningToolCallView? =
            snapshot.toolCall?.let { tc ->
                val argsDoc: StructuredJsonDocument = parseStructuredJsonFromElement(tc.arguments)
                ReasoningToolCallView(
                    callId = tc.callId,
                    name = tc.funcName,
                    argumentsFormatted = argsDoc.prettyText,
                    source = tc.source,
                    sourceLabel = tc.sourceLabel,
                    argumentsDoc = argsDoc,
                )
            }
        val outputDoc: StructuredJsonDocument? =
            when (snapshot.itemType) {
                "AssistantMessageItem", "FunctionCallOutputItem" -> extractStandaloneJsonDocument(snapshot.text)
                else -> null
            }
        val readableText: String =
            when {
                snapshot.toolCall != null -> ""
                snapshot.toolOutput != null -> snapshot.toolOutput?.output.orEmpty()
                snapshot.providerType.isNotEmpty() -> snapshot.text.ifBlank { rawJson }
                else -> snapshot.text
            }
        return ReasoningContextItem(
            itemId = snapshot.itemId,
            itemType = snapshot.itemType,
            role = snapshot.role,
            logicalTurnId = snapshot.logicalTurnId,
            timestamp = snapshot.timestamp,
            readableText = readableText,
            images = images,
            toolCall = toolCallView,
            toolOutputCallId = snapshot.toolOutput?.callId.orEmpty(),
            toolOutputName = snapshot.toolOutput?.toolName.orEmpty(),
            toolOutputSuccess = snapshot.toolOutput?.success ?: true,
            providerType = snapshot.providerType,
            rawJson = rawJson,
            outputJsonDoc = outputDoc,
        )
    }

    private fun mapToolDefinition(snapshot: ToolDefinitionSnapshotDto): ReasoningToolDefinitionView {
        val schemaDoc: StructuredJsonDocument = parseStructuredJsonFromElement(snapshot.rawObject)
        return ReasoningToolDefinitionView(
            name = snapshot.name,
            description = snapshot.description,
            rawJson = schemaDoc.prettyText,
            parameters =
                snapshot.parameters.map { p ->
                    ReasoningToolParamView(
                        name = p.name,
                        type = p.type,
                        required = p.required,
                        description = p.description,
                    )
                },
            schemaDoc = schemaDoc,
        )
    }

    private fun mapGenerationAttempt(
        snapshot: GenerationAttemptSnapshotDto,
        baseRequestItemCount: Int,
    ): ReasoningGenerationAttempt {
        val diffSummary: String? =
            snapshot.requestItemCount?.takeIf { it != baseRequestItemCount }?.let { count ->
                "请求项数量 $count（基准 $baseRequestItemCount）"
            }
        val wireReqDoc: StructuredJsonDocument? = snapshot.wireRequest?.let(::parseStructuredJsonFromElement)
        val wireRespDoc: StructuredJsonDocument? = snapshot.wireResponse?.let(::parseStructuredJsonFromElement)
        return ReasoningGenerationAttempt(
            attemptId = snapshot.attemptId,
            workflowPurpose = snapshot.workflowPurpose,
            providerAttempt = snapshot.providerAttempt,
            modelAttempt = snapshot.modelAttempt,
            status = snapshot.status,
            startedAt = snapshot.startedAt,
            durationMs = snapshot.durationMs,
            provider = snapshot.provider,
            endpoint = snapshot.endpoint,
            model = snapshot.model,
            promptTokens = snapshot.promptTokens,
            completionTokens = snapshot.completionTokens,
            totalTokens = snapshot.totalTokens,
            cacheHitTokens = snapshot.cacheHitTokens,
            cacheMissTokens = snapshot.cacheMissTokens,
            errorMessage = snapshot.errorMessage,
            requestItemDiffSummary = diffSummary,
            wireRequestPreview = wireReqDoc?.prettyText?.take(4_000),
            wireResponsePreview = wireRespDoc?.prettyText?.take(4_000),
            workflowAttempt = snapshot.workflowAttempt,
            clientType = snapshot.clientType,
            operation = snapshot.operation,
            wireProtocol = snapshot.wireProtocol,
            errorType = snapshot.errorType,
            errorStatusCode = snapshot.errorStatusCode,
            retryIntervalSec = snapshot.retryIntervalSec,
            requestParametersSummary = formatParamsSummary(snapshot.requestParameters),
            wireRequestDoc = wireReqDoc,
            wireResponseDoc = wireRespDoc,
        )
    }

    private fun mapJargonCall(call: JargonLearningCallDto): JargonLearningSubCall {
        val reqItems: List<ReasoningContextItem> = call.requestItems.map(::mapContextItem)
        val outItems: List<ReasoningContextItem> = call.outputItems.map(::mapContextItem)
        return JargonLearningSubCall(
            inferenceStage = call.inferenceStage,
            modelName = call.modelName,
            durationMs = call.durationMs,
            requestItems = reqItems,
            outputItems = outItems,
            attempts = call.attempts.map { snapshot -> mapGenerationAttempt(snapshot, reqItems.size) },
        )
    }

    private fun formatParamsSummary(obj: JsonObject?): String? {
        if (obj == null || obj.isEmpty()) return null
        return obj.entries
            .mapNotNull { (key, value) ->
                if (value is JsonNull) return@mapNotNull null
                val rendered: String =
                    (value as? JsonPrimitive)?.contentOrNull
                        ?: ContractJson.encodeToString(JsonElement.serializer(), value)
                if (rendered.isBlank()) null else "$key=$rendered"
            }.takeIf { it.isNotEmpty() }
            ?.joinToString(" · ")
    }

    private fun extractRequestParameters(obj: JsonObject?): Map<String, String> {
        if (obj == null || obj.isEmpty()) return emptyMap()
        val result: LinkedHashMap<String, String> = LinkedHashMap()
        obj.entries.forEach { (key, value) ->
            if (value is JsonNull) return@forEach
            val text: String =
                (value as? JsonPrimitive)?.contentOrNull
                    ?: ContractJson.encodeToString(JsonElement.serializer(), value)
            if (text.isNotBlank()) {
                result[key] = text
            }
        }
        return result
    }

    private fun isIgnoredSelectionSegment(
        segment: String,
        lower: String,
        modelName: String,
        shortModel: String,
    ): Boolean {
        val isInternalId: Boolean =
            lower.startsWith("call_id:") ||
                lower.startsWith("call_id：") ||
                segment.startsWith("调用ID") ||
                segment.startsWith("调用 ID") ||
                segment.startsWith("会话ID") ||
                segment.startsWith("会话 ID") ||
                lower.startsWith("learner会话id") ||
                lower.startsWith("cache_window")
        if (isInternalId) return true

        val trimmedModel: String = modelName.trim()
        if (segment.equals(trimmedModel, ignoreCase = true) ||
            (shortModel.isNotEmpty() && segment.equals(shortModel, ignoreCase = true))
        ) {
            return true
        }
        val isModelPrefixed: Boolean =
            lower.startsWith("请求模型:") ||
                lower.startsWith("请求模型：") ||
                lower.startsWith("model:") ||
                lower.startsWith("request_model:")
        return isModelPrefixed &&
            (
                (trimmedModel.isNotEmpty() && segment.contains(trimmedModel, ignoreCase = true)) ||
                    (shortModel.isNotEmpty() && segment.contains(shortModel, ignoreCase = true))
            )
    }

    private fun toEditableReplayItem(
        item: ReasoningContextItem,
        fallbackId: String,
        enabled: Boolean,
    ): EditableReplayItem {
        val knownFormTypes =
            setOf(
                "SystemMessageItem",
                "UserMessageItem",
                "AssistantMessageItem",
                "ReasoningItem",
                "FunctionCallItem",
                "FunctionCallOutputItem",
            )
        return EditableReplayItem(
            id = item.itemId.ifBlank { fallbackId },
            itemType = item.itemType,
            roleLabel = item.role,
            textContent = item.readableText,
            rawJson = formatPrettyJson(item.rawJson),
            jsonMode = item.itemType !in knownFormTypes,
            images = item.images,
            enabled = enabled,
            toolCallId = item.toolCall?.callId ?: item.toolOutputCallId,
            toolName = item.toolCall?.name ?: item.toolOutputName,
            toolArgsJson = item.toolCall?.argumentsFormatted ?: "{}",
            toolOutputSuccess = item.toolOutputSuccess,
        )
    }

    private fun buildJsonObjectFromEditableItem(item: EditableReplayItem): JsonObject {
        val baseObj: JsonObject? =
            runCatching { ContractJson.parseToJsonElement(item.rawJson) as? JsonObject }.getOrNull()
        val parsedArgs: JsonElement =
            item.toolArgsJson
                .trim()
                .takeIf { it.isNotEmpty() }
                ?.let { raw ->
                    runCatching { ContractJson.parseToJsonElement(raw) }.getOrNull()
                } ?: JsonObject(emptyMap())
        return ReasoningStructuredPromptParser.buildContextItemJson(
            baseObject = baseObj,
            itemId = item.id,
            itemType = item.itemType,
            textContent = item.textContent,
            toolCallId = item.toolCallId,
            toolName = item.toolName,
            toolArguments = parsedArgs,
            toolOutputSuccess = item.toolOutputSuccess,
        )
    }

    private fun parseJsonObject(rawJson: String): Result<JsonObject> {
        val trimmed: String = rawJson.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("JSON 内容不能为空"))
        return try {
            val elem = ContractJson.parseToJsonElement(trimmed)
            val obj = elem as? JsonObject ?: return Result.failure(IllegalArgumentException("根节点必须是 JSON 对象"))
            Result.success(obj)
        } catch (err: SerializationException) {
            Result.failure(IllegalArgumentException("JSON 语法错误：${err.message}", err))
        } catch (err: IllegalArgumentException) {
            Result.failure(err)
        }
    }

    private fun parseAttributes(raw: String): Map<String, String> =
        buildMap {
            ATTR_REGEX.findAll(raw).forEach { match ->
                val key: String = match.groupValues[1]
                val value: String =
                    match.groupValues[2]
                        .replace("&quot;", "\"")
                        .replace("&lt;", "<")
                        .replace("&gt;", ">")
                        .replace("&amp;", "&")
                put(key, value)
            }
        }

    private fun collectNicknameCandidates(
        element: JsonElement,
        nameMap: LinkedHashMap<String, String>,
    ) {
        when (element) {
            is JsonArray -> {
                element.forEach { collectNicknameCandidates(it, nameMap) }
            }

            is JsonPrimitive -> {
                val text: String = element.contentOrNull.orEmpty()
                if (text.contains("<message")) {
                    MESSAGE_TAG_REGEX.findAll(text).forEach { match ->
                        val attrs: Map<String, String> = parseAttributes(match.groupValues[1])
                        attrs["user"]?.let { registerAnonymousName(it, nameMap) }
                    }
                }
            }

            is JsonObject -> {
                val userAnon: String? = (element["user"] as? JsonPrimitive)?.contentOrNull?.let { registerAnonymousName(it, nameMap) }
                element.forEach { (key, value) ->
                    val strVal: String? = (value as? JsonPrimitive)?.contentOrNull
                    if (strVal != null) {
                        when (key) {
                            "user_name", "display_name", "session_display_name", "user" -> registerAnonymousName(strVal, nameMap)
                            "group_card" -> registerAnonymousName(strVal, nameMap, preferredAlias = userAnon)
                        }
                    }
                    collectNicknameCandidates(value, nameMap)
                }
            }
        }
    }

    private fun registerAnonymousName(
        rawName: String,
        nameMap: LinkedHashMap<String, String>,
        preferredAlias: String? = null,
    ): String? {
        val trimmed: String = rawName.trim()
        if (trimmed.isEmpty()) return null
        nameMap[trimmed]?.let { return it }
        val alias: String = preferredAlias ?: "用户${toExcelLabel(nameMap.size)}"
        nameMap[trimmed] = alias
        return alias
    }

    private fun toExcelLabel(index: Int): String {
        var n: Int = index
        val sb = StringBuilder()
        do {
            sb.append(('A'.code + (n % 26)).toChar())
            n = n / 26 - 1
        } while (n >= 0)
        return sb.reverse().toString()
    }

    private fun replaceElementNicknames(
        element: JsonElement,
        replacements: List<Pair<String, String>>,
    ): JsonElement =
        when (element) {
            is JsonArray -> {
                JsonArray(element.map { replaceElementNicknames(it, replacements) })
            }

            is JsonObject -> {
                JsonObject(element.mapValues { (_, v) -> replaceElementNicknames(v, replacements) })
            }

            is JsonPrimitive -> {
                if (!element.isString) {
                    element
                } else {
                    var current: String = element.content
                    replacements.forEach { (from, to) ->
                        if (current.contains(from)) {
                            current = current.replace(from, to)
                        }
                    }
                    JsonPrimitive(current)
                }
            }
        }
}
