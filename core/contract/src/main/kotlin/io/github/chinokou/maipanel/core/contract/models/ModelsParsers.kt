package io.github.chinokou.maipanel.core.contract.models

/** 单模型能力测试的种类（契约快照 `models.md` 的 `test_kind`）。 */
public enum class ModelTestKind(
    /** 请求与响应里的取值。 */
    public val wireValue: String,
) {
    /** 对话测试。 */
    Chat("chat"),

    /** 回复测试。 */
    Replyer("replyer"),

    /** 文本嵌入对比测试。 */
    TextEmbedding("text_embedding"),

    /** 图片嵌入对比测试。 */
    ImageEmbedding("image_embedding"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [ModelTestKind]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseModelTestKind(value: String?): ModelTestKind =
    when (value?.lowercase()) {
        ModelTestKind.Chat.wireValue -> ModelTestKind.Chat
        ModelTestKind.Replyer.wireValue -> ModelTestKind.Replyer
        ModelTestKind.TextEmbedding.wireValue -> ModelTestKind.TextEmbedding
        ModelTestKind.ImageEmbedding.wireValue -> ModelTestKind.ImageEmbedding
        else -> ModelTestKind.Unknown
    }

/** [ModelTestDto] 的测试种类。 */
public fun ModelTestDto.testKindValue(): ModelTestKind = parseModelTestKind(testKind)

/** 连通性测试对 API Key 的判定；null 表示无法判定，不能按失败处理。 */
public enum class ApiKeyState {
    /** API Key 有效。 */
    Valid,

    /** API Key 无效或已过期。 */
    Invalid,

    /** 未提供 Key、验证抛错，或第二步返回非 200/401/403。 */
    Undetermined,
}

/** [ConnectionTestDto] 对 API Key 的判定。 */
public fun ConnectionTestDto.apiKeyState(): ApiKeyState =
    when (apiKeyValid) {
        true -> ApiKeyState.Valid
        false -> ApiKeyState.Invalid
        null -> ApiKeyState.Undetermined
    }
