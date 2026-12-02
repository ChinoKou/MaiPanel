package io.github.chinokou.maipanel.tools.contractextract

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * 本机回环假 OpenAI 兼容服务端（JDK 标准库 `HttpServer`，不引入外部网络层类型）。
 *
 * 在 `verifyCore` 期间驱动专用 MaiBot Core 实例完成模型测试、真实聊天、实时观察流（含 `planner.delta`）、
 * 推理记录落盘与重放以及统计入库，全程离线、无外部费用且输出确定。
 */
internal class MockOpenAiServer private constructor(
    private val server: HttpServer,
    val baseUrl: String,
) : AutoCloseable {
    private val requestCounter = AtomicInteger(0)
    private val recordedPaths = CopyOnWriteArrayList<String>()
    private val completionCallCount = AtomicInteger(0)

    val totalCompletions: Int
        get() = completionCallCount.get()

    val paths: List<String>
        get() = recordedPaths.toList()

    override fun close() {
        server.stop(0)
    }

    private fun handle(exchange: HttpExchange) {
        val path = exchange.requestURI.path.orEmpty()
        val method = exchange.requestMethod.uppercase()
        recordedPaths += "$method $path"
        try {
            when {
                method == "GET" && (path == "/v1/models" || path == "/models") -> {
                    writeJson(exchange, 200, buildModelsPayload())
                }

                method == "POST" && (path == "/v1/chat/completions" || path == "/chat/completions") -> {
                    val bodyText = exchange.requestBody.readBytes().toString(StandardCharsets.UTF_8)
                    val requestObj =
                        runCatching { Json.parseToJsonElement(bodyText) as? JsonObject }.getOrNull()
                            ?: JsonObject(emptyMap())
                    val model = (requestObj["model"] as? JsonPrimitive)?.contentOrNull.orEmpty().ifBlank { MOCK_CHAT_MODEL }
                    val stream = (requestObj["stream"] as? JsonPrimitive)?.booleanOrNull == true
                    val decision = decideCompletion(requestObj)
                    completionCallCount.incrementAndGet()
                    if (stream) {
                        writeSseCompletion(exchange, model, decision)
                    } else {
                        writeJson(exchange, 200, buildJsonCompletion(model, decision))
                    }
                }

                else -> {
                    val err =
                        buildJsonObject {
                            put("error", buildJsonObject { put("message", "未处理的假服务端路径：$method $path") })
                        }
                    writeJson(exchange, 404, err)
                }
            }
        } catch (error: Exception) {
            val err =
                buildJsonObject {
                    put("error", buildJsonObject { put("message", error.message ?: error.javaClass.simpleName) })
                }
            runCatching { writeJson(exchange, 500, err) }
        } finally {
            exchange.close()
        }
    }

    private data class CompletionDecision(
        val content: String?,
        val reasoningContent: String?,
        val toolCallId: String?,
        val toolName: String?,
        val toolArgumentsJson: String?,
        val finishReason: String,
    )

    private fun decideCompletion(request: JsonObject): CompletionDecision {
        val messages = (request["messages"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        val tools = (request["tools"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        val toolNames =
            tools
                .mapNotNull { tool ->
                    val fn = tool["function"] as? JsonObject ?: tool
                    (fn["name"] as? JsonPrimitive)?.contentOrNull
                }.toSet()
        val hasToolResult = messages.any { (it["role"] as? JsonPrimitive)?.contentOrNull == "tool" }

        // 情形 0：ModelsApi.testModel 要求的模型能力测试工具调用
        if ("maibot_model_test_report" in toolNames) {
            val reportArgs =
                buildJsonObject {
                    put("status", "ok")
                    put("echo", "maibot model test")
                    put("saw_image", false)
                    put("image_summary", "")
                }
            return CompletionDecision(
                content = "maibot model test",
                reasoningContent = "执行模型测试工具回报。",
                toolCallId = "call_maipanel_model_test_1",
                toolName = "maibot_model_test_report",
                toolArgumentsJson = Json.encodeToString(JsonObject.serializer(), reportArgs),
                finishReason = "tool_calls",
            )
        }

        // 情形 A：Planner 首轮规划，工具集合含 reply 且尚未出现工具输出消息
        if ("reply" in toolNames && !hasToolResult) {
            val msgId = extractLatestMessageId(messages) ?: "mock_msg_1"
            val argsObj =
                buildJsonObject {
                    put("msg_id", msgId)
                    put("reply_reference", "向用户友好问好并确认契约验证消息已收到")
                }
            return CompletionDecision(
                content = null,
                reasoningContent = "检测到来自用户的新消息，先调用 reply 工具生成简短友好的回复。",
                toolCallId = MOCK_REPLY_CALL_ID,
                toolName = "reply",
                toolArgumentsJson = Json.encodeToString(JsonObject.serializer(), argsObj),
                finishReason = "tool_calls",
            )
        }

        // 情形 B：Planner 终轮收尾，已经完成至少一次工具调用
        if (tools.isNotEmpty() && hasToolResult) {
            return if ("stop" in toolNames) {
                CompletionDecision(
                    content = null,
                    reasoningContent = "回复已完成，调用 stop 工具结束本轮思考。",
                    toolCallId = MOCK_STOP_CALL_ID,
                    toolName = "stop",
                    toolArgumentsJson = "{}",
                    finishReason = "tool_calls",
                )
            } else {
                CompletionDecision(
                    content = "本轮任务已完成。",
                    reasoningContent = "已完成回复，直接结束本轮思考。",
                    toolCallId = null,
                    toolName = null,
                    toolArgumentsJson = null,
                    finishReason = "stop",
                )
            }
        }

        // 情形 C：Replyer、Replay 或 ModelsApi.testModel
        return CompletionDecision(
            content = MOCK_REPLY_TEXT,
            reasoningContent = null,
            toolCallId = null,
            toolName = null,
            toolArgumentsJson = null,
            finishReason = "stop",
        )
    }

    private fun extractLatestMessageId(messages: List<JsonObject>): String? {
        for (msg in messages.asReversed()) {
            val text = flattenContent(msg["content"])
            val match = MSG_ID_REGEX.findAll(text).lastOrNull()
            if (match != null) {
                return match.groupValues[1]
            }
        }
        return null
    }

    private fun flattenContent(element: JsonElement?): String =
        when (element) {
            is JsonPrimitive -> {
                element.contentOrNull.orEmpty()
            }

            is JsonArray -> {
                element.joinToString("\n") { item ->
                    when (item) {
                        is JsonPrimitive -> item.contentOrNull.orEmpty()
                        is JsonObject -> (item["text"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                        else -> ""
                    }
                }
            }

            else -> {
                ""
            }
        }

    private fun buildModelsPayload(): JsonObject =
        buildJsonObject {
            put("object", "list")
            put(
                "data",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("id", MOCK_CHAT_MODEL)
                            put("object", "model")
                            put("owned_by", "maipanel-mock")
                        },
                    )
                    add(
                        buildJsonObject {
                            put("id", MOCK_PLANNER_MODEL)
                            put("object", "model")
                            put("owned_by", "maipanel-mock")
                        },
                    )
                },
            )
        }

    private fun buildJsonCompletion(
        model: String,
        decision: CompletionDecision,
    ): JsonObject {
        val id = "chatcmpl-mock-${requestCounter.incrementAndGet()}"
        return buildJsonObject {
            put("id", id)
            put("object", "chat.completion")
            put("created", FIXED_CREATED_SECONDS)
            put("model", model)
            put(
                "choices",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("index", 0)
                            put(
                                "message",
                                buildJsonObject {
                                    put("role", "assistant")
                                    if (decision.content != null) {
                                        put("content", decision.content)
                                    } else {
                                        put("content", "")
                                    }
                                    decision.reasoningContent?.let { put("reasoning_content", it) }
                                    if (decision.toolCallId != null && decision.toolName != null && decision.toolArgumentsJson != null) {
                                        put(
                                            "tool_calls",
                                            buildJsonArray {
                                                add(
                                                    buildJsonObject {
                                                        put("id", decision.toolCallId)
                                                        put("type", "function")
                                                        put(
                                                            "function",
                                                            buildJsonObject {
                                                                put("name", decision.toolName)
                                                                put("arguments", decision.toolArgumentsJson)
                                                            },
                                                        )
                                                    },
                                                )
                                            },
                                        )
                                    }
                                },
                            )
                            put("finish_reason", decision.finishReason)
                        },
                    )
                },
            )
            put("usage", buildUsageObject())
        }
    }

    private fun writeSseCompletion(
        exchange: HttpExchange,
        model: String,
        decision: CompletionDecision,
    ) {
        val id = "chatcmpl-mock-${requestCounter.incrementAndGet()}"
        val chunks = mutableListOf<JsonObject>()
        chunks +=
            buildJsonObject {
                put("id", id)
                put("object", "chat.completion.chunk")
                put("created", FIXED_CREATED_SECONDS)
                put("model", model)
                put(
                    "choices",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("index", 0)
                                put(
                                    "delta",
                                    buildJsonObject {
                                        put("role", "assistant")
                                        decision.reasoningContent?.let { put("reasoning_content", it) }
                                        decision.content?.let { put("content", it) }
                                        if (decision.toolCallId != null && decision.toolName != null &&
                                            decision.toolArgumentsJson != null
                                        ) {
                                            put(
                                                "tool_calls",
                                                buildJsonArray {
                                                    add(
                                                        buildJsonObject {
                                                            put("index", 0)
                                                            put("id", decision.toolCallId)
                                                            put("type", "function")
                                                            put(
                                                                "function",
                                                                buildJsonObject {
                                                                    put("name", decision.toolName)
                                                                    put("arguments", decision.toolArgumentsJson)
                                                                },
                                                            )
                                                        },
                                                    )
                                                },
                                            )
                                        }
                                    },
                                )
                                put("finish_reason", JsonPrimitive(null as String?))
                            },
                        )
                    },
                )
            }
        chunks +=
            buildJsonObject {
                put("id", id)
                put("object", "chat.completion.chunk")
                put("created", FIXED_CREATED_SECONDS)
                put("model", model)
                put(
                    "choices",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("index", 0)
                                put("delta", buildJsonObject { })
                                put("finish_reason", decision.finishReason)
                            },
                        )
                    },
                )
                put("usage", buildUsageObject())
            }
        val body =
            buildString {
                chunks.forEach { chunk ->
                    append("data: ")
                    append(Json.encodeToString(JsonObject.serializer(), chunk))
                    append("\n\n")
                }
                append("data: [DONE]\n\n")
            }.toByteArray(StandardCharsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", "text/event-stream; charset=utf-8")
        exchange.responseHeaders.add("Cache-Control", "no-cache")
        exchange.sendResponseHeaders(200, body.size.toLong())
        exchange.responseBody.use { it.write(body) }
    }

    private fun buildUsageObject(): JsonObject =
        buildJsonObject {
            put("prompt_tokens", 120)
            put("completion_tokens", 32)
            put("total_tokens", 152)
            put("prompt_cache_hit_tokens", 64)
            put("prompt_cache_miss_tokens", 56)
            put(
                "prompt_tokens_details",
                buildJsonObject {
                    put("cached_tokens", 64)
                },
            )
        }

    private fun writeJson(
        exchange: HttpExchange,
        status: Int,
        payload: JsonObject,
    ) {
        val bytes = Json.encodeToString(JsonObject.serializer(), payload).toByteArray(StandardCharsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    companion object {
        const val MOCK_PROVIDER_NAME: String = "MaiPanelMockProvider"
        const val MOCK_CHAT_MODEL: String = "maipanel-mock-chat"
        const val MOCK_PLANNER_MODEL: String = "maipanel-mock-planner"
        const val MOCK_REPLY_CALL_ID: String = "call_maipanel_reply_1"
        const val MOCK_STOP_CALL_ID: String = "call_maipanel_stop_1"
        const val MOCK_REPLY_TEXT: String = "麦麦测试回复：已收到你的消息"

        private const val FIXED_CREATED_SECONDS: Long = 1_762_576_800L
        private val MSG_ID_REGEX: Regex = Regex("""msg_id="([^"]+)"""")

        fun start(): MockOpenAiServer {
            val httpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
            val port = httpServer.address.port
            val instance = MockOpenAiServer(httpServer, "http://127.0.0.1:$port/v1")
            httpServer.createContext("/") { exchange -> instance.handle(exchange) }
            httpServer.executor = Executors.newCachedThreadPool()
            httpServer.start()
            return instance
        }
    }
}
