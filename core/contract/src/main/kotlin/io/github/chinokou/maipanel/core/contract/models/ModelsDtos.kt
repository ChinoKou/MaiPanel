package io.github.chinokou.maipanel.core.contract.models

import io.github.chinokou.maipanel.core.contract.envelope.SuccessEnvelope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** 模型列表中的一项。 */
@Serializable
public data class ModelEntryDto(
    @SerialName("id") public val id: String,
    @SerialName("name") public val name: String,
    @SerialName("owned_by") public val ownedBy: String? = null,
)

/**
 * `GET /api/webui/models/list` 与 `GET /api/webui/models/list-by-url` 的响应。
 *
 * [provider] 只在按配置操作的 `list` 中回显供应商名称。
 */
@Serializable
public data class ModelListDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("models") public val models: List<ModelEntryDto> = emptyList(),
    @SerialName("provider") public val provider: String? = null,
    @SerialName("count") public val count: Int = 0,
) : SuccessEnvelope

/** 已注册的供应商客户端类型清单（`GET /api/webui/models/client-types`）。 */
@Serializable
public data class ClientTypesDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("client_types") public val clientTypes: List<ClientTypeDto> = emptyList(),
    @SerialName("count") public val count: Int = 0,
) : SuccessEnvelope

/** 一个已注册的客户端类型；内建类型的 `owner_plugin_id` 为空串。 */
@Serializable
public data class ClientTypeDto(
    @SerialName("client_type") public val clientType: String = "",
    @SerialName("owner_plugin_id") public val ownerPluginId: String = "",
    @SerialName("version") public val version: String = "",
    @SerialName("description") public val description: String = "",
    @SerialName("builtin") public val builtin: Boolean = false,
)

/**
 * 连通性测试的结果（`GET /api/webui/models/test-connection` 与
 * `POST /api/webui/models/test-connection-by-name`）。
 *
 * 连接失败不是 HTTP 错误：[networkOk] 为 false 时 [latencyMillis] 与 [httpStatus] 为 null、
 * [error] 有文案。[apiKeyValid] 为 null 表示无法判定，不能按失败处理。
 */
@Serializable
public data class ConnectionTestDto(
    @SerialName("network_ok") public val networkOk: Boolean = false,
    @SerialName("api_key_valid") public val apiKeyValid: Boolean? = null,
    @SerialName("latency_ms") public val latencyMillis: Double? = null,
    @SerialName("error") public val error: String? = null,
    @SerialName("http_status") public val httpStatus: Int? = null,
)

/** `POST /api/webui/models/test-model` 的请求体。 */
@Serializable
public data class TestModelRequestDto(
    @SerialName("model_name") public val modelName: String,
)

/**
 * 单模型能力测试的结果（`POST /api/webui/models/test-model`）。
 *
 * 失败也走 200：[success] 为 false 时诊断文本在 [error] 里。[response] 为模型正文，嵌入类为维度
 * 描述文案；[embeddingDimension] 与 [embeddingPairs] 只在嵌入类测试中非空。
 */
@Serializable
public data class ModelTestDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("model_name") public val modelName: String = "",
    @SerialName("visual_tested") public val visualTested: Boolean = false,
    @SerialName("tool_call_ok") public val toolCallOk: Boolean = false,
    @SerialName("response") public val response: String = "",
    @SerialName("reasoning") public val reasoning: String = "",
    @SerialName("tool_calls") public val toolCalls: List<ModelTestToolCallDto> = emptyList(),
    @SerialName("latency_ms") public val latencyMillis: Double? = null,
    @SerialName("error") public val error: String? = null,
    @SerialName("prompt_tokens") public val promptTokens: Long = 0,
    @SerialName("completion_tokens") public val completionTokens: Long = 0,
    @SerialName("total_tokens") public val totalTokens: Long = 0,
    @SerialName("test_kind") public val testKind: String = "chat",
    @SerialName("embedding_dimension") public val embeddingDimension: Int? = null,
    @SerialName("embedding_pairs") public val embeddingPairs: List<EmbeddingPairDto> = emptyList(),
) : SuccessEnvelope

/** 一次工具调用；[arguments] 保留服务端给的任意 JSON 对象。 */
@Serializable
public data class ModelTestToolCallDto(
    @SerialName("id") public val id: String = "",
    @SerialName("name") public val name: String = "",
    @SerialName("arguments") public val arguments: JsonObject = JsonObject(emptyMap()),
)

/**
 * 嵌入类测试的一组文本对（`embedding_pairs` 元素）。
 *
 * [similarity] 是余弦相似度，服务端保留 4 位小数。
 */
@Serializable
public data class EmbeddingPairDto(
    @SerialName("label") public val label: String = "",
    @SerialName("similarity") public val similarity: Double = 0.0,
)
