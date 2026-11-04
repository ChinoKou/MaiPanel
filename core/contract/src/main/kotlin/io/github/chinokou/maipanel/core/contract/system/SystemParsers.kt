package io.github.chinokou.maipanel.core.contract.system

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeParseException

/** 插件市场给出的更新状态（`incompatible_plugins[].update_status`）。 */
public enum class PluginUpdateStatus {
    /** 市场里有兼容的新版本。 */
    Available,

    /** 市场里的版本不兼容当前主程序。 */
    Unavailable,

    /** 市场里没有该插件。 */
    NotFound,

    /** 市场不可达，检查失败。 */
    CheckFailed,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

private const val UPDATE_STATUS_AVAILABLE: String = "available"
private const val UPDATE_STATUS_UNAVAILABLE: String = "unavailable"
private const val UPDATE_STATUS_NOT_FOUND: String = "not_found"
private const val UPDATE_STATUS_CHECK_FAILED: String = "check_failed"

/** 把服务端取值归一为 [PluginUpdateStatus]：忽略 ASCII 大小写，其余（含 null）为 [PluginUpdateStatus.Unknown]。 */
public fun parsePluginUpdateStatus(value: String?): PluginUpdateStatus =
    when (value?.lowercase()) {
        UPDATE_STATUS_AVAILABLE -> PluginUpdateStatus.Available
        UPDATE_STATUS_UNAVAILABLE -> PluginUpdateStatus.Unavailable
        UPDATE_STATUS_NOT_FOUND -> PluginUpdateStatus.NotFound
        UPDATE_STATUS_CHECK_FAILED -> PluginUpdateStatus.CheckFailed
        else -> PluginUpdateStatus.Unknown
    }

/** [IncompatiblePluginDto] 的更新状态。 */
public fun IncompatiblePluginDto.updateStatusKind(): PluginUpdateStatus = parsePluginUpdateStatus(updateStatus)

/**
 * 解析实例的启动时刻。
 *
 * 服务端按本地时间输出、不带时区后缀；小数秒非零时带微秒。无法解析时返回 null，界面按缺少启动时间处理。
 */
public fun SystemStatusDto.startInstant(): Instant? = parseLocalInstant(startTime)

/** 解析公告的发布时间；缺失或无法解析时返回 null。 */
public fun NewsItemDto.publishedInstant(): Instant? = parseLocalInstant(publishedAt)

/** 服务端的时间字符串是本地时间、不带时区后缀；解析失败返回 null，不抛出。 */
private fun parseLocalInstant(text: String): Instant? =
    try {
        LocalDateTime.parse(text).atZone(ZoneId.systemDefault()).toInstant()
    } catch (_: DateTimeParseException) {
        null
    }
