package io.github.chinokou.maipanel.core.data.storage

import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/** 本机存储域的默认配额与合法选项（docs/ARCHITECTURE.md §8）。 */
public object StoragePolicyDefaults {
    public const val DEFAULT_RETENTION_DAYS: Int = 7
    public const val DEFAULT_RETENTION_MAX_COUNT: Int = 5_000
    public val allowedRetentionDays: List<Int> = listOf(1, 3, 7, 14, 30)
    public val allowedMaxCounts: List<Int> = listOf(1_000, 3_000, 5_000, 10_000, 20_000)
}

/** 跨模块约定的存储记录状态筛选标识常量。 */
public object StorageStateFilters {
    /** 仅查看崩溃异常记录（面板日志域）。 */
    public const val CRASH_ONLY: String = "CRASH_ONLY"

    /** 仅查看未读记录（通知收件箱域）。 */
    public const val UNREAD: String = "UNREAD"

    /** 仅查看已读记录（通知收件箱域）。 */
    public const val READ: String = "READ"
}

/** 本机存储域归属作用域。 */
public enum class StorageScopeKind {
    /** 整个设备共用一份持久化数据（例如面板日志、本地通知收件箱）。 */
    Device,

    /** 按实例档案隔离的持久化数据（例如单台麦麦的实时日志历史）。 */
    PerProfile,
}

/**
 * 持久化在 `panel_settings_storage_policies` 表中的单个存储域保留策略（docs/ARCHITECTURE.md §8）。
 *
 * 以 `domainId` 为键存取；表内尚未保存记录时由调用方传入默认值回退。
 */
@Serializable
public data class DomainStoragePolicy(
    public val enabled: Boolean = true,
    public val retentionDays: Int = StoragePolicyDefaults.DEFAULT_RETENTION_DAYS,
    public val maxCount: Int = StoragePolicyDefaults.DEFAULT_RETENTION_MAX_COUNT,
)

/** 存储域声明支持的用户配置能力；设置页据此处渲染开关与配额选项。 */
public data class StorageRetentionCapabilities(
    public val supportsToggle: Boolean = true,
    public val allowedRetentionDays: List<Int> = StoragePolicyDefaults.allowedRetentionDays,
    public val allowedMaxCounts: List<Int> = StoragePolicyDefaults.allowedMaxCounts,
    public val defaultPolicy: DomainStoragePolicy = DomainStoragePolicy(),
)

/** 单个存储域声明的可选筛选维度（关键词与时间范围所有存储域均支持）。 */
public data class StorageFilterCapabilities(
    /** 可多选的等级或分类标签标识（例如 `DEBUG`、`ERROR`、`HIGH`）。 */
    public val badgeOptions: List<String> = emptyList(),
    /** 可单选的状态筛选标识（使用 [StorageStateFilters] 常量）。 */
    public val stateOptions: List<String> = emptyList(),
)

/** 存储域记录的统一结构化筛选条件（docs/ARCHITECTURE.md §8）。 */
public data class StorageRecordFilter(
    public val query: String = "",
    public val startEpochMillis: Long? = null,
    public val endEpochMillis: Long? = null,
    /** 按等级或分类标签集合筛选；空集合表示不限。 */
    public val badges: Set<String> = emptySet(),
    /** 域特定的状态筛选标识（如 [StorageStateFilters.CRASH_ONLY]）；空或 null 表示不限。 */
    public val stateFilter: String? = null,
    /** 用户手动取消勾选排除的记录序号集合；仅作用于批量删除、导出与时间跨度统计。 */
    public val excludedSeqs: Set<Long> = emptySet(),
) {
    /** 存在关键词、时间范围、标签或状态任意一项筛选条件时返回 true。 */
    public val hasCriteria: Boolean
        get() =
            query.isNotBlank() ||
                startEpochMillis != null ||
                endEpochMillis != null ||
                badges.isNotEmpty() ||
                !stateFilter.isNullOrBlank()

    /** 返回将标签规范为大写并去除空白的筛选副本。 */
    public fun normalized(): StorageRecordFilter =
        copy(
            query = query.trim(),
            badges = badges.map { item -> item.trim().uppercase() }.filter { it.isNotEmpty() }.toSet(),
            stateFilter = stateFilter?.trim()?.uppercase()?.takeIf { it.isNotEmpty() },
        )
}

/** 经已注册存储域处理器格式化后的记录视图，供统一存储浏览页展示。 */
public data class StorageRecordView(
    public val seq: Long,
    public val timestampEpochMillis: Long,
    public val primaryLabel: String,
    public val secondaryLabel: String = "",
    public val badge: String = "",
    public val summary: String,
    public val detailPayload: String = "",
)

/** 结构化导出单条记录，同时携带通用展示字段与各域专属结构化属性。 */
public data class StorageExportRecord(
    public val seq: Long,
    public val timestampEpochMillis: Long,
    public val primaryLabel: String,
    public val secondaryLabel: String = "",
    public val badge: String = "",
    public val summary: String,
    public val detailPayload: String = "",
    public val attributes: Map<String, JsonElement> = emptyMap(),
)

/** 实际生效记录集的时间跨度。 */
public data class StorageTimeSpan(
    public val earliestEpochMillis: Long,
    public val latestEpochMillis: Long,
)

/** 单个已注册存储域的摘要信息。 */
public data class StorageDomainSummary(
    public val domainId: String,
    public val scope: StorageScopeKind,
    public val profileId: ProfileId? = null,
    public val recordCount: Int,
    public val capabilities: StorageRetentionCapabilities =
        StorageRetentionCapabilities(
            supportsToggle = false,
            allowedRetentionDays = emptyList(),
            allowedMaxCounts = emptyList(),
        ),
    public val filterCapabilities: StorageFilterCapabilities = StorageFilterCapabilities(),
)

/**
 * 可插拔本机存储域处理器（docs/ARCHITECTURE.md §8）。
 *
 * 各结构化数据域共用单库 `maipanel.db`，向核心注册表登记此处理器，提供统一计数、多维筛选、
 * 筛选驱动批量删除、配额裁剪、结构化导出与清空能力。
 */
public interface StorageDomainHandler {
    public val domainId: String
    public val scope: StorageScopeKind
    public val capabilities: StorageRetentionCapabilities
    public val filterCapabilities: StorageFilterCapabilities
        get() = StorageFilterCapabilities()

    public suspend fun summary(profileId: ProfileId?): StorageDomainSummary

    /** 分页检索符合筛选条件的记录（按时间降序；保留 [StorageRecordFilter.excludedSeqs] 以便列表内反选）。 */
    public suspend fun queryRecords(
        profileId: ProfileId?,
        filter: StorageRecordFilter = StorageRecordFilter(),
        limit: Int = 50,
        offset: Int = 0,
    ): List<StorageRecordView>

    /** 统计符合筛选条件的记录总数（不扣除 [StorageRecordFilter.excludedSeqs]）。 */
    public suspend fun countRecords(
        profileId: ProfileId?,
        filter: StorageRecordFilter = StorageRecordFilter(),
    ): Int

    /** 统计实际待操作记录（扣除 [StorageRecordFilter.excludedSeqs]）的最早与最晚时间戳。 */
    public suspend fun queryTimeSpan(
        profileId: ProfileId?,
        filter: StorageRecordFilter = StorageRecordFilter(),
    ): StorageTimeSpan?

    /** 删除符合筛选条件且不在 [StorageRecordFilter.excludedSeqs] 中的记录，返回实际删除条数。 */
    public suspend fun deleteMatching(
        profileId: ProfileId?,
        filter: StorageRecordFilter,
    ): Int

    public suspend fun deleteRecords(
        profileId: ProfileId?,
        seqs: Set<Long>,
    ): Int

    public suspend fun clear(profileId: ProfileId?)

    public suspend fun applyPolicy(
        profileId: ProfileId?,
        policy: DomainStoragePolicy,
    )

    /** 按时间升序返回符合筛选条件且不在 [StorageRecordFilter.excludedSeqs] 中的全部结构化导出记录。 */
    public suspend fun exportRecords(
        profileId: ProfileId?,
        filter: StorageRecordFilter = StorageRecordFilter(),
    ): List<StorageExportRecord>
}
