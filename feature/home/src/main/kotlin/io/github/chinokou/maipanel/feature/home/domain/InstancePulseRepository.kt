package io.github.chinokou.maipanel.feature.home.domain

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.time.MonotonicClock
import io.github.chinokou.maipanel.core.contract.auth.AuthApi
import io.github.chinokou.maipanel.core.contract.auth.HealthDto
import io.github.chinokou.maipanel.core.contract.auth.isMaiBotWebUi
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.SessionController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration

/** 实例链路心跳的状态（docs/ARCHITECTURE.md §11.2）。 */
internal enum class InstancePulseStatus {
    /** 还没有完成一次探测。 */
    Unknown,

    /** 最近一次探测成功。 */
    Reachable,

    /** 连续失败达到阈值。 */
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
 * 单次失败在阈值内保持上一次状态，连续失败达到 [FAILURE_THRESHOLD] 才判定不可达；切换会话后重新开始。
 *
 * @param sessionController 会话状态与活动会话。
 * @param clock 计算往返时延用的单调时钟。
 */
internal class InstancePulseRepository(
    private val sessionController: SessionController,
    private val clock: MonotonicClock,
) {
    private val mutex: Mutex = Mutex()
    private val mutablePulse: MutableStateFlow<InstancePulse> = MutableStateFlow(InstancePulse())
    private var lastSessionId: String? = null

    /** 最近一次心跳结果；订阅者直接收集。 */
    val pulse: StateFlow<InstancePulse> = mutablePulse.asStateFlow()

    /**
     * 探测一次当前实例，返回下一次探测前的等待时间。
     *
     * 没有活动会话时按不可达处理；活动会话变化时先清空上一次结果。并发调用由互斥量串行。
     */
    suspend fun probe(): Duration =
        mutex.withLock {
            val session: BackendSession? = sessionController.activeSession.value
            if (session == null) {
                mutablePulse.value = InstancePulse(status = InstancePulseStatus.Unreachable)
                return@withLock SLOW_INTERVAL
            }
            if (session.id.value != lastSessionId) {
                lastSessionId = session.id.value
                mutablePulse.value = InstancePulse()
            }
            val startedAt: Duration = clock.elapsed()
            val current: InstancePulse = mutablePulse.value
            mutablePulse.value =
                when (val result: ApiResult<HealthDto> = session.api(AuthApi::class).health()) {
                    is ApiResult.Success -> {
                        if (result.value.isMaiBotWebUi()) {
                            InstancePulse(
                                status = InstancePulseStatus.Reachable,
                                latencyMillis = (clock.elapsed() - startedAt).toMillis(),
                                consecutiveFailures = 0,
                            )
                        } else {
                            InstancePulse(
                                status = InstancePulseStatus.WrongService,
                                latencyMillis = current.latencyMillis,
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        val failures: Int = current.consecutiveFailures + 1
                        InstancePulse(
                            status =
                                if (failures >= FAILURE_THRESHOLD) {
                                    InstancePulseStatus.Unreachable
                                } else {
                                    current.status
                                },
                            latencyMillis = current.latencyMillis,
                            consecutiveFailures = failures,
                        )
                    }
                }
            intervalAfter(mutablePulse.value)
        }

    /** 下一次探测的间隔：可达时用快节奏，失败逐次退避，身份不符时放慢。 */
    private fun intervalAfter(pulse: InstancePulse): Duration =
        when (pulse.status) {
            InstancePulseStatus.Unknown, InstancePulseStatus.Reachable -> {
                FAST_INTERVAL
            }

            InstancePulseStatus.WrongService -> {
                WRONG_SERVICE_INTERVAL
            }

            InstancePulseStatus.Unreachable -> {
                val exponent: Int = (pulse.consecutiveFailures - FAILURE_THRESHOLD).coerceIn(0, MAX_BACKOFF_EXPONENT)
                Duration.ofMillis((FAST_INTERVAL.toMillis() shl exponent).coerceAtMost(SLOW_INTERVAL.toMillis()))
            }
        }

    private companion object {
        /** 可达时的心跳间隔。 */
        private val FAST_INTERVAL: Duration = Duration.ofSeconds(3)

        /** 退避后的最长间隔。 */
        private val SLOW_INTERVAL: Duration = Duration.ofSeconds(24)

        /** 身份不符时的探测间隔。 */
        private val WRONG_SERVICE_INTERVAL: Duration = Duration.ofSeconds(6)

        /** 连续失败多少次判定不可达。 */
        private const val FAILURE_THRESHOLD: Int = 2

        /** 退避的倍数上限：3 秒、6 秒、12 秒、24 秒。 */
        private const val MAX_BACKOFF_EXPONENT: Int = 3
    }
}
