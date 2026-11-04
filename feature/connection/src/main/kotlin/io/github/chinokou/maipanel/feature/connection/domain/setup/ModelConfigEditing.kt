package io.github.chinokou.maipanel.feature.connection.domain.setup

import io.github.chinokou.maipanel.core.contract.config.ApiProviderEntry
import io.github.chinokou.maipanel.core.contract.config.ModelConfigDocument
import io.github.chinokou.maipanel.core.security.Secret
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** 提供商的鉴权配置；来自保存过的提供商配置的其余键。 */
internal data class ProviderAuth(
    val authType: String,
    val authHeaderName: String?,
    val authHeaderPrefix: String?,
    val authQueryName: String?,
)

/** 从提供商的其余键读取鉴权配置；没有时取服务端默认值。 */
internal fun providerAuthOf(provider: ApiProviderEntry): ProviderAuth =
    ProviderAuth(
        authType = provider.extras.stringOrNull(AUTH_TYPE) ?: DEFAULT_AUTH_TYPE,
        authHeaderName = provider.extras.stringOrNull(AUTH_HEADER_NAME),
        authHeaderPrefix = provider.extras.stringOrNull(AUTH_HEADER_PREFIX),
        authQueryName = provider.extras.stringOrNull(AUTH_QUERY_NAME),
    )

/**
 * 在读取的模型配置上应用向导的修改（docs/ARCHITECTURE.md §11.8 第 4 条）。
 *
 * 提供商按名称新增或更新（保留已有项的其余键），模型数组只新增或更新 planner 与 replyer 两项，
 * 任务分配写入 planner、replyer 与 utils；其余模型、任务与其他键原样保留。
 * 两个模型标识符相同时 planner 的模型名加 `-planner` 后缀，避免两个模型同名。
 */
internal fun applySetupEdits(
    base: ModelConfigDocument,
    providerName: String,
    baseUrl: String,
    clientType: String,
    apiKey: Secret?,
    plannerModel: String,
    replyerModel: String,
): ModelConfigDocument {
    val plannerName: String = if (plannerModel == replyerModel) "$plannerModel$PLANNER_SUFFIX" else plannerModel
    val replyerName: String = replyerModel
    val providers: List<ApiProviderEntry> =
        upsertProvider(base = base, name = providerName, baseUrl = baseUrl, clientType = clientType, apiKey = apiKey)
    var models: List<JsonElement> = base.rest[MODELS].arrayOrEmpty()
    models = upsertModel(models = models, name = plannerName, identifier = plannerModel, provider = providerName)
    models = upsertModel(models = models, name = replyerName, identifier = replyerModel, provider = providerName)
    val tasks: JsonObject =
        updateTasks(
            tasks = base.rest[MODEL_TASK_CONFIG].objectOrEmpty(),
            plannerName = plannerName,
            replyerName = replyerName,
        )
    return ModelConfigDocument(
        apiProviders = providers,
        rest = JsonObject(base.rest + (MODELS to JsonArray(models)) + (MODEL_TASK_CONFIG to tasks)),
    )
}

private fun upsertProvider(
    base: ModelConfigDocument,
    name: String,
    baseUrl: String,
    clientType: String,
    apiKey: Secret?,
): List<ApiProviderEntry> {
    val existing: ApiProviderEntry? = base.apiProviders.firstOrNull { provider -> provider.name == name }
    val updated: ApiProviderEntry =
        if (existing == null) {
            ApiProviderEntry(name = name, baseUrl = baseUrl, clientType = clientType, apiKey = apiKey)
        } else {
            existing.copy(
                baseUrl = baseUrl,
                clientType = clientType,
                apiKey = apiKey ?: existing.apiKey,
            )
        }
    return if (existing == null) {
        base.apiProviders + updated
    } else {
        base.apiProviders.map { provider -> if (provider.name == name) updated else provider }
    }
}

private fun upsertModel(
    models: List<JsonElement>,
    name: String,
    identifier: String,
    provider: String,
): List<JsonElement> {
    val existingIndex: Int = models.indexOfFirst { element -> element.modelName() == name }
    val existing: JsonObject = models.getOrNull(existingIndex)?.let { element -> element as? JsonObject } ?: JsonObject(emptyMap())
    val updated: JsonObject =
        JsonObject(
            existing +
                (MODEL_IDENTIFIER to JsonPrimitive(identifier)) +
                (NAME to JsonPrimitive(name)) +
                (API_PROVIDER to JsonPrimitive(provider)) +
                (MODEL_TYPE to JsonPrimitive(MODEL_TYPE_LLM)),
        )
    return if (existingIndex >= 0) {
        models.mapIndexed { index, element -> if (index == existingIndex) updated else element }
    } else {
        models + updated
    }
}

private fun updateTasks(
    tasks: JsonObject,
    plannerName: String,
    replyerName: String,
): JsonObject {
    val assignments: Map<String, String> =
        mapOf(
            TASK_PLANNER to plannerName,
            TASK_REPLYER to replyerName,
            TASK_UTILS to plannerName,
        )
    var updated: JsonObject = tasks
    assignments.forEach { (task, modelName) ->
        val taskConfig: JsonObject = updated[task].objectOrEmpty()
        updated =
            JsonObject(
                updated +
                    (
                        task to
                            JsonObject(taskConfig + (MODEL_LIST to JsonArray(listOf(JsonPrimitive(modelName)))))
                    ),
            )
    }
    return updated
}

/**
 * 提交的分区是否都已出现在重新读取的配置中（对象递归、数组与标量整体比较）。
 *
 * 服务端按对象递归合并写入，读取结果可能多出键；这里只要求提交的部分都在。
 */
internal fun containsSubmitted(
    actual: JsonElement,
    submitted: JsonElement,
): Boolean =
    when (submitted) {
        is JsonObject -> {
            val actualObject: JsonObject = actual as? JsonObject ?: return false
            submitted.all { (key, value) ->
                val actualValue: JsonElement = actualObject[key] ?: return@all false
                containsSubmitted(actual = actualValue, submitted = value)
            }
        }

        else -> {
            actual == submitted
        }
    }

/** 按名称取提供商的鉴权配置；不存在时为 null。 */
internal fun authOfProvider(
    document: ModelConfigDocument,
    name: String,
): ProviderAuth? = document.apiProviders.firstOrNull { provider -> provider.name == name }?.let(::providerAuthOf)

/** 按名称取提供商保存的密钥；不存在或没有密钥时为 null。 */
internal fun providerSecret(
    document: ModelConfigDocument,
    name: String,
): Secret? = document.apiProviders.firstOrNull { provider -> provider.name == name }?.apiKey

private fun JsonElement?.stringOrNull(key: String): String? =
    (this as? JsonObject)
        ?.get(key)
        ?.let { element -> element as? JsonPrimitive }
        ?.takeIf { primitive -> primitive.isString }
        ?.content

private fun JsonElement?.objectOrEmpty(): JsonObject = this as? JsonObject ?: JsonObject(emptyMap())

private fun JsonElement?.arrayOrEmpty(): List<JsonElement> = this as? JsonArray ?: emptyList()

private fun JsonElement.modelName(): String? = (this as? JsonObject)?.get(NAME)?.jsonPrimitive?.content

private const val AUTH_TYPE: String = "auth_type"
private const val AUTH_HEADER_NAME: String = "auth_header_name"
private const val AUTH_HEADER_PREFIX: String = "auth_header_prefix"
private const val AUTH_QUERY_NAME: String = "auth_query_name"
private const val DEFAULT_AUTH_TYPE: String = "bearer"
private const val MODELS: String = "models"
private const val MODEL_TASK_CONFIG: String = "model_task_config"
private const val MODEL_IDENTIFIER: String = "model_identifier"
private const val MODEL_TYPE: String = "model_type"
private const val MODEL_TYPE_LLM: String = "llm"
private const val NAME: String = "name"
private const val API_PROVIDER: String = "api_provider"
private const val MODEL_LIST: String = "model_list"
private const val TASK_PLANNER: String = "planner"
private const val TASK_REPLYER: String = "replyer"
private const val TASK_UTILS: String = "utils"
private const val PLANNER_SUFFIX: String = "-planner"
