package io.github.chinokou.maipanel.platform.background

import android.content.Intent
import io.github.chinokou.maipanel.core.common.platform.ApplicationNotificationTarget

/** 点击系统通知栏条目回到主界面时携带的跳转载荷。 */
internal data class NotificationTapAction(
    val alertId: String? = null,
    val appTarget: ApplicationNotificationTarget? = null,
    val systemRoute: String? = null,
)

internal object NotificationNavigation {
    private const val ALERT_ID = "maipanel.notification.alert_id"
    private const val APP = "maipanel.notification.app"
    private const val PROFILE = "maipanel.notification.profile"
    private const val APP_ARGS_KEYS = "maipanel.notification.app_args_keys"
    private const val APP_ARGS_VALUES = "maipanel.notification.app_args_values"
    private const val SYSTEM_ROUTE = "maipanel.notification.system_route"

    fun write(
        intent: Intent,
        alertId: String,
        target: ApplicationNotificationTarget?,
        systemRoute: String?,
    ) {
        intent.putExtra(ALERT_ID, alertId)
        if (target != null) {
            intent.putExtra(APP, target.appId)
            intent.putExtra(PROFILE, target.profileId)
            if (target.args.isNotEmpty()) {
                val entries: List<Map.Entry<String, String>> = target.args.entries.toList()
                intent.putStringArrayListExtra(APP_ARGS_KEYS, ArrayList(entries.map { it.key }))
                intent.putStringArrayListExtra(APP_ARGS_VALUES, ArrayList(entries.map { it.value }))
            }
        }
        if (!systemRoute.isNullOrBlank()) {
            intent.putExtra(SYSTEM_ROUTE, systemRoute)
        }
    }

    fun read(intent: Intent?): NotificationTapAction? {
        if (intent == null) return null
        val alertId: String? = intent.getStringExtra(ALERT_ID)?.takeIf(String::isNotBlank)
        val app: String? = intent.getStringExtra(APP)?.takeIf(String::isNotBlank)
        val profile: String? = intent.getStringExtra(PROFILE)?.takeIf(String::isNotBlank)
        val systemRoute: String? = intent.getStringExtra(SYSTEM_ROUTE)?.takeIf(String::isNotBlank)
        val keys: List<String> = intent.getStringArrayListExtra(APP_ARGS_KEYS).orEmpty()
        val values: List<String> = intent.getStringArrayListExtra(APP_ARGS_VALUES).orEmpty()
        val args: Map<String, String> =
            if (keys.isNotEmpty() && keys.size == values.size) {
                keys.zip(values).toMap()
            } else {
                emptyMap()
            }
        val appTarget: ApplicationNotificationTarget? =
            if (app != null && profile != null) ApplicationNotificationTarget(app, profile, args) else null
        if (alertId == null && appTarget == null && systemRoute == null) {
            return null
        }
        return NotificationTapAction(
            alertId = alertId,
            appTarget = appTarget,
            systemRoute = systemRoute,
        )
    }

    fun clear(intent: Intent?) {
        intent?.removeExtra(ALERT_ID)
        intent?.removeExtra(APP)
        intent?.removeExtra(PROFILE)
        intent?.removeExtra(APP_ARGS_KEYS)
        intent?.removeExtra(APP_ARGS_VALUES)
        intent?.removeExtra(SYSTEM_ROUTE)
    }
}
