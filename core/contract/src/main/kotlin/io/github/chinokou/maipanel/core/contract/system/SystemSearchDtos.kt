package io.github.chinokou.maipanel.core.contract.system

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonClassDiscriminator

/**
 * AI 文档搜索的请求体（`POST /api/webui/search/ai/stream`）。
 *
 * [query] 的长度范围是 1 到 500 字符；[language] 服务端只按前缀识别 `en` 与 `ja`，其余一律当中文；
 * [candidates] 是客户端提供的本地搜索候选，1 到 2000 项，`id` 在同一请求内不得重复。
 */
@Serializable
public data class AiSearchRequestDto(
    @SerialName("query") public val query: String,
    @SerialName("candidates") public val candidates: List<AiSearchCandidateDto>,
    @SerialName("language") public val language: String = "zh-CN",
)

/** 一条本地搜索候选（契约快照 `system.md` 的 candidates 元素）。 */
@Serializable
public data class AiSearchCandidateDto(
    @SerialName("id") public val id: String,
    @SerialName("title") public val title: String,
    @SerialName("description") public val description: String = "",
    @SerialName("category") public val category: String = "",
    @SerialName("document") public val document: String = "",
)

/**
 * AI 搜索的最终回答（契约快照的 result 行里的 response）。
 *
 * [groundingError] 非空表示回答未通过证据校验被丢弃，只剩导航结果；[usedLocalConfig] 为 true 表示
 * 答案依据了本地配置现值，这类回答不写服务端缓存。
 */
@Serializable
public data class AiSearchResponseDto(
    @SerialName("cached") public val cached: Boolean = false,
    @SerialName("model_name") public val modelName: String = "",
    @SerialName("answer") public val answer: String = "",
    @SerialName("suggestions") public val suggestions: List<String> = emptyList(),
    @SerialName("sources") public val sources: List<AiSearchSourceDto> = emptyList(),
    @SerialName("expanded_terms") public val expandedTerms: List<String> = emptyList(),
    @SerialName("results") public val results: List<AiSearchSelectedResultDto> = emptyList(),
    @SerialName("total_tokens") public val totalTokens: Long = 0,
    @SerialName("grounding_error") public val groundingError: String = "",
    @SerialName("used_local_config") public val usedLocalConfig: Boolean = false,
)

/** 回答引用的一份官方文档。 */
@Serializable
public data class AiSearchSourceDto(
    @SerialName("title") public val title: String = "",
    @SerialName("url") public val url: String = "",
)

/** 回答选中的一条候选：`id` 回映射到请求里的候选，`reason` 是选择理由。 */
@Serializable
public data class AiSearchSelectedResultDto(
    @SerialName("id") public val id: String = "",
    @SerialName("reason") public val reason: String = "",
)

/**
 * AI 文档搜索流的一行（`POST /api/webui/search/ai/stream`，NDJSON）。
 *
 * 行按 `type` 判别：`progress` 是检索过程；`result` 与 `error` 是终态，读到后流结束。这条流没有
 * 心跳行，长时间没有输出是正常现象。HTTP 恒 200，业务失败也在流内表达。
 */
@OptIn(ExperimentalSerializationApi::class) // JsonClassDiscriminator 仍是实验 API，这里只用于声明 NDJSON 的判别字段。
@Serializable
@JsonClassDiscriminator("type")
public sealed interface AiSearchStreamEventDto {
    /**
     * 检索过程（契约快照的 progress 行）。
     *
     * [stage] 取 `start`、`planning`、`tool`、`finalizing`、`correcting`、`cache_hit`、`completed`
     * 或 `failed`；[status] 只在这一行里是字符串，[error] 在 [stage] 为 `failed` 时非空。
     */
    @Serializable
    @SerialName("progress")
    public data class Progress(
        @SerialName("stage") public val stage: String = "",
        @SerialName("status") public val status: String? = null,
        @SerialName("round") public val round: Int? = null,
        @SerialName("tool") public val tool: String = "",
        @SerialName("query") public val query: String = "",
        @SerialName("targets") public val targets: List<String> = emptyList(),
        @SerialName("titles") public val titles: List<String> = emptyList(),
        @SerialName("count") public val count: Int? = null,
        @SerialName("error") public val error: String = "",
    ) : AiSearchStreamEventDto

    /** 终态：最终回答。 */
    @Serializable
    @SerialName("result")
    public data class Completed(
        @SerialName("response") public val response: AiSearchResponseDto = AiSearchResponseDto(),
    ) : AiSearchStreamEventDto

    /**
     * 终态：业务失败。
     *
     * [status] 是对应的 HTTP 语义码（400、502 或 500），不是这一行的 JSON 类型。
     */
    @Serializable
    @SerialName("error")
    public data class Failed(
        @SerialName("message") public val message: String = "",
        @SerialName("status") public val status: Int = 0,
    ) : AiSearchStreamEventDto
}
