package io.github.chinokou.maipanel.core.data.history

import io.github.chinokou.maipanel.core.data.preferences.LogsPreferenceDefaults
import kotlinx.serialization.Serializable

/**
 * 持久化到本地分片的日志条目（docs/ARCHITECTURE.md §8）。
 *
 * 由日志采集与仓库写入并供历史查询、离线回顾与导出使用；与网络层 DTO 隔离。
 */
@Serializable
public data class StoredLogEntry(
    public val id: String,
    public val timestamp: String,
    public val level: String,
    public val module: String,
    public val message: String,
    public val moduleColor: String? = null,
    public val moduleBackgroundColor: String? = null,
    public val moduleBold: Boolean? = null,
    public val moduleDisplayName: String? = null,
    public val fromSnapshot: Boolean = false,
    public val recordedAtEpochMillis: Long = 0L,
)

/**
 * 本地日志历史的自动保留与清理策略（docs/ARCHITECTURE.md §8）。
 *
 * @param retentionDays 保留最近多少天的日志分片。
 * @param maxCount 单实例档案最多保留的日志总条数。
 */
public data class LogRetentionPolicy(
    public val retentionDays: Int = LogsPreferenceDefaults.DEFAULT_RETENTION_DAYS,
    public val maxCount: Int = LogsPreferenceDefaults.DEFAULT_RETENTION_MAX_COUNT,
)
