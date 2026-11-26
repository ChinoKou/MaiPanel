package io.github.chinokou.maipanel.core.contract.config

import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.common.security.SecretSerializer
import io.github.chinokou.maipanel.core.contract.ContractJson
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
 * `model_config.toml` 的整棵树（docs/ARCHITECTURE.md §11.8）。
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
 * 模型提供商的一项（`api_providers` 元素）。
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
 * VLM 任务是否配置了有效模型（`model_task_config.vlm.model_list`）。
 *
 * 任务存在且列表里有非空名称时返回 true；任务缺失、列表为空或值无法识别时返回 false。
 * 首页只读取这一项结论，不保留整份模型配置。
 */
public fun ModelConfigDocument.hasConfiguredVlmTask(): Boolean {
    val tasks: JsonObject = rest[MODEL_TASK_CONFIG_SECTION] as? JsonObject ?: return false
    val task: JsonObject = tasks[VLM_TASK_KEY] as? JsonObject ?: return false
    val models: JsonArray = task[MODEL_LIST_KEY] as? JsonArray ?: return false
    return models.any { element ->
        element is JsonPrimitive && element.isString && element.content.isNotBlank()
    }
}

/** 任务分配节（`model_task_config`）的键名。 */
public const val MODEL_TASK_CONFIG_SECTION: String = "model_task_config"

/** 模型条目节（`models`）的键名。 */
public const val MODELS_SECTION: String = "models"

/** 联网服务节（`web`）的键名。 */
public const val WEB_SECTION: String = "web"

private const val VLM_TASK_KEY: String = "vlm"
private const val MODEL_LIST_KEY: String = "model_list"
private const val INNER_SECTION_KEY: String = "inner"
private const val VERSION_KEY: String = "version"

/**
 * 当前文档声明的模型配置版本（`[inner].version`）。
 *
 * 缺失、不是对象或不是字符串时为 null。整树写与分节写都会在合并时跳过任意层级的 `version` 键，
 * 因此读到的版本不会被这些写入口改动；副本的版本号经 [ModelConfigVersionDto.innerConfigVersion] 上报。
 */
public fun ModelConfigDocument.innerVersion(): String? {
    val inner: JsonObject = rest[INNER_SECTION_KEY] as? JsonObject ?: return null
    val value: JsonPrimitive = inner[VERSION_KEY] as? JsonPrimitive ?: return null
    if (!value.isString) {
        return null
    }
    return value.content
}

/** 联网服务节（`web`）的原始对象；缺失或不是对象时为 null。分节写入该节时是整体替换。 */
public fun ModelConfigDocument.webSection(): JsonObject? = rest[WEB_SECTION] as? JsonObject

/** 任务分配节的原始对象（`model_task_config`）；缺失或不是对象时为 null。 */
public fun ModelConfigDocument.taskAssignments(): JsonObject? = rest[MODEL_TASK_CONFIG_SECTION] as? JsonObject

/**
 * 模型列表（`models`）中的对象项，保持配置顺序。
 *
 * `models` 缺失或不是数组时为空列表；数组中不是对象的项被忽略。
 */
public fun ModelConfigDocument.modelEntries(): List<JsonObject> =
    (rest[MODELS_SECTION] as? JsonArray).orEmpty().mapNotNull { element -> element as? JsonObject }

/** 提供商名称，保持配置顺序；`models[].api_provider` 按名称引用它们。 */
public fun ModelConfigDocument.providerNames(): List<String> = apiProviders.map { provider -> provider.name }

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
                put(API_PROVIDERS_KEY, JsonArray(value.apiProviders.map { provider -> provider.toJsonObject() }))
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
    return array.map { item -> parseApiProvider(item) }
}

/**
 * 把一个提供商对象解析成 [ApiProviderEntry]（`api_providers` 数组元素）。
 *
 * 名称与基础地址必须存在；缺少客户端类型时取默认值；`api_key` 缺失或空串表示没有密钥。
 */
public fun parseApiProvider(element: JsonElement): ApiProviderEntry {
    val provider: JsonObject = element as? JsonObject ?: throw SerializationException("api_providers 的元素不是对象")
    return ApiProviderEntry(
        name = provider.requiredString(PROVIDER_NAME),
        baseUrl = provider.requiredString(PROVIDER_BASE_URL),
        clientType = provider[PROVIDER_CLIENT_TYPE]?.requiredString() ?: DEFAULT_CLIENT_TYPE,
        apiKey = parseSecret(provider[API_KEY]),
        extras = JsonObject(provider - setOf(PROVIDER_NAME, PROVIDER_BASE_URL, PROVIDER_CLIENT_TYPE, API_KEY)),
    )
}

/** 把提供商编码回 JSON 对象；[ApiProviderEntry.apiKey] 为 null 时不写 `api_key` 键。 */
public fun ApiProviderEntry.toJsonObject(): JsonObject =
    buildJsonObject {
        extras.forEach { (key, value) -> put(key, value) }
        put(PROVIDER_NAME, name)
        put(PROVIDER_BASE_URL, baseUrl)
        put(PROVIDER_CLIENT_TYPE, clientType)
        apiKey?.let { secret -> put(API_KEY, ContractJson.encodeToJsonElement(SecretSerializer, secret)) }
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

/** 取出一个字符串值；类型不符按契约解析失败抛出。 */
private fun JsonElement.requiredString(): String {
    val primitive: JsonPrimitive = this as? JsonPrimitive ?: throw SerializationException("值不是字符串")
    if (!primitive.isString) {
        throw SerializationException("值不是字符串")
    }
    return primitive.content
}
