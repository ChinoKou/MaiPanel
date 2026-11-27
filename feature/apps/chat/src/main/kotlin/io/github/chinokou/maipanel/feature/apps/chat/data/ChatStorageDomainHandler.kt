package io.github.chinokou.maipanel.feature.apps.chat.data

import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageEntry
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageRoles
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageStore
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.data.storage.StorageDomainHandler
import io.github.chinokou.maipanel.core.data.storage.StorageDomainSummary
import io.github.chinokou.maipanel.core.data.storage.StorageExportRecord
import io.github.chinokou.maipanel.core.data.storage.StorageFilterCapabilities
import io.github.chinokou.maipanel.core.data.storage.StorageRecordFilter
import io.github.chinokou.maipanel.core.data.storage.StorageRecordView
import io.github.chinokou.maipanel.core.data.storage.StorageRetentionCapabilities
import io.github.chinokou.maipanel.core.data.storage.StorageScopeKind
import io.github.chinokou.maipanel.core.data.storage.StorageTimeSpan
import kotlinx.serialization.json.JsonPrimitive
import javax.inject.Inject
import javax.inject.Singleton

/** 向 `core:data` 统一存储注册表登记的麦麦聊天存储域处理器（docs/ARCHITECTURE.md §8）。 */
@Singleton
public class ChatStorageDomainHandler
    @Inject
    constructor(
        private val chatMessageStore: AppChatMessageStore,
        private val mediaCacheStore: ChatMediaCacheStore,
    ) : StorageDomainHandler {
        override val domainId: String = ChatConstants.STORAGE_DOMAIN_ID
        override val scope: StorageScopeKind = StorageScopeKind.PerProfile
        override val capabilities: StorageRetentionCapabilities =
            StorageRetentionCapabilities(
                supportsToggle = true,
                allowedRetentionDays = ChatConstants.allowedRetentionDays,
                allowedMaxCounts = ChatConstants.allowedRetentionMaxCounts,
                defaultPolicy = ChatConstants.defaultStoragePolicy,
            )
        override val filterCapabilities: StorageFilterCapabilities =
            StorageFilterCapabilities(
                badgeOptions = AppChatMessageRoles.all,
            )

        override suspend fun summary(profileId: ProfileId?): StorageDomainSummary {
            val target: ProfileId = requireProfileId(profileId)
            return StorageDomainSummary(
                domainId = domainId,
                scope = scope,
                profileId = target,
                recordCount = chatMessageStore.countRecords(target, StorageRecordFilter()),
                capabilities = capabilities,
                filterCapabilities = filterCapabilities,
            )
        }

        override suspend fun queryRecords(
            profileId: ProfileId?,
            filter: StorageRecordFilter,
            limit: Int,
            offset: Int,
        ): List<StorageRecordView> {
            val target: ProfileId = profileId ?: return emptyList()
            return chatMessageStore.queryRecords(target, filter = filter, limit = limit, offset = offset).map { stored ->
                val item: AppChatMessageEntry = stored.entry
                StorageRecordView(
                    seq = stored.seq,
                    timestampEpochMillis = item.eventTimeEpochMillis,
                    primaryLabel = item.senderName.ifBlank { item.role },
                    secondaryLabel = item.tabId,
                    badge = item.role.uppercase(),
                    summary = item.content.ifBlank { "[${item.messageType}]" },
                    detailPayload = formatDetail(item),
                )
            }
        }

        override suspend fun countRecords(
            profileId: ProfileId?,
            filter: StorageRecordFilter,
        ): Int {
            val target: ProfileId = profileId ?: return 0
            return chatMessageStore.countRecords(target, filter)
        }

        override suspend fun queryTimeSpan(
            profileId: ProfileId?,
            filter: StorageRecordFilter,
        ): StorageTimeSpan? {
            val target: ProfileId = profileId ?: return null
            return chatMessageStore.queryTimeSpan(target, filter)
        }

        override suspend fun deleteMatching(
            profileId: ProfileId?,
            filter: StorageRecordFilter,
        ): Int {
            val target: ProfileId = profileId ?: return 0
            return chatMessageStore.deleteMatching(target, filter)
        }

        override suspend fun deleteRecords(
            profileId: ProfileId?,
            seqs: Set<Long>,
        ): Int {
            val target: ProfileId = profileId ?: return 0
            return chatMessageStore.deleteBySeqs(target, seqs)
        }

        override suspend fun clear(profileId: ProfileId?) {
            val target: ProfileId = profileId ?: return
            chatMessageStore.clear(target)
            mediaCacheStore.clearProfile(target)
        }

        override suspend fun applyPolicy(
            profileId: ProfileId?,
            policy: DomainStoragePolicy,
        ) {
            val target: ProfileId = profileId ?: return
            chatMessageStore.applyPolicy(target, policy)
        }

        override suspend fun exportRecords(
            profileId: ProfileId?,
            filter: StorageRecordFilter,
        ): List<StorageExportRecord> {
            val target: ProfileId = profileId ?: return emptyList()
            return chatMessageStore.queryRecordsAsc(target, filter).map { stored ->
                val item: AppChatMessageEntry = stored.entry
                StorageExportRecord(
                    seq = stored.seq,
                    timestampEpochMillis = item.eventTimeEpochMillis,
                    primaryLabel = item.senderName.ifBlank { item.role },
                    secondaryLabel = item.tabId,
                    badge = item.role.uppercase(),
                    summary = item.content.ifBlank { "[${item.messageType}]" },
                    detailPayload = formatDetail(item),
                    attributes =
                        buildMap {
                            put("tab_id", JsonPrimitive(item.tabId))
                            if (item.serverMessageId.isNotBlank()) {
                                put("server_message_id", JsonPrimitive(item.serverMessageId))
                            }
                            put("role", JsonPrimitive(item.role.uppercase()))
                            if (item.senderName.isNotBlank()) {
                                put("sender_name", JsonPrimitive(item.senderName))
                            }
                            if (item.senderId.isNotBlank()) {
                                put("sender_id", JsonPrimitive(item.senderId))
                            }
                            put("message_type", JsonPrimitive(item.messageType))
                            put("from_history", JsonPrimitive(item.fromHistory))
                        },
                )
            }
        }

        private fun formatDetail(entry: AppChatMessageEntry): String =
            buildString {
                append('[').append(entry.role.uppercase()).append("] ")
                append(entry.senderName.ifBlank { entry.role })
                append(" (").append(entry.tabId).append("): ")
                append(entry.content.ifBlank { "[${entry.messageType}]" })
            }

        private fun requireProfileId(profileId: ProfileId?): ProfileId = requireNotNull(profileId) { "按实例隔离的麦麦聊天存储域必须提供实例标识" }
    }
