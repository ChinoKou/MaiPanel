package io.github.chinokou.maipanel.feature.apps.memory.domain

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.common.result.map
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.formatPrettyJsonElement
import io.github.chinokou.maipanel.core.contract.memory.MemoryAutoSaveRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryConfigRawUpdateRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryConfigUpdateRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryRuntimeApi
import io.github.chinokou.maipanel.core.contract.memory.MemoryRuntimeConfigResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemorySelfCheckReportDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryVectorRebuildRequestDto
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.SessionController
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import javax.inject.Inject
import javax.inject.Singleton

/** 运行时健康诊断、自检、向量库管理与记忆插件配置仓储（覆盖 `MemoryRuntimeApi` 全部 14 个端点）。 */
@Singleton
public class MemoryRuntimeRepository
    @Inject
    constructor(
        private val sessionController: SessionController,
    ) {
        private fun activeSession(): BackendSession = sessionController.activeSession.value ?: error("记忆运行态仓库要求当前存在活跃的 BackendSession")

        private val runtimeApi: MemoryRuntimeApi
            get() = activeSession().api(MemoryRuntimeApi::class)

        public suspend fun runtimeConfig(): ApiResult<MemoryRuntimeOverview> =
            runtimeApi.runtimeConfig().map(MemoryRuntimeConfigResponseDto::toDomain)

        public suspend fun selfCheck(): ApiResult<MemorySelfCheckReport> = runtimeApi.selfCheck().map { dto -> dto.report.toDomain() }

        public suspend fun refreshSelfCheck(): ApiResult<MemorySelfCheckReport> =
            runtimeApi.refreshSelfCheck().map { dto -> dto.report.toDomain() }

        public suspend fun autoSave(): ApiResult<Boolean> = runtimeApi.autoSave().map { dto -> dto.autoSave }

        public suspend fun setAutoSave(enabled: Boolean): ApiResult<Boolean> =
            runtimeApi.setAutoSave(MemoryAutoSaveRequestDto(enabled = enabled)).map { dto -> dto.autoSave }

        public suspend fun saveRuntimeConfig(): ApiResult<String> = runtimeApi.saveRuntimeConfig().map { dto -> dto.dataDir }

        public suspend fun vectorSpaces(): ApiResult<List<MemoryVectorSpaceItem>> =
            runtimeApi.vectorSpaces().map { dto ->
                dto.items.map { item ->
                    val fp = item.embeddingFingerprint
                    MemoryVectorSpaceItem(
                        spaceId = item.spaceId,
                        state = item.state,
                        canDelete = item.canDelete,
                        vectorCount = item.vectorCount,
                        paragraphCount = item.counts.paragraph,
                        graphCount = item.counts.graph,
                        singleCount = item.counts.single,
                        sizeBytes = item.sizeBytes,
                        model = fp.str("model"),
                        provider = fp.str("provider"),
                        dimension = fp.int("dimension") ?: 0,
                        lastUsedAtMillis = item.lastUsedAt.toEpochMillisOrNull(),
                    )
                }
            }

        public suspend fun deleteVectorSpace(spaceId: String): ApiResult<String> =
            runtimeApi.deleteVectorSpace(spaceId).map { dto -> dto.deleted.ifBlank { spaceId } }

        public suspend fun rebuildVectors(
            dryRun: Boolean,
            batchSize: Int = 32,
            includeRelations: Boolean? = null,
        ): ApiResult<MemoryVectorRebuildSummary> =
            runtimeApi
                .rebuildVectors(
                    MemoryVectorRebuildRequestDto(
                        dryRun = dryRun,
                        batchSize = batchSize,
                        includeRelations = includeRelations,
                    ),
                ).map { dto ->
                    MemoryVectorRebuildSummary(
                        dryRun = dto.dryRun,
                        paragraphs = dto.counts.paragraphs,
                        entities = dto.counts.entities,
                        relations = dto.counts.relations,
                        total = dto.total,
                        done = dto.done,
                        failed = dto.failed,
                        elapsedMs = dto.elapsedMs,
                        advice = dto.advice.orEmpty(),
                        errors = dto.errors,
                    )
                }

        public suspend fun loadPluginConfigBundle(): ApiResult<MemoryPluginConfigBundle> {
            val configRes = runtimeApi.memoryConfig()
            val rawRes = runtimeApi.memoryConfigRaw()
            val schemaRes = runtimeApi.memoryConfigSchema()
            if (configRes is ApiResult.Failure) return configRes
            val cfg = (configRes as ApiResult.Success).value
            val raw = (rawRes as? ApiResult.Success)?.value
            val schema = (schemaRes as? ApiResult.Success)?.value
            return ApiResult.Success(
                MemoryPluginConfigBundle(
                    configPath = cfg.path.ifBlank { raw?.path.orEmpty() },
                    pluginName =
                        schema
                            ?.schema
                            ?.pluginInfo
                            ?.name
                            .orEmpty(),
                    pluginVersion =
                        schema
                            ?.schema
                            ?.pluginInfo
                            ?.version
                            .orEmpty(),
                    configPrettyJson = formatPrettyJsonElement(cfg.config),
                    schemaSectionNames =
                        schema
                            ?.schema
                            ?.sections
                            ?.keys
                            ?.toList()
                            .orEmpty(),
                    rawToml = raw?.config.orEmpty(),
                    usingDefault = raw?.usingDefault ?: false,
                ),
            )
        }

        public suspend fun updateMemoryConfigJson(rawJson: String): ApiResult<String> {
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
                            request = RequestSummary(method = "PUT", pathTemplate = "/api/webui/memory/config"),
                            reason = "配置 JSON 格式无效，须为 JSON 对象",
                        ),
                    )
            return runtimeApi.updateMemoryConfig(MemoryConfigUpdateRequestDto(config = parsed)).map { dto ->
                dto.message ?: dto.configPath
            }
        }

        public suspend fun updateMemoryConfigRaw(rawToml: String): ApiResult<String> =
            runtimeApi.updateMemoryConfigRaw(MemoryConfigRawUpdateRequestDto(config = rawToml)).map { dto ->
                dto.message ?: dto.configPath
            }
    }

/** 综合运行时字段判定长期记忆健康等级。 */
public fun computeMemoryHealthLevel(
    memoryEnabled: Boolean,
    runtimeReady: Boolean,
    retrievalReady: Boolean,
    vectorRebuildRequired: Boolean,
    isMigrating: Boolean,
    isRecovering: Boolean,
    degraded: Boolean,
    embeddingDegraded: Boolean,
): MemoryHealthLevel =
    when {
        !memoryEnabled -> MemoryHealthLevel.Disabled
        !runtimeReady -> MemoryHealthLevel.Unavailable
        vectorRebuildRequired -> MemoryHealthLevel.RebuildRequired
        isMigrating -> MemoryHealthLevel.Migrating
        isRecovering -> MemoryHealthLevel.Recovering
        degraded || embeddingDegraded || !retrievalReady -> MemoryHealthLevel.Degraded
        else -> MemoryHealthLevel.Ready
    }

private fun MemoryRuntimeConfigResponseDto.toDomain(): MemoryRuntimeOverview {
    val autoMigrationRunning =
        vectorPools?.autoMigration?.let { mig ->
            val state = mig.str("status").lowercase()
            val runningFlag = mig.bool("running") == true
            runningFlag || state in setOf("running", "migrating", "in_progress")
        } ?: false
    val recovering =
        vectorHealth?.let { vh ->
            val state = vh.str("status").lowercase()
            vh.bool("recovering") == true || state in setOf("recovering", "rebuilding")
        } ?: false || paragraphVectorBackfillRunning > 0

    val healthLevel =
        computeMemoryHealthLevel(
            memoryEnabled = memoryEnabled,
            runtimeReady = runtimeReady,
            retrievalReady = retrievalReady,
            vectorRebuildRequired = vectorRebuildRequired,
            isMigrating = autoMigrationRunning,
            isRecovering = recovering,
            degraded = degraded,
            embeddingDegraded = embeddingDegraded,
        )

    val pools =
        buildList {
            vectorPools?.singlePool?.let { p ->
                add(MemoryVectorPoolSummary("single", p.available, p.dimension, p.numVectors))
            }
            vectorPools?.paragraphPool?.let { p ->
                add(MemoryVectorPoolSummary("paragraph", p.available, p.dimension, p.numVectors))
            }
            vectorPools?.graphPool?.let { p ->
                add(MemoryVectorPoolSummary("graph", p.available, p.dimension, p.numVectors))
            }
        }

    return MemoryRuntimeOverview(
        healthLevel = healthLevel,
        memoryEnabled = memoryEnabled,
        runtimeReady = runtimeReady,
        retrievalReady = retrievalReady,
        degraded = degraded,
        embeddingDegraded = embeddingDegraded,
        embeddingDegradedReason = embeddingDegradedReason,
        retrievalMode = retrievalMode,
        availableChannels = availableChannels,
        unavailableChannels = unavailableChannels,
        dataDir = dataDir,
        embeddingDimension = embeddingDimension,
        storedVectorDimension = storedVectorDimension,
        embeddingFingerprintStatus = embeddingFingerprintStatus,
        vectorRebuildRequired = vectorRebuildRequired,
        vectorRebuildMessage = vectorRebuildMessage,
        autoSave = autoSave,
        relationVectorsEnabled = relationVectorsEnabled,
        vectorPoolsReady = vectorPoolsReady,
        vectorPoolsEffectiveMode = vectorPoolsEffectiveMode.ifBlank { vectorPools?.effectiveMode.orEmpty() },
        pools = pools,
        isMigrating = autoMigrationRunning,
        isRecovering = recovering,
        backfillPending = paragraphVectorBackfillPending,
        backfillRunning = paragraphVectorBackfillRunning,
        backfillFailed = paragraphVectorBackfillFailed,
        backfillDone = paragraphVectorBackfillDone,
        vectorHealthPretty = vectorHealth?.let(::formatPrettyJsonElement).orEmpty(),
    )
}

private fun MemorySelfCheckReportDto.toDomain(): MemorySelfCheckReport =
    MemorySelfCheckReport(
        ok = ok,
        code = code,
        message = message,
        configuredDimension = configuredDimension,
        vectorStoreDimension = vectorStoreDimension,
        detectedDimension = detectedDimension,
        encodedDimension = encodedDimension,
        elapsedMs = elapsedMs,
        checkedAtMillis = checkedAt.toEpochMillisOrNull(),
    )

private fun JsonObject?.str(key: String): String = (this?.get(key) as? JsonPrimitive)?.contentOrNull.orEmpty()

private fun JsonObject?.bool(key: String): Boolean? = (this?.get(key) as? JsonPrimitive)?.booleanOrNull

private fun JsonObject?.int(key: String): Int? = (this?.get(key) as? JsonPrimitive)?.intOrNull
