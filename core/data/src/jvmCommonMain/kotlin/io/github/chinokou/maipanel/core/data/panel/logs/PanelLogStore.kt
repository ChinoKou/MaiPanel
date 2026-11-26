package io.github.chinokou.maipanel.core.data.panel.logs

import io.github.chinokou.maipanel.core.data.database.StorageDomainIds
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.data.storage.StorageDomainHandler
import io.github.chinokou.maipanel.core.data.storage.StorageDomainSummary
import io.github.chinokou.maipanel.core.data.storage.StorageExportRecord
import io.github.chinokou.maipanel.core.data.storage.StorageFilterCapabilities
import io.github.chinokou.maipanel.core.data.storage.StoragePolicyDefaults
import io.github.chinokou.maipanel.core.data.storage.StorageRecordFilter
import io.github.chinokou.maipanel.core.data.storage.StorageRecordView
import io.github.chinokou.maipanel.core.data.storage.StorageRetentionCapabilities
import io.github.chinokou.maipanel.core.data.storage.StorageScopeKind
import io.github.chinokou.maipanel.core.data.storage.StorageStateFilters
import io.github.chinokou.maipanel.core.data.storage.StorageTimeSpan
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonPrimitive
import java.time.Instant

/**
 * MaiPanel 本体运行日志与未捕获异常统一仓库接口（docs/ARCHITECTURE.md §8、§12）。
 */
public interface PanelLogStore {
    /** 数据变更修订号，写入或清理后递增以触发日志查看页增量刷新。 */
    public val revision: StateFlow<Long>

    /** 非阻塞投递一条常规脱敏本体日志到后台队列。 */
    public fun enqueue(
        level: String,
        message: String,
    ): Boolean

    /** 挂起追加一条常规脱敏本体日志并按阈值裁剪旧记录。 */
    public suspend fun record(
        level: String,
        message: String,
    )

    /** 挂起等待后台队列中在途的异步日志批量落盘。 */
    public suspend fun flush()

    /** 阻塞当前线程直至后台队列中的异步日志全部落盘。 */
    public fun flushBlocking()

    /** 先落盘在途日志，再读取按写入顺序升序排列的最新条目列表。 */
    public suspend fun loadRecentEntries(limit: Int = DEFAULT_MAX_RECORDS): List<PanelLogEntry>

    /** 按序号游标向前分页读取面板日志，结果按写入顺序升序排列。 */
    public suspend fun loadPageBefore(
        beforeSeq: Long? = null,
        limit: Int = DEFAULT_PAGE_SIZE,
    ): PanelLogPage

    /** 读取指定序号之后新增的面板日志记录。 */
    public suspend fun loadNewerThan(
        afterSeq: Long,
        limit: Int = DEFAULT_MAX_RECORDS,
    ): List<PanelLogRecord>

    /** 统计当前已保存的面板日志总条数。 */
    public suspend fun countTotal(): Int

    /** 脱敏捕获未捕获异常并尝试短超时同步落盘，超时时放弃写库以防阻塞进程退出。 */
    public fun capture(
        throwable: Throwable,
        appVersion: String,
        // minSdk 29 尚不支持 Java 19 新增的 Thread.threadId()。
        @Suppress("DEPRECATION")
        threadId: Long = Thread.currentThread().id,
    ): PanelLogEntry

    /** 清空内存队列与 `panel_logs_entries` 表内全部记录。 */
    public suspend fun clear()

    /** 按结构化筛选条件分页检索已存储的面板日志（按序号降序）。 */
    public suspend fun queryStored(
        filter: StorageRecordFilter = StorageRecordFilter(),
        limit: Int = 50,
        offset: Int = 0,
    ): List<PanelLogRecord>

    /** 按时间升序导出匹配筛选条件的全部面板日志（扣除排除序号）。 */
    public suspend fun queryStoredAsc(filter: StorageRecordFilter = StorageRecordFilter()): List<PanelLogRecord>

    /** 统计匹配筛选条件的已存储面板日志条数。 */
    public suspend fun countStored(filter: StorageRecordFilter = StorageRecordFilter()): Int

    /** 统计匹配筛选条件且未被排除记录的时间跨度。 */
    public suspend fun queryTimeSpan(filter: StorageRecordFilter = StorageRecordFilter()): StorageTimeSpan?

    /** 按筛选条件批量删除面板日志（尊重排除序号），返回实际删除条数。 */
    public suspend fun deleteMatching(filter: StorageRecordFilter): Int

    /** 按数据库序号集合批量删除记录，返回实际删除条数。 */
    public suspend fun deleteSeqs(seqs: Set<Long>): Int

    /** 按保留策略裁剪超期或超量的历史记录，返回删除条数。 */
    public suspend fun applyRetention(policy: DomainStoragePolicy): Int

    public companion object {
        public const val DOMAIN_ID: String = StorageDomainIds.PANEL_LOGS
        public const val DEFAULT_PAGE_SIZE: Int = 200
        public const val DEFAULT_MAX_RECORDS: Int = 3_000

        /** 将一条面板日志条目格式化为纯文本行（含异常调用位置）。 */
        public fun formatExportLine(entry: PanelLogEntry): String =
            buildString {
                append(Instant.ofEpochMilli(entry.timestampEpochMillis))
                append(" [").append(entry.level).append("] ")
                if (entry.isCrash) {
                    append("[CRASH] ")
                }
                append(entry.message)
                if (entry.appVersion.isNotBlank()) {
                    append(" (v").append(entry.appVersion).append(')')
                }
                if (entry.stackTrace.isNotBlank()) {
                    append('\n').append(entry.stackTrace)
                }
            }
    }
}

/** 面板日志查看器配置（`panel_logs_config`）仓库接口。 */
public interface PanelLogsConfigStore {
    public val config: Flow<PanelLogsConfig>

    public suspend fun update(transform: (PanelLogsConfig) -> PanelLogsConfig)
}

/** 将本体 `panel_logs_entries` 接入统一存储域注册表，供设置页查看、导出与清理。 */
public class PanelLogStorageDomainHandler(
    private val store: PanelLogStore,
) : StorageDomainHandler {
    override val domainId: String = PanelLogStore.DOMAIN_ID
    override val scope: StorageScopeKind = StorageScopeKind.Device
    override val capabilities: StorageRetentionCapabilities =
        StorageRetentionCapabilities(
            supportsToggle = false,
            allowedRetentionDays = StoragePolicyDefaults.allowedRetentionDays,
            allowedMaxCounts = StoragePolicyDefaults.allowedMaxCounts,
            defaultPolicy = DomainStoragePolicy(enabled = true, retentionDays = 14, maxCount = 3_000),
        )
    override val filterCapabilities: StorageFilterCapabilities =
        StorageFilterCapabilities(
            badgeOptions = listOf("DEBUG", "INFO", "WARNING", "ERROR", "CRITICAL"),
            stateOptions = listOf(StorageStateFilters.CRASH_ONLY),
        )

    override suspend fun summary(profileId: ProfileId?): StorageDomainSummary {
        store.flush()
        return StorageDomainSummary(
            domainId = domainId,
            scope = scope,
            profileId = null,
            recordCount = store.countStored(StorageRecordFilter()),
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
        store.flush()
        return store.queryStored(filter = filter, limit = limit, offset = offset).map { stored ->
            val item: PanelLogEntry = stored.entry
            StorageRecordView(
                seq = stored.seq,
                timestampEpochMillis = item.timestampEpochMillis,
                primaryLabel = if (item.isCrash) "CRASH" else item.level,
                secondaryLabel = item.appVersion.ifBlank { if (item.isCrash) "CRASH" else "APP" },
                badge = item.level,
                summary = item.message,
                detailPayload = item.stackTrace.ifBlank { item.message },
            )
        }
    }

    override suspend fun countRecords(
        profileId: ProfileId?,
        filter: StorageRecordFilter,
    ): Int {
        store.flush()
        return store.countStored(filter)
    }

    override suspend fun queryTimeSpan(
        profileId: ProfileId?,
        filter: StorageRecordFilter,
    ): StorageTimeSpan? {
        store.flush()
        return store.queryTimeSpan(filter)
    }

    override suspend fun deleteMatching(
        profileId: ProfileId?,
        filter: StorageRecordFilter,
    ): Int {
        store.flush()
        return store.deleteMatching(filter)
    }

    override suspend fun deleteRecords(
        profileId: ProfileId?,
        seqs: Set<Long>,
    ): Int {
        store.flush()
        return store.deleteSeqs(seqs)
    }

    override suspend fun clear(profileId: ProfileId?) {
        store.clear()
    }

    override suspend fun applyPolicy(
        profileId: ProfileId?,
        policy: DomainStoragePolicy,
    ) {
        store.flush()
        store.applyRetention(policy)
    }

    override suspend fun exportRecords(
        profileId: ProfileId?,
        filter: StorageRecordFilter,
    ): List<StorageExportRecord> {
        store.flush()
        return store.queryStoredAsc(filter).map { stored ->
            val item: PanelLogEntry = stored.entry
            StorageExportRecord(
                seq = stored.seq,
                timestampEpochMillis = item.timestampEpochMillis,
                primaryLabel = if (item.isCrash) "CRASH" else item.level,
                secondaryLabel = item.appVersion.ifBlank { if (item.isCrash) "CRASH" else "APP" },
                badge = item.level,
                summary = item.message,
                detailPayload = item.stackTrace.ifBlank { item.message },
                attributes =
                    buildMap {
                        put("entry_id", JsonPrimitive(item.id))
                        put("level", JsonPrimitive(item.level))
                        put("is_crash", JsonPrimitive(item.isCrash))
                        if (item.appVersion.isNotBlank()) {
                            put("app_version", JsonPrimitive(item.appVersion))
                        }
                        if (item.stackTrace.isNotBlank()) {
                            put("stack_trace", JsonPrimitive(item.stackTrace))
                        }
                    },
            )
        }
    }
}
