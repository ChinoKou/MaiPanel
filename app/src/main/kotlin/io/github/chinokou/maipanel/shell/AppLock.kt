package io.github.chinokou.maipanel.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.common.platform.UnlockGate
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import kotlinx.coroutines.launch

/**
 * 锁定页（docs/ARCHITECTURE.md §9.2 第 3 条、§10.1）。
 *
 * 显示应用图标、说明与解锁按钮；点击解锁时读取 `LocalUnlockGate` 并调用 `unlock()`，解锁成功由
 * 解锁实现写回 `AppLockState`。设备没有可用的锁屏或生物识别时说明原因并提供"关闭应用锁"；偏好读取
 * 失败时显示可重试的启动错误。
 *
 * @param availability 设备解锁能力。
 * @param startupFailed 偏好读取失败。
 * @param onRetryStartup 重试读取偏好。
 * @param onDisableLock 关闭应用锁。
 * @param modifier 修饰符。
 */
@Composable
internal fun AppLock(
    availability: LockAvailability,
    startupFailed: Boolean,
    onRetryStartup: () -> Unit,
    onDisableLock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unlockGate: UnlockGate = LocalUnlockGate.current
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaiColor.background,
        contentColor = MaiColor.content,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(MaiSpacing.page),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = null,
                tint = MaiColor.content,
                modifier = Modifier.size(APP_ICON_SIZE),
            )
            Spacer(modifier = Modifier.height(MaiSpacing.page))
            MaiText(text = stringResource(R.string.shell_lock_title), role = MaiTextRole.Title)
            Spacer(modifier = Modifier.height(MaiSpacing.field))
            when {
                startupFailed -> StartupFailureContent(onRetryStartup = onRetryStartup)
                availability == LockAvailability.NoCredential -> NoCredentialContent(onDisableLock = onDisableLock)
                else -> UnlockContent(unlockGate = unlockGate)
            }
        }
    }
}

@Composable
private fun UnlockContent(unlockGate: UnlockGate) {
    val scope = rememberCoroutineScope()
    var unlocking: Boolean by remember { mutableStateOf(false) }
    var failed: Boolean by rememberSaveable { mutableStateOf(false) }
    MaiText(
        text = stringResource(R.string.shell_lock_message),
        role = MaiTextRole.Body,
        tone = MaiTextTone.Secondary,
    )
    Spacer(modifier = Modifier.height(MaiSpacing.field))
    MaiButton(
        text = stringResource(R.string.shell_lock_unlock),
        onClick = {
            scope.launch {
                unlocking = true
                failed = !unlockGate.unlock()
                unlocking = false
            }
        },
        loading = unlocking,
    )
    if (failed) {
        Spacer(modifier = Modifier.height(MaiSpacing.inline))
        MaiText(
            text = stringResource(R.string.shell_lock_unlock_failed),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Danger,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
private fun NoCredentialContent(onDisableLock: () -> Unit) {
    MaiText(text = stringResource(R.string.shell_lock_no_credential_title), role = MaiTextRole.Subtitle)
    Spacer(modifier = Modifier.height(MaiSpacing.inline))
    MaiText(
        text = stringResource(R.string.shell_lock_no_credential_message),
        role = MaiTextRole.Body,
        tone = MaiTextTone.Secondary,
    )
    Spacer(modifier = Modifier.height(MaiSpacing.field))
    MaiButton(text = stringResource(R.string.shell_lock_disable), onClick = onDisableLock)
}

@Composable
private fun StartupFailureContent(onRetryStartup: () -> Unit) {
    MaiText(
        text = stringResource(R.string.shell_lock_startup_error),
        role = MaiTextRole.Body,
        tone = MaiTextTone.Danger,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
    Spacer(modifier = Modifier.height(MaiSpacing.field))
    MaiButton(text = stringResource(R.string.shell_lock_retry), onClick = onRetryStartup)
}

private val APP_ICON_SIZE = 72.dp
