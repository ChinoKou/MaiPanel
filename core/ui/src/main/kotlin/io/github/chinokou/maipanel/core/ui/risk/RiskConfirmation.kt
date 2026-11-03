package io.github.chinokou.maipanel.core.ui.risk

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import io.github.chinokou.maipanel.core.common.platform.UnlockGate
import io.github.chinokou.maipanel.core.designsystem.component.MaiConfirmPanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.safe.MaiRiskLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 应用锁的解锁入口；由应用外壳提供（docs/ARCHITECTURE.md §9.2 第 3 条）。
 *
 * 没有提供者属于装配缺陷，读取默认值时抛出 `IllegalStateException`。
 */
public val LocalUnlockGate: ProvidableCompositionLocal<UnlockGate> =
    staticCompositionLocalOf {
        throw IllegalStateException("应用外壳必须提供 UnlockGate（docs/ARCHITECTURE.md §9.2 第 3 条）")
    }

/**
 * 风险确认流程（docs/ARCHITECTURE.md §11.7）。
 *
 * `ReadOnly` 与 `Reversible` 直接执行；`Irreversible` 显示确认面板；`Destructive` 先解锁，
 * 解锁成功后才显示要求输入确认文字的面板。
 */
public class RiskConfirmation internal constructor(
    private val unlockGate: UnlockGate,
    private val scope: CoroutineScope,
) {
    private var pending: PendingConfirmation? by mutableStateOf(null)

    /** 按风险等级要求确认；确认后执行 [onConfirmed]。 */
    public fun request(
        action: RiskAction,
        onConfirmed: () -> Unit,
    ) {
        when (action.level) {
            MaiRiskLevel.ReadOnly, MaiRiskLevel.Reversible -> {
                onConfirmed()
            }

            MaiRiskLevel.Irreversible -> {
                pending = PendingConfirmation(action = action, onConfirmed = onConfirmed)
            }

            MaiRiskLevel.Destructive -> {
                scope.launch {
                    if (unlockGate.unlock()) {
                        pending = PendingConfirmation(action = action, onConfirmed = onConfirmed)
                    }
                }
            }
        }
    }

    /** 显示当前待确认的操作；由页面放在组合中。 */
    @Composable
    public fun Host() {
        val confirmation: PendingConfirmation = pending ?: return
        MaiConfirmPanel(
            riskLevel = confirmation.action.level,
            title = confirmation.action.title,
            summary = confirmation.action.summary,
            confirmLabel = confirmation.action.confirmLabel,
            onConfirm = {
                pending = null
                confirmation.onConfirmed()
            },
            onDismiss = { pending = null },
        )
    }

    private data class PendingConfirmation(
        val action: RiskAction,
        val onConfirmed: () -> Unit,
    )
}

/** 取得当前组合的确认流程；页面把它交给事件处理并调用 [RiskConfirmation.Host]。 */
@Composable
public fun rememberRiskConfirmation(): RiskConfirmation {
    val unlockGate: UnlockGate = LocalUnlockGate.current
    val scope: CoroutineScope = rememberCoroutineScope()
    return remember(unlockGate, scope) { RiskConfirmation(unlockGate = unlockGate, scope = scope) }
}

/** 预览用解锁入口：预览环境没有外壳，提供固定结果的实现避免读取默认值时抛出。 */
private object PreviewUnlockGate : UnlockGate {
    override suspend fun unlock(): Boolean = true
}

@MaiPreviews
@Composable
private fun RiskConfirmationPreview() {
    CompositionLocalProvider(LocalUnlockGate provides PreviewUnlockGate) {
        MaiPreviewSurface {
            val confirmation: RiskConfirmation = rememberRiskConfirmation()
            val action: RiskAction =
                remember {
                    RiskAction(
                        level = MaiRiskLevel.Irreversible,
                        title = "删除记录",
                        summary = "删除后无法撤销。",
                        confirmLabel = "删除",
                    )
                }
            val onConfirmed: () -> Unit = remember { { } }
            SideEffect { confirmation.request(action = action, onConfirmed = onConfirmed) }
            confirmation.Host()
        }
    }
}
