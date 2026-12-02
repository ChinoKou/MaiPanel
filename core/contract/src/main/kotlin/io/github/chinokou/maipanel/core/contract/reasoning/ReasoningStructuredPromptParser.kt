package io.github.chinokou.maipanel.core.contract.reasoning

import io.github.chinokou.maipanel.core.contract.ContractJson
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
 * 推理日志结构化 JSON 的协议层解析器（docs/ARCHITECTURE.md §2 第 6 条、R6）。
 *
 * 集中处理 v1-v5 旧格式向 v6 结构的兼容迁移、多态 `ContextItem` 编解码、
 * `generation_attempts` 与 `tool_definitions` 宽容提取以及黑话学习多文件子调用合并。
 */
public object ReasoningStructuredPromptParser {
    private val CALL_ID_HEADER_REGEX: Regex =
        Regex("(?m)^\\s*(?:call_id|调用\\s*ID)\\s*[:：=]\\s*([\\w.-]+)", RegexOption.IGNORE_CASE)

    /** 解析单条推理日志 JSON，兼容 v1-v5 旧格式并统一返回 v6 协议文档；无法解析为 JSON 对象时返回 null。 */
    public fun parseStructuredPrompt(rawJson: String): StructuredPromptDocumentDto? {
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

    /** 合并 `jargon_learning_update` 关联日志文件中的子调用链。 */
    public fun mergeJargonLearningPayloads(
        primary: StructuredPromptDocumentDto,
        relatedRawJsons: List<String>,
    ): StructuredPromptDocumentDto {
        if (relatedRawJsons.isEmpty()) return primary
        val calls: MutableList<JargonLearningCallDto> = primary.jargonLearningCalls.toMutableList()
        relatedRawJsons.forEachIndexed { idx, json ->
            val parsed: StructuredPromptDocumentDto = parseStructuredPrompt(json) ?: return@forEachIndexed
            if (parsed.jargonLearningCalls.isNotEmpty()) {
                calls += parsed.jargonLearningCalls
            } else {
                val resolvedStage: String =
                    parsed.outputTitle.takeIf { it.isNotBlank() && it != "输出结果" }
                        ?: parsed.requestKind.takeIf { it.isNotBlank() && it != "jargon_learning_update" }
                        ?: parsed.selectionReason.takeIf(String::isNotBlank)
                        ?: parsed.requestKind.ifBlank { "step_${idx + 1}" }
                calls +=
                    JargonLearningCallDto(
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

    /** 将单个 Context Item JSON 对象解析为协议快照；缺少 `item_type` 时返回 null。 */
    public fun parseContextItemSnapshot(
        obj: JsonObject,
        index: Int,
        prefix: String,
    ): ContextItemSnapshotDto? {
        val itemType: String = obj.str("item_type").trim()
        if (itemType.isEmpty()) return null
        val meta: JsonObject = (obj["meta"] as? JsonObject) ?: obj
        val itemId: String = meta.str("item_id").ifBlank { "$prefix-${index + 1}" }
        val logicalTurnId: String? = meta.strOrNull("logical_turn_id")
        val timestamp: String = meta.str("timestamp")
        val role: String = roleForItemType(itemType)

        return when (itemType) {
            "SystemMessageItem", "UserMessageItem", "AssistantMessageItem" -> {
                val parts: List<JsonElement> = (obj["parts"] as? JsonArray)?.toList().orEmpty()
                ContextItemSnapshotDto(
                    itemId = itemId,
                    itemType = itemType,
                    role = role,
                    logicalTurnId = logicalTurnId,
                    timestamp = timestamp,
                    text = extractPartsText(parts),
                    images = extractPartsImages(parts),
                    rawObject = obj,
                )
            }

            "ReasoningItem" -> {
                val summary: List<String> = obj.strList("summary_parts")
                val textParts: List<String> = obj.strList("text_parts")
                val combined: String = (if (summary.isNotEmpty()) summary else textParts).joinToString("\n")
                ContextItemSnapshotDto(
                    itemId = itemId,
                    itemType = itemType,
                    role = role,
                    logicalTurnId = logicalTurnId,
                    timestamp = timestamp,
                    text = combined,
                    rawObject = obj,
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
                val argsElem: JsonElement = tc["args"] ?: tc["arguments"] ?: JsonObject(emptyMap())
                ContextItemSnapshotDto(
                    itemId = itemId,
                    itemType = itemType,
                    role = role,
                    logicalTurnId = logicalTurnId,
                    timestamp = timestamp,
                    toolCall =
                        ContextToolCallDto(
                            callId = tc.str("call_id").ifBlank { tc.str("id") },
                            funcName = tc.str("func_name").ifBlank { tc.str("name").ifBlank { "unknown" } },
                            arguments = argsElem,
                            source = sourceRaw,
                            sourceLabel = sourceLabel,
                        ),
                    rawObject = obj,
                )
            }

            "FunctionCallOutputItem" -> {
                val outputText: String = obj.str("output")
                ContextItemSnapshotDto(
                    itemId = itemId,
                    itemType = itemType,
                    role = role,
                    logicalTurnId = logicalTurnId,
                    timestamp = timestamp,
                    text = outputText,
                    toolOutput =
                        ContextToolOutputDto(
                            callId = obj.str("call_id"),
                            toolName = obj.str("tool_name"),
                            output = outputText,
                            success = obj.bool("success") ?: true,
                        ),
                    rawObject = obj,
                )
            }

            else -> {
                ContextItemSnapshotDto(
                    itemId = itemId,
                    itemType = itemType,
                    role = role,
                    logicalTurnId = logicalTurnId,
                    timestamp = timestamp,
                    text = obj.str("display_summary"),
                    providerType = obj.str("provider_type"),
                    rawObject = obj,
                )
            }
        }
    }

    /** 解析生成尝试快照数组（用于推理日志与重放响应）。 */
    public fun parseGenerationAttempts(elements: List<JsonObject>): List<GenerationAttemptSnapshotDto> =
        elements.mapIndexed { idx, obj ->
            val trace: JsonObject? = (obj["trace"] as? JsonObject) ?: (obj["generation_trace"] as? JsonObject)
            val errObj: JsonObject? = obj["error"] as? JsonObject
            val reqItems: JsonArray? = obj["request_items"] as? JsonArray
            val wireRequest: JsonElement? = obj["wire_request"]?.takeUnless { it is JsonNull }
            val wireResponse: JsonElement? = obj["wire_response"]?.takeUnless { it is JsonNull }
            val reqParamsObj: JsonObject? = obj["request_parameters"] as? JsonObject
            GenerationAttemptSnapshotDto(
                attemptId = obj.str("attempt_id").ifBlank { "attempt-${idx + 1}" },
                workflowPurpose = obj.str("workflow_purpose").ifBlank { "default" },
                workflowAttempt = obj.int("workflow_attempt") ?: 1,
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
                clientType = obj.str("client_type").ifBlank { trace?.str("client_type").orEmpty() },
                operation = obj.str("operation").ifBlank { trace?.str("operation").orEmpty() },
                wireProtocol = obj.str("wire_protocol").ifBlank { trace?.str("wire_protocol").orEmpty() },
                promptTokens = trace?.int("prompt_tokens") ?: obj.int("prompt_tokens") ?: 0,
                completionTokens = trace?.int("completion_tokens") ?: obj.int("completion_tokens") ?: 0,
                totalTokens = trace?.int("total_tokens") ?: obj.int("total_tokens") ?: 0,
                cacheHitTokens = trace?.int("prompt_cache_hit_tokens") ?: obj.int("prompt_cache_hit_tokens") ?: 0,
                cacheMissTokens = trace?.int("prompt_cache_miss_tokens") ?: obj.int("prompt_cache_miss_tokens") ?: 0,
                errorMessage = errObj?.str("message")?.takeIf(String::isNotBlank),
                errorType = errObj?.strOrNull("type"),
                errorStatusCode = errObj?.int("status_code"),
                retryIntervalSec = obj.double("retry_interval") ?: errObj?.double("retry_interval"),
                requestItemCount = reqItems?.size,
                requestParameters = reqParamsObj,
                wireRequest = wireRequest,
                wireResponse = wireResponse,
            )
        }

    /** 解析单个工具定义 JSON 对象；未含工具名时在 [fallbackName] 非空时使用回退值，否则返回 null。 */
    public fun parseToolDefinition(
        obj: JsonObject,
        fallbackName: String? = null,
    ): ToolDefinitionSnapshotDto? {
        val fn: JsonObject = (obj["function"] as? JsonObject) ?: obj
        val resolvedName: String = fn.str("name").ifBlank { obj.str("name") }.trim()
        val name: String =
            if (resolvedName.isNotEmpty()) {
                resolvedName
            } else {
                fallbackName ?: return null
            }
        val paramsObj: JsonObject? = (fn["parameters"] as? JsonObject) ?: (obj["parameters"] as? JsonObject)
        return ToolDefinitionSnapshotDto(
            name = name,
            description = fn.str("description").ifBlank { obj.str("description") },
            parameters = parseToolParameters(paramsObj),
            rawObject = obj,
        )
    }

    /** 按协议格式构造单个 Context Item 的 JSON 对象，保留原始对象中的扩展字段与非文本内容片段。 */
    public fun buildContextItemJson(
        baseObject: JsonObject?,
        itemId: String,
        itemType: String,
        textContent: String,
        toolCallId: String = "",
        toolName: String = "",
        toolArguments: JsonElement = JsonObject(emptyMap()),
        toolOutputSuccess: Boolean = true,
    ): JsonObject {
        val baseObj: JsonObject = baseObject ?: JsonObject(emptyMap())
        val baseMeta: JsonObject = (baseObj["meta"] as? JsonObject) ?: JsonObject(emptyMap())
        val nextMeta = JsonObject(baseMeta + ("item_id" to JsonPrimitive(itemId)))
        val resolvedType: String = itemType.ifBlank { "UserMessageItem" }
        val headerMap: Map<String, JsonElement> =
            baseObj +
                mapOf(
                    "item_type" to JsonPrimitive(resolvedType),
                    "meta" to nextMeta,
                )

        return when (resolvedType) {
            "ReasoningItem" -> {
                val lines: List<JsonElement> =
                    textContent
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
                val nextTc =
                    JsonObject(
                        existingTc +
                            mapOf(
                                "call_id" to JsonPrimitive(toolCallId.ifBlank { "call_$itemId" }),
                                "func_name" to JsonPrimitive(toolName.ifBlank { "unknown" }),
                                "args" to toolArguments,
                            ),
                    )
                JsonObject(headerMap + ("tool_call" to nextTc))
            }

            "FunctionCallOutputItem" -> {
                JsonObject(
                    headerMap +
                        mapOf(
                            "call_id" to JsonPrimitive(toolCallId.ifBlank { "call_$itemId" }),
                            "tool_name" to JsonPrimitive(toolName),
                            "output" to JsonPrimitive(textContent),
                            "success" to JsonPrimitive(toolOutputSuccess),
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
                if (textContent.isNotEmpty() || nonTextParts.isEmpty()) {
                    nextParts += JsonObject(mapOf("type" to JsonPrimitive("text"), "text" to JsonPrimitive(textContent)))
                }
                nextParts += nonTextParts
                JsonObject(headerMap + ("parts" to JsonArray(nextParts)))
            }
        }
    }

    /** 将 `item_type` 映射为协议层角色标识。 */
    public fun roleForItemType(itemType: String): String =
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

    private fun normalizeObject(root: JsonObject): StructuredPromptDocumentDto {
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

        val requestItems: List<ContextItemSnapshotDto> =
            rawRequestItems.mapIndexedNotNull { idx, obj -> parseContextItemSnapshot(obj, idx, "request") }
        val outputItems: List<ContextItemSnapshotDto> =
            rawOutputItems.mapIndexedNotNull { idx, obj -> parseContextItemSnapshot(obj, idx, "output") }

        val toolDefs: List<ToolDefinitionSnapshotDto> =
            (root["tool_definitions"] as? JsonArray)
                ?.mapNotNull { it as? JsonObject }
                ?.mapNotNull { def -> parseToolDefinition(def, fallbackName = "tool") }
                .orEmpty()

        val rawAttempts: List<JsonObject> =
            (root["generation_attempts"] as? JsonArray)?.mapNotNull { it as? JsonObject }
                ?: (root["attempts"] as? JsonArray)?.mapNotNull { it as? JsonObject }
                ?: emptyList()
        val attempts: List<GenerationAttemptSnapshotDto> = parseGenerationAttempts(rawAttempts)

        val jargonCalls: List<JargonLearningCallDto> =
            (root["jargon_learning_calls"] as? JsonArray)
                ?.mapNotNull { it as? JsonObject }
                ?.mapIndexed { idx, callObj ->
                    val parsedCall: StructuredPromptDocumentDto = normalizeObject(callObj)
                    val resolvedSubStage: String =
                        callObj.str("inference_stage").ifBlank {
                            parsedCall.outputTitle.takeIf { it.isNotBlank() && it != "输出结果" }
                                ?: parsedCall.requestKind.takeIf { it.isNotBlank() && it != "jargon_learning_update" }
                                ?: parsedCall.selectionReason.ifBlank { parsedCall.requestKind.ifBlank { "stage_${idx + 1}" } }
                        }
                    JargonLearningCallDto(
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
                ?: requestItems.firstOrNull()?.text?.let { text ->
                    CALL_ID_HEADER_REGEX.find(text)?.groupValues?.getOrNull(1)
                }

        val reqParamsObj: JsonObject? =
            (root["request_parameters"] as? JsonObject) ?: (metadataObj["request_parameters"] as? JsonObject)
        val modelInfoObj: JsonObject? = root["model_info"] as? JsonObject

        return StructuredPromptDocumentDto(
            schemaVersion = ReasoningSchemaConstants.PROMPT_SCHEMA_VERSION,
            requestKind = requestObj.str("kind").ifBlank { requestObj.str("request_type") },
            taskName = requestObj.str("task_name"),
            selectionReason = selectionReason,
            modelName = metadataObj.str("model_name"),
            providerName = metadataObj.str("provider_name"),
            status = metadataObj.str("status"),
            durationMs = metadataObj.double("duration_ms"),
            outputTitle = presentationObj.str("output_title").ifBlank { "输出结果" },
            headerCallId = headerCallId,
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
            requestParameters = reqParamsObj,
            modelInfo = modelInfoObj,
            toolChoice = metadataObj.str("tool_choice"),
            requestItems = requestItems,
            outputItems = outputItems,
            toolDefinitions = toolDefs,
            generationAttempts = attempts,
            jargonLearningCalls = jargonCalls,
            normalizedRoot = root,
        )
    }

    private fun parseToolParameters(paramsObj: JsonObject?): List<ToolParameterSnapshotDto> {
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
            ToolParameterSnapshotDto(
                name = name,
                type = rawType,
                required = name in requiredKeys,
                description = propObj.str("description"),
            )
        }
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

    private fun extractPartsImages(parts: List<JsonElement>): List<ContextImageRefDto> =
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
            ContextImageRefDto(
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

    private fun JsonObject.str(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun JsonObject.strOrNull(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)

    private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull

    private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull

    private fun JsonObject.double(key: String): Double? = (this[key] as? JsonPrimitive)?.doubleOrNull

    private fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull

    private fun JsonObject.strList(key: String): List<String> =
        (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
}
