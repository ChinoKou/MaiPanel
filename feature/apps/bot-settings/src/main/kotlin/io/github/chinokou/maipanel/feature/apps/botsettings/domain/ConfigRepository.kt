package io.github.chinokou.maipanel.feature.apps.botsettings.domain

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.map
import io.github.chinokou.maipanel.core.contract.chat.ChatApi
import io.github.chinokou.maipanel.core.contract.chat.ChatStreamDto
import io.github.chinokou.maipanel.core.contract.config.BotConfigDto
import io.github.chinokou.maipanel.core.contract.config.ConfigApi
import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.SessionController
import kotlinx.serialization.json.JsonObject
import javax.inject.Inject

/**
 * 麦麦设置的领域入口（docs/ARCHITECTURE.md §7.1 的配置与聊天两行）。
 *
 * 读取主配置整棵树与 schema、按分区写入、读写原文，并按需读取聊天流作为共享组的目标列表。
 * 会话在每次调用时从 [SessionController] 取得；实例切换后旧会话的响应不会混入新实例。
 */
internal class ConfigRepository
    @Inject
    constructor(
        private val sessionController: SessionController,
    ) {
        /** 读取主配置 schema。 */
        suspend fun botSchema(): ApiResult<ConfigSchemaDto> = configApi().botSchema().map { dto -> dto.schema }

        /** 读取主配置整棵树。 */
        suspend fun botConfig(): ApiResult<BotConfigDto> = configApi().botConfig()

        /** 读取主配置原文。 */
        suspend fun botRaw(): ApiResult<String> = configApi().botConfigRaw().map { dto -> dto.content }

        /** 原文直写主配置；这是删除配置键的唯一通道。 */
        suspend fun saveBotRaw(content: String): ApiResult<Unit> =
            configApi()
                .saveBotConfigRaw(
                    io.github.chinokou.maipanel.core.contract.config
                        .RawContentWriteDto(rawContent = content),
                ).map { }

        /** 写入主配置的一个分区；对象递归合并，数组整体替换。 */
        suspend fun updateBotSection(
            section: String,
            value: JsonObject,
        ): ApiResult<Unit> = configApi().updateBotSection(section, value).map { }

        /** 读取全部聊天流，供共享组选择目标；最多取 [MAX_SESSIONS] 条。 */
        suspend fun chatSessions(): ApiResult<List<ChatStreamDto>> {
            val all: MutableList<ChatStreamDto> = mutableListOf()
            var offset: Int = 0
            while (all.size < MAX_SESSIONS) {
                val page: ApiResult<List<ChatStreamDto>> =
                    chatApi().sessions(limit = PAGE_SIZE, offset = offset).map { dto -> dto.sessions }
                val sessions: List<ChatStreamDto> =
                    when (page) {
                        is ApiResult.Failure -> {
                            return page
                        }

                        is ApiResult.Success -> {
                            page.value
                        }
                    }
                all += sessions
                if (sessions.size < PAGE_SIZE) {
                    break
                }
                offset += PAGE_SIZE
            }
            return ApiResult.Success(all)
        }

        private fun activeSession(): BackendSession =
            sessionController.activeSession.value
                ?: throw IllegalStateException("配置页面要求存在活动会话：${sessionController.state.value}")

        private fun configApi(): ConfigApi = activeSession().api(ConfigApi::class)

        private fun chatApi(): ChatApi = activeSession().api(ChatApi::class)

        private companion object {
            private const val PAGE_SIZE: Int = 200
            private const val MAX_SESSIONS: Int = 1_000
        }
    }
