package io.github.chinokou.maipanel.feature.apps.memory.domain

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.map
import io.github.chinokou.maipanel.core.contract.formatPrettyJsonElement
import io.github.chinokou.maipanel.core.contract.memory.MemoryEvidenceGraphDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphApi
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphEdgeCreateRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphEdgeDeleteRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphEdgeDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphEdgeWeightRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphNodeCreateRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphNodeDeleteRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphNodeRenameRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphParagraphDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphRelationDetailDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageApi
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageAssetDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageContentEndpoint
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageObservationRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageStatusResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryRecordsApi
import io.github.chinokou.maipanel.core.contract.memory.MemoryTimelineJumpTargetDto
import io.github.chinokou.maipanel.core.contract.parseStructuredJsonFromElement
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.SessionController
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import javax.inject.Inject
import javax.inject.Singleton

/** 记忆流时间线、图片记忆（15 端点）与知识图谱（11 端点）仓储。 */
@Singleton
public class MemoryExploreRepository
    @Inject
    constructor(
        private val sessionController: SessionController,
    ) {
        private fun activeSession(): BackendSession = sessionController.activeSession.value ?: error("记忆浏览仓库要求当前存在活跃的 BackendSession")

        private val recordsApi: MemoryRecordsApi
            get() = activeSession().api(MemoryRecordsApi::class)

        private val graphApi: MemoryGraphApi
            get() = activeSession().api(MemoryGraphApi::class)

        private val imageApi: MemoryImageApi
            get() = activeSession().api(MemoryImageApi::class)
        // ------------------------------------------------------------------ 记忆流时间线

        public suspend fun timeline(
            chatId: String,
            timeStart: Double? = null,
            timeEnd: Double? = null,
            types: String? = null,
            limit: Int? = null,
        ): ApiResult<MemoryTimelinePage> =
            recordsApi
                .timeline(
                    chatId = chatId,
                    timeStart = timeStart,
                    timeEnd = timeEnd,
                    types = types?.takeIf { it.isNotBlank() && !it.equals("all", ignoreCase = true) },
                    limit = limit,
                ).map { dto ->
                    MemoryTimelinePage(
                        chatId = dto.chat.chatId.ifBlank { chatId },
                        chatName = dto.chat.chatName.ifBlank { chatId },
                        total = dto.summary.total,
                        byType = dto.summary.byType,
                        items =
                            dto.items.map { item ->
                                MemoryTimelineEvent(
                                    eventId = item.eventId,
                                    eventType = item.eventType,
                                    category = item.category,
                                    occurredAtMillis = item.occurredAt.toEpochMillisOrNull(),
                                    chatId = item.chatId,
                                    chatName = item.chatName,
                                    title = item.title,
                                    summary = item.summary,
                                    objectCount = item.objectCount,
                                    keyId = item.keyId,
                                    source = item.source,
                                    attribution = item.attribution,
                                    metadataDocument = parseStructuredJsonFromElement(item.metadata),
                                    jumpTarget = parseTimelineJumpTarget(item.jumpTarget),
                                )
                            },
                    )
                }

        // ------------------------------------------------------------------ 图片记忆（15 端点）

        public suspend fun imageStatus(): ApiResult<MemoryImageStatusSummary> =
            imageApi.imageStatus().map(MemoryImageStatusResponseDto::toDomain)

        public suspend fun imageChats(): ApiResult<List<MemoryImageChatOption>> =
            imageApi.imageChats().map { dto ->
                dto.items.map { item ->
                    MemoryImageChatOption(
                        chatId = item.chatId,
                        chatName = item.chatName.ifBlank { item.chatId },
                        assetCount = item.assetCount,
                    )
                }
            }

        public suspend fun images(
            limit: Int,
            offset: Int,
            chatId: String? = null,
        ): ApiResult<MemoryImageListResult> =
            imageApi.images(limit = limit, offset = offset, chatId = chatId?.takeIf { it.isNotBlank() }).map { dto ->
                MemoryImageListResult(
                    items = dto.items.map(MemoryImageAssetDto::toDomain),
                    statusSummary =
                        MemoryImageStatusSummary(
                            spaceStatus = dto.status,
                            serverMessage = dto.serverMessage.orEmpty(),
                            dimension = dto.dimension,
                            generation = dto.generation,
                            storageBytes = dto.stats.storageBytes,
                            assetCount = dto.stats.assetCount,
                            occurrenceCount = dto.stats.occurrenceCount,
                            observationCount = dto.stats.observationCount,
                            linkCount = dto.stats.linkCount,
                            readyVectorCount = dto.stats.readyVectorCount,
                            pendingJobCount = dto.stats.pendingJobCount,
                            failedJobCount = dto.stats.failedJobCount,
                            pendingDescriptionCount = dto.stats.pendingDescriptionCount,
                            failedDescriptionCount = dto.stats.failedDescriptionCount,
                            indexTotal = dto.indexProgress.total,
                            indexReady = dto.indexProgress.ready,
                            indexRemaining = dto.indexProgress.remaining,
                            enabled = dto.enabled,
                            disabled = dto.disabled,
                            reason = dto.reason.orEmpty(),
                        ),
                )
            }

        public suspend fun imageAsset(assetId: String): ApiResult<MemoryImageAssetDetail?> =
            imageApi.imageAsset(assetId).map { dto ->
                val asset = dto.asset?.toDomain() ?: return@map null
                MemoryImageAssetDetail(
                    asset = asset,
                    occurrences =
                        dto.occurrences.map { occ ->
                            MemoryImageOccurrence(
                                occurrenceId = occ.occurrenceId,
                                assetId = occ.assetId,
                                sourceKind = occ.sourceKind,
                                scopeType = occ.scopeType,
                                chatId = occ.chatId,
                                chatName = occ.chatName.ifBlank { occ.chatId },
                                messageId = occ.messageId,
                                occurredAtMillis = occ.occurredAt.toEpochMillisOrNull(),
                                status = occ.status,
                            )
                        },
                    observations =
                        dto.observations.map { obs ->
                            MemoryImageObservation(
                                observationId = obs.observationId,
                                occurrenceId = obs.occurrenceId,
                                text = obs.text,
                                sourceKind = obs.sourceKind,
                                confirmStatus = obs.confirmStatus,
                                version = obs.version,
                                supersedesId = obs.supersedesId,
                                createdAtMillis = obs.createdAt.toEpochMillisOrNull(),
                            )
                        },
                    links =
                        dto.links.map { link ->
                            MemoryImageLink(
                                linkId = link.linkId,
                                occurrenceId = link.occurrenceId,
                                targetType = link.targetType,
                                targetId = link.targetId,
                                linkKind = link.linkKind,
                                status = link.status,
                                memoryContent = link.memory?.content.orEmpty(),
                                createdAtMillis = link.createdAt.toEpochMillisOrNull(),
                            )
                        },
                )
            }

        public suspend fun searchImages(
            assetId: String,
            limit: Int? = null,
            threshold: Double? = null,
            chatId: String? = null,
        ): ApiResult<MemoryImageSearchResult> =
            imageApi
                .searchImages(
                    assetId = assetId,
                    limit = limit,
                    threshold = threshold,
                    chatId = chatId?.takeIf { it.isNotBlank() },
                ).map { dto ->
                    MemoryImageSearchResult(
                        status = dto.status,
                        queryAssetId = dto.queryAssetId.ifBlank { assetId },
                        hits =
                            dto.hits.map { hit ->
                                MemoryImageSearchHit(
                                    assetId = hit.assetId,
                                    contentPath = MemoryImageContentEndpoint.resolvePath(hit.assetId),
                                    matchKind = hit.matchKind,
                                    similarity = hit.similarity,
                                    width = hit.width,
                                    height = hit.height,
                                    observationPreview =
                                        hit.observations
                                            .firstOrNull()
                                            ?.text
                                            .orEmpty(),
                                    relatedMemories = hit.relatedMemories.map { it.content }.filter { it.isNotBlank() },
                                )
                            },
                        scopeMs = dto.timingsMs.scope,
                        embeddingMs = dto.timingsMs.embedding,
                        vectorSearchMs = dto.timingsMs.vectorSearch,
                        expansionMs = dto.timingsMs.expansion,
                        totalMs = dto.timingsMs.total,
                        relatedMemoryCount = dto.relatedMemoryCount,
                    )
                }

        public suspend fun deleteImageOccurrence(occurrenceId: String): ApiResult<Boolean> =
            imageApi.deleteImageOccurrence(occurrenceId).map { dto -> dto.assetReleased }

        public suspend fun createImageObservation(
            occurrenceId: String,
            text: String,
            supersedesId: String? = null,
        ): ApiResult<MemoryImageObservation?> =
            imageApi
                .createImageObservation(
                    MemoryImageObservationRequestDto(
                        occurrenceId = occurrenceId,
                        text = text.trim(),
                        confirmStatus = "confirmed",
                        supersedesId = supersedesId?.takeIf { it.isNotBlank() },
                    ),
                ).map { dto ->
                    dto.observation?.let { obs ->
                        MemoryImageObservation(
                            observationId = obs.observationId,
                            occurrenceId = obs.occurrenceId,
                            text = obs.text,
                            sourceKind = obs.sourceKind,
                            confirmStatus = obs.confirmStatus,
                            version = obs.version,
                            supersedesId = obs.supersedesId,
                            createdAtMillis = obs.createdAt.toEpochMillisOrNull(),
                        )
                    }
                }

        public suspend fun invalidateImageLink(linkId: String): ApiResult<Int> =
            imageApi.invalidateImageLink(linkId).map { dto -> dto.invalidated }

        public suspend fun reindexImages(): ApiResult<Pair<Int, Int>> = imageApi.reindexImages().map { dto -> dto.claimed to dto.processed }

        public suspend fun backfillImages(
            limit: Int? = null,
            beforeId: Int? = null,
            upperId: Int? = null,
            preview: Boolean = true,
        ): ApiResult<MemoryImageBackfillResult> =
            imageApi
                .backfillImages(limit = limit, beforeId = beforeId, upperId = upperId, preview = preview)
                .map { dto ->
                    MemoryImageBackfillResult(
                        preview = dto.preview,
                        scannedMessages = dto.scannedMessages,
                        processedMessages = dto.processedMessages,
                        failedMessages = dto.failedMessages,
                        counts = dto.counts,
                        upperId = dto.upperId,
                        nextBeforeId = dto.nextBeforeId,
                        items =
                            dto.items.map { item ->
                                MemoryImageBackfillItem(
                                    recordId = item.recordId,
                                    messageId = item.messageId,
                                    chatName = item.chatName,
                                    category = item.category,
                                    error = item.itemError,
                                )
                            },
                    )
                }

        public suspend fun imageJobs(
            limit: Int = 50,
            offset: Int = 0,
            status: String? = null,
        ): ApiResult<Pair<Int, List<MemoryImageJobItem>>> =
            imageApi.imageJobs(limit = limit, offset = offset, status = status?.takeIf { it.isNotBlank() }).map { dto ->
                dto.total to
                    dto.items.map { job ->
                        MemoryImageJobItem(
                            kind = job.kind,
                            id = job.id,
                            assetId = job.assetId,
                            status = job.status,
                            attemptCount = job.attemptCount,
                            lastError = job.lastError,
                            updatedAtMillis = job.updatedAt.toEpochMillisOrNull(),
                        )
                    }
            }

        public suspend fun retryImageJobs(): ApiResult<Int> = imageApi.retryImageJobs().map { dto -> dto.count }

        public suspend fun imageWritebackJobs(
            limit: Int = 30,
            offset: Int = 0,
            status: String? = null,
        ): ApiResult<Pair<Int, List<MemoryImageWritebackJobItem>>> =
            imageApi.imageWritebackJobs(limit = limit, offset = offset, status = status?.takeIf { it.isNotBlank() }).map { dto ->
                dto.total to
                    dto.items.map { job ->
                        MemoryImageWritebackJobItem(
                            sessionId = job.sessionId,
                            messageId = job.messageId,
                            chatName = job.chatName.ifBlank { job.sessionId },
                            status = job.status,
                            attempts = job.attempts,
                            lastError = job.lastError,
                            retryAtMillis = job.retryAt.toEpochMillisOrNull(),
                            updatedAtMillis = job.updatedAt.toEpochMillisOrNull(),
                        )
                    }
            }

        public suspend fun retryImageWritebackJobs(): ApiResult<Int> = imageApi.retryImageWritebackJobs().map { dto -> dto.count }

        // ------------------------------------------------------------------ 知识图谱（11 端点）

        public suspend fun graph(limit: Int? = null): ApiResult<MemoryGraphSnapshot> =
            graphApi.graph(limit = limit).map { dto ->
                MemoryGraphSnapshot(
                    nodes =
                        dto.nodes.map { node ->
                            MemoryGraphNodeSummary(
                                id = node.id,
                                name = node.name.ifBlank { node.id },
                                attributesPretty = formatPrettyJsonElement(node.attributes),
                            )
                        },
                    edges = dto.edges.mapIndexed { idx, edge -> edge.toDomain(idx) },
                    totalNodes = dto.totalNodes,
                    totalEdges = dto.totalEdges,
                )
            }

        /** 全库图谱检索，后端不可用时回退至已加载快照本地过滤。 */
        public suspend fun searchGraphWithFallback(
            query: String,
            limit: Int = 50,
            loadedSnapshot: MemoryGraphSnapshot?,
        ): ApiResult<MemoryGraphSearchResult> {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) {
                return ApiResult.Success(MemoryGraphSearchResult(query = "", isLocalFallback = false, items = emptyList()))
            }
            return when (val remote = graphApi.searchGraph(query = trimmed, limit = limit)) {
                is ApiResult.Success -> {
                    ApiResult.Success(
                        MemoryGraphSearchResult(
                            query = remote.value.query.ifBlank { trimmed },
                            isLocalFallback = false,
                            items =
                                remote.value.items.map { item ->
                                    MemoryGraphSearchHit(
                                        isEntity = item.type.equals("entity", ignoreCase = true),
                                        title = item.title,
                                        matchedField = item.matchedField,
                                        matchedValue = item.matchedValue,
                                        entityName = item.entityName,
                                        entityHash = item.entityHash,
                                        subject = item.subject,
                                        predicate = item.predicate,
                                        objectName = item.objectName,
                                        relationHash = item.relationHash,
                                        confidence = item.confidence,
                                    )
                                },
                        ),
                    )
                }

                is ApiResult.Failure -> {
                    if (loadedSnapshot != null) {
                        val lowered = trimmed.lowercase()
                        val localNodes =
                            loadedSnapshot.nodes
                                .filter { it.name.lowercase().contains(lowered) || it.id.lowercase().contains(lowered) }
                                .take(limit)
                                .map { node ->
                                    MemoryGraphSearchHit(
                                        isEntity = true,
                                        title = node.name,
                                        matchedField = "local_name",
                                        matchedValue = node.name,
                                        entityName = node.name,
                                        entityHash = node.id,
                                        subject = "",
                                        predicate = "",
                                        objectName = "",
                                        relationHash = "",
                                        confidence = null,
                                    )
                                }
                        val localEdges =
                            loadedSnapshot.edges
                                .filter {
                                    it.source.lowercase().contains(lowered) ||
                                        it.target.lowercase().contains(lowered) ||
                                        it.label.lowercase().contains(lowered)
                                }.take((limit - localNodes.size).coerceAtLeast(0))
                                .map { edge ->
                                    MemoryGraphSearchHit(
                                        isEntity = false,
                                        title = "${edge.source} - ${edge.label} -> ${edge.target}",
                                        matchedField = "local_edge",
                                        matchedValue = edge.label,
                                        entityName = "",
                                        entityHash = "",
                                        subject = edge.source,
                                        predicate = edge.label,
                                        objectName = edge.target,
                                        relationHash = edge.relationHashes.firstOrNull().orEmpty(),
                                        confidence = edge.weight,
                                    )
                                }
                        ApiResult.Success(
                            MemoryGraphSearchResult(
                                query = trimmed,
                                isLocalFallback = true,
                                fallbackReason = "后端检索不可用，已切换为当前已加载范围本地过滤",
                                items = localNodes + localEdges,
                            ),
                        )
                    } else {
                        remote
                    }
                }
            }
        }

        public suspend fun nodeDetail(
            nodeId: String,
            relationLimit: Int? = 40,
            paragraphLimit: Int? = 20,
            evidenceNodeLimit: Int? = 80,
        ): ApiResult<MemoryGraphNodeDetail?> =
            graphApi
                .nodeDetail(
                    nodeId = nodeId,
                    relationLimit = relationLimit,
                    paragraphLimit = paragraphLimit,
                    evidenceNodeLimit = evidenceNodeLimit,
                ).map { dto ->
                    val summary = dto.node ?: return@map null
                    MemoryGraphNodeDetail(
                        id = summary.id.ifBlank { nodeId },
                        name = summary.content.ifBlank { summary.id.ifBlank { nodeId } },
                        hash = summary.hash,
                        appearanceCount = summary.appearanceCount,
                        activeEvidenceCount = summary.activeEvidenceCount,
                        relations = dto.relations.map(MemoryGraphRelationDetailDto::toDomain),
                        paragraphs = dto.paragraphs.map { it.toDomain(null) },
                        evidenceGraph = dto.evidenceGraph?.toDomain(),
                    )
                }

        public suspend fun edgeDetail(
            source: String,
            target: String,
            paragraphLimit: Int? = 20,
            evidenceNodeLimit: Int? = 80,
        ): ApiResult<MemoryGraphEdgeDetail?> =
            graphApi
                .edgeDetail(
                    source = source,
                    target = target,
                    paragraphLimit = paragraphLimit,
                    evidenceNodeLimit = evidenceNodeLimit,
                ).map { dto ->
                    val edge = dto.edge?.toDomain(0) ?: return@map null
                    MemoryGraphEdgeDetail(
                        edge = edge,
                        relations = dto.relations.map(MemoryGraphRelationDetailDto::toDomain),
                        paragraphs = dto.paragraphs.map { it.toDomain(null) },
                        evidenceGraph = dto.evidenceGraph?.toDomain(),
                    )
                }

        public suspend fun paragraphDetail(
            paragraphHash: String,
            evidenceNodeLimit: Int? = 80,
        ): ApiResult<MemoryGraphParagraphDetail?> =
            graphApi.paragraphDetail(paragraphHash = paragraphHash, evidenceNodeLimit = evidenceNodeLimit).map { dto ->
                dto.paragraph?.toDomain(dto.evidenceGraph?.toDomain())
            }

        public suspend fun createNode(
            name: String,
            reason: String = "",
        ): ApiResult<String> =
            graphApi
                .createNode(
                    MemoryGraphNodeCreateRequestDto(name = name.trim(), reason = reason.trim(), updatedBy = "maipanel"),
                ).map { dto -> dto.node?.name ?: name.trim() }

        public suspend fun renameNode(
            oldName: String,
            newName: String,
            reason: String = "",
        ): ApiResult<String> =
            graphApi
                .renameNode(
                    MemoryGraphNodeRenameRequestDto(
                        oldName = oldName,
                        newName = newName.trim(),
                        reason = reason.trim(),
                        updatedBy = "maipanel",
                    ),
                ).map { dto -> dto.newName.ifBlank { newName.trim() } }

        public suspend fun deleteNode(
            name: String,
            reason: String = "",
        ): ApiResult<String> =
            graphApi
                .deleteNode(
                    MemoryGraphNodeDeleteRequestDto(name = name, reason = reason.trim(), updatedBy = "maipanel"),
                ).map { dto -> dto.operationId }

        public suspend fun createEdge(
            subject: String,
            predicate: String,
            objectName: String,
            confidence: Double = 1.0,
            reason: String = "",
        ): ApiResult<String> =
            graphApi
                .createEdge(
                    MemoryGraphEdgeCreateRequestDto(
                        subject = subject.trim(),
                        predicate = predicate.trim(),
                        objectName = objectName.trim(),
                        confidence = confidence.coerceIn(0.0, 1.0),
                        reason = reason.trim(),
                        updatedBy = "maipanel",
                    ),
                ).map { dto -> dto.edge?.hash.orEmpty() }

        public suspend fun updateEdgeWeight(
            hash: String = "",
            subject: String = "",
            objectName: String = "",
            weight: Double,
            reason: String = "",
        ): ApiResult<Int> =
            graphApi
                .updateEdgeWeight(
                    MemoryGraphEdgeWeightRequestDto(
                        hash = hash,
                        subject = subject,
                        objectName = objectName,
                        weight = weight.coerceIn(0.0, 1.0),
                        reason = reason.trim(),
                        updatedBy = "maipanel",
                    ),
                ).map { dto -> dto.updated }

        public suspend fun deleteEdge(
            hash: String = "",
            subject: String = "",
            objectName: String = "",
            reason: String = "",
        ): ApiResult<String> =
            graphApi
                .deleteEdge(
                    MemoryGraphEdgeDeleteRequestDto(
                        hash = hash,
                        subject = subject,
                        objectName = objectName,
                        reason = reason.trim(),
                        updatedBy = "maipanel",
                    ),
                ).map { dto -> dto.operationId }
    }

private fun MemoryImageStatusResponseDto.toDomain(): MemoryImageStatusSummary =
    MemoryImageStatusSummary(
        spaceStatus = status,
        serverMessage = serverMessage.orEmpty(),
        dimension = dimension,
        generation = generation,
        storageBytes = stats.storageBytes,
        assetCount = stats.assetCount,
        occurrenceCount = stats.occurrenceCount,
        observationCount = stats.observationCount,
        linkCount = stats.linkCount,
        readyVectorCount = stats.readyVectorCount,
        pendingJobCount = stats.pendingJobCount,
        failedJobCount = stats.failedJobCount,
        pendingDescriptionCount = stats.pendingDescriptionCount,
        failedDescriptionCount = stats.failedDescriptionCount,
        indexTotal = indexProgress.total,
        indexReady = indexProgress.ready,
        indexRemaining = indexProgress.remaining,
        enabled = enabled,
        disabled = disabled,
        reason = reason.orEmpty(),
    )

private fun MemoryImageAssetDto.toDomain(): MemoryImageAsset =
    MemoryImageAsset(
        assetId = assetId,
        contentPath = MemoryImageContentEndpoint.resolvePath(assetId),
        contentHash = contentHash,
        mimeType = mimeType,
        byteSize = byteSize,
        width = width,
        height = height,
        status = status,
        occurrenceCount = occurrenceCount ?: 0,
        createdAtMillis = createdAt.toEpochMillisOrNull(),
        latestOccurrenceAtMillis = latestOccurrenceAt.toEpochMillisOrNull(),
    )

private fun MemoryGraphEdgeDto.toDomain(index: Int): MemoryGraphEdgeSummary =
    MemoryGraphEdgeSummary(
        id = "$source->$target#$index",
        source = source,
        target = target,
        weight = weight,
        label = label.ifBlank { predicates.firstOrNull().orEmpty() },
        predicates = predicates,
        relationHashes = relationHashes,
        relationCount = relationCount,
        evidenceCount = evidenceCount,
    )

private fun MemoryGraphRelationDetailDto.toDomain(): MemoryGraphRelationDetail =
    MemoryGraphRelationDetail(
        hash = hash,
        subject = subject,
        predicate = predicate,
        objectName = objectName,
        text = text,
        confidence = confidence,
        paragraphCount = paragraphCount,
        paragraphHashes = paragraphHashes,
    )

private fun MemoryGraphParagraphDto.toDomain(evidenceGraph: MemoryEvidenceGraph?): MemoryGraphParagraphDetail =
    MemoryGraphParagraphDetail(
        hash = hash,
        content = content,
        preview = preview.ifBlank { content.take(120) },
        source = source,
        createdAtMillis = createdAt.toEpochMillisOrNull(),
        updatedAtMillis = updatedAt.toEpochMillisOrNull(),
        entityCount = entityCount,
        relationCount = relationCount,
        entities = entities,
        relations = relations,
        isStale = isStale,
        evidenceGraph = evidenceGraph,
    )

private fun MemoryEvidenceGraphDto.toDomain(): MemoryEvidenceGraph =
    MemoryEvidenceGraph(
        nodes =
            nodes.map { node ->
                val hash = node.metadata.stringField("hash").orEmpty()
                val entityName = node.metadata.stringField("name") ?: node.content
                MemoryEvidenceNode(
                    id = node.id,
                    type = node.type,
                    content = node.content,
                    hash = hash,
                    entityName = entityName,
                )
            },
        edges =
            edges.mapIndexed { idx, edge ->
                MemoryEvidenceEdge(
                    id = "${edge.source}->${edge.target}#$idx",
                    source = edge.source,
                    target = edge.target,
                    kind = edge.kind,
                    label = edge.label,
                    weight = edge.weight,
                )
            },
        focusEntities = focusEntities,
    )

internal fun parseTimelineJumpTarget(dto: MemoryTimelineJumpTargetDto): MemoryNavigationTarget? {
    val tab = dto.tab.trim().lowercase()
    val params = dto.params
    return when (tab) {
        "graph", "knowledge_graph" -> {
            val paragraphHash = params.stringField("paragraph_hash") ?: params.stringField("hash")
            val entityId = params.stringField("entity_id") ?: params.stringField("node_id")
            if (paragraphHash != null || entityId != null) {
                MemoryNavigationTarget.OpenGraphFocus(paragraphHash = paragraphHash, entityId = entityId)
            } else {
                null
            }
        }

        "episodes", "episode" -> {
            MemoryNavigationTarget.OpenEpisodeWork(
                episodeId = params.stringField("episode_id"),
                source = params.stringField("source"),
                timeStart = params.doubleField("time_start"),
                timeEnd = params.doubleField("time_end"),
            )
        }

        "profiles", "profile" -> {
            val personId = params.stringField("person_id") ?: return null
            MemoryNavigationTarget.OpenProfileDetail(personId = personId)
        }

        "corrections", "correction", "fuzzy_modify" -> {
            MemoryNavigationTarget.OpenCorrectionWork(
                planId = params.stringField("plan_id"),
                presetRequest = params.stringField("request_text"),
                scope = params.stringField("scope"),
                personId = params.stringField("person_id"),
                chatId = params.stringField("chat_id"),
            )
        }

        "feedback", "feedback_corrections" -> {
            val taskId = params.longField("task_id") ?: return null
            MemoryNavigationTarget.OpenFeedbackWork(taskId = taskId)
        }

        "delete", "delete_operations" -> {
            MemoryNavigationTarget.OpenDeleteWork(
                operationId = params.stringField("operation_id"),
                sourceQuery = params.stringField("source"),
            )
        }

        "maintenance", "lifecycle" -> {
            val target = params.stringField("target") ?: params.stringField("hash") ?: return null
            MemoryNavigationTarget.OpenMaintenanceWork(targetId = target)
        }

        "records", "record" -> {
            val recordType = params.stringField("record_type") ?: params.stringField("type") ?: return null
            val recordId = params.stringField("record_id") ?: params.stringField("id") ?: return null
            MemoryNavigationTarget.OpenRecordDetail(recordType = recordType, recordId = recordId)
        }

        else -> {
            null
        }
    }
}

private fun JsonObject.stringField(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

private fun JsonObject.doubleField(key: String): Double? = (this[key] as? JsonPrimitive)?.doubleOrNull

private fun JsonObject.longField(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull
