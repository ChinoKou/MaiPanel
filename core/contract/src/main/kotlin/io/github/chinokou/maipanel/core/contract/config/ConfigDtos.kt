package io.github.chinokou.maipanel.core.contract.config

import io.github.chinokou.maipanel.core.contract.envelope.SuccessEnvelope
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
 * 服务端自研的表单 schema（docs/ARCHITECTURE.md §11.8；契约快照 `config.md` §0）。
 *
 * 它不是 JSON Schema；[fields] 只描述当前层，子配置递归在 [nested]。
 */
@Serializable
public data class ConfigSchemaDto(
    @SerialName("className") public val className: String? = null,
    @SerialName("classDoc") public val classDoc: String? = null,
    @SerialName("fields") public val fields: List<FieldSchemaDto> = emptyList(),
    @SerialName("nested") public val nested: Map<String, ConfigSchemaDto> = emptyMap(),
    @SerialName("uiLabel") public val uiLabel: String? = null,
    @SerialName("uiAdvanced") public val uiAdvanced: Boolean = false,
    @SerialName("uiOrder") public val uiOrder: Int? = null,
)

/** schema 中的一个字段（契约快照 `config.md` §0 的 FieldSchema）。 */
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

/** 数组字段的元素类型（契约快照的 `items: { "type": <string> }`）。 */
@Serializable
public data class FieldItemsDto(
    @SerialName("type") public val type: String? = null,
)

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
