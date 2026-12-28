package io.github.chinokou.maipanel.core.common.platform

import kotlinx.coroutines.flow.Flow

/** 实时提醒或系统通知的严重等级（docs/ARCHITECTURE.md §12）。 */
public enum class AlertImportance {
    /** 低优先级提示，不主动弹出应用内轻提示横幅。 */
    Low,

    /** 常规业务提醒或错误告警。 */
    Default,

    /** 高优先级提醒或紧急消息。 */
    High,
}

/** 核心预置通知渠道标识；功能模块可自行定义新渠道并向核心层登记展示元数据。 */
public object CoreAlertChannels {
    /** 面板本地崩溃与异常退出报告。 */
    public const val SYSTEM_CRASH: String = "system_crash"

    /** 日志模块严重错误提醒。 */
    public const val LOGS_ERROR: String = "logs_error"

    /** 麦麦聊天消息推送（预留扩展）。 */
    public const val CHAT_MESSAGE: String = "chat_message"

    /** 后台长连接保活常驻通知。 */
    public const val REALTIME_KEEPALIVE: String = "realtime_keepalive"

    /** 开发者工具诊断测试通知。 */
    public const val DEV_TEST: String = "dev_test"
}

/** 系统级通知跳转路由常量；宿主把对应标识解析为设置或面板日志页目标。 */
public object SystemNotificationRoutes {
    public const val PANEL_LOGS: String = "panel_logs"
    public const val STORAGE: String = "storage"
    public const val REALTIME_SETTINGS: String = "realtime_settings"
}

/**
 * 一条通过统一提醒通道派发的事件（docs/ARCHITECTURE.md §5.1、§12）。
 *
 * 应用处于前台时写入通知中心并按设置触发应用内顶部轻提示条，处于后台时同时发送系统状态栏通知。
 *
 * @param id 稳定去重与更新标识。
 * @param channelId 所属通知渠道标识，建议优先使用功能模块登记的常量。
 * @param title 提醒标题。
 * @param body 提醒摘要正文。
 * @param timestampEpochMillis 事件时间戳（毫秒）。
 * @param sourceModuleId 产生此通知的模块标识，系统通知为空串或 `"system"`。
 * @param profileId 关联实例档案标识，设备级通知为空串。
 * @param importance 提醒重要程度。
 * @param target 点击通知跳转到具体应用时携带的目标。
 * @param systemRoute 点击通知跳转到系统页面时使用的路由标识（如 [SystemNotificationRoutes.PANEL_LOGS]）。
 * @param details 供通知详情展开与复制的完整附加信息（如报错原文或 stackTrace）。
 */
public data class RealtimeAlert(
    public val id: String,
    public val channelId: String,
    public val title: String,
    public val body: String,
    public val timestampEpochMillis: Long,
    public val sourceModuleId: String = "",
    public val profileId: String = "",
    public val importance: AlertImportance = AlertImportance.Default,
    public val target: ApplicationNotificationTarget? = null,
    public val systemRoute: String? = null,
    public val details: String = "",
) {
    init {
        require(id.isNotBlank()) { "通知标识不能为空" }
        require(channelId.isNotBlank()) { "通知渠道标识不能为空" }
    }
}

public data class ApplicationNotificationTarget(
    public val appId: String,
    public val profileId: String,
    public val args: Map<String, String> = emptyMap(),
) {
    init {
        require(appId.isNotBlank() && profileId.isNotBlank()) { "通知跳转目标的应用与实例标识均不能为空" }
    }
}

/** 应用处于前台时供根容器叠加轻提示横幅消费的事件载荷。 */
public data class InAppAlertBannerEvent(
    public val id: String,
    public val channelId: String,
    public val title: String,
    public val body: String,
    public val timestampEpochMillis: Long,
    public val importance: AlertImportance,
    public val target: ApplicationNotificationTarget? = null,
    public val systemRoute: String? = null,
    public val actionLabel: String? = null,
)

/** 前台应用内轻提示横幅事件总线，由宿主派发并由根容器订阅渲染。 */
public interface InAppAlertBus {
    public val events: Flow<InAppAlertBannerEvent>

    /** 仅在前台弹出瞬时轻提示气泡，不写入本地通知中心收件箱。 */
    public fun emitTransient(event: InAppAlertBannerEvent) {}
}

/** 实时提醒统一发送接口；各业务模块通过它发送通知，宿主按前后台状态与开关路由。 */
public interface RealtimeAlertNotifier {
    /** 发送或更新一条通知事件；对应渠道关闭时忽略。 */
    public fun notify(alert: RealtimeAlert)

    /** 清除指定渠道下尚未消除的系统状态栏通知。 */
    public fun clearChannel(channelId: String)
}
