package io.github.chinokou.maipanel.core.contract.config

import io.github.chinokou.maipanel.core.contract.envelope.SuccessEnvelope
import io.github.chinokou.maipanel.core.security.Secret
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/** 只读功能开关的三种状态（docs/ARCHITECTURE.md §7.1 的配置行）。 */
public enum class FeatureSwitchState {
    /** 服务端明确开启。 */
    Enabled,

    /** 服务端明确关闭。 */
    Disabled,

    /** 字段缺失、读取失败或取值无法识别。 */
    Unknown,
}

/**
 * 首页需要的只读功能状态投影。
 *
 * 只保留结论，不保留配置树与提供商密钥；读取失败或字段无法识别时保持 [FeatureSwitchState.Unknown]。
 */
public data class BotFeatureStatus(
    /** 长期记忆系统是否启用（`a_memorix.plugin.enabled`）。 */
    public val memoryEnabled: FeatureSwitchState = FeatureSwitchState.Unknown,
)

/**
 * `GET /api/webui/config/bot` 的响应（docs/ARCHITECTURE.md §11.8）。
 *
 * [config] 只保留 `bot` 与 `personality` 两段：其余段（含 MCP 的凭证）在解码时丢弃，不进入内存中的表单。
 * [featureStatus] 是从原始响应提取的只读结论，不参与写回。
 */
@Serializable(with = BotConfigDtoSerializer::class)
public class BotConfigDto(
    override val success: Boolean,
    override val message: String? = null,
    public val config: JsonObject,
    public val featureStatus: BotFeatureStatus = BotFeatureStatus(),
) : SuccessEnvelope

/** `GET /api/webui/config/model` 的响应。 */
@Serializable
public data class ModelConfigResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("config") public val config: ModelConfigDocument,
) : SuccessEnvelope

/** `GET /api/webui/config/schema/bot` 的响应。 */
@Serializable
public data class ConfigSchemaResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("schema") public val schema: ConfigSchemaDto,
) : SuccessEnvelope

/**
 * 服务端自研的表单 schema（docs/ARCHITECTURE.md §11.8）。
 *
 * 它不是 JSON Schema；[fields] 只描述当前层，子配置递归在 [nested]。
 */
@Serializable
public data class ConfigSchemaDto(
    @SerialName("className") public val className: String? = null,
    @SerialName("classDoc") public val classDoc: String? = null,
    @SerialName("fields") public val fields: List<FieldSchemaDto> = emptyList(),
    @SerialName("nested") public val nested: Map<String, ConfigSchemaDto> = emptyMap(),
    @SerialName("uiParent") public val uiParent: String? = null,
    @SerialName("uiLabel") public val uiLabel: String? = null,
    @SerialName("uiUseSubTabs") public val uiUseSubTabs: Boolean? = null,
    @SerialName("uiSubLabel") public val uiSubLabel: String? = null,
    @SerialName("uiRootSubLabel") public val uiRootSubLabel: String? = null,
    @SerialName("uiAdvanced") public val uiAdvanced: Boolean = false,
    @SerialName("uiOrder") public val uiOrder: Int? = null,
)

/** schema 中的一个字段（FieldSchema）。 */
@Serializable
public data class FieldSchemaDto(
    @SerialName("name") public val name: String,
    @SerialName("type") public val type: String,
    @SerialName("label") public val label: JsonElement? = null,
    @SerialName("description") public val description: String? = null,
    @SerialName("required") public val required: Boolean = false,
    @SerialName("default") public val default: JsonElement? = null,
    @SerialName("items") public val items: FieldItemsDto? = null,
    @SerialName("options") public val options: List<String>? = null,
    @SerialName("minValue") public val minValue: Double? = null,
    @SerialName("maxValue") public val maxValue: Double? = null,
    @SerialName("advanced") public val advanced: Boolean? = null,
    @SerialName("readOnly") public val readOnly: Boolean? = null,
    @SerialName("hidden") public val hidden: Boolean? = null,
    @SerialName("x-widget") public val widget: String? = null,
    @SerialName("x-option-labels") public val optionLabels: Map<String, String>? = null,
    @SerialName("x-option-descriptions") public val optionDescriptions: Map<String, String>? = null,
    @SerialName("x-placeholder") public val placeholder: String? = null,
    @SerialName("step") public val step: Double? = null,
    @SerialName("x-layout") public val layout: String? = null,
    @SerialName("x-row") public val row: String? = null,
    @SerialName("x-input-width") public val inputWidth: String? = null,
    @SerialName("x-textarea-rows") public val textareaRows: Int? = null,
    @SerialName("x-textarea-min-height") public val textareaMinHeight: JsonElement? = null,
    @SerialName("x-description-display") public val descriptionDisplay: String? = null,
    @SerialName("x-collapsed-by-default") public val collapsedByDefault: Boolean? = null,
    @SerialName("x-display-as-section") public val displayAsSection: Boolean? = null,
)

/** 数组字段的元素类型。 */
@Serializable
public data class FieldItemsDto(
    @SerialName("type") public val type: String? = null,
)

/** 配置原文的响应（`GET /api/webui/config/bot/raw` 与 `GET /api/webui/config/adapter-config`）。 */
@Serializable
public data class RawContentResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("content") public val content: String = "",
) : SuccessEnvelope

/** 原文写入主配置的请求体（`POST /api/webui/config/bot/raw`）；服务端逐字写盘，不合并、不重排格式。 */
@Serializable
public data class RawContentWriteDto(
    @SerialName("raw_content") public val rawContent: String,
)

/**
 * 模型配置副本或当前启用配置的信息。
 *
 * [createdAt] 与 [modifiedAt] 是秒级 Unix 时间戳，可能带小数；[innerConfigVersion] 是该 TOML 的
 * `[inner].version`；[valid] 为 false 时 [error] 给出无法通过 `ModelConfig` 校验的原因。
 */
@Serializable
public data class ModelConfigVersionDto(
    @SerialName("id") public val id: String,
    @SerialName("label") public val label: String = "",
    @SerialName("created_at") public val createdAt: Double = 0.0,
    @SerialName("modified_at") public val modifiedAt: Double = 0.0,
    @SerialName("size") public val size: Long = 0,
    @SerialName("active") public val active: Boolean = false,
    @SerialName("inner_config_version") public val innerConfigVersion: String? = null,
    @SerialName("valid") public val valid: Boolean = true,
    @SerialName("error") public val error: String? = null,
)

/** 当前启用配置与全部未启用副本（`GET /api/webui/config/model/versions`）。 */
@Serializable
public data class ModelConfigVersionsDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("active_version") public val activeVersion: ModelConfigVersionDto,
    @SerialName("versions") public val versions: List<ModelConfigVersionDto> = emptyList(),
) : SuccessEnvelope

/** 创建、重命名与切换副本的响应（`version` 字段是新副本或切换后的当前配置）。 */
@Serializable
public data class ModelConfigVersionResultDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("version") public val version: ModelConfigVersionDto,
) : SuccessEnvelope

/** 创建副本的请求体；[label] 为空串时由服务端生成名称。 */
@Serializable
public data class ModelConfigVersionCreateDto(
    @SerialName("label") public val label: String = "",
)

/** 重命名副本的请求体；[label] 的 1–80 长度约束由服务端校验（越界为 422）。 */
@Serializable
public data class ModelConfigVersionRenameDto(
    @SerialName("label") public val label: String,
)

/**
 * 切换副本的请求体。
 *
 * [archiveCurrent] 为 true 时先把当前启用配置另存为新副本；[archiveLabel] 为空串时沿用当前配置的 label。
 * 切换是消费性操作：目标副本内容写入 `model_config.toml` 后该副本文件被删除。
 */
@Serializable
public data class ModelConfigVersionActivateDto(
    @SerialName("archive_current") public val archiveCurrent: Boolean = true,
    @SerialName("archive_label") public val archiveLabel: String = "",
)

/** 自定义内容与内置模板的占位符差异。 */
@Serializable
public data class PromptValidationDto(
    @SerialName("valid") public val valid: Boolean = false,
    @SerialName("missing_placeholders") public val missingPlaceholders: List<String> = emptyList(),
    @SerialName("extra_placeholders") public val extraPlaceholders: List<String> = emptyList(),
    @SerialName("message") public val message: String = "",
)

/** 一个 Prompt 自定义版本的元信息；时间是秒级数值。 */
@Serializable
public data class PromptVersionInfoDto(
    @SerialName("id") public val id: String,
    @SerialName("label") public val label: String = "",
    @SerialName("created_at") public val createdAt: Double = 0.0,
    @SerialName("modified_at") public val modifiedAt: Double = 0.0,
    @SerialName("size") public val size: Long = 0,
    @SerialName("active") public val active: Boolean = false,
)

/**
 * 单个 Prompt 的响应。
 *
 * [content] 是生效内容（存在自定义覆盖时为覆盖内容）；[versionId] 只在读取某个版本的端点返回，
 * 其余端点缺省为 null。
 */
@Serializable
public data class PromptFileDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("language") public val language: String = "",
    @SerialName("filename") public val filename: String = "",
    @SerialName("content") public val content: String = "",
    @SerialName("customized") public val customized: Boolean = false,
    @SerialName("active_version_id") public val activeVersionId: String? = null,
    @SerialName("versions") public val versions: List<PromptVersionInfoDto> = emptyList(),
    @SerialName("validation") public val validation: PromptValidationDto = PromptValidationDto(),
    @SerialName("version_id") public val versionId: String? = null,
) : SuccessEnvelope

/** 某个 Prompt 的全部自定义版本（`GET /api/webui/config/prompts/{language}/{filename}/versions`）。 */
@Serializable
public data class PromptVersionListDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("language") public val language: String = "",
    @SerialName("filename") public val filename: String = "",
    @SerialName("active_version_id") public val activeVersionId: String? = null,
    @SerialName("versions") public val versions: List<PromptVersionInfoDto> = emptyList(),
) : SuccessEnvelope

/** Prompt 目录中的一个文件条目（`GET /api/webui/config/prompts` 的 `files` 元素）。 */
@Serializable
public data class PromptCatalogEntryDto(
    @SerialName("name") public val name: String = "",
    @SerialName("size") public val size: Long = 0,
    @SerialName("modified_at") public val modifiedAt: Double = 0.0,
    @SerialName("display_name") public val displayName: String = "",
    @SerialName("advanced") public val advanced: Boolean = false,
    @SerialName("description") public val description: String = "",
    @SerialName("customized") public val customized: Boolean = false,
    @SerialName("custom_version_count") public val customVersionCount: Int = 0,
    @SerialName("validation") public val validation: PromptValidationDto = PromptValidationDto(),
)

/** Prompt 文件与语言目录的总览（`GET /api/webui/config/prompts`）。 */
@Serializable
public data class PromptCatalogDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("languages") public val languages: List<String> = emptyList(),
    @SerialName("files") public val files: Map<String, List<PromptCatalogEntryDto>> = emptyMap(),
) : SuccessEnvelope

/**
 * 保存 Prompt 的请求体（`PUT /api/webui/config/prompts/{language}/{filename}`）。
 *
 * [versionId] 为空、[createVersion] 为 true 或传 `legacy-current` 时新建版本；[label] 为空串时
 * 由服务端生成名称。任何成功路径都会写生效覆盖文件并清 Prompt 缓存。
 */
@Serializable
public data class PromptSaveDto(
    @SerialName("content") public val content: String,
    @SerialName("version_id") public val versionId: String? = null,
    @SerialName("label") public val label: String = "",
    @SerialName("create_version") public val createVersion: Boolean = false,
)

/** 写入适配器配置的请求体（`POST /api/webui/config/adapter-config`）：只校验 TOML 语法，不校验语义。 */
@Serializable
public data class AdapterConfigWriteDto(
    @SerialName("path") public val path: String,
    @SerialName("content") public val content: String,
)

/**
 * 适配器配置路径偏好（`GET /api/webui/config/adapter-config/path`）。
 *
 * 三种形态：未设置或不在白名单内时 [path] 为 null；偏好指向的文件存在时给出 [lastModified]；
 * 文件不存在时 [lastModified] 为 null。[lastModified] 是 ISO 本地时间字符串，不是秒级时间戳。
 */
@Serializable
public data class AdapterConfigPathDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("path") public val path: String? = null,
    @SerialName("lastModified") public val lastModified: String? = null,
) : SuccessEnvelope

/** 保存适配器配置路径偏好的请求体；服务端不要求文件已存在。 */
@Serializable
public data class AdapterConfigPathWriteDto(
    @SerialName("path") public val path: String,
)

/** MCP 共享服务的状态快照（`GET /api/webui/mcp/status`，裸 dict）。 */
@Serializable
public data class McpStatusDto(
    @SerialName("initialized") public val initialized: Boolean = false,
    @SerialName("server_count") public val serverCount: Int = 0,
    @SerialName("tool_count") public val toolCount: Int = 0,
    @SerialName("servers") public val servers: List<McpServerStatusDto> = emptyList(),
)

/**
 * 一个 MCP 服务的状态。
 *
 * [McpStatusDto.serverCount] 只统计已连接的服务，失败的服务仍出现在列表里，因此
 * `serverCount` 可能小于 `servers` 的长度；单个服务是否可用以 [connected] 判定。
 */
@Serializable
public data class McpServerStatusDto(
    @SerialName("name") public val name: String = "",
    @SerialName("transport") public val transport: String = "",
    @SerialName("connected") public val connected: Boolean = false,
    @SerialName("protocol_version") public val protocolVersion: String = "",
    @SerialName("tool_count") public val toolCount: Int = 0,
    @SerialName("error") public val error: String = "",
)

/** 一次性连通性测试发现的工具（`POST /api/webui/mcp/test` 的 `tools` 元素）。 */
@Serializable
public data class McpToolDto(
    @SerialName("name") public val name: String = "",
    @SerialName("title") public val title: String = "",
    @SerialName("description") public val description: String = "",
    @SerialName("read_only") public val readOnly: Boolean? = null,
    @SerialName("destructive") public val destructive: Boolean? = null,
)

/**
 * MCP 连通性测试的结果（`POST /api/webui/mcp/test`）。
 *
 * 连接失败与超时同样是 200 且 [success] 为 false，原因在 [error]；服务端不返回 `message` 字段，
 * [message] 恒为 null。
 */
@Serializable
public data class McpTestResultDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("error") public val error: String = "",
    @SerialName("protocol_version") public val protocolVersion: String = "",
    @SerialName("tools") public val tools: List<McpToolDto> = emptyList(),
) : SuccessEnvelope

/** 远程认证配置（MCP 草稿的 `authorization` 子结构）；[bearerToken] 只在 `mode = "bearer"` 时非空。 */
@Serializable
public data class McpAuthorizationDto(
    @SerialName("mode") public val mode: String = DEFAULT_MCP_AUTHORIZATION_MODE,
    @SerialName("bearer_token") public val bearerToken: Secret? = null,
)

/**
 * 一次性连通性测试的草稿配置（`POST /api/webui/mcp/test` 的整个请求体）。
 *
 * `field_docs` 与 `suppress_any_warning` 是框架内部字段，客户端原样携带但不解释；
 * [env] 与 [headers] 是原样透传的字符串表，不保证其中不含凭证。
 */
@Serializable
public data class McpServerDraftDto(
    @SerialName("name") public val name: String = "",
    @SerialName("enabled") public val enabled: Boolean = true,
    @SerialName("transport") public val transport: String = DEFAULT_MCP_TRANSPORT,
    @SerialName("command") public val command: String = "",
    @SerialName("args") public val args: List<String> = emptyList(),
    @SerialName("env") public val env: Map<String, String> = emptyMap(),
    @SerialName("url") public val url: String = "",
    @SerialName("headers") public val headers: Map<String, String> = emptyMap(),
    @SerialName("http_timeout_seconds") public val httpTimeoutSeconds: Double = DEFAULT_MCP_HTTP_TIMEOUT_SECONDS,
    @SerialName("read_timeout_seconds") public val readTimeoutSeconds: Double = DEFAULT_MCP_READ_TIMEOUT_SECONDS,
    @SerialName("authorization") public val authorization: McpAuthorizationDto = McpAuthorizationDto(),
    @SerialName("field_docs") public val fieldDocs: JsonObject = JsonObject(emptyMap()),
    @SerialName("suppress_any_warning") public val suppressAnyWarning: Boolean = false,
)

/** MCP 草稿的默认传输方式（`transport` 的默认值）。 */
public const val DEFAULT_MCP_TRANSPORT: String = "stdio"

/** MCP 草稿的默认认证方式（`authorization.mode` 的默认值）。 */
public const val DEFAULT_MCP_AUTHORIZATION_MODE: String = "none"

/** MCP 草稿的默认 HTTP 超时秒数。 */
public const val DEFAULT_MCP_HTTP_TIMEOUT_SECONDS: Double = 30.0

/** MCP 草稿的默认读取超时秒数。 */
public const val DEFAULT_MCP_READ_TIMEOUT_SECONDS: Double = 300.0

private const val BOT_SECTION: String = "bot"
private const val PERSONALITY_SECTION: String = "personality"
private const val MEMORY_SECTION: String = "a_memorix"
private const val MEMORY_PLUGIN_SECTION: String = "plugin"
private const val ENABLED_KEY: String = "enabled"

@Serializable
private data class BotConfigEnvelope(
    val success: Boolean,
    val message: String? = null,
    val config: JsonObject,
)

/** [BotConfigDto] 的序列化器：只保留 `bot` 与 `personality` 两段，并提取只读功能结论。 */
internal object BotConfigDtoSerializer : KSerializer<BotConfigDto> {
    override val descriptor: SerialDescriptor = BotConfigEnvelope.serializer().descriptor

    override fun deserialize(decoder: Decoder): BotConfigDto {
        val envelope: BotConfigEnvelope = BotConfigEnvelope.serializer().deserialize(decoder)
        val kept: Map<String, JsonElement> =
            envelope.config.filterKeys { key -> key == BOT_SECTION || key == PERSONALITY_SECTION }
        return BotConfigDto(
            success = envelope.success,
            message = envelope.message,
            config = JsonObject(kept),
            featureStatus = parseFeatureStatus(envelope.config),
        )
    }

    override fun serialize(
        encoder: Encoder,
        value: BotConfigDto,
    ) {
        BotConfigEnvelope.serializer().serialize(
            encoder,
            BotConfigEnvelope(success = value.success, message = value.message, config = value.config),
        )
    }
}

/** 从原始配置树提取功能结论；字段缺失或不是布尔值时保持未知。 */
private fun parseFeatureStatus(config: JsonObject): BotFeatureStatus {
    val memory: JsonObject = config[MEMORY_SECTION] as? JsonObject ?: return BotFeatureStatus()
    val plugin: JsonObject = memory[MEMORY_PLUGIN_SECTION] as? JsonObject ?: return BotFeatureStatus()
    val enabled: Boolean? = (plugin[ENABLED_KEY] as? JsonPrimitive)?.booleanOrNull
    val state: FeatureSwitchState =
        when (enabled) {
            true -> FeatureSwitchState.Enabled
            false -> FeatureSwitchState.Disabled
            null -> FeatureSwitchState.Unknown
        }
    return BotFeatureStatus(memoryEnabled = state)
}

/** 解码一个必须存在的字符串键；缺失或类型不符按契约解析失败抛出。 */
internal fun JsonObject.requiredString(key: String): String {
    val element: JsonElement = this[key] ?: throw SerializationException("字段 $key 缺失")
    val primitive: JsonPrimitive = element as? JsonPrimitive ?: throw SerializationException("字段 $key 不是字符串")
    if (!primitive.isString) {
        throw SerializationException("字段 $key 不是字符串")
    }
    return primitive.content
}
