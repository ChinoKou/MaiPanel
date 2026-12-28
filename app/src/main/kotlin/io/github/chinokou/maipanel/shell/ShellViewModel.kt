package io.github.chinokou.maipanel.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.platform.AlertImportance
import io.github.chinokou.maipanel.core.common.platform.ApplicationNotificationTarget
import io.github.chinokou.maipanel.core.common.platform.CoreAlertChannels
import io.github.chinokou.maipanel.core.common.platform.InAppAlertBannerEvent
import io.github.chinokou.maipanel.core.common.platform.InAppAlertBus
import io.github.chinokou.maipanel.core.common.platform.SystemNotificationRoutes
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.common.time.SystemClock
import io.github.chinokou.maipanel.core.common.update.AppUpdateCandidate
import io.github.chinokou.maipanel.core.common.update.AppUpdateChannel
import io.github.chinokou.maipanel.core.common.update.AppUpdateCheckResult
import io.github.chinokou.maipanel.core.common.update.AppUpdateCoordinator
import io.github.chinokou.maipanel.core.common.update.AppUpdateUiSnapshot
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileStore
import io.github.chinokou.maipanel.core.data.panel.home.NotificationInboxStore
import io.github.chinokou.maipanel.core.data.panel.home.StoredNotificationEntry
import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.data.panel.settings.PreferencesStore
import io.github.chinokou.maipanel.core.data.panel.settings.ThemeStyle
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.apps.AppDefaultOrder
import io.github.chinokou.maipanel.core.navigation.apps.AppDestination
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.navigation.apps.resolveNavModules
import io.github.chinokou.maipanel.core.navigation.apps.resolveNotification
import io.github.chinokou.maipanel.core.navigation.home.notifications.Notifications
import io.github.chinokou.maipanel.core.navigation.search.GlobalSearchSource
import io.github.chinokou.maipanel.core.navigation.settings.LocalStorage
import io.github.chinokou.maipanel.core.navigation.settings.PanelLogs
import io.github.chinokou.maipanel.core.navigation.settings.RealtimeSettings
import io.github.chinokou.maipanel.core.session.RealtimeCoordinator
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.feature.panel.connection.ui.maintenance.ConnectionMaintenanceController
import io.github.chinokou.maipanel.platform.background.NotificationTapAction
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

/**
 * 跨实例通知确认弹窗状态：点击来自非当前实例或未登录实例的通知时展示。
 *
 * @property target 通知指向的目标实例、应用与启动参数。
 * @property targetProfileName 来源实例名称；实例已被移除时为空串。
 * @property currentProfileName 当前已登录实例名称；尚未登录时为空。
 * @property profileMissing 来源实例是否已从本机移除。
 */
internal data class CrossProfileNotificationPrompt(
    val target: ApplicationNotificationTarget,
    val targetProfileName: String,
    val currentProfileName: String?,
    val profileMissing: Boolean,
)

/**
 * 应用外壳的状态来源（docs/ARCHITECTURE.md §10.1、§10.3 第 5 条）。
 *
 * 由 `MainActivity` 以 `by viewModels()` 取得并传给 `MaiPanelApp`：外壳不依赖 `hiltViewModel()`
 * 的 entry 装饰器，多绑定集合经构造参数注入。会话状态、会话 id、当前实例与偏好都是
 * 只读的 `StateFlow`；冷启动连接在 `init` 中执行一次，Activity 重建时同一实例被复用。
 */
@HiltViewModel
internal class ShellViewModel internal constructor(
    private val sessionController: SessionController,
    private val profileStore: ProfileStore,
    private val preferencesStore: PreferencesStore,
    installers: Set<EntryInstaller>,
    moduleDescriptors: Set<ModuleDescriptor>,
    private val logger: Logger,
    val dispatchers: AppDispatchers,
    /** 服务器维护的稳定执行者，由应用内容根交给维护宿主（docs/ARCHITECTURE.md §6.3）。 */
    val connectionMaintenance: ConnectionMaintenanceController,
    searchSources: Set<GlobalSearchSource>,
    val inAppAlertBus: InAppAlertBus,
    private val notificationInboxStore: NotificationInboxStore,
    val appUpdateCoordinator: AppUpdateCoordinator,
    private val realtimeCoordinator: RealtimeCoordinator? = null,
    private val clock: Clock = SystemClock,
    private val enableKeepAliveHint: Boolean = true,
) : ViewModel() {
    @Inject
    constructor(
        sessionController: SessionController,
        profileStore: ProfileStore,
        preferencesStore: PreferencesStore,
        installers: Set<@JvmSuppressWildcards EntryInstaller>,
        moduleDescriptors: Set<@JvmSuppressWildcards ModuleDescriptor>,
        logger: Logger,
        dispatchers: AppDispatchers,
        connectionMaintenance: ConnectionMaintenanceController,
        searchSources: Set<@JvmSuppressWildcards GlobalSearchSource>,
        inAppAlertBus: InAppAlertBus,
        notificationInboxStore: NotificationInboxStore,
        appUpdateCoordinator: AppUpdateCoordinator,
        clock: Clock,
        realtimeCoordinator: RealtimeCoordinator,
    ) : this(
        sessionController = sessionController,
        profileStore = profileStore,
        preferencesStore = preferencesStore,
        installers = installers,
        moduleDescriptors = moduleDescriptors,
        logger = logger,
        dispatchers = dispatchers,
        connectionMaintenance = connectionMaintenance,
        searchSources = searchSources,
        inAppAlertBus = inAppAlertBus,
        notificationInboxStore = notificationInboxStore,
        appUpdateCoordinator = appUpdateCoordinator,
        realtimeCoordinator = realtimeCoordinator,
        clock = clock,
        enableKeepAliveHint = true,
    )

    internal constructor(
        sessionController: SessionController,
        profileStore: ProfileStore,
        preferencesStore: PreferencesStore,
        installers: Set<EntryInstaller>,
        moduleDescriptors: Set<ModuleDescriptor>,
        logger: Logger,
        dispatchers: AppDispatchers,
        connectionMaintenance: ConnectionMaintenanceController,
        appUpdateCoordinator: AppUpdateCoordinator = NoopAppUpdateCoordinator,
    ) : this(
        sessionController = sessionController,
        profileStore = profileStore,
        preferencesStore = preferencesStore,
        installers = installers,
        moduleDescriptors = moduleDescriptors,
        logger = logger,
        dispatchers = dispatchers,
        connectionMaintenance = connectionMaintenance,
        searchSources = emptySet(),
        inAppAlertBus =
            object : InAppAlertBus {
                override val events: Flow<InAppAlertBannerEvent> = emptyFlow()
            },
        notificationInboxStore = NoopNotificationInboxStore,
        appUpdateCoordinator = appUpdateCoordinator,
        realtimeCoordinator = null,
        clock = SystemClock,
    )

    /** 各 feature 与宿主分发的条目注册。 */
    val entryInstallers: Set<EntryInstaller> = installers

    /** 供全局搜索聚合的可导航设置及模块入口。 */
    val globalSearchSources: Set<GlobalSearchSource> = searchSources

    /** 当前全部已保存的实例档案，用于全局搜索切换实例与跨实例通知匹配。 */
    val savedProfiles: StateFlow<List<BackendProfile>> =
        profileStore.profiles
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = emptyList(),
            )

    /** 全部模块描述；顺序统一优先遵循 [AppDefaultOrder]。 */
    val modules: List<ModuleDescriptor> =
        AppDefaultOrder.sortModules(
            modules = moduleDescriptors.toList(),
            fallbackComparator = compareBy<ModuleDescriptor> { module -> module.group.ordinal }.thenBy { module -> module.id },
        )

    /** 底栏挂载的模块，按设置里的顺序（docs/ARCHITECTURE.md §10.2）。 */
    val navModules: StateFlow<List<ModuleDescriptor>> =
        preferencesStore.preferences
            .map { preferences ->
                resolveNavModules(
                    moduleIds = preferences.navModuleIds,
                    modules = modules,
                    customized = preferences.navModulesCustomized,
                )
            }.catch { error -> handlePreferencesFailure(error) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = resolveNavModules(moduleIds = emptyList(), modules = modules, customized = false),
            )

    /** 会话状态。 */
    val sessionState: StateFlow<SessionState> = sessionController.state

    /** 当前活跃运行期会话；供平台图片加载器复用会话级网络连接。 */
    val activeSession: StateFlow<io.github.chinokou.maipanel.core.network.session.BackendSession?> =
        sessionController.activeSession

    /** 当前会话 id；没有活动会话时为 null。 */
    val sessionId: StateFlow<String?> =
        sessionController.activeSession
            .map { session -> session?.id?.value }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue =
                    sessionController.activeSession.value
                        ?.id
                        ?.value,
            )

    /** 当前实例档案；没有当前实例时为 null。 */
    val currentProfile: StateFlow<BackendProfile?> =
        combine(profileStore.profiles, profileStore.currentProfileId) { profiles, currentId ->
            profiles.firstOrNull { profile -> profile.id == currentId }
        }.stateIn(scope = viewModelScope, started = SharingStarted.Eagerly, initialValue = null)

    /** 实例档案 id；没有当前实例时为空串（非 `Ready` 状态的导航保存键）。 */
    val profileKey: StateFlow<String> =
        currentProfile
            .map { profile -> profile?.id?.value ?: NO_PROFILE_KEY }
            .stateIn(scope = viewModelScope, started = SharingStarted.Eagerly, initialValue = NO_PROFILE_KEY)

    /** 已登录的实例档案；按会话就绪时绑定的实例 id 匹配，切换实例写入新当前项时不提前切到未就绪实例。 */
    val signedInProfile: StateFlow<BackendProfile?> =
        combine(sessionState, sessionController.readyProfileId, profileStore.profiles) { state, readyId, profiles ->
            if (state is SessionState.Ready && readyId != null) {
                profiles.firstOrNull { profile -> profile.id == readyId }
            } else {
                null
            }
        }.stateIn(scope = viewModelScope, started = SharingStarted.Eagerly, initialValue = null)

    private val mutablePreferencesState: MutableStateFlow<PreferencesReadState> = MutableStateFlow(PreferencesReadState.Loading)

    /** 应用设置的读取状态：只有 [PreferencesReadState.Ready] 才按读到的设置创建内容主题。 */
    val preferencesState: StateFlow<PreferencesReadState> = mutablePreferencesState.asStateFlow()

    private val mutableNotificationSwitchPrompt: MutableStateFlow<CrossProfileNotificationPrompt?> = MutableStateFlow(null)

    /** 跨实例通知确认框状态；非空时由外壳在顶层展示确认弹窗。 */
    val notificationSwitchPrompt: StateFlow<CrossProfileNotificationPrompt?> = mutableNotificationSwitchPrompt.asStateFlow()

    private val mutableUnverifiedCorePrompt: MutableStateFlow<UnverifiedCoreUpdatePrompt?> = MutableStateFlow(null)

    /** 当连接至高于已验证上限的 Core 时弹出的提示与自动查新弹窗状态。 */
    val unverifiedCorePrompt: StateFlow<UnverifiedCoreUpdatePrompt?> = mutableUnverifiedCorePrompt.asStateFlow()

    private var lastPromptedUnverifiedKey: String? = null
    private var unverifiedCheckJob: Job? = null

    private val mutablePendingPostSwitchTarget: MutableStateFlow<ApplicationNotificationTarget?> = MutableStateFlow(null)

    /** 确认切换实例后待在目标实例 `Ready` 时自动打开的通知目的地。 */
    val pendingPostSwitchTarget: StateFlow<ApplicationNotificationTarget?> = mutablePendingPostSwitchTarget.asStateFlow()

    /** 待自动跳转的目标实例展示名称，供连接与登录页顶部提示条展示。 */
    val pendingSwitchTargetProfileName: StateFlow<String?> =
        combine(pendingPostSwitchTarget, savedProfiles) { pending, profiles ->
            pending?.let { target ->
                profiles.firstOrNull { profile -> profile.id.value == target.profileId }?.displayName
                    ?: target.profileId
            }
        }.stateIn(scope = viewModelScope, started = SharingStarted.Eagerly, initialValue = null)

    private val mutableImmediateAppNavigation: MutableStateFlow<AppDestination?> = MutableStateFlow(null)

    /** 当前已就绪实例内的即时应用跳转请求。 */
    val immediateAppNavigation: StateFlow<AppDestination?> = mutableImmediateAppNavigation.asStateFlow()

    private val mutableImmediateSystemDestination: MutableStateFlow<Destination?> = MutableStateFlow(null)

    /** 通知指向的面板系统页面（面板日志、存储空间、通知中心）即时跳转请求。 */
    val immediateSystemDestination: StateFlow<Destination?> = mutableImmediateSystemDestination.asStateFlow()

    /** 本地收件箱未读通知数量，用于未登录与已登录顶栏通知入口徽标。 */
    val unreadNotificationCount: StateFlow<Int> =
        notificationInboxStore
            .observeUnreadCount()
            .catch { emit(0) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = 0,
            )

    private var preferencesJob: Job? = null
    private val keepAliveBubbleHintShown: AtomicBoolean = AtomicBoolean(false)

    init {
        readPreferences()
        appUpdateCoordinator.checkSilentlyIfDue()
        observeBackgroundGapKeepAliveHint()
        viewModelScope.launch {
            combine(sessionState, sessionController.readyProfileId) { state, readyId -> state to readyId }
                .collect { (state, readyId) ->
                    if (state is SessionState.Ready && state.compatibility == CoreSupport.Unverified && state.serverVersion != null) {
                        val versionText: String = state.serverVersion.toString()
                        val dedupKey = "${readyId?.value.orEmpty()}@$versionText"
                        if (dedupKey != lastPromptedUnverifiedKey) {
                            lastPromptedUnverifiedKey = dedupKey
                            triggerUnverifiedCoreUpdateCheck(versionText)
                        }
                    }
                }
        }
        viewModelScope.launch {
            val profiles: List<BackendProfile> = profileStore.profiles.first()
            val autoProfile: BackendProfile? =
                profiles.firstOrNull { candidate -> candidate.autoLogin && candidate.accessToken != null }
            if (autoProfile != null && sessionController.state.value is SessionState.NoProfile) {
                if (profileStore.currentProfile()?.id != autoProfile.id) {
                    profileStore.setCurrent(autoProfile.id)
                }
                sessionController.connect()
            }
        }
    }

    private fun observeBackgroundGapKeepAliveHint() {
        if (!enableKeepAliveHint) return
        val coordinator: RealtimeCoordinator = realtimeCoordinator ?: return
        viewModelScope.launch {
            coordinator.backgroundGapOccurred.collect { gap ->
                if (!gap) return@collect
                coordinator.dismissBackgroundGap()
                val prefs: AppPreferences =
                    (mutablePreferencesState.value as? PreferencesReadState.Ready)?.preferences ?: AppPreferences()
                if (prefs.realtimeBackgroundKeepAlive || coordinator.backgroundKeepAliveEffective.value) {
                    return@collect
                }
                if (!keepAliveBubbleHintShown.compareAndSet(false, true)) {
                    return@collect
                }
                inAppAlertBus.emitTransient(
                    InAppAlertBannerEvent(
                        id = "bg_keepalive_hint",
                        channelId = CoreAlertChannels.REALTIME_KEEPALIVE,
                        title = "已自动补齐后台期间的实时记录",
                        body = "开启后台保活后可在后台持续接收聊天与日志。",
                        timestampEpochMillis = clock.now().toEpochMilli(),
                        importance = AlertImportance.Low,
                        systemRoute = SystemNotificationRoutes.REALTIME_SETTINGS,
                        actionLabel = "保活设置",
                    ),
                )
            }
        }
    }

    /** 偏好读取失败后重试：重新读取设置。 */
    fun retryPreferences() {
        readPreferences()
    }

    /** 退出当前实例的登录：清空内存凭证，本地档案中的令牌保留，会话回到 `NeedsLogin`，外壳显示登录页。 */
    fun logout() {
        mutablePendingPostSwitchTarget.value = null
        viewModelScope.launch {
            sessionController.logout()
        }
    }

    fun selectProfile(profileId: ProfileId) {
        if (mutablePendingPostSwitchTarget.value?.profileId != profileId.value) {
            mutablePendingPostSwitchTarget.value = null
        }
        viewModelScope.launch(dispatchers.io) {
            runCatching { sessionController.selectProfile(profileId) }
                .onFailure { error -> logger.warn("切换实例失败", error) }
        }
    }

    fun markNotificationRead(entryId: String) {
        viewModelScope.launch(dispatchers.io) {
            runCatching { notificationInboxStore.markRead(entryId) }
                .onFailure { error -> logger.warn("标记通知已读失败", error) }
        }
    }

    /**
     * 统一处理来自系统通知栏、应用内顶部横幅的通知点击事件（docs/ARCHITECTURE.md §10.2）。
     */
    fun handleNotificationTap(tap: NotificationTapAction) {
        tap.alertId?.let(::markNotificationRead)
        val appTarget: ApplicationNotificationTarget? = tap.appTarget
        if (appTarget != null) {
            handleNotificationTarget(target = appTarget)
            return
        }
        val currentId: String? = currentProfile.value?.id?.value
        val destination: Destination =
            when (tap.systemRoute) {
                SystemNotificationRoutes.PANEL_LOGS -> PanelLogs
                SystemNotificationRoutes.STORAGE -> LocalStorage(profileId = currentId)
                SystemNotificationRoutes.REALTIME_SETTINGS -> RealtimeSettings
                else -> Notifications()
            }
        mutableImmediateSystemDestination.value = destination
    }

    /**
     * 统一处理应用通知目标：同实例且已登录时直接跳转；跨实例或尚未登录时弹出确认框引导切换并打开。
     */
    fun handleNotificationTarget(
        target: ApplicationNotificationTarget,
        alertId: String? = null,
    ) {
        alertId?.let(::markNotificationRead)
        viewModelScope.launch {
            val profiles: List<BackendProfile> = savedProfiles.value.ifEmpty { profileStore.profiles.first() }
            val current: BackendProfile? = currentProfile.value ?: profileStore.currentProfile()
            val currentState: SessionState = sessionState.value
            if (currentState is SessionState.Ready && current?.id?.value == target.profileId) {
                val resolved: Destination? = modules.resolveNotification(target, target.profileId)
                if (resolved is AppDestination) {
                    mutableImmediateAppNavigation.value = resolved
                }
                return@launch
            }
            val targetProfile: BackendProfile? =
                profiles.firstOrNull { profile -> profile.id.value == target.profileId }
            mutableNotificationSwitchPrompt.value =
                CrossProfileNotificationPrompt(
                    target = target,
                    targetProfileName = targetProfile?.displayName.orEmpty(),
                    currentProfileName = if (currentState is SessionState.Ready) current?.displayName else null,
                    profileMissing = targetProfile == null,
                )
        }
    }

    /** 关闭跨实例通知提示弹窗。 */
    fun dismissNotificationPrompt() {
        mutableNotificationSwitchPrompt.value = null
    }

    /** 关闭“版本未经验证”弹窗并取消进行中的查新请求。 */
    fun dismissUnverifiedCorePrompt() {
        unverifiedCheckJob?.cancel()
        mutableUnverifiedCorePrompt.value = null
    }

    /** 在“版本未经验证”弹窗内重新拉起新版 MaiPanel 检查。 */
    fun retryUnverifiedCoreCheck() {
        val current: UnverifiedCoreUpdatePrompt = mutableUnverifiedCorePrompt.value ?: return
        triggerUnverifiedCoreUpdateCheck(current.serverCoreVersion)
    }

    /** 从“版本未经验证”弹窗直接进入新版本下载安装流程。 */
    fun startUpdateFromUnverifiedPrompt(candidate: AppUpdateCandidate) {
        unverifiedCheckJob?.cancel()
        mutableUnverifiedCorePrompt.value = null
        appUpdateCoordinator.startDownloadAndInstall(candidate)
    }

    private fun triggerUnverifiedCoreUpdateCheck(serverCoreVersion: String) {
        unverifiedCheckJob?.cancel()
        mutableUnverifiedCorePrompt.value =
            UnverifiedCoreUpdatePrompt(
                serverCoreVersion = serverCoreVersion,
                checking = true,
                checkResult = null,
            )
        unverifiedCheckJob =
            viewModelScope.launch {
                val result: AppUpdateCheckResult = appUpdateCoordinator.checkForServerCore(serverCoreVersion)
                mutableUnverifiedCorePrompt.value =
                    UnverifiedCoreUpdatePrompt(
                        serverCoreVersion = serverCoreVersion,
                        checking = false,
                        checkResult = result,
                    )
            }
    }

    /** 确认切换至通知来源实例并尝试自动登录，就绪后自动前往目标应用页。 */
    fun confirmSwitchToNotificationTarget(target: ApplicationNotificationTarget) {
        mutableNotificationSwitchPrompt.value = null
        mutablePendingPostSwitchTarget.value = target
        viewModelScope.launch(dispatchers.io) {
            runCatching { sessionController.selectProfile(ProfileId(target.profileId)) }
                .onFailure { error -> logger.warn("通知切换目标实例失败", error) }
        }
    }

    /** 取消等待登录完成后自动跳转的目标。 */
    fun cancelPendingPostSwitchTarget() {
        mutablePendingPostSwitchTarget.value = null
    }

    /** 目标实例进入 `Ready` 后消费待跳转目标并返回应打开的 [AppDestination]。 */
    fun consumePendingPostSwitchTarget(profileId: String): AppDestination? {
        val pending: ApplicationNotificationTarget = mutablePendingPostSwitchTarget.value ?: return null
        if (pending.profileId != profileId) return null
        mutablePendingPostSwitchTarget.value = null
        return modules.resolveNotification(pending, profileId) as? AppDestination
    }

    fun consumeImmediateAppNavigation() {
        mutableImmediateAppNavigation.value = null
    }

    fun consumeImmediateSystemDestination() {
        mutableImmediateSystemDestination.value = null
    }

    /**
     * 设置读取失败时主导航回退到缺省挂载，避免未捕获的读取异常终止应用；启动错误由
     * [preferencesState] 表达，界面显示可重试的启动错误页。
     */
    private fun handlePreferencesFailure(error: Throwable): Flow<List<ModuleDescriptor>> =
        if (error is IOException) {
            flowOf(resolveNavModules(moduleIds = emptyList(), modules = modules, customized = false))
        } else {
            throw error
        }

    private fun readPreferences() {
        preferencesJob?.cancel()
        mutablePreferencesState.value = PreferencesReadState.Loading
        preferencesJob =
            viewModelScope.launch {
                try {
                    preferencesStore.preferences.collect { preferences ->
                        mutablePreferencesState.value = PreferencesReadState.Ready(preferences)
                    }
                } catch (error: IOException) {
                    // 读取失败：界面显示可重试的启动错误，不显示看似已完成初始化的主界面。
                    logger.error("读取应用设置失败", error)
                    mutablePreferencesState.value = PreferencesReadState.Failed
                }
            }
    }

    private companion object {
        /** 没有当前实例时的导航保存键。 */
        private const val NO_PROFILE_KEY: String = ""
    }
}

/** 应用设置的读取状态（docs/ARCHITECTURE.md §8、§11.4）。 */
internal sealed interface PreferencesReadState {
    /** 正在读取；界面只显示中性启动外观。 */
    data object Loading : PreferencesReadState

    /** 读取完成；界面按读到的设置创建内容主题。 */
    data class Ready(
        val preferences: AppPreferences,
    ) : PreferencesReadState

    /** 读取失败；界面显示可重试的启动错误。 */
    data object Failed : PreferencesReadState
}

/** 没有活动会话时的条目级 ViewModel 存储键。 */
internal const val NO_SESSION_SCOPE: String = "no-session"

/**
 * 把设置里的主题风格映射为设计系统的主题风格（docs/ARCHITECTURE.md §8、§11.4）。
 *
 * 两个枚举各有两个取值，映射穷举；新增风格时编译器会在这里报错。
 */
internal fun themeStyleOf(style: ThemeStyle): MaiThemeStyle =
    when (style) {
        ThemeStyle.Original -> MaiThemeStyle.Original
        ThemeStyle.Millennium -> MaiThemeStyle.Millennium
    }

private object NoopNotificationInboxStore : NotificationInboxStore {
    override fun observeAll(): Flow<List<StoredNotificationEntry>> = emptyFlow()

    override fun observeUnreadCount(): Flow<Int> = emptyFlow()

    override suspend fun record(entry: StoredNotificationEntry) {}

    override suspend fun markRead(id: String) {}

    override suspend fun markAllRead() {}

    override suspend fun delete(id: String) {}

    override suspend fun clearRead() {}

    override suspend fun clearAll() {}
}

private object NoopAppUpdateCoordinator : AppUpdateCoordinator {
    override val snapshot: StateFlow<AppUpdateUiSnapshot> = MutableStateFlow(AppUpdateUiSnapshot())

    override fun checkManually() {}

    override fun checkSilentlyIfDue() {}

    override suspend fun checkForServerCore(serverCoreVersion: String): AppUpdateCheckResult =
        AppUpdateCheckResult.UpToDate(
            channel = AppUpdateChannel.Stable,
            latestVersionName = "",
            sourceMirrorName = "",
        )

    override fun presentCandidate(candidate: AppUpdateCandidate) {}

    override fun startDownloadAndInstall(candidate: AppUpdateCandidate) {}

    override fun retryInstallAfterPermission() {}

    override fun openInstallPermissionSettings(): Boolean = false

    override fun ignoreVersion(versionName: String) {}

    override fun dismissDialog() {}

    override fun clearLastResult() {}
}
