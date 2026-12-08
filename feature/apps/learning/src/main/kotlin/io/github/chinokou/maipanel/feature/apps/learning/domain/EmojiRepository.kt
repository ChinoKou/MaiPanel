package io.github.chinokou.maipanel.feature.apps.learning.domain

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.common.result.map
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.avatarEmoji.AvatarEmojiApi
import io.github.chinokou.maipanel.core.contract.avatarEmoji.EmojiBatchDeleteRequestDto
import io.github.chinokou.maipanel.core.contract.avatarEmoji.EmojiBatchUploadResponseDto
import io.github.chinokou.maipanel.core.contract.avatarEmoji.EmojiMutationResponseDto
import io.github.chinokou.maipanel.core.contract.avatarEmoji.EmojiResponseDto
import io.github.chinokou.maipanel.core.contract.avatarEmoji.EmojiStatus
import io.github.chinokou.maipanel.core.contract.avatarEmoji.EmojiUpdateRequestDto
import io.github.chinokou.maipanel.core.contract.avatarEmoji.ImageEndpoints
import io.github.chinokou.maipanel.core.contract.avatarEmoji.TransferEndpoints
import io.github.chinokou.maipanel.core.contract.avatarEmoji.emotionTags
import io.github.chinokou.maipanel.core.contract.avatarEmoji.statusKind
import io.github.chinokou.maipanel.core.contract.memory.parseEpochSeconds
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.network.transfer.TransferEvent
import io.github.chinokou.maipanel.core.network.transfer.TransferFile
import io.github.chinokou.maipanel.core.network.transfer.TransferSources
import io.github.chinokou.maipanel.core.session.SessionController
import kotlinx.coroutines.flow.collect
import javax.inject.Inject
import javax.inject.Singleton

/** 表情包库、上传与缩略图缓存维护的领域仓库（覆盖全部 16 个表情包端点）。 */
@Singleton
public class EmojiRepository
    @Inject
    constructor(
        private val sessionController: SessionController,
    ) {
        private fun activeSession(): BackendSession =
            sessionController.activeSession.value
                ?: error("表情包仓库要求当前存在活跃的 BackendSession")

        private fun api(): AvatarEmojiApi = activeSession().api(AvatarEmojiApi::class)

        public suspend fun loadStats(): ApiResult<EmojiStatsSummary> =
            api().emojiStatsSummary().map { dto ->
                EmojiStatsSummary(
                    total = dto.data.total,
                    recentCount = dto.data.recentCount,
                    collectingEnabled = dto.data.collectingEnabled,
                    adopted = dto.data.adopted,
                    known = dto.data.known,
                    unknown = dto.data.unknown,
                    discarded = dto.data.discarded,
                    formats = dto.data.formats,
                    topUsed =
                        dto.data.topUsed.map { item ->
                            EmojiTopUsedItem(
                                id = item.id,
                                emojiHash = item.emojiHash,
                                description = item.description,
                                usageCount = item.usageCount,
                            )
                        },
                )
            }

        public suspend fun loadList(
            page: Int,
            pageSize: Int,
            search: String?,
            status: EmojiStatusFilter,
            format: String?,
            sortBy: EmojiSortBy,
            sortOrder: EmojiSortOrder,
        ): ApiResult<EmojiPageResult> =
            api()
                .emojiList(
                    page = page,
                    pageSize = pageSize,
                    search = search?.trim()?.takeIf(String::isNotEmpty),
                    isRegistered = null,
                    isBanned = null,
                    status = status.wireValue,
                    format = format?.takeIf(String::isNotBlank),
                    sortBy = sortBy.wireValue,
                    sortOrder = sortOrder.wireValue,
                ).map { dto ->
                    EmojiPageResult(
                        total = dto.total,
                        page = dto.page.coerceAtLeast(1),
                        pageSize = dto.pageSize.coerceAtLeast(1),
                        items = dto.data.map(::mapEmoji),
                    )
                }

        public suspend fun loadDetail(emojiId: Long): ApiResult<EmojiItem?> =
            api().emojiDetail(emojiId).map { dto -> dto.data?.let(::mapEmoji) }

        public suspend fun updateEmoji(
            emojiId: Long,
            emotions: List<String>? = null,
            isRegistered: Boolean? = null,
            isBanned: Boolean? = null,
        ): ApiResult<EmojiItem?> =
            api()
                .updateEmoji(
                    emojiId = emojiId,
                    request =
                        EmojiUpdateRequestDto(
                            description = null,
                            isRegistered = isRegistered,
                            isBanned = isBanned,
                            emotion = emotions?.joinToString(","),
                        ),
                ).map { dto -> dto.data?.let(::mapEmoji) }

        public suspend fun registerEmoji(emojiId: Long): ApiResult<EmojiItem?> =
            api().registerEmoji(emojiId).map { dto -> dto.data?.let(::mapEmoji) }

        public suspend fun banEmoji(emojiId: Long): ApiResult<EmojiItem?> = api().banEmoji(emojiId).map { dto -> dto.data?.let(::mapEmoji) }

        public suspend fun deleteEmoji(emojiId: Long): ApiResult<String> = api().deleteEmoji(emojiId).map { dto -> dto.message.orEmpty() }

        public suspend fun batchDeleteEmoji(ids: List<Long>): ApiResult<EmojiBatchDeleteOutcome> =
            api().batchDeleteEmoji(EmojiBatchDeleteRequestDto(emojiIds = ids)).map { dto ->
                EmojiBatchDeleteOutcome(
                    deletedCount = dto.deletedCount,
                    failedCount = dto.failedCount,
                    failedIds = dto.failedIds,
                    message = dto.message.orEmpty(),
                )
            }

        public suspend fun uploadSingle(
            file: EmojiUploadDraftFile,
            description: String,
            emotions: List<String>,
            onProgress: (Long, Long) -> Unit = { _, _ -> },
        ): ApiResult<EmojiUploadOutcome> {
            val fields =
                buildList {
                    description.trim().takeIf(String::isNotEmpty)?.let { add("description" to it) }
                    emotions.map(String::trim).filter(String::isNotEmpty).takeIf(List<String>::isNotEmpty)?.let {
                        add("emotion" to it.joinToString(","))
                    }
                    add("is_registered" to "true")
                }
            var completed: ApiResult<EmojiMutationResponseDto>? = null
            activeSession()
                .transfers
                .upload(
                    endpoint = TransferEndpoints.EmojiUpload,
                    parameters = emptyMap(),
                    file =
                        TransferFile(
                            name = file.fileName,
                            contentType = file.mimeType.ifBlank { "image/png" },
                            source = TransferSources.ofBytes(file.bytes),
                        ),
                    fields = fields,
                    decode = { body ->
                        ContractJson.decodeFromString(EmojiMutationResponseDto.serializer(), body)
                    },
                ).collect { event ->
                    when (event) {
                        is TransferEvent.Progress -> onProgress(event.bytesTransferred, event.totalBytes)
                        is TransferEvent.Completed -> completed = event.result
                    }
                }
            val finalResult: ApiResult<EmojiMutationResponseDto> =
                completed
                    ?: ApiResult.Failure(
                        ApiError.Contract(
                            request =
                                RequestSummary(
                                    method = TransferEndpoints.EmojiUpload.method.name,
                                    pathTemplate = TransferEndpoints.EmojiUpload.pathTemplate,
                                ),
                            reason = "表情包上传流提前结束",
                        ),
                    )
            return finalResult.map { dto ->
                EmojiUploadOutcome(
                    total = 1L,
                    uploaded = 1L,
                    failed = 0L,
                    message = dto.message.orEmpty(),
                    details =
                        listOf(
                            EmojiUploadItemOutcome(
                                fileName = file.fileName,
                                success = true,
                                emojiId = dto.data?.id,
                                existed = false,
                                error = null,
                            ),
                        ),
                )
            }
        }

        public suspend fun uploadBatch(
            files: List<EmojiUploadDraftFile>,
            emotions: List<String>,
            onProgress: (Long, Long) -> Unit = { _, _ -> },
        ): ApiResult<EmojiUploadOutcome> {
            val fields =
                buildList {
                    emotions.map(String::trim).filter(String::isNotEmpty).takeIf(List<String>::isNotEmpty)?.let {
                        add("emotion" to it.joinToString(","))
                    }
                    add("is_registered" to "true")
                }
            var completed: ApiResult<EmojiBatchUploadResponseDto>? = null
            activeSession()
                .transfers
                .uploadFiles(
                    endpoint = TransferEndpoints.EmojiBatchUpload,
                    parameters = emptyMap(),
                    files =
                        files.map { item ->
                            TransferFile(
                                name = item.fileName,
                                contentType = item.mimeType.ifBlank { "image/png" },
                                source = TransferSources.ofBytes(item.bytes),
                            )
                        },
                    fields = fields,
                    decode = { body ->
                        ContractJson.decodeFromString(EmojiBatchUploadResponseDto.serializer(), body)
                    },
                ).collect { event ->
                    when (event) {
                        is TransferEvent.Progress -> onProgress(event.bytesTransferred, event.totalBytes)
                        is TransferEvent.Completed -> completed = event.result
                    }
                }
            val finalResult: ApiResult<EmojiBatchUploadResponseDto> =
                completed
                    ?: ApiResult.Failure(
                        ApiError.Contract(
                            request =
                                RequestSummary(
                                    method = TransferEndpoints.EmojiBatchUpload.method.name,
                                    pathTemplate = TransferEndpoints.EmojiBatchUpload.pathTemplate,
                                ),
                            reason = "批量表情包上传流提前结束",
                        ),
                    )
            return finalResult.map { dto ->
                EmojiUploadOutcome(
                    total = dto.total,
                    uploaded = dto.uploaded,
                    failed = dto.failed,
                    message = dto.message.orEmpty(),
                    details =
                        dto.details.map { item ->
                            EmojiUploadItemOutcome(
                                fileName = item.filename,
                                success = item.success,
                                emojiId = item.id,
                                existed = item.existed,
                                error = item.error,
                            )
                        },
                )
            }
        }

        public suspend fun loadThumbnailCacheStats(): ApiResult<EmojiThumbnailCacheStats> =
            api().thumbnailCacheStats().map { dto ->
                EmojiThumbnailCacheStats(
                    cacheDir = dto.cacheDir,
                    totalCount = dto.totalCount,
                    totalSizeMb = dto.totalSizeMb,
                    emojiCount = dto.emojiCount,
                    coveragePercent = dto.coveragePercent,
                )
            }

        public suspend fun cleanupThumbnailCache(): ApiResult<EmojiThumbnailCacheCleanupOutcome> =
            api().cleanupThumbnailCache().map { dto ->
                EmojiThumbnailCacheCleanupOutcome(
                    cleanedCount = dto.cleanedCount,
                    keptCount = dto.keptCount,
                    message = dto.message.orEmpty(),
                )
            }

        public suspend fun clearThumbnailCache(): ApiResult<EmojiThumbnailCacheCleanupOutcome> =
            api().clearThumbnailCache().map { dto ->
                EmojiThumbnailCacheCleanupOutcome(
                    cleanedCount = dto.cleanedCount,
                    keptCount = dto.keptCount,
                    message = dto.message.orEmpty(),
                )
            }

        public suspend fun preheatThumbnailCache(limit: Int): ApiResult<EmojiThumbnailCachePreheatOutcome> =
            api().preheatThumbnailCache(limit = limit).map { dto ->
                EmojiThumbnailCachePreheatOutcome(
                    generatedCount = dto.generatedCount,
                    skippedCount = dto.skippedCount,
                    failedCount = dto.failedCount,
                    message = dto.message.orEmpty(),
                )
            }

        private fun mapEmoji(dto: EmojiResponseDto): EmojiItem =
            EmojiItem(
                id = dto.id,
                fullPath = dto.fullPath,
                format = dto.format,
                emojiHash = dto.emojiHash,
                description = dto.description,
                queryCount = dto.queryCount,
                usageCount = dto.usageCount,
                isRegistered = dto.isRegistered,
                isBanned = dto.isBanned,
                status =
                    when (dto.statusKind()) {
                        EmojiStatus.Adopted -> EmojiItemStatus.Adopted
                        EmojiStatus.Known -> EmojiItemStatus.Known
                        EmojiStatus.Unknown -> EmojiItemStatus.Unknown
                        EmojiStatus.Discarded -> EmojiItemStatus.Discarded
                        EmojiStatus.Unrecognized -> EmojiItemStatus.Unrecognized
                    },
                emotions = dto.emotionTags(),
                recordEpochMillis = dto.recordTime.takeIf { it > 0.0 }?.let { parseEpochSeconds(it)?.toEpochMilli() },
                registerEpochMillis = dto.registerTime?.let { parseEpochSeconds(it)?.toEpochMilli() },
                lastUsedEpochMillis = dto.lastUsedTime?.let { parseEpochSeconds(it)?.toEpochMilli() },
                thumbnailPath = ImageEndpoints.EmojiThumbnail.resolvePath(dto.id),
                thumbnailQuery = ImageEndpoints.EmojiThumbnail.queryParameters(original = false),
                originalQuery = ImageEndpoints.EmojiThumbnail.queryParameters(original = true),
            )
    }
