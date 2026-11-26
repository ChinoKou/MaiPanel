package io.github.chinokou.maipanel.feature.panel.home.domain

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.time.MonotonicClock
import io.github.chinokou.maipanel.core.contract.auth.AuthApi
import io.github.chinokou.maipanel.core.contract.auth.HealthDto
import io.github.chinokou.maipanel.core.contract.auth.isMaiBotWebUi
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.SessionController
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Duration

/** 实例链路心跳的状态（docs/ARCHITECTURE.md §11.2）。 */
internal enum class InstancePulseStatus {
    /** 还没有完成一次探测。 */
    Unknown,

    /** 最近一次探测成功。 */
    Reachable,

    /** 探测失败或超时。 */
    Unreachable,

    /** 服务可达，但身份不是 MaiBot WebUI。 */
    WrongService,
}

/**
 * 实例链路心跳的结果（docs/ARCHITECTURE.md §11.2）。
 *
 * @param status 链路状态。
 * @param latencyMillis 最近一次成功探测的往返时延；没有成功过时为空。
 * @param consecutiveFailures 连续失败次数。
 */
internal data class InstancePulse(
    val status: InstancePulseStatus = InstancePulseStatus.Unknown,
    val latencyMillis: Long? = null,
    val consecutiveFailures: Int = 0,
)

/**
 * 实例链路心跳：按需用 `health` 探测当前实例（docs/ARCHITECTURE.md §11.2）。
 *
 * 一次探测在 [probe] 里完成，调用方决定探测节奏；结果只反映 HTTP 链路，不改变会话状态与鉴权结论。
 * 任意一次失败或超时即刻判定不可达并清除旧时延，同时缩短重试退避等待以加快断连与恢复响应；切换会话后重新开始。
 *
 * @param sessionController 会话状态与活动会话。
 * @param clock 计算往返时延用的单调时钟。
 * @param probeTimeoutMillis 单次探测的等待上限，超时即按不可达处理。
 * @param ioDispatcher 执行探测超时计时与网络调度的线程调度器。
 */
internal class InstancePulseRepository(
    private val sessionController: SessionController,
    private val clock: MonotonicClock,
    private val probeTimeoutMillis: Long = DEFAULT_PROBE_TIMEOUT_MILLIS,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutex: Mutex = Mutex()
    private val mutablePulse: MutableStateFlow<InstancePulse> = MutableStateFlow(InstancePulse())
    private var lastSessionId: String? = null

    /** 最近一次心跳结果；订阅者直接收集。 */
    val pulse: StateFlow<InstancePulse> = mutablePulse.asStateFlow()

    /**
     * 探测一次当前实例，返回下一次探测前的等待时间。
     *
     * 没有活动会话时立即按不可达处理并保持短周期重试；活动会话变化时先清空上一次结果。并发调用由互斥量串行。
     */
    suspend fun probe(): Duration =
        mutex.withLock {
            val session: BackendSession? = sessionController.activeSession.value
            if (session == null) {
                mutablePulse.value = InstancePulse(status = InstancePulseStatus.Unreachable)
                return@withLock NO_SESSION_RETRY_INTERVAL
            }
            if (session.id.value != lastSessionId) {
                lastSessionId = session.id.value
                mutablePulse.value = InstancePulse()
            }
            val startedAt: Duration = clock.elapsed()
            val current: InstancePulse = mutablePulse.value
            val result: ApiResult<HealthDto>? =
                withContext(ioDispatcher) {
                    withTimeoutOrNull(probeTimeoutMillis) {
                        session.api(AuthApi::class).health()
                    }
                }
            mutablePulse.value =
                when (result) {
                    is ApiResult.Success -> {
                        if (result.value.isMaiBotWebUi()) {
                            InstancePulse(
                                status = InstancePulseStatus.Reachable,
                                latencyMillis = (clock.elapsed() - startedAt).toMillis().coerceAtLeast(0L),
                                consecutiveFailures = 0,
                            )
                        } else {
                            InstancePulse(
                                status = InstancePulseStatus.WrongService,
                                latencyMillis = null,
                                consecutiveFailures = 0,
                            )
                        }
                    }

                    is ApiResult.Failure, null -> {
                        InstancePulse(
                            status = InstancePulseStatus.Unreachable,
                            latencyMillis = null,
                            consecutiveFailures = current.consecutiveFailures + 1,
                        )
                    }
                }
            intervalAfter(mutablePulse.value)
        }

    /** 下一次探测的间隔：可达与身份不符保持 3 秒节奏，失败按 1、2、3 秒快速重试。 */
    private fun intervalAfter(pulse: InstancePulse): Duration =
        when (pulse.status) {
            InstancePulseStatus.Unknown,
            InstancePulseStatus.Reachable,
            InstancePulseStatus.WrongService,
            -> {
                FAST_INTERVAL
            }

            InstancePulseStatus.Unreachable -> {
                when (pulse.consecutiveFailures) {
                    0, 1 -> INITIAL_RETRY_INTERVAL
                    2 -> SECOND_RETRY_INTERVAL
                    else -> FAST_INTERVAL
                }
            }
        }

    private companion object {
        /** 单次 health 探测超时上限，避免断网或对端无响应时久等。 */
        private const val DEFAULT_PROBE_TIMEOUT_MILLIS: Long = 3_000L

        /** 可达与常规巡检的心跳间隔。 */
        private val FAST_INTERVAL: Duration = Duration.ofSeconds(3)

        /** 首次失败后的立即重试等待。 */
        private val INITIAL_RETRY_INTERVAL: Duration = Duration.ofSeconds(1)

        /** 连续第二次失败后的短暂重试等待。 */
        private val SECOND_RETRY_INTERVAL: Duration = Duration.ofSeconds(2)

        /** 无活动会话时的重连等待。 */
        private val NO_SESSION_RETRY_INTERVAL: Duration = Duration.ofSeconds(2)
    }
}
