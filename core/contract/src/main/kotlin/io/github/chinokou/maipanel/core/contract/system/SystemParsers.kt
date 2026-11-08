package io.github.chinokou.maipanel.core.contract.system

import io.github.chinokou.maipanel.core.contract.parseServerLocalDateTime
import java.time.LocalDateTime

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
 * 返回服务端本地日期时间，不换算到手机时区。
 */
public fun SystemStatusDto.startLocalDateTime(): LocalDateTime? = parseServerLocalDateTime(startTime)

/** 解析公告的发布时间；缺失或无法解析时返回 null，保留服务端本地日期时间。 */
public fun NewsItemDto.publishedLocalDateTime(): LocalDateTime? = parseServerLocalDateTime(publishedAt)

/** 账号档案的首次发现时刻；缺失或无法解析时返回 null。 */
public fun BotAccountDto.firstSeenLocalDateTime(): LocalDateTime? = parseServerLocalDateTime(firstSeenAt)

/** 账号档案的最近活动时刻；缺失或无法解析时返回 null。 */
public fun BotAccountDto.lastSeenLocalDateTime(): LocalDateTime? = parseServerLocalDateTime(lastSeenAt)

/** 账号档案的停用时刻；未停用时返回 null。 */
public fun BotAccountDto.disabledLocalDateTime(): LocalDateTime? = disabledAt?.let(::parseServerLocalDateTime)
