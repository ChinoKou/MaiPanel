package io.github.chinokou.maipanel.feature.apps.memory.domain

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.common.result.map
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.ContractPrettyJson
import io.github.chinokou.maipanel.core.contract.formatPrettyJsonElement
import io.github.chinokou.maipanel.core.contract.memory.MemoryAuditRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryCorrectionExecuteRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryCorrectionPlanDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryCorrectionPreviewRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryCorrectionTargetDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryDeletePurgeRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryDeleteRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryDeleteRestoreRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryEpisodeDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryEpisodeProcessPendingRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryEpisodeRebuildRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphApi
import io.github.chinokou.maipanel.core.contract.memory.MemoryLifecycleRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryMaintenanceApi
import io.github.chinokou.maipanel.core.contract.memory.MemoryMaintenanceTargetRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryPersonsApi
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningApi
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningApplyBestRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningProfileApplyRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningProfileDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningSettingsDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningTaskCreateRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningTaskSummaryDto
import io.github.chinokou.maipanel.core.contract.parseStructuredJsonFromElement
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.SessionController
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import javax.inject.Inject
import javax.inject.Singleton

/** 治理与检修六大工作台仓储（内容修正 5 + 反馈纠错 3 + 维护与删除 18 + 情景记忆 7 + 检索调优 12 = 45 端点）。 */
@Singleton
public class MemoryGovernanceRepository
    @Inject
    constructor(
        private val sessionController: SessionController,
    ) {
        private fun activeSession(): BackendSession = sessionController.activeSession.value ?: error("记忆治理仓库要求当前存在活跃的 BackendSession")

        private val personsApi: MemoryPersonsApi
            get() = activeSession().api(MemoryPersonsApi::class)

        private val maintenanceApi: MemoryMaintenanceApi
            get() = activeSession().api(MemoryMaintenanceApi::class)

        private val graphApi: MemoryGraphApi
            get() = activeSession().api(MemoryGraphApi::class)

        private val tuningApi: MemoryTuningApi
            get() = activeSession().api(MemoryTuningApi::class)
        // ------------------------------------------------------------------ 1. 内容修正（corrections/* 5 端点）

        public suspend fun previewCorrection(
            requestText: String,
            scope: String? = null,
            personId: String? = null,
            personKeyword: String? = null,
            chatId: String? = null,
            targets: List<Pair<String, String>> = emptyList(),
            limit: Int? = null,
            reason: String? = null,
        ): ApiResult<MemoryCorrectionPlanDetail> =
            personsApi
                .previewCorrection(
                    MemoryCorrectionPreviewRequestDto(
                        requestText = requestText.trim(),
                        targets = targets.takeIf { it.isNotEmpty() }?.map { (t, id) -> MemoryCorrectionTargetDto(type = t, id = id) },
                        scope = scope?.takeIf { it.isNotBlank() },
                        personId = personId?.trim()?.takeIf { it.isNotEmpty() },
                        personKeyword = personKeyword?.trim()?.takeIf { it.isNotEmpty() },
                        chatId = chatId?.trim()?.takeIf { it.isNotEmpty() },
                        limit = limit,
                        requestedBy = "maipanel",
                        reason = reason?.trim()?.takeIf { it.isNotEmpty() },
                    ),
                ).map { dto ->
                    dto.plan?.toDomain()
                        ?: MemoryCorrectionPlanDetail(
                            summary =
                                MemoryCorrectionPlanSummary(
                                    planId = dto.planId,
                                    status = "awaiting_confirmation",
                                    scope = dto.preview?.scope ?: scope.orEmpty(),
                                    requestText = dto.preview?.requestText ?: requestText,
                                    targetPersonId = dto.preview?.personId ?: personId.orEmpty(),
                                    targetChatId = dto.preview?.chatId ?: chatId.orEmpty(),
                                    confidence = 0.0,
                                    requestedBy = "maipanel",
                                    reason = dto.preview?.reason.orEmpty(),
                                    createdAtMillis = null,
                                    executedAtMillis = null,
                                ),
                            riskLevel = "medium",
                            requiresConfirmation = dto.requiresConfirmation,
                            candidates =
                                dto.preview?.candidates.orEmpty().map { c ->
                                    MemoryCorrectionCandidateItem(
                                        candidateId = c.candidateId,
                                        targetType = c.targetType,
                                        hash = c.hash,
                                        content = c.content,
                                        source = c.source,
                                        score = c.score,
                                    )
                                },
                            operations =
                                dto.preview?.operations.orEmpty().map { op ->
                                    MemoryCorrectionOperationItem(
                                        action = op.action,
                                        targetType = op.targetType.orEmpty(),
                                        hash = op.hash.orEmpty(),
                                        text = op.text.orEmpty(),
                                        personId = op.personId.orEmpty(),
                                        reason = op.reason,
                                    )
                                },
                            cascade = dto.preview?.cascadePreview?.toDomain() ?: MemoryCorrectionCascadeSummary(),
                            previewReason = dto.preview?.reason.orEmpty(),
                        )
                }

        public suspend fun executeCorrection(
            planId: String,
            reason: String? = null,
        ): ApiResult<MemoryCorrectionExecutionSummary> =
            personsApi
                .executeCorrection(
                    MemoryCorrectionExecuteRequestDto(
                        planId = planId,
                        confirmed = true,
                        requestedBy = "maipanel",
                        reason = reason?.trim()?.takeIf { it.isNotEmpty() },
                    ),
                ).map { dto ->
                    MemoryCorrectionExecutionSummary(
                        plan = dto.plan?.toDomain(),
                        storedCount = dto.execution?.storedIds?.size ?: 0,
                        supersededCount = dto.execution?.supersededTargets?.size ?: 0,
                        refreshedProfileCount = dto.execution?.refreshedProfiles?.size ?: 0,
                        error = dto.execution?.error.orEmpty(),
                    )
                }

        public suspend fun correctionPlans(
            limit: Int = 50,
            status: String? = null,
            scope: String? = null,
        ): ApiResult<List<MemoryCorrectionPlanSummary>> =
            personsApi
                .correctionPlans(
                    limit = limit,
                    status = status?.takeIf { it.isNotBlank() },
                    scope = scope?.takeIf { it.isNotBlank() },
                ).map { dto ->
                    dto.items.map { item ->
                        MemoryCorrectionPlanSummary(
                            planId = item.planId,
                            status = item.status,
                            scope = item.scope,
                            requestText = item.requestText,
                            targetPersonId = item.targetPersonId,
                            targetChatId = item.targetChatId,
                            confidence = item.confidence,
                            requestedBy = item.requestedBy,
                            reason = item.reason,
                            createdAtMillis = item.createdAt.toEpochMillisOrNull(),
                            executedAtMillis = item.executedAt.toEpochMillisOrNull(),
                        )
                    }
                }

        public suspend fun correctionPlan(planId: String): ApiResult<MemoryCorrectionPlanDetail?> =
            personsApi.correctionPlan(planId).map { dto -> dto.plan?.toDomain() }

        public suspend fun rollbackCorrectionPlan(
            planId: String,
            reason: String?,
        ): ApiResult<MemoryCorrectionRollbackSummary> =
            personsApi
                .rollbackCorrectionPlan(
                    planId = planId,
                    request = MemoryAuditRequestDto(reason = reason?.trim()?.takeIf { it.isNotEmpty() }, requestedBy = "maipanel"),
                ).map { dto ->
                    MemoryCorrectionRollbackSummary(
                        plan = dto.plan?.toDomain(),
                        storedDeletedCount = dto.rollback?.storedIdsDeleted?.size ?: 0,
                        restoredTargetCount = dto.rollback?.restoredTargets?.size ?: 0,
                        failureCount = dto.rollback?.restoreFailures?.size ?: 0,
                        restoredImageLinkCount = dto.rollback?.restoredImageLinkCount ?: 0,
                    )
                }

        // ------------------------------------------------------------------ 2. 自动反馈纠错（3 端点）

        public suspend fun feedbackCorrections(
            limit: Int = 50,
            status: String? = null,
            rollbackStatus: String? = null,
            query: String? = null,
        ): ApiResult<List<MemoryFeedbackSummary>> =
            personsApi
                .feedbackCorrections(
                    limit = limit,
                    status = status?.takeIf { it.isNotBlank() },
                    rollbackStatus = rollbackStatus?.takeIf { it.isNotBlank() },
                    query = query?.trim()?.takeIf { it.isNotEmpty() },
                ).map { dto ->
                    dto.items.map { item ->
                        MemoryFeedbackSummary(
                            taskId = item.taskId,
                            sessionId = item.sessionId,
                            queryText = item.queryText,
                            taskStatus = item.taskStatus,
                            decision = item.decision,
                            decisionConfidence = item.decisionConfidence,
                            feedbackMessageCount = item.feedbackMessageCount,
                            rollbackStatus = item.rollbackStatus,
                            affectedRelations = item.affectedCounts.relations,
                            affectedStaleParagraphs = item.affectedCounts.staleParagraphs,
                            createdAtMillis = item.createdAt.toEpochMillisOrNull(),
                        )
                    }
                }

        public suspend fun feedbackCorrection(taskId: Long): ApiResult<MemoryFeedbackDetail?> =
            personsApi.feedbackCorrection(taskId).map { dto ->
                val task = dto.task ?: return@map null
                MemoryFeedbackDetail(
                    summary =
                        MemoryFeedbackSummary(
                            taskId = task.taskId,
                            sessionId = task.sessionId,
                            queryText = task.queryText,
                            taskStatus = task.taskStatus,
                            decision = task.decision,
                            decisionConfidence = task.decisionConfidence,
                            feedbackMessageCount = task.feedbackMessageCount,
                            rollbackStatus = task.rollbackStatus,
                            affectedRelations = task.affectedCounts.relations,
                            affectedStaleParagraphs = task.affectedCounts.staleParagraphs,
                            createdAtMillis = task.createdAt.toEpochMillisOrNull(),
                        ),
                    querySnapshotDocument = task.querySnapshot?.let(::parseStructuredJsonFromElement),
                    decisionPayloadDocument = task.decisionPayload?.let(::parseStructuredJsonFromElement),
                    rollbackError = task.rollbackError,
                    rollbackReason = task.rollbackReason,
                    rolledBackAtMillis = task.rolledBackAt.toEpochMillisOrNull(),
                    actionLogs =
                        task.actionLogs.map { log ->
                            MemoryFeedbackActionLog(
                                actionType = log.actionType,
                                targetHash = log.targetHash,
                                reason = log.reason,
                                createdAtMillis = log.createdAt.toEpochMillisOrNull(),
                            )
                        },
                )
            }

        public suspend fun rollbackFeedbackCorrection(
            taskId: Long,
            reason: String?,
        ): ApiResult<Pair<Boolean, Int>> =
            personsApi
                .rollbackFeedbackCorrection(
                    taskId = taskId,
                    request = MemoryAuditRequestDto(reason = reason?.trim()?.takeIf { it.isNotEmpty() }, requestedBy = "maipanel"),
                ).map { dto ->
                    dto.alreadyRolledBack to (dto.result?.restoredRelationHashes?.size ?: 0)
                }

        // ------------------------------------------------------------------ 3. 状态维护与 V5 生命周期（12 端点）

        public suspend fun lifecycleStatus(
            target: String? = null,
            limit: Int? = 50,
        ): ApiResult<MemoryLifecycleOverview> =
            maintenanceApi.lifecycleStatus(target = target?.trim()?.takeIf { it.isNotEmpty() }, limit = limit).map { dto ->
                MemoryLifecycleOverview(
                    activeCount = dto.activeCount,
                    inactiveCount = dto.inactiveCount,
                    deletedCount = dto.deletedCount,
                    pinnedCount = dto.pinnedCount,
                    tempProtectedCount = dto.tempProtectedCount,
                    halfLifeHours = dto.config.halfLifeHours,
                    pruneThreshold = dto.config.pruneThreshold,
                    freezeDurationHours = dto.config.freezeDurationHours,
                    lastMaintenanceMillis = dto.lastMaintenanceAt.toEpochMillisOrNull(),
                    queriedTarget = dto.target,
                    items =
                        dto.items.map { item ->
                            MemoryLifecycleItem(
                                hash = item.hash,
                                subject = item.subject,
                                predicate = item.predicate,
                                objectName = item.objectName,
                                state = item.state,
                                isPinned = item.isPinned,
                                tempProtected = item.tempProtected,
                                protectedUntilMillis = item.protectedUntil.toEpochMillisOrNull(),
                                lastReinforcedMillis = item.lastReinforced.toEpochMillisOrNull(),
                                confidence = item.confidence,
                                retentionScore = item.retentionScore,
                                retentionStrength = item.retentionStrength,
                                reinforcementCount = item.reinforcementCount,
                                inactiveReason = item.inactiveReason,
                                deletedAtMillis = item.deletedAt.toEpochMillisOrNull(),
                            )
                        },
                )
            }

        public suspend fun reinforce(target: String): ApiResult<MemoryMaintenanceActionReceipt> =
            maintenanceApi.reinforce(MemoryMaintenanceTargetRequestDto(target = target.trim())).map { dto ->
                MemoryMaintenanceActionReceipt(
                    action = "reinforce",
                    affectedCount = dto.count,
                    hashes = dto.hashes,
                    detail = dto.message.orEmpty(),
                )
            }

        public suspend fun freeze(target: String): ApiResult<MemoryMaintenanceActionReceipt> =
            maintenanceApi.freeze(MemoryMaintenanceTargetRequestDto(target = target.trim())).map { dto ->
                MemoryMaintenanceActionReceipt(
                    action = "freeze",
                    affectedCount = dto.storedIds.size,
                    hashes = dto.storedIds,
                    detail = dto.message.orEmpty(),
                )
            }

        public suspend fun protect(
            target: String,
            hours: Double?,
        ): ApiResult<MemoryMaintenanceActionReceipt> =
            maintenanceApi.protect(MemoryMaintenanceTargetRequestDto(target = target.trim(), hours = hours)).map { dto ->
                MemoryMaintenanceActionReceipt(
                    action = "protect",
                    affectedCount = dto.storedIds.size,
                    hashes = dto.storedIds,
                    detail = dto.message.orEmpty(),
                )
            }

        public suspend fun restore(target: String): ApiResult<MemoryMaintenanceActionReceipt> =
            maintenanceApi.restore(MemoryMaintenanceTargetRequestDto(target = target.trim())).map { dto ->
                MemoryMaintenanceActionReceipt(
                    action = "restore",
                    affectedCount = dto.storedIds.size,
                    hashes = dto.storedIds,
                    detail = dto.message.orEmpty(),
                )
            }

        public suspend fun v5Reinforce(
            target: String,
            strength: Double = 1.0,
            reason: String = "",
        ): ApiResult<MemoryMaintenanceActionReceipt> =
            maintenanceApi
                .v5Reinforce(
                    MemoryLifecycleRequestDto(
                        target = target.trim(),
                        strength = strength,
                        reason = reason.trim(),
                        updatedBy = "maipanel",
                    ),
                ).map { dto ->
                    MemoryMaintenanceActionReceipt(
                        action = "v5_reinforce",
                        affectedCount = dto.count,
                        hashes = dto.hashes,
                        detail = dto.detail.orEmpty(),
                    )
                }

        public suspend fun weaken(
            target: String,
            strength: Double = 1.0,
            reason: String = "",
        ): ApiResult<MemoryMaintenanceActionReceipt> =
            maintenanceApi
                .weaken(
                    MemoryLifecycleRequestDto(
                        target = target.trim(),
                        strength = strength,
                        reason = reason.trim(),
                        updatedBy = "maipanel",
                    ),
                ).map { dto ->
                    MemoryMaintenanceActionReceipt(
                        action = "weaken",
                        affectedCount = dto.count,
                        hashes = dto.hashes,
                        detail = dto.detail.orEmpty(),
                    )
                }

        public suspend fun rememberForever(
            target: String,
            strength: Double = 1.0,
            reason: String = "",
        ): ApiResult<MemoryMaintenanceActionReceipt> =
            maintenanceApi
                .rememberForever(
                    MemoryLifecycleRequestDto(
                        target = target.trim(),
                        strength = strength,
                        reason = reason.trim(),
                        updatedBy = "maipanel",
                    ),
                ).map { dto ->
                    MemoryMaintenanceActionReceipt(
                        action = "remember_forever",
                        affectedCount = dto.count,
                        hashes = dto.hashes,
                        detail = dto.detail.orEmpty(),
                    )
                }

        public suspend fun forget(
            target: String,
            strength: Double = 1.0,
            reason: String = "",
        ): ApiResult<MemoryMaintenanceActionReceipt> =
            maintenanceApi
                .forget(
                    MemoryLifecycleRequestDto(
                        target = target.trim(),
                        strength = strength,
                        reason = reason.trim(),
                        updatedBy = "maipanel",
                    ),
                ).map { dto ->
                    MemoryMaintenanceActionReceipt(
                        action = "forget",
                        affectedCount = dto.count,
                        hashes = dto.hashes,
                        detail = dto.detail.orEmpty(),
                    )
                }

        public suspend fun v5Restore(
            target: String,
            reason: String = "",
        ): ApiResult<MemoryMaintenanceActionReceipt> =
            maintenanceApi
                .v5Restore(MemoryLifecycleRequestDto(target = target.trim(), reason = reason.trim(), updatedBy = "maipanel"))
                .map { dto ->
                    MemoryMaintenanceActionReceipt(
                        action = "v5_restore",
                        affectedCount = dto.restoredCount,
                        hashes = dto.restoredHashes,
                        detail = dto.status,
                    )
                }

        public suspend fun recycleBin(
            useV5: Boolean,
            limit: Int = 100,
        ): ApiResult<List<MemoryRecycleBinItem>> {
            val res = if (useV5) maintenanceApi.v5RecycleBin(limit) else maintenanceApi.recycleBin(limit)
            return res.map { dto ->
                dto.items.map { item ->
                    MemoryRecycleBinItem(
                        hash = item.hash,
                        subject = item.subject,
                        predicate = item.predicate,
                        objectName = item.objectName,
                        confidence = item.confidence,
                        retentionStrength = item.retentionStrength,
                        isPinned = item.isPinned,
                        reinforcementCount = item.reinforcementCount,
                        deletedAtMillis = item.deletedAt.toEpochMillisOrNull(),
                    )
                }
            }
        }

        // ------------------------------------------------------------------ 4. 两阶段删除、历史回溯与物理清理（6 端点）

        public suspend fun previewDelete(
            mode: String,
            selector: MemoryDeleteSelectorSpec,
        ): ApiResult<MemoryDeletePreview> =
            maintenanceApi
                .previewDelete(
                    MemoryDeleteRequestDto(
                        mode = mode,
                        selector = selector.toJsonElement(),
                        requestedBy = "maipanel",
                    ),
                ).map { dto ->
                    MemoryDeletePreview(
                        mode = dto.mode.ifBlank { mode },
                        selectorSummary = selector.summaryText(),
                        rawSelectorSpec = selector,
                        entitiesCount = dto.counts.entities,
                        relationsCount = dto.counts.relations,
                        paragraphsCount = dto.counts.paragraphs,
                        sourcesCount = dto.counts.sources,
                        totalItemCount = dto.itemCount,
                        items =
                            dto.items.map { item ->
                                MemoryDeletePreviewItem(
                                    itemType = item.itemType,
                                    itemHash = item.itemHash,
                                    itemKey = item.itemKey,
                                    label = item.label,
                                    preview = item.preview,
                                    source = item.source,
                                )
                            },
                    )
                }

        public suspend fun executeDelete(
            mode: String,
            selector: MemoryDeleteSelectorSpec,
            reason: String = "",
        ): ApiResult<MemoryDeleteExecuteReceipt> =
            maintenanceApi
                .executeDelete(
                    MemoryDeleteRequestDto(
                        mode = mode,
                        selector = selector.toJsonElement(),
                        reason = reason.trim(),
                        requestedBy = "maipanel",
                    ),
                ).map { dto ->
                    MemoryDeleteExecuteReceipt(
                        mode = dto.mode.ifBlank { mode },
                        operationId = dto.operationId,
                        deletedCount = dto.deletedCount,
                        deletedEntities = dto.deletedEntityCount,
                        deletedRelations = dto.deletedRelationCount,
                        deletedParagraphs = dto.deletedParagraphCount,
                        deletedSources = dto.deletedSourceCount,
                        deletedVectors = dto.deletedVectorCount,
                    )
                }

        public suspend fun deleteOperations(
            limit: Int = 50,
            mode: String? = null,
        ): ApiResult<List<MemoryDeleteOperationSummary>> =
            maintenanceApi.deleteOperations(limit = limit, mode = mode?.takeIf { it.isNotBlank() }).map { dto ->
                dto.items.map { op ->
                    MemoryDeleteOperationSummary(
                        operationId = op.operationId,
                        mode = op.mode,
                        status = op.status,
                        reason = op.reason,
                        requestedBy = op.requestedBy,
                        createdAtMillis = op.createdAt.toEpochMillisOrNull(),
                        restoredAtMillis = op.restoredAt.toEpochMillisOrNull(),
                        summaryPretty = op.summary?.let(::formatPrettyJsonElement).orEmpty(),
                    )
                }
            }

        public suspend fun deleteOperation(operationId: String): ApiResult<MemoryDeleteOperationSummary?> =
            maintenanceApi.deleteOperation(operationId).map { dto ->
                val op = dto.operation ?: return@map null
                MemoryDeleteOperationSummary(
                    operationId = op.operationId,
                    mode = op.mode,
                    status = op.status,
                    reason = op.reason,
                    requestedBy = op.requestedBy,
                    createdAtMillis = op.createdAt.toEpochMillisOrNull(),
                    restoredAtMillis = op.restoredAt.toEpochMillisOrNull(),
                    summaryPretty = op.summary?.let(::formatPrettyJsonElement).orEmpty(),
                    items =
                        op.items.map { item ->
                            MemoryDeleteOperationItem(
                                itemType = item.itemType,
                                itemHash = item.itemHash,
                                itemKey = item.itemKey,
                                payloadPretty = item.payload?.let(::formatPrettyJsonElement).orEmpty(),
                                createdAtMillis = item.createdAt.toEpochMillisOrNull(),
                            )
                        },
                )
            }

        public suspend fun restoreDelete(
            operationId: String,
            reason: String = "",
        ): ApiResult<MemoryDeleteRestoreReceipt> =
            maintenanceApi
                .restoreDelete(
                    MemoryDeleteRestoreRequestDto(
                        operationId = operationId,
                        reason = reason.trim(),
                        requestedBy = "maipanel",
                    ),
                ).map { dto ->
                    MemoryDeleteRestoreReceipt(
                        operationId = dto.operationId.ifBlank { operationId },
                        status = dto.status,
                        restoredEntities = dto.restoredEntities.size,
                        restoredParagraphs = dto.restoredParagraphs.size,
                        restoredRelations = dto.restoredRelationCount.coerceAtLeast(dto.restoredRelations.size),
                        failureCount = dto.failures.size + dto.relationFailures.size,
                    )
                }

        public suspend fun purgeDeleted(
            graceHours: Double? = null,
            limit: Int = 1000,
        ): ApiResult<MemoryDeletePurgeReceipt> =
            maintenanceApi.purgeDeleted(MemoryDeletePurgeRequestDto(graceHours = graceHours, limit = limit)).map { dto ->
                MemoryDeletePurgeReceipt(
                    graceHours = dto.graceHours,
                    purgedRelations = dto.purgedCounts.relations,
                    purgedParagraphs = dto.purgedCounts.paragraphs,
                    purgedEntities = dto.purgedCounts.entities,
                    skippedWithoutSnapshot =
                        dto.skippedWithoutSnapshot.relation +
                            dto.skippedWithoutSnapshot.paragraph +
                            dto.skippedWithoutSnapshot.entity,
                )
            }

        // ------------------------------------------------------------------ 5. 情景记忆（7 端点）

        public suspend fun episodes(
            query: String? = null,
            limit: Int? = 60,
            source: String? = null,
            personId: String? = null,
            platform: String? = null,
            userId: String? = null,
            timeStart: Double? = null,
            timeEnd: Double? = null,
        ): ApiResult<List<MemoryEpisodeItem>> =
            graphApi
                .episodes(
                    query = query?.trim()?.takeIf { it.isNotEmpty() },
                    limit = limit,
                    source = source?.trim()?.takeIf { it.isNotEmpty() },
                    personId = personId?.trim()?.takeIf { it.isNotEmpty() },
                    platform = platform?.trim()?.takeIf { it.isNotEmpty() },
                    userId = userId?.trim()?.takeIf { it.isNotEmpty() },
                    timeStart = timeStart,
                    timeEnd = timeEnd,
                ).map { dto -> dto.items.map(MemoryEpisodeDto::toDomain) }

        public suspend fun episode(episodeId: String): ApiResult<MemoryEpisodeDetail?> =
            graphApi.episode(episodeId).map { dto ->
                val ep = dto.episode ?: return@map null
                MemoryEpisodeDetail(
                    item = ep.toDomain(),
                    paragraphs =
                        ep.paragraphs.map { p ->
                            MemoryEpisodeParagraph(
                                hash = p.hash,
                                content = p.content,
                                source = p.source,
                                position = p.position,
                                createdAtMillis = p.createdAt.toEpochMillisOrNull(),
                            )
                        },
                )
            }

        public suspend fun episodeStatus(limit: Int = 50): ApiResult<MemoryEpisodeQueueStatus> =
            graphApi.episodeStatus(limit = limit).map { dto ->
                MemoryEpisodeQueueStatus(
                    pending = dto.counts.pending,
                    running = dto.counts.running,
                    done = dto.counts.done,
                    failed = dto.counts.failed,
                    total = dto.counts.total,
                    runningSources = dto.running.map { it.source },
                    failedItems = dto.failed.map { it.source to it.lastError.orEmpty() },
                )
            }

        public suspend fun processPendingEpisodes(
            limit: Int = 20,
            maxRetry: Int = 3,
        ): ApiResult<MemoryEpisodeRebuildSummary> =
            graphApi
                .processPendingEpisodes(MemoryEpisodeProcessPendingRequestDto(limit = limit, maxRetry = maxRetry))
                .map { dto ->
                    MemoryEpisodeRebuildSummary(
                        processed = dto.processed,
                        rebuilt = dto.rebuilt,
                        superseded = dto.superseded,
                        failed = dto.failed,
                        episodeCount = dto.episodeCount,
                        unfinished = dto.unfinished,
                    )
                }

        public suspend fun rebuildEpisodes(
            source: String = "",
            sources: List<String> = emptyList(),
            all: Boolean = false,
        ): ApiResult<MemoryEpisodeRebuildSummary> =
            graphApi
                .rebuildEpisodes(MemoryEpisodeRebuildRequestDto(source = source.trim(), sources = sources, all = all))
                .map { dto ->
                    MemoryEpisodeRebuildSummary(
                        processed = dto.processed,
                        rebuilt = dto.rebuilt,
                        superseded = dto.superseded,
                        failed = dto.failed,
                        episodeCount = dto.episodeCount,
                        unfinished = dto.unfinished,
                    )
                }

        public suspend fun episodeBackfill(): ApiResult<MemoryEpisodeBackfillInfo> =
            graphApi.episodeBackfill().map { dto ->
                MemoryEpisodeBackfillInfo(
                    dryRun = dto.dryRun,
                    candidates = dto.candidates,
                    discarded = dto.discarded,
                    activeSkipped = dto.activeSkipped,
                    byStatus = dto.byStatus,
                    sampleSources = dto.sampleSources,
                )
            }

        public suspend fun discardEpisodeBackfill(): ApiResult<MemoryEpisodeBackfillInfo> =
            graphApi.discardEpisodeBackfill().map { dto ->
                MemoryEpisodeBackfillInfo(
                    dryRun = dto.dryRun,
                    candidates = dto.candidates,
                    discarded = dto.discarded,
                    activeSkipped = dto.activeSkipped,
                    byStatus = dto.byStatus,
                    sampleSources = dto.sampleSources,
                )
            }

        // ------------------------------------------------------------------ 6. 检索调优（12 端点）

        public suspend fun tuningSettings(): ApiResult<MemoryTuningSettings> =
            tuningApi.settings().map { dto -> dto.settings?.toDomain() ?: MemoryTuningSettings() }

        public suspend fun tuningProfile(): ApiResult<MemoryTuningProfileOverview> =
            tuningApi.profile().map { dto ->
                val runtime = dto.runtimeProfile ?: dto.profile
                val persistable = dto.persistableProfile ?: dto.profile
                MemoryTuningProfileOverview(
                    toml = dto.toml,
                    comparisons = buildTuningComparisons(runtime = runtime, persistable = persistable),
                    settings = dto.settings?.toDomain(),
                    rawProfileJson =
                        runtime?.let { ContractPrettyJson.encodeToString(MemoryTuningProfileDto.serializer(), it) }
                            ?: "{}",
                )
            }

        public suspend fun exportTuningProfile(): ApiResult<String> = tuningApi.exportProfile().map { dto -> dto.toml }

        public suspend fun applyTuningProfile(
            rawJson: String,
            reason: String?,
            validate: Boolean = true,
        ): ApiResult<Boolean> {
            val parsed =
                try {
                    ContractJson.parseToJsonElement(rawJson) as? JsonObject
                } catch (_: SerializationException) {
                    null
                } catch (_: IllegalArgumentException) {
                    null
                }
                    ?: return ApiResult.Failure(
                        ApiError.Contract(
                            request = RequestSummary(method = "POST", pathTemplate = "/api/webui/memory/retrieval_tuning/profile/apply"),
                            reason = "调优参数 JSON 格式无效，须为对象结构",
                        ),
                    )
            return tuningApi
                .applyProfile(
                    MemoryTuningProfileApplyRequestDto(
                        profile = parsed,
                        reason = reason?.trim()?.takeIf { it.isNotEmpty() },
                        validate = validate,
                    ),
                ).map { dto -> dto.validationPassed }
        }

        public suspend fun rollbackTuningProfile(): ApiResult<Boolean> = tuningApi.rollbackProfile().map { dto -> dto.runtimeRebuilt }

        public suspend fun tuningTasks(limit: Int = 50): ApiResult<List<MemoryTuningTaskSummary>> =
            tuningApi.tasks(limit = limit).map { dto -> dto.items.map(MemoryTuningTaskSummaryDto::toDomain) }

        public suspend fun createTuningTask(
            objective: String,
            intensity: String,
            rounds: Int?,
            sampleSize: Int?,
            topKEval: Int?,
            llmEnabled: Boolean?,
        ): ApiResult<MemoryTuningTaskSummary?> =
            tuningApi
                .createTask(
                    MemoryTuningTaskCreateRequestDto(
                        objective = objective.takeIf { it.isNotBlank() },
                        intensity = intensity.takeIf { it.isNotBlank() },
                        rounds = rounds,
                        sampleSize = sampleSize,
                        topKEval = topKEval,
                        llmEnabled = llmEnabled,
                    ),
                ).map { dto -> dto.task?.toDomain() }

        public suspend fun tuningTask(taskId: String): ApiResult<MemoryTuningTaskDetail?> =
            tuningApi.task(taskId = taskId, includeRounds = false).map { dto ->
                val task = dto.task ?: return@map null
                MemoryTuningTaskDetail(
                    summary =
                        MemoryTuningTaskSummary(
                            taskId = task.taskId,
                            status = task.status,
                            progress = task.progress,
                            objective = task.objective,
                            intensity = task.intensity,
                            roundsTotal = task.roundsTotal,
                            roundsDone = task.roundsDone,
                            bestScore = task.bestScore,
                            recommended = task.recommended,
                            taskError = task.taskError,
                            createdAtMillis = task.createdAt.toEpochMillisOrNull(),
                            finishedAtMillis = task.finishedAt.toEpochMillisOrNull(),
                        ),
                    baselineMetrics = task.baselineMetrics.toFlatStringMap(),
                    bestMetrics = task.bestMetrics.toFlatStringMap(),
                    validationSummaryPretty = formatPrettyJsonElement(task.validationSummary),
                    applyLogCount = task.applyLog.size,
                )
            }

        public suspend fun tuningRounds(
            taskId: String,
            offset: Int = 0,
            limit: Int = 50,
        ): ApiResult<MemoryTuningRoundsPage> =
            tuningApi.rounds(taskId = taskId, offset = offset, limit = limit).map { dto ->
                MemoryTuningRoundsPage(
                    total = dto.total,
                    offset = dto.offset,
                    limit = dto.limit,
                    items =
                        dto.items.map { round ->
                            MemoryTuningRoundItem(
                                roundIndex = round.roundIndex,
                                score = round.score,
                                latencyMs = round.latencyMs,
                                metrics = round.metrics.toFlatStringMap(),
                                createdAtMillis = round.createdAt.toEpochMillisOrNull(),
                            )
                        },
                )
            }

        public suspend fun cancelTuningTask(taskId: String): ApiResult<MemoryTuningTaskSummary?> =
            tuningApi.cancelTask(taskId).map { dto -> dto.task?.toDomain() }

        public suspend fun applyBestTuning(
            taskId: String,
            persist: Boolean,
            validate: Boolean,
        ): ApiResult<Pair<Boolean, String?>> =
            tuningApi
                .applyBest(
                    taskId = taskId,
                    request = MemoryTuningApplyBestRequestDto(persist = persist, validate = validate),
                ).map { dto -> dto.persisted to dto.persistError }

        public suspend fun tuningReport(
            taskId: String,
            format: String = "md",
        ): ApiResult<String> = tuningApi.report(taskId = taskId, format = format).map { dto -> dto.content }
    }

private fun MemoryCorrectionPlanDto.toDomain(): MemoryCorrectionPlanDetail =
    MemoryCorrectionPlanDetail(
        summary =
            MemoryCorrectionPlanSummary(
                planId = planId,
                status = status,
                scope = scope,
                requestText = requestText,
                targetPersonId = targetPersonId,
                targetChatId = targetChatId,
                confidence = confidence,
                requestedBy = requestedBy,
                reason = reason,
                createdAtMillis = createdAt.toEpochMillisOrNull(),
                executedAtMillis = executedAt.toEpochMillisOrNull(),
            ),
        riskLevel = plan?.riskLevel.orEmpty(),
        requiresConfirmation = requiresConfirmation,
        candidates =
            preview?.candidates.orEmpty().map { c ->
                MemoryCorrectionCandidateItem(
                    candidateId = c.candidateId,
                    targetType = c.targetType,
                    hash = c.hash,
                    content = c.content,
                    source = c.source,
                    score = c.score,
                )
            },
        operations =
            (plan?.operations ?: preview?.operations).orEmpty().map { op ->
                MemoryCorrectionOperationItem(
                    action = op.action,
                    targetType = op.targetType.orEmpty(),
                    hash = op.hash.orEmpty(),
                    text = op.text.orEmpty(),
                    personId = op.personId.orEmpty(),
                    reason = op.reason,
                )
            },
        cascade = preview?.cascadePreview?.toDomain() ?: MemoryCorrectionCascadeSummary(),
        previewReason = preview?.reason ?: plan?.reason.orEmpty(),
        executionError = execution?.error.orEmpty(),
    )

private fun io.github.chinokou.maipanel.core.contract.memory.MemoryCorrectionCascadePreviewDto.toDomain(): MemoryCorrectionCascadeSummary =
    MemoryCorrectionCascadeSummary(
        relationsTotal = counts.relations,
        markInactive = counts.relationsMarkInactive,
        markStaleEvidence = counts.relationsMarkStaleEvidence,
        skippedProtected = counts.relationsSkippedProtected,
        entitiesTotal = counts.entities,
        relations =
            relations.map { obj ->
                MemoryCorrectionCascadeRelation(
                    action = obj.strField("action"),
                    subject = obj.strField("subject"),
                    predicate = obj.strField("predicate"),
                    objectName = obj.strField("object").ifBlank { obj.strField("object_name") },
                    relationHash = obj.strField("relation_hash").ifBlank { obj.strField("hash") },
                )
            },
        entityNames =
            entities.mapNotNull { obj ->
                obj.strField("name").ifBlank { obj.strField("entity_hash") }.takeIf { it.isNotBlank() }
            },
    )

private fun JsonObject.strField(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

private fun MemoryEpisodeDto.toDomain(): MemoryEpisodeItem =
    MemoryEpisodeItem(
        episodeId = episodeId,
        source = source,
        title = title,
        summary = summary,
        paragraphCount = paragraphCount,
        eventStartMillis = eventTimeStart.toEpochMillisOrNull(),
        eventEndMillis = eventTimeEnd.toEpochMillisOrNull(),
        participants = participants,
        keywords = keywords,
        personId = personId,
        personName = personName,
        updatedAtMillis = updatedAt.toEpochMillisOrNull(),
    )

private fun MemoryTuningSettingsDto.toDomain(): MemoryTuningSettings =
    MemoryTuningSettings(
        enabled = enabled,
        pollIntervalMs = pollIntervalMs.coerceAtLeast(1_500),
        maxQueueSize = maxQueueSize,
        defaultObjective = defaultObjective,
        defaultIntensity = defaultIntensity,
        defaultRounds = defaultRounds,
        defaultTopKEval = defaultTopKEval,
        defaultSampleSize = defaultSampleSize,
    )

private fun MemoryTuningTaskSummaryDto.toDomain(): MemoryTuningTaskSummary =
    MemoryTuningTaskSummary(
        taskId = taskId,
        status = status,
        progress = progress,
        objective = objective,
        intensity = intensity,
        roundsTotal = roundsTotal,
        roundsDone = roundsDone,
        bestScore = bestScore,
        recommended = recommended,
        taskError = taskError,
        createdAtMillis = createdAt.toEpochMillisOrNull(),
        finishedAtMillis = finishedAt.toEpochMillisOrNull(),
    )

private fun MemoryDeleteSelectorSpec.toJsonElement(): JsonElement =
    when (this) {
        is MemoryDeleteSelectorSpec.QueryText -> {
            JsonPrimitive(query)
        }

        is MemoryDeleteSelectorSpec.Hashes -> {
            JsonObject(
                buildMap {
                    put("hashes", JsonArray(hashes.map(::JsonPrimitive)))
                    if (includeSupportingParagraphs) {
                        put("include_supporting_paragraphs", JsonPrimitive(true))
                    }
                },
            )
        }

        is MemoryDeleteSelectorSpec.Sources -> {
            JsonObject(mapOf("sources" to JsonArray(sources.map(::JsonPrimitive))))
        }

        is MemoryDeleteSelectorSpec.EntityNames -> {
            JsonObject(
                buildMap {
                    put("names", JsonArray(names.map(::JsonPrimitive)))
                    if (includeSupportingParagraphs) {
                        put("include_supporting_paragraphs", JsonPrimitive(true))
                    }
                },
            )
        }
    }

private fun MemoryDeleteSelectorSpec.summaryText(): String =
    when (this) {
        is MemoryDeleteSelectorSpec.QueryText -> "检索条件：$query"
        is MemoryDeleteSelectorSpec.Hashes -> "指定对象：${hashes.size} 项"
        is MemoryDeleteSelectorSpec.Sources -> "指定来源：${sources.size} 项"
        is MemoryDeleteSelectorSpec.EntityNames -> "指定实体：${names.joinToString(", ")}"
    }

private fun JsonObject.toFlatStringMap(): Map<String, String> =
    entries.associate { (k, v) ->
        k to ((v as? JsonPrimitive)?.contentOrNull ?: v.toString())
    }

internal fun buildTuningComparisons(
    runtime: MemoryTuningProfileDto?,
    persistable: MemoryTuningProfileDto?,
): List<MemoryTuningParamComparison> {
    if (runtime == null && persistable == null) return emptyList()
    val r = runtime ?: MemoryTuningProfileDto()
    val p = persistable ?: MemoryTuningProfileDto()
    val rows =
        listOf(
            Triple("retrieval.top_k_paragraphs", r.retrieval.topKParagraphs.toString(), p.retrieval.topKParagraphs.toString()),
            Triple("retrieval.top_k_relations", r.retrieval.topKRelations.toString(), p.retrieval.topKRelations.toString()),
            Triple("retrieval.top_k_final", r.retrieval.topKFinal.toString(), p.retrieval.topKFinal.toString()),
            Triple("retrieval.alpha", "%.3f".format(r.retrieval.alpha), "%.3f".format(p.retrieval.alpha)),
            Triple("retrieval.enable_ppr", r.retrieval.enablePpr.toString(), p.retrieval.enablePpr.toString()),
            Triple("retrieval.sparse.mode", r.retrieval.sparse.mode, p.retrieval.sparse.mode),
            Triple("retrieval.fusion.method", r.retrieval.fusion.method, p.retrieval.fusion.method),
            Triple(
                "retrieval.fusion.rrf_k",
                r.retrieval.fusion.rrfK
                    .toString(),
                p.retrieval.fusion.rrfK
                    .toString(),
            ),
            Triple("retrieval.vector_pools.mode", r.retrieval.vectorPools.mode, p.retrieval.vectorPools.mode),
            Triple("threshold.min_threshold", "%.3f".format(r.threshold.minThreshold), "%.3f".format(p.threshold.minThreshold)),
            Triple("threshold.max_threshold", "%.3f".format(r.threshold.maxThreshold), "%.3f".format(p.threshold.maxThreshold)),
            Triple("threshold.min_results", r.threshold.minResults.toString(), p.threshold.minResults.toString()),
        )
    return rows.map { (key, rv, pv) ->
        MemoryTuningParamComparison(
            key = key,
            runtimeValue = rv,
            persistableValue = pv,
            differs = rv != pv,
        )
    }
}
