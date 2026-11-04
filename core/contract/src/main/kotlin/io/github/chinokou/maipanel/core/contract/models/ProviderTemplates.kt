package io.github.chinokou.maipanel.core.contract.models

/**
 * 一个模型提供商的客户端预设（docs/ARCHITECTURE.md §5.1）。
 *
 * 条目与取值取自 MaiBot Dashboard 的提供商模板，只保留 API 使用相关的字段：名称、基础地址、
 * 客户端类型、鉴权方式与模型列表的端点与解析器。预设不含任何密钥；鉴权字段取服务端默认值，
 * 保存过的提供商可以带自己的鉴权配置。
 *
 * @param id 模板标识。
 * @param displayName 界面显示名。
 * @param providerName 写入提供商配置的名称。
 * @param baseUrl 默认基础地址。
 * @param clientType 默认客户端类型。
 * @param modelListParser 模型列表的解析器；为空时按客户端类型推导。
 * @param modelListEndpoint 模型列表的端点；为空时按客户端类型推导。
 * @param authType 拉取模型列表时的鉴权方式（`bearer`、`header`、`query`、`none`）。
 * @param authHeaderName `header` 鉴权的请求头名；为空时用服务端默认值。
 * @param authHeaderPrefix `header` 鉴权的前缀；为空时用服务端默认值。
 * @param authQueryName `query` 鉴权的参数名；为空时用服务端默认值。
 */
public data class ProviderTemplate(
    public val id: String,
    public val displayName: String,
    public val providerName: String,
    public val baseUrl: String,
    public val clientType: String,
    public val modelListParser: String?,
    public val modelListEndpoint: String?,
    public val authType: String,
    public val authHeaderName: String?,
    public val authHeaderPrefix: String?,
    public val authQueryName: String?,
)

/** 提供商模板表（docs/ARCHITECTURE.md §5.1 的客户端预设）。 */
public object ProviderTemplates {
    /** 服务端默认的模型列表端点。 */
    public const val DEFAULT_MODEL_LIST_ENDPOINT: String = "/models"

    /** 默认鉴权方式。 */
    public const val DEFAULT_AUTH_TYPE: String = "bearer"

    /** Gemini 的客户端类型。 */
    public const val CLIENT_TYPE_GEMINI: String = "gemini"

    /** OpenAI 兼容接口的客户端类型。 */
    public const val CLIENT_TYPE_OPENAI: String = "openai"

    /** 全部模板；顺序即向导的默认顺序，`custom` 与 `mai_replier` 不在其中。 */
    public val all: List<ProviderTemplate> =
        listOf(
            template("deepseek", "DeepSeek", "DeepSeek", "https://api.deepseek.com", modelList = openAiModels()),
            template("zhipu", "ZhipuAI", "ZhipuAI", "https://open.bigmodel.cn/api/paas/v4", modelList = openAiModels()),
            template(
                "zhipu_coding",
                "ZhipuAI Coding",
                "ZhipuAI Coding",
                "https://open.bigmodel.cn/api/coding/paas/v4",
                modelList = openAiModels(),
            ),
            template("moonshot", "Moonshot", "Moonshot", "https://api.moonshot.cn/v1", modelList = openAiModels()),
            template(
                "doubao",
                "Doubao",
                "Doubao",
                "https://ark.cn-beijing.volces.com/api/v3",
                modelList = openAiModels(),
            ),
            template(
                "doubao_coding",
                "Doubao Coding",
                "Doubao Coding",
                "https://ark.cn-beijing.volces.com/api/coding/v3",
            ),
            template(
                "alibaba",
                "Alibaba",
                "Alibaba",
                "https://dashscope.aliyuncs.com/compatible-mode/v1",
                modelList = openAiModels(),
            ),
            template(
                "baichuan",
                "Baichuan",
                "Baichuan",
                "https://api.baichuan-ai.com/v1",
                modelList = openAiModels(),
            ),
            template("minimax", "MiniMax", "MiniMax", "https://api.minimax.chat/v1", modelList = openAiModels()),
            template("stepfun", "StepFun", "StepFun", "https://api.stepfun.com/v1", modelList = openAiModels()),
            template(
                "stepfun_plan",
                "StepFun Plan",
                "StepFun Plan",
                "https://api.stepfun.com/step_plan/v1",
                modelList = openAiModels(),
            ),
            template(
                "siliconflow",
                "SiliconFlow",
                "SiliconFlow",
                "https://api.siliconflow.cn/v1",
                modelList = openAiModels(),
            ),
            template(
                "openrouter",
                "OpenRouter",
                "OpenRouter",
                "https://openrouter.ai/api/v1",
                modelList = openAiModels(),
            ),
            template("openai", "OpenAI", "OpenAI", "https://api.openai.com/v1", modelList = openAiModels()),
            template("xai", "xAI", "xAI", "https://api.x.ai/v1", modelList = openAiModels()),
            template("anthropic", "Anthropic", "Anthropic", "https://api.anthropic.com/v1"),
            template(
                "gemini",
                "Gemini",
                "Gemini",
                "https://generativelanguage.googleapis.com/v1beta",
                clientType = CLIENT_TYPE_GEMINI,
                modelList = ModelList("gemini", DEFAULT_MODEL_LIST_ENDPOINT),
            ),
            template("cohere", "Cohere", "Cohere", "https://api.cohere.ai/v1"),
            template("groq", "Groq", "Groq", "https://api.groq.com/openai/v1", modelList = openAiModels()),
            template("mistral", "Mistral", "Mistral", "https://api.mistral.ai/v1", modelList = openAiModels()),
            template("perplexity", "Perplexity", "Perplexity", "https://api.perplexity.ai"),
        )

    /** 按 id 取得模板；不存在时为 null。 */
    public fun byId(id: String): ProviderTemplate? = all.firstOrNull { template -> template.id == id }

    private fun template(
        id: String,
        displayName: String,
        providerName: String,
        baseUrl: String,
        clientType: String = CLIENT_TYPE_OPENAI,
        modelList: ModelList? = null,
    ): ProviderTemplate =
        ProviderTemplate(
            id = id,
            displayName = displayName,
            providerName = providerName,
            baseUrl = baseUrl,
            clientType = clientType,
            modelListParser = modelList?.parser,
            modelListEndpoint = modelList?.endpoint,
            authType = DEFAULT_AUTH_TYPE,
            authHeaderName = null,
            authHeaderPrefix = null,
            authQueryName = null,
        )

    private fun openAiModels(): ModelList = ModelList(CLIENT_TYPE_OPENAI, DEFAULT_MODEL_LIST_ENDPOINT)
}

/** 模板声明的模型列表端点与解析器。 */
private data class ModelList(
    val parser: String,
    val endpoint: String,
)

/** 解析模型列表端点：模板没有声明时取服务端默认值。 */
public fun ProviderTemplate.resolvedModelListEndpoint(): String = modelListEndpoint ?: ProviderTemplates.DEFAULT_MODEL_LIST_ENDPOINT

/** 解析模型列表解析器：模板没有声明时按客户端类型取 openai 或 gemini。 */
public fun ProviderTemplate.resolvedModelListParser(): String =
    modelListParser
        ?: if (clientType == ProviderTemplates.CLIENT_TYPE_GEMINI) {
            ProviderTemplates.CLIENT_TYPE_GEMINI
        } else {
            ProviderTemplates.CLIENT_TYPE_OPENAI
        }
