package io.github.chinokou.maipanel.core.ui.platform

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.platform.BackgroundKeepAliveController
import io.github.chinokou.maipanel.core.common.platform.BackgroundReadinessStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 当前组合的后台保活与系统就绪检查控制器（docs/ARCHITECTURE.md §5.1、§11.5）。
 *
 * 由应用外壳提供，设置页与日志等使用后台连接能力的页面共用它检查权限并打开系统引导页。
 */
public val LocalBackgroundKeepAliveController: ProvidableCompositionLocal<BackgroundKeepAliveController> =
    staticCompositionLocalOf {
        throw IllegalStateException("应用外壳必须提供 BackgroundKeepAliveController")
    }

/** 预览环境使用的后台保活控制器占位实现。 */
public class PreviewBackgroundKeepAliveController(
    status: BackgroundReadinessStatus =
        BackgroundReadinessStatus(
            notificationPermissionGranted = true,
            ignoringBatteryOptimizations = false,
            backgroundRestricted = false,
        ),
) : BackgroundKeepAliveController {
    private val mutableReadiness: MutableStateFlow<BackgroundReadinessStatus> = MutableStateFlow(status)
    private val mutableRunning: MutableStateFlow<Boolean> = MutableStateFlow(false)

    override val readiness: StateFlow<BackgroundReadinessStatus> = mutableReadiness
    override val foregroundServiceRunning: StateFlow<Boolean> = mutableRunning

    override fun refreshReadiness(): Unit = Unit

    override fun requestNotificationPermission(): Unit = Unit

    override fun openNotificationSettings(): Unit = Unit

    override fun requestIgnoreBatteryOptimizations(): Unit = Unit

    override fun openAppBatterySettings(): Unit = Unit

    override fun setKeepAliveActive(
        active: Boolean,
        instanceName: String?,
    ) {
        mutableRunning.value = active
    }
}

/**
 * 后台系统权限与省电白名单检查清单（docs/ARCHITECTURE.md §11.5）。
 *
 * 采用单层下沉清单块承接通知权限、忽略电池优化与后台运行未受限三项检查：已就绪项压缩为单行状态，
 * 未就绪项展开简明引导与紧凑操作按钮，避免在设置卡片内二次嵌套外框卡片。
 */
@Composable
public fun BackgroundReadinessChecklist(
    status: BackgroundReadinessStatus,
    controller: BackgroundKeepAliveController,
    modifier: Modifier = Modifier,
    onRefresh: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(MaiShape.field)
                    .background(MaiColor.surfaceSunken.copy(alpha = 0.38f))
                    .border(
                        width = 1.dp,
                        color = MaiColor.border.copy(alpha = 0.28f),
                        shape = MaiShape.field,
                    ),
        ) {
            ReadinessChecklistRow(
                title = stringResource(R.string.mai_keepalive_notification_title),
                description = stringResource(R.string.mai_keepalive_notification_desc),
                ready = status.notificationPermissionGranted,
                primaryActionLabel = stringResource(R.string.mai_keepalive_action_grant_notification),
                onPrimaryAction = { controller.requestNotificationPermission() },
                secondaryActionLabel = stringResource(R.string.mai_keepalive_action_open_notification_settings),
                onSecondaryAction = { controller.openNotificationSettings() },
            )
            MaiDivider(horizontalInset = MaiSpacing.listItem)
            ReadinessChecklistRow(
                title = stringResource(R.string.mai_keepalive_battery_title),
                description = stringResource(R.string.mai_keepalive_battery_desc),
                ready = status.ignoringBatteryOptimizations,
                primaryActionLabel = stringResource(R.string.mai_keepalive_action_ignore_battery),
                onPrimaryAction = { controller.requestIgnoreBatteryOptimizations() },
                secondaryActionLabel = null,
                onSecondaryAction = null,
            )
            MaiDivider(horizontalInset = MaiSpacing.listItem)
            ReadinessChecklistRow(
                title = stringResource(R.string.mai_keepalive_bg_unrestricted_title),
                description = stringResource(R.string.mai_keepalive_bg_unrestricted_desc),
                ready = !status.backgroundRestricted,
                primaryActionLabel = stringResource(R.string.mai_keepalive_action_open_app_battery),
                onPrimaryAction = { controller.openAppBatterySettings() },
                secondaryActionLabel = null,
                onSecondaryAction = null,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            MaiText(
                text = stringResource(R.string.mai_keepalive_service_hint),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                modifier = Modifier.weight(1f),
            )
            if (onRefresh != null) {
                MaiButton(
                    text = stringResource(R.string.mai_keepalive_action_refresh),
                    onClick = onRefresh,
                    style = MaiButtonStyle.Text,
                    size = MaiButtonSize.Small,
                )
            }
        }
    }
}

@Composable
private fun ReadinessChecklistRow(
    title: String,
    description: String,
    ready: Boolean,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit,
    secondaryActionLabel: String?,
    onSecondaryAction: (() -> Unit)?,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = MaiSpacing.listItem, vertical = MaiSpacing.inline),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            MaiIcon(
                ref = if (ready) MaiIcons.Status.success else MaiIcons.Status.warning,
                contentDescription = null,
                tint = if (ready) MaiColor.successText else MaiColor.warningText,
                modifier = Modifier.size(16.dp),
            )
            MaiText(
                text = title,
                role = MaiTextRole.Body,
                modifier = Modifier.weight(1f),
            )
            if (ready) {
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    MaiButton(
                        text = secondaryActionLabel,
                        onClick = onSecondaryAction,
                        style = MaiButtonStyle.Text,
                        size = MaiButtonSize.Small,
                    )
                } else {
                    MaiText(
                        text = stringResource(R.string.mai_keepalive_status_ready),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.SuccessText,
                    )
                }
            } else {
                MaiButton(
                    text = primaryActionLabel,
                    onClick = onPrimaryAction,
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                )
            }
        }
        if (!ready) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                MaiText(
                    text = description,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    modifier = Modifier.weight(1f),
                )
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    MaiButton(
                        text = secondaryActionLabel,
                        onClick = onSecondaryAction,
                        style = MaiButtonStyle.Text,
                        size = MaiButtonSize.Small,
                    )
                }
            }
        }
    }
}
