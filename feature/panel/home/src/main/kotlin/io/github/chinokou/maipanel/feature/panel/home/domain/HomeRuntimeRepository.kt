package io.github.chinokou.maipanel.feature.panel.home.domain

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.map
import io.github.chinokou.maipanel.core.common.time.MonotonicClock
import io.github.chinokou.maipanel.core.contract.config.ConfigApi
import io.github.chinokou.maipanel.core.contract.config.FeatureSwitchState
import io.github.chinokou.maipanel.core.contract.config.hasConfiguredVlmTask
import io.github.chinokou.maipanel.core.contract.system.SystemApi
import io.github.chinokou.maipanel.core.contract.system.SystemStatusDto
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.ui.state.ContentState
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration

/**
 * 实例运行信息与功能状态（docs/ARCHITECTURE.md §7.1、§11.5）。
 *
 * 顶部版本信息与运行卡共用这一份结果；功能状态读取失败保持未知，接口失败按 [ContentState] 传递。
 */
internal data class HomeRuntime(
    val status: InstanceStatus,
    val memoryEnabled: FeatureSwitchState,
    val vlmEnabled: FeatureSwitchState,
)

/**
 * 运行信息与功能状态的共享入口。
 *
 * 全部订阅者共用一次读取：[refresh] 只在上次读取超过 [MAX_AGE] 或没有请求进行中时发出请求；
 * 结果是 [ContentState]，出错时保留已有内容并记录本次错误。实例或会话切换后旧结果不再返回。
 */
internal class HomeRuntimeRepository(
    private val sessionController: SessionController,
    private val clock: MonotonicClock,
) {
    private val mutex: Mutex = Mutex()
    private val mutableRuntime: MutableStateFlow<ContentState<HomeRuntime>> = MutableStateFlow(ContentState.Loading)
    private var lastRead: Duration? = null
    private var lastSessionId: String? = null

    /** 当前运行信息；订阅者直接收集。 */
    val runtime: StateFlow<ContentState<HomeRuntime>> = mutableRuntime.asStateFlow()

    /**
     * 读取实例状态、记忆开关与 VLM 任务状态。
     *
     * 上次读取未超过 [MAX_AGE] 且 [force] 为 false 时直接返回当前状态；并发调用由互斥量串行，后到的
     * 调用复用前一次结果。下拉刷新传 [force] 为 true，跳过间隔判断。
     */
    suspend fun refresh(force: Boolean = false): ContentState<HomeRuntime> =
        mutex.withLock {
            val session: BackendSession = activeSession()
            if (session.id.value != lastSessionId) {
                lastSessionId = session.id.value
                lastRead = null
                mutableRuntime.value = ContentState.Loading
            }
            val readAt: Duration? = lastRead
            if (!force && readAt != null && clock.elapsed() - readAt <= MAX_AGE) {
                return@withLock mutableRuntime.value
            }
            val configApi: ConfigApi = session.api(ConfigApi::class)
            val systemApi: SystemApi = session.api(SystemApi::class)
            val result: ApiResult<HomeRuntime> =
                coroutineScope {
                    val botConfigDeferred = async { configApi.botConfig() }
                    val modelConfigDeferred = async { configApi.modelConfig() }
                    val statusDeferred = async { systemApi.status() }

                    val memoryEnabled: FeatureSwitchState =
                        when (val botResult = botConfigDeferred.await()) {
                            is ApiResult.Success -> botResult.value.featureStatus.memoryEnabled
                            is ApiResult.Failure -> FeatureSwitchState.Unknown
                        }
                    val vlmEnabled: FeatureSwitchState =
                        when (val modelResult = modelConfigDeferred.await()) {
                            is ApiResult.Success -> {
                                if (modelResult.value.config.hasConfiguredVlmTask()) {
                                    FeatureSwitchState.Enabled
                                } else {
                                    FeatureSwitchState.Disabled
                                }
                            }

                            is ApiResult.Failure -> {
                                FeatureSwitchState.Unknown
                            }
                        }
                    statusDeferred.await().map { dto: SystemStatusDto ->
                        HomeRuntime(
                            status = dto.toDomain(),
                            memoryEnabled = memoryEnabled,
                            vlmEnabled = vlmEnabled,
                        )
                    }
                }
            lastRead = clock.elapsed()
            mutableRuntime.value =
                when (result) {
                    is ApiResult.Success -> ContentState.Content(result.value)
                    is ApiResult.Failure -> failedState(mutableRuntime.value, result.error)
                }
            mutableRuntime.value
        }

    private fun activeSession(): BackendSession =
        sessionController.activeSession.value
            ?: throw IllegalStateException("首页要求存在活动会话：${sessionController.state.value}")

    /** 已有内容时保留旧数据并记录本次失败；没有内容时转为失败状态。 */
    private fun failedState(
        current: ContentState<HomeRuntime>,
        error: ApiError,
    ): ContentState<HomeRuntime> =
        if (current is ContentState.Content) {
            current.copy(partialErrors = listOf(error))
        } else {
            ContentState.Failed(error)
        }

    private companion object {
        /** 运行信息的读取间隔；顶部信息与运行卡共用。 */
        private val MAX_AGE: Duration = Duration.ofSeconds(30)
    }
}
