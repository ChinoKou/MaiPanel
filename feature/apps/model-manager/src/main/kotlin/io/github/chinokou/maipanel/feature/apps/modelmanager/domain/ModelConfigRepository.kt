package io.github.chinokou.maipanel.feature.apps.modelmanager.domain

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.map
import io.github.chinokou.maipanel.core.contract.config.ConfigApi
import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.contract.config.ModelConfigDocument
import io.github.chinokou.maipanel.core.contract.config.ModelConfigVersionActivateDto
import io.github.chinokou.maipanel.core.contract.config.ModelConfigVersionCreateDto
import io.github.chinokou.maipanel.core.contract.config.ModelConfigVersionDto
import io.github.chinokou.maipanel.core.contract.config.ModelConfigVersionRenameDto
import io.github.chinokou.maipanel.core.contract.config.ModelEntry
import io.github.chinokou.maipanel.core.contract.config.WEB_SECTION
import io.github.chinokou.maipanel.core.contract.config.WebConfigDto
import io.github.chinokou.maipanel.core.contract.config.encode
import io.github.chinokou.maipanel.core.contract.config.modelEntriesTyped
import io.github.chinokou.maipanel.core.contract.models.ModelsApi
import io.github.chinokou.maipanel.core.contract.models.TestModelRequestDto
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.SessionController
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import javax.inject.Inject

/** 主配置 `mcp` 节中与联网服务关联的启用开关及连接名列表。 */
internal data class McpBotSummary(
    val enabled: Boolean,
    val serverNames: List<String>,
)

/** 模型配置写入的结果：成功携带写入后的文档，拒绝携带原因，失败携带网络错误。 */
internal sealed interface ModelMutationOutcome {
    /** 写入并重新读取成功。 */
    data class Updated(
        val document: ModelConfigDocument,
    ) : ModelMutationOutcome

    /** 领域规则拒绝写入；没有发出请求。 */
    data class Rejected(
        val violation: ConfigViolation,
    ) : ModelMutationOutcome

    /** 请求或读取失败。 */
    data class Failed(
        val error: ApiError,
    ) : ModelMutationOutcome
}

/** 模型配置整份草稿提交的结果。 */
internal sealed interface ModelDraftSaveOutcome {
    /** 全部修改写入并重新读取成功。 */
    data class Saved(
        val document: ModelConfigDocument,
    ) : ModelDraftSaveOutcome

    /** 整份文档已写入，但 `web` 分节写入失败；携带已写入的文档供更新非 `web` 基线。 */
    data class PartialWebFailed(
        val savedModelDocument: ModelConfigDocument,
        val error: ApiError,
    ) : ModelDraftSaveOutcome

    /** 写入或读取失败。 */
    data class Failed(
        val error: ApiError,
    ) : ModelDraftSaveOutcome
}

/**
 * 模型配置的领域入口（docs/ARCHITECTURE.md §7.1 的配置与模型两行）。
 *
 * 提供商、模型与任务分配走整份 `updateModelConfig`，一次请求同时更新三张表；联网服务走
 * `updateModelSection("web", ...)`，因为该节需要整体替换才能删除或改名服务。两类写入都在
 * [mutex] 内重新读取、改、写，成功后再次读取并返回新文档。
 */
internal class ModelConfigRepository
    @Inject
    constructor(
        private val sessionController: SessionController,
    ) {
        private val mutex: Mutex = Mutex()

        /** 读取模型配置与 `web` 节；不缓存读取失败的结果。 */
        suspend fun load(): ApiResult<ModelConfigDocument> = mutex.withLock { readDocument() }

        /** 读取模型配置 schema。 */
        suspend fun modelSchema(): ApiResult<ConfigSchemaDto> = configApi().modelSchema().map { dto -> dto.schema }

        /** 整份写入模型配置；成功后重新读取并返回新文档。 */
        suspend fun save(document: ModelConfigDocument): ApiResult<ModelConfigDocument> =
            mutex.withLock {
                saveDocument(document)
            }

        /** 按变更范围提交页面级草稿：需要时写入整份配置与 `web` 分节，成功后重新读取最新文档。 */
        suspend fun saveDraft(
            draft: ModelConfigDocument,
            saveModelDocument: Boolean,
            saveWebSection: Boolean,
        ): ModelDraftSaveOutcome =
            mutex.withLock {
                var savedModelDocument: ModelConfigDocument? = null
                if (saveModelDocument) {
                    when (val result: ApiResult<Unit> = configApi().updateModelConfig(draft).map { }) {
                        is ApiResult.Failure -> {
                            return@withLock ModelDraftSaveOutcome.Failed(result.error)
                        }

                        is ApiResult.Success -> {
                            savedModelDocument = (readDocument() as? ApiResult.Success)?.value
                        }
                    }
                }
                if (saveWebSection) {
                    val web: WebConfigDto = draft.webConfigOrDefault()
                    when (val result: ApiResult<Unit> = configApi().updateModelSection(WEB_SECTION, web.encode()).map { }) {
                        is ApiResult.Failure -> {
                            val latest: ModelConfigDocument? =
                                savedModelDocument ?: (readDocument() as? ApiResult.Success)?.value
                            return@withLock if (saveModelDocument && latest != null) {
                                ModelDraftSaveOutcome.PartialWebFailed(
                                    savedModelDocument = latest,
                                    error = result.error,
                                )
                            } else {
                                ModelDraftSaveOutcome.Failed(result.error)
                            }
                        }

                        is ApiResult.Success -> {
                            Unit
                        }
                    }
                }
                when (val finalRead: ApiResult<ModelConfigDocument> = readDocument()) {
                    is ApiResult.Failure -> ModelDraftSaveOutcome.Failed(finalRead.error)
                    is ApiResult.Success -> ModelDraftSaveOutcome.Saved(finalRead.value)
                }
            }

        /** 写入提供商；空密钥保留原值，改名时同步更新模型引用。 */
        suspend fun saveProvider(
            originalName: String?,
            draft: ProviderDraft,
        ): ModelMutationOutcome = mutate { document -> document.addOrUpdateProvider(originalName = originalName, draft = draft) }

        /** 删除提供商；被模型引用或只剩一个时拒绝。 */
        suspend fun deleteProvider(name: String): ModelMutationOutcome = mutate { document -> document.deleteProvider(name) }

        /** 写入模型；改名时同步更新任务引用。 */
        suspend fun saveModel(
            originalName: String?,
            model: ModelEntry,
        ): ModelMutationOutcome = mutate { document -> document.addOrUpdateModel(originalName = originalName, model = model) }

        /** 删除模型；仍被任务引用时拒绝。 */
        suspend fun deleteModel(name: String): ModelMutationOutcome = mutate { document -> document.deleteModel(name) }

        /** 替换一个任务的模型列表，保留任务对象的其余字段。 */
        suspend fun saveTaskModels(
            taskName: String,
            modelNames: List<String>,
        ): ModelMutationOutcome =
            saveTaskAssignment(
                taskName = taskName,
                modelNames = modelNames,
                updateTaskParams = false,
            )

        /** 更新一个任务的模型或联网服务分配，并可选写回运行参数。 */
        suspend fun saveTaskAssignment(
            taskName: String,
            modelNames: List<String>,
            selectionStrategy: String? = null,
            temperature: Double? = null,
            maxTokens: Int? = null,
            hardTimeout: Double? = null,
            updateTaskParams: Boolean = true,
        ): ModelMutationOutcome =
            mutate { document ->
                document.assignTask(
                    taskName = taskName,
                    modelNames = modelNames,
                    selectionStrategy = selectionStrategy,
                    temperature = temperature,
                    maxTokens = maxTokens,
                    hardTimeout = hardTimeout,
                    updateTaskParams = updateTaskParams,
                )
            }

        /** 一键清理无效的模型与联网服务引用。 */
        suspend fun cleanInvalidReferences(): ModelMutationOutcome =
            mutate { document ->
                val snapshot: ModelConfigSnapshot = snapshotOf(document)
                ModelMutation.Updated(document.withoutInvalidReferences(snapshot))
            }

        /** 写入联网服务与预览字数；被 `web_search` 引用的服务不能改名。 */
        suspend fun saveWebService(
            originalName: String?,
            draft: WebServiceDraft,
            previewChars: Int,
        ): ModelMutationOutcome =
            mutateWeb { document ->
                when (val mutation: ModelMutation = document.addOrUpdateWebService(originalName = originalName, draft = draft)) {
                    is ModelMutation.Rejected -> {
                        mutation
                    }

                    is ModelMutation.Updated -> {
                        ModelMutation.Updated(
                            mutation.document.withWeb(mutation.document.webConfigOrDefault().copy(previewChars = previewChars)),
                        )
                    }
                }
            }

        /** 删除联网服务；仍被 `web_search` 引用时拒绝。 */
        suspend fun deleteWebService(name: String): ModelMutationOutcome = mutateWeb { document -> document.deleteWebService(name) }

        /** 修改联网服务的预览字数；`web` 节整体替换。 */
        suspend fun saveWebPreviewChars(previewChars: Int): ModelMutationOutcome =
            mutateWeb { document ->
                val web: WebConfigDto = document.webConfigOrDefault()
                ModelMutation.Updated(document.withWeb(web.copy(previewChars = previewChars)))
            }

        /** 读取主配置中的 MCP 启用状态与已启用的连接名，供 `stepsearch_mcp` 提供候选。 */
        suspend fun mcpSummary(): ApiResult<McpBotSummary> = configApi().botConfig().map { dto -> parseMcpSummary(dto.config) }

        /** 按已保存的提供商拉取模型列表。 */
        suspend fun listModels(providerName: String): ApiResult<List<String>> =
            modelsApi()
                .listModels(providerName = providerName, parser = MODEL_LIST_PARSER, endpoint = MODEL_LIST_ENDPOINT)
                .map { dto -> dto.models.map { entry -> entry.id } }

        /** 按已保存的提供商测试连接。 */
        suspend fun testConnection(providerName: String): ApiResult<io.github.chinokou.maipanel.core.contract.models.ConnectionTestDto> =
            modelsApi().testConnectionByName(providerName)

        /** 测试已配置的单个模型。 */
        suspend fun testModel(modelName: String): ApiResult<io.github.chinokou.maipanel.core.contract.models.ModelTestDto> =
            modelsApi().testModel(TestModelRequestDto(modelName = modelName))

        /** 已注册的客户端类型。 */
        suspend fun clientTypes(): ApiResult<List<io.github.chinokou.maipanel.core.contract.models.ClientTypeDto>> =
            modelsApi().clientTypes().map { dto -> dto.clientTypes }

        /** 当前启用配置与全部副本。 */
        suspend fun versions(): ApiResult<io.github.chinokou.maipanel.core.contract.config.ModelConfigVersionsDto> =
            configApi().modelVersions()

        /** 把当前启用配置保存为一个副本。 */
        suspend fun createVersion(label: String): ApiResult<ModelConfigVersionDto> =
            configApi().createModelVersion(ModelConfigVersionCreateDto(label = label)).map { dto -> dto.version }

        /** 修改副本名称。 */
        suspend fun renameVersion(
            versionId: String,
            label: String,
        ): ApiResult<ModelConfigVersionDto> =
            configApi().renameModelVersion(versionId = versionId, request = ModelConfigVersionRenameDto(label = label)).map { dto ->
                dto.version
            }

        /** 删除副本。 */
        suspend fun deleteVersion(versionId: String): ApiResult<Unit> = configApi().deleteModelVersion(versionId).map { }

        /**
         * 切换到目标副本；[archiveCurrent] 为 true 时先把当前配置另存为副本。
         *
         * 切换是消费性操作，目标副本会从列表消失；成功后重新读取模型配置。
         */
        suspend fun activateVersion(
            versionId: String,
            archiveCurrent: Boolean,
            archiveLabel: String,
        ): ApiResult<ModelConfigDocument> =
            mutex.withLock {
                when (
                    val result: ApiResult<ModelConfigVersionDto> =
                        configApi()
                            .activateModelVersion(
                                versionId = versionId,
                                request =
                                    ModelConfigVersionActivateDto(
                                        archiveCurrent = archiveCurrent,
                                        archiveLabel = archiveLabel,
                                    ),
                            ).map { dto -> dto.version }
                ) {
                    is ApiResult.Failure -> {
                        ApiResult.Failure(result.error)
                    }

                    is ApiResult.Success -> {
                        readDocument()
                    }
                }
            }

        private suspend fun mutate(transform: (ModelConfigDocument) -> ModelMutation): ModelMutationOutcome =
            mutex.withLock {
                val document: ModelConfigDocument =
                    when (val read: ApiResult<ModelConfigDocument> = readDocument()) {
                        is ApiResult.Failure -> {
                            return@withLock ModelMutationOutcome.Failed(read.error)
                        }

                        is ApiResult.Success -> {
                            read.value
                        }
                    }
                when (val mutation: ModelMutation = transform(document)) {
                    is ModelMutation.Rejected -> {
                        ModelMutationOutcome.Rejected(mutation.violation)
                    }

                    is ModelMutation.Updated -> {
                        when (val saved: ApiResult<ModelConfigDocument> = saveDocument(mutation.document)) {
                            is ApiResult.Failure -> {
                                ModelMutationOutcome.Failed(saved.error)
                            }

                            is ApiResult.Success -> {
                                ModelMutationOutcome.Updated(saved.value)
                            }
                        }
                    }
                }
            }

        private suspend fun mutateWeb(transform: (ModelConfigDocument) -> ModelMutation): ModelMutationOutcome =
            mutex.withLock {
                val document: ModelConfigDocument =
                    when (val read: ApiResult<ModelConfigDocument> = readDocument()) {
                        is ApiResult.Failure -> {
                            return@withLock ModelMutationOutcome.Failed(read.error)
                        }

                        is ApiResult.Success -> {
                            read.value
                        }
                    }
                when (val mutation: ModelMutation = transform(document)) {
                    is ModelMutation.Rejected -> {
                        ModelMutationOutcome.Rejected(mutation.violation)
                    }

                    is ModelMutation.Updated -> {
                        val web = mutation.document.webConfigOrDefault()
                        when (val result: ApiResult<Unit> = configApi().updateModelSection(WEB_SECTION, web.encode()).map { }) {
                            is ApiResult.Failure -> {
                                ModelMutationOutcome.Failed(result.error)
                            }

                            is ApiResult.Success -> {
                                when (val read: ApiResult<ModelConfigDocument> = readDocument()) {
                                    is ApiResult.Failure -> ModelMutationOutcome.Failed(read.error)
                                    is ApiResult.Success -> ModelMutationOutcome.Updated(read.value)
                                }
                            }
                        }
                    }
                }
            }

        private suspend fun saveDocument(document: ModelConfigDocument): ApiResult<ModelConfigDocument> =
            when (val result: ApiResult<Unit> = configApi().updateModelConfig(document).map { }) {
                is ApiResult.Failure -> {
                    ApiResult.Failure(result.error)
                }

                is ApiResult.Success -> {
                    readDocument()
                }
            }

        private suspend fun readDocument(): ApiResult<ModelConfigDocument> = configApi().modelConfig().map { dto -> dto.config }

        private fun activeSession(): BackendSession =
            sessionController.activeSession.value
                ?: throw IllegalStateException("模型配置页面要求存在活动会话：${sessionController.state.value}")

        private fun configApi(): ConfigApi = activeSession().api(ConfigApi::class)

        private fun modelsApi(): ModelsApi = activeSession().api(ModelsApi::class)

        private companion object {
            private const val MODEL_LIST_PARSER: String = "openai"
            private const val MODEL_LIST_ENDPOINT: String = "/models"
            private const val MCP_SECTION_KEY: String = "mcp"
            private const val MCP_ENABLE_KEY: String = "enable"
            private const val MCP_SERVERS_KEY: String = "servers"
            private const val MCP_SERVER_NAME_KEY: String = "name"
            private const val MCP_SERVER_ENABLED_KEY: String = "enabled"

            private fun parseMcpSummary(config: JsonObject): McpBotSummary {
                val mcp: JsonObject =
                    config[MCP_SECTION_KEY] as? JsonObject ?: return McpBotSummary(enabled = false, serverNames = emptyList())
                val enabled: Boolean = (mcp[MCP_ENABLE_KEY] as? JsonPrimitive)?.booleanOrNull == true
                val servers: List<String> =
                    (mcp[MCP_SERVERS_KEY] as? JsonArray)
                        .orEmpty()
                        .mapNotNull { element ->
                            val item: JsonObject = element as? JsonObject ?: return@mapNotNull null
                            val itemEnabled: Boolean = (item[MCP_SERVER_ENABLED_KEY] as? JsonPrimitive)?.booleanOrNull ?: true
                            if (!itemEnabled) {
                                return@mapNotNull null
                            }
                            (item[MCP_SERVER_NAME_KEY] as? JsonPrimitive)
                                ?.takeIf { primitive -> primitive.isString }
                                ?.content
                                ?.trim()
                                ?.takeIf { text -> text.isNotEmpty() }
                        }.distinct()
                return McpBotSummary(enabled = enabled, serverNames = servers)
            }
        }
    }
