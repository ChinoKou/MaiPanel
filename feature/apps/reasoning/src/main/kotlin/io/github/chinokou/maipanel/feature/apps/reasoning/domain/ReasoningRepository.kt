package io.github.chinokou.maipanel.feature.apps.reasoning.domain

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.map
import io.github.chinokou.maipanel.core.contract.config.ConfigApi
import io.github.chinokou.maipanel.core.contract.config.modelEntries
import io.github.chinokou.maipanel.core.contract.reasoning.ReasoningApi
import io.github.chinokou.maipanel.core.contract.reasoning.ReasoningFileDto
import io.github.chinokou.maipanel.core.contract.reasoning.ReasoningFileListDto
import io.github.chinokou.maipanel.core.contract.reasoning.ReasoningReplayRequestDto
import io.github.chinokou.maipanel.core.contract.reasoning.ReasoningSchemaConstants
import io.github.chinokou.maipanel.core.contract.reasoning.ReasoningToolCallRecordDto
import io.github.chinokou.maipanel.core.contract.reasoning.parseAvatarEndpointTarget
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.SessionController
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import javax.inject.Inject
import javax.inject.Singleton

/** 推理过程应用 HTTP 仓库（封装 `ReasoningApi` 阶段记录、工具追踪、重放与 `ConfigApi` 的模型列表与 Prompt 预览）。 */
@Singleton
public class ReasoningRepository
    @Inject
    constructor(
        private val sessionController: SessionController,
    ) {
        /** 当前已就绪会话所属的实例 id；仅在 `SessionState.Ready` 时非空。 */
        public val readyProfileId: StateFlow<ProfileId?>
            get() = sessionController.readyProfileId

        private fun activeSession(): BackendSession =
            sessionController.activeSession.value
                ?: error("推理过程仓库要求当前存在活跃的 BackendSession")

        public suspend fun loadStages(): ApiResult<List<ReasoningStageCard>> =
            activeSession().api(ReasoningApi::class).stages().map { dto ->
                dto.stageInfos.map { info ->
                    ReasoningStageCard(
                        name = info.name,
                        displayLabel = ReasoningSchemaParser.formatStageName(info.name),
                        sessionCount = info.sessionCount,
                        latestModifiedEpochMillis = (info.latestModifiedAt * 1_000.0).toLong(),
                    )
                }
            }

        public suspend fun deleteStage(stage: String): ApiResult<Int> =
            activeSession().api(ReasoningApi::class).deleteStage(stage).map { it.deletedFiles }

        public suspend fun loadFiles(
            stage: String,
            session: String? = null,
            action: String? = null,
            search: String? = null,
            targetStem: String? = null,
            page: Int = 1,
            pageSize: Int = 50,
        ): ApiResult<ReasoningFilePageResult> =
            activeSession()
                .api(ReasoningApi::class)
                .files(
                    stage = stage,
                    session = session?.takeIf(String::isNotBlank),
                    action = action?.takeIf(String::isNotBlank),
                    search = search?.takeIf(String::isNotBlank),
                    targetStem = targetStem?.takeIf(String::isNotBlank),
                    page = page,
                    pageSize = pageSize,
                ).map { dto: ReasoningFileListDto ->
                    ReasoningFilePageResult(
                        total = dto.total,
                        page = dto.page,
                        pageSize = dto.pageSize,
                        selectedSession = dto.selectedSession,
                        sessions =
                            dto.sessionInfos.map { s ->
                                ReasoningSessionOption(
                                    id = s.name,
                                    displayName = s.displayName.ifBlank { s.name },
                                    subtitle =
                                        listOfNotNull(
                                            s.platform.takeIf(String::isNotBlank),
                                            s.chatType.takeIf(String::isNotBlank),
                                            s.targetId.takeIf(String::isNotBlank),
                                        ).joinToString(" · "),
                                    platform = s.platform,
                                    chatType = s.chatType,
                                )
                            },
                        items =
                            dto.items.map { item ->
                                ReasoningRecordSummary(
                                    stage = item.stage,
                                    sessionId = item.sessionId,
                                    sessionDisplayName = item.sessionDisplayName.orEmpty().ifBlank { item.sessionId },
                                    stem = item.stem,
                                    timestampMillis =
                                        item.timestamp ?: if (item.modifiedAt > 0.0) (item.modifiedAt * 1_000.0).toLong() else 0L,
                                    displayTitle = item.displayTitle.orEmpty(),
                                    actionPreview = item.actionPreview.orEmpty(),
                                    outputPreview = item.outputPreview.orEmpty(),
                                    modelName = item.modelName.orEmpty(),
                                    durationMs = item.durationMs,
                                    promptTokens = item.promptTokens,
                                    completionTokens = item.completionTokens,
                                    totalTokens = item.totalTokens,
                                    textPath = item.textPath,
                                    htmlPath = item.htmlPath,
                                    jsonPath = item.jsonPath,
                                    relatedJsonPaths = item.relatedJsonPaths,
                                    selectedExpressions =
                                        item.selectedExpressions
                                            .orEmpty()
                                            .map { expr ->
                                                ReasoningSelectedExpression(
                                                    situation = expr.situation,
                                                    style = expr.style,
                                                )
                                            },
                                )
                            },
                    )
                }

        public suspend fun loadFile(path: String): ApiResult<ReasoningLoadedFile> =
            activeSession().api(ReasoningApi::class).file(path).map { dto: ReasoningFileDto ->
                ReasoningLoadedFile(
                    path = dto.path,
                    content = dto.content,
                    modelName = dto.modelName.orEmpty(),
                    durationMs = dto.durationMs,
                    promptTokens = dto.promptTokens,
                    completionTokens = dto.completionTokens,
                    totalTokens = dto.totalTokens,
                    messageAvatars =
                        dto.messageAvatars.mapValues { (_, av) ->
                            val target: Pair<String, List<Pair<String, String>>>? = av.parseAvatarEndpointTarget()
                            ReasoningAvatarInfo(
                                messageId = av.messageId,
                                platform = av.platform,
                                userId = av.userId,
                                displayName = av.displayName,
                                avatarUrl = av.avatarUrl,
                                avatarPath = target?.first,
                                avatarQuery = target?.second.orEmpty(),
                            )
                        },
                )
            }

        public suspend fun loadHtml(path: String): ApiResult<String> = activeSession().api(ReasoningApi::class).html(path)

        public suspend fun loadPromptPreview(path: String): ApiResult<String> = activeSession().api(ConfigApi::class).promptPreview(path)

        public suspend fun findToolCallRecords(
            session: String,
            sourceStem: String,
            sourceStage: String?,
            callIds: List<String>,
        ): ApiResult<Map<String, PromptRecordTarget>> =
            activeSession()
                .api(ReasoningApi::class)
                .toolCallRecords(session = session, sourceStem = sourceStem, sourceStage = sourceStage, callIds = callIds)
                .map { dto ->
                    dto.records
                        .filter { it.callId.isNotBlank() && it.stem.isNotBlank() }
                        .associate { rec: ReasoningToolCallRecordDto ->
                            rec.callId to PromptRecordTarget(stage = rec.stage, session = rec.session, stem = rec.stem)
                        }
                }

        public suspend fun findToolCallSource(
            session: String,
            stage: String,
            stem: String,
            callId: String,
        ): ApiResult<PromptRecordTarget?> =
            activeSession()
                .api(ReasoningApi::class)
                .toolCallSource(session = session, stage = stage, stem = stem, callId = callId)
                .map { dto ->
                    dto.record?.takeIf { it.stem.isNotBlank() }?.let { rec ->
                        PromptRecordTarget(stage = rec.stage, session = rec.session, stem = rec.stem)
                    }
                }

        public suspend fun loadAvailableModelNames(): ApiResult<List<String>> =
            activeSession().api(ConfigApi::class).modelConfig().map { dto ->
                dto.config
                    .modelEntries()
                    .mapNotNull { entry -> (entry["name"] as? JsonPrimitive)?.contentOrNull?.trim() }
                    .filter(String::isNotBlank)
                    .distinct()
            }

        public suspend fun executeReplay(
            sourcePath: String?,
            stage: String,
            modelName: String,
            requestItems: List<JsonObject>,
            toolDefinitions: List<JsonObject>? = null,
            temperature: Double?,
            maxTokens: Int?,
            runIndex: Int,
        ): ApiResult<ReplayRunOutcome> =
            activeSession()
                .api(ReasoningApi::class)
                .replay(
                    ReasoningReplayRequestDto(
                        sourcePath = sourcePath,
                        stage = stage,
                        modelName = modelName,
                        itemSchemaVersion = ReasoningSchemaConstants.ITEM_SCHEMA_VERSION,
                        requestItems = requestItems,
                        toolDefinitions = toolDefinitions,
                        temperature = temperature,
                        maxTokens = maxTokens,
                    ),
                ).map { dto ->
                    val outputItems: List<ReasoningContextItem> =
                        dto.outputItems.mapIndexedNotNull { idx, obj ->
                            ReasoningSchemaParser.parseContextItemObject(obj, idx, "replay-$runIndex")
                        }
                    val attempts: List<ReasoningGenerationAttempt> =
                        ReasoningSchemaParser.parseGenerationAttempts(dto.generationAttempts, requestItems.size)
                    ReplayRunOutcome(
                        runIndex = runIndex,
                        success = dto.success,
                        modelName = dto.modelName.ifBlank { modelName },
                        durationMs = dto.durationMs,
                        promptTokens = dto.promptTokens,
                        completionTokens = dto.completionTokens,
                        totalTokens = dto.totalTokens,
                        cacheHitTokens = dto.promptCacheHitTokens,
                        errorMessage = dto.message,
                        outputItems = outputItems,
                        attempts = attempts,
                    )
                }
    }

public data class ReasoningFilePageResult(
    public val total: Int,
    public val page: Int,
    public val pageSize: Int,
    public val selectedSession: String,
    public val sessions: List<ReasoningSessionOption>,
    public val items: List<ReasoningRecordSummary>,
)

public data class ReasoningLoadedFile(
    public val path: String,
    public val content: String,
    public val modelName: String,
    public val durationMs: Double?,
    public val promptTokens: Int?,
    public val completionTokens: Int?,
    public val totalTokens: Int?,
    public val messageAvatars: Map<String, ReasoningAvatarInfo>,
)
