package io.github.chinokou.maipanel.feature.apps.reasoning.domain

import io.github.chinokou.maipanel.core.common.json.StructuredJsonDocument
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.formatPrettyJson
import io.github.chinokou.maipanel.core.contract.formatPrettyJsonElement
import io.github.chinokou.maipanel.core.contract.parseStructuredJsonDocument
import io.github.chinokou.maipanel.core.contract.parseStructuredJsonFromElement
import io.github.chinokou.maipanel.core.contract.reasoning.PromptHtmlUriParser
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/**
 * 推理记录结构化解析、v6 历史格式迁移、黑话多调用合并、`<message>` 块解析与昵称匿名化引擎。
 *
 * 与 MaiBotCore `dashboard/src/routes/reasoning-process/schema.ts`、`context-items.tsx` 及
 * `reasoning-process.tsx` 保持等价语义，全部 JSON 处理统一复用 `ContractJson`。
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
    private val CALL_ID_HEADER_REGEX: Regex =
        Regex("(?m)^\\s*(?:call_id|调用\\s*ID)\\s*[:：=]\\s*([\\w.-]+)", RegexOption.IGNORE_CASE)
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

    /** 解析单条推理记录 JSON，兼容 v1-v5 旧格式并自动迁移为统一的 v6 结构。 */
    public fun parseStructuredPrompt(rawJson: String): ParsedStructuredPrompt? {
        if (rawJson.isBlank()) return null
        val root: JsonObject =
            try {
                ContractJson.parseToJsonElement(rawJson) as? JsonObject ?: return null
            } catch (_: SerializationException) {
                return null
            } catch (_: IllegalArgumentException) {
                return null
            }
        return normalizeObject(root)
    }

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
    ): ReasoningContextItem? {
        val itemType: String = obj.str("item_type").trim()
        if (itemType.isEmpty()) return null
        val meta: JsonObject = (obj["meta"] as? JsonObject) ?: obj
        val itemId: String = meta.str("item_id").ifBlank { "$prefix-${index + 1}" }
        val logicalTurnId: String? = meta.strOrNull("logical_turn_id")
        val timestamp: String = meta.str("timestamp")
        val role: String = roleForItemType(itemType)
        val rawJson: String = formatPrettyJsonElement(obj)

        return when (itemType) {
            "SystemMessageItem", "UserMessageItem", "AssistantMessageItem" -> {
                val parts: List<JsonElement> = (obj["parts"] as? JsonArray)?.toList().orEmpty()
                val text: String = extractPartsText(parts)
                val images: List<ContextImageRef> = extractPartsImages(parts)
                val jsonDoc: StructuredJsonDocument? =
                    if (itemType == "AssistantMessageItem") extractStandaloneJsonDocument(text) else null
                ReasoningContextItem(
                    itemId = itemId,
                    itemType = itemType,
                    role = role,
                    logicalTurnId = logicalTurnId,
                    timestamp = timestamp,
                    readableText = text,
                    images = images,
                    rawJson = rawJson,
                    outputJsonDoc = jsonDoc,
                )
            }

            "ReasoningItem" -> {
                val summary: List<String> = obj.strList("summary_parts")
                val textParts: List<String> = obj.strList("text_parts")
                val combined: String = (if (summary.isNotEmpty()) summary else textParts).joinToString("\n")
                ReasoningContextItem(
                    itemId = itemId,
                    itemType = itemType,
                    role = role,
                    logicalTurnId = logicalTurnId,
                    timestamp = timestamp,
                    readableText = combined,
                    rawJson = rawJson,
                )
            }

            "FunctionCallItem" -> {
                val tc: JsonObject = (obj["tool_call"] as? JsonObject) ?: JsonObject(emptyMap())
                val extra: JsonObject = (tc["extra_content"] as? JsonObject) ?: JsonObject(emptyMap())
                val sourceRaw: String =
                    tc.str("source").ifBlank { extra.str("tool_call_source") }.lowercase()
                val sourceLabel: String =
                    when (sourceRaw) {
                        "reasoning" -> "推理中调用"
                        "response" -> "正文调用"
                        else -> extra.str("tool_call_source_label").ifBlank { tc.str("source_label") }
                    }
                val argsElem: JsonElement? = tc["args"] ?: tc["arguments"]
                val argsDoc: StructuredJsonDocument =
                    argsElem?.let(::parseStructuredJsonFromElement) ?: parseStructuredJsonDocument("{}")
                ReasoningContextItem(
                    itemId = itemId,
                    itemType = itemType,
                    role = role,
                    logicalTurnId = logicalTurnId,
                    timestamp = timestamp,
                    readableText = "",
                    toolCall =
                        ReasoningToolCallView(
                            callId = tc.str("call_id").ifBlank { tc.str("id") },
                            name = tc.str("func_name").ifBlank { tc.str("name").ifBlank { "unknown" } },
                            argumentsFormatted = argsDoc.prettyText,
                            source = sourceRaw,
                            sourceLabel = sourceLabel,
                            argumentsDoc = argsDoc,
                        ),
                    rawJson = rawJson,
                )
            }

            "FunctionCallOutputItem" -> {
                val outputText: String = obj.str("output")
                val outputDoc: StructuredJsonDocument? = extractStandaloneJsonDocument(outputText)
                ReasoningContextItem(
                    itemId = itemId,
                    itemType = itemType,
                    role = role,
                    logicalTurnId = logicalTurnId,
                    timestamp = timestamp,
                    readableText = outputText,
                    toolOutputCallId = obj.str("call_id"),
                    toolOutputName = obj.str("tool_name"),
                    toolOutputSuccess = obj.bool("success") ?: true,
                    rawJson = rawJson,
                    outputJsonDoc = outputDoc,
                )
            }

            else -> {
                ReasoningContextItem(
                    itemId = itemId,
                    itemType = itemType,
                    role = role,
                    logicalTurnId = logicalTurnId,
                    timestamp = timestamp,
                    readableText = obj.str("display_summary").ifBlank { rawJson },
                    providerType = obj.str("provider_type"),
                    rawJson = rawJson,
                )
            }
        }
    }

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
        elements.mapIndexed { idx, obj ->
            val trace: JsonObject? = (obj["trace"] as? JsonObject) ?: (obj["generation_trace"] as? JsonObject)
            val errObj: JsonObject? = obj["error"] as? JsonObject
            val reqItems: JsonArray? = obj["request_items"] as? JsonArray
            val diffSummary: String? =
                if (reqItems != null && reqItems.size != baseRequestItemCount) {
                    "请求项数量 ${reqItems.size}（基准 $baseRequestItemCount）"
                } else {
                    null
                }
            val wireReqDoc: StructuredJsonDocument? =
                obj["wire_request"]?.takeUnless { it is JsonNull }?.let(::parseStructuredJsonFromElement)
            val wireRespDoc: StructuredJsonDocument? =
                obj["wire_response"]?.takeUnless { it is JsonNull }?.let(::parseStructuredJsonFromElement)
            val wireReq: String? = wireReqDoc?.prettyText?.take(4_000)
            val wireResp: String? = wireRespDoc?.prettyText?.take(4_000)
            val reqParamsObj: JsonObject? = obj["request_parameters"] as? JsonObject
            ReasoningGenerationAttempt(
                attemptId = obj.str("attempt_id").ifBlank { "attempt-${idx + 1}" },
                workflowPurpose = obj.str("workflow_purpose").ifBlank { "default" },
                providerAttempt = obj.int("provider_attempt") ?: obj.int("attempt") ?: (idx + 1),
                modelAttempt = obj.int("model_attempt") ?: 1,
                status =
                    obj.str("status").ifBlank {
                        trace?.str("status").orEmpty().ifBlank {
                            if (errObj != null) "failed" else "succeeded"
                        }
                    },
                startedAt = obj.str("started_at").ifBlank { obj.str("timestamp") },
                durationMs = obj.double("duration_ms") ?: 0.0,
                provider = obj.str("provider").ifBlank { obj.str("provider_name").ifBlank { trace?.str("provider").orEmpty() } },
                endpoint = obj.str("endpoint").ifBlank { trace?.str("endpoint").orEmpty() },
                model = obj.str("model").ifBlank { obj.str("model_name").ifBlank { trace?.str("model").orEmpty() } },
                promptTokens = trace?.int("prompt_tokens") ?: obj.int("prompt_tokens") ?: 0,
                completionTokens = trace?.int("completion_tokens") ?: obj.int("completion_tokens") ?: 0,
                totalTokens = trace?.int("total_tokens") ?: obj.int("total_tokens") ?: 0,
                cacheHitTokens = trace?.int("prompt_cache_hit_tokens") ?: obj.int("prompt_cache_hit_tokens") ?: 0,
                cacheMissTokens = trace?.int("prompt_cache_miss_tokens") ?: obj.int("prompt_cache_miss_tokens") ?: 0,
                errorMessage = errObj?.str("message")?.takeIf(String::isNotBlank),
                requestItemDiffSummary = diffSummary,
                wireRequestPreview = wireReq,
                wireResponsePreview = wireResp,
                workflowAttempt = obj.int("workflow_attempt") ?: 1,
                clientType = obj.str("client_type").ifBlank { trace?.str("client_type").orEmpty() },
                operation = obj.str("operation").ifBlank { trace?.str("operation").orEmpty() },
                wireProtocol = obj.str("wire_protocol").ifBlank { trace?.str("wire_protocol").orEmpty() },
                errorType = errObj?.strOrNull("type"),
                errorStatusCode = errObj?.int("status_code"),
                retryIntervalSec = obj.double("retry_interval") ?: errObj?.double("retry_interval"),
                requestParametersSummary = formatParamsSummary(reqParamsObj),
                wireRequestDoc = wireReqDoc,
                wireResponseDoc = wireRespDoc,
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
        val role: String = roleForItemType(itemType)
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
    public fun syncReplayItemToPrettyJson(item: EditableReplayItem): String {
        val updated: JsonObject = buildJsonObjectFromEditableItem(item)
        return formatPrettyJsonElement(updated)
    }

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
        val itemType: String = obj.str("item_type").trim()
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
        val fn: JsonObject = (obj["function"] as? JsonObject) ?: obj
        val name: String = fn.str("name").ifBlank { obj.str("name") }.trim()
        if (name.isEmpty()) {
            return Result.failure(IllegalArgumentException("工具定义缺少 name 字段"))
        }
        val paramsObj: JsonObject? = (fn["parameters"] as? JsonObject) ?: (obj["parameters"] as? JsonObject)
        return Result.success(
            EditableReplayToolDef(
                id = fallbackId,
                name = name,
                description = fn.str("description").ifBlank { obj.str("description") },
                rawJson = formatPrettyJsonElement(obj),
                enabled = enabled,
                parameters = parseToolParameters(paramsObj),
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
        val baseObj: JsonObject =
            runCatching { ContractJson.parseToJsonElement(item.rawJson) as? JsonObject }.getOrNull()
                ?: JsonObject(emptyMap())
        val baseMeta: JsonObject = (baseObj["meta"] as? JsonObject) ?: JsonObject(emptyMap())
        val nextMeta =
            JsonObject(
                baseMeta + ("item_id" to JsonPrimitive(item.id)),
            )
        val headerMap: Map<String, JsonElement> =
            baseObj +
                mapOf(
                    "item_type" to JsonPrimitive(item.itemType.ifBlank { "UserMessageItem" }),
                    "meta" to nextMeta,
                )

        return when (item.itemType) {
            "ReasoningItem" -> {
                val lines: List<JsonElement> =
                    item.textContent
                        .takeIf { it.isNotEmpty() }
                        ?.let { listOf(JsonPrimitive(it)) }
                        .orEmpty()
                val nextMap: LinkedHashMap<String, JsonElement> = LinkedHashMap(headerMap)
                if ("summary_parts" in nextMap) {
                    nextMap["summary_parts"] = JsonArray(lines)
                } else {
                    nextMap["text_parts"] = JsonArray(lines)
                }
                JsonObject(nextMap)
            }

            "FunctionCallItem" -> {
                val existingTc: JsonObject = (baseObj["tool_call"] as? JsonObject) ?: JsonObject(emptyMap())
                val parsedArgs: JsonElement =
                    item.toolArgsJson
                        .trim()
                        .takeIf { it.isNotEmpty() }
                        ?.let { raw ->
                            runCatching { ContractJson.parseToJsonElement(raw) }.getOrNull()
                        } ?: JsonObject(emptyMap())
                val nextTc =
                    JsonObject(
                        existingTc +
                            mapOf(
                                "call_id" to JsonPrimitive(item.toolCallId.ifBlank { "call_${item.id}" }),
                                "func_name" to JsonPrimitive(item.toolName.ifBlank { "unknown" }),
                                "args" to parsedArgs,
                            ),
                    )
                JsonObject(headerMap + ("tool_call" to nextTc))
            }

            "FunctionCallOutputItem" -> {
                JsonObject(
                    headerMap +
                        mapOf(
                            "call_id" to JsonPrimitive(item.toolCallId.ifBlank { "call_${item.id}" }),
                            "tool_name" to JsonPrimitive(item.toolName),
                            "output" to JsonPrimitive(item.textContent),
                            "success" to JsonPrimitive(item.toolOutputSuccess),
                        ),
                )
            }

            else -> {
                val existingParts: List<JsonElement> = (baseObj["parts"] as? JsonArray)?.toList().orEmpty()
                val nonTextParts: List<JsonElement> =
                    existingParts.filter { part ->
                        val obj = part as? JsonObject ?: return@filter false
                        obj.str("type").lowercase() != "text"
                    }
                val nextParts: MutableList<JsonElement> = ArrayList()
                if (item.textContent.isNotEmpty() || nonTextParts.isEmpty()) {
                    nextParts += JsonObject(mapOf("type" to JsonPrimitive("text"), "text" to JsonPrimitive(item.textContent)))
                }
                nextParts += nonTextParts
                JsonObject(headerMap + ("parts" to JsonArray(nextParts)))
            }
        }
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

    private fun normalizeObject(root: JsonObject): ParsedStructuredPrompt {
        val requestObj: JsonObject = (root["request"] as? JsonObject) ?: JsonObject(emptyMap())
        val metadataObj: JsonObject = (root["metadata"] as? JsonObject) ?: JsonObject(emptyMap())
        val presentationObj: JsonObject = (root["presentation"] as? JsonObject) ?: JsonObject(emptyMap())

        val rawRequestItems: List<JsonObject> =
            (root["request_items"] as? JsonArray)
                ?.mapNotNull { it as? JsonObject }
                ?: migrateLegacyMessages((root["messages"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty(), "request")

        val rawOutputItems: List<JsonObject> =
            (root["output_items"] as? JsonArray)
                ?.mapNotNull { it as? JsonObject }
                ?: migrateLegacyOutput(root["output"] as? JsonObject)

        val requestItems: List<ReasoningContextItem> =
            rawRequestItems.mapIndexedNotNull { idx, obj -> parseContextItemObject(obj, idx, "request") }
        val outputItems: List<ReasoningContextItem> =
            rawOutputItems.mapIndexedNotNull { idx, obj -> parseContextItemObject(obj, idx, "output") }

        val toolDefs: List<ReasoningToolDefinitionView> =
            (root["tool_definitions"] as? JsonArray)
                ?.mapNotNull { it as? JsonObject }
                ?.map { def ->
                    val fn: JsonObject = (def["function"] as? JsonObject) ?: def
                    val paramsObj: JsonObject? = (fn["parameters"] as? JsonObject) ?: (def["parameters"] as? JsonObject)
                    val schemaDoc: StructuredJsonDocument = parseStructuredJsonFromElement(def)
                    ReasoningToolDefinitionView(
                        name = fn.str("name").ifBlank { def.str("name").ifBlank { "tool" } },
                        description = fn.str("description").ifBlank { def.str("description") },
                        rawJson = schemaDoc.prettyText,
                        parameters = parseToolParameters(paramsObj),
                        schemaDoc = schemaDoc,
                    )
                }.orEmpty()

        val rawAttempts: List<JsonObject> =
            (root["generation_attempts"] as? JsonArray)?.mapNotNull { it as? JsonObject }
                ?: (root["attempts"] as? JsonArray)?.mapNotNull { it as? JsonObject }
                ?: emptyList()
        val attempts: List<ReasoningGenerationAttempt> = parseGenerationAttempts(rawAttempts, requestItems.size)

        val jargonCalls: List<JargonLearningSubCall> =
            (root["jargon_learning_calls"] as? JsonArray)
                ?.mapNotNull { it as? JsonObject }
                ?.mapIndexed { idx, callObj ->
                    val parsedCall: ParsedStructuredPrompt = normalizeObject(callObj)
                    val resolvedSubStage: String =
                        callObj.str("inference_stage").ifBlank {
                            parsedCall.outputTitle.takeIf { it.isNotBlank() && it != "输出结果" }
                                ?: parsedCall.requestKind.takeIf { it.isNotBlank() && it != "jargon_learning_update" }
                                ?: parsedCall.selectionReason.ifBlank { parsedCall.requestKind.ifBlank { "stage_${idx + 1}" } }
                        }
                    JargonLearningSubCall(
                        inferenceStage = resolvedSubStage,
                        modelName = parsedCall.modelName,
                        durationMs = parsedCall.durationMs,
                        requestItems = parsedCall.requestItems,
                        outputItems = parsedCall.outputItems,
                        attempts = parsedCall.generationAttempts,
                    )
                }.orEmpty()

        val selectionReason: String = requestObj.str("selection_reason")
        val headerCallId: String? =
            requestObj.strOrNull("call_id")
                ?: metadataObj.strOrNull("call_id")
                ?: selectionReason.takeIf(String::isNotBlank)?.let { text ->
                    CALL_ID_HEADER_REGEX.find(text)?.groupValues?.getOrNull(1)
                }
                ?: requestItems.firstOrNull()?.readableText?.let { text ->
                    CALL_ID_HEADER_REGEX.find(text)?.groupValues?.getOrNull(1)
                }

        val reqParamsObj: JsonObject? =
            (root["request_parameters"] as? JsonObject) ?: (metadataObj["request_parameters"] as? JsonObject)
        val modelInfoObj: JsonObject? = root["model_info"] as? JsonObject

        return ParsedStructuredPrompt(
            schemaVersion = 6,
            requestKind = requestObj.str("kind").ifBlank { requestObj.str("request_type") },
            taskName = requestObj.str("task_name"),
            selectionReason = selectionReason,
            modelName = metadataObj.str("model_name"),
            providerName = metadataObj.str("provider_name"),
            status = metadataObj.str("status"),
            durationMs = metadataObj.double("duration_ms"),
            outputTitle = presentationObj.str("output_title").ifBlank { "输出结果" },
            headerCallId = headerCallId,
            requestItems = requestItems,
            outputItems = outputItems,
            toolDefinitions = toolDefs,
            generationAttempts = attempts,
            jargonLearningCalls = jargonCalls,
            normalizedJson = ContractJson.encodeToString(JsonObject.serializer(), root),
            promptTokens = metadataObj.int("prompt_tokens"),
            completionTokens = metadataObj.int("completion_tokens"),
            totalTokens = metadataObj.int("total_tokens"),
            cacheHitTokens = metadataObj.int("prompt_cache_hit_tokens"),
            cacheMissTokens = metadataObj.int("prompt_cache_miss_tokens"),
            cacheReported = metadataObj.bool("prompt_cache_reported") ?: false,
            requestSource = metadataObj.str("request_source").ifBlank { requestObj.str("source") },
            clientType = metadataObj.str("client_type"),
            requestId = metadataObj.str("request_id").ifBlank { requestObj.str("request_id") },
            createdAt = metadataObj.str("created_at").ifBlank { root.str("timestamp") },
            requestParameters = extractRequestParameters(reqParamsObj),
            modelInfoSummary = formatParamsSummary(modelInfoObj),
            toolChoice = metadataObj.str("tool_choice"),
        )
    }

    private fun parseToolParameters(paramsObj: JsonObject?): List<ReasoningToolParamView> {
        if (paramsObj == null) return emptyList()
        val requiredKeys: Set<String> = paramsObj.strList("required").toSet()
        val props: JsonObject = (paramsObj["properties"] as? JsonObject) ?: return emptyList()
        return props.entries.mapNotNull { (name, elem) ->
            val propObj: JsonObject = elem as? JsonObject ?: return@mapNotNull null
            val rawType: String =
                propObj.str("type").ifBlank {
                    (propObj["anyOf"] as? JsonArray)
                        ?.mapNotNull { (it as? JsonObject)?.strOrNull("type") }
                        ?.joinToString(" | ")
                        .orEmpty()
                }
            ReasoningToolParamView(
                name = name,
                type = rawType,
                required = name in requiredKeys,
                description = propObj.str("description"),
            )
        }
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

    private fun migrateLegacyMessages(
        messages: List<JsonObject>,
        prefix: String,
    ): List<JsonObject> {
        val result: MutableList<JsonObject> = ArrayList()
        messages.forEachIndexed { index, msg ->
            val role: String =
                msg
                    .str("role")
                    .trim()
                    .lowercase()
                    .ifBlank { "user" }
            val baseId: String = msg.str("item_id").ifBlank { "$prefix-${index + 1}" }
            val meta = JsonObject(mapOf("item_id" to JsonPrimitive(baseId), "timestamp" to JsonPrimitive(msg.str("timestamp"))))
            val contentElem: JsonElement? = msg["content"]
            val text: String = stringifyElementContent(contentElem)

            when (role) {
                "reasoning" -> {
                    result +=
                        JsonObject(
                            mapOf(
                                "item_type" to JsonPrimitive("ReasoningItem"),
                                "meta" to meta,
                                "text_parts" to JsonArray(if (text.isNotEmpty()) listOf(JsonPrimitive(text)) else emptyList()),
                            ),
                        )
                }

                "tool" -> {
                    result +=
                        JsonObject(
                            mapOf(
                                "item_type" to JsonPrimitive("FunctionCallOutputItem"),
                                "meta" to meta,
                                "call_id" to JsonPrimitive(msg.str("tool_call_id").ifBlank { "$baseId-call" }),
                                "tool_name" to JsonPrimitive(msg.str("tool_name")),
                                "output" to JsonPrimitive(text),
                                "success" to JsonPrimitive(true),
                            ),
                        )
                }

                "function_call" -> {
                    val tc = (msg["tool_calls"] as? JsonArray)?.firstOrNull() as? JsonObject ?: JsonObject(emptyMap())
                    result +=
                        JsonObject(
                            mapOf(
                                "item_type" to JsonPrimitive("FunctionCallItem"),
                                "meta" to meta,
                                "tool_call" to normalizeLegacyToolCall(tc, "$baseId-call"),
                            ),
                        )
                }

                else -> {
                    val itemType: String =
                        when (role) {
                            "system" -> "SystemMessageItem"
                            "assistant" -> "AssistantMessageItem"
                            else -> "UserMessageItem"
                        }
                    val reasoningText: String = stringifyElementContent(msg["reasoning_content"])
                    val toolCalls: List<JsonObject> = (msg["tool_calls"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
                    if (role == "assistant" && reasoningText.isNotEmpty()) {
                        result +=
                            JsonObject(
                                mapOf(
                                    "item_type" to JsonPrimitive("ReasoningItem"),
                                    "meta" to JsonObject(mapOf("item_id" to JsonPrimitive("$baseId-reasoning"))),
                                    "text_parts" to JsonArray(listOf(JsonPrimitive(reasoningText))),
                                ),
                            )
                    }
                    if (text.isNotEmpty() || toolCalls.isEmpty()) {
                        result +=
                            JsonObject(
                                mapOf(
                                    "item_type" to JsonPrimitive(itemType),
                                    "meta" to meta,
                                    "parts" to
                                        JsonArray(
                                            listOf(JsonObject(mapOf("type" to JsonPrimitive("text"), "text" to JsonPrimitive(text)))),
                                        ),
                                ),
                            )
                    }
                    toolCalls.forEachIndexed { tcIdx, tc ->
                        result +=
                            JsonObject(
                                mapOf(
                                    "item_type" to JsonPrimitive("FunctionCallItem"),
                                    "meta" to JsonObject(mapOf("item_id" to JsonPrimitive("$baseId-call-${tcIdx + 1}"))),
                                    "tool_call" to normalizeLegacyToolCall(tc, "$baseId-call-${tcIdx + 1}"),
                                ),
                            )
                    }
                }
            }
        }
        return result
    }

    private fun migrateLegacyOutput(output: JsonObject?): List<JsonObject> {
        if (output == null) return emptyList()
        val synthetic =
            JsonObject(
                buildMap {
                    put("role", JsonPrimitive("assistant"))
                    output["content"]?.let { put("content", it) }
                    output["tool_calls"]?.let { put("tool_calls", it) }
                },
            )
        return migrateLegacyMessages(listOf(synthetic), "output")
    }

    private fun normalizeLegacyToolCall(
        raw: JsonObject,
        fallbackId: String,
    ): JsonObject {
        val fn: JsonObject = (raw["function"] as? JsonObject) ?: raw
        return JsonObject(
            buildMap {
                put("call_id", JsonPrimitive(raw.str("id").ifBlank { raw.str("call_id").ifBlank { fallbackId } }))
                put("func_name", JsonPrimitive(fn.str("name").ifBlank { raw.str("func_name").ifBlank { "unknown" } }))
                put("args", fn["arguments"] ?: raw["arguments"] ?: raw["args"] ?: JsonObject(emptyMap()))
            },
        )
    }

    private fun roleForItemType(itemType: String): String =
        when (itemType) {
            "SystemMessageItem" -> "system"
            "UserMessageItem" -> "user"
            "AssistantMessageItem" -> "assistant"
            "ReasoningItem" -> "reasoning"
            "FunctionCallItem" -> "function_call"
            "FunctionCallOutputItem" -> "tool"
            "ProviderActivityItem" -> "provider_activity"
            "ProviderOpaqueItem" -> "provider_opaque"
            else -> itemType
        }

    private fun extractPartsText(parts: List<JsonElement>): String =
        parts
            .mapNotNull { elem ->
                when (elem) {
                    is JsonPrimitive -> {
                        elem.contentOrNull
                    }

                    is JsonObject -> {
                        val type: String = elem.str("type").lowercase()
                        when (type) {
                            "text" -> elem.str("text")
                            "refusal" -> elem.str("refusal")
                            "image", "image_url", "input_image" -> null
                            else -> ContractJson.encodeToString(JsonObject.serializer(), elem)
                        }
                    }

                    else -> {
                        ContractJson.encodeToString(JsonElement.serializer(), elem)
                    }
                }
            }.filter(String::isNotBlank)
            .joinToString("\n")
            .trim()

    private fun extractPartsImages(parts: List<JsonElement>): List<ContextImageRef> =
        parts.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val type: String = obj.str("type").lowercase()
            if (type !in setOf("image", "image_url", "input_image")) return@mapNotNull null
            val imgRef: JsonObject = (obj["image_reference"] as? JsonObject) ?: JsonObject(emptyMap())
            val path: String = obj.str("image_path").ifBlank { imgRef.str("image_path") }.trim()
            if (path.isEmpty()) return@mapNotNull null
            val fmt: String =
                obj
                    .str("image_format")
                    .ifBlank { obj.str("format").ifBlank { "png" } }
                    .removePrefix("image/")
                    .lowercase()
            ContextImageRef(
                path = path,
                mimeType = "image/$fmt",
                sizeBytes = obj.long("size_bytes"),
            )
        }

    private fun stringifyElementContent(elem: JsonElement?): String =
        when (elem) {
            null, is JsonNull -> ""
            is JsonPrimitive -> elem.contentOrNull.orEmpty()
            is JsonArray -> extractPartsText(elem.toList())
            is JsonObject -> ContractJson.encodeToString(JsonObject.serializer(), elem)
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

    private fun JsonObject.str(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun JsonObject.strOrNull(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)

    private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull

    private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull

    private fun JsonObject.double(key: String): Double? = (this[key] as? JsonPrimitive)?.doubleOrNull

    private fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull

    private fun JsonObject.strList(key: String): List<String> =
        (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
}
