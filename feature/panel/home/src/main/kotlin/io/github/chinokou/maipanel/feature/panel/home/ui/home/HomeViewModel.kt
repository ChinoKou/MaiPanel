package io.github.chinokou.maipanel.feature.panel.home.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileStore
import io.github.chinokou.maipanel.core.data.panel.home.NotificationInboxStore
import io.github.chinokou.maipanel.core.data.panel.home.StoredNotificationEntry
import io.github.chinokou.maipanel.core.network.realtime.RealtimeConnectionStatus
import io.github.chinokou.maipanel.core.session.RealtimeCoordinator
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeLayout
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeLayoutRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeRuntime
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeRuntimeRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.InstancePulse
import io.github.chinokou.maipanel.feature.panel.home.domain.InstancePulseRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.UpdateNoticeRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.UpdateNoticeState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 首页的 ViewModel（docs/ARCHITECTURE.md §11.1、§11.2）。
 *
 * 布局来自 [HomeLayoutRepository]；页面只投影已添加应用与已添加小组件。运行信息经共享来源
 * [HomeRuntimeRepository] 读取，顶部版本与运行卡使用同一份；更新提示只经共享来源
 * [UpdateNoticeRepository] 读取，整个首页只发出一次请求。实例链路的实时状态来自
 * [InstancePulseRepository]，只在首页可见时按心跳间隔探测。
 *
 * @param layoutRepository 布局状态来源。
 * @param runtimeRepository 运行信息与功能状态的共享来源。
 * @param instancePulseRepository 实例链路心跳的共享来源。
 * @param updateNoticeRepository 更新提示的共享来源。
 * @param profileStore 当前实例档案。
 * @param sessionController 会话状态。
 */
@HiltViewModel
internal class HomeViewModel
    @Inject
    constructor(
        private val layoutRepository: HomeLayoutRepository,
        private val runtimeRepository: HomeRuntimeRepository,
        private val instancePulseRepository: InstancePulseRepository,
        private val updateNoticeRepository: UpdateNoticeRepository,
        private val profileStore: ProfileStore,
        private val sessionController: SessionController,
        private val realtimeCoordinator: RealtimeCoordinator,
        private val notificationInboxStore: NotificationInboxStore,
    ) : ViewModel() {
        internal constructor(
            layoutRepository: HomeLayoutRepository,
            runtimeRepository: HomeRuntimeRepository,
            instancePulseRepository: InstancePulseRepository,
            updateNoticeRepository: UpdateNoticeRepository,
            profileStore: ProfileStore,
            sessionController: SessionController,
            realtimeCoordinator: RealtimeCoordinator,
        ) : this(
            layoutRepository = layoutRepository,
            runtimeRepository = runtimeRepository,
            instancePulseRepository = instancePulseRepository,
            updateNoticeRepository = updateNoticeRepository,
            profileStore = profileStore,
            sessionController = sessionController,
            realtimeCoordinator = realtimeCoordinator,
            notificationInboxStore = EmptyInboxStore,
        )

        private val mutableState: MutableStateFlow<HomeUiState> = MutableStateFlow(HomeUiState())
        private var pulseJob: Job? = null

        /** 页面状态。 */
        val state: StateFlow<HomeUiState> = mutableState.asStateFlow()

        init {
            viewModelScope.launch {
                layoutRepository.layout.collect { layout -> applyLayout(layout) }
            }
            viewModelScope.launch {
                runtimeRepository.runtime.collect { runtime -> applyRuntime(runtime) }
            }
            viewModelScope.launch {
                instancePulseRepository.pulse.collect { pulse -> applyPulse(pulse) }
            }
            viewModelScope.launch {
                combine(
                    updateNoticeRepository.state,
                    notificationInboxStore.observeUnreadCount(),
                ) { shared, unreadCount -> shared to unreadCount }
                    .collect { (shared, unreadCount) -> applyUpdateNotice(shared, unreadCount) }
            }
            viewModelScope.launch {
                sessionController.state.collect { session ->
                    mutableState.update { state ->
                        state.copy(
                            connection =
                                if (session is SessionState.Ready) {
                                    HomeConnection.Connected
                                } else {
                                    HomeConnection.Connecting
                                },
                            compatibility = (session as? SessionState.Ready)?.compatibility.toHomeCompatibility(),
                        )
                    }
                }
            }
            viewModelScope.launch {
                combine(profileStore.profiles, profileStore.currentProfileId) { profiles, currentId ->
                    profiles.firstOrNull { profile -> profile.id == currentId }
                }.collect { profile: BackendProfile? ->
                    mutableState.update { state -> state.copy(instanceName = profile?.displayName.orEmpty()) }
                }
            }
            viewModelScope.launch {
                realtimeCoordinator.connectionState.collect { rt ->
                    mutableState.update { state ->
                        state.copy(
                            realtimeStatus = rt.status.toHomeRealtimeStatus(),
                            realtimeReconnectAttempt = rt.reconnectAttempt,
                            realtimeLastInboundEpochMillis = rt.lastInboundEpochMillis,
                        )
                    }
                }
            }
            updateNoticeRepository.refresh()
        }

        /** 手动立即触发一次实时 WebSocket 重连。 */
        fun reconnectRealtime() {
            realtimeCoordinator.reconnectNow()
        }

        /** 读取运行信息；读取节奏由页面在可见时驱动，重复调用由共享来源合并。 */
        suspend fun refreshRuntime() {
            runtimeRepository.refresh()
        }

        /**
         * 下拉刷新：运行信息强制重新读取，更新提示重新请求，卡片按新的刷新计数重新取数。
         *
         * 同一时刻只处理一次下拉；指示器在运行信息读取结束后收起，各卡片的读取继续在后台完成。
         */
        suspend fun pullRefresh() {
            if (mutableState.value.refreshing) {
                return
            }
            mutableState.update { state -> state.copy(refreshing = true, refreshToken = state.refreshToken + 1) }
            viewModelScope.launch { instancePulseRepository.probe() }
            try {
                updateNoticeRepository.refresh()
                runtimeRepository.refresh(force = true)
            } finally {
                mutableState.update { state -> state.copy(refreshing = false) }
            }
        }

        private fun applyLayout(layout: HomeLayout) {
            mutableState.update { state ->
                state.copy(
                    moduleOrder = layout.drawerModules,
                    cards = layout.cards,
                    layoutReady = true,
                )
            }
        }

        /**
         * 开始实例链路心跳；首页可见且会话就绪时由页面调用，重复调用不叠加循环。
         *
         * 每次探测的结果决定下一次等待时间：可达与身份不符保持 3 秒，失败按 1、2、3 秒快速重试。
         */
        fun startPulse() {
            if (pulseJob?.isActive == true) {
                return
            }
            pulseJob =
                viewModelScope.launch {
                    while (isActive) {
                        val waitMillis: Long = instancePulseRepository.probe().toMillis()
                        delay(waitMillis)
                    }
                }
        }

        /** 停止实例链路心跳；首页不可见或会话不就绪时调用。 */
        fun stopPulse() {
            pulseJob?.cancel()
            pulseJob = null
        }

        override fun onCleared() {
            stopPulse()
        }

        private fun applyPulse(pulse: InstancePulse) {
            mutableState.update { state -> state.copy(pulse = pulse) }
        }

        private fun applyRuntime(runtime: ContentState<HomeRuntime>) {
            mutableState.update { state -> state.copy(runtime = runtime) }
        }

        private fun applyUpdateNotice(
            shared: UpdateNoticeState,
            unreadInboxCount: Int,
        ) {
            val hasBadge: Boolean = unreadInboxCount > 0 || shared.notice is ContentState.Content
            mutableState.update { state ->
                state.copy(
                    hasNoticeBadge = hasBadge,
                    unreadInboxCount = unreadInboxCount,
                    updateNoticeReady = shared.notice != ContentState.Loading,
                    updateNoticeFailed =
                        shared.notice is ContentState.Failed ||
                            (shared.notice is ContentState.Content && shared.notice.partialErrors.isNotEmpty()),
                )
            }
        }

        private object EmptyInboxStore : NotificationInboxStore {
            override fun observeAll(): Flow<List<StoredNotificationEntry>> = emptyFlow()

            override fun observeUnreadCount(): Flow<Int> = kotlinx.coroutines.flow.flowOf(0)

            override suspend fun record(entry: StoredNotificationEntry) {}

            override suspend fun markRead(id: String) {}

            override suspend fun markAllRead() {}

            override suspend fun delete(id: String) {}

            override suspend fun clearRead() {}

            override suspend fun clearAll() {}
        }
    }

/** 会话兼容结论到界面结论的映射；低于下限不会进入就绪状态。 */
private fun CoreSupport?.toHomeCompatibility(): HomeCompatibility =
    when (this) {
        CoreSupport.Supported -> HomeCompatibility.Supported
        CoreSupport.Unverified -> HomeCompatibility.Unverified
        CoreSupport.BelowMinimum, null -> HomeCompatibility.Unknown
    }

private fun RealtimeConnectionStatus.toHomeRealtimeStatus(): HomeRealtimeStatus =
    when (this) {
        RealtimeConnectionStatus.Idle -> HomeRealtimeStatus.Idle
        RealtimeConnectionStatus.Connecting -> HomeRealtimeStatus.Connecting
        RealtimeConnectionStatus.Connected -> HomeRealtimeStatus.Connected
        RealtimeConnectionStatus.Reconnecting -> HomeRealtimeStatus.Reconnecting
        RealtimeConnectionStatus.Paused -> HomeRealtimeStatus.Paused
        RealtimeConnectionStatus.Unauthorized -> HomeRealtimeStatus.Unauthorized
    }
