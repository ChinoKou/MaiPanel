package io.github.chinokou.maipanel.core.data.panel.home

import io.github.chinokou.maipanel.core.data.database.StorageDomainIds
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
import io.github.chinokou.maipanel.core.data.storage.StorageStateFilters
import io.github.chinokou.maipanel.core.data.storage.StorageTimeSpan
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive

/** 持久化在本地通知中心收件箱的单条提醒事件（docs/ARCHITECTURE.md §12）。 */
@Serializable
public data class StoredNotificationEntry(
    public val id: String,
    public val channelId: String,
    public val sourceModuleId: String = "",
    public val profileId: String = "",
    public val title: String,
    public val body: String,
    public val details: String = "",
    public val severity: String = "DEFAULT",
    public val timestampEpochMillis: Long,
    public val read: Boolean = false,
    public val targetAppId: String? = null,
    public val targetProfileId: String? = null,
    public val targetRouteKey: String? = null,
    public val targetArgs: Map<String, String> = emptyMap(),
)

/** 统一本地通知收件箱仓库；驱动首页铃铛角标与通知中心收件列表。 */
public interface NotificationInboxStore {
    public fun observeAll(): Flow<List<StoredNotificationEntry>>

    public fun observeUnreadCount(): Flow<Int>

    public suspend fun record(entry: StoredNotificationEntry)

    public suspend fun markRead(id: String)

    public suspend fun markAllRead()

    public suspend fun delete(id: String)

    public suspend fun clearRead()

    public suspend fun clearAll()

    public companion object {
        public const val DOMAIN_ID: String = StorageDomainIds.PANEL_NOTIFICATIONS
    }
}

/** 带 SQLite `rowid` 的通知收件箱存储记录，供统一存储浏览与按行删除使用。 */
internal data class StoredNotificationRow(
    val rowId: Long,
    val entry: StoredNotificationEntry,
)

/** 将通知收件箱纳入统一存储域管理，允许用户检视、多维筛选、结构化导出与清理。 */
public class NotificationInboxStorageDomainHandler(
    private val store: RoomNotificationInboxStore,
) : StorageDomainHandler {
    override val domainId: String = NotificationInboxStore.DOMAIN_ID
    override val scope: StorageScopeKind = StorageScopeKind.Device
    override val capabilities: StorageRetentionCapabilities =
        StorageRetentionCapabilities(
            supportsToggle = false,
            allowedRetentionDays = emptyList(),
            allowedMaxCounts = listOf(200, 500, 1_000),
            defaultPolicy = DomainStoragePolicy(enabled = true, retentionDays = 30, maxCount = 500),
        )
    override val filterCapabilities: StorageFilterCapabilities =
        StorageFilterCapabilities(
            badgeOptions = listOf("HIGH", "DEFAULT", "LOW"),
            stateOptions = listOf(StorageStateFilters.UNREAD, StorageStateFilters.READ),
        )

    override suspend fun summary(profileId: ProfileId?): StorageDomainSummary =
        StorageDomainSummary(
            domainId = domainId,
            scope = scope,
            profileId = null,
            recordCount = store.countStored(StorageRecordFilter()),
            capabilities = capabilities,
            filterCapabilities = filterCapabilities,
        )

    override suspend fun queryRecords(
        profileId: ProfileId?,
        filter: StorageRecordFilter,
        limit: Int,
        offset: Int,
    ): List<StorageRecordView> =
        store.queryStored(filter = filter, limit = limit, offset = offset).map { stored ->
            val item: StoredNotificationEntry = stored.entry
            StorageRecordView(
                seq = stored.rowId,
                timestampEpochMillis = item.timestampEpochMillis,
                primaryLabel = item.title,
                secondaryLabel = "${item.channelId} · ${if (item.read) "READ" else "UNREAD"}",
                badge = item.severity.trim().uppercase(),
                summary = item.body,
                detailPayload = item.details.ifBlank { item.body },
            )
        }

    override suspend fun countRecords(
        profileId: ProfileId?,
        filter: StorageRecordFilter,
    ): Int = store.countStored(filter)

    override suspend fun queryTimeSpan(
        profileId: ProfileId?,
        filter: StorageRecordFilter,
    ): StorageTimeSpan? = store.queryTimeSpan(filter)

    override suspend fun deleteMatching(
        profileId: ProfileId?,
        filter: StorageRecordFilter,
    ): Int = store.deleteMatching(filter)

    override suspend fun deleteRecords(
        profileId: ProfileId?,
        seqs: Set<Long>,
    ): Int = store.deleteRowIds(seqs)

    override suspend fun clear(profileId: ProfileId?) {
        store.clearAll()
    }

    override suspend fun applyPolicy(
        profileId: ProfileId?,
        policy: DomainStoragePolicy,
    ) {
        store.applyMaxCount(policy.maxCount)
    }

    override suspend fun exportRecords(
        profileId: ProfileId?,
        filter: StorageRecordFilter,
    ): List<StorageExportRecord> =
        store.queryStoredAsc(filter).map { stored ->
            val item: StoredNotificationEntry = stored.entry
            val normalizedSeverity: String = item.severity.trim().uppercase()
            StorageExportRecord(
                seq = stored.rowId,
                timestampEpochMillis = item.timestampEpochMillis,
                primaryLabel = item.title,
                secondaryLabel = item.channelId,
                badge = normalizedSeverity,
                summary = item.body,
                detailPayload = item.details.ifBlank { item.body },
                attributes =
                    buildMap {
                        put("id", JsonPrimitive(item.id))
                        put("channel_id", JsonPrimitive(item.channelId))
                        if (item.sourceModuleId.isNotBlank()) {
                            put("source_module_id", JsonPrimitive(item.sourceModuleId))
                        }
                        if (item.profileId.isNotBlank()) {
                            put("profile_id", JsonPrimitive(item.profileId))
                        }
                        put("title", JsonPrimitive(item.title))
                        put("body", JsonPrimitive(item.body))
                        if (item.details.isNotBlank()) {
                            put("details", JsonPrimitive(item.details))
                        }
                        put("severity", JsonPrimitive(normalizedSeverity))
                        put("read", JsonPrimitive(item.read))
                    },
            )
        }
}
