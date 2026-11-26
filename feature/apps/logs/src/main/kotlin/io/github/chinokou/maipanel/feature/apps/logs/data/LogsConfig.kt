package io.github.chinokou.maipanel.feature.apps.logs.data

import io.github.chinokou.maipanel.core.common.platform.CoreAlertChannels
import io.github.chinokou.maipanel.core.data.apps.logs.AppLogWrapMode
import io.github.chinokou.maipanel.core.data.apps.logs.AppLogsConfig
import io.github.chinokou.maipanel.core.data.apps.logs.AppLogsPreferenceDefaults
import io.github.chinokou.maipanel.core.data.database.StorageDomainIds

/** 实时日志模块的稳定标识常量（docs/ARCHITECTURE.md §8、§10.2）。 */
public object LogsConstants {
    public const val APP_ID: String = "logs"
    public const val STORAGE_DOMAIN_ID: String = StorageDomainIds.APP_LOGS
    public const val BACKGROUND_SUBSCRIPTION_ID: String = StorageDomainIds.APP_LOGS
    public const val ALERT_CHANNEL_ID: String = CoreAlertChannels.LOGS_ERROR
}

/** 实时日志正文排版与折行策略，与 `core:data` 的 [AppLogWrapMode] 同源。 */
public typealias LogWrapMode = AppLogWrapMode

/** 实时日志默认值与合法选项，与 `core:data` 的 [AppLogsPreferenceDefaults] 同源。 */
public typealias LogsPreferenceDefaults = AppLogsPreferenceDefaults

/** 持久化在 `app_logs_config` 强类型列中的实时日志配置，与 `core:data` 的 [AppLogsConfig] 同源。 */
public typealias LogsConfig = AppLogsConfig
