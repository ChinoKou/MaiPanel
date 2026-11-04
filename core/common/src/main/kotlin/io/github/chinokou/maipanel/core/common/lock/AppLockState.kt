package io.github.chinokou.maipanel.core.common.lock

import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.common.time.MonotonicClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Duration

/**
 * 应用锁的锁定判定（docs/ARCHITECTURE.md §9.2 第 3 条）。
 *
 * 判定点：进程进入后台（`ON_STOP`）时记录时刻，回到前台（`ON_START`）时比较经过的时间与超时。
 * 判定逻辑与界面无关，解锁页面与前后台观察由应用外壳接入；测试用替身时钟驱动。
 *
 * 类内部的字段不做同步：全部方法都在主线程调用，`state` 只读。
 */
public class AppLockState(
    private val clock: MonotonicClock,
) {
    private val mutableState: MutableStateFlow<LockState> = MutableStateFlow(LockState.Initializing)

    /** 当前的锁定状态。 */
    public val state: StateFlow<LockState> = mutableState.asStateFlow()

    private var initialized: Boolean = false

    private var enabled: Boolean = false

    private var timeout: Duration = Duration.ZERO

    private var availability: LockAvailability = LockAvailability.Available

    private var backgroundedAt: Duration? = null

    private var authenticationCount: Int = 0

    /**
     * 偏好或设备解锁能力变化时调用。
     *
     * 首次调用完成初始化：开关开启且设备可以验证时锁定（冷启动锁定），否则不锁定。之后的调用只更新
     * 开关、超时与可用性：从开启变为关闭、或可用性变为 [LockAvailability.NoCredential] 时立即解锁；
     * 从关闭变为开启时保持当前状态，等下一次进入后台再判定。
     */
    public fun onPreferences(
        enabled: Boolean,
        timeout: Duration,
        availability: LockAvailability = LockAvailability.Available,
    ) {
        require(!timeout.isNegative()) { "应用锁超时不能为负数：$timeout" }
        this.enabled = enabled
        this.timeout = timeout
        this.availability = availability
        if (!initialized) {
            initialized = true
            mutableState.value =
                if (enabled && availability != LockAvailability.NoCredential) {
                    LockState.Locked
                } else {
                    LockState.Unlocked
                }
            return
        }
        if (!enabled || availability == LockAvailability.NoCredential) {
            backgroundedAt = null
            mutableState.value = LockState.Unlocked
        }
    }

    /** 进入后台时调用：记录当前时刻。设备凭据确认页期间忽略。 */
    public fun onBackground() {
        if (authenticationCount > 0) {
            return
        }
        backgroundedAt = clock.elapsed()
    }

    /**
     * 回到前台时调用：开关开启、设备存在可用的解锁方式、记录过后台时刻且经过的时间不小于超时时锁定。
     *
     * 设备没有可用凭据（[LockAvailability.NoCredential]）时一律不锁定，避免恢复到无凭据设备后无法进入。
     * 超时为 0 时，只要记录过后台时刻就锁定。设备凭据确认页期间忽略。
     */
    public fun onForeground() {
        if (authenticationCount > 0) {
            return
        }
        val backgroundedAt: Duration = this.backgroundedAt ?: return
        this.backgroundedAt = null
        if (!enabled || availability == LockAvailability.NoCredential) {
            return
        }
        if (clock.elapsed() - backgroundedAt >= timeout) {
            mutableState.value = LockState.Locked
        }
    }

    /** 设备凭据或生物识别确认页面开始；可以嵌套。 */
    public fun beginAuthentication() {
        authenticationCount++
    }

    /** 设备凭据或生物识别确认页面结束；没有进行中的确认时属于编程错误。 */
    public fun endAuthentication() {
        check(authenticationCount > 0) { "没有进行中的认证" }
        authenticationCount--
    }

    /** 解锁成功：清除后台时刻并进入未锁定状态。 */
    public fun onUnlocked() {
        backgroundedAt = null
        mutableState.value = LockState.Unlocked
    }
}
