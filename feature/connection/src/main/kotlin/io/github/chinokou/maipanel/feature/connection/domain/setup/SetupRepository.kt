package io.github.chinokou.maipanel.feature.connection.domain.setup

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.map
import io.github.chinokou.maipanel.core.contract.config.BotConfigDto
import io.github.chinokou.maipanel.core.contract.config.ConfigApi
import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.contract.config.ModelConfigDocument
import io.github.chinokou.maipanel.core.contract.models.ModelEntryDto
import io.github.chinokou.maipanel.core.contract.models.ModelsApi
import io.github.chinokou.maipanel.core.contract.models.ProviderTemplate
import io.github.chinokou.maipanel.core.contract.models.resolvedModelListEndpoint
import io.github.chinokou.maipanel.core.contract.models.resolvedModelListParser
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.data.profile.ProfileStore
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.session.SessionController
import kotlinx.serialization.json.JsonObject

/**
 * 首次配置向导的领域入口（docs/ARCHITECTURE.md §7.1 的认证与初始化、配置与模型三行）。
 *
 * 读取 schema 与配置、写分区、取模型列表、完成首次配置；`ApiResult` 原样传递。
 */
internal class SetupRepository(
    private val sessionController: SessionController,
    private val profileStore: ProfileStore,
) {
    /** 当前实例 id；没有实例时为 null。 */
    suspend fun currentProfileId(): ProfileId? = profileStore.currentProfile()?.id

    /** 读取主配置 schema。 */
    suspend fun botSchema(): ApiResult<ConfigSchemaDto> = configApi().botSchema().map { dto -> dto.schema }

    /** 读取主配置；只保留 `bot` 与 `personality` 两段。 */
    suspend fun botConfig(): ApiResult<BotConfigDto> = configApi().botConfig()

    /** 写入主配置的一个分区。 */
    suspend fun updateBotSection(
        section: String,
        value: JsonObject,
    ): ApiResult<Unit> = configApi().updateBotSection(section, value).map { Unit }

    /** 读取模型配置的整棵树。 */
    suspend fun modelConfig(): ApiResult<ModelConfigDocument> = configApi().modelConfig().map { dto -> dto.config }

    /** 整份写入模型配置。 */
    suspend fun updateModelConfig(config: ModelConfigDocument): ApiResult<Unit> = configApi().updateModelConfig(config).map { Unit }

    /**
     * 按地址与密钥拉取模型列表（`api_key` 为 null 时不带该查询键）。
     *
     * 鉴权参数由模型提供商模板或保存过的提供商配置给出。
     */
    suspend fun listModels(
        baseUrl: String,
        apiKey: Secret?,
        parser: String,
        endpoint: String,
        clientType: String,
        authType: String,
        authHeaderName: String?,
        authHeaderPrefix: String?,
        authQueryName: String?,
    ): ApiResult<List<ModelEntryDto>> =
        modelsApi()
            .listModelsByUrl(
                baseUrl = baseUrl,
                apiKey = apiKey,
                parser = parser,
                endpoint = endpoint,
                clientType = clientType,
                authType = authType,
                authHeaderName = authHeaderName,
                authHeaderPrefix = authHeaderPrefix,
                authQueryName = authQueryName,
            ).map { dto -> dto.models }

    /** 按模板的端点与解析器拉取模型列表。 */
    suspend fun listModels(
        template: ProviderTemplate,
        baseUrl: String,
        apiKey: Secret?,
        authType: String = template.authType,
        authHeaderName: String? = template.authHeaderName,
        authHeaderPrefix: String? = template.authHeaderPrefix,
        authQueryName: String? = template.authQueryName,
    ): ApiResult<List<ModelEntryDto>> =
        listModels(
            baseUrl = baseUrl,
            apiKey = apiKey,
            parser = template.resolvedModelListParser(),
            endpoint = template.resolvedModelListEndpoint(),
            clientType = template.clientType,
            authType = authType,
            authHeaderName = authHeaderName,
            authHeaderPrefix = authHeaderPrefix,
            authQueryName = authQueryName,
        )

    /** 标记首次配置完成；成功后会话重新握手。 */
    suspend fun completeSetup(): ApiResult<Unit> = sessionController.completeSetup()

    /** 设置自定义访问令牌；成功后会话重新握手。 */
    suspend fun changeToken(token: Secret): ApiResult<Unit> = sessionController.changeToken(token)

    private fun activeSession(): BackendSession =
        sessionController.activeSession.value
            ?: throw IllegalStateException("首次配置向导要求存在活动会话：${sessionController.state.value}")

    private fun configApi(): ConfigApi = activeSession().api(ConfigApi::class)

    private fun modelsApi(): ModelsApi = activeSession().api(ModelsApi::class)
}
