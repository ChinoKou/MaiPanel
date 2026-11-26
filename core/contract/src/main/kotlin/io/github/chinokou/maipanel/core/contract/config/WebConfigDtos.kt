package io.github.chinokou.maipanel.core.contract.config

import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.common.security.SecretSerializer
import io.github.chinokou.maipanel.core.contract.ContractJson
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** 联网服务节的默认预览字数。 */
public const val DEFAULT_WEB_PREVIEW_CHARS: Int = 4000

/** 联网服务的默认适配器。 */
public const val DEFAULT_WEB_ADAPTER: String = "deepseek"

/** 联网服务的默认单次调用时限（秒）。 */
public const val DEFAULT_WEB_TIMEOUT_SECONDS: Double = 60.0

/** 联网服务的默认搜索深度。 */
public const val DEFAULT_WEB_SEARCH_DEPTH: String = "basic"

/** 联网服务的默认提取深度。 */
public const val DEFAULT_WEB_EXTRACT_DEPTH: String = "basic"

/**
 * `model_config.toml` 的 `web` 节（联网服务）。
 *
 * [unknown] 保留客户端不认识的顶层键；分节写入时整体替换该节，因此这些键必须原样带回。
 * [services] 的键是服务名称，顺序即配置顺序。
 */
public data class WebConfigDto(
    public val previewChars: Int = DEFAULT_WEB_PREVIEW_CHARS,
    public val services: Map<String, WebServiceConfig> = emptyMap(),
    public val unknown: JsonObject = JsonObject(emptyMap()),
)

/**
 * 一个联网服务（`web.services.<名称>`）。
 *
 * [apiKey] 为 null 表示没有密钥或本次没有读取；编码时不写 `api_key` 键，由仓库按原值合并。
 * [unknown] 保留服务对象中客户端不认识的键。
 */
public data class WebServiceConfig(
    public val adapter: String = DEFAULT_WEB_ADAPTER,
    public val apiKey: Secret? = null,
    public val baseUrl: String = "",
    public val serverRef: String = "",
    public val timeoutSeconds: Double = DEFAULT_WEB_TIMEOUT_SECONDS,
    public val searchDepth: String = DEFAULT_WEB_SEARCH_DEPTH,
    public val extractDepth: String = DEFAULT_WEB_EXTRACT_DEPTH,
    public val category: String = "",
    public val unknown: JsonObject = JsonObject(emptyMap()),
)

/** 文档的 `web` 节；缺失或不是对象时为 null。 */
public fun ModelConfigDocument.webConfig(): WebConfigDto? {
    val element: JsonElement = rest[WEB_SECTION] ?: return null
    if (element is JsonNull) {
        return null
    }
    return WebConfigParser.parse(element)
}

/** 用新的 `web` 节替换文档的该节。 */
public fun ModelConfigDocument.withWebConfig(web: WebConfigDto): ModelConfigDocument = withSection(WEB_SECTION, WebConfigParser.encode(web))

/** 把 [WebConfigDto] 编码成请求体；用于 `updateModelSection("web", ...)` 的分节写入。 */
public fun WebConfigDto.encode(): JsonObject = WebConfigParser.encode(this)

/** `web` 节的 JSON 编解码；宽容解析只发生在这一层。 */
public object WebConfigParser {
    /** 解析 `web` 节。 */
    public fun parse(element: JsonElement): WebConfigDto {
        val source: JsonObject = element as? JsonObject ?: throw SerializationException("web 节不是对象")
        val services: Map<String, WebServiceConfig> =
            (source[SERVICES_KEY] as? JsonObject)
                .orEmpty()
                .mapValues { (_, service) -> parseService(service) }
        return WebConfigDto(
            previewChars = source.intOrDefault(PREVIEW_CHARS_KEY, DEFAULT_WEB_PREVIEW_CHARS),
            services = services,
            unknown = JsonObject(source - setOf(PREVIEW_CHARS_KEY, SERVICES_KEY)),
        )
    }

    /** 编码 `web` 节。 */
    public fun encode(web: WebConfigDto): JsonObject =
        buildJsonObject {
            web.unknown.forEach { (key, value) -> put(key, value) }
            put(PREVIEW_CHARS_KEY, JsonPrimitive(web.previewChars))
            put(
                SERVICES_KEY,
                JsonObject(
                    web.services.mapValues { (_, service) -> encodeService(service) },
                ),
            )
        }

    private fun parseService(element: JsonElement): WebServiceConfig {
        val source: JsonObject = element as? JsonObject ?: JsonObject(emptyMap())
        return WebServiceConfig(
            adapter = source.stringOrDefault(ADAPTER_KEY, DEFAULT_WEB_ADAPTER),
            apiKey = parseWebSecret(source[API_KEY]),
            baseUrl = source.stringOrEmpty(BASE_URL_KEY),
            serverRef = source.stringOrEmpty(SERVER_REF_KEY),
            timeoutSeconds = source.doubleOrDefault(TIMEOUT_KEY, DEFAULT_WEB_TIMEOUT_SECONDS),
            searchDepth = source.stringOrDefault(SEARCH_DEPTH_KEY, DEFAULT_WEB_SEARCH_DEPTH),
            extractDepth = source.stringOrDefault(EXTRACT_DEPTH_KEY, DEFAULT_WEB_EXTRACT_DEPTH),
            category = source.stringOrEmpty(CATEGORY_KEY),
            unknown = JsonObject(source - KNOWN_SERVICE_KEYS),
        )
    }

    private fun encodeService(service: WebServiceConfig): JsonObject =
        buildJsonObject {
            service.unknown.forEach { (key, value) -> put(key, value) }
            put(ADAPTER_KEY, JsonPrimitive(service.adapter))
            service.apiKey?.let { secret ->
                put(API_KEY, ContractJson.encodeToJsonElement(SecretSerializer, secret))
            }
            put(BASE_URL_KEY, JsonPrimitive(service.baseUrl))
            put(SERVER_REF_KEY, JsonPrimitive(service.serverRef))
            put(TIMEOUT_KEY, JsonPrimitive(service.timeoutSeconds))
            put(SEARCH_DEPTH_KEY, JsonPrimitive(service.searchDepth))
            put(EXTRACT_DEPTH_KEY, JsonPrimitive(service.extractDepth))
            put(CATEGORY_KEY, JsonPrimitive(service.category))
        }
}

/** `WebConfigDto` 的序列化器；编码与 [WebConfigParser.encode] 相同。 */
internal object WebConfigDtoSerializer : KSerializer<WebConfigDto> {
    override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

    override fun deserialize(decoder: Decoder): WebConfigDto {
        val element: JsonElement = JsonElement.serializer().deserialize(decoder)
        return WebConfigParser.parse(element)
    }

    override fun serialize(
        encoder: Encoder,
        value: WebConfigDto,
    ) {
        encoder.encodeSerializableValue(JsonObject.serializer(), WebConfigParser.encode(value))
    }
}

private const val PREVIEW_CHARS_KEY: String = "preview_chars"
private const val SERVICES_KEY: String = "services"
private const val ADAPTER_KEY: String = "adapter"
private const val BASE_URL_KEY: String = "base_url"
private const val SERVER_REF_KEY: String = "server_ref"
private const val TIMEOUT_KEY: String = "timeout"
private const val SEARCH_DEPTH_KEY: String = "search_depth"
private const val EXTRACT_DEPTH_KEY: String = "extract_depth"
private const val CATEGORY_KEY: String = "category"

private val KNOWN_SERVICE_KEYS: Set<String> =
    setOf(
        ADAPTER_KEY,
        API_KEY,
        BASE_URL_KEY,
        SERVER_REF_KEY,
        TIMEOUT_KEY,
        SEARCH_DEPTH_KEY,
        EXTRACT_DEPTH_KEY,
        CATEGORY_KEY,
    )

private fun parseWebSecret(element: JsonElement?): Secret? {
    if (element == null || element is JsonNull) {
        return null
    }
    val primitive: JsonPrimitive = element as? JsonPrimitive ?: throw SerializationException("api_key 不是字符串")
    if (!primitive.isString) {
        throw SerializationException("api_key 不是字符串")
    }
    return primitive.content.takeIf { text -> text.isNotEmpty() }?.let(Secret::of)
}

private fun JsonObject.stringOrEmpty(key: String): String = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()

private fun JsonObject.stringOrDefault(
    key: String,
    fallback: String,
): String = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: fallback
