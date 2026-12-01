package io.github.chinokou.maipanel.feature.apps.chat.domain

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.common.result.map
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.avatarEmoji.AvatarEmojiApi
import io.github.chinokou.maipanel.core.contract.avatarEmoji.TransferEndpoints
import io.github.chinokou.maipanel.core.contract.avatarEmoji.UserEmojiCreateResponseDto
import io.github.chinokou.maipanel.core.contract.avatarEmoji.WebuiAvatarUploadResponseDto
import io.github.chinokou.maipanel.core.contract.chat.ChatAdapterPolicyDefaultsResponseDto
import io.github.chinokou.maipanel.core.contract.chat.ChatAdapterStatusDto
import io.github.chinokou.maipanel.core.contract.chat.ChatAdapterStatusQueryRequestDto
import io.github.chinokou.maipanel.core.contract.chat.ChatApi
import io.github.chinokou.maipanel.core.contract.chat.ChatLearningUpdateRequestDto
import io.github.chinokou.maipanel.core.contract.chat.ChatPolicyAction
import io.github.chinokou.maipanel.core.contract.chat.ChatPrivateReplyPauseRequestDto
import io.github.chinokou.maipanel.core.contract.chat.ChatPrivateReplyPauseSetting
import io.github.chinokou.maipanel.core.contract.chat.ChatPromptSaveRequestDto
import io.github.chinokou.maipanel.core.contract.chat.ChatSessionAdapterPolicyRequestDto
import io.github.chinokou.maipanel.core.contract.chat.ChatSessionDeleteResponseDto
import io.github.chinokou.maipanel.core.contract.chat.ChatSessionDetailDto
import io.github.chinokou.maipanel.core.contract.chat.ChatTalkFrequencySaveRequestDto
import io.github.chinokou.maipanel.core.contract.config.ConfigApi
import io.github.chinokou.maipanel.core.contract.files.FileAssetDto
import io.github.chinokou.maipanel.core.contract.files.FilesApi
import io.github.chinokou.maipanel.core.contract.files.FilesChatUploadEndpoint
import io.github.chinokou.maipanel.core.contract.files.FilesTransferDownloadEndpoint
import io.github.chinokou.maipanel.core.contract.reasoning.ReasoningApi
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageEntry
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageRoles
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.network.transfer.TransferEvent
import io.github.chinokou.maipanel.core.network.transfer.TransferFile
import io.github.chinokou.maipanel.core.network.transfer.TransferSink
import io.github.chinokou.maipanel.core.network.transfer.TransferSources
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.feature.apps.chat.data.ChatMediaCacheStore
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.last
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/** 聊天应用的 HTTP 与文件传输仓库（封装 `ChatApi`、`AvatarEmojiApi`、`FilesApi`、`ConfigApi`）。 */
@Singleton
public class ChatRepository
    @Inject
    constructor(
        private val sessionController: SessionController,
        private val mediaCacheStore: ChatMediaCacheStore,
    ) {
        /** 当前已就绪会话所属的实例 id；仅在 `SessionState.Ready` 时非空。 */
        public val readyProfileId: StateFlow<ProfileId?>
            get() = sessionController.readyProfileId

        private fun activeSession(): BackendSession =
            sessionController.activeSession.value
                ?: error("聊天仓库要求当前存在活跃的 BackendSession")

        public suspend fun loadInfo(): ApiResult<ChatServiceInfo> =
            activeSession().api(ChatApi::class).info().map { dto ->
                ChatServiceInfo(
                    botName = dto.botName,
                    platform = dto.platform,
                    activeSessions = dto.activeSessions,
                )
            }

        /** 读取运行中聊天流当前的上下文快照（记忆、表达、黑话、激活工具）。 */
        public suspend fun loadActiveContext(sessionId: String): ApiResult<ChatActiveContextSnapshot> =
            activeSession().api(ReasoningApi::class).activeContext(sessionId).map { dto ->
                ChatActiveContextSnapshot(
                    runtimeActive = dto.runtimeActive,
                    replyerTimestampMillis = dto.replyerTimestamp,
                    memory = dto.memory,
                    expressions = dto.expressions,
                    jargons = dto.jargon.map { it.name to it.meaning },
                    tools = dto.tools,
                )
            }

        /** 读取 Bot 主配置中的文件功能开关（决定输入区是否显示文件附件按钮）。 */
        public suspend fun isFilesFeatureEnabled(): Boolean {
            val result = activeSession().api(ConfigApi::class).botConfig()
            return when (result) {
                is ApiResult.Success -> {
                    val filesSection: JsonObject? = result.value.config["files"] as? JsonObject
                    val enabledFlag: Boolean? = (filesSection?.get("enabled") as? JsonPrimitive)?.booleanOrNull
                    enabledFlag != false
                }

                is ApiResult.Failure -> {
                    false
                }
            }
        }

        /** 拉取内置聊天室或虚拟群聊的历史消息，大体积内联媒体自动分流到实例缓存。 */
        public suspend fun loadHistory(
            profileId: ProfileId,
            tabId: String,
            groupId: String?,
            limit: Int,
        ): ApiResult<List<AppChatMessageEntry>> =
            activeSession()
                .api(ChatApi::class)
                .history(limit = limit.coerceIn(1, 200), groupId = groupId)
                .map { dto ->
                    dto.messages.map { item ->
                        val segments: List<ChatRichSegment> =
                            ChatSegmentCodec.fromContractSegments(
                                profileId = profileId,
                                segments = item.segments,
                                mediaCacheStore = mediaCacheStore,
                            )
                        val role: String =
                            if (item.isBot || item.type.equals("bot", ignoreCase = true)) {
                                AppChatMessageRoles.BOT
                            } else {
                                AppChatMessageRoles.USER
                            }
                        val eventMillis: Long = ChatSegmentCodec.extractEntryTimestampMillis(item.timestamp, 0L)
                        AppChatMessageEntry(
                            tabId = tabId,
                            serverMessageId = item.id,
                            role = role,
                            senderName = item.senderName,
                            senderId = item.senderId,
                            content = ChatSegmentCodec.buildSummaryContent(item.content, segments),
                            messageType = item.messageType.ifBlank { if (segments.isNotEmpty()) "rich" else "text" },
                            segmentsJson = ChatSegmentCodec.encodeToJson(segments),
                            eventTimeEpochMillis = eventMillis,
                            recordedAtEpochMillis = eventMillis,
                            fromHistory = true,
                        )
                    }
                }

        public suspend fun clearHistory(groupId: String?): ApiResult<String> =
            activeSession()
                .api(ChatApi::class)
                .clearHistory(groupId = groupId)
                .map { dto -> dto.message.orEmpty() }

        public suspend fun loadPlatforms(): ApiResult<List<VirtualPlatformOption>> =
            activeSession().api(ChatApi::class).platforms().map { dto ->
                dto.platforms.map { item ->
                    VirtualPlatformOption(platform = item.platform, count = item.count)
                }
            }

        public suspend fun loadPersons(
            platform: String,
            search: String? = null,
            limit: Int = 100,
        ): ApiResult<List<VirtualPersonCandidate>> =
            activeSession()
                .api(ChatApi::class)
                .persons(platform = platform, search = search?.takeIf(String::isNotBlank), limit = limit)
                .map { dto ->
                    dto.persons.map { item ->
                        VirtualPersonCandidate(
                            personId = item.personId,
                            userId = item.userId,
                            displayName = item.displayName.ifBlank { item.nickname.ifBlank { item.userId } },
                            nickname = item.nickname,
                            platform = item.platform,
                            isKnown = item.isKnown,
                        )
                    }
                }

        /** 加载外部真实聊天流清单，并批量获取同平台适配器放行状态。 */
        public suspend fun loadObservedStreams(limit: Int = 100): ApiResult<List<ObservedChatStream>> {
            val api: ChatApi = activeSession().api(ChatApi::class)
            val listResult = api.sessions(limit = limit, offset = 0)
            return when (listResult) {
                is ApiResult.Failure -> {
                    listResult
                }

                is ApiResult.Success -> {
                    val sessions = listResult.value.sessions
                    val ids: List<String> = sessions.map { it.sessionId }.filter(String::isNotBlank)
                    val statuses: Map<String, ChatAdapterStatusDto> =
                        if (ids.isEmpty()) {
                            emptyMap()
                        } else {
                            when (val statusRes = api.sessionAdapterStatus(ChatAdapterStatusQueryRequestDto(ids))) {
                                is ApiResult.Success -> statusRes.value.statuses
                                is ApiResult.Failure -> emptyMap()
                            }
                        }
                    ApiResult.Success(
                        sessions.map { dto ->
                            val status: ChatAdapterStatusDto? = statuses[dto.sessionId]
                            val lastActiveMillis: Long? =
                                (dto.lastActiveAt ?: dto.latestMessageAt ?: dto.createdAt)
                                    ?.takeIf { it > 0.0 }
                                    ?.let { (it * 1_000.0).toLong() }
                            ObservedChatStream(
                                sessionId = dto.sessionId,
                                displayName =
                                    dto.displayName.ifBlank {
                                        dto.groupName?.takeIf(String::isNotBlank)
                                            ?: dto.userCardname?.takeIf(String::isNotBlank)
                                            ?: dto.userNickname?.takeIf(String::isNotBlank)
                                            ?: dto.targetId.ifBlank { dto.sessionId }
                                    },
                                isGroupChat = !dto.chatType.equals("private", ignoreCase = true),
                                platform = dto.platform,
                                targetId = dto.targetId,
                                userId = dto.userId,
                                groupId = dto.groupId,
                                messageCount = dto.messageCount,
                                expressionCount = dto.expressionCount,
                                jargonCount = dto.jargonCount,
                                lastActiveEpochMillis = lastActiveMillis,
                                adapterAllowed = status?.allowed,
                                adapterReason = status?.reason.orEmpty(),
                            )
                        },
                    )
                }
            }
        }

        public suspend fun loadStreamDetail(sessionId: String): ApiResult<ChatStreamDetail> =
            activeSession().api(ChatApi::class).sessionDetail(sessionId).map { dto ->
                dto.detail.toDomain()
            }

        public suspend fun loadAdapterPolicyDefaults(): ApiResult<ChatAdapterGlobalDefaults> =
            activeSession().api(ChatApi::class).adapterPolicyDefaults().map { dto: ChatAdapterPolicyDefaultsResponseDto ->
                ChatAdapterGlobalDefaults(
                    groupAction = parseAction(dto.defaults.group),
                    privateAction = parseAction(dto.defaults.privateSection),
                )
            }

        public suspend fun updateSessionAdapterPolicy(
            sessionId: String,
            adapterId: String,
            action: ChatAdapterOverrideAction,
        ): ApiResult<ChatStreamDetail> =
            activeSession()
                .api(ChatApi::class)
                .updateSessionAdapterPolicy(
                    sessionId = sessionId,
                    request = ChatSessionAdapterPolicyRequestDto(adapterId = adapterId, action = action.toContract()),
                ).map { it.detail.toDomain() }

        public suspend fun updatePrivateReplyPause(
            sessionId: String,
            paused: Boolean?,
        ): ApiResult<ChatStreamDetail> {
            val setting: ChatPrivateReplyPauseSetting =
                when (paused) {
                    true -> ChatPrivateReplyPauseSetting.Paused
                    false -> ChatPrivateReplyPauseSetting.Resumed
                    null -> ChatPrivateReplyPauseSetting.FollowGlobal
                }
            return activeSession()
                .api(ChatApi::class)
                .updatePrivateReplyPause(
                    sessionId = sessionId,
                    request = ChatPrivateReplyPauseRequestDto(paused = setting),
                ).map { it.detail.toDomain() }
        }

        public suspend fun saveTalkFrequency(
            sessionId: String,
            previousTime: String?,
            time: String,
            value: Double,
        ): ApiResult<ChatStreamDetail> =
            activeSession()
                .api(ChatApi::class)
                .saveTalkFrequency(
                    sessionId = sessionId,
                    request =
                        ChatTalkFrequencySaveRequestDto(
                            previousTime = previousTime,
                            time = time,
                            value = value.coerceIn(0.0, 1.0),
                        ),
                ).map { it.detail.toDomain() }

        public suspend fun deleteTalkFrequency(
            sessionId: String,
            time: String?,
        ): ApiResult<ChatStreamDetail> =
            activeSession()
                .api(ChatApi::class)
                .deleteTalkFrequency(sessionId = sessionId, time = time)
                .map { it.detail.toDomain() }

        public suspend fun saveStreamPrompt(
            sessionId: String,
            globalIndex: Int?,
            prompt: String,
        ): ApiResult<ChatStreamDetail> =
            activeSession()
                .api(ChatApi::class)
                .savePrompt(
                    sessionId = sessionId,
                    index = globalIndex,
                    request = ChatPromptSaveRequestDto(prompt = prompt),
                ).map { it.detail.toDomain() }

        public suspend fun deleteStreamPrompt(
            sessionId: String,
            globalIndex: Int,
        ): ApiResult<ChatStreamDetail> =
            activeSession()
                .api(ChatApi::class)
                .deletePrompt(sessionId = sessionId, index = globalIndex)
                .map { it.detail.toDomain() }

        public suspend fun updateLearningRule(
            sessionId: String,
            kind: String,
            use: Boolean,
            learn: Boolean,
        ): ApiResult<ChatStreamDetail> =
            activeSession()
                .api(ChatApi::class)
                .updateLearningRule(
                    sessionId = sessionId,
                    kind = kind,
                    request = ChatLearningUpdateRequestDto(use = use, learn = learn),
                ).map { it.detail.toDomain() }

        public suspend fun deleteStream(sessionId: String): ApiResult<ChatStreamDeleteSummary> =
            activeSession()
                .api(ChatApi::class)
                .deleteSession(sessionId)
                .map { dto: ChatSessionDeleteResponseDto ->
                    ChatStreamDeleteSummary(
                        sessionId = dto.sessionId.ifBlank { sessionId },
                        deletedTotal = dto.deletedTotal,
                        jargonDeleted = dto.jargons.deleted,
                        jargonUnlinked = dto.jargons.unlinked,
                        items =
                            dto.items.map { item ->
                                ChatStreamDeleteItemSummary(
                                    label = item.label.ifBlank { item.key },
                                    count = item.count,
                                    unlinked = item.unlinked,
                                )
                            },
                    )
                }

        public suspend fun listUserEmojis(userId: String): ApiResult<List<UserEmojiItem>> =
            activeSession().api(AvatarEmojiApi::class).userEmojiList(userId = userId).map { dto ->
                dto.items.map { item ->
                    UserEmojiItem(
                        id = item.id,
                        contentType = item.contentType,
                        contentUrl = item.contentUrl,
                        createdAtEpochMillis = (item.createdAt * 1_000.0).toLong(),
                    )
                }
            }

        public suspend fun deleteUserEmoji(
            emojiId: String,
            userId: String,
        ): ApiResult<String> =
            activeSession()
                .api(AvatarEmojiApi::class)
                .deleteUserEmoji(emojiId = emojiId, userId = userId)
                .map { it.id }

        public suspend fun uploadUserEmoji(
            userId: String,
            fileName: String,
            mimeType: String,
            bytes: ByteArray,
        ): ApiResult<UserEmojiItem> {
            val event =
                activeSession()
                    .transfers
                    .upload(
                        endpoint = TransferEndpoints.UserEmojiUpload,
                        parameters = emptyMap(),
                        file =
                            TransferFile(
                                name = fileName.ifBlank { "emoji.png" },
                                contentType = mimeType.ifBlank { "image/png" },
                                source = TransferSources.ofBytes(bytes),
                            ),
                        fields = listOf("user_id" to userId),
                        decode = { raw -> ContractJson.decodeFromString<UserEmojiCreateResponseDto>(raw) },
                    ).last()
            return when (event) {
                is TransferEvent.Completed -> {
                    event.result.map { dto ->
                        UserEmojiItem(
                            id = dto.item.id,
                            contentType = dto.item.contentType,
                            contentUrl = dto.item.contentUrl,
                            createdAtEpochMillis = (dto.item.createdAt * 1_000.0).toLong(),
                        )
                    }
                }

                is TransferEvent.Progress -> {
                    ApiResult.Failure(
                        ApiError.Contract(
                            RequestSummary("POST", TransferEndpoints.UserEmojiUpload.pathTemplate),
                            "上传流未返回终态结果",
                        ),
                    )
                }
            }
        }

        public suspend fun uploadOwnerAvatar(
            userId: String,
            fileName: String,
            mimeType: String,
            bytes: ByteArray,
        ): ApiResult<String> {
            val event =
                activeSession()
                    .transfers
                    .upload(
                        endpoint = TransferEndpoints.WebuiAvatarUpload,
                        parameters = emptyMap(),
                        file =
                            TransferFile(
                                name = fileName.ifBlank { "avatar.png" },
                                contentType = mimeType.ifBlank { "image/png" },
                                source = TransferSources.ofBytes(bytes),
                            ),
                        fields = listOf("user_id" to userId),
                        decode = { raw -> ContractJson.decodeFromString<WebuiAvatarUploadResponseDto>(raw) },
                    ).last()
            return when (event) {
                is TransferEvent.Completed -> {
                    event.result.map { it.avatarUrl }
                }

                is TransferEvent.Progress -> {
                    ApiResult.Failure(
                        ApiError.Contract(
                            RequestSummary("PUT", TransferEndpoints.WebuiAvatarUpload.pathTemplate),
                            "头像上传未返回终态结果",
                        ),
                    )
                }
            }
        }

        public suspend fun uploadChatFile(
            serverSessionId: String,
            fileName: String,
            mimeType: String,
            bytes: ByteArray,
        ): ApiResult<PendingChatFile> {
            val event =
                activeSession()
                    .transfers
                    .upload(
                        endpoint = FilesChatUploadEndpoint,
                        parameters = emptyMap(),
                        file =
                            TransferFile(
                                name = fileName.ifBlank { "file.bin" },
                                contentType = mimeType.ifBlank { "application/octet-stream" },
                                source = TransferSources.ofBytes(bytes),
                            ),
                        query = listOf("session_id" to serverSessionId, "name" to fileName.ifBlank { "file.bin" }),
                        decode = { raw -> ContractJson.decodeFromString<FileAssetDto>(raw) },
                    ).last()
            return when (event) {
                is TransferEvent.Completed -> {
                    event.result.map { dto ->
                        PendingChatFile(
                            id = dto.fileRef,
                            fileRef = dto.fileRef,
                            fileName = dto.name,
                            mimeType = dto.mimeType,
                            sizeBytes = dto.size,
                            uploading = false,
                        )
                    }
                }

                is TransferEvent.Progress -> {
                    ApiResult.Failure(
                        ApiError.Contract(
                            RequestSummary("POST", FilesChatUploadEndpoint.pathTemplate),
                            "聊天文件上传未返回终态结果",
                        ),
                    )
                }
            }
        }

        public suspend fun readFileTextPreview(
            fileRef: String,
            offset: Int = 0,
            limit: Int = 12_000,
        ): ApiResult<String> =
            activeSession()
                .api(FilesApi::class)
                .text(fileRef = fileRef, offset = offset, limit = limit)
                .map { dto -> dto.text }

        /** 经限时下载令牌下载文件字节（不携带 Cookie）。 */
        public suspend fun downloadFileBytes(fileRef: String): ApiResult<ByteArray> {
            val session: BackendSession = activeSession()
            val ticketResult = session.api(FilesApi::class).prepareDownload(fileRef)
            val ticketUrl: String =
                when (ticketResult) {
                    is ApiResult.Failure -> return ticketResult
                    is ApiResult.Success -> ticketResult.value.url
                }
            val token: String =
                ticketUrl.substringAfterLast('/').substringBefore('?').trim()
            if (token.isEmpty()) {
                return ApiResult.Failure(
                    ApiError.Contract(
                        RequestSummary("POST", "/api/webui/files/{file_ref}/download"),
                        "下载票据地址缺少有效令牌",
                    ),
                )
            }
            val sink = ByteArrayTransferSink()
            val event =
                session.transfers
                    .download(
                        endpoint = FilesTransferDownloadEndpoint,
                        parameters = mapOf("token" to token),
                        sink = sink,
                    ).last()
            return when (event) {
                is TransferEvent.Completed -> {
                    event.result.map { sink.toByteArray() }
                }

                is TransferEvent.Progress -> {
                    ApiResult.Failure(
                        ApiError.Contract(
                            RequestSummary("GET", FilesTransferDownloadEndpoint.pathTemplate),
                            "文件下载未返回终态结果",
                        ),
                    )
                }
            }
        }

        private class ByteArrayTransferSink : TransferSink {
            private val buffer = ByteArrayOutputStream()

            override fun existingBytes(): Long = buffer.size().toLong()

            override fun reset() {
                buffer.reset()
            }

            override fun append(
                buffer: ByteArray,
                offset: Int,
                length: Int,
            ) {
                this.buffer.write(buffer, offset, length)
            }

            override fun close() = Unit

            fun toByteArray(): ByteArray = buffer.toByteArray()
        }

        private fun ChatSessionDetailDto.toDomain(): ChatStreamDetail =
            ChatStreamDetail(
                sessionId = sessionId,
                displayName = displayName.ifBlank { targetId.ifBlank { sessionId } },
                isGroupChat = !chatType.equals("private", ignoreCase = true),
                platform = platform,
                targetId = targetId,
                groupId = groupId,
                userId = userId,
                expression =
                    ChatLearningSetting(
                        use = expression.use,
                        learn = expression.learn,
                        matchedRuleTarget =
                            expression.matchedRule?.let { rule ->
                                when {
                                    rule.isDefault -> "全局默认"
                                    rule.isPlatformDefault -> "${rule.platform} 平台默认"
                                    else -> "${rule.platform}:${rule.itemId}"
                                }
                            } ?: "默认",
                        isDefaultRule = expression.matchedRule?.isDefault ?: true,
                    ),
                jargon =
                    ChatLearningSetting(
                        use = jargon.use,
                        learn = jargon.learn,
                        matchedRuleTarget =
                            jargon.matchedRule?.let { rule ->
                                when {
                                    rule.isDefault -> "全局默认"
                                    rule.isPlatformDefault -> "${rule.platform} 平台默认"
                                    else -> "${rule.platform}:${rule.itemId}"
                                }
                            } ?: "默认",
                        isDefaultRule = jargon.matchedRule?.isDefault ?: true,
                    ),
                talkFrequency =
                    ChatTalkFrequencySetting(
                        enabled = talkFrequency.enabled,
                        baseValue = talkFrequency.baseValue,
                        baseValueLabel = talkFrequency.baseValueLabel,
                        effectiveValue = talkFrequency.effectiveValue,
                        effectiveValueLabel = talkFrequency.effectiveValueLabel,
                        currentTime = talkFrequency.currentTime,
                        matchedRules =
                            talkFrequency.matchedRules.map { rule ->
                                ChatTalkFrequencyRule(
                                    platform = rule.platform,
                                    itemId = rule.itemId,
                                    timeRange = rule.time,
                                    value = rule.value,
                                    valueLabel = rule.valueLabel,
                                    targetPriority = rule.targetPriority,
                                    timeActive = rule.timeActive,
                                    isEffective = rule.isEffective,
                                    isExactTarget = rule.platform == platform && rule.itemId == targetId,
                                )
                            },
                    ),
                privateReply =
                    privateReply?.let { pr ->
                        ChatPrivateReplySetting(
                            paused = pr.paused,
                            globalPaused = pr.globalPaused,
                            hasOverride = pr.hasOverride,
                        )
                    },
                prompts =
                    ChatPromptsSetting(
                        basePromptTitle = prompts.basePromptTitle,
                        basePrompt = prompts.basePrompt,
                        chatPrompts =
                            prompts.chatPrompts.map { p ->
                                ChatExclusivePrompt(globalIndex = p.index, prompt = p.prompt)
                            },
                    ),
                adapters =
                    adapters.map { adapter ->
                        val overrideAction: ChatAdapterOverrideAction =
                            when {
                                adapter.policy.listType.equals("override", ignoreCase = true) && adapter.policy.allowed -> {
                                    ChatAdapterOverrideAction.Allow
                                }

                                adapter.policy.listType.equals("override", ignoreCase = true) && !adapter.policy.allowed -> {
                                    ChatAdapterOverrideAction.Block
                                }

                                else -> {
                                    ChatAdapterOverrideAction.Inherit
                                }
                            }
                        ChatStreamAdapterEntry(
                            adapterId = adapter.adapterId,
                            pluginId = adapter.pluginId,
                            gatewayName = adapter.gatewayName.ifBlank { adapter.pluginId },
                            platform = adapter.platform,
                            routed = adapter.routed,
                            allowed = adapter.policy.allowed,
                            configured = adapter.policy.configured,
                            listType = adapter.policy.listType,
                            source = adapter.policy.source,
                            reason = adapter.policy.reason,
                            overrideAction = overrideAction,
                        )
                    },
            )

        private fun parseAction(raw: String): ChatAdapterOverrideAction =
            when (raw.trim().lowercase()) {
                "allow" -> ChatAdapterOverrideAction.Allow
                "block" -> ChatAdapterOverrideAction.Block
                else -> ChatAdapterOverrideAction.Inherit
            }

        private fun ChatAdapterOverrideAction.toContract(): ChatPolicyAction =
            when (this) {
                ChatAdapterOverrideAction.Allow -> ChatPolicyAction.Allow
                ChatAdapterOverrideAction.Block -> ChatPolicyAction.Block
                ChatAdapterOverrideAction.Inherit -> ChatPolicyAction.Inherit
            }
    }
