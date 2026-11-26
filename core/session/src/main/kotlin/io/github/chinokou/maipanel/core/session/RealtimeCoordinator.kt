package io.github.chinokou.maipanel.core.session

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.platform.BackgroundKeepAliveController
import io.github.chinokou.maipanel.core.common.platform.BackgroundReadinessStatus
import io.github.chinokou.maipanel.core.contract.RealtimeEndpoint
import io.github.chinokou.maipanel.core.contract.realtime.RealtimeWsEndpoint
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.data.panel.settings.PreferencesStore
import io.github.chinokou.maipanel.core.network.realtime.RealtimeChannel
import io.github.chinokou.maipanel.core.network.realtime.RealtimeConnectionState
import io.github.chinokou.maipanel.core.network.realtime.RealtimeConnectionStatus
import io.github.chinokou.maipanel.core.network.realtime.RealtimeTiming
import io.github.chinokou.maipanel.core.network.session.BackendSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * 统一 WebSocket 实时连接与后台保活协调器（docs/ARCHITECTURE.md §6.2、§6.5）。
 *
 * 在当前会话处于 [SessionState.Ready] 且存在有效实例时自动建立并保持统一 WebSocket，拉起已登记的
 * [SessionBackgroundCollector]；退入后台时按系统后台就绪状态与 `realtimeBackgroundKeepAlive` 偏好
 * 决定维持后台保活服务或主动挂起连接，并在返回前台时自动恢复。
 */
public class RealtimeCoordinator(
    private val sessionController: SessionController,
    private val preferencesStore: PreferencesStore,
    private val backgroundKeepAliveController: BackgroundKeepAliveController,
    private val dispatchers: AppDispatchers,
    private val logger: Logger,
    private val collectors: Set<SessionBackgroundCollector> = emptySet(),
    private val realtimeTiming: RealtimeTiming = RealtimeTiming(),
    private val realtimeEndpoint: RealtimeEndpoint = RealtimeWsEndpoint,
) : RealtimeBackgroundPolicy,
    AutoCloseable {
    private val lock: Any = Any()
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatchers.default)
    private val isForegroundFlow: MutableStateFlow<Boolean> = MutableStateFlow(true)
    private val keepAliveEnabledFlow: MutableStateFlow<Boolean> = MutableStateFlow(false)
    private val latestPreferencesFlow: MutableStateFlow<AppPreferences> = MutableStateFlow(AppPreferences())
    private val mutableBackgroundKeepAliveEffective: MutableStateFlow<Boolean> = MutableStateFlow(false)
    private val mutableConnectionState: MutableStateFlow<RealtimeConnectionState> =
        MutableStateFlow(RealtimeConnectionState())
    private val mutableActiveChannel: MutableStateFlow<RealtimeChannel?> = MutableStateFlow(null)
    private val mutableBackgroundGapOccurred: MutableStateFlow<Boolean> = MutableStateFlow(false)

    private var started: Boolean = false
    private var closed: Boolean = false
    private var currentBinding: ActiveBinding? = null
    private var stateForwardJob: Job? = null
    private var collectorsJob: Job? = null
    private var suspendedChannelInBackground: RealtimeChannel? = null

    /** 当前应用是否处于前台。 */
    override val isForeground: StateFlow<Boolean> = isForegroundFlow.asStateFlow()

    /** 当前设备后台保活系统就绪状态。 */
    public val backgroundReadiness: StateFlow<BackgroundReadinessStatus> = backgroundKeepAliveController.readiness

    /** 系统后台就绪且通道保活前台服务当前正在生效。 */
    override val backgroundKeepAliveEffective: StateFlow<Boolean> = mutableBackgroundKeepAliveEffective.asStateFlow()

    /** 当前活动会话下统一 WebSocket 的连接状态。 */
    public val connectionState: StateFlow<RealtimeConnectionState> = mutableConnectionState.asStateFlow()

    /** 当前活动会话对应的实时通道；未处于就绪会话时为 null。 */
    public val activeChannel: StateFlow<RealtimeChannel?> = mutableActiveChannel.asStateFlow()

    /** 本次应用会话是否曾因退后台暂停而出现过后台数据缺口。 */
    public val backgroundGapOccurred: StateFlow<Boolean> = mutableBackgroundGapOccurred.asStateFlow()

    /** 查询协调器当前已同步的指定模块后台订阅偏好开关。 */
    public fun isBackgroundSubscriptionConfigured(
        subscriptionId: String,
        defaultEnabled: Boolean = false,
    ): Boolean = latestPreferencesFlow.value.isBackgroundSubscriptionEnabled(subscriptionId, defaultEnabled)

    override fun observeSubscriptionActive(
        subscriptionId: String,
        defaultEnabled: Boolean,
    ): Flow<Boolean> =
        combine(
            isForegroundFlow,
            backgroundKeepAliveEffective,
            latestPreferencesFlow
                .map { prefs -> prefs.isBackgroundSubscriptionEnabled(subscriptionId, defaultEnabled) }
                .distinctUntilChanged(),
        ) { foreground, keepAliveEffective, subscriptionEnabled ->
            foreground || (keepAliveEffective && subscriptionEnabled)
        }.distinctUntilChanged()

    /** 启动协调器观察任务；重复调用不产生额外任务。 */
    public fun start() {
        synchronized(lock) {
            if (closed || started) {
                return
            }
            started = true
        }
        scope.launch {
            preferencesStore.preferences.collect { prefs ->
                latestPreferencesFlow.value = prefs
                val keepAlive: Boolean = prefs.realtimeBackgroundKeepAlive
                if (keepAliveEnabledFlow.value != keepAlive) {
                    keepAliveEnabledFlow.value = keepAlive
                    applyLifecycleAndServicePolicy()
                }
            }
        }
        scope.launch {
            sessionController.readyTarget.collectLatest { target ->
                switchActiveTarget(target)
            }
        }
        scope.launch { backgroundKeepAliveController.readiness.collect { applyLifecycleAndServicePolicy() } }
        scope.launch { backgroundKeepAliveController.foregroundServiceRunning.collect { applyLifecycleAndServicePolicy() } }
    }

    /** 更新应用前后台状态；回到前台时刷新保活就绪检查并恢复此前在后台暂停的连接。 */
    public fun setForeground(foreground: Boolean) {
        val previous: Boolean = isForegroundFlow.value
        isForegroundFlow.value = foreground
        if (foreground) {
            backgroundKeepAliveController.refreshReadiness()
        }
        if (previous != foreground) {
            applyLifecycleAndServicePolicy()
        }
    }

    /** 系统网络恢复可用时触发；若当前未连接且未处于鉴权失败或后台主动暂停状态，则立即重连。 */
    public fun onNetworkAvailable() {
        val channel: RealtimeChannel = synchronized(lock) { currentBinding?.channel } ?: return
        val canRunNow: Boolean = isForegroundFlow.value || mutableBackgroundKeepAliveEffective.value
        if (!canRunNow) {
            return
        }
        val status: RealtimeConnectionStatus = channel.connectionState.value.status
        if (status == RealtimeConnectionStatus.Reconnecting || status == RealtimeConnectionStatus.Idle) {
            logger.info("检测到网络恢复，立即重连实时通道")
            channel.reconnectNow()
        }
    }

    /** 由用户手动触发重连当前会话的实时通道。 */
    public fun reconnectNow() {
        val channel: RealtimeChannel = synchronized(lock) { currentBinding?.channel } ?: return
        logger.info("手动重连实时通道")
        channel.reconnectNow()
    }

    /** 忽略当前的后台接收缺口提示。 */
    public fun dismissBackgroundGap() {
        mutableBackgroundGapOccurred.value = false
    }

    override fun close() {
        synchronized(lock) {
            if (closed) {
                return
            }
            closed = true
            stateForwardJob?.cancel()
            stateForwardJob = null
            collectorsJob?.cancel()
            collectorsJob = null
            currentBinding = null
            suspendedChannelInBackground = null
        }
        mutableActiveChannel.value = null
        mutableBackgroundKeepAliveEffective.value = false
        mutableConnectionState.value = RealtimeConnectionState()
        backgroundKeepAliveController.setKeepAliveActive(active = false, instanceName = null)
        scope.cancel()
    }

    private fun switchActiveTarget(target: ReadyTarget?) {
        val binding: ActiveBinding? =
            target?.let {
                val channel: RealtimeChannel = it.session.realtime(realtimeEndpoint, realtimeTiming)
                ActiveBinding(profile = it.profile, session = it.session, channel = channel)
            }
        val previousCollectorJob: Job?
        val previousStateJob: Job?
        synchronized(lock) {
            if (closed) {
                return
            }
            previousCollectorJob = collectorsJob
            previousStateJob = stateForwardJob
            currentBinding = binding
            suspendedChannelInBackground = null
            stateForwardJob =
                binding?.let { active ->
                    scope.launch {
                        active.channel.connectionState.collect { state ->
                            mutableConnectionState.value = state
                        }
                    }
                }
            collectorsJob =
                binding?.let { active ->
                    scope.launch {
                        val collectorParent = SupervisorJob(coroutineContext[Job])
                        val collectorScope = CoroutineScope(coroutineContext + collectorParent)
                        collectors.forEach { collector ->
                            collectorScope.launch {
                                logger.debug("启动后台实时采集：${collector.id}")
                                collector.run(
                                    profile = active.profile,
                                    session = active.session,
                                    channel = active.channel,
                                    backgroundPolicy = this@RealtimeCoordinator,
                                )
                            }
                        }
                        collectorParent.join()
                    }
                }
        }
        previousStateJob?.cancel()
        previousCollectorJob?.cancel()
        mutableBackgroundGapOccurred.value = false
        mutableActiveChannel.value = binding?.channel
        if (binding == null) {
            mutableConnectionState.value = RealtimeConnectionState()
        } else {
            binding.channel.start()
        }
        applyLifecycleAndServicePolicy()
    }

    private fun applyLifecycleAndServicePolicy() {
        val binding: ActiveBinding?
        val foreground: Boolean = isForegroundFlow.value
        val keepAlive: Boolean = keepAliveEnabledFlow.value
        val systemReady: Boolean = backgroundKeepAliveController.readiness.value.isReady
        val keepAlivePermitted: Boolean = keepAlive && systemReady
        val serviceRunning: Boolean = backgroundKeepAliveController.foregroundServiceRunning.value
        val resumedGapChannel: RealtimeChannel?
        val shouldSuspendChannel: RealtimeChannel?
        val shouldResumeWithoutGapChannel: RealtimeChannel?
        synchronized(lock) {
            if (closed) {
                return
            }
            binding = currentBinding
            val channel: RealtimeChannel? = binding?.channel
            if (channel == null) {
                resumedGapChannel = null
                shouldSuspendChannel = null
                shouldResumeWithoutGapChannel = null
                suspendedChannelInBackground = null
            } else if (!foreground && (!keepAlivePermitted || !serviceRunning)) {
                resumedGapChannel = null
                shouldResumeWithoutGapChannel = null
                shouldSuspendChannel =
                    if (!channel.connectionState.value.suspended) {
                        suspendedChannelInBackground = channel
                        channel
                    } else {
                        null
                    }
            } else if (foreground) {
                shouldSuspendChannel = null
                val wasSuspendedInBackground: Boolean = suspendedChannelInBackground === channel
                if (wasSuspendedInBackground) {
                    suspendedChannelInBackground = null
                    resumedGapChannel = channel
                    shouldResumeWithoutGapChannel = null
                } else if (channel.connectionState.value.suspended) {
                    resumedGapChannel = null
                    shouldResumeWithoutGapChannel = channel
                } else {
                    resumedGapChannel = null
                    shouldResumeWithoutGapChannel = null
                }
            } else {
                // 后台保活满足系统就绪且前台服务运行中：解除先前挂起并恢复连接。
                shouldSuspendChannel = null
                resumedGapChannel = null
                if (channel.connectionState.value.suspended) {
                    suspendedChannelInBackground = null
                    shouldResumeWithoutGapChannel = channel
                } else {
                    shouldResumeWithoutGapChannel = null
                }
            }
        }
        backgroundKeepAliveController.setKeepAliveActive(
            active = keepAlivePermitted && binding != null,
            instanceName = binding?.profile?.displayName,
        )
        mutableBackgroundKeepAliveEffective.value =
            keepAlivePermitted && backgroundKeepAliveController.foregroundServiceRunning.value && binding != null
        shouldSuspendChannel?.suspendConnection()
        if (resumedGapChannel != null) {
            mutableBackgroundGapOccurred.value = true
            resumedGapChannel.resumeConnection()
        }
        shouldResumeWithoutGapChannel?.resumeConnection()
    }

    private data class ActiveBinding(
        val profile: BackendProfile,
        val session: BackendSession,
        val channel: RealtimeChannel,
    )
}
