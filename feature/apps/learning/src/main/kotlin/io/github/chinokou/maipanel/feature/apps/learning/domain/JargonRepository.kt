package io.github.chinokou.maipanel.feature.apps.learning.domain

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.map
import io.github.chinokou.maipanel.core.contract.corpus.CorpusApi
import io.github.chinokou.maipanel.core.contract.corpus.CorpusTransferJson
import io.github.chinokou.maipanel.core.contract.corpus.JargonBatchDeleteRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.JargonChatInfoDto
import io.github.chinokou.maipanel.core.contract.corpus.JargonConflictStrategy
import io.github.chinokou.maipanel.core.contract.corpus.JargonCreateRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.JargonCreator
import io.github.chinokou.maipanel.core.contract.corpus.JargonDto
import io.github.chinokou.maipanel.core.contract.corpus.JargonExportItemDto
import io.github.chinokou.maipanel.core.contract.corpus.JargonExportRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.JargonImportRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.JargonUpdateRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.creatorKind
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.SessionController
import javax.inject.Inject
import javax.inject.Singleton

/** 黑话管理与导入导出的领域仓库（覆盖全部 12 个黑话端点）。 */
@Singleton
public class JargonRepository
    @Inject
    constructor(
        private val sessionController: SessionController,
    ) {
        private fun activeSession(): BackendSession =
            sessionController.activeSession.value
                ?: error("黑话仓库要求当前存在活跃的 BackendSession")

        private fun api(): CorpusApi = activeSession().api(CorpusApi::class)

        public suspend fun loadChats(includeEmpty: Boolean): ApiResult<List<JargonChatInfo>> =
            api().jargonChats(includeEmpty = includeEmpty).map { dto ->
                dto.data.map(::mapChatInfo)
            }

        public suspend fun loadGroups(): ApiResult<List<JargonGroupInfo>> =
            api().jargonGroups().map { dto ->
                dto.data.map { group ->
                    JargonGroupInfo(
                        index = group.index,
                        name = group.name,
                        sessionIds = group.sessionIds,
                        members = group.members.map(::mapChatInfo),
                        isGlobal = group.isGlobal,
                    )
                }
            }

        public suspend fun loadStats(): ApiResult<JargonStatsSummary> =
            api().jargonStats().map { dto ->
                JargonStatsSummary(
                    total = dto.data.total,
                    confirmedJargon = dto.data.confirmedJargon,
                    confirmedNotJargon = dto.data.confirmedNotJargon,
                    pending = dto.data.pending,
                    manualJargon = dto.data.manualJargon,
                    globalCount = dto.data.globalCount,
                    completeCount = dto.data.completeCount,
                    chatCount = dto.data.chatCount,
                )
            }

        public suspend fun loadList(
            page: Int,
            pageSize: Int,
            search: String?,
            sessionId: String?,
            sessionIds: List<String>?,
            statusFilter: JargonStatusFilter,
            completeFilter: JargonCompleteFilter,
            isGlobal: Boolean?,
            sortBy: JargonSortBy,
        ): ApiResult<JargonPageResult> {
            val globalOnly = isGlobal == true
            return api()
                .jargonList(
                    page = page,
                    pageSize = pageSize,
                    search = search?.trim()?.takeIf(String::isNotEmpty),
                    sessionId = if (globalOnly) null else sessionId?.takeIf(String::isNotBlank),
                    sessionIds = if (globalOnly) null else sessionIds?.takeIf(List<String>::isNotEmpty),
                    jargonStatus = statusFilter.wireValue,
                    isJargon = null,
                    isComplete = completeFilter.wireValue,
                    isGlobal = isGlobal,
                    sortBy = sortBy.wireValue,
                ).map { dto ->
                    JargonPageResult(
                        total = dto.total,
                        page = dto.page.coerceAtLeast(1),
                        pageSize = dto.pageSize.coerceAtLeast(1),
                        items = dto.data.map(::mapJargon),
                    )
                }
        }

        public suspend fun loadDetail(jargonId: Long): ApiResult<JargonItem?> =
            api().jargonDetail(jargonId).map { dto -> dto.data?.let(::mapJargon) }

        public suspend fun createJargon(
            content: String,
            meaning: String,
            sessionIds: List<String>,
            isGlobal: Boolean,
        ): ApiResult<JargonItem?> =
            api()
                .createJargon(
                    JargonCreateRequestDto(
                        content = content.trim(),
                        meaning = meaning.trim(),
                        sessionId = if (isGlobal) null else sessionIds.firstOrNull(),
                        sessionIds = if (isGlobal) null else sessionIds,
                        isGlobal = isGlobal,
                    ),
                ).map { dto -> dto.data?.let(::mapJargon) }

        public suspend fun updateJargon(
            jargonId: Long,
            content: String?,
            meaning: String?,
            sessionIds: List<String>?,
            isGlobal: Boolean?,
            isJargon: Boolean?,
        ): ApiResult<JargonItem?> =
            api()
                .updateJargon(
                    jargonId = jargonId,
                    request =
                        JargonUpdateRequestDto(
                            content = content?.trim(),
                            meaning = meaning?.trim(),
                            sessionId = if (isGlobal == true) null else sessionIds?.firstOrNull(),
                            sessionIds = if (isGlobal == true) null else sessionIds,
                            isGlobal = isGlobal,
                            isJargon = isJargon,
                        ),
                ).map { dto -> dto.data?.let(::mapJargon) }

        public suspend fun deleteJargon(jargonId: Long): ApiResult<Int> = api().deleteJargon(jargonId).map { dto -> dto.deletedCount }

        public suspend fun batchDeleteJargons(ids: List<Long>): ApiResult<Int> =
            api().batchDeleteJargons(JargonBatchDeleteRequestDto(ids = ids)).map { dto -> dto.deletedCount }

        public suspend fun batchSetJargon(
            ids: List<Long>,
            isJargon: Boolean,
        ): ApiResult<String> = api().batchSetJargon(ids = ids, isJargon = isJargon).map { dto -> dto.message.orEmpty() }

        public suspend fun exportJargons(
            ids: List<Long>?,
            sessionIds: List<String>?,
            includeChatInfo: Boolean,
        ): ApiResult<JargonExportDocument> =
            api()
                .exportJargons(
                    JargonExportRequestDto(
                        ids = ids?.takeIf(List<Long>::isNotEmpty),
                        sessionIds = sessionIds?.takeIf(List<String>::isNotEmpty),
                        includeChatInfo = includeChatInfo,
                    ),
                ).map { dto ->
                    JargonExportDocument(
                        suggestedFileName = "jargons-export.json",
                        jsonContent = CorpusTransferJson.encodeJargonExport(dto),
                        count = dto.count.takeIf { it > 0 } ?: dto.jargons.size,
                    )
                }

        public fun parseImportJson(rawJson: String): List<JargonImportDraft>? =
            CorpusTransferJson.decodeJargonImportItems(rawJson)?.map { dto ->
                JargonImportDraft(
                    content = dto.content,
                    meaning = dto.meaning,
                    count = dto.count,
                    isJargon = dto.isJargon,
                    isComplete = dto.isComplete,
                    isGlobal = dto.isGlobal,
                    createdBy = dto.createdBy,
                )
            }

        public suspend fun importJargons(
            targetSessionIds: List<String>,
            isGlobal: Boolean,
            items: List<JargonImportDraft>,
            conflictMode: JargonConflictMode,
        ): ApiResult<JargonImportOutcome> =
            api()
                .importJargons(
                    JargonImportRequestDto(
                        targetSessionIds = if (isGlobal) emptyList() else targetSessionIds,
                        isGlobal = isGlobal,
                        jargons =
                            items.map { draft ->
                                JargonExportItemDto(
                                    content = draft.content,
                                    meaning = draft.meaning,
                                    count = draft.count,
                                    isJargon = draft.isJargon,
                                    isComplete = draft.isComplete,
                                    isGlobal = isGlobal,
                                    createdBy = draft.createdBy,
                                )
                            },
                        conflictStrategy =
                            when (conflictMode) {
                                JargonConflictMode.Skip -> JargonConflictStrategy.Skip
                                JargonConflictMode.Overwrite -> JargonConflictStrategy.Overwrite
                            },
                    ),
                ).map { dto ->
                    JargonImportOutcome(
                        importedCount = dto.importedCount,
                        skippedCount = dto.skippedCount,
                        failedCount = dto.failedCount,
                        message = dto.message.orEmpty(),
                    )
                }

        private fun mapChatInfo(dto: JargonChatInfoDto): JargonChatInfo =
            JargonChatInfo(
                sessionId = dto.sessionId,
                chatName = dto.chatName.ifBlank { dto.sessionId },
                platform = dto.platform.orEmpty(),
                accountId = dto.accountId.orEmpty(),
                targetId = dto.targetId.orEmpty(),
                isGroup = dto.isGroup,
                jargonCount = dto.jargonCount,
            )

        private fun mapJargon(dto: JargonDto): JargonItem {
            val mergedIds =
                if (dto.sessionIds.isNotEmpty()) {
                    dto.sessionIds
                } else {
                    listOfNotNull(dto.sessionId.takeIf(String::isNotBlank))
                }
            val mergedNames =
                if (dto.chatNames.isNotEmpty()) {
                    dto.chatNames
                } else {
                    listOfNotNull(dto.chatName?.takeIf(String::isNotBlank))
                }
            return JargonItem(
                id = dto.id,
                content = dto.content,
                meaning = dto.meaning.orEmpty(),
                sessionId = dto.sessionId,
                sessionIds = mergedIds,
                chatName = dto.chatName.orEmpty().ifBlank { mergedNames.firstOrNull().orEmpty() },
                chatNames = mergedNames,
                count = dto.count,
                isJargon = dto.isJargon,
                isLegacyEmptyMeaning = dto.isLegacyEmptyMeaning,
                isComplete = dto.isComplete,
                isGlobal = dto.isGlobal,
                creator =
                    when (dto.creatorKind()) {
                        JargonCreator.Ai -> JargonCreatorKind.Ai
                        JargonCreator.Manual -> JargonCreatorKind.Manual
                        JargonCreator.Unknown -> JargonCreatorKind.Unknown
                    },
                createdTimestamp = dto.createdTimestamp.orEmpty(),
                updatedTimestamp = dto.updatedTimestamp.orEmpty(),
            )
        }
    }
