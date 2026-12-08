package io.github.chinokou.maipanel.tools.contractextract

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.auth.AuthApi
import io.github.chinokou.maipanel.core.contract.auth.AuthCheckDto
import io.github.chinokou.maipanel.core.contract.auth.VerifyRequestDto
import io.github.chinokou.maipanel.core.contract.auth.VerifyResponseDto
import io.github.chinokou.maipanel.core.contract.auth.WEBUI_VERSION_QUERY
import io.github.chinokou.maipanel.core.contract.auth.coreVersion
import io.github.chinokou.maipanel.core.contract.avatarEmoji.AvatarEmojiApi
import io.github.chinokou.maipanel.core.contract.avatarEmoji.EmojiMutationResponseDto
import io.github.chinokou.maipanel.core.contract.avatarEmoji.EmojiUpdateRequestDto
import io.github.chinokou.maipanel.core.contract.avatarEmoji.ImageEndpoints
import io.github.chinokou.maipanel.core.contract.avatarEmoji.TransferEndpoints
import io.github.chinokou.maipanel.core.contract.avatarEmoji.UserEmojiCreateResponseDto
import io.github.chinokou.maipanel.core.contract.chat.ChatAdapterStatusQueryRequestDto
import io.github.chinokou.maipanel.core.contract.chat.ChatAdapterStatusResponseDto
import io.github.chinokou.maipanel.core.contract.chat.ChatApi
import io.github.chinokou.maipanel.core.contract.chat.ChatPrivateReplyPauseRequestDto
import io.github.chinokou.maipanel.core.contract.chat.ChatPrivateReplyPauseSetting
import io.github.chinokou.maipanel.core.contract.chat.ChatPromptSaveRequestDto
import io.github.chinokou.maipanel.core.contract.chat.ChatSessionDeleteResponseDto
import io.github.chinokou.maipanel.core.contract.compat.CoreVersion
import io.github.chinokou.maipanel.core.contract.config.ApiProviderEntry
import io.github.chinokou.maipanel.core.contract.config.ConfigApi
import io.github.chinokou.maipanel.core.contract.config.ModelConfigDocument
import io.github.chinokou.maipanel.core.contract.config.ModelConfigVersionCreateDto
import io.github.chinokou.maipanel.core.contract.config.ModelConfigVersionRenameDto
import io.github.chinokou.maipanel.core.contract.corpus.CorpusApi
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionCreateRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionExportRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionReviewStatusRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.ExpressionUpdateRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.JargonCreateRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.JargonExportRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.JargonUpdateRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.PrepareTextRequestDto
import io.github.chinokou.maipanel.core.contract.corpus.PrepareTextResponseDto
import io.github.chinokou.maipanel.core.contract.files.FileAssetDto
import io.github.chinokou.maipanel.core.contract.files.FilesApi
import io.github.chinokou.maipanel.core.contract.files.FilesChatUploadEndpoint
import io.github.chinokou.maipanel.core.contract.files.FilesTransferDownloadEndpoint
import io.github.chinokou.maipanel.core.contract.files.extractTransferToken
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphApi
import io.github.chinokou.maipanel.core.contract.memory.MemoryImageApi
import io.github.chinokou.maipanel.core.contract.memory.MemoryImportApi
import io.github.chinokou.maipanel.core.contract.memory.MemoryMaintenanceApi
import io.github.chinokou.maipanel.core.contract.memory.MemoryPersonsApi
import io.github.chinokou.maipanel.core.contract.memory.MemoryRecordsApi
import io.github.chinokou.maipanel.core.contract.memory.MemoryRuntimeApi
import io.github.chinokou.maipanel.core.contract.memory.MemoryTuningApi
import io.github.chinokou.maipanel.core.contract.models.ModelTestDto
import io.github.chinokou.maipanel.core.contract.models.ModelsApi
import io.github.chinokou.maipanel.core.contract.models.TestModelRequestDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatBotMessageEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatClientDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatMessageSendRequestDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatMessageSendResponseDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatNicknameUpdateRequestDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatNicknameUpdateResponseDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatSessionCloseResponseDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatSessionInfoEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatSessionOpenRequestDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatSessionOpenResponseDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatUserMessageEventDto
import io.github.chinokou.maipanel.core.contract.realtime.LogsEntryEventDto
import io.github.chinokou.maipanel.core.contract.realtime.LogsSnapshotEventDto
import io.github.chinokou.maipanel.core.contract.realtime.LogsSubscribeRequestDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorHistoryLoadRequestDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorHistoryLoadResponseDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorModes
import io.github.chinokou.maipanel.core.contract.realtime.MonitorPlannerSnapshotDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSessionsSnapshotEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorStageSnapshotEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSubscribeRequestDto
import io.github.chinokou.maipanel.core.contract.realtime.RealtimeDomainNames
import io.github.chinokou.maipanel.core.contract.realtime.RealtimeWsEndpoint
import io.github.chinokou.maipanel.core.contract.realtime.localDateTime
import io.github.chinokou.maipanel.core.contract.reasoning.ReasoningApi
import io.github.chinokou.maipanel.core.contract.reasoning.ReasoningReplayRequestDto
import io.github.chinokou.maipanel.core.contract.reasoning.ReasoningReplayResponseDto
import io.github.chinokou.maipanel.core.contract.reasoning.ReasoningSchemaConstants
import io.github.chinokou.maipanel.core.contract.reasoning.ReasoningStructuredPromptParser
import io.github.chinokou.maipanel.core.contract.statistics.StatisticsApi
import io.github.chinokou.maipanel.core.contract.system.SystemApi
import io.github.chinokou.maipanel.core.liveinstance.LiveMaiBot
import io.github.chinokou.maipanel.core.network.realtime.ContractRealtimeDomains
import io.github.chinokou.maipanel.core.network.realtime.REALTIME_MAIN_TOPIC
import io.github.chinokou.maipanel.core.network.realtime.RealtimeEvent
import io.github.chinokou.maipanel.core.network.realtime.observingRawFrames
import io.github.chinokou.maipanel.core.network.transfer.TransferEvent
import io.github.chinokou.maipanel.core.network.transfer.TransferFile
import io.github.chinokou.maipanel.core.network.transfer.TransferSink
import io.github.chinokou.maipanel.core.network.transfer.TransferSources
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import javax.imageio.ImageIO

internal class CaseFailure(
    message: String,
    val unavailable: Boolean = false,
) : IllegalStateException(message)

internal fun <T> ApiResult<T>.value(operation: String): T =
    when (this) {
        is ApiResult.Success -> {
            value
        }

        is ApiResult.Failure -> {
            val request = error.request
            val detail =
                when (val failure = error) {
                    is ApiError.Http -> "HTTP ${failure.status} ${failure.message.orEmpty()}".trim()
                    is ApiError.Contract -> "响应无法解析：${failure.reason}"
                    else -> failure.javaClass.simpleName
                }
            throw CaseFailure("$operation · ${request.method} ${request.pathTemplate} · $detail", error is ApiError.Network)
        }
    }

private fun expect(
    condition: Boolean,
    message: String,
) {
    if (!condition) throw CaseFailure(message)
}

internal class LiveScenarios(
    private val bot: LiveMaiBot,
    private val mockLlm: MockOpenAiServer,
    private val recorder: SampleRecorder,
) {
    private val auth = bot.api(AuthApi::class)
    private val config = bot.api(ConfigApi::class)
    private val modelsApi = bot.api(ModelsApi::class)
    private val system = bot.api(SystemApi::class)
    private val statistics = bot.api(StatisticsApi::class)
    private val chat = bot.api(ChatApi::class)
    private val avatarEmoji = bot.api(AvatarEmojiApi::class)
    private val corpus = bot.api(CorpusApi::class)
    private val memoryRecords = bot.api(MemoryRecordsApi::class)
    private val memoryPersons = bot.api(MemoryPersonsApi::class)
    private val memoryGraph = bot.api(MemoryGraphApi::class)
    private val memoryImage = bot.api(MemoryImageApi::class)
    private val memoryImport = bot.api(MemoryImportApi::class)
    private val memoryMaintenance = bot.api(MemoryMaintenanceApi::class)
    private val memoryTuning = bot.api(MemoryTuningApi::class)
    private val memoryRuntime = bot.api(MemoryRuntimeApi::class)
    private val files = bot.api(FilesApi::class)
    private val reasoning = bot.api(ReasoningApi::class)
    private val rawClient: HttpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build()

    // -------------------------------------------------------------------------
    // 1. 连接底座与认证
    // -------------------------------------------------------------------------

    suspend fun identify(version: CoreVersion) {
        val compat = auth.versionCompatibility(WEBUI_VERSION_QUERY).value("AuthApi.versionCompatibility")
        val actual = compat.coreVersion()
        check(actual == version) { "实例自报版本 $actual 与目标 $version 不一致" }
        val encodedQuery = URLEncoder.encode(WEBUI_VERSION_QUERY, StandardCharsets.UTF_8)
        captureGetSample("auth", "version-compatibility-real", "/api/webui/version-compatibility?webui_version=$encodedQuery")
    }

    suspend fun handshakeAndAuthSamples() {
        expect(auth.health().value("AuthApi.health").status == "healthy", "AuthApi.health · 状态异常")
        captureGetSample("auth", "health-real", "/api/webui/health")

        expect(auth.authCheck().value("AuthApi.authCheck").authenticated, "AuthApi.authCheck · 专用实例凭证未获认可")
        captureGetSample("auth", "auth-check-real", "/api/webui/auth/check")

        expect(!auth.setupStatus().value("AuthApi.setupStatus").isFirstSetup, "AuthApi.setupStatus · 首次配置状态异常")
        captureGetSample("auth", "setup-status-real", "/api/webui/setup/status")
    }

    fun anonymousAndInvalidTokenProbes() {
        val anonCheck = rawRequest(method = "GET", path = "/api/webui/auth/check", includeCookie = false)
        expect(anonCheck.statusCode() == 200, "匿名 GET /api/webui/auth/check · HTTP ${anonCheck.statusCode()}")
        val anonDto = ContractJson.decodeFromString<AuthCheckDto>(anonCheck.body())
        expect(!anonDto.authenticated, "匿名 GET /api/webui/auth/check · 期望 authenticated == false")

        val badTokenBody = ContractJson.encodeToString(VerifyRequestDto(Secret.of("invalid-token-probe")))
        val badVerify =
            rawRequest(
                method = "POST",
                path = "/api/webui/auth/verify",
                body = badTokenBody,
                includeCookie = false,
            )
        expect(badVerify.statusCode() in setOf(200, 401), "无效令牌 POST /api/webui/auth/verify · HTTP ${badVerify.statusCode()}")
        if (badVerify.statusCode() == 200) {
            val verifyDto = ContractJson.decodeFromString<VerifyResponseDto>(badVerify.body())
            expect(!verifyDto.valid, "无效令牌 POST /api/webui/auth/verify · 期望 valid == false")
        }
    }

    // -------------------------------------------------------------------------
    // 2. 系统状态、本地存储与更新公告（离线）
    // -------------------------------------------------------------------------

    suspend fun systemOfflineChecks(version: CoreVersion) {
        val status = system.status().value("SystemApi.status")
        expect(status.running, "SystemApi.status · 期望 running == true")
        expect(status.version.contains(version.toString()), "SystemApi.status · 版本 ${status.version} 与 $version 不一致")
        captureGetSample("system", "system-status-real", "/api/webui/system/status")

        val cache = system.localCache().value("SystemApi.localCache")
        expect(cache.database.totalSize >= 0L, "SystemApi.localCache · database.totalSize 无效")
        captureGetSample("system", "local-cache-real", "/api/webui/system/local-cache")

        val forcedNotice = system.updateNotice(force = true).value("SystemApi.updateNotice(force=true)")
        expect(forcedNotice.pending && forcedNotice.content.isNotBlank(), "SystemApi.updateNotice · 期望强制模式返回待展示公告")
        captureGetSample("system", "update-notice-real", "/api/webui/system/update-notice?force=true")

        val ack = system.acknowledgeUpdateNotice().value("SystemApi.acknowledgeUpdateNotice")
        expect(ack.success, "SystemApi.acknowledgeUpdateNotice · 确认失败")
        val afterAck = system.updateNotice(force = false).value("SystemApi.updateNotice(force=false)")
        expect(!afterAck.pending, "SystemApi.updateNotice · 确认后仍处于 pending 状态")

        val history = system.updateHistory(offset = 0, limit = 3, beforeVersion = null, section = null).value("SystemApi.updateHistory")
        expect(history.entries.size <= 3, "SystemApi.updateHistory · 分页条数超限")
    }

    // -------------------------------------------------------------------------
    // 3. 配置与模型副本（在假 OpenAI 切换之前完成原始采样）
    // -------------------------------------------------------------------------

    suspend fun botSettings() {
        val fields =
            config
                .botSchema()
                .value("ConfigApi.botSchema")
                .schema.fields
        val values = config.botConfig().value("ConfigApi.botConfig").config
        expect(fields.isNotEmpty() && fields.any { it.name in values }, "ConfigApi.botConfig · schema 中没有可以读取的配置分区")
    }

    suspend fun models() {
        val fields =
            config
                .modelSchema()
                .value("ConfigApi.modelSchema")
                .schema.fields
        val document = config.modelConfig().value("ConfigApi.modelConfig").config
        expect(fields.any { it.name == "models" } && "models" in document.rest, "ConfigApi.modelConfig · 缺少 models 配置分区")
    }

    suspend fun modelCopies() {
        val before = config.modelVersions().value("ConfigApi.modelVersions")
        val copy = config.createModelVersion(ModelConfigVersionCreateDto("MaiPanel sample")).value("ConfigApi.createModelVersion").version
        expect(
            copy.id.isNotBlank() && copy.id != before.activeVersion.id && before.versions.none { it.id == copy.id },
            "ConfigApi.createModelVersion · 没有返回新副本 ID",
        )
        try {
            config.renameModelVersion(copy.id, ModelConfigVersionRenameDto("MaiPanel renamed")).value("ConfigApi.renameModelVersion")
            val listed = config.modelVersions().value("ConfigApi.modelVersions")
            expect(
                listed.versions.singleOrNull { it.id == copy.id }?.label == "MaiPanel renamed",
                "ConfigApi.renameModelVersion · 重新读取后副本名称不符",
            )
            expect(listed.activeVersion.id == before.activeVersion.id, "ConfigApi.renameModelVersion · 当前启用配置发生变化")
            captureGetSample("config", "model-versions-real", "/api/webui/config/model/versions")
        } finally {
            config.deleteModelVersion(copy.id).value("ConfigApi.deleteModelVersion")
        }
        expect(
            config
                .modelVersions()
                .value("ConfigApi.modelVersions")
                .versions
                .none { it.id == copy.id },
            "ConfigApi.deleteModelVersion · 删除后仍能读取副本",
        )
    }

    // -------------------------------------------------------------------------
    // 4. 切换本机假 OpenAI 并验证 ModelsApi
    // -------------------------------------------------------------------------

    suspend fun configureMockProviderAndVerifyModels() {
        val current = config.modelConfig().value("ConfigApi.modelConfig").config
        val updated = buildMockModelConfig(current, mockLlm.baseUrl)
        config.updateModelConfig(updated).value("ConfigApi.updateModelConfig")

        val clientTypes = modelsApi.clientTypes().value("ModelsApi.clientTypes")
        expect(clientTypes.clientTypes.isNotEmpty(), "ModelsApi.clientTypes · 客户端类型列表为空")

        val listed =
            modelsApi
                .listModels(
                    providerName = MockOpenAiServer.MOCK_PROVIDER_NAME,
                    parser = "openai",
                    endpoint = "/models",
                ).value("ModelsApi.listModels")
        expect(
            listed.models.any { it.id == MockOpenAiServer.MOCK_CHAT_MODEL },
            "ModelsApi.listModels · 未返回假服务端模型列表",
        )

        val conn = modelsApi.testConnectionByName(MockOpenAiServer.MOCK_PROVIDER_NAME).value("ModelsApi.testConnectionByName")
        expect(conn.networkOk && conn.apiKeyValid != false, "ModelsApi.testConnectionByName · 假服务端连通或鉴权未通过")

        val testBody = ContractJson.encodeToString(TestModelRequestDto(modelName = MockOpenAiServer.MOCK_CHAT_MODEL))
        val testRaw = rawPostJson("/api/webui/models/test-model", testBody)
        val testDto = ContractJson.decodeFromString<ModelTestDto>(Json.encodeToString(JsonObject.serializer(), testRaw))
        expect(testDto.success, "ModelsApi.testModel · 假服务端模型测试失败：${testDto.error}")
        recorder.record("models", "test-model-real", testRaw)
    }

    // -------------------------------------------------------------------------
    // 5. 麦麦日志（WS logs 域）
    // -------------------------------------------------------------------------

    suspend fun realtimeLogsFlow() =
        coroutineScope {
            val realtime = bot.session().realtime(RealtimeWsEndpoint)
            realtime.start()

            val snapshotFrame = CompletableDeferred<JsonObject>()
            val entryFrame = CompletableDeferred<JsonObject>()

            val observingLogs =
                ContractRealtimeDomains.logs().observingRawFrames { event, data ->
                    val obj = runCatching { Json.parseToJsonElement(data).jsonObject }.getOrNull() ?: return@observingRawFrames
                    when (event) {
                        "snapshot" -> if (!snapshotFrame.isCompleted) snapshotFrame.complete(obj)
                        "entry" -> if (!entryFrame.isCompleted) entryFrame.complete(obj)
                    }
                }

            val snapshotDecoded = CompletableDeferred<LogsSnapshotEventDto>()
            val entryDecoded = CompletableDeferred<LogsEntryEventDto>()

            val subJob =
                launch(start = CoroutineStart.UNDISPATCHED) {
                    realtime
                        .subscribe(
                            domain = observingLogs,
                            topic = REALTIME_MAIN_TOPIC,
                            data = ContractJson.encodeToString(LogsSubscribeRequestDto(replay = 50)),
                        ).collect { item ->
                            when (item) {
                                is RealtimeEvent.Domain -> {
                                    when (val payload = item.payload) {
                                        is LogsSnapshotEventDto -> if (!snapshotDecoded.isCompleted) snapshotDecoded.complete(payload)
                                        is LogsEntryEventDto -> if (!entryDecoded.isCompleted) entryDecoded.complete(payload)
                                    }
                                }

                                is RealtimeEvent.Undecodable -> {
                                    val cause =
                                        runCatching {
                                            val env = Json.parseToJsonElement(item.raw).jsonObject
                                            val dataText = env["data"]?.toString().orEmpty()
                                            val eventName = (env["event"] as? JsonPrimitive)?.content.orEmpty()
                                            when (eventName) {
                                                "snapshot" -> ContractJson.decodeFromString<LogsSnapshotEventDto>(dataText)
                                                "entry" -> ContractJson.decodeFromString<LogsEntryEventDto>(dataText)
                                                else -> error("未知事件 $eventName")
                                            }
                                        }.exceptionOrNull()?.message ?: "未知解码错误"
                                    val failure = CaseFailure("WS logs 收到无法解码帧（$cause）：${item.raw.take(300)}")
                                    snapshotDecoded.completeExceptionally(failure)
                                    entryDecoded.completeExceptionally(failure)
                                }

                                is RealtimeEvent.Reconnected -> {}
                            }
                        }
                }

            try {
                val snapshot = withTimeout(15_000L) { snapshotDecoded.await() }
                expect(snapshot.entries.isNotEmpty(), "WS logs snapshot · 期望初始回放条目非空")
                expect(
                    snapshot.entries.all { it.level.isNotBlank() && it.localDateTime() != null },
                    "WS logs snapshot · 存在缺少 level 或非法时间的条目",
                )
                recorder.record("realtime", "logs-snapshot-real", withTimeout(5_000L) { snapshotFrame.await() })

                // 主动调用会产生 INFO 日志的接口以即时触发实时 entry 推送
                val tempCopy =
                    config
                        .createModelVersion(ModelConfigVersionCreateDto("MaiPanel log probe"))
                        .value("ConfigApi.createModelVersion(触发实时日志)")
                        .version
                try {
                    val entry = withTimeout(15_000L) { entryDecoded.await() }
                    expect(entry.entry.level.isNotBlank() && entry.entry.localDateTime() != null, "WS logs entry · 实时日志条目无效")
                    recorder.record("realtime", "logs-entry-real", withTimeout(5_000L) { entryFrame.await() })
                } finally {
                    config.deleteModelVersion(tempCopy.id).value("ConfigApi.deleteModelVersion(清理日志探针)")
                }
            } finally {
                subJob.cancel()
                delay(200L)
            }
        }

    // -------------------------------------------------------------------------
    // 6. 聊天元信息与用户表情循环
    // -------------------------------------------------------------------------

    suspend fun chatMetaAndUserEmojis() {
        val info = chat.info().value("ChatApi.info")
        expect(info.platform.isNotBlank(), "ChatApi.info · 缺少 platform")
        captureGetSample("chat", "info-real", "/api/chat/info")

        chat.platforms().value("ChatApi.platforms")
        captureGetSample("chat", "platforms-real", "/api/chat/platforms")

        chat.adapterPolicyDefaults().value("ChatApi.adapterPolicyDefaults")
        captureGetSample("chat", "adapter-policy-defaults-real", "/api/chat/adapters/policy/defaults")

        val emojiUserId = "webui_owner"
        val pngBytes = Base64.getDecoder().decode(TINY_PNG_BASE64)
        val uploadEvent =
            bot
                .session()
                .transfers
                .upload(
                    endpoint = TransferEndpoints.UserEmojiUpload,
                    parameters = emptyMap(),
                    file = TransferFile(name = "verify.png", contentType = "image/png", source = TransferSources.ofBytes(pngBytes)),
                    fields = listOf("user_id" to emojiUserId),
                    decode = { raw -> ContractJson.decodeFromString<UserEmojiCreateResponseDto>(raw) },
                ).last()
        val uploaded =
            when (uploadEvent) {
                is TransferEvent.Completed -> uploadEvent.result.value("UserEmojiUpload")
                is TransferEvent.Progress -> throw CaseFailure("UserEmojiUpload · 未收到终态结果")
            }
        val emojiId = uploaded.item.id
        expect(emojiId.isNotBlank(), "UserEmojiUpload · 未返回 emoji id")
        try {
            val list = avatarEmoji.userEmojiList(emojiUserId).value("AvatarEmojiApi.userEmojiList")
            expect(list.items.any { it.id == emojiId }, "AvatarEmojiApi.userEmojiList · 未找到刚上传的表情")
            captureGetSample("avatarEmoji", "user-emojis-real", "/api/webui/user-emojis?user_id=$emojiUserId")

            val contentPath = ImageEndpoints.UserEmojiContent.resolvePath(emojiId) + "?user_id=$emojiUserId"
            val imageResponse = rawRequestBytes(method = "GET", path = contentPath)
            expect(imageResponse.statusCode() == 200 && imageResponse.body().isNotEmpty(), "UserEmojiContent · 读取表情图片失败")
        } finally {
            avatarEmoji.deleteUserEmoji(emojiId = emojiId, userId = emojiUserId).value("AvatarEmojiApi.deleteUserEmoji")
        }
        val afterDelete = avatarEmoji.userEmojiList(emojiUserId).value("AvatarEmojiApi.userEmojiList(删除后)")
        expect(afterDelete.items.none { it.id == emojiId }, "AvatarEmojiApi.deleteUserEmoji · 删除后仍存在于列表")
    }

    // -------------------------------------------------------------------------
    // 7-8. 开启文件能力、并发 WS chat + maisaka_monitor、文件传输与会话设置
    // -------------------------------------------------------------------------

    suspend fun realtimeChatObserveFilesAndSettings(): String =
        coroutineScope {
            enableFilesCapability()

            val realtime = bot.session().realtime(RealtimeWsEndpoint)
            realtime.start()

            val monitorSessionsFrame = CompletableDeferred<JsonObject>()
            val monitorStageFrame = CompletableDeferred<JsonObject>()
            val monitorPlannerRawFrames = CopyOnWriteArrayList<JsonObject>()
            val monitorFinalized = CompletableDeferred<MonitorPlannerSnapshotDto>()

            val chatSessionInfoFrame = CompletableDeferred<JsonObject>()
            val chatBotMessageFrame = CompletableDeferred<JsonObject>()
            val chatUserMessageReceived = CompletableDeferred<ChatUserMessageEventDto>()
            val chatBotMessageReceived = CompletableDeferred<ChatBotMessageEventDto>()

            val observingMonitor =
                ContractRealtimeDomains.monitor().observingRawFrames { event, data ->
                    val obj = runCatching { Json.parseToJsonElement(data).jsonObject }.getOrNull() ?: return@observingRawFrames
                    when (event) {
                        "sessions.snapshot" -> {
                            if (!monitorSessionsFrame.isCompleted) monitorSessionsFrame.complete(obj)
                        }

                        "stage.snapshot" -> {
                            if (!monitorStageFrame.isCompleted) monitorStageFrame.complete(obj)
                        }

                        "planner.progress", "planner.delta", "planner.finalized" -> {
                            monitorPlannerRawFrames +=
                                buildJsonObject {
                                    put("event", event)
                                    put("data", obj)
                                }
                        }
                    }
                }

            val observingChat =
                ContractRealtimeDomains.chat().observingRawFrames { event, data ->
                    val obj = runCatching { Json.parseToJsonElement(data).jsonObject }.getOrNull() ?: return@observingRawFrames
                    when (event) {
                        "session_info" -> if (!chatSessionInfoFrame.isCompleted) chatSessionInfoFrame.complete(obj)
                        "bot_message" -> if (!chatBotMessageFrame.isCompleted) chatBotMessageFrame.complete(obj)
                    }
                }

            val monitorSessionsDecoded = CompletableDeferred<MonitorSessionsSnapshotEventDto>()
            val monitorStageDecoded = CompletableDeferred<MonitorStageSnapshotEventDto>()
            val chatSessionInfoDecoded = CompletableDeferred<ChatSessionInfoEventDto>()

            val monitorJob =
                launch(start = CoroutineStart.UNDISPATCHED) {
                    realtime
                        .subscribe(
                            domain = observingMonitor,
                            topic = REALTIME_MAIN_TOPIC,
                            data = ContractJson.encodeToString(MonitorSubscribeRequestDto(mode = MonitorModes.PAGED)),
                        ).collect { item ->
                            if (item is RealtimeEvent.Domain) {
                                when (val payload = item.payload) {
                                    is MonitorSessionsSnapshotEventDto -> {
                                        if (!monitorSessionsDecoded.isCompleted) monitorSessionsDecoded.complete(payload)
                                    }

                                    is MonitorStageSnapshotEventDto -> {
                                        if (!monitorStageDecoded.isCompleted) monitorStageDecoded.complete(payload)
                                    }

                                    is MonitorPlannerSnapshotDto -> {
                                        if (payload.finalized && !monitorFinalized.isCompleted) {
                                            monitorFinalized.complete(payload)
                                        }
                                    }

                                    else -> {}
                                }
                            }
                        }
                }

            val chatJob =
                launch(start = CoroutineStart.UNDISPATCHED) {
                    realtime
                        .subscribe(
                            domain = observingChat,
                            topic = null,
                        ).collect { item ->
                            if (item is RealtimeEvent.Domain) {
                                when (val payload = item.payload) {
                                    is ChatSessionInfoEventDto -> {
                                        if (!chatSessionInfoDecoded.isCompleted) chatSessionInfoDecoded.complete(payload)
                                    }

                                    is ChatUserMessageEventDto -> {
                                        if (!chatUserMessageReceived.isCompleted) chatUserMessageReceived.complete(payload)
                                    }

                                    is ChatBotMessageEventDto -> {
                                        if (!chatBotMessageReceived.isCompleted) chatBotMessageReceived.complete(payload)
                                    }

                                    else -> {}
                                }
                            }
                        }
                }

            val clientSessionId = "verify-session"
            var wsChatSessionId = ""
            try {
                withTimeout(15_000L) {
                    monitorSessionsDecoded.await()
                    monitorStageDecoded.await()
                }
                recorder.record("realtime", "monitor-sessions-snapshot-real", withTimeout(5_000L) { monitorSessionsFrame.await() })
                recorder.record("realtime", "monitor-stage-snapshot-real", withTimeout(5_000L) { monitorStageFrame.await() })

                val openResp =
                    realtime
                        .call(
                            domain = RealtimeDomainNames.CHAT,
                            method = "session.open",
                            session = clientSessionId,
                            payload =
                                ContractJson.encodeToString(
                                    ChatSessionOpenRequestDto(
                                        userName = "契约测试用户",
                                        client = ChatClientDto(type = "webui", name = "MaiPanel Verify"),
                                    ),
                                ),
                            decode = { raw -> ContractJson.decodeFromString<ChatSessionOpenResponseDto>(raw) },
                        ).value("WS chat session.open")
                wsChatSessionId = openResp.sessionId
                expect(wsChatSessionId.isNotBlank(), "WS chat session.open · 未返回 session_id")

                withTimeout(15_000L) { chatSessionInfoDecoded.await() }
                recorder.record("realtime", "chat-session-info-real", withTimeout(5_000L) { chatSessionInfoFrame.await() })

                val nickResp =
                    realtime
                        .call(
                            domain = RealtimeDomainNames.CHAT,
                            method = "session.update_nickname",
                            session = clientSessionId,
                            payload = ContractJson.encodeToString(ChatNicknameUpdateRequestDto(userName = "契约测试用户")),
                            decode = { raw -> ContractJson.decodeFromString<ChatNicknameUpdateResponseDto>(raw) },
                        ).value("WS chat session.update_nickname")
                expect(nickResp.session == clientSessionId, "WS chat session.update_nickname · session 回显不符")

                val sendResp =
                    realtime
                        .call(
                            domain = RealtimeDomainNames.CHAT,
                            method = "message.send",
                            session = clientSessionId,
                            payload =
                                ContractJson.encodeToString(
                                    ChatMessageSendRequestDto(
                                        content = "你好麦麦，这是一条契约验证消息",
                                        userName = "契约测试用户",
                                    ),
                                ),
                            decode = { raw -> ContractJson.decodeFromString<ChatMessageSendResponseDto>(raw) },
                        ).value("WS chat message.send")
                expect(sendResp.accepted, "WS chat message.send · 期望 accepted == true")

                // 并发等待用户回显、机器人回复以及 maisaka_monitor 本轮规划终态
                val userMsgDeferred = async { withTimeout(30_000L) { chatUserMessageReceived.await() } }
                val botMsgDeferred = async { withTimeout(60_000L) { chatBotMessageReceived.await() } }
                val finalizedDeferred = async { withTimeout(60_000L) { monitorFinalized.await() } }

                val userMsg = userMsgDeferred.await()
                val botMsg = botMsgDeferred.await()
                val finalized = finalizedDeferred.await()

                expect(userMsg.content.contains("契约验证消息"), "WS chat user_message · 内容不符")
                expect(botMsg.content.contains(MockOpenAiServer.MOCK_REPLY_TEXT), "WS chat bot_message · 未命中假 OpenAI 回复内容")
                expect(mockLlm.totalCompletions >= 2, "MockOpenAiServer · 未记录到预期数量的模型调用")
                recorder.record("realtime", "chat-bot-message-real", withTimeout(5_000L) { chatBotMessageFrame.await() })

                // 等待片刻确保后续 delta/finalized 帧全部入列
                delay(300L)
                val firstRunId =
                    (finalized.state["run_id"] as? JsonPrimitive)?.content.orEmpty()
                val runFrames =
                    monitorPlannerRawFrames.filter { frame ->
                        val data = frame["data"] as? JsonObject ?: return@filter false
                        firstRunId.isBlank() || (data["run_id"] as? JsonPrimitive)?.content == firstRunId
                    }
                expect(runFrames.isNotEmpty(), "WS maisaka_monitor · 未捕获到 planner 帧序列")
                expect(
                    runFrames.any { (it["event"] as? JsonPrimitive)?.content == "planner.delta" },
                    "WS maisaka_monitor · 真实规划流程未触发 planner.delta 增量帧",
                )
                recorder.record(
                    "realtime",
                    "monitor-planner-sequence-real",
                    buildJsonObject { put("frames", JsonArray(runFrames)) },
                )

                // 对话完成后重新订阅一次 maisaka_monitor，采集包含真实会话摘要的 sessions.snapshot
                monitorJob.cancel()
                delay(200L)
                val populatedSessionsFrame = CompletableDeferred<JsonObject>()
                val observingPopulatedMonitor =
                    ContractRealtimeDomains.monitor().observingRawFrames { event, data ->
                        if (event == "sessions.snapshot" && !populatedSessionsFrame.isCompleted) {
                            runCatching { Json.parseToJsonElement(data).jsonObject }
                                .getOrNull()
                                ?.let { populatedSessionsFrame.complete(it) }
                        }
                    }
                val refreshMonitorJob =
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        realtime
                            .subscribe(
                                domain = observingPopulatedMonitor,
                                topic = REALTIME_MAIN_TOPIC,
                                data = ContractJson.encodeToString(MonitorSubscribeRequestDto(mode = MonitorModes.PAGED)),
                            ).collect {}
                    }
                try {
                    val populatedSessions = withTimeout(10_000L) { populatedSessionsFrame.await() }
                    val sessionArray = populatedSessions["sessions"] as? JsonArray
                    expect(!sessionArray.isNullOrEmpty(), "WS maisaka_monitor · 对话后重订阅 sessions.snapshot 不应为空")
                    recorder.record("realtime", "monitor-sessions-snapshot-real", populatedSessions)
                } finally {
                    refreshMonitorJob.cancel()
                    delay(150L)
                }

                // 利用活跃中的 wsChatSessionId 执行聊天文件上传、文本读取与限时下载令牌循环
                verifyChatFilesCycle(wsChatSessionId)

                // 查询历史与聊天流列表，获取真实持久化 session_id
                val history = chat.history(limit = 50, groupId = null).value("ChatApi.history")
                expect(history.messages.isNotEmpty(), "ChatApi.history · 发送消息后历史为空")
                captureGetSample("chat", "history-real", "/api/chat/history?limit=50")

                val sessions = chat.sessions(limit = 50, offset = 0).value("ChatApi.sessions")
                expect(sessions.sessions.isNotEmpty(), "ChatApi.sessions · 未生成真实聊天流")
                captureGetSample("chat", "sessions-list-real", "/api/chat/sessions?limit=50&offset=0")
                val persistedSessionId = sessions.sessions.first().sessionId

                // 调用 maisaka_monitor history.load 验证分页历史
                val historyLoad =
                    realtime
                        .call(
                            domain = RealtimeDomainNames.MAISAKA_MONITOR,
                            method = "history.load",
                            payload = ContractJson.encodeToString(MonitorHistoryLoadRequestDto(sessionId = persistedSessionId, limit = 50)),
                            decode = { raw -> ContractJson.decodeFromString<MonitorHistoryLoadResponseDto>(raw) },
                        ).value("WS maisaka_monitor history.load")
                expect(historyLoad.count > 0, "WS maisaka_monitor history.load · 期望 count > 0")

                // 关闭 WS chat 会话
                val closeResp =
                    realtime
                        .call(
                            domain = RealtimeDomainNames.CHAT,
                            method = "session.close",
                            session = clientSessionId,
                            decode = { raw -> ContractJson.decodeFromString<ChatSessionCloseResponseDto>(raw) },
                        ).value("WS chat session.close")
                expect(closeResp.session == clientSessionId, "WS chat session.close · session 回显不符")

                // 验证会话适配器状态、详情与规则写回
                val statusBody = ContractJson.encodeToString(ChatAdapterStatusQueryRequestDto(sessionIds = listOf(persistedSessionId)))
                val statusRaw = rawPostJson("/api/chat/sessions/adapter-status", statusBody)
                ContractJson.decodeFromString<ChatAdapterStatusResponseDto>(Json.encodeToString(JsonObject.serializer(), statusRaw))
                recorder.record("chat", "adapter-status-real", statusRaw)

                val detail = chat.sessionDetail(persistedSessionId).value("ChatApi.sessionDetail")
                expect(detail.detail.sessionId == persistedSessionId, "ChatApi.sessionDetail · 会话 ID 不符")
                captureGetSample("chat", "session-detail-real", "/api/chat/sessions/$persistedSessionId")

                // 规则读写循环：专属 Prompt 保存与删除、私聊回复暂停切换与还原
                val savedPromptDetail =
                    chat
                        .savePrompt(
                            sessionId = persistedSessionId,
                            index = null,
                            request = ChatPromptSaveRequestDto(prompt = "契约验证专属提示词"),
                        ).value("ChatApi.savePrompt")
                val createdPrompt =
                    savedPromptDetail.detail.prompts.chatPrompts
                        .firstOrNull { it.prompt == "契约验证专属提示词" }
                        ?: throw CaseFailure("ChatApi.savePrompt · 回显中未找到刚保存的专属 Prompt")
                delay(800L)
                chat.deletePrompt(persistedSessionId, createdPrompt.index).value("ChatApi.deletePrompt")

                delay(800L)
                val paused =
                    chat
                        .updatePrivateReplyPause(
                            sessionId = persistedSessionId,
                            request = ChatPrivateReplyPauseRequestDto(paused = ChatPrivateReplyPauseSetting.Paused),
                        ).value("ChatApi.updatePrivateReplyPause(Paused)")
                expect(paused.detail.privateReply?.paused == true, "ChatApi.updatePrivateReplyPause(Paused) · 回显未生效")
                delay(800L)
                val resumed =
                    chat
                        .updatePrivateReplyPause(
                            sessionId = persistedSessionId,
                            request = ChatPrivateReplyPauseRequestDto(paused = ChatPrivateReplyPauseSetting.FollowGlobal),
                        ).value("ChatApi.updatePrivateReplyPause(FollowGlobal)")
                expect(resumed.detail.sessionId == persistedSessionId, "ChatApi.updatePrivateReplyPause(FollowGlobal) · 回显不符")

                persistedSessionId
            } finally {
                monitorJob.cancel()
                chatJob.cancel()
                delay(200L)
            }
        }

    private suspend fun enableFilesCapability() {
        val currentBot = config.botConfig().value("ConfigApi.botConfig(检查文件开关)")
        if (currentBot.isFilesFeatureEnabled()) return
        val capabilities = (currentBot.config["capabilities"] as? JsonObject) ?: JsonObject(emptyMap())
        val updatedCapabilities = JsonObject(capabilities + ("files" to JsonPrimitive(true)))
        config.updateBotSection("capabilities", updatedCapabilities).value("ConfigApi.updateBotSection(capabilities)")
        // 等待主配置热重载生效
        withTimeout(10_000L) {
            while (true) {
                if (files.files(limit = 1) is ApiResult.Success) break
                delay(250L)
            }
        }
    }

    private suspend fun verifyChatFilesCycle(wsChatSessionId: String) {
        val textContent = "MaiPanel contract verification text attachment."
        val bytes = textContent.toByteArray(StandardCharsets.UTF_8)
        val uploadEvent =
            bot
                .session()
                .transfers
                .upload(
                    endpoint = FilesChatUploadEndpoint,
                    parameters = emptyMap(),
                    file = TransferFile(name = "verify.txt", contentType = "text/plain", source = TransferSources.ofBytes(bytes)),
                    query = listOf("session_id" to wsChatSessionId, "name" to "verify.txt"),
                    decode = { raw -> ContractJson.decodeFromString<FileAssetDto>(raw) },
                ).last()
        val uploaded =
            when (uploadEvent) {
                is TransferEvent.Completed -> uploadEvent.result.value("FilesChatUpload")
                is TransferEvent.Progress -> throw CaseFailure("FilesChatUpload · 未收到终态结果")
            }
        val fileRef = uploaded.fileRef
        expect(fileRef.isNotBlank(), "FilesChatUpload · 未返回 file_ref")

        val textDto = files.text(fileRef = fileRef, offset = 0, limit = 1000).value("FilesApi.text")
        expect(textDto.text.contains("MaiPanel contract verification"), "FilesApi.text · 读取内容与上传不符")
        captureGetSample("files", "file-text-real", "/api/webui/files/$fileRef/text?offset=0&limit=1000")

        val ticket = files.prepareDownload(fileRef).value("FilesApi.prepareDownload")
        val token = ticket.extractTransferToken() ?: throw CaseFailure("FilesApi.prepareDownload · 票据地址缺少有效 token")
        val sink = MemoryTransferSink()
        val downloadEvent =
            bot
                .session()
                .transfers
                .download(
                    endpoint = FilesTransferDownloadEndpoint,
                    parameters = mapOf("token" to token),
                    sink = sink,
                ).last()
        when (downloadEvent) {
            is TransferEvent.Completed -> downloadEvent.result.value("FilesTransferDownload")
            is TransferEvent.Progress -> throw CaseFailure("FilesTransferDownload · 未收到终态结果")
        }
        expect(sink.toByteArray().contentEquals(bytes), "FilesTransferDownload · 下载字节与上传字节不一致")

        // 另传一份未签发下载租约的小文件以验证 DELETE /api/webui/files/{file_ref}
        val deleteUploadEvent =
            bot
                .session()
                .transfers
                .upload(
                    endpoint = FilesChatUploadEndpoint,
                    parameters = emptyMap(),
                    file = TransferFile(name = "verify-delete.txt", contentType = "text/plain", source = TransferSources.ofBytes(bytes)),
                    query = listOf("session_id" to wsChatSessionId, "name" to "verify-delete.txt"),
                    decode = { raw -> ContractJson.decodeFromString<FileAssetDto>(raw) },
                ).last()
        val deleteUploaded =
            when (deleteUploadEvent) {
                is TransferEvent.Completed -> deleteUploadEvent.result.value("FilesChatUpload(删除验证)")
                is TransferEvent.Progress -> throw CaseFailure("FilesChatUpload(删除验证) · 未收到终态结果")
            }
        files.deleteFile(fileRef = deleteUploaded.fileRef, cacheOnly = null).value("FilesApi.deleteFile")
    }

    // -------------------------------------------------------------------------
    // 9. 推理过程全链路浏览、双向工具追踪、活跃上下文与重放
    // -------------------------------------------------------------------------

    suspend fun reasoningBrowseTraceAndReplay(persistedSessionId: String) {
        // 等待后台线程 PromptPreviewLogger 落盘 planner 与 replyer 记录
        val stages =
            withTimeout(15_000L) {
                while (true) {
                    val result = reasoning.stages().value("ReasoningApi.stages")
                    if ("planner" in result.stages && "replyer" in result.stages) {
                        return@withTimeout result
                    }
                    delay(250L)
                }
                @Suppress("UNREACHABLE_CODE")
                error("unreachable")
            }
        expect(stages.stageInfos.isNotEmpty(), "ReasoningApi.stages · stageInfos 为空")
        captureGetSample("reasoning", "stages-real", "/api/webui/reasoning-process/stages")

        val plannerFiles =
            withTimeout(10_000L) {
                while (true) {
                    val list = reasoning.files(stage = "planner", page = 1, pageSize = 20).value("ReasoningApi.files(planner)")
                    if (list.items.any { !it.jsonPath.isNullOrBlank() }) {
                        return@withTimeout list
                    }
                    delay(250L)
                }
                @Suppress("UNREACHABLE_CODE")
                error("unreachable")
            }
        captureGetSample("reasoning", "files-real", "/api/webui/reasoning-process/files?stage=planner&page=1&page_size=20")

        // 找到包含 reply 工具调用的 planner 记录（多条时可能最新条为收尾轮，遍历寻找含 call_maipanel_reply_1 的那条）
        var targetPlannerItem = plannerFiles.items.first { !it.jsonPath.isNullOrBlank() }
        var targetPlannerDoc =
            ReasoningStructuredPromptParser.parseStructuredPrompt(
                reasoning.file(targetPlannerItem.jsonPath.orEmpty()).value("ReasoningApi.file").content,
            ) ?: throw CaseFailure("ReasoningApi.file · 无法解析推理 JSON")
        for (candidate in plannerFiles.items) {
            val path = candidate.jsonPath ?: continue
            val dto = reasoning.file(path).value("ReasoningApi.file(scan)")
            val parsed = ReasoningStructuredPromptParser.parseStructuredPrompt(dto.content) ?: continue
            if (parsed.outputItems.any { it.toolCall?.callId == MockOpenAiServer.MOCK_REPLY_CALL_ID }) {
                targetPlannerItem = candidate
                targetPlannerDoc = parsed
                break
            }
        }
        val plannerJsonPath = targetPlannerItem.jsonPath ?: throw CaseFailure("ReasoningApi.files · 缺少 json_path")
        expect(targetPlannerDoc.requestItems.isNotEmpty(), "ReasoningApi.file · request_items 为空")
        expect(targetPlannerDoc.outputItems.isNotEmpty(), "ReasoningApi.file · output_items 为空")
        expect(targetPlannerDoc.toolDefinitions.isNotEmpty(), "ReasoningApi.file · tool_definitions 为空")
        expect(targetPlannerDoc.generationAttempts.isNotEmpty(), "ReasoningApi.file · generation_attempts 为空")
        val encodedJsonPath = URLEncoder.encode(plannerJsonPath, StandardCharsets.UTF_8)
        captureGetSample("reasoning", "file-real", "/api/webui/reasoning-process/file?path=$encodedJsonPath")

        targetPlannerItem.htmlPath?.takeIf(String::isNotBlank)?.let { htmlPath ->
            val html = reasoning.html(htmlPath).value("ReasoningApi.html")
            expect(html.isNotBlank(), "ReasoningApi.html · 返回空 HTML")
            val preview = config.promptPreview(htmlPath).value("ConfigApi.promptPreview")
            expect(preview.isNotBlank(), "ConfigApi.promptPreview · 返回空预览内容")
        }

        // 正向与反向工具追踪
        val callId =
            targetPlannerDoc.outputItems
                .firstNotNullOfOrNull { it.toolCall?.callId?.takeIf(String::isNotBlank) }
                ?: MockOpenAiServer.MOCK_REPLY_CALL_ID
        val records =
            reasoning
                .toolCallRecords(
                    session = targetPlannerItem.sessionId,
                    sourceStem = targetPlannerItem.stem,
                    sourceStage = targetPlannerItem.stage,
                    callIds = listOf(callId),
                ).value("ReasoningApi.toolCallRecords")
        expect(records.records.isNotEmpty(), "ReasoningApi.toolCallRecords · 未追踪到 reply 工具关联记录")
        val encodedSession = URLEncoder.encode(targetPlannerItem.sessionId, StandardCharsets.UTF_8)
        val encodedCallId = URLEncoder.encode(callId, StandardCharsets.UTF_8)
        captureGetSample(
            "reasoning",
            "tool-call-records-real",
            "/api/webui/reasoning-process/tool-call-records?session=$encodedSession&source_stem=${targetPlannerItem.stem}&source_stage=${targetPlannerItem.stage}&call_id=$encodedCallId",
        )

        val replyRecord = records.records.first()
        val source =
            reasoning
                .toolCallSource(
                    session = replyRecord.session,
                    stage = replyRecord.stage,
                    stem = replyRecord.stem,
                    callId = replyRecord.callId,
                ).value("ReasoningApi.toolCallSource")
        expect(source.record?.stem == targetPlannerItem.stem, "ReasoningApi.toolCallSource · 未反查到源 planner 记录")
        val encodedReplySession = URLEncoder.encode(replyRecord.session, StandardCharsets.UTF_8)
        captureGetSample(
            "reasoning",
            "tool-call-source-real",
            "/api/webui/reasoning-process/tool-call-source?session=$encodedReplySession&stage=${replyRecord.stage}&stem=${replyRecord.stem}&call_id=$encodedCallId",
        )

        // 活跃上下文
        reasoning.activeContext(persistedSessionId).value("ReasoningApi.activeContext")
        val encodedPersisted = URLEncoder.encode(persistedSessionId, StandardCharsets.UTF_8)
        captureGetSample("reasoning", "active-context-real", "/api/webui/reasoning-process/active-context?session_id=$encodedPersisted")

        // 使用真实记录的 request_items 执行重放
        val replayRequest =
            ReasoningReplayRequestDto(
                sourcePath = plannerJsonPath,
                stage = "planner",
                modelName = MockOpenAiServer.MOCK_CHAT_MODEL,
                itemSchemaVersion = ReasoningSchemaConstants.ITEM_SCHEMA_VERSION,
                requestItems = targetPlannerDoc.requestItems.map { it.rawObject },
                toolDefinitions = emptyList(),
            )
        val replayBody = ContractJson.encodeToString(replayRequest)
        val replayRaw = rawPostJson("/api/webui/reasoning-process/replay", replayBody)
        val replayDto = ContractJson.decodeFromString<ReasoningReplayResponseDto>(Json.encodeToString(JsonObject.serializer(), replayRaw))
        expect(replayDto.success && replayDto.outputItems.isNotEmpty(), "ReasoningApi.replay · 重放失败或无输出项：${replayDto.message}")
        recorder.record("reasoning", "replay-real", replayRaw)
    }

    // -------------------------------------------------------------------------
    // 10. 有真实流量后的首页统计
    // -------------------------------------------------------------------------

    suspend fun statisticsAfterTraffic() {
        // hours=1 不在启动预热缓存桶（24/168/720）内，保证实时聚合刚产生的对话与模型调用记录
        val dashboard = statistics.dashboard(hours = 1).value("StatisticsApi.dashboard(hours=1)")
        expect(dashboard.summary.totalRequests > 0, "StatisticsApi.dashboard(hours=1) · 真实调用后 totalRequests 仍为 0")
        expect(dashboard.summary.totalTokens > 0, "StatisticsApi.dashboard(hours=1) · 真实调用后 totalTokens 仍为 0")
        captureGetSample("statistics", "dashboard-real", "/api/webui/statistics/dashboard?hours=1")
    }

    // -------------------------------------------------------------------------
    // 11. 删除测试聊天流收尾
    // -------------------------------------------------------------------------

    suspend fun cleanupChatSession(persistedSessionId: String) {
        val raw = rawDeleteJson("/api/chat/sessions/$persistedSessionId")
        val dto = ContractJson.decodeFromString<ChatSessionDeleteResponseDto>(Json.encodeToString(JsonObject.serializer(), raw))
        expect(dto.success, "ChatApi.deleteSession · 删除测试聊天流失败")
        recorder.record("chat", "session-deleted-real", raw)
    }

    // -------------------------------------------------------------------------
    // 11. 学习与表情包库（表达方式、黑话、长文学习、表情包与人物档案）
    // -------------------------------------------------------------------------

    suspend fun learningAndEmojiLifecycle() {
        // 11.1 表达方式读写与采样
        corpus.expressionChats(includeLegacy = false).value("CorpusApi.expressionChats")
        corpus.expressionChatTargets(includeLegacy = false).value("CorpusApi.expressionChatTargets")
        corpus.expressionGroups(includeLegacy = false).value("CorpusApi.expressionGroups")
        corpus.expressionVectorBuildProgress().value("CorpusApi.expressionVectorBuildProgress")

        val createdExpr =
            corpus
                .createExpression(
                    ExpressionCreateRequestDto(
                        situation = "契约验证情景",
                        style = "契约验证表达风格",
                        chatId = null,
                        isGlobal = true,
                    ),
                ).value("CorpusApi.createExpression")
        val exprId = createdExpr.data?.id ?: throw CaseFailure("CorpusApi.createExpression · 未返回表达 ID")
        try {
            corpus
                .expressionList(
                    page = 1,
                    pageSize = 20,
                    search = null,
                    chatId = null,
                    chatIds = null,
                    reviewFilter = null,
                    sortBy = null,
                    includeLegacy = null,
                ).value("CorpusApi.expressionList")
            captureGetSample("corpus", "expression-list-real", "/api/webui/expression/list?page=1&page_size=20")

            corpus.expressionDetail(exprId).value("CorpusApi.expressionDetail")
            corpus.expressionStats(includeLegacy = false).value("CorpusApi.expressionStats")
            captureGetSample("corpus", "expression-stats-real", "/api/webui/expression/stats/summary")

            corpus.expressionReviewStats().value("CorpusApi.expressionReviewStats")
            captureGetSample("corpus", "expression-review-stats-real", "/api/webui/expression/review/stats")

            corpus.expressionClusters().value("CorpusApi.expressionClusters")
            captureGetSample("corpus", "expression-clusters-real", "/api/webui/expression/clusters")

            corpus.expressionVectorSpaces().value("CorpusApi.expressionVectorSpaces")
            captureGetSample("corpus", "expression-vector-spaces-real", "/api/webui/expression/runtime/vectors/spaces")

            corpus
                .updateExpression(
                    exprId,
                    ExpressionUpdateRequestDto(situation = "契约验证情景更新", style = "契约验证风格更新"),
                ).value("CorpusApi.updateExpression")
            corpus
                .updateExpressionReviewStatus(exprId, ExpressionReviewStatusRequestDto(approved = true))
                .value("CorpusApi.updateExpressionReviewStatus")
            corpus
                .expressionReviewList(
                    page = 1,
                    pageSize = 10,
                    filterType = "all",
                    order = "latest",
                    search = null,
                    chatId = null,
                    excludeIds = null,
                ).value("CorpusApi.expressionReviewList")
            corpus.expressionReviewLogs(limit = 10, passed = null, chatId = null).value("CorpusApi.expressionReviewLogs")
            corpus
                .exportExpressions(ExpressionExportRequestDto(ids = listOf(exprId)))
                .value("CorpusApi.exportExpressions")
        } finally {
            corpus.deleteExpression(exprId).value("CorpusApi.deleteExpression")
        }

        // 11.2 黑话读写与采样
        corpus.jargonChats(includeEmpty = true).value("CorpusApi.jargonChats")
        corpus.jargonGroups().value("CorpusApi.jargonGroups")
        val createdJargon =
            corpus
                .createJargon(
                    JargonCreateRequestDto(
                        content = "契约黑话词",
                        meaning = "用于自动化契约验证",
                        isGlobal = true,
                    ),
                ).value("CorpusApi.createJargon")
        val jargonId = createdJargon.data?.id ?: throw CaseFailure("CorpusApi.createJargon · 未返回黑话 ID")
        try {
            corpus
                .jargonList(
                    page = 1,
                    pageSize = 20,
                    search = null,
                    sessionId = null,
                    sessionIds = null,
                    jargonStatus = null,
                    isJargon = null,
                    isComplete = null,
                    isGlobal = null,
                    sortBy = null,
                ).value("CorpusApi.jargonList")
            captureGetSample("corpus", "jargon-list-real", "/api/webui/jargon/list?page=1&page_size=20")

            corpus.jargonStats().value("CorpusApi.jargonStats")
            captureGetSample("corpus", "jargon-stats-real", "/api/webui/jargon/stats/summary")

            corpus.jargonDetail(jargonId).value("CorpusApi.jargonDetail")
            corpus
                .updateJargon(jargonId, JargonUpdateRequestDto(meaning = "更新后的契约验证释义"))
                .value("CorpusApi.updateJargon")
            corpus.batchSetJargon(ids = listOf(jargonId), isJargon = true).value("CorpusApi.batchSetJargon")
            corpus.exportJargons(JargonExportRequestDto(ids = listOf(jargonId))).value("CorpusApi.exportJargons")
        } finally {
            corpus.deleteJargon(jargonId).value("CorpusApi.deleteJargon")
        }

        // 11.3 长文学习分段采样
        val prepareReqBody =
            ContractJson.encodeToString(
                PrepareTextRequestDto(
                    text = "这是第一段测试长文语料，用来验证后端分段能力。\n\n这是第二段测试长文语料，包含若干句子与标点。",
                ),
            )
        val prepareRaw = rawPostJson("/api/webui/learning/text/prepare", prepareReqBody)
        val prepared =
            ContractJson.decodeFromString<PrepareTextResponseDto>(
                Json.encodeToString(JsonObject.serializer(), prepareRaw),
            )
        expect(prepared.chunks.isNotEmpty(), "CorpusApi.prepareTextLearning · 返回空分段")
        recorder.record("corpus", "learning-prepare-real", prepareRaw)

        // 11.4 表情包库上传、查询、缓存统计与清理
        val pngBytes = buildValidSamplePng()
        val uploadEvent =
            bot
                .session()
                .transfers
                .upload(
                    endpoint = TransferEndpoints.EmojiUpload,
                    parameters = emptyMap(),
                    file = TransferFile(name = "contract-emoji.png", contentType = "image/png", source = TransferSources.ofBytes(pngBytes)),
                    fields = listOf("description" to "契约测试表情", "is_registered" to "true"),
                    decode = { raw -> ContractJson.decodeFromString<EmojiMutationResponseDto>(raw) },
                ).last()
        val uploadedEmoji =
            (
                (uploadEvent as? TransferEvent.Completed<EmojiMutationResponseDto>)?.result
                    ?: throw CaseFailure("TransferEndpoints.EmojiUpload · 上传流未完成")
            ).value("TransferEndpoints.EmojiUpload")
        val emojiId = uploadedEmoji.data?.id ?: throw CaseFailure("TransferEndpoints.EmojiUpload · 未返回表情 ID")
        try {
            avatarEmoji
                .emojiList(
                    page = 1,
                    pageSize = 20,
                    search = null,
                    isRegistered = null,
                    isBanned = null,
                    status = null,
                    format = null,
                    sortBy = null,
                    sortOrder = null,
                ).value("AvatarEmojiApi.emojiList")
            captureGetSample("avatarEmoji", "emoji-list-real", "/api/webui/emoji/list?page=1&page_size=20")

            avatarEmoji.emojiStatsSummary().value("AvatarEmojiApi.emojiStatsSummary")
            captureGetSample("avatarEmoji", "emoji-stats-real", "/api/webui/emoji/stats/summary")

            avatarEmoji.thumbnailCacheStats().value("AvatarEmojiApi.thumbnailCacheStats")
            captureGetSample("avatarEmoji", "emoji-thumbnail-cache-stats-real", "/api/webui/emoji/thumbnail-cache/stats")

            avatarEmoji.emojiDetail(emojiId).value("AvatarEmojiApi.emojiDetail")
            avatarEmoji
                .updateEmoji(emojiId, EmojiUpdateRequestDto(description = "契约更新后的描述"))
                .value("AvatarEmojiApi.updateEmoji")
            avatarEmoji.banEmoji(emojiId).value("AvatarEmojiApi.banEmoji")
            avatarEmoji.cleanupThumbnailCache().value("AvatarEmojiApi.cleanupThumbnailCache")
        } finally {
            avatarEmoji.deleteEmoji(emojiId).value("AvatarEmojiApi.deleteEmoji")
        }

        // 11.5 人物基础档案查询与采样
        corpus.personStats().value("CorpusApi.personStats")
        corpus
            .personList(page = 1, pageSize = 20, search = null, isKnown = null, platform = null, userId = null)
            .value("CorpusApi.personList")
        captureGetSample("corpus", "person-list-real", "/api/webui/person/list?page=1&page_size=20")
    }

    // -------------------------------------------------------------------------
    // 12. 长期记忆控制台活体场景与样本采集
    // -------------------------------------------------------------------------

    suspend fun memoryConsoleLifecycle() {
        // 运行时配置与插件 Schema（内核启用或禁用均返回 200）
        val runtime = memoryRuntime.runtimeConfig().value("MemoryRuntimeApi.runtimeConfig")
        captureGetSample("memory", "runtime-config-real", "/api/webui/memory/runtime/config")

        memoryRuntime.memoryConfigSchema().value("MemoryRuntimeApi.memoryConfigSchema")
        captureGetSample("memory", "config-schema-real", "/api/webui/memory/config/schema")
        memoryRuntime.memoryConfig().value("MemoryRuntimeApi.memoryConfig")
        memoryRuntime.memoryConfigRaw().value("MemoryRuntimeApi.memoryConfigRaw")
        memoryRuntime.autoSave().value("MemoryRuntimeApi.autoSave")
        memoryRuntime.vectorSpaces().value("MemoryRuntimeApi.vectorSpaces")
        captureGetSample("memory", "vector-spaces-real", "/api/webui/memory/runtime/vectors/spaces")

        // 其余返回 HTTP 200 JSON（含禁用态非错误响应）的长期记忆端点采样
        captureGetSample("memory", "sources-real", "/api/webui/memory/sources")
        captureGetSample("memory", "graph-real", "/api/webui/memory/graph?limit=60")
        captureGetSample("memory", "profiles-list-real", "/api/webui/memory/profiles?limit=20")
        captureGetSample("memory", "episodes-status-real", "/api/webui/memory/episodes/status")
        captureGetSample("memory", "import-settings-real", "/api/webui/memory/import/settings")
        captureGetSample("memory", "bundles-list-real", "/api/webui/memory/bundles?limit=20")
        captureGetSample("memory", "images-status-real", "/api/webui/memory/images/status")
        captureGetSample("memory", "tuning-profile-real", "/api/webui/memory/retrieval_tuning/profile")

        // 只读检查其余记忆列表/设置端点（内核关闭时允许返回 ApiError.Business 或 503）
        val searchRes = memoryRecords.searchRecords(query = "", types = null, limit = 10, includeInactive = false)
        if (!runtime.memoryEnabled && searchRes is ApiResult.Failure && searchRes.error is ApiError.Http) {
            expect((searchRes.error as ApiError.Http).status == 503, "MemoryRecordsApi.searchRecords 未启用态期望 HTTP 503")
        } else {
            allowMemoryDisabled { searchRes }
        }
        allowMemoryDisabled { memoryRecords.sources() }
        allowMemoryDisabled { memoryGraph.graph(limit = 60) }
        allowMemoryDisabled { memoryGraph.episodeStatus(limit = 20) }
        allowMemoryDisabled { memoryGraph.episodes(query = null, source = null, limit = 20) }
        allowMemoryDisabled { memoryGraph.episodeBackfill() }
        allowMemoryDisabled { memoryPersons.profiles(limit = 20) }
        allowMemoryDisabled { memoryPersons.correctionPlans(limit = 20, status = null, scope = null) }
        allowMemoryDisabled { memoryPersons.feedbackCorrections(limit = 20, status = null, rollbackStatus = null, query = null) }
        allowMemoryDisabled { memoryMaintenance.recycleBin(limit = 20) }
        allowMemoryDisabled { memoryMaintenance.v5RecycleBin(limit = 20) }
        allowMemoryDisabled { memoryMaintenance.deleteOperations(limit = 20, mode = null) }
        allowMemoryDisabled { memoryImport.settings() }
        allowMemoryDisabled { memoryImport.pathAliases() }
        allowMemoryDisabled { memoryImport.chatTargets() }
        allowMemoryDisabled { memoryImport.guide() }
        allowMemoryDisabled { memoryImport.tasks(limit = 20) }
        allowMemoryDisabled { memoryImport.bundles(limit = 20) }
        allowMemoryDisabled { memoryImage.imageStatus() }
        allowMemoryDisabled { memoryImage.images(limit = 20, offset = 0, chatId = null) }
        allowMemoryDisabled { memoryImage.imageChats() }
        allowMemoryDisabled { memoryImage.imageJobs(limit = 20, offset = 0, status = null) }
        allowMemoryDisabled { memoryImage.imageWritebackJobs(limit = 20, offset = 0, status = null) }
        allowMemoryDisabled { memoryTuning.settings() }
        allowMemoryDisabled { memoryTuning.profile() }
        allowMemoryDisabled { memoryTuning.tasks(limit = 20) }
    }

    private suspend fun <T> allowMemoryDisabled(call: suspend () -> ApiResult<T>) {
        when (val res = call()) {
            is ApiResult.Success -> {}

            is ApiResult.Failure -> {
                if (res.error !is ApiError.Business) {
                    res.value("MemoryApi")
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 公共采样与 HTTP 辅助
    // -------------------------------------------------------------------------

    fun captureGetSample(
        domain: String,
        name: String,
        path: String,
    ): JsonObject {
        val raw = rawGetJson(path)
        return recorder.record(domain, name, raw)
    }

    private fun buildMockModelConfig(
        current: ModelConfigDocument,
        mockBaseUrl: String,
    ): ModelConfigDocument {
        val provider =
            ApiProviderEntry(
                name = MockOpenAiServer.MOCK_PROVIDER_NAME,
                baseUrl = mockBaseUrl,
                clientType = "openai",
                apiKey = Secret.of("maipanel-mock-key"),
                extras =
                    buildJsonObject {
                        put("auth_type", "bearer")
                        put("max_retry", 1)
                        put("timeout", 30)
                        put("retry_interval", 1)
                    },
            )
        val chatModel =
            buildJsonObject {
                put("model_identifier", MockOpenAiServer.MOCK_CHAT_MODEL)
                put("name", MockOpenAiServer.MOCK_CHAT_MODEL)
                put("model_type", "llm")
                put("api_provider", MockOpenAiServer.MOCK_PROVIDER_NAME)
                put("price_in", 1.0)
                put("price_out", 2.0)
                put("price_periods", buildJsonArray { })
                put("send_temperature", true)
                put("visual", false)
                put("extra_params", buildJsonObject { })
            }
        val plannerModel =
            buildJsonObject {
                put("model_identifier", MockOpenAiServer.MOCK_PLANNER_MODEL)
                put("name", MockOpenAiServer.MOCK_PLANNER_MODEL)
                put("model_type", "llm")
                put("api_provider", MockOpenAiServer.MOCK_PROVIDER_NAME)
                put("price_in", 1.0)
                put("price_out", 2.0)
                put("price_periods", buildJsonArray { })
                put("send_temperature", true)
                put("visual", false)
                put("extra_params", buildJsonObject { })
            }

        val mergedProviders =
            current.apiProviders.filterNot { it.name == MockOpenAiServer.MOCK_PROVIDER_NAME } + provider

        val existingModels = (current.rest["models"] as? JsonArray)?.toList().orEmpty()
        val mockNames = setOf(MockOpenAiServer.MOCK_CHAT_MODEL, MockOpenAiServer.MOCK_PLANNER_MODEL)
        val mergedModels =
            JsonArray(
                existingModels.filterNot {
                    ((it as? JsonObject)?.get("name") as? JsonPrimitive)?.content in mockNames
                } + listOf(chatModel, plannerModel),
            )

        val existingTasks = (current.rest["model_task_config"] as? JsonObject) ?: JsonObject(emptyMap())
        val updatedTasks = LinkedHashMap<String, JsonElement>(existingTasks)

        fun assignTask(
            taskName: String,
            modelName: String,
        ) {
            val baseTask = (existingTasks[taskName] as? JsonObject) ?: JsonObject(emptyMap())
            updatedTasks[taskName] =
                JsonObject(
                    baseTask + ("model_list" to JsonArray(listOf(JsonPrimitive(modelName)))),
                )
        }
        assignTask("planner", MockOpenAiServer.MOCK_PLANNER_MODEL)
        assignTask("replyer", MockOpenAiServer.MOCK_CHAT_MODEL)
        assignTask("utils", MockOpenAiServer.MOCK_CHAT_MODEL)
        assignTask("fast_model", MockOpenAiServer.MOCK_CHAT_MODEL)

        val nextRest = LinkedHashMap<String, JsonElement>(current.rest)
        nextRest["models"] = mergedModels
        nextRest["model_task_config"] = JsonObject(updatedTasks)
        return current.copy(apiProviders = mergedProviders, rest = JsonObject(nextRest))
    }

    private fun rawGetJson(path: String): JsonObject {
        val response = rawRequest(method = "GET", path = path, includeCookie = true)
        expect(response.statusCode() == 200, "GET $path · HTTP ${response.statusCode()}")
        return Json.parseToJsonElement(response.body()).jsonObject
    }

    private fun rawPostJson(
        path: String,
        body: String,
    ): JsonObject {
        val response = rawRequest(method = "POST", path = path, body = body, includeCookie = true)
        expect(response.statusCode() == 200, "POST $path · HTTP ${response.statusCode()} · ${response.body().take(200)}")
        return Json.parseToJsonElement(response.body()).jsonObject
    }

    private fun rawDeleteJson(path: String): JsonObject {
        val response = rawRequest(method = "DELETE", path = path, includeCookie = true)
        expect(response.statusCode() == 200, "DELETE $path · HTTP ${response.statusCode()} · ${response.body().take(200)}")
        return Json.parseToJsonElement(response.body()).jsonObject
    }

    private fun rawRequest(
        method: String,
        path: String,
        body: String? = null,
        includeCookie: Boolean = true,
    ): HttpResponse<String> {
        val builder = newRequestBuilder(path = path, includeCookie = includeCookie)
        when (method) {
            "GET" -> {
                builder.GET()
            }

            "DELETE" -> {
                builder.DELETE()
            }

            "POST" -> {
                builder.header("Content-Type", "application/json; charset=utf-8")
                builder.POST(HttpRequest.BodyPublishers.ofString(body.orEmpty(), StandardCharsets.UTF_8))
            }

            else -> {
                error("不支持的原始请求方法 $method")
            }
        }
        return rawClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
    }

    private fun rawRequestBytes(
        method: String,
        path: String,
    ): HttpResponse<ByteArray> {
        val builder = newRequestBuilder(path = path, includeCookie = true)
        if (method == "GET") builder.GET() else error("不支持的字节请求方法 $method")
        return rawClient.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray())
    }

    private fun newRequestBuilder(
        path: String,
        includeCookie: Boolean,
    ): HttpRequest.Builder {
        val scheme =
            bot.endpoint.scheme.name
                .lowercase()
        val uri = URI.create("$scheme://${bot.endpoint.host}:${bot.endpoint.port}${bot.endpoint.basePath}$path")
        val builder =
            HttpRequest
                .newBuilder(uri)
                .timeout(Duration.ofSeconds(60))
                .header("User-Agent", "MaiPanel/liveTest")
        if (includeCookie) {
            val encodedToken = URLEncoder.encode(bot.token.reveal(), StandardCharsets.UTF_8)
            builder.header("Cookie", "maibot_session=$encodedToken")
        }
        return builder
    }

    private class MemoryTransferSink : TransferSink {
        private val out = ByteArrayOutputStream()

        override fun existingBytes(): Long = out.size().toLong()

        override fun reset() {
            out.reset()
        }

        override fun append(
            buffer: ByteArray,
            offset: Int,
            length: Int,
        ) {
            out.write(buffer, offset, length)
        }

        override fun close() = Unit

        fun toByteArray(): ByteArray = out.toByteArray()
    }

    private fun buildValidSamplePng(): ByteArray {
        val image = BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB)
        image.setRGB(0, 0, 0xFF336699.toInt())
        val out = ByteArrayOutputStream()
        ImageIO.write(image, "png", out)
        return out.toByteArray()
    }

    private companion object {
        private const val TINY_PNG_BASE64: String =
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO7Z0sQAAAAASUVORK5CYII="
    }
}
