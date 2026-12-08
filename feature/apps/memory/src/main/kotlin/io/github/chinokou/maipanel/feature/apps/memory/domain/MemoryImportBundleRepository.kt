package io.github.chinokou.maipanel.feature.apps.memory.domain

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.common.result.map
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.formatPrettyJsonElement
import io.github.chinokou.maipanel.core.contract.memory.MemoryBundleDownloadEndpoint
import io.github.chinokou.maipanel.core.contract.memory.MemoryBundleExportRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryBundleImportEndpoint
import io.github.chinokou.maipanel.core.contract.memory.MemoryBundleImportPayloadDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryBundleImportResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryBundlePackageDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryBundleSelectorDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportApi
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportLpmmConvertRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportLpmmOpenieRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportMaiBotMigrationRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportPasteRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportRawScanRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportResolvePathRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportSettingsDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportTaskDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportTaskRetryRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportTaskSummaryResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportTemporalBackfillRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportUploadEndpoint
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportUploadPayloadDto
import io.github.chinokou.maipanel.core.contract.parseStructuredJsonFromElement
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.network.transfer.TransferChannel
import io.github.chinokou.maipanel.core.network.transfer.TransferDownload
import io.github.chinokou.maipanel.core.network.transfer.TransferEvent
import io.github.chinokou.maipanel.core.network.transfer.TransferFile
import io.github.chinokou.maipanel.core.network.transfer.TransferSinks
import io.github.chinokou.maipanel.core.network.transfer.TransferSources
import io.github.chinokou.maipanel.core.session.SessionController
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** 记忆导入上传草稿文件。 */
public data class MemoryImportUploadFile(
    public val fileName: String,
    public val mimeType: String,
    public val bytes: ByteArray,
)

/** 导入与记忆包仓储（覆盖 `MemoryImportApi` 19 端点与 `MemoryImportTransfers` 3 传输端点）。 */
@Singleton
public class MemoryImportBundleRepository
    @Inject
    constructor(
        private val sessionController: SessionController,
    ) {
        private fun activeSession(): BackendSession = sessionController.activeSession.value ?: error("记忆导入与包管理仓库要求当前存在活跃的 BackendSession")

        private val importApi: MemoryImportApi
            get() = activeSession().api(MemoryImportApi::class)

        private val transferChannel: TransferChannel
            get() = activeSession().transfers

        public suspend fun chatTargets(): ApiResult<List<MemoryChatTargetOption>> =
            importApi.chatTargets().map { dto ->
                dto.data.map { item ->
                    MemoryChatTargetOption(
                        chatId = item.chatId,
                        chatName = item.chatName.ifBlank { item.chatId },
                        platform = item.platform.orEmpty(),
                        isGroup = item.isGroup,
                        lastActiveMillis = item.lastActiveAt.toEpochMillisOrNull(),
                    )
                }
            }

        public suspend fun settings(): ApiResult<MemoryImportSettings> =
            importApi.settings().map { dto -> dto.settings?.toDomain() ?: MemoryImportSettings() }

        public suspend fun pathAliases(): ApiResult<MemoryImportPathAliases> =
            importApi.pathAliases().map { dto ->
                MemoryImportPathAliases(
                    raw = dto.pathAliases.raw,
                    lpmm = dto.pathAliases.lpmm,
                    maibot = dto.pathAliases.maibot,
                    converted = dto.pathAliases.converted,
                )
            }

        public suspend fun guide(): ApiResult<String> = importApi.guide().map { dto -> dto.content }

        public suspend fun resolvePath(
            alias: String,
            relativePath: String,
            mustExist: Boolean = true,
        ): ApiResult<MemoryImportResolvedPath> =
            importApi
                .resolvePath(
                    MemoryImportResolvePathRequestDto(
                        alias = alias,
                        relativePath = relativePath.trim(),
                        mustExist = mustExist,
                    ),
                ).map { dto ->
                    MemoryImportResolvedPath(
                        alias = dto.alias,
                        relativePath = dto.relativePath,
                        resolvedPath = dto.resolvedPath,
                        exists = dto.exists,
                        isFile = dto.isFile,
                        isDir = dto.isDir,
                    )
                }

        public suspend fun tasks(limit: Int = 50): ApiResult<Pair<List<MemoryImportTaskSummary>, MemoryImportSettings?>> =
            importApi.tasks(limit = limit).map { dto ->
                dto.items.map(MemoryImportTaskDto::toDomain) to dto.settings?.toDomain()
            }

        public suspend fun task(
            taskId: String,
            includeChunks: Boolean = false,
        ): ApiResult<MemoryImportTaskDetail?> =
            importApi.task(taskId = taskId, includeChunks = includeChunks).map { dto ->
                val detail = dto.task ?: return@map null
                MemoryImportTaskDetail(
                    summary =
                        MemoryImportTaskSummary(
                            taskId = detail.taskId,
                            source = detail.source,
                            status = detail.status,
                            currentStep = detail.currentStep,
                            totalChunks = detail.totalChunks,
                            doneChunks = detail.doneChunks,
                            failedChunks = detail.failedChunks,
                            cancelledChunks = detail.cancelledChunks,
                            progress = detail.progress,
                            taskError = detail.taskError,
                            fileCount = detail.fileCount,
                            taskKind = detail.taskKind,
                            createdAtMillis = detail.createdAt.toEpochMillisOrNull(),
                            startedAtMillis = detail.startedAt.toEpochMillisOrNull(),
                            finishedAtMillis = detail.finishedAt.toEpochMillisOrNull(),
                            updatedAtMillis = detail.updatedAt.toEpochMillisOrNull(),
                            cancelOrigin = detail.cancelOrigin,
                            retryParentTaskId = detail.retryParentTaskId,
                        ),
                    paramsDocument = parseStructuredJsonFromElement(detail.params),
                    artifactPaths = detail.artifactPaths,
                    rollbackInfoPretty = formatPrettyJsonElement(detail.rollbackInfo),
                    retrySummaryPretty = formatPrettyJsonElement(detail.retrySummary),
                    files =
                        detail.files.map { file ->
                            MemoryImportTaskFile(
                                fileId = file.fileId,
                                name = file.name,
                                sourceKind = file.sourceKind,
                                inputMode = file.inputMode,
                                status = file.status,
                                currentStep = file.currentStep,
                                totalChunks = file.totalChunks,
                                doneChunks = file.doneChunks,
                                failedChunks = file.failedChunks,
                                progress = file.progress,
                                fileError = file.fileError,
                                warningCount = file.warningCount,
                                warnings = file.warnings,
                            )
                        },
                )
            }

        public suspend fun taskChunks(
            taskId: String,
            fileId: String,
            offset: Int = 0,
            limit: Int = 50,
        ): ApiResult<MemoryImportChunksPage> =
            importApi.taskChunks(taskId = taskId, fileId = fileId, offset = offset, limit = limit).map { dto ->
                MemoryImportChunksPage(
                    taskId = dto.taskId.ifBlank { taskId },
                    fileId = dto.fileId.ifBlank { fileId },
                    offset = dto.offset,
                    limit = dto.limit,
                    total = dto.total,
                    items =
                        dto.items.map { chunk ->
                            MemoryImportChunk(
                                chunkId = chunk.chunkId,
                                index = chunk.index,
                                chunkType = chunk.chunkType,
                                status = chunk.status,
                                step = chunk.step,
                                failedAt = chunk.failedAt,
                                retryable = chunk.retryable,
                                chunkError = chunk.chunkError,
                                progress = chunk.progress,
                                contentPreview = chunk.contentPreview,
                                updatedAtMillis = chunk.updatedAt.toEpochMillisOrNull(),
                            )
                        },
                )
            }

        public suspend fun cancelTask(taskId: String): ApiResult<MemoryImportTaskSummary?> =
            importApi.cancelTask(taskId).map { dto -> dto.task?.toDomain() }

        public suspend fun retryTask(
            taskId: String,
            fileConcurrency: Int? = null,
            chunkConcurrency: Int? = null,
            narrativeWindowSize: Int? = null,
            narrativeOverlap: Int? = null,
            factualTargetSize: Int? = null,
        ): ApiResult<MemoryImportTaskSummary?> {
            val map = LinkedHashMap<String, JsonElement>()
            if (fileConcurrency != null) map["file_concurrency"] = JsonPrimitive(fileConcurrency)
            if (chunkConcurrency != null) map["chunk_concurrency"] = JsonPrimitive(chunkConcurrency)
            if (narrativeWindowSize != null) map["narrative_window_size"] = JsonPrimitive(narrativeWindowSize)
            if (narrativeOverlap != null) map["narrative_overlap"] = JsonPrimitive(narrativeOverlap)
            if (factualTargetSize != null) map["factual_target_size"] = JsonPrimitive(factualTargetSize)
            return importApi
                .retryTask(
                    taskId = taskId,
                    request = MemoryImportTaskRetryRequestDto(overrides = JsonObject(map)),
                ).map { dto -> dto.task?.toDomain() }
        }

        public suspend fun createPasteTask(
            content: String,
            name: String?,
            inputMode: String,
            scopeType: String,
            chatId: String?,
            llmEnabled: Boolean?,
            dedupePolicy: String?,
            fileConcurrency: Int?,
            chunkConcurrency: Int?,
            narrativeWindowSize: Int?,
            narrativeOverlap: Int?,
            factualTargetSize: Int?,
        ): ApiResult<MemoryImportTaskSummary?> =
            importApi
                .createPasteTask(
                    MemoryImportPasteRequestDto(
                        content = content,
                        name = name?.trim()?.takeIf { it.isNotEmpty() },
                        inputMode = inputMode,
                        scopeType = scopeType,
                        chatId = if (scopeType == "chat") chatId?.trim()?.takeIf { it.isNotEmpty() } else null,
                        llmEnabled = llmEnabled,
                        dedupePolicy = dedupePolicy?.takeIf { it.isNotBlank() },
                        fileConcurrency = fileConcurrency,
                        chunkConcurrency = chunkConcurrency,
                        narrativeWindowSize = narrativeWindowSize,
                        narrativeOverlap = narrativeOverlap,
                        factualTargetSize = factualTargetSize,
                    ),
                ).map { dto -> dto.task?.toDomain() }

        public suspend fun uploadFilesTask(
            files: List<MemoryImportUploadFile>,
            name: String?,
            inputMode: String,
            scopeType: String,
            chatId: String?,
            llmEnabled: Boolean?,
            dedupePolicy: String?,
            fileConcurrency: Int?,
            chunkConcurrency: Int?,
            narrativeWindowSize: Int?,
            narrativeOverlap: Int?,
            factualTargetSize: Int?,
            onProgress: (Long, Long) -> Unit = { _, _ -> },
        ): ApiResult<MemoryImportTaskSummary?> {
            val payload =
                MemoryImportUploadPayloadDto(
                    name = name?.trim()?.takeIf { it.isNotEmpty() },
                    inputMode = inputMode,
                    scopeType = scopeType,
                    chatId = if (scopeType == "chat") chatId?.trim()?.takeIf { it.isNotEmpty() } else null,
                    llmEnabled = llmEnabled,
                    dedupePolicy = dedupePolicy?.takeIf { it.isNotBlank() },
                    fileConcurrency = fileConcurrency,
                    chunkConcurrency = chunkConcurrency,
                    narrativeWindowSize = narrativeWindowSize,
                    narrativeOverlap = narrativeOverlap,
                    factualTargetSize = factualTargetSize,
                )
            val payloadJson = ContractJson.encodeToString(MemoryImportUploadPayloadDto.serializer(), payload)
            val transferFiles =
                files.map { file ->
                    TransferFile(
                        name = file.fileName,
                        contentType = file.mimeType.ifBlank { "application/octet-stream" },
                        source = TransferSources.ofBytes(file.bytes),
                    )
                }
            var finalResult: ApiResult<MemoryImportTaskSummaryResponseDto>? = null
            transferChannel
                .uploadFiles(
                    endpoint = MemoryImportUploadEndpoint,
                    parameters = emptyMap(),
                    files = transferFiles,
                    fields = listOf("payload_json" to payloadJson),
                    decode = { raw -> ContractJson.decodeFromString(MemoryImportTaskSummaryResponseDto.serializer(), raw) },
                ).collect { event ->
                    when (event) {
                        is TransferEvent.Progress -> onProgress(event.bytesTransferred, event.totalBytes)
                        is TransferEvent.Completed -> finalResult = event.result
                    }
                }
            val completed =
                finalResult
                    ?: return ApiResult.Failure(
                        ApiError.Contract(
                            request =
                                RequestSummary(
                                    method = MemoryImportUploadEndpoint.method.name,
                                    pathTemplate = MemoryImportUploadEndpoint.pathTemplate,
                                ),
                            reason = "上传任务流未返回结果",
                        ),
                    )
            return completed.map { dto -> dto.task?.toDomain() }
        }

        public suspend fun createRawScanTask(
            alias: String,
            relativePath: String,
            recursive: Boolean,
            inputMode: String,
            scopeType: String,
            chatId: String?,
            llmEnabled: Boolean?,
            dedupePolicy: String?,
        ): ApiResult<MemoryImportTaskSummary?> =
            importApi
                .createRawScanTask(
                    MemoryImportRawScanRequestDto(
                        alias = alias,
                        relativePath = relativePath.trim(),
                        recursive = recursive,
                        inputMode = inputMode,
                        scopeType = scopeType,
                        chatId = if (scopeType == "chat") chatId?.trim()?.takeIf { it.isNotEmpty() } else null,
                        llmEnabled = llmEnabled,
                        dedupePolicy = dedupePolicy?.takeIf { it.isNotBlank() },
                    ),
                ).map { dto -> dto.task?.toDomain() }

        public suspend fun createLpmmOpenieTask(
            alias: String,
            relativePath: String,
            includeAllJson: Boolean,
            scopeType: String,
            chatId: String?,
            dedupePolicy: String?,
            llmEnabled: Boolean?,
        ): ApiResult<MemoryImportTaskSummary?> =
            importApi
                .createLpmmOpenieTask(
                    MemoryImportLpmmOpenieRequestDto(
                        alias = alias,
                        relativePath = relativePath.trim(),
                        includeAllJson = includeAllJson,
                        inputMode = "json",
                        scopeType = scopeType,
                        chatId = if (scopeType == "chat") chatId?.trim()?.takeIf { it.isNotEmpty() } else null,
                        dedupePolicy = dedupePolicy?.takeIf { it.isNotBlank() },
                        llmEnabled = llmEnabled,
                    ),
                ).map { dto -> dto.task?.toDomain() }

        public suspend fun createLpmmConvertTask(
            alias: String,
            relativePath: String,
            targetAlias: String,
            targetRelativePath: String,
            dimension: Int?,
            batchSize: Int?,
        ): ApiResult<MemoryImportTaskSummary?> =
            importApi
                .createLpmmConvertTask(
                    MemoryImportLpmmConvertRequestDto(
                        alias = alias.takeIf { it.isNotBlank() },
                        relativePath = relativePath.trim().takeIf { it.isNotEmpty() },
                        targetAlias = targetAlias.takeIf { it.isNotBlank() },
                        targetRelativePath = targetRelativePath.trim().takeIf { it.isNotEmpty() },
                        dimension = dimension,
                        batchSize = batchSize,
                    ),
                ).map { dto -> dto.task?.toDomain() }

        public suspend fun createTemporalBackfillTask(
            dryRun: Boolean,
            noCreatedFallback: Boolean,
            limit: Int?,
        ): ApiResult<MemoryImportTaskSummary?> =
            importApi
                .createTemporalBackfillTask(
                    MemoryImportTemporalBackfillRequestDto(
                        dryRun = dryRun,
                        noCreatedFallback = noCreatedFallback,
                        limit = limit,
                    ),
                ).map { dto -> dto.task?.toDomain() }

        public suspend fun createMaiBotMigrationTask(
            sourceDb: String?,
            dryRun: Boolean,
            verifyOnly: Boolean,
            startId: Int?,
            endId: Int?,
        ): ApiResult<MemoryImportTaskSummary?> =
            importApi
                .createMaiBotMigrationTask(
                    MemoryImportMaiBotMigrationRequestDto(
                        sourceDb = sourceDb?.trim()?.takeIf { it.isNotEmpty() },
                        dryRun = dryRun,
                        verifyOnly = verifyOnly,
                        startId = startId,
                        endId = endId,
                    ),
                ).map { dto -> dto.task?.toDomain() }

        // ------------------------------------------------------------------ 记忆包

        public suspend fun bundles(limit: Int = 50): ApiResult<List<MemoryBundleInstalledItem>> =
            importApi.bundles(limit = limit).map { dto ->
                dto.items.map { item ->
                    MemoryBundleInstalledItem(
                        installationId = item.installationId,
                        packageId = item.packageId,
                        version = item.version,
                        name = item.name.ifBlank { item.packageId },
                        contentLevel = item.contentLevel,
                        scopeType = item.scopeType,
                        chatId = item.chatId,
                        status = item.status,
                        paragraphCount = item.paragraphCount,
                        imageAssets = item.images.assets,
                        imageReady = item.images.ready,
                        imageRetrievalStatus = item.images.retrievalStatus,
                        installedAtMillis = item.installedAt.toEpochMillisOrNull(),
                    )
                }
            }

        public suspend fun exportBundle(
            contentLevel: String,
            selectorType: String,
            selectorValue: String?,
            packageName: String,
            packageVersion: String,
            packageId: String,
            packageDescription: String,
            packageAuthor: String,
            includeVectors: Boolean,
            includeImages: Boolean,
            includeImageRelated: Boolean,
            preview: Boolean,
        ): ApiResult<MemoryBundleExportResult> {
            val trimmedVal = selectorValue?.trim()?.takeIf { it.isNotEmpty() }
            val selector =
                when (selectorType) {
                    "all" -> {
                        MemoryBundleSelectorDto(type = "all")
                    }

                    "source" -> {
                        MemoryBundleSelectorDto(
                            type = "source",
                            sources = trimmedVal?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() },
                        )
                    }

                    "chat" -> {
                        MemoryBundleSelectorDto(type = "chat", chatId = trimmedVal)
                    }

                    "import_task" -> {
                        MemoryBundleSelectorDto(type = "import_task", taskId = trimmedVal)
                    }

                    "package" -> {
                        MemoryBundleSelectorDto(type = "package", installationId = trimmedVal)
                    }

                    "image" -> {
                        MemoryBundleSelectorDto(
                            type = "image",
                            occurrenceIds = trimmedVal?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() },
                        )
                    }

                    else -> {
                        MemoryBundleSelectorDto(type = selectorType)
                    }
                }
            return importApi
                .exportBundle(
                    MemoryBundleExportRequestDto(
                        contentLevel = contentLevel,
                        selector = selector,
                        packageInfo =
                            MemoryBundlePackageDto(
                                id = packageId.trim(),
                                version = packageVersion.trim(),
                                name = packageName.trim(),
                                description = packageDescription.trim(),
                                author = packageAuthor.trim(),
                            ),
                        includeVectors = includeVectors,
                        includeImages = includeImages,
                        includeImageRelated = includeImageRelated,
                        preview = preview,
                    ),
                ).map { dto ->
                    MemoryBundleExportResult(
                        preview = dto.preview,
                        fileName = dto.fileName,
                        sizeBytes = dto.size,
                        uncompressedSizeBytes = dto.uncompressedSize,
                        counts = dto.counts.ifEmpty { dto.manifest?.counts.orEmpty() },
                        components = dto.manifest?.components.orEmpty(),
                        formatVersion = dto.manifest?.formatVersion ?: 0,
                    )
                }
        }

        public suspend fun downloadBundle(
            fileName: String,
            targetFile: File,
            onProgress: (Long, Long) -> Unit = { _, _ -> },
        ): ApiResult<TransferDownload> {
            var finalResult: ApiResult<TransferDownload>? = null
            transferChannel
                .download(
                    endpoint = MemoryBundleDownloadEndpoint,
                    parameters = mapOf("file_name" to fileName),
                    sink = TransferSinks.ofFile(targetFile),
                ).collect { event ->
                    when (event) {
                        is TransferEvent.Progress -> onProgress(event.bytesTransferred, event.totalBytes)
                        is TransferEvent.Completed -> finalResult = event.result
                    }
                }
            return finalResult
                ?: ApiResult.Failure(
                    ApiError.Contract(
                        request =
                            RequestSummary(
                                method = MemoryBundleDownloadEndpoint.method.name,
                                pathTemplate = MemoryBundleDownloadEndpoint.pathTemplate,
                            ),
                        reason = "下载记忆包流未返回结果",
                    ),
                )
        }

        public suspend fun importBundle(
            bundleFile: File,
            displayName: String,
            preview: Boolean,
            scopeType: String?,
            chatId: String?,
            mode: String?,
            onProgress: (Long, Long) -> Unit = { _, _ -> },
        ): ApiResult<MemoryBundleImportResult> {
            val payload =
                MemoryBundleImportPayloadDto(
                    scopeType = scopeType?.takeIf { it.isNotBlank() },
                    chatId = if (scopeType == "chat") chatId?.trim()?.takeIf { it.isNotEmpty() } else null,
                    mode = mode?.takeIf { it.isNotBlank() },
                )
            val payloadJson = ContractJson.encodeToString(MemoryBundleImportPayloadDto.serializer(), payload)
            var finalResult: ApiResult<MemoryBundleImportResponseDto>? = null
            transferChannel
                .upload(
                    endpoint = MemoryBundleImportEndpoint,
                    parameters = emptyMap(),
                    file =
                        TransferFile(
                            name = displayName,
                            contentType = "application/octet-stream",
                            source = TransferSources.ofFile(bundleFile),
                        ),
                    fields =
                        listOf(
                            "preview" to preview.toString(),
                            "payload_json" to payloadJson,
                        ),
                    decode = { raw -> ContractJson.decodeFromString(MemoryBundleImportResponseDto.serializer(), raw) },
                ).collect { event ->
                    when (event) {
                        is TransferEvent.Progress -> onProgress(event.bytesTransferred, event.totalBytes)
                        is TransferEvent.Completed -> finalResult = event.result
                    }
                }
            val completed =
                finalResult
                    ?: return ApiResult.Failure(
                        ApiError.Contract(
                            request =
                                RequestSummary(
                                    method = MemoryBundleImportEndpoint.method.name,
                                    pathTemplate = MemoryBundleImportEndpoint.pathTemplate,
                                ),
                            reason = "上传记忆包流未返回结果",
                        ),
                    )
            return completed.map { dto ->
                val pkg = dto.packageInfo ?: dto.manifest?.packageInfo
                MemoryBundleImportResult(
                    alreadyInstalled = dto.alreadyInstalled,
                    installationId = dto.installationId,
                    packageName = pkg?.name.orEmpty(),
                    packageVersion = pkg?.version.orEmpty(),
                    contentLevel = dto.contentLevel.ifBlank { dto.manifest?.contentLevel.orEmpty() },
                    mode = dto.mode.orEmpty(),
                    scopeType = dto.scopeType.orEmpty(),
                    fileName = dto.fileName.ifBlank { displayName },
                    sizeBytes = dto.size,
                    counts = dto.counts.ifEmpty { dto.manifest?.counts.orEmpty() },
                    inserted = dto.inserted,
                    imagesPretty = dto.images?.let(::formatPrettyJsonElement).orEmpty(),
                    vectorsPretty = dto.vectors?.let(::formatPrettyJsonElement).orEmpty(),
                    compatibilityPretty =
                        dto.manifest
                            ?.compatibility
                            ?.let(::formatPrettyJsonElement)
                            .orEmpty(),
                )
            }
        }

        public suspend fun uninstallBundle(installationId: String): ApiResult<MemoryBundleUninstallResult> =
            importApi.uninstallBundle(installationId).map { dto ->
                MemoryBundleUninstallResult(
                    installationId = dto.installationId.ifBlank { installationId },
                    removedMemories = dto.removedMemories,
                    removed = dto.removed,
                    retainedShared = dto.retainedShared,
                    removedImages = dto.removedImages,
                    message = dto.serverMessage.orEmpty(),
                )
            }
    }

private fun MemoryImportSettingsDto.toDomain(): MemoryImportSettings =
    MemoryImportSettings(
        maxQueueSize = maxQueueSize,
        maxFilesPerTask = maxFilesPerTask,
        maxFileSizeMb = maxFileSizeMb,
        maxPasteChars = maxPasteChars,
        defaultFileConcurrency = defaultFileConcurrency,
        defaultChunkConcurrency = defaultChunkConcurrency,
        defaultNarrativeWindowSize = defaultNarrativeWindowSize,
        defaultNarrativeOverlap = defaultNarrativeOverlap,
        defaultFactualTargetSize = defaultFactualTargetSize,
        maxChunkChars = maxChunkChars,
        pollIntervalMs = pollIntervalMs.coerceAtLeast(1_500),
        maibotSourceDbDefault = maibotSourceDbDefault,
        maibotTargetDataDir = maibotTargetDataDir,
        pathAliases =
            MemoryImportPathAliases(
                raw = pathAliases.raw,
                lpmm = pathAliases.lpmm,
                maibot = pathAliases.maibot,
                converted = pathAliases.converted,
            ),
    )

private fun MemoryImportTaskDto.toDomain(): MemoryImportTaskSummary =
    MemoryImportTaskSummary(
        taskId = taskId,
        source = source,
        status = status,
        currentStep = currentStep,
        totalChunks = totalChunks,
        doneChunks = doneChunks,
        failedChunks = failedChunks,
        cancelledChunks = cancelledChunks,
        progress = progress,
        taskError = taskError,
        fileCount = fileCount,
        taskKind = taskKind,
        createdAtMillis = createdAt.toEpochMillisOrNull(),
        startedAtMillis = startedAt.toEpochMillisOrNull(),
        finishedAtMillis = finishedAt.toEpochMillisOrNull(),
        updatedAtMillis = updatedAt.toEpochMillisOrNull(),
        cancelOrigin = cancelOrigin,
        retryParentTaskId = retryParentTaskId,
    )
