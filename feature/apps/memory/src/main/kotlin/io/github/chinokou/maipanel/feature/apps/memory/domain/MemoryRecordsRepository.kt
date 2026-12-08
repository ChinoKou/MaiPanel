package io.github.chinokou.maipanel.feature.apps.memory.domain

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.map
import io.github.chinokou.maipanel.core.contract.formatPrettyJsonElement
import io.github.chinokou.maipanel.core.contract.memory.FactAuditRequestDto
import io.github.chinokou.maipanel.core.contract.memory.FactClaimDto
import io.github.chinokou.maipanel.core.contract.memory.FactCreateRequestDto
import io.github.chinokou.maipanel.core.contract.memory.FactUpdateRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryRecordDetailResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryRecordDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryRecordsApi
import io.github.chinokou.maipanel.core.contract.memory.SourceBatchDeleteRequestDto
import io.github.chinokou.maipanel.core.contract.memory.SourceDeleteRequestDto
import io.github.chinokou.maipanel.core.contract.memory.parseEpochSeconds
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.SessionController
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import javax.inject.Inject
import javax.inject.Singleton

/** 记忆记录检索、聚合查询、结构化事实账本与来源管理仓储（覆盖 `MemoryRecordsApi` 全部 13 个端点中的 12 个与时间线共用接口）。 */
@Singleton
public class MemoryRecordsRepository
    @Inject
    constructor(
        private val sessionController: SessionController,
    ) {
        private fun activeSession(): BackendSession = sessionController.activeSession.value ?: error("记忆记录仓库要求当前存在活跃的 BackendSession")

        private val recordsApi: MemoryRecordsApi
            get() = activeSession().api(MemoryRecordsApi::class)

        public suspend fun searchRecords(
            query: String? = null,
            types: Set<MemoryRecordKind> = emptySet(),
            limit: Int? = null,
            includeInactive: Boolean? = null,
        ): ApiResult<MemoryRecordSearchResult> {
            val typesParam =
                types
                    .filter { it != MemoryRecordKind.Unknown }
                    .takeIf { it.isNotEmpty() }
                    ?.joinToString(",") { it.wireValue }
            return recordsApi
                .searchRecords(
                    query = query?.trim()?.takeIf { it.isNotEmpty() },
                    types = typesParam,
                    limit = limit,
                    includeInactive = includeInactive,
                ).map { dto ->
                    MemoryRecordSearchResult(
                        query = dto.query,
                        includeInactive = dto.includeInactive,
                        count = dto.count,
                        counts =
                            MemoryRecordSearchCounts(
                                paragraph = dto.counts.paragraph,
                                entity = dto.counts.entity,
                                relation = dto.counts.relation,
                                fact = dto.counts.fact,
                                episode = dto.counts.episode,
                            ),
                        items = dto.items.map(MemoryRecordDto::toDomain),
                    )
                }
        }

        public suspend fun aggregateQuery(
            query: String? = null,
            limit: Int? = null,
            chatId: String? = null,
            personId: String? = null,
            timeStart: Double? = null,
            timeEnd: Double? = null,
        ): ApiResult<MemoryAggregateResult> =
            recordsApi
                .aggregateQuery(
                    query = query?.trim()?.takeIf { it.isNotEmpty() },
                    limit = limit,
                    chatId = chatId?.trim()?.takeIf { it.isNotEmpty() },
                    personId = personId?.trim()?.takeIf { it.isNotEmpty() },
                    timeStart = timeStart,
                    timeEnd = timeEnd,
                ).map { dto ->
                    MemoryAggregateResult(
                        summary = dto.summary,
                        filtered = dto.filtered,
                        hits =
                            dto.hits.map { hit ->
                                MemoryAggregateHit(
                                    content = hit.content,
                                    score = hit.score,
                                    type = hit.type,
                                    source = hit.source,
                                    hash = hit.hash,
                                    episodeId = hit.episodeId,
                                    title = hit.title,
                                    metadataPretty = formatPrettyJsonElement(hit.metadata),
                                )
                            },
                    )
                }

        public suspend fun recordDetail(
            recordType: String,
            recordId: String,
            limit: Int? = null,
        ): ApiResult<MemoryRecordDetail> {
            val baseRes = recordsApi.recordDetail(recordType = recordType, recordId = recordId, limit = limit)
            return when (baseRes) {
                is ApiResult.Failure -> {
                    baseRes
                }

                is ApiResult.Success -> {
                    val dto: MemoryRecordDetailResponseDto = baseRes.value
                    val factClaim: MemoryFactClaim? =
                        if (recordType.equals("fact", ignoreCase = true)) {
                            when (val claimRes = recordsApi.factClaim(recordId)) {
                                is ApiResult.Success -> claimRes.value.claim?.toDomain()
                                is ApiResult.Failure -> null
                            }
                        } else {
                            null
                        }
                    val primaryRecord =
                        dto.record?.toDomain()
                            ?: MemoryRecordItem(
                                type = MemoryRecordKind.fromWire(recordType),
                                rawType = recordType,
                                id = recordId,
                                title = recordId,
                                summary = "",
                                source = "",
                                sourceLabel = "",
                                status = "",
                                createdAtMillis = null,
                                updatedAtMillis = null,
                                metadataPretty = "{}",
                            )
                    ApiResult.Success(
                        MemoryRecordDetail(
                            record = primaryRecord,
                            relatedParagraphs =
                                dto.related.paragraphs
                                    .distinctBy { it.id }
                                    .map(MemoryRecordDto::toDomain),
                            relatedEntities =
                                dto.related.entities
                                    .distinctBy { it.id }
                                    .map(MemoryRecordDto::toDomain),
                            relatedRelations =
                                dto.related.relations
                                    .distinctBy { it.id }
                                    .map(MemoryRecordDto::toDomain),
                            relatedFacts =
                                dto.related.facts
                                    .distinctBy { it.id }
                                    .map(MemoryRecordDto::toDomain),
                            relatedEpisodes =
                                dto.related.episodes.map { ep ->
                                    MemoryRecordEpisodeRef(
                                        id = ep.id,
                                        title = ep.title,
                                        summary = ep.summary,
                                        source = ep.source,
                                        paragraphCount = ep.paragraphCount,
                                        eventStartMillis = ep.eventTimeStart.toEpochMillisOrNull(),
                                        eventEndMillis = ep.eventTimeEnd.toEpochMillisOrNull(),
                                        updatedAtMillis = ep.updatedAt.toEpochMillisOrNull(),
                                    )
                                },
                            relatedProfiles =
                                dto.related.profiles.map { prof ->
                                    MemoryRecordProfileRef(
                                        personId = prof.personId,
                                        profileVersion = prof.profileVersion,
                                        profileText = prof.profileText,
                                        updatedAtMillis = prof.updatedAt.toEpochMillisOrNull(),
                                        sourceNote = prof.sourceNote,
                                    )
                                },
                            factEvidence =
                                dto.factEvidence.map { ev ->
                                    MemoryRecordFactEvidence(
                                        evidenceType = ev.evidenceType,
                                        evidenceId = ev.evidenceId,
                                        stance = ev.stance,
                                        weight = ev.weight,
                                        observedAtMillis = ev.observedAt.toEpochMillisOrNull(),
                                        metadataPretty = formatPrettyJsonElement(ev.metadata),
                                    )
                                },
                            factTransitions =
                                dto.factTransitions.map { tr ->
                                    MemoryRecordFactTransition(
                                        transitionId = tr.transitionId,
                                        oldClaimId = tr.oldClaimId,
                                        newClaimId = tr.newClaimId,
                                        transitionType = tr.transitionType,
                                        reason = tr.reason,
                                        evidenceType = tr.evidenceType,
                                        evidenceId = tr.evidenceId,
                                        createdAtMillis = tr.createdAt.toEpochMillisOrNull(),
                                    )
                                },
                            graphJobs =
                                dto.projection.graphJobs.map { job ->
                                    MemoryRecordGraphJob(
                                        relationHash = job.relationHash,
                                        desiredActive = job.desiredActive,
                                        status = job.status,
                                        attemptCount = job.attemptCount,
                                        lastError = job.lastError,
                                        updatedAtMillis = job.updatedAt.toEpochMillisOrNull(),
                                    )
                                },
                            graphPendingCount = dto.projection.graphPendingCount,
                            availableActions = dto.availableActions.toSet(),
                            factClaim = factClaim,
                        ),
                    )
                }
            }
        }

        public suspend fun factClaims(
            scopeId: String,
            scopeType: String? = "person",
            statuses: String? = null,
            limit: Int? = null,
        ): ApiResult<List<MemoryFactClaim>> =
            recordsApi
                .factClaims(
                    scopeId = scopeId.trim(),
                    scopeType = scopeType,
                    statuses = statuses?.takeIf { it.isNotBlank() },
                    limit = limit,
                ).map { dto -> dto.items.map(FactClaimDto::toDomain) }

        public suspend fun factClaim(claimId: String): ApiResult<MemoryFactClaim?> =
            recordsApi.factClaim(claimId).map { dto -> dto.claim?.toDomain() }

        public suspend fun createFactClaim(draft: MemoryFactDraft): ApiResult<MemoryFactMutationResult> =
            recordsApi
                .createFactClaim(
                    FactCreateRequestDto(
                        scopeType = draft.scopeType,
                        scopeId = draft.scopeId.trim(),
                        factKey = draft.factKey.trim(),
                        valueText = draft.valueText.trim(),
                        polarity = draft.polarity,
                        cardinality = draft.cardinality,
                        stability = draft.stability,
                        profileSection = draft.profileSection,
                        authority = draft.authority,
                        confidence = draft.confidence,
                        validFrom = draft.validFromEpochSec,
                        validTo = draft.validToEpochSec,
                        reason = draft.reason.trim().takeIf { it.isNotEmpty() },
                        updatedBy = "maipanel",
                    ),
                ).map { dto ->
                    MemoryFactMutationResult(
                        claim = dto.claim?.toDomain(),
                        refreshQueued = dto.refreshQueued,
                    )
                }

        public suspend fun updateFactClaim(
            claimId: String,
            draft: MemoryFactDraft,
        ): ApiResult<MemoryFactMutationResult> =
            recordsApi
                .updateFactClaim(
                    claimId = claimId,
                    request =
                        FactUpdateRequestDto(
                            factKey = draft.factKey.trim(),
                            valueText = draft.valueText.trim(),
                            polarity = draft.polarity,
                            cardinality = draft.cardinality,
                            stability = draft.stability,
                            profileSection = draft.profileSection,
                            authority = draft.authority,
                            confidence = draft.confidence,
                            validFrom = draft.validFromEpochSec,
                            validTo = draft.validToEpochSec,
                            reason = draft.reason.trim().takeIf { it.isNotEmpty() },
                            updatedBy = "maipanel",
                        ),
                ).map { dto ->
                    MemoryFactMutationResult(
                        claim = dto.claim?.toDomain(),
                        previousClaimId = dto.previousClaimId,
                        replaced = dto.replaced,
                        refreshQueued = dto.refreshQueued,
                    )
                }

        public suspend fun retractFactClaim(
            claimId: String,
            reason: String?,
        ): ApiResult<MemoryFactMutationResult> =
            recordsApi
                .retractFactClaim(
                    claimId = claimId,
                    request = FactAuditRequestDto(reason = reason?.trim()?.takeIf { it.isNotEmpty() }, requestedBy = "maipanel"),
                ).map { dto ->
                    MemoryFactMutationResult(claim = dto.claim?.toDomain(), refreshQueued = dto.refreshQueued)
                }

        public suspend fun restoreFactClaim(
            claimId: String,
            reason: String?,
        ): ApiResult<MemoryFactMutationResult> =
            recordsApi
                .restoreFactClaim(
                    claimId = claimId,
                    request = FactAuditRequestDto(reason = reason?.trim()?.takeIf { it.isNotEmpty() }, requestedBy = "maipanel"),
                ).map { dto ->
                    MemoryFactMutationResult(claim = dto.claim?.toDomain(), refreshQueued = dto.refreshQueued)
                }

        public suspend fun sources(): ApiResult<List<MemorySourceItem>> =
            recordsApi.sources().map { dto ->
                dto.items.map { item ->
                    MemorySourceItem(
                        source = item.source,
                        count = item.count,
                        paragraphCount = item.paragraphCount,
                        lastUpdatedMillis = item.lastUpdated.toEpochMillisOrNull(),
                        episodeRebuildBlocked = item.episodeRebuildBlocked,
                        sourceKind = item.sourceKind,
                        chatId = item.chatId,
                        chatName = item.chatName,
                        personId = item.personId,
                        personName = item.personName,
                    )
                }
            }

        public suspend fun deleteSource(source: String): ApiResult<MemorySourceDeleteReceipt> =
            recordsApi.deleteSource(SourceDeleteRequestDto(source = source)).map { dto ->
                MemorySourceDeleteReceipt(
                    mode = dto.mode,
                    operationId = dto.operationId,
                    deletedCount = dto.deletedCount,
                    deletedEntityCount = dto.deletedEntityCount,
                    deletedRelationCount = dto.deletedRelationCount,
                    deletedParagraphCount = dto.deletedParagraphCount,
                    deletedSourceCount = dto.deletedSourceCount,
                    deletedVectorCount = dto.deletedVectorCount,
                )
            }

        public suspend fun deleteSources(sources: List<String>): ApiResult<MemorySourceDeleteReceipt> =
            recordsApi.deleteSources(SourceBatchDeleteRequestDto(sources = sources)).map { dto ->
                MemorySourceDeleteReceipt(
                    mode = dto.mode,
                    operationId = dto.operationId,
                    deletedCount = dto.deletedCount,
                    deletedEntityCount = dto.deletedEntityCount,
                    deletedRelationCount = dto.deletedRelationCount,
                    deletedParagraphCount = dto.deletedParagraphCount,
                    deletedSourceCount = dto.deletedSourceCount,
                    deletedVectorCount = dto.deletedVectorCount,
                )
            }
    }

internal fun Double?.toEpochMillisOrNull(): Long? = parseEpochSeconds(this)?.toEpochMilli()

internal fun MemoryRecordDto.toDomain(): MemoryRecordItem {
    val flatMeta =
        metadata.entries
            .mapNotNull { (k, v) ->
                val text = (v as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
                k to text
            }.toMap()
    return MemoryRecordItem(
        type = MemoryRecordKind.fromWire(type),
        rawType = type,
        id = id,
        title = title,
        summary = summary,
        source = source,
        sourceLabel = sourceLabel.ifBlank { source },
        status = status,
        createdAtMillis = createdAt.toEpochMillisOrNull(),
        updatedAtMillis = updatedAt.toEpochMillisOrNull(),
        metadataPretty = formatPrettyJsonElement(metadata),
        metadataFields = flatMeta,
    )
}

internal fun FactClaimDto.toDomain(): MemoryFactClaim =
    MemoryFactClaim(
        claimId = claimId,
        scopeType = scopeType,
        scopeId = scopeId,
        factKey = factKey,
        valueText = valueText,
        valueNormalized = valueNormalized,
        polarity = polarity,
        cardinality = cardinality,
        conflictGroup = conflictGroup,
        stability = stability,
        profileSection = profileSection,
        authority = authority,
        status = status,
        confidence = confidence,
        validFromMillis = validFrom.toEpochMillisOrNull(),
        validToMillis = validTo.toEpochMillisOrNull(),
        firstObservedMillis = firstObservedAt.toEpochMillisOrNull(),
        lastConfirmedMillis = lastConfirmedAt.toEpochMillisOrNull(),
        createdAtMillis = createdAt.toEpochMillisOrNull(),
        updatedAtMillis = updatedAt.toEpochMillisOrNull(),
    )
