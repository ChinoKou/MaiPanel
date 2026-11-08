package io.github.chinokou.maipanel.feature.connection.ui.maintenance

import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.data.profile.ProfileStore
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.session.MaintenanceOutcome
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.session.SessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 实例编辑页提供的服务器维护动作（docs/ARCHITECTURE.md §6.3 第 5 条）。 */
public enum class MaintenanceAction {
    /** 用用户输入的新值更新服务器令牌（`auth/update`）。 */
    UpdateServerToken,

    /** 接收服务器生成的令牌（`auth/regenerate`）。 */
    RegenerateServerToken,

    /** 重置首次配置，回到配置向导（`setup/reset`，`reset_password=false`）。 */
    ResetSetup,
}

/** 一次维护动作的结果。服务器结果、本机保存与握手分别表达。 */
public sealed interface MaintenanceFeedback {
    /**
     * 服务器请求完成。
     *
     * @param action 动作。
     * @param localSaveFailed 新凭证没有写入本机存储，服务器侧已经生效。
     * @param reconnectFailed 随后的握手没有回到 `Ready`。
     */
    public data class Succeeded(
        val action: MaintenanceAction,
        val localSaveFailed: Boolean,
        val reconnectFailed: Boolean,
    ) : MaintenanceFeedback

    /** 服务器请求失败。 */
    public data class Failed(
        val action: MaintenanceAction,
        val error: ApiError,
    ) : MaintenanceFeedback

    /** 排队期间实例被切换：没有向任何实例发送请求。 */
    public data object TargetChanged : MaintenanceFeedback
}

/**
 * 维护宿主的状态（docs/ARCHITECTURE.md §6.3、§9.2）。
 *
 * @param targetProfileId 动作发起时绑定的实例 id。
 * @param targetName 该实例的显示名称，用于安全展示层的目标说明。
 * @param action 正在执行或最近一次执行的动作。
 * @param submitting 是否有动作正在执行。
 * @param feedback 最近一次动作的结果。
 * @param pendingLocalSave 服务器已生效的新凭证仍待写入本机存储。
 * @param wizardCompleted 配置向导已完成，等待回到来源实例的编辑页。
 */
public data class ConnectionMaintenanceState(
    public val targetProfileId: String? = null,
    public val targetName: String? = null,
    public val action: MaintenanceAction? = null,
    public val submitting: Boolean = false,
    public val feedback: MaintenanceFeedback? = null,
    public val pendingLocalSave: Boolean = false,
    public val wizardCompleted: Boolean = false,
)

/**
 * 服务器维护的稳定执行者（docs/ARCHITECTURE.md §6.3 第 5 条、§9.2）。
 *
 * 服务器写入与随后的本机保存由一个独立于页面 ViewModel 的作用域完成：实例编辑页或配置向导被离开、
 * 会话 id 改变时，已经发出的请求仍会完成，结果留在 [state] 与 [issuedToken] 中供后续页面显示。页面只
 * 订阅状态并按自己的生命周期释放。
 *
 * 新令牌经 [issuedToken] 单独发布，由安全展示层读取；展示清除只由用户确认、显式关闭或目标实例切换
 * 驱动。
 *
 * 动作在发起时绑定实例 id，`SessionController` 在取得会话互斥量后再次核对；排队期间实例被切换时以
 * [MaintenanceFeedback.TargetChanged] 结束，不向另一个实例发送请求。
 */
public class ConnectionMaintenanceController(
    private val sessionController: SessionController,
    private val profileStore: ProfileStore,
    private val scope: CoroutineScope,
    private val logger: Logger,
) {
    private val mutex: Mutex = Mutex()

    private val mutableState: MutableStateFlow<ConnectionMaintenanceState> = MutableStateFlow(ConnectionMaintenanceState())

    /** 维护状态。 */
    public val state: StateFlow<ConnectionMaintenanceState> = mutableState.asStateFlow()

    /**
     * 待安全展示的新令牌（docs/ARCHITECTURE.md §9.2）。
     *
     * 服务器重新生成令牌后非空；结果跨过 `Connecting` 与会话 id 的变化，界面用独立的安全展示层读取它。
     */
    public val issuedToken: StateFlow<Secret?> = sessionController.issuedCredential

    /** 更新服务器令牌；新值由用户输入。 */
    public suspend fun updateServerToken(
        target: ProfileId,
        token: Secret,
    ): MaintenanceOutcome<Unit> =
        execute(target = target, action = MaintenanceAction.UpdateServerToken) {
            sessionController.changeToken(target, token)
        }

    /** 接收服务器重新生成的令牌。 */
    public suspend fun regenerateServerToken(target: ProfileId): MaintenanceOutcome<Secret> =
        execute(target = target, action = MaintenanceAction.RegenerateServerToken) {
            sessionController.regenerateToken(target)
        }

    /** 重置首次配置；服务端保留当前令牌（`reset_password=false`）。 */
    public suspend fun resetSetupWizard(target: ProfileId): MaintenanceOutcome<Unit> =
        execute(target = target, action = MaintenanceAction.ResetSetup) {
            sessionController.resetSetup(targetProfileId = target, resetToken = false)
        }

    /**
     * 配置向导完成时调用 `setup/complete`。
     *
     * 请求由稳定作用域完成；成功后记录来源实例，外壳据此把编辑页恢复出来显示结果。
     */
    public suspend fun completeSetupWizard(): ApiResult<Unit> {
        val target: ProfileId = currentProfileId() ?: return ApiResult.Failure(noCurrentProfileError())
        return stable {
            val result: ApiResult<Unit> = sessionController.completeSetup()
            if (result is ApiResult.Success) {
                mutableState.update { current ->
                    current.copy(
                        targetProfileId = target.value,
                        targetName = null,
                        action = MaintenanceAction.ResetSetup,
                        submitting = false,
                        feedback =
                            MaintenanceFeedback.Succeeded(
                                action = MaintenanceAction.ResetSetup,
                                localSaveFailed = false,
                                reconnectFailed = sessionController.state.value !is SessionState.Ready,
                            ),
                        pendingLocalSave = false,
                        wizardCompleted = true,
                    )
                }
            }
            result
        }
    }

    /** 只重试本机凭证写入，不发送服务器令牌变更请求。 */
    public suspend fun retryLocalSave(): ApiResult<Unit> {
        val targetId: String = mutableState.value.targetProfileId ?: return ApiResult.Failure(noTargetError())
        val result: ApiResult<Unit> = stable { sessionController.saveCachedCredential(ProfileId(targetId)) }
        if (result is ApiResult.Success) {
            mutableState.update { current -> current.copy(pendingLocalSave = false) }
        }
        return result
    }

    /** 只执行握手，不重复发送服务器令牌变更请求。 */
    public suspend fun reconnect() {
        val targetId: String = mutableState.value.targetProfileId ?: return
        if (currentProfileId()?.value != targetId) {
            mutableState.update { current -> current.copy(feedback = MaintenanceFeedback.TargetChanged) }
            return
        }
        stable { sessionController.retry() }
        val state: SessionState = sessionController.state.value
        val action: MaintenanceAction = mutableState.value.action ?: MaintenanceAction.UpdateServerToken
        mutableState.update { current ->
            current.copy(
                feedback =
                    MaintenanceFeedback.Succeeded(
                        action = action,
                        localSaveFailed = current.pendingLocalSave,
                        reconnectFailed = state !is SessionState.Ready,
                    ),
            )
        }
    }

    /** 用户关闭维护结果提示。 */
    public fun dismiss() {
        mutableState.update { current -> current.copy(feedback = null) }
    }

    /** 用户确认已经保存新令牌：清除安全展示值。 */
    public fun acknowledgeIssuedToken() {
        sessionController.clearIssuedCredential()
    }

    /** 编辑页被移除或用户放弃时清除维护结果；新令牌展示保留到用户确认或目标切换。 */
    public fun clearFeedback() {
        mutableState.update { current ->
            current.copy(feedback = null, action = null, submitting = false, targetProfileId = null, targetName = null)
        }
    }

    /** 外壳把编辑页恢复出来之后调用，清除"向导已完成"标记。 */
    public fun consumeWizardReturn() {
        mutableState.update { current -> current.copy(wizardCompleted = false) }
    }

    /** 目标实例切换时清除上一条目的维护结果与新令牌展示（docs/ARCHITECTURE.md §9.2）。 */
    public fun onTargetChanged(profileId: String?) {
        val target: String? = mutableState.value.targetProfileId
        if (target == null || target == profileId) {
            return
        }
        mutableState.update { current -> current.copy(feedback = null, action = null, targetProfileId = null, pendingLocalSave = false) }
        sessionController.clearIssuedCredential()
    }

    private suspend fun <T> execute(
        target: ProfileId,
        action: MaintenanceAction,
        block: suspend () -> MaintenanceOutcome<T>,
    ): MaintenanceOutcome<T> =
        mutex.withLock {
            val name: String? =
                profileStore.profiles
                    .first()
                    .firstOrNull { profile -> profile.id == target }
                    ?.displayName
            mutableState.update { current ->
                current.copy(
                    targetProfileId = target.value,
                    targetName = name,
                    action = action,
                    submitting = true,
                    feedback = null,
                    pendingLocalSave = false,
                )
            }
            val outcome: MaintenanceOutcome<T> = stable { block() }
            mutableState.update { current ->
                when (outcome) {
                    is MaintenanceOutcome.Completed -> {
                        current.copy(
                            submitting = false,
                            pendingLocalSave = outcome.localSaveFailed,
                            feedback =
                                MaintenanceFeedback.Succeeded(
                                    action = action,
                                    localSaveFailed = outcome.localSaveFailed,
                                    reconnectFailed = outcome.sessionState !is SessionState.Ready,
                                ),
                        )
                    }

                    is MaintenanceOutcome.Failed -> {
                        current.copy(submitting = false, feedback = MaintenanceFeedback.Failed(action = action, error = outcome.error))
                    }

                    MaintenanceOutcome.TargetChanged -> {
                        current.copy(
                            submitting = false,
                            targetProfileId = null,
                            targetName = null,
                            feedback = MaintenanceFeedback.TargetChanged,
                        )
                    }
                }
            }
            logger.info("实例维护动作结束：${action.name}，结果 ${outcome.javaClass.simpleName}")
            outcome
        }

    /**
     * 在稳定作用域执行 [block] 并等待结果。
     *
     * 调用方被取消（页面离开、会话替换）时，已经开始的服务器写入继续在稳定作用域完成，结果留在状态里。
     */
    private suspend fun <T> stable(block: suspend () -> T): T = scope.async { block() }.await()

    private suspend fun currentProfileId(): ProfileId? = profileStore.currentProfileId.first()

    private fun noTargetError(): ApiError.Business = ApiError.Business(MAINTENANCE_SUMMARY, "没有可以保存的目标实例")

    private fun noCurrentProfileError(): ApiError.Business = ApiError.Business(MAINTENANCE_SUMMARY, "当前没有正在配置的实例")
}

/** 本机维护失败的摘要；维护动作的错误分布在这些端点上（§9.1 第 3 条）。 */
private val MAINTENANCE_SUMMARY: RequestSummary = RequestSummary(method = "LOCAL", pathTemplate = "connection-maintenance")
