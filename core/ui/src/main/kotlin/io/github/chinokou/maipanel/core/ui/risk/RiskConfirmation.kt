package io.github.chinokou.maipanel.core.ui.risk

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.chinokou.maipanel.core.designsystem.component.MaiConfirmPanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.safe.MaiRiskLevel

/**
 * 风险确认流程（docs/ARCHITECTURE.md §11.7）。
 *
 * `ReadOnly` 与 `Reversible` 直接执行；`Irreversible` 显示确认面板；`Destructive` 直接显示
 * 要求输入确认文字的面板。
 */
public class RiskConfirmation internal constructor() {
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

            MaiRiskLevel.Irreversible, MaiRiskLevel.Destructive -> {
                pending = PendingConfirmation(action = action, onConfirmed = onConfirmed)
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
public fun rememberRiskConfirmation(): RiskConfirmation = remember { RiskConfirmation() }

@MaiPreviews
@Composable
private fun RiskConfirmationPreview() {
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
