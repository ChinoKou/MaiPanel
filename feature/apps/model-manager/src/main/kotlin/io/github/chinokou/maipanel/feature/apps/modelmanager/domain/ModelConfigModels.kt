package io.github.chinokou.maipanel.feature.apps.modelmanager.domain

import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.config.ApiProviderEntry
import io.github.chinokou.maipanel.core.contract.config.ModelConfigDocument
import io.github.chinokou.maipanel.core.contract.config.ModelEntry
import io.github.chinokou.maipanel.core.contract.config.ModelEntryParser
import io.github.chinokou.maipanel.core.contract.config.TaskAssignment
import io.github.chinokou.maipanel.core.contract.config.WebConfigDto
import io.github.chinokou.maipanel.core.contract.config.WebServiceConfig
import io.github.chinokou.maipanel.core.contract.config.modelEntriesTyped
import io.github.chinokou.maipanel.core.contract.config.parseApiProvider
import io.github.chinokou.maipanel.core.contract.config.taskAssignmentsTyped
import io.github.chinokou.maipanel.core.contract.config.webConfig
import io.github.chinokou.maipanel.core.contract.config.withApiProviders
import io.github.chinokou.maipanel.core.contract.config.withModelEntries
import io.github.chinokou.maipanel.core.contract.config.withSection
import io.github.chinokou.maipanel.core.contract.config.withTaskAssignments
import io.github.chinokou.maipanel.core.contract.config.withWebConfig
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import java.net.URI
import java.util.Locale

/** 提供商的列表摘要（UiState 只保存摘要，不含密钥）。 */
public data class ProviderSummary(
    public val name: String,
    public val modelCount: Int,
    public val clientType: String,
    public val baseUrl: String,
    public val hasApiKey: Boolean,
)

/** 模型的列表摘要；[assignedTasks] 是引用了该模型的任务名。 */
public data class ModelSummary(
    public val name: String,
    public val modelIdentifier: String,
    public val providerName: String,
    public val modelType: String,
    public val visual: Boolean,
    public val assignedTasks: List<String>,
    public val priceIn: Double? = null,
    public val priceOut: Double? = null,
)

/** 任务分工的一项；任务显示名由界面按名称映射文案。 */
public data class TaskSummary(
    public val name: String,
    public val modelNames: List<String>,
    public val selectionStrategy: String? = null,
    public val temperature: Double? = null,
    public val maxTokens: Int? = null,
    public val hardTimeout: Double? = null,
)

/** 联网服务的摘要；[hasApiKey] 只表示是否有值。 */
public data class WebServiceSummary(
    public val name: String,
    public val adapter: String,
    public val baseUrl: String,
    public val serverRef: String,
    public val timeoutSeconds: Double,
    public val searchDepth: String,
    public val extractDepth: String,
    public val category: String,
    public val hasApiKey: Boolean,
)

/** 模型配置的领域快照；由整份文档与 `web` 节一起生成。 */
public data class ModelConfigSnapshot(
    public val document: ModelConfigDocument,
    public val providers: List<ProviderSummary>,
    public val models: List<ModelSummary>,
    public val tasks: List<TaskSummary>,
    public val web: WebConfigDto,
    public val webServices: List<WebServiceSummary>,
)

/** 警告的类型。 */
public sealed interface ModelWarning {
    /** 任务引用了不存在的模型；可以一键清理。 */
    public data class InvalidModelReference(
        public val taskName: String,
        public val modelName: String,
    ) : ModelWarning

    /** 任务引用了不存在的联网服务；可以一键清理。 */
    public data class InvalidWebServiceReference(
        public val taskName: String,
        public val serviceName: String,
    ) : ModelWarning

    /** 任务没有配置模型，不会执行。 */
    public data class TaskWithoutModels(
        public val taskName: String,
    ) : ModelWarning

    /** 模型引用了不存在的提供商。 */
    public data class InvalidProviderReference(
        public val modelName: String,
        public val providerName: String,
    ) : ModelWarning
}

/** 写入被拒绝的原因。 */
public sealed interface ConfigViolation {
    /** 提供商名称为空。 */
    public data object EmptyProviderName : ConfigViolation

    /** 提供商名称为空或基础地址无法解析。 */
    public data object InvalidProviderInput : ConfigViolation

    /** 提供商名称与另一个提供商重复。 */
    public data class DuplicateProviderName(
        public val name: String,
    ) : ConfigViolation

    /** 提供商仍被模型引用。 */
    public data class ProviderInUse(
        public val name: String,
        public val modelNames: List<String>,
    ) : ConfigViolation

    /** 只剩一个提供商，不能删除。 */
    public data object LastProvider : ConfigViolation

    /** 模型名称为空。 */
    public data object EmptyModelName : ConfigViolation

    /** 模型名称与另一个模型重复。 */
    public data class DuplicateModelName(
        public val name: String,
    ) : ConfigViolation

    /** 模型仍被任务引用。 */
    public data class ModelInUse(
        public val name: String,
        public val taskNames: List<String>,
    ) : ConfigViolation

    /** 联网服务仍被 `web_search` 任务引用。 */
    public data class WebServiceInUse(
        public val name: String,
    ) : ConfigViolation

    /** 联网服务名称为空或与已有服务重复。 */
    public data class InvalidWebServiceName(
        public val name: String,
    ) : ConfigViolation

    /** 联网服务的预览字数不在允许范围内或不是整数。 */
    public data object InvalidWebPreviewChars : ConfigViolation

    /** `stepsearch_mcp` 服务缺少 MCP 连接名称。 */
    public data object InvalidWebServerRef : ConfigViolation

    /** HTTP 联网服务缺少 API Key；[fromProvider] 表示当前选中但无密钥的提供商。 */
    public data class InvalidWebApiKey(
        public val fromProvider: Boolean = false,
    ) : ConfigViolation

    /** 联网服务超时时间不在 `(0, 300]` 秒范围内。 */
    public data object InvalidWebTimeout : ConfigViolation

    /** 联网服务基础地址不是合法的 HTTP(S) 地址或带有不允许的组成部分。 */
    public data object InvalidWebBaseUrl : ConfigViolation

    /** 任务引用的模型已经不存在。 */
    public data class ModelReferenceMissing(
        public val taskName: String,
        public val modelName: String,
    ) : ConfigViolation
}

/** 领域写入的结果；[Updated] 携带写入后的文档。 */
public sealed interface ModelMutation {
    /** 写入后的文档。 */
    public data class Updated(
        public val document: ModelConfigDocument,
    ) : ModelMutation

    /** 写入被拒绝；[violation] 由界面映射为文案。 */
    public data class Rejected(
        public val violation: ConfigViolation,
    ) : ModelMutation
}

/** 提供商的编辑草稿；[apiKey] 为 null 表示保留原密钥。 */
public data class ProviderDraft(
    public val name: String,
    public val baseUrl: String,
    public val clientType: String,
    public val apiKey: Secret?,
    public val extras: JsonObject = JsonObject(emptyMap()),
)

/** 联网服务的编辑草稿；[apiKey] 为 null 表示保留原密钥。 */
public data class WebServiceDraft(
    public val name: String,
    public val adapter: String,
    public val baseUrl: String,
    public val serverRef: String,
    public val timeoutSeconds: Double,
    public val searchDepth: String,
    public val extractDepth: String,
    public val category: String,
    public val apiKey: Secret?,
)

/** 从文档生成领域快照。 */
public fun snapshotOf(
    document: ModelConfigDocument,
    web: WebConfigDto = document.webConfigOrDefault(),
): ModelConfigSnapshot {
    val models: List<ModelEntry> = document.modelEntriesTyped()
    val tasks: List<TaskAssignment> = document.taskAssignmentsTyped()
    val providers: List<ProviderSummary> =
        document.apiProviders.map { provider ->
            ProviderSummary(
                name = provider.name,
                modelCount = models.count { model -> model.apiProvider == provider.name },
                clientType = provider.clientType,
                baseUrl = provider.baseUrl,
                hasApiKey = provider.apiKey != null,
            )
        }
    val summaries: List<ModelSummary> =
        models.map { model ->
            ModelSummary(
                name = model.name,
                modelIdentifier = model.modelIdentifier,
                providerName = model.apiProvider,
                modelType = model.modelType,
                visual = model.visual,
                assignedTasks =
                    tasks
                        .filter { task -> task.taskName != WEB_SEARCH_TASK && model.name in task.modelNames }
                        .map { task -> task.taskName },
                priceIn = (model.unknown[MODEL_PRICE_IN_KEY] as? JsonPrimitive)?.doubleOrNull,
                priceOut = (model.unknown[MODEL_PRICE_OUT_KEY] as? JsonPrimitive)?.doubleOrNull,
            )
        }
    val taskSummaries: List<TaskSummary> =
        tasks
            .mapIndexed { originalIndex, task -> originalIndex to task }
            .sortedBy { (originalIndex, task) ->
                val orderIndex: Int = TASK_DISPLAY_ORDER.indexOf(task.taskName)
                if (orderIndex >= 0) orderIndex else TASK_DISPLAY_ORDER.size + originalIndex
            }.map { (_, task) ->
                TaskSummary(
                    name = task.taskName,
                    modelNames = task.modelNames,
                    selectionStrategy =
                        (task.unknown[TASK_SELECTION_STRATEGY_KEY] as? JsonPrimitive)
                            ?.takeIf { primitive -> primitive.isString }
                            ?.content,
                    temperature = (task.unknown[TASK_TEMPERATURE_KEY] as? JsonPrimitive)?.doubleOrNull,
                    maxTokens = (task.unknown[TASK_MAX_TOKENS_KEY] as? JsonPrimitive)?.intOrNull,
                    hardTimeout = (task.unknown[TASK_HARD_TIMEOUT_KEY] as? JsonPrimitive)?.doubleOrNull,
                )
            }
    val services: List<WebServiceSummary> =
        web.services.map { (name, service) ->
            WebServiceSummary(
                name = name,
                adapter = service.adapter,
                baseUrl = service.baseUrl,
                serverRef = service.serverRef,
                timeoutSeconds = service.timeoutSeconds,
                searchDepth = service.searchDepth,
                extractDepth = service.extractDepth,
                category = service.category,
                hasApiKey = service.apiKey != null,
            )
        }
    return ModelConfigSnapshot(
        document = document,
        providers = providers,
        models = summaries,
        tasks = taskSummaries,
        web = web,
        webServices = services,
    )
}

/** 计算页面顶部的警告；顺序固定为无效模型引用、无效联网服务、未配置模型、无效提供商。 */
public fun modelWarnings(snapshot: ModelConfigSnapshot): List<ModelWarning> {
    val modelNames: Set<String> = snapshot.models.map { model -> model.name }.toSet()
    val providerNames: Set<String> = snapshot.providers.map { provider -> provider.name }.toSet()
    val serviceNames: Set<String> = snapshot.web.services.keys
    return buildList {
        snapshot.tasks.forEach { task ->
            if (task.name == WEB_SEARCH_TASK) {
                task.modelNames.filterNot { name -> name in serviceNames }.forEach { name ->
                    add(ModelWarning.InvalidWebServiceReference(taskName = task.name, serviceName = name))
                }
            } else {
                task.modelNames.filterNot { name -> name in modelNames }.forEach { name ->
                    add(ModelWarning.InvalidModelReference(taskName = task.name, modelName = name))
                }
                if (task.modelNames.isEmpty()) {
                    add(ModelWarning.TaskWithoutModels(taskName = task.name))
                }
            }
        }
        snapshot.models.filter { model -> model.providerName !in providerNames }.forEach { model ->
            add(ModelWarning.InvalidProviderReference(modelName = model.name, providerName = model.providerName))
        }
    }
}

/** 一键清理：从任务里移除无效的模型与联网服务引用。 */
public fun ModelConfigDocument.withoutInvalidReferences(snapshot: ModelConfigSnapshot): ModelConfigDocument {
    val modelNames: Set<String> = snapshot.models.map { model -> model.name }.toSet()
    val serviceNames: Set<String> = snapshot.web.services.keys
    val cleaned: List<TaskAssignment> =
        taskAssignmentsTyped().map { task ->
            val allowed: Set<String> = if (task.taskName == WEB_SEARCH_TASK) serviceNames else modelNames
            task.copy(modelNames = task.modelNames.filter { name -> name in allowed })
        }
    return withTaskAssignments(cleaned)
}

/**
 * 新增或更新提供商。
 *
 * 名称必须唯一；改名时同一份文档中引用该提供商的模型一并改到新名称。空密钥保留原值。
 */
public fun ModelConfigDocument.addOrUpdateProvider(
    originalName: String?,
    draft: ProviderDraft,
): ModelMutation {
    val name: String = draft.name.trim()
    if (name.isEmpty()) {
        return ModelMutation.Rejected(ConfigViolation.EmptyProviderName)
    }
    val duplicate: Boolean =
        apiProviders.any { provider -> provider.name == name && provider.name != originalName }
    if (duplicate) {
        return ModelMutation.Rejected(ConfigViolation.DuplicateProviderName(name))
    }
    val previous: ApiProviderEntry? = originalName?.let { oldName -> apiProviders.firstOrNull { provider -> provider.name == oldName } }
    val entry: ApiProviderEntry =
        ApiProviderEntry(
            name = name,
            baseUrl = draft.baseUrl.trim(),
            clientType = draft.clientType,
            apiKey = draft.apiKey ?: previous?.apiKey,
            extras = draft.extras,
        )
    val providers: List<ApiProviderEntry> =
        if (previous == null) {
            apiProviders + entry
        } else {
            apiProviders.map { provider -> if (provider.name == previous.name) entry else provider }
        }
    val models: List<ModelEntry> =
        modelEntriesTyped().map { model ->
            if (previous != null && model.apiProvider == previous.name) model.copy(apiProvider = name) else model
        }
    return ModelMutation.Updated(withApiProviders(providers).withModelEntries(models))
}

/** 删除提供商；被模型引用或只剩一个时拒绝。 */
public fun ModelConfigDocument.deleteProvider(name: String): ModelMutation {
    if (apiProviders.size <= 1) {
        return ModelMutation.Rejected(ConfigViolation.LastProvider)
    }
    val referencing: List<String> =
        modelEntriesTyped().filter { model -> model.apiProvider == name }.map { model -> model.name }
    if (referencing.isNotEmpty()) {
        return ModelMutation.Rejected(ConfigViolation.ProviderInUse(name = name, modelNames = referencing))
    }
    return ModelMutation.Updated(withApiProviders(apiProviders.filterNot { provider -> provider.name == name }))
}

/**
 * 删除提供商，并级联移除其下全部模型及各任务模型列表中的对应引用。
 *
 * 仅返回更新后的内存文档，保留任务其余模型顺序与运行参数；`web_search` 的联网引用不受影响。
 */
public fun ModelConfigDocument.deleteProviderCascade(name: String): ModelMutation {
    val removedModelNames: Set<String> =
        modelEntriesTyped()
            .asSequence()
            .filter { model -> model.apiProvider == name }
            .map { model -> model.name }
            .toSet()
    val remainingProviders: List<ApiProviderEntry> =
        apiProviders.filterNot { provider -> provider.name == name }
    val remainingModels: List<ModelEntry> =
        modelEntriesTyped().filterNot { model -> model.apiProvider == name }
    val updatedTasks: List<TaskAssignment> =
        if (removedModelNames.isEmpty()) {
            taskAssignmentsTyped()
        } else {
            taskAssignmentsTyped().map { task ->
                if (task.taskName == WEB_SEARCH_TASK) {
                    task
                } else {
                    task.copy(modelNames = task.modelNames.filterNot { modelName -> modelName in removedModelNames })
                }
            }
        }
    return ModelMutation.Updated(
        withApiProviders(remainingProviders)
            .withModelEntries(remainingModels)
            .withTaskAssignments(updatedTasks),
    )
}

/** 新增或更新模型；名称必须唯一，改名时任务引用一并更新。 */
public fun ModelConfigDocument.addOrUpdateModel(
    originalName: String?,
    model: ModelEntry,
): ModelMutation {
    val name: String = model.name.trim()
    if (name.isEmpty()) {
        return ModelMutation.Rejected(ConfigViolation.EmptyModelName)
    }
    val duplicate: Boolean =
        modelEntriesTyped().any { existing -> existing.name == name && existing.name != originalName }
    if (duplicate) {
        return ModelMutation.Rejected(ConfigViolation.DuplicateModelName(name))
    }
    val normalized: ModelEntry = model.copy(name = name)
    val entries: List<ModelEntry> = modelEntriesTyped()
    val updatedModels: List<ModelEntry> =
        if (originalName == null || entries.none { existing -> existing.name == originalName }) {
            entries + normalized
        } else {
            entries.map { existing -> if (existing.name == originalName) normalized else existing }
        }
    val tasks: List<TaskAssignment> =
        taskAssignmentsTyped().map { task ->
            if (originalName != null && originalName in task.modelNames) {
                task.copy(modelNames = task.modelNames.map { referenced -> if (referenced == originalName) name else referenced })
            } else {
                task
            }
        }
    return ModelMutation.Updated(withModelEntries(updatedModels).withTaskAssignments(tasks))
}

/** 删除模型；仍被任务引用时拒绝。 */
public fun ModelConfigDocument.deleteModel(name: String): ModelMutation {
    val referencing: List<String> =
        taskAssignmentsTyped()
            .filter { task -> task.taskName != WEB_SEARCH_TASK && name in task.modelNames }
            .map { task -> task.taskName }
    if (referencing.isNotEmpty()) {
        return ModelMutation.Rejected(ConfigViolation.ModelInUse(name = name, taskNames = referencing))
    }
    return ModelMutation.Updated(withModelEntries(modelEntriesTyped().filterNot { model -> model.name == name }))
}

/** 用新的模型名列表替换一个任务的分配，保留任务对象的其余字段。 */
public fun ModelConfigDocument.withTaskModels(
    taskName: String,
    modelNames: List<String>,
): ModelConfigDocument =
    withTaskAssignment(
        taskName = taskName,
        modelNames = modelNames,
        updateTaskParams = false,
    )

/** 用新的模型名列表与可选运行参数更新一个任务的分配，并校验目标模型或联网服务是否存在。 */
public fun ModelConfigDocument.assignTask(
    taskName: String,
    modelNames: List<String>,
    selectionStrategy: String? = null,
    temperature: Double? = null,
    maxTokens: Int? = null,
    hardTimeout: Double? = null,
    updateTaskParams: Boolean = true,
): ModelMutation {
    val known: Set<String> =
        if (taskName == WEB_SEARCH_TASK) {
            webConfigOrDefault().services.keys
        } else {
            modelEntriesTyped().map { model -> model.name }.toSet()
        }
    val missing: String? = modelNames.firstOrNull { name -> name !in known }
    return if (missing != null) {
        ModelMutation.Rejected(
            ConfigViolation.ModelReferenceMissing(taskName = taskName, modelName = missing),
        )
    } else {
        ModelMutation.Updated(
            withTaskAssignment(
                taskName = taskName,
                modelNames = modelNames,
                selectionStrategy = selectionStrategy,
                temperature = temperature,
                maxTokens = maxTokens,
                hardTimeout = hardTimeout,
                updateTaskParams = updateTaskParams,
            ),
        )
    }
}

/** 用新的模型名列表与可选运行参数更新一个任务的分配，并保留其余未建模字段。 */
public fun ModelConfigDocument.withTaskAssignment(
    taskName: String,
    modelNames: List<String>,
    selectionStrategy: String? = null,
    temperature: Double? = null,
    maxTokens: Int? = null,
    hardTimeout: Double? = null,
    updateTaskParams: Boolean = true,
): ModelConfigDocument {
    val tasks: List<TaskAssignment> =
        taskAssignmentsTyped().map { task ->
            if (task.taskName != taskName) {
                task
            } else if (!updateTaskParams) {
                task.copy(modelNames = modelNames)
            } else {
                val updatedUnknown: JsonObject =
                    buildJsonObject {
                        task.unknown.forEach { (key, value) ->
                            if (key !in KNOWN_TASK_PARAM_KEYS) {
                                put(key, value)
                            }
                        }
                        selectionStrategy?.takeIf { it.isNotBlank() }?.let { put(TASK_SELECTION_STRATEGY_KEY, it) }
                        temperature?.let { put(TASK_TEMPERATURE_KEY, it) }
                        maxTokens?.let { put(TASK_MAX_TOKENS_KEY, it) }
                        hardTimeout?.let { put(TASK_HARD_TIMEOUT_KEY, jsonNumberPrimitive(it)) }
                    }
                task.copy(modelNames = modelNames, unknown = updatedUnknown)
            }
        }
    return withTaskAssignments(tasks)
}

/**
 * 新增或更新联网服务。
 *
 * 名称不能为空且必须唯一；被 `web_search` 引用的服务不能改名。按适配器校验必填项、超时范围与地址格式，
 * 并在写入前按协议清理不相关字段。
 */
public fun ModelConfigDocument.addOrUpdateWebService(
    originalName: String?,
    draft: WebServiceDraft,
): ModelMutation {
    val web: WebConfigDto = webConfigOrDefault()
    val name: String = draft.name.trim()
    if (name.isEmpty()) {
        return ModelMutation.Rejected(ConfigViolation.InvalidWebServiceName(name))
    }
    val nameTaken: Boolean = web.services.containsKey(name) && name != originalName
    if (nameTaken) {
        return ModelMutation.Rejected(ConfigViolation.InvalidWebServiceName(name))
    }
    if (originalName != null && originalName != name && webServiceReferenced(originalName)) {
        return ModelMutation.Rejected(ConfigViolation.WebServiceInUse(originalName))
    }
    if (!draft.timeoutSeconds.isFinite() ||
        draft.timeoutSeconds <= MIN_WEB_TIMEOUT_SECONDS ||
        draft.timeoutSeconds > MAX_WEB_TIMEOUT_SECONDS
    ) {
        return ModelMutation.Rejected(ConfigViolation.InvalidWebTimeout)
    }
    val service: WebServiceConfig =
        if (draft.adapter == WEB_ADAPTER_STEPSEARCH_MCP) {
            val serverRef: String = draft.serverRef.trim()
            if (serverRef.isEmpty()) {
                return ModelMutation.Rejected(ConfigViolation.InvalidWebServerRef)
            }
            WebServiceConfig(
                adapter = WEB_ADAPTER_STEPSEARCH_MCP,
                apiKey = null,
                baseUrl = "",
                serverRef = serverRef,
                timeoutSeconds = draft.timeoutSeconds,
                searchDepth = DEFAULT_WEB_SEARCH_DEPTH,
                extractDepth = DEFAULT_WEB_EXTRACT_DEPTH,
                category = draft.category,
            )
        } else {
            val previousHttpKey: Secret? =
                originalName
                    ?.let { previous -> web.services[previous] }
                    ?.takeIf { existing -> existing.adapter != WEB_ADAPTER_STEPSEARCH_MCP }
                    ?.apiKey
            val resolvedKey: Secret =
                draft.apiKey ?: previousHttpKey
                    ?: return ModelMutation.Rejected(ConfigViolation.InvalidWebApiKey())
            val trimmedUrl: String = draft.baseUrl.trim()
            if (!isValidWebBaseUrl(trimmedUrl)) {
                return ModelMutation.Rejected(ConfigViolation.InvalidWebBaseUrl)
            }
            val isTavily: Boolean = draft.adapter == WEB_ADAPTER_TAVILY
            WebServiceConfig(
                adapter = draft.adapter,
                apiKey = resolvedKey,
                baseUrl = trimmedUrl,
                serverRef = "",
                timeoutSeconds = draft.timeoutSeconds,
                searchDepth = if (isTavily) draft.searchDepth.ifBlank { DEFAULT_WEB_SEARCH_DEPTH } else DEFAULT_WEB_SEARCH_DEPTH,
                extractDepth = if (isTavily) draft.extractDepth.ifBlank { DEFAULT_WEB_EXTRACT_DEPTH } else DEFAULT_WEB_EXTRACT_DEPTH,
                category = "",
            )
        }
    val updatedServices: Map<String, WebServiceConfig> =
        buildMap {
            web.services.forEach { (serviceName, existing) ->
                if (serviceName != originalName) {
                    put(serviceName, existing)
                }
            }
            put(name, service)
        }
    var document: ModelConfigDocument = withWebConfig(web.copy(services = updatedServices))
    if (originalName != null && originalName != name) {
        val renamed: List<String> =
            taskAssignmentsTyped()
                .firstOrNull { task -> task.taskName == WEB_SEARCH_TASK }
                ?.modelNames
                .orEmpty()
                .map { referenced -> if (referenced == originalName) name else referenced }
        document = document.withTaskModels(WEB_SEARCH_TASK, renamed)
    }
    return ModelMutation.Updated(document)
}

/** 删除联网服务；仍被 `web_search` 引用时拒绝。 */
public fun ModelConfigDocument.deleteWebService(name: String): ModelMutation {
    if (webServiceReferenced(name)) {
        return ModelMutation.Rejected(ConfigViolation.WebServiceInUse(name))
    }
    val web: WebConfigDto = webConfigOrDefault()
    if (name !in web.services) {
        return ModelMutation.Rejected(ConfigViolation.InvalidWebServiceName(name))
    }
    return ModelMutation.Updated(withWebConfig(web.copy(services = web.services - name)))
}

/** 联网服务是否被 `web_search` 任务引用。 */
public fun ModelConfigDocument.webServiceReferenced(name: String): Boolean =
    taskAssignmentsTyped().any { task -> task.taskName == WEB_SEARCH_TASK && name in task.modelNames }

/** 把 `web` 节写进文档。 */
public fun ModelConfigDocument.withWeb(web: WebConfigDto): ModelConfigDocument = withWebConfig(web)

/** 文档的 `web` 节；缺失时取默认值。 */
public fun ModelConfigDocument.webConfigOrDefault(): WebConfigDto = webConfig() ?: WebConfigDto()

/** 从表单提交的提供商对象生成编辑草稿；保留未识别的键。 */
public fun providerDraftOf(
    submitted: JsonObject,
    apiKey: Secret?,
): ProviderDraft {
    val entry: ApiProviderEntry = parseApiProvider(submitted)
    return ProviderDraft(
        name = entry.name,
        baseUrl = entry.baseUrl,
        clientType = entry.clientType,
        apiKey = apiKey ?: entry.apiKey,
        extras = entry.extras,
    )
}

/** 从表单提交的模型对象生成条目。 */
public fun modelEntryOf(submitted: JsonObject): ModelEntry = ModelEntryParser.parse(submitted)

/** 从表单提交的联网服务对象生成草稿；[apiKey] 为空时保留原值。 */
public fun webServiceDraftOf(
    name: String,
    submitted: JsonObject,
    apiKey: Secret?,
): WebServiceDraft {
    fun text(key: String): String = (submitted[key] as? JsonPrimitive)?.takeIf { value -> value.isString }?.content.orEmpty()

    fun number(
        key: String,
        fallback: Double,
    ): Double = (submitted[key] as? JsonPrimitive)?.content?.toDoubleOrNull() ?: fallback
    return WebServiceDraft(
        name = name,
        adapter = text("adapter").ifEmpty { DEFAULT_WEB_ADAPTER },
        baseUrl = text("base_url"),
        serverRef = text("server_ref"),
        timeoutSeconds = number("timeout", DEFAULT_WEB_TIMEOUT_SECONDS),
        searchDepth = text("search_depth").ifEmpty { DEFAULT_WEB_SEARCH_DEPTH },
        extractDepth = text("extract_depth").ifEmpty { DEFAULT_WEB_EXTRACT_DEPTH },
        category = text("category"),
        apiKey = apiKey,
    )
}

/** 联网服务的表单基线对象。 */
public fun WebServiceConfig.toFormObject(): JsonObject =
    buildJsonObject {
        put("adapter", adapter)
        put("base_url", baseUrl)
        put("server_ref", serverRef)
        put("timeout", timeoutSeconds)
        put("search_depth", searchDepth)
        put("extract_depth", extractDepth)
        put("category", category)
    }

/** `web_search` 任务的名称。 */
public const val WEB_SEARCH_TASK: String = "web_search"

/** 联网服务商标识常量。 */
internal const val WEB_ADAPTER_DEEPSEEK: String = "deepseek"
internal const val WEB_ADAPTER_TAVILY: String = "tavily"
internal const val WEB_ADAPTER_STEPSEARCH_MCP: String = "stepsearch_mcp"
internal const val WEB_ADAPTER_ANYSEARCH: String = "anysearch"
internal const val WEB_ADAPTER_EXA: String = "exa"
internal const val WEB_ADAPTER_FIRECRAWL: String = "firecrawl"

/** 联网服务与全局预览上限的允许范围。 */
internal const val MIN_WEB_PREVIEW_CHARS: Int = 500
internal const val MAX_WEB_PREVIEW_CHARS: Int = 12_000
internal const val MIN_WEB_TIMEOUT_SECONDS: Double = 0.0
internal const val MAX_WEB_TIMEOUT_SECONDS: Double = 300.0

/** DeepSeek 联网服务连接来源标识。 */
internal const val WEB_CONNECTION_CUSTOM: String = "custom"
internal const val WEB_CONNECTION_PROVIDER_PREFIX: String = "provider:"

/** 返回 HTTP 联网服务商对应的官方 API 默认地址。 */
internal fun webAdapterOfficialBaseUrl(adapter: String): String =
    when (adapter) {
        WEB_ADAPTER_DEEPSEEK -> "https://api.deepseek.com"
        WEB_ADAPTER_TAVILY -> "https://api.tavily.com"
        WEB_ADAPTER_ANYSEARCH -> "https://api.anysearch.com"
        WEB_ADAPTER_EXA -> "https://api.exa.ai"
        WEB_ADAPTER_FIRECRAWL -> "https://api.firecrawl.dev"
        else -> ""
    }

/** 归一化 DeepSeek 接口地址用于匹配已有提供商。 */
internal fun normalizeDeepSeekWebUrl(value: String): String =
    value
        .trim()
        .ifEmpty { webAdapterOfficialBaseUrl(WEB_ADAPTER_DEEPSEEK) }
        .trimEnd('/')
        .removeSuffix("/v1")

/** 判断给定模型提供商是否属于 DeepSeek，可用于联网搜索一键复用连接配置。 */
internal fun isDeepSeekWebProvider(
    provider: ApiProviderEntry,
    models: List<ModelEntry>,
): Boolean {
    if (DEEPSEEK_PROVIDER_NAME_REGEX.containsMatchIn(provider.name)) {
        return true
    }
    if (
        models.any { model ->
            model.apiProvider == provider.name &&
                model.modelIdentifier.contains(WEB_ADAPTER_DEEPSEEK, ignoreCase = true)
        }
    ) {
        return true
    }
    val host: String =
        runCatching { URI(provider.baseUrl.trim()).host?.lowercase(Locale.ROOT).orEmpty() }
            .getOrDefault("")
    return host == "deepseek.com" || host.endsWith(".deepseek.com")
}

/** 检查联网服务可选自定义 API 地址是否为合法且无凭证/查询/片段的 HTTP(S) URL。 */
internal fun isValidWebBaseUrl(rawUrl: String): Boolean {
    val trimmed: String = rawUrl.trim()
    if (trimmed.isEmpty()) {
        return true
    }
    return runCatching {
        val uri = URI(trimmed)
        val scheme: String = uri.scheme?.lowercase(Locale.ROOT).orEmpty()
        val host: String = uri.host.orEmpty()
        (scheme == "http" || scheme == "https") &&
            host.isNotBlank() &&
            uri.rawUserInfo == null &&
            uri.rawQuery == null &&
            uri.rawFragment == null
    }.getOrDefault(false)
}

private val DEEPSEEK_PROVIDER_NAME_REGEX: Regex =
    Regex("deepseek|(?:^|[\\s_-])ds(?:\\d|$|[\\s_-])", RegexOption.IGNORE_CASE)

private const val DEFAULT_WEB_ADAPTER: String = WEB_ADAPTER_DEEPSEEK
private const val DEFAULT_WEB_TIMEOUT_SECONDS: Double = 60.0
private const val DEFAULT_WEB_SEARCH_DEPTH: String = "basic"
private const val DEFAULT_WEB_EXTRACT_DEPTH: String = "basic"
private const val MODEL_PRICE_IN_KEY: String = "price_in"
private const val MODEL_PRICE_OUT_KEY: String = "price_out"
private const val TASK_SELECTION_STRATEGY_KEY: String = "selection_strategy"
private const val TASK_TEMPERATURE_KEY: String = "temperature"
private const val TASK_MAX_TOKENS_KEY: String = "max_tokens"
private const val TASK_HARD_TIMEOUT_KEY: String = "hard_timeout"

private val KNOWN_TASK_PARAM_KEYS: Set<String> =
    setOf(
        TASK_SELECTION_STRATEGY_KEY,
        TASK_TEMPERATURE_KEY,
        TASK_MAX_TOKENS_KEY,
        TASK_HARD_TIMEOUT_KEY,
    )

private fun jsonNumberPrimitive(value: Double): JsonPrimitive =
    if (value % 1.0 == 0.0 && value >= Long.MIN_VALUE.toDouble() && value <= Long.MAX_VALUE.toDouble()) {
        JsonPrimitive(value.toLong())
    } else {
        JsonPrimitive(value)
    }

private val TASK_DISPLAY_ORDER: List<String> =
    listOf(
        "replyer",
        "planner",
        "memory",
        "utils",
        "learner",
        "fast_model",
        "emoji",
        "vlm",
        "voice",
        "embedding",
        "image_embedding",
        WEB_SEARCH_TASK,
        "a_memorix",
        "utils_small",
        "tool_use",
        "drawing",
        "proactive",
    )
