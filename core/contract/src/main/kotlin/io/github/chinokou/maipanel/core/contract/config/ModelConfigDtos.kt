package io.github.chinokou.maipanel.core.contract.config

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

/** 模型条目的默认类型（`model_type` 的默认值）。 */
public const val DEFAULT_MODEL_TYPE: String = "llm"

private const val MODEL_NAME: String = "name"
private const val MODEL_IDENTIFIER: String = "model_identifier"
private const val MODEL_PROVIDER: String = "api_provider"
private const val MODEL_TYPE_KEY: String = "model_type"
private const val MODEL_VISUAL: String = "visual"
private const val MODEL_EXTRA_PARAMS: String = "extra_params"
private const val TASK_MODEL_LIST: String = "model_list"

/**
 * `model_config.toml` 的一个模型条目（`models` 数组元素）。
 *
 * [unknown] 保存客户端不认识的键，写回时原样保留；缺省字段在解析时取默认值。
 */
public data class ModelEntry(
    public val name: String = "",
    public val modelIdentifier: String = "",
    public val apiProvider: String = "",
    public val modelType: String = DEFAULT_MODEL_TYPE,
    public val visual: Boolean = false,
    public val extraParams: JsonObject = JsonObject(emptyMap()),
    public val unknown: JsonObject = JsonObject(emptyMap()),
)

/**
 * 模型条目的 JSON 编解码（宽容解析只发生在这一层）。
 *
 * 非对象元素按契约解析失败抛出；字符串字段类型不符时取默认值，`extra_params` 不是对象时取空对象。
 */
public object ModelEntryParser {
    /** 把 `models` 数组的一个元素解析成 [ModelEntry]。 */
    public fun parse(element: JsonElement): ModelEntry {
        val source: JsonObject = element as? JsonObject ?: throw SerializationException("models 的元素不是对象")
        return ModelEntry(
            name = source.stringOrEmpty(MODEL_NAME),
            modelIdentifier = source.stringOrEmpty(MODEL_IDENTIFIER),
            apiProvider = source.stringOrEmpty(MODEL_PROVIDER),
            modelType = source.stringOrDefault(MODEL_TYPE_KEY, DEFAULT_MODEL_TYPE),
            visual = source.booleanOrDefault(MODEL_VISUAL, false),
            extraParams = source[MODEL_EXTRA_PARAMS] as? JsonObject ?: JsonObject(emptyMap()),
            unknown = JsonObject(source - KNOWN_MODEL_KEYS),
        )
    }

    /** 把 [entry] 编码回模型条目对象。 */
    public fun encode(entry: ModelEntry): JsonObject =
        buildJsonObject {
            entry.unknown.forEach { (key, value) -> put(key, value) }
            put(MODEL_NAME, entry.name)
            put(MODEL_IDENTIFIER, entry.modelIdentifier)
            put(MODEL_PROVIDER, entry.apiProvider)
            put(MODEL_TYPE_KEY, entry.modelType)
            put(MODEL_VISUAL, entry.visual)
            put(MODEL_EXTRA_PARAMS, entry.extraParams)
        }
}

/**
 * `model_task_config` 中的一项任务分配。
 *
 * [unknown] 保存任务对象中客户端不认识的其余字段，写回时原样保留。
 */
public data class TaskAssignment(
    public val taskName: String,
    public val modelNames: List<String> = emptyList(),
    public val unknown: JsonObject = JsonObject(emptyMap()),
)

/** 任务分配的 JSON 编解码；`model_list` 缺失或不是数组时为空列表，非字符串元素被忽略。 */
public object TaskAssignmentParser {
    /** 把一个任务对象解析成 [TaskAssignment]。 */
    public fun parse(
        taskName: String,
        element: JsonElement,
    ): TaskAssignment {
        val source: JsonObject = element as? JsonObject ?: JsonObject(emptyMap())
        val modelNames: List<String> =
            (source[TASK_MODEL_LIST] as? JsonArray)
                .orEmpty()
                .mapNotNull { item ->
                    (item as? JsonPrimitive)?.takeIf { primitive -> primitive.isString }?.content
                }
        return TaskAssignment(
            taskName = taskName,
            modelNames = modelNames,
            unknown = JsonObject(source - TASK_MODEL_LIST),
        )
    }

    /** 把一个任务分配编码回任务对象。 */
    public fun encode(task: TaskAssignment): JsonObject =
        buildJsonObject {
            task.unknown.forEach { (key, value) -> put(key, value) }
            put(TASK_MODEL_LIST, JsonArray(task.modelNames.map { name -> JsonPrimitive(name) }))
        }
}

/** 文档中的模型条目，保持配置顺序；`models` 缺失或非数组时为空列表。 */
public fun ModelConfigDocument.modelEntriesTyped(): List<ModelEntry> =
    (rest[MODELS_SECTION] as? JsonArray).orEmpty().map { element -> ModelEntryParser.parse(element) }

/** 文档中的任务分配，保持配置顺序；`model_task_config` 缺失或非对象时为空列表。 */
public fun ModelConfigDocument.taskAssignmentsTyped(): List<TaskAssignment> {
    val tasks: JsonObject = rest[MODEL_TASK_CONFIG_SECTION] as? JsonObject ?: return emptyList()
    return tasks.map { (name, element) -> TaskAssignmentParser.parse(taskName = name, element = element) }
}

/** 用新的模型条目替换文档的 `models` 节。 */
public fun ModelConfigDocument.withModelEntries(entries: List<ModelEntry>): ModelConfigDocument =
    withSection(MODELS_SECTION, JsonArray(entries.map(ModelEntryParser::encode)))

/** 用新的任务分配替换文档的 `model_task_config` 节。 */
public fun ModelConfigDocument.withTaskAssignments(tasks: List<TaskAssignment>): ModelConfigDocument =
    ModelConfigDocument(
        apiProviders = apiProviders,
        rest =
            JsonObject(
                rest +
                    (
                        MODEL_TASK_CONFIG_SECTION to
                            JsonObject(
                                tasks.associate { task ->
                                    task.taskName to TaskAssignmentParser.encode(task)
                                },
                            )
                    ),
            ),
    )

/** 把任意顶层节替换为新值；保留其余顶层节。 */
public fun ModelConfigDocument.withSection(
    key: String,
    value: JsonElement,
): ModelConfigDocument = ModelConfigDocument(apiProviders = apiProviders, rest = JsonObject(rest + (key to value)))

/** 把提供商列表替换为新值；保留其余顶层节。 */
public fun ModelConfigDocument.withApiProviders(providers: List<ApiProviderEntry>): ModelConfigDocument =
    ModelConfigDocument(apiProviders = providers, rest = rest)

private val KNOWN_MODEL_KEYS: Set<String> =
    setOf(MODEL_NAME, MODEL_IDENTIFIER, MODEL_PROVIDER, MODEL_TYPE_KEY, MODEL_VISUAL, MODEL_EXTRA_PARAMS)

private fun JsonObject.stringOrEmpty(key: String): String = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()

private fun JsonObject.stringOrDefault(
    key: String,
    fallback: String,
): String = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: fallback

private fun JsonObject.booleanOrDefault(
    key: String,
    fallback: Boolean,
): Boolean = (this[key] as? JsonPrimitive)?.booleanOrNull ?: fallback

/** 解析一个可缺省的整数；缺失、不是数字或为 null 时取 [fallback]。 */
internal fun JsonObject.intOrDefault(
    key: String,
    fallback: Int,
): Int = (this[key] as? JsonPrimitive)?.takeUnless { it is JsonNull }?.intOrNull ?: fallback

/** 解析一个可缺省的浮点数；缺失、不是数字或为 null 时取 [fallback]。 */
internal fun JsonObject.doubleOrDefault(
    key: String,
    fallback: Double,
): Double = (this[key] as? JsonPrimitive)?.doubleOrNull ?: fallback
