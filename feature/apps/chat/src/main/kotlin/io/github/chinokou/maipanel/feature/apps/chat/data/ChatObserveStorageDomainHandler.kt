package io.github.chinokou.maipanel.feature.apps.chat.data

import io.github.chinokou.maipanel.core.data.apps.chat.AppChatObserveEventBadges
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatObserveEventEntry
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatObserveEventStore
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

/** 向 `core:data` 统一存储注册表登记的聊天流实时观察事件存储域处理器（docs/ARCHITECTURE.md §8）。 */
@Singleton
public class ChatObserveStorageDomainHandler
    @Inject
    constructor(
        private val eventStore: AppChatObserveEventStore,
    ) : StorageDomainHandler {
        override val domainId: String = ChatConstants.OBSERVE_STORAGE_DOMAIN_ID
        override val scope: StorageScopeKind = StorageScopeKind.PerProfile
        override val capabilities: StorageRetentionCapabilities =
            StorageRetentionCapabilities(
                supportsToggle = true,
                allowedRetentionDays = ChatConstants.allowedObserveRetentionDays,
                allowedMaxCounts = ChatConstants.allowedObserveRetentionMaxCounts,
                defaultPolicy = ChatConstants.defaultObserveStoragePolicy,
            )
        override val filterCapabilities: StorageFilterCapabilities =
            StorageFilterCapabilities(
                badgeOptions = AppChatObserveEventBadges.all,
            )

        override suspend fun summary(profileId: ProfileId?): StorageDomainSummary {
            val target: ProfileId = requireProfileId(profileId)
            return StorageDomainSummary(
                domainId = domainId,
                scope = scope,
                profileId = target,
                recordCount = eventStore.countRecords(target, StorageRecordFilter()),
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
            return eventStore.queryRecords(target, filter = filter, limit = limit, offset = offset).map { stored ->
                val item: AppChatObserveEventEntry = stored.entry
                StorageRecordView(
                    seq = stored.seq,
                    timestampEpochMillis = item.eventTimeEpochMillis,
                    primaryLabel = item.sessionName.ifBlank { item.sessionId },
                    secondaryLabel = item.eventType,
                    badge = item.badge.uppercase(),
                    summary = item.summary.ifBlank { item.eventType },
                    detailPayload = formatDetail(item),
                )
            }
        }

        override suspend fun countRecords(
            profileId: ProfileId?,
            filter: StorageRecordFilter,
        ): Int {
            val target: ProfileId = profileId ?: return 0
            return eventStore.countRecords(target, filter)
        }

        override suspend fun queryTimeSpan(
            profileId: ProfileId?,
            filter: StorageRecordFilter,
        ): StorageTimeSpan? {
            val target: ProfileId = profileId ?: return null
            return eventStore.queryTimeSpan(target, filter)
        }

        override suspend fun deleteMatching(
            profileId: ProfileId?,
            filter: StorageRecordFilter,
        ): Int {
            val target: ProfileId = profileId ?: return 0
            return eventStore.deleteMatching(target, filter)
        }

        override suspend fun deleteRecords(
            profileId: ProfileId?,
            seqs: Set<Long>,
        ): Int {
            val target: ProfileId = profileId ?: return 0
            return eventStore.deleteBySeqs(target, seqs)
        }

        override suspend fun clear(profileId: ProfileId?) {
            val target: ProfileId = profileId ?: return
            eventStore.clear(target)
        }

        override suspend fun applyPolicy(
            profileId: ProfileId?,
            policy: DomainStoragePolicy,
        ) {
            val target: ProfileId = profileId ?: return
            eventStore.applyPolicy(target, policy)
        }

        override suspend fun exportRecords(
            profileId: ProfileId?,
            filter: StorageRecordFilter,
        ): List<StorageExportRecord> {
            val target: ProfileId = profileId ?: return emptyList()
            return eventStore.queryRecordsAsc(target, filter).map { stored ->
                val item: AppChatObserveEventEntry = stored.entry
                StorageExportRecord(
                    seq = stored.seq,
                    timestampEpochMillis = item.eventTimeEpochMillis,
                    primaryLabel = item.sessionName.ifBlank { item.sessionId },
                    secondaryLabel = item.eventType,
                    badge = item.badge.uppercase(),
                    summary = item.summary.ifBlank { item.eventType },
                    detailPayload = formatDetail(item),
                    attributes =
                        buildMap {
                            put("session_id", JsonPrimitive(item.sessionId))
                            if (item.sessionName.isNotBlank()) put("session_name", JsonPrimitive(item.sessionName))
                            put("event_type", JsonPrimitive(item.eventType))
                            if (item.serverEventId > 0L) put("server_event_id", JsonPrimitive(item.serverEventId))
                            if (item.runId.isNotBlank()) put("run_id", JsonPrimitive(item.runId))
                            item.cycleId?.let { put("cycle_id", JsonPrimitive(it)) }
                            put("badge", JsonPrimitive(item.badge.uppercase()))
                        },
                )
            }
        }

        private fun formatDetail(entry: AppChatObserveEventEntry): String =
            buildString {
                append('[').append(entry.badge.uppercase()).append("] ")
                append(entry.sessionName.ifBlank { entry.sessionId })
                append(" · ").append(entry.eventType)
                if (entry.summary.isNotBlank()) {
                    append('\n').append(entry.summary)
                }
            }

        private fun requireProfileId(profileId: ProfileId?): ProfileId = requireNotNull(profileId) { "按实例隔离的聊天流观察存储域必须提供实例标识" }
    }
