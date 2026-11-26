package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

/**
 * 编辑域切换守卫（docs/ARCHITECTURE.md §11.8）。
 *
 * 统一“有未保存修改时先确认再丢弃”的判定，并负责提交期间的切换排队：
 * 1. 没有草稿时立即执行；
 * 2. 有草稿时记录待执行动作，等用户确认后执行一次；
 * 3. 提交进行中时把动作排队，提交结束后按顺序执行；
 * 4. 确认与取消是唯一入口。
 */
internal class ScopeSwitchGuard {
    private var pendingAction: (() -> Unit)? = null
    private var queuedAction: (() -> Unit)? = null

    /** 是否有动作在等待用户确认。 */
    val awaitingConfirmation: Boolean
        get() = pendingAction != null

    /** 记录一次切换请求；[blocked] 表示当前有提交在进行。 */
    fun request(
        dirty: Boolean,
        blocked: Boolean,
        action: () -> Unit,
    ) {
        if (blocked) {
            queuedAction = action
            return
        }
        if (!dirty) {
            action()
            return
        }
        pendingAction = action
    }

    /** 确认放弃修改并执行待执行动作；没有待执行动作时返回 false。 */
    fun confirm(): Boolean {
        val action: (() -> Unit) = pendingAction ?: return false
        pendingAction = null
        action()
        return true
    }

    /** 取消本次操作，保留修改。 */
    fun cancel() {
        pendingAction = null
    }

    /** 提交结束：取出排队的切换动作；没有时返回 null。 */
    fun onSubmitFinished(): (() -> Unit)? {
        val action: (() -> Unit)? = queuedAction
        queuedAction = null
        return action
    }

    /** 清空全部待执行动作。 */
    fun clear() {
        pendingAction = null
        queuedAction = null
    }
}
