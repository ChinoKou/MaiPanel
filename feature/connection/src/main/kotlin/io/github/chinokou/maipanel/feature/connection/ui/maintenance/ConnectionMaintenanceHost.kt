package io.github.chinokou.maipanel.feature.connection.ui.maintenance

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.ui.secure.SecureWindow
import io.github.chinokou.maipanel.feature.connection.ui.credential.CredentialReveal

/**
 * 维护控制器的组合入口。
 *
 * 宿主在应用内容根提供它，实例编辑页与配置向导由此取得同一个稳定执行者；预览与普通测试没有安装宿主
 * 时读取到 null，页面按没有维护动作的状态渲染。
 */
public val LocalConnectionMaintenance: ProvidableCompositionLocal<ConnectionMaintenanceController?> =
    staticCompositionLocalOf { null }

/**
 * 维护宿主（docs/ARCHITECTURE.md §6.3 第 5 条、§9.2）。
 *
 * 放在应用内容根，位于页面导航之上：新令牌的安全展示层覆盖在整棵内容之上，重新握手造成的
 * `Connecting`、会话 id 变化与页面替换都不会中断展示。展示值来自维护控制器，清除只由用户确认、
 * 显式关闭或目标实例切换驱动。
 *
 * @param controller 维护控制器。
 * @param targetProfileId 当前实例 id；变化时清除上一条实例的维护结果与新令牌展示。
 * @param content 应用内容。
 */
@Composable
public fun ConnectionMaintenanceHost(
    controller: ConnectionMaintenanceController,
    targetProfileId: String?,
    content: @Composable () -> Unit,
) {
    val issuedToken: Secret? by controller.issuedToken.collectAsStateWithLifecycle()
    val state: ConnectionMaintenanceState by controller.state.collectAsStateWithLifecycle()
    LaunchedEffect(targetProfileId) {
        controller.onTargetChanged(targetProfileId)
    }
    CompositionLocalProvider(LocalConnectionMaintenance provides controller) {
        Box(modifier = Modifier.fillMaxSize()) {
            content()
            val secret: Secret = issuedToken ?: return@Box
            SecureWindow {
                CredentialReveal(
                    secret = secret,
                    profileName = state.targetName,
                    onSaved = controller::acknowledgeIssuedToken,
                    onDismiss = controller::acknowledgeIssuedToken,
                )
            }
        }
    }
}
