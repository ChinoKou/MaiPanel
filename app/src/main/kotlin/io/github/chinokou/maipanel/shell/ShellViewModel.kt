package io.github.chinokou.maipanel.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.platform.InAppAlertBannerEvent
import io.github.chinokou.maipanel.core.common.platform.InAppAlertBus
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileStore
import io.github.chinokou.maipanel.core.data.panel.home.NotificationInboxStore
import io.github.chinokou.maipanel.core.data.panel.home.StoredNotificationEntry
import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.data.panel.settings.PreferencesStore
import io.github.chinokou.maipanel.core.data.panel.settings.ThemeStyle
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.apps.AppDefaultOrder
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.navigation.apps.resolveNavModules
import io.github.chinokou.maipanel.core.navigation.search.GlobalSearchSource
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.feature.panel.connection.ui.maintenance.ConnectionMaintenanceController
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
import javax.inject.Inject

/**
 * 应用外壳的状态来源（docs/ARCHITECTURE.md §10.1、§10.3 第 5 条）。
 *
 * 由 `MainActivity` 以 `by viewModels()` 取得并传给 `MaiPanelApp`：外壳不依赖 `hiltViewModel()`
 * 的 entry 装饰器，多绑定集合经构造参数注入。会话状态、会话 id、当前实例与偏好都是
 * 只读的 `StateFlow`；冷启动连接在 `init` 中执行一次，Activity 重建时同一实例被复用。
 *
 * @param sessionController 会话状态机。
 * @param profileStore 实例档案。
 * @param preferencesStore 应用设置。
 * @param installers 各 feature 的条目注册。
 * @param moduleDescriptors 全部模块的稳定描述。
 */
@HiltViewModel
internal class ShellViewModel
    @Inject
    constructor(
        private val sessionController: SessionController,
        private val profileStore: ProfileStore,
        private val preferencesStore: PreferencesStore,
        installers: Set<@JvmSuppressWildcards EntryInstaller>,
        moduleDescriptors: Set<@JvmSuppressWildcards ModuleDescriptor>,
        private val logger: Logger,
        val dispatchers: AppDispatchers,
        /** 服务器维护的稳定执行者，由应用内容根交给维护宿主（docs/ARCHITECTURE.md §6.3）。 */
        val connectionMaintenance: ConnectionMaintenanceController,
        searchSources: Set<@JvmSuppressWildcards GlobalSearchSource>,
        val inAppAlertBus: InAppAlertBus,
        private val notificationInboxStore: NotificationInboxStore,
    ) : ViewModel() {
        internal constructor(
            sessionController: SessionController,
            profileStore: ProfileStore,
            preferencesStore: PreferencesStore,
            installers: Set<EntryInstaller>,
            moduleDescriptors: Set<ModuleDescriptor>,
            logger: Logger,
            dispatchers: AppDispatchers,
            connectionMaintenance: ConnectionMaintenanceController,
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
        )

        /** 各 feature 与宿主分发的条目注册。 */
        val entryInstallers: Set<EntryInstaller> = installers

        /** 供全局搜索聚合的可导航设置及模块入口。 */
        val globalSearchSources: Set<GlobalSearchSource> = searchSources

        /** 当前全部已保存的实例档案，用于全局搜索切换实例。 */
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

        /**
         * 底栏挂载的模块，按设置里的顺序（docs/ARCHITECTURE.md §10.2）。
         *
         * 读取时按注册表校验：未登记、不可挂载、重复与超过上限的标识被忽略，界面按剩余项显示。
         * 首页固定在最前，不在这个列表里。
         */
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

        /** 已登录的实例档案；只在 `Ready` 时给出非 null 值。 */
        val signedInProfile: StateFlow<BackendProfile?> =
            combine(sessionState, currentProfile) { state, profile ->
                if (state is SessionState.Ready) profile else null
            }.stateIn(scope = viewModelScope, started = SharingStarted.Eagerly, initialValue = null)

        private val mutablePreferencesState: MutableStateFlow<PreferencesReadState> = MutableStateFlow(PreferencesReadState.Loading)

        /** 应用设置的读取状态：只有 [PreferencesReadState.Ready] 才按读到的设置创建内容主题。 */
        val preferencesState: StateFlow<PreferencesReadState> = mutablePreferencesState.asStateFlow()

        private var preferencesJob: Job? = null

        init {
            readPreferences()
            viewModelScope.launch {
                val profile: BackendProfile? = profileStore.currentProfile()
                if (profile?.autoLogin == true && sessionController.state.value is SessionState.NoProfile) {
                    sessionController.connect()
                }
            }
        }

        /** 偏好读取失败后重试：重新读取设置。 */
        fun retryPreferences() {
            readPreferences()
        }

        /** 退出当前实例的登录：清空内存凭证，本地档案中的令牌保留，会话回到 `NeedsLogin`，外壳显示登录页。 */
        fun logout() {
            viewModelScope.launch {
                sessionController.logout()
            }
        }

        fun selectProfile(profileId: ProfileId) {
            viewModelScope.launch(dispatchers.io) {
                runCatching { sessionController.selectProfile(profileId) }
                    .onFailure { error -> logger.warn("全局搜索切换实例失败", error) }
            }
        }

        fun markNotificationRead(entryId: String) {
            viewModelScope.launch(dispatchers.io) {
                runCatching { notificationInboxStore.markRead(entryId) }
                    .onFailure { error -> logger.warn("标记通知已读失败", error) }
            }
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
