package io.github.chinokou.maipanel.feature.apps.logs.data

import io.github.chinokou.maipanel.core.data.apps.logs.AppLogStore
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
import io.github.chinokou.maipanel.feature.apps.logs.domain.LogsModuleAliases
import kotlinx.serialization.json.JsonPrimitive
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 向 `core:data` 统一存储注册表登记的实时日志应用存储域处理器（docs/ARCHITECTURE.md §8）。
 */
@Singleton
public class LogsStorageDomainHandler
    @Inject
    constructor(
        private val appLogStore: AppLogStore,
    ) : StorageDomainHandler {
        override val domainId: String = LogsConstants.STORAGE_DOMAIN_ID
        override val scope: StorageScopeKind = StorageScopeKind.PerProfile
        override val capabilities: StorageRetentionCapabilities =
            StorageRetentionCapabilities(
                supportsToggle = true,
                allowedRetentionDays = LogsPreferenceDefaults.allowedRetentionDays,
                allowedMaxCounts = LogsPreferenceDefaults.allowedRetentionMaxCounts,
                defaultPolicy = LogsPreferenceDefaults.defaultStoragePolicy,
            )
        override val filterCapabilities: StorageFilterCapabilities =
            StorageFilterCapabilities(
                badgeOptions = listOf("DEBUG", "INFO", "WARNING", "ERROR", "CRITICAL"),
            )

        override suspend fun summary(profileId: ProfileId?): StorageDomainSummary {
            val targetId: ProfileId = requireProfileId(profileId)
            return StorageDomainSummary(
                domainId = domainId,
                scope = scope,
                profileId = targetId,
                recordCount = appLogStore.countRecords(targetId, StorageRecordFilter()),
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
            val targetId: ProfileId = profileId ?: return emptyList()
            return appLogStore.queryRecords(targetId, filter = filter, limit = limit, offset = offset).map { stored ->
                val item: StoredLogEntry = stored.entry
                val displayModule: String =
                    LogsModuleAliases.resolveDisplayName(
                        module = item.module,
                        backendDisplayName = item.moduleDisplayName,
                    )
                StorageRecordView(
                    seq = stored.seq,
                    timestampEpochMillis = item.eventMillis(),
                    primaryLabel = displayModule,
                    secondaryLabel = item.module.takeIf { it != displayModule }.orEmpty(),
                    badge = item.level.trim().uppercase(),
                    summary = item.message,
                    detailPayload = LogsModuleAliases.formatSingleEntryForCopy(item, displayModule),
                )
            }
        }

        override suspend fun countRecords(
            profileId: ProfileId?,
            filter: StorageRecordFilter,
        ): Int {
            val targetId: ProfileId = profileId ?: return 0
            return appLogStore.countRecords(targetId, filter)
        }

        override suspend fun queryTimeSpan(
            profileId: ProfileId?,
            filter: StorageRecordFilter,
        ): StorageTimeSpan? {
            val targetId: ProfileId = profileId ?: return null
            return appLogStore.queryTimeSpan(targetId, filter)
        }

        override suspend fun deleteMatching(
            profileId: ProfileId?,
            filter: StorageRecordFilter,
        ): Int {
            val targetId: ProfileId = profileId ?: return 0
            return appLogStore.deleteMatching(targetId, filter)
        }

        override suspend fun deleteRecords(
            profileId: ProfileId?,
            seqs: Set<Long>,
        ): Int {
            val targetId: ProfileId = profileId ?: return 0
            return appLogStore.deleteBySeqs(targetId, seqs)
        }

        override suspend fun clear(profileId: ProfileId?) {
            val targetId: ProfileId = profileId ?: return
            appLogStore.clear(targetId)
        }

        override suspend fun applyPolicy(
            profileId: ProfileId?,
            policy: DomainStoragePolicy,
        ) {
            val targetId: ProfileId = profileId ?: return
            appLogStore.applyPolicy(targetId, policy)
        }

        override suspend fun exportRecords(
            profileId: ProfileId?,
            filter: StorageRecordFilter,
        ): List<StorageExportRecord> {
            val targetId: ProfileId = profileId ?: return emptyList()
            return appLogStore.queryRecordsAsc(targetId, filter).map { stored ->
                val item: StoredLogEntry = stored.entry
                val normalizedLevel: String = item.level.trim().uppercase()
                val displayModule: String =
                    LogsModuleAliases.resolveDisplayName(
                        module = item.module,
                        backendDisplayName = item.moduleDisplayName,
                    )
                StorageExportRecord(
                    seq = stored.seq,
                    timestampEpochMillis = item.eventMillis(),
                    primaryLabel = displayModule,
                    secondaryLabel = item.module.takeIf { it != displayModule }.orEmpty(),
                    badge = normalizedLevel,
                    summary = item.message,
                    detailPayload = LogsModuleAliases.formatSingleEntryForCopy(item, displayModule),
                    attributes =
                        buildMap {
                            if (item.id.isNotBlank()) {
                                put("server_log_id", JsonPrimitive(item.id))
                            }
                            if (item.timestamp.isNotBlank()) {
                                put("raw_timestamp", JsonPrimitive(item.timestamp))
                            }
                            put("recorded_at_ms", JsonPrimitive(item.retentionMillis()))
                            put("level", JsonPrimitive(normalizedLevel))
                            if (item.module.isNotBlank()) {
                                put("module", JsonPrimitive(item.module))
                            }
                            if (displayModule.isNotBlank()) {
                                put("module_display_name", JsonPrimitive(displayModule))
                            }
                            put("from_snapshot", JsonPrimitive(item.fromSnapshot))
                        },
                )
            }
        }

        private fun requireProfileId(profileId: ProfileId?): ProfileId = requireNotNull(profileId) { "按实例隔离的日志存储域必须提供实例标识" }
    }
