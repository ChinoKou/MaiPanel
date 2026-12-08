package io.github.chinokou.maipanel.feature.apps.learning.domain

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.common.result.map
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.corpus.ChatInfoDto
import io.github.chinokou.maipanel.core.contract.corpus.CorpusApi
import io.github.chinokou.maipanel.core.contract.corpus.CorpusTransferJson
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionBatchDeleteRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionClearRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionClusterDto
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionClusterMemberDto
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionCreateRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionDto
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionExportItemDto
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionExportRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionImportRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionModifier
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionReviewBatchRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionReviewDecisionDto
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionReviewLogDto
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionReviewStatusRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionUpdateRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionVectorBuildStatus
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionVectorIndexState
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionVectorSpaceDto
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionVectorSpaceState
import io.github.chinokou.maipanel.core.contract.corpus.LegacyExpressionChatMappingDto
import io.github.chinokou.maipanel.core.contract.corpus.LegacyExpressionImportPreviewFileEndpoint
import io.github.chinokou.maipanel.core.contract.corpus.LegacyExpressionImportPreviewResponseDto
import io.github.chinokou.maipanel.core.contract.corpus.LegacyExpressionImportRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.LegacyExpressionPreviewRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.createInstant
import io.github.chinokou.maipanel.core.contract.corpus.createdInstant
import io.github.chinokou.maipanel.core.contract.corpus.indexStateKind
import io.github.chinokou.maipanel.core.contract.corpus.isGlobalRecord
import io.github.chinokou.maipanel.core.contract.corpus.lastActiveInstant
import io.github.chinokou.maipanel.core.contract.corpus.lastUsedInstant
import io.github.chinokou.maipanel.core.contract.corpus.modifierKind
import io.github.chinokou.maipanel.core.contract.corpus.rescuedInstant
import io.github.chinokou.maipanel.core.contract.corpus.stateKind
import io.github.chinokou.maipanel.core.contract.corpus.statusKind
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.network.transfer.TransferEvent
import io.github.chinokou.maipanel.core.network.transfer.TransferFile
import io.github.chinokou.maipanel.core.network.transfer.TransferSources
import io.github.chinokou.maipanel.core.session.SessionController
import kotlinx.coroutines.flow.collect
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** 表达方式、审核、聚类、向量库与旧版导入的领域仓库（覆盖全部 27 个表达方式端点）。 */
@Singleton
public class ExpressionRepository
    @Inject
    constructor(
        private val sessionController: SessionController,
    ) {
        private fun activeSession(): BackendSession =
            sessionController.activeSession.value
                ?: error("表达方式仓库要求当前存在活跃的 BackendSession")

        private fun api(): CorpusApi = activeSession().api(CorpusApi::class)

        public suspend fun loadChats(includeLegacy: Boolean): ApiResult<List<ExpressionChatInfo>> =
            api().expressionChats(includeLegacy = includeLegacy).map { dto ->
                dto.data.map(::mapChatInfo)
            }

        public suspend fun loadChatTargets(includeLegacy: Boolean): ApiResult<List<ExpressionChatInfo>> =
            api().expressionChatTargets(includeLegacy = includeLegacy).map { dto ->
                dto.data.map(::mapChatInfo)
            }

        public suspend fun loadGroups(includeLegacy: Boolean): ApiResult<List<ExpressionGroupInfo>> =
            api().expressionGroups(includeLegacy = includeLegacy).map { dto ->
                dto.data.map { group ->
                    ExpressionGroupInfo(
                        index = group.index,
                        name = group.name,
                        chatIds = group.chatIds,
                        members = group.members.map(::mapChatInfo),
                        isGlobal = group.isGlobal,
                    )
                }
            }

        public suspend fun loadStats(includeLegacy: Boolean): ApiResult<ExpressionStatsSummary> =
            api().expressionStats(includeLegacy = includeLegacy).map { dto ->
                ExpressionStatsSummary(
                    total = dto.data.total,
                    recent7Days = dto.data.recent7Days,
                    chatCount = dto.data.chatCount,
                    topChats = dto.data.topChats,
                )
            }

        public suspend fun loadReviewStats(): ApiResult<ExpressionReviewStatsSummary> =
            api().expressionReviewStats().map { dto ->
                ExpressionReviewStatsSummary(
                    total = dto.total,
                    unchecked = dto.unchecked,
                    passed = dto.passed,
                    aiChecked = dto.aiChecked,
                    userChecked = dto.userChecked,
                )
            }

        public suspend fun loadList(
            page: Int,
            pageSize: Int,
            search: String?,
            chatId: String?,
            chatIds: List<String>?,
            reviewFilter: ExpressionReviewFilter,
            sortBy: ExpressionSortBy,
            includeLegacy: Boolean,
        ): ApiResult<ExpressionPageResult> =
            api()
                .expressionList(
                    page = page,
                    pageSize = pageSize,
                    search = search?.trim()?.takeIf(String::isNotEmpty),
                    chatId = chatId?.takeIf(String::isNotBlank),
                    chatIds = chatIds?.takeIf(List<String>::isNotEmpty),
                    reviewFilter = reviewFilter.wireValue,
                    sortBy = sortBy.wireValue,
                    includeLegacy = includeLegacy,
                ).map { dto ->
                    ExpressionPageResult(
                        total = dto.total,
                        page = dto.page.coerceAtLeast(1),
                        pageSize = dto.pageSize.coerceAtLeast(1),
                        items = dto.data.map(::mapExpression),
                    )
                }

        public suspend fun loadDetail(expressionId: Long): ApiResult<ExpressionItem?> =
            api().expressionDetail(expressionId).map { dto -> dto.data?.let(::mapExpression) }

        public suspend fun createExpression(
            situation: String,
            style: String,
            chatId: String?,
            isGlobal: Boolean,
        ): ApiResult<ExpressionItem?> =
            api()
                .createExpression(
                    ExpressionCreateRequestDto(
                        situation = situation.trim(),
                        style = style.trim(),
                        chatId = if (isGlobal) null else chatId?.takeIf(String::isNotBlank),
                        isGlobal = isGlobal,
                    ),
                ).map { dto -> dto.data?.let(::mapExpression) }

        public suspend fun updateExpression(
            expressionId: Long,
            situation: String?,
            style: String?,
            chatId: String?,
        ): ApiResult<ExpressionItem?> =
            api()
                .updateExpression(
                    expressionId = expressionId,
                    request =
                        ExpressionUpdateRequestDto(
                            situation = situation?.trim(),
                            style = style?.trim(),
                            chatId = chatId?.takeIf(String::isNotBlank),
                        ),
                ).map { dto -> dto.data?.let(::mapExpression) }

        public suspend fun updateReviewStatus(
            expressionId: Long,
            approved: Boolean,
        ): ApiResult<ExpressionItem?> =
            api()
                .updateExpressionReviewStatus(
                    expressionId = expressionId,
                    request = ExpressionReviewStatusRequestDto(approved = approved),
                ).map { dto -> dto.data?.let(::mapExpression) }

        public suspend fun deleteExpression(expressionId: Long): ApiResult<String> =
            api().deleteExpression(expressionId).map { dto -> dto.message.orEmpty() }

        public suspend fun batchDeleteExpressions(ids: List<Long>): ApiResult<String> =
            api().batchDeleteExpressions(ExpressionBatchDeleteRequestDto(ids = ids)).map { dto -> dto.message.orEmpty() }

        public suspend fun clearChatExpressions(chatId: String): ApiResult<Int> =
            api().clearExpressionChat(ExpressionClearRequestDto(chatId = chatId)).map { dto -> dto.deletedCount }

        public suspend fun loadReviewList(
            mode: ExpressionQuickReviewMode,
            page: Int,
            pageSize: Int,
            excludeIds: List<Long>,
            search: String? = null,
            chatId: String? = null,
        ): ApiResult<ExpressionPageResult> =
            api()
                .expressionReviewList(
                    page = page,
                    pageSize = pageSize,
                    filterType = mode.filterTypeWire,
                    order = mode.orderWire,
                    search = search?.trim()?.takeIf(String::isNotEmpty),
                    chatId = chatId?.takeIf(String::isNotBlank),
                    excludeIds = excludeIds.takeIf(List<Long>::isNotEmpty),
                ).map { dto ->
                    ExpressionPageResult(
                        total = dto.total,
                        page = dto.page.coerceAtLeast(1),
                        pageSize = dto.pageSize.coerceAtLeast(1),
                        items = dto.data.map(::mapExpression),
                    )
                }

        public suspend fun batchReviewExpressions(
            decisions: List<Triple<Long, Boolean, Boolean>>,
        ): ApiResult<ExpressionReviewBatchOutcome> =
            api()
                .batchReviewExpressions(
                    ExpressionReviewBatchRequestDto(
                        items =
                            decisions.map { (id, approved, requireUnchecked) ->
                                ExpressionReviewDecisionDto(
                                    id = id,
                                    approved = approved,
                                    requireUnchecked = requireUnchecked,
                                )
                            },
                    ),
                ).map { dto ->
                    ExpressionReviewBatchOutcome(
                        total = dto.total,
                        succeeded = dto.succeeded,
                        failed = dto.failed,
                        results =
                            dto.results.map { item ->
                                ExpressionReviewDecisionResult(
                                    id = item.id,
                                    success = item.success,
                                    message = item.message,
                                )
                            },
                        message = dto.message.orEmpty(),
                    )
                }

        public suspend fun loadReviewLogs(
            limit: Int,
            passed: Boolean?,
            chatId: String?,
        ): ApiResult<List<ExpressionReviewLogItem>> =
            api()
                .expressionReviewLogs(
                    limit = limit,
                    passed = passed,
                    chatId = chatId?.takeIf(String::isNotBlank),
                ).map { dto ->
                    dto.data.map(::mapReviewLog)
                }

        public suspend fun approveReviewLog(reviewLogId: String): ApiResult<ExpressionItem?> =
            api().approveExpressionReviewLog(reviewLogId).map { dto -> dto.data?.let(::mapExpression) }

        public suspend fun loadClusters(): ApiResult<ExpressionClustersSnapshot> =
            api().expressionClusters().map { dto ->
                ExpressionClustersSnapshot(
                    indexExists = dto.indexExists,
                    indexPath = dto.indexPath,
                    generatedAt = dto.generatedAt.orEmpty(),
                    updatedAt = dto.updatedAt.orEmpty(),
                    embeddingModel = dto.embeddingModel.orEmpty(),
                    embeddingDimension = dto.embeddingDimension,
                    sampleCount = dto.sampleCount,
                    clusters = dto.clusters.map(::mapCluster),
                )
            }

        public suspend fun loadClusterMembers(
            clusterId: Long,
            profileMarker: String?,
        ): ApiResult<List<ExpressionClusterMemberItem>> =
            api()
                .expressionClusterMembers(
                    clusterId = clusterId,
                    profileMarker = profileMarker?.takeIf(String::isNotBlank),
                ).map { dto ->
                    dto.data.map(::mapClusterMember)
                }

        public suspend fun loadVectorBuildProgress(): ApiResult<ExpressionVectorBuildProgress> =
            api().expressionVectorBuildProgress().map { dto ->
                ExpressionVectorBuildProgress(
                    state = mapVectorBuildStatus(dto.statusKind()),
                    completed = dto.completed,
                    total = dto.total,
                    percent = dto.percent,
                )
            }

        public suspend fun loadVectorSpaces(): ApiResult<ExpressionVectorSpacesSnapshot> =
            api().expressionVectorSpaces().map { dto ->
                ExpressionVectorSpacesSnapshot(
                    items = dto.items.map(::mapVectorSpace),
                    indexStatus = mapVectorIndexState(dto.indexStateKind()),
                    lastError = dto.lastError,
                    targetSpaceId = dto.targetSpaceId,
                )
            }

        public suspend fun deleteVectorSpace(spaceId: String): ApiResult<String> =
            api().deleteExpressionVectorSpace(spaceId).map { dto -> dto.message.orEmpty() }

        public suspend fun exportExpressions(
            chatId: String?,
            chatIds: List<String>?,
            ids: List<Long>?,
        ): ApiResult<ExpressionExportDocument> =
            api()
                .exportExpressions(
                    ExpressionExportRequestDto(
                        chatId = chatId?.takeIf(String::isNotBlank),
                        chatIds = chatIds,
                        ids = ids?.takeIf(List<Long>::isNotEmpty),
                    ),
                ).map { dto ->
                    val jsonText: String = CorpusTransferJson.encodeExpressionExport(dto)
                    val safeName: String =
                        dto.sourceChatName
                            .takeIf(String::isNotBlank)
                            ?.replace(Regex("[^A-Za-z0-9_\\-\\u4e00-\\u9fa5]"), "_")
                            ?: "all"
                    ExpressionExportDocument(
                        suggestedFileName = "expressions-$safeName.json",
                        jsonContent = jsonText,
                        count = dto.count.takeIf { it > 0 } ?: dto.expressions.size,
                    )
                }

        public fun parseImportJson(rawJson: String): List<ExpressionImportDraft>? =
            CorpusTransferJson.decodeExpressionImportItems(rawJson)?.map { dto ->
                ExpressionImportDraft(
                    situation = dto.situation,
                    style = dto.style,
                    contentList = CorpusTransferJson.decodeExpressionContentList(dto.contentList),
                    count = dto.count,
                    checked = dto.checked,
                    modifiedBy = dto.modifiedBy,
                )
            }

        public suspend fun importExpressions(
            chatId: String?,
            isGlobal: Boolean,
            items: List<ExpressionImportDraft>,
        ): ApiResult<ExpressionImportOutcome> =
            api()
                .importExpressions(
                    ExpressionImportRequestDto(
                        chatId = if (isGlobal) null else chatId?.takeIf(String::isNotBlank),
                        isGlobal = isGlobal,
                        expressions =
                            items.map { draft ->
                                ExpressionExportItemDto(
                                    situation = draft.situation,
                                    style = draft.style,
                                    contentList = CorpusTransferJson.encodeExpressionContentList(draft.contentList),
                                    count = draft.count,
                                    checked = draft.checked,
                                    modifiedBy = draft.modifiedBy,
                                )
                            },
                    ),
                ).map { dto ->
                    ExpressionImportOutcome(
                        importedCount = dto.importedCount,
                        skippedCount = dto.skippedCount,
                        failedCount = dto.failedCount,
                        message = dto.message.orEmpty(),
                    )
                }

        public suspend fun previewLegacyImportByPath(dbPath: String): ApiResult<LegacyExpressionPreview> =
            api().previewLegacyExpressionImport(LegacyExpressionPreviewRequestDto(dbPath = dbPath.trim())).map(::mapLegacyPreview)

        public suspend fun previewLegacyImportByFile(
            file: File,
            displayName: String,
            onProgress: (Long, Long) -> Unit = { _, _ -> },
        ): ApiResult<LegacyExpressionPreview> {
            var completed: ApiResult<LegacyExpressionImportPreviewResponseDto>? = null
            activeSession()
                .transfers
                .upload(
                    endpoint = LegacyExpressionImportPreviewFileEndpoint,
                    parameters = emptyMap(),
                    file =
                        TransferFile(
                            name = displayName.ifBlank { file.name },
                            contentType = "application/octet-stream",
                            source = TransferSources.ofFile(file),
                        ),
                    decode = { body ->
                        ContractJson.decodeFromString(LegacyExpressionImportPreviewResponseDto.serializer(), body)
                    },
                ).collect { event ->
                    when (event) {
                        is TransferEvent.Progress -> onProgress(event.bytesTransferred, event.totalBytes)
                        is TransferEvent.Completed -> completed = event.result
                    }
                }
            val finalResult: ApiResult<LegacyExpressionImportPreviewResponseDto> =
                completed
                    ?: ApiResult.Failure(
                        ApiError.Contract(
                            request =
                                RequestSummary(
                                    method = LegacyExpressionImportPreviewFileEndpoint.method.name,
                                    pathTemplate = LegacyExpressionImportPreviewFileEndpoint.pathTemplate,
                                ),
                            reason = "旧版数据库上传流提前结束",
                        ),
                    )
            return finalResult.map(::mapLegacyPreview)
        }

        public suspend fun executeLegacyImport(
            dbPath: String,
            mappings: Map<String, List<String>>,
        ): ApiResult<LegacyExpressionImportOutcome> =
            api()
                .importLegacyExpressions(
                    LegacyExpressionImportRequestDto(
                        dbPath = dbPath,
                        mappings =
                            mappings
                                .filterValues { targets -> targets.isNotEmpty() }
                                .map { (oldChatId, targetIds) ->
                                    LegacyExpressionChatMappingDto(
                                        oldChatId = oldChatId,
                                        targetChatId = targetIds.firstOrNull(),
                                        targetChatIds = targetIds,
                                    )
                                },
                    ),
                ).map { dto ->
                    LegacyExpressionImportOutcome(
                        importedCount = dto.importedCount,
                        skippedCount = dto.skippedCount,
                        failedCount = dto.failedCount,
                        ignoredGroupCount = dto.ignoredGroupCount,
                        message = dto.message.orEmpty(),
                    )
                }

        private fun mapChatInfo(dto: ChatInfoDto): ExpressionChatInfo =
            ExpressionChatInfo(
                chatId = dto.chatId,
                chatName = dto.chatName.ifBlank { dto.chatId },
                platform = dto.platform.orEmpty(),
                accountId = dto.accountId.orEmpty(),
                targetId = dto.targetId.orEmpty(),
                isGroup = dto.isGroup,
                isLegacy = dto.isLegacy,
                isOtherAccount = dto.isOtherAccount,
                useExpression = dto.useExpression,
                enableLearning = dto.enableLearning,
                expressionCount = dto.expressionCount,
            )

        private fun mapExpression(dto: ExpressionDto): ExpressionItem =
            ExpressionItem(
                id = dto.id,
                situation = dto.situation,
                style = dto.style,
                lastActiveEpochMillis = dto.lastActiveInstant()?.toEpochMilli(),
                createdEpochMillis = dto.createInstant()?.toEpochMilli(),
                chatId = dto.chatId,
                chatName = dto.chatName.orEmpty().ifBlank { dto.chatId },
                isGlobal = dto.isGlobalRecord(),
                checked = dto.checked,
                modifier = dto.modifierKind()?.let(::mapModifier),
            )

        private fun mapModifier(modifier: ExpressionModifier): ExpressionModifierKind =
            when (modifier) {
                ExpressionModifier.Ai -> ExpressionModifierKind.Ai
                ExpressionModifier.User -> ExpressionModifierKind.User
                ExpressionModifier.Unknown -> ExpressionModifierKind.Unknown
            }

        private fun mapReviewLog(dto: ExpressionReviewLogDto): ExpressionReviewLogItem =
            ExpressionReviewLogItem(
                id = dto.id,
                createdEpochMillis = dto.createdInstant()?.toEpochMilli(),
                expressionId = dto.expressionId,
                sessionId = dto.sessionId,
                chatName = dto.chatName.orEmpty().ifBlank { dto.sessionId },
                passed = dto.passed,
                reason = dto.reason,
                situation = dto.situation,
                style = dto.style,
                source = dto.source,
                error = dto.error,
                rescued = dto.rescued,
                rescuedExpressionId = dto.rescuedExpressionId,
                rescuedEpochMillis = dto.rescuedInstant()?.toEpochMilli(),
            )

        private fun mapCluster(dto: ExpressionClusterDto): ExpressionClusterInfo =
            ExpressionClusterInfo(
                embeddingProfileMarker = dto.embeddingProfileMarker,
                clusterId = dto.clusterId,
                size = dto.size,
                members = dto.members.map(::mapClusterMember),
            )

        private fun mapClusterMember(dto: ExpressionClusterMemberDto): ExpressionClusterMemberItem =
            ExpressionClusterMemberItem(
                id = dto.id,
                situation = dto.situation,
                style = dto.style,
                count = dto.count,
                chatId = dto.chatId.orEmpty(),
                chatName = dto.chatName.orEmpty().ifBlank { dto.chatId.orEmpty() },
                checked = dto.checked,
                modifier = dto.modifierKind()?.let(::mapModifier),
            )

        private fun mapVectorBuildStatus(status: ExpressionVectorBuildStatus): ExpressionVectorBuildState =
            when (status) {
                ExpressionVectorBuildStatus.Disabled -> ExpressionVectorBuildState.Disabled
                ExpressionVectorBuildStatus.Unconfigured -> ExpressionVectorBuildState.Unconfigured
                ExpressionVectorBuildStatus.WaitingProfile -> ExpressionVectorBuildState.WaitingProfile
                ExpressionVectorBuildStatus.Completed -> ExpressionVectorBuildState.Completed
                ExpressionVectorBuildStatus.Running -> ExpressionVectorBuildState.Running
                ExpressionVectorBuildStatus.Pending -> ExpressionVectorBuildState.Pending
                ExpressionVectorBuildStatus.Unknown -> ExpressionVectorBuildState.Unknown
            }

        private fun mapVectorIndexState(state: ExpressionVectorIndexState): ExpressionVectorIndexStatus =
            when (state) {
                ExpressionVectorIndexState.Syncing -> ExpressionVectorIndexStatus.Syncing
                ExpressionVectorIndexState.Failed -> ExpressionVectorIndexStatus.Failed
                ExpressionVectorIndexState.Ready -> ExpressionVectorIndexStatus.Ready
                ExpressionVectorIndexState.Empty -> ExpressionVectorIndexStatus.Empty
                ExpressionVectorIndexState.Unknown -> ExpressionVectorIndexStatus.Unknown
            }

        private fun mapVectorSpace(dto: ExpressionVectorSpaceDto): ExpressionVectorSpaceItem {
            val fp = dto.embeddingFingerprint
            val model: String =
                (fp["model_identifier"] as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)
                    ?: (fp["model"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val provider: String = (fp["provider"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val baseUrl: String = (fp["base_url"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val dimension: Int? = (fp["dimension"] as? JsonPrimitive)?.intOrNull
            val status =
                when (dto.stateKind()) {
                    ExpressionVectorSpaceState.Active -> ExpressionVectorSpaceStatus.Active
                    ExpressionVectorSpaceState.Syncing -> ExpressionVectorSpaceStatus.Syncing
                    ExpressionVectorSpaceState.Saved -> ExpressionVectorSpaceStatus.Saved
                    ExpressionVectorSpaceState.Unknown -> ExpressionVectorSpaceStatus.Unknown
                }
            val lastUsedEpochMillis: Long? = dto.lastUsedInstant()?.toEpochMilli()
            val lastUsedText: String =
                if (lastUsedEpochMillis == null && dto.lastUsedAt?.isString == true) {
                    dto.lastUsedAt?.contentOrNull.orEmpty()
                } else {
                    ""
                }
            return ExpressionVectorSpaceItem(
                spaceId = dto.spaceId,
                model = model,
                provider = provider,
                baseUrl = baseUrl,
                dimension = dimension,
                status = status,
                canDelete = dto.canDelete,
                vectorCount = dto.vectorCount,
                expressionCount = dto.counts.expression,
                sizeBytes = dto.sizeBytes,
                lastUsedEpochMillis = lastUsedEpochMillis,
                lastUsedAt = lastUsedText,
            )
        }

        private fun mapLegacyPreview(dto: LegacyExpressionImportPreviewResponseDto): LegacyExpressionPreview =
            LegacyExpressionPreview(
                dbPath = dto.dbPath,
                totalCount = dto.totalCount,
                matchedCount = dto.matchedCount,
                unmatchedCount = dto.unmatchedCount,
                groups =
                    dto.groups.map { group ->
                        LegacyExpressionGroupPreview(
                            oldChatId = group.oldChatId,
                            expressionCount = group.expressionCount,
                            platform = group.platform.orEmpty(),
                            targetId = group.targetId.orEmpty(),
                            chatType = group.chatType.orEmpty(),
                            matchedSessionId = group.matchedSessionId,
                            matchedChatName = group.matchedChatName,
                            matched = group.matched,
                            matchedSessions =
                                group.matchedSessions.map { session ->
                                    LegacyExpressionMatchedSession(
                                        sessionId = session.sessionId,
                                        chatName = session.chatName.ifBlank { session.sessionId },
                                        accountId = session.accountId.orEmpty(),
                                    )
                                },
                        )
                    },
            )
    }
