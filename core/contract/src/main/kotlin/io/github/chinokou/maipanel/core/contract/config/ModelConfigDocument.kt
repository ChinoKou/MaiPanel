package io.github.chinokou.maipanel.core.contract.config

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.security.SecretSerializer
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * `model_config.toml` 的整棵树（docs/ARCHITECTURE.md §11.8；契约快照 `config.md` §3）。
 *
 * [rest] 保存除 `api_providers` 外的全部顶层键（`models`、`model_task_config`、`web` 等），
 * [apiProviders] 是其中的提供商数组。密钥只以 [Secret] 表示，编码时空值省略 `api_key` 键。
 */
@Serializable(with = ModelConfigDocumentSerializer::class)
public data class ModelConfigDocument(
    public val apiProviders: List<ApiProviderEntry>,
    public val rest: JsonObject,
)

/**
 * 模型提供商的一项（契约快照 `config.md` 的 `api_providers` 元素）。
 *
 * [extras] 是名称、地址、客户端类型与密钥之外的键；[apiKey] 为空表示该项没有密钥
 * （`auth_type = "none"` 的提供商合法地没有密钥）。
 */
public data class ApiProviderEntry(
    public val name: String,
    public val baseUrl: String,
    public val clientType: String = DEFAULT_CLIENT_TYPE,
    public val apiKey: Secret? = null,
    public val extras: JsonObject = JsonObject(emptyMap()),
)

/** `api_providers` 的键名。 */
public const val API_PROVIDERS_KEY: String = "api_providers"

/**
 * VLM 任务是否配置了有效模型（契约快照 `config.md` §3 的 `model_task_config.vlm.model_list`）。
 *
 * 任务存在且列表里有非空名称时返回 true；任务缺失、列表为空或值无法识别时返回 false。
 * 首页只读取这一项结论，不保留整份模型配置。
 */
public fun ModelConfigDocument.hasConfiguredVlmTask(): Boolean {
    val tasks: JsonObject = rest[MODEL_TASK_CONFIG_KEY] as? JsonObject ?: return false
    val task: JsonObject = tasks[VLM_TASK_KEY] as? JsonObject ?: return false
    val models: JsonArray = task[MODEL_LIST_KEY] as? JsonArray ?: return false
    return models.any { element ->
        element is JsonPrimitive && element.isString && element.content.isNotBlank()
    }
}

private const val MODEL_TASK_CONFIG_KEY: String = "model_task_config"
private const val VLM_TASK_KEY: String = "vlm"
private const val MODEL_LIST_KEY: String = "model_list"

/** 服务端密钥字段的键名。 */
public const val API_KEY: String = "api_key"

internal const val DEFAULT_CLIENT_TYPE: String = "openai"

private const val PROVIDER_NAME: String = "name"
private const val PROVIDER_BASE_URL: String = "base_url"
private const val PROVIDER_CLIENT_TYPE: String = "client_type"

/** [ModelConfigDocument] 的序列化器：把 `api_providers` 与其余顶层键分开。 */
internal object ModelConfigDocumentSerializer : KSerializer<ModelConfigDocument> {
    override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

    override fun deserialize(decoder: Decoder): ModelConfigDocument {
        val root: JsonObject = JsonObject.serializer().deserialize(decoder)
        return ModelConfigDocument(
            apiProviders = parseProviders(root),
            rest = JsonObject(root - API_PROVIDERS_KEY),
        )
    }

    override fun serialize(
        encoder: Encoder,
        value: ModelConfigDocument,
    ) {
        val root: JsonObject =
            buildJsonObject {
                value.rest.forEach { (key, element) -> put(key, element) }
                put(API_PROVIDERS_KEY, JsonArray(value.apiProviders.map { provider -> provider.toJson() }))
            }
        encoder.encodeSerializableValue(JsonObject.serializer(), root)
    }
}

private fun parseProviders(root: JsonObject): List<ApiProviderEntry> {
    val element: JsonElement? = root[API_PROVIDERS_KEY]
    if (element == null || element is JsonNull) {
        return emptyList()
    }
    val array: JsonArray = element as? JsonArray ?: throw SerializationException("api_providers 不是数组")
    return array.map { item -> parseProvider(item) }
}

private fun parseProvider(element: JsonElement): ApiProviderEntry {
    val provider: JsonObject = element as? JsonObject ?: throw SerializationException("api_providers 的元素不是对象")
    return ApiProviderEntry(
        name = provider.requiredString(PROVIDER_NAME),
        baseUrl = provider.requiredString(PROVIDER_BASE_URL),
        clientType = provider[PROVIDER_CLIENT_TYPE]?.requiredString() ?: DEFAULT_CLIENT_TYPE,
        apiKey = parseSecret(provider[API_KEY]),
        extras = JsonObject(provider - setOf(PROVIDER_NAME, PROVIDER_BASE_URL, PROVIDER_CLIENT_TYPE, API_KEY)),
    )
}

/** `api_key` 缺失、为 null 或为空串时表示没有密钥；类型不符按契约解析失败抛出。 */
private fun parseSecret(element: JsonElement?): Secret? {
    if (element == null || element is JsonNull) {
        return null
    }
    val primitive: JsonPrimitive = element as? JsonPrimitive ?: throw SerializationException("api_key 不是字符串")
    if (!primitive.isString) {
        throw SerializationException("api_key 不是字符串")
    }
    return primitive.content.takeIf { text -> text.isNotEmpty() }?.let { text -> Secret.of(text) }
}

private fun ApiProviderEntry.toJson(): JsonObject =
    buildJsonObject {
        extras.forEach { (key, value) -> put(key, value) }
        put(PROVIDER_NAME, name)
        put(PROVIDER_BASE_URL, baseUrl)
        put(PROVIDER_CLIENT_TYPE, clientType)
        apiKey?.let { secret -> put(API_KEY, ContractJson.encodeToJsonElement(SecretSerializer, secret)) }
    }

/** 取出一个字符串值；类型不符按契约解析失败抛出。 */
private fun JsonElement.requiredString(): String {
    val primitive: JsonPrimitive = this as? JsonPrimitive ?: throw SerializationException("值不是字符串")
    if (!primitive.isString) {
        throw SerializationException("值不是字符串")
    }
    return primitive.content
}
