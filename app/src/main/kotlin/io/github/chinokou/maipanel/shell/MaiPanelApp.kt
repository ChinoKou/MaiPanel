package io.github.chinokou.maipanel.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.ViewModelStoreOwner
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.lock.LockState
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.common.platform.UnlockGate
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.data.preferences.ThemeMode
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.SimpleNavigation
import io.github.chinokou.maipanel.core.navigation.connection.ConnectionDestination
import io.github.chinokou.maipanel.core.navigation.decoratedEntries
import io.github.chinokou.maipanel.core.navigation.rememberMaiSceneStrategies
import io.github.chinokou.maipanel.core.navigation.rememberSimpleNavigation
import io.github.chinokou.maipanel.core.navigation.settings.Settings
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.core.ui.link.rememberLinkOpener
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.core.ui.secure.ProvideSecureWindow
import io.github.chinokou.maipanel.core.ui.secure.SecureWindow
import io.github.chinokou.maipanel.diagnostics.LocalBenchmarkRunner
import io.github.chinokou.maipanel.diagnostics.benchmarkEntry
import androidx.lifecycle.viewmodel.ViewModelStoreOwner as viewModelStoreOwnerOf

/**
 * 应用外壳（docs/ARCHITECTURE.md §10.1、§9.2、§11.3）。
 *
 * 按 [LockState] 与 [SessionState] 选择显示内容：偏好未读出时只有启动页；锁定时锁定页覆盖在内容
 * 之上（内容仍在组合中，离开组合会清除条目级 ViewModel）；`Ready` 且已登录时显示 [MainShell]，
 * 其余状态显示以 `ConnectionGate` 为起始 key 的导航。应用锁开启期间整个内容包在 `SecureWindow`
 * 中，`LocalUnlockGate` 与 `LocalLinkOpener` 在外层提供，两种状态都能用。
 *
 * @param shellViewModel 外壳状态来源。
 * @param appViewModel 按会话 id 持有条目级 ViewModel 的存储。
 * @param unlockGate 解锁入口；需要 Activity，不经 Hilt 提供。
 * @param modifier 修饰符。
 */
@Composable
internal fun MaiPanelApp(
    shellViewModel: ShellViewModel,
    appViewModel: AppViewModel,
    unlockGate: UnlockGate,
    modifier: Modifier = Modifier,
) {
    val preferences by shellViewModel.preferences.collectAsStateWithLifecycle()
    val navModules by shellViewModel.navModules.collectAsStateWithLifecycle()
    val lockState by shellViewModel.lockState.collectAsStateWithLifecycle()
    val sessionState by shellViewModel.sessionState.collectAsStateWithLifecycle()
    val signedInProfile by shellViewModel.signedInProfile.collectAsStateWithLifecycle()
    val profileKey by shellViewModel.profileKey.collectAsStateWithLifecycle()
    val sessionId by shellViewModel.sessionId.collectAsStateWithLifecycle()
    val lockStartupFailed by shellViewModel.lockStartupFailed.collectAsStateWithLifecycle()
    val darkTheme: Boolean =
        when (preferences.themeMode) {
            ThemeMode.System -> isSystemInDarkTheme()
            ThemeMode.Light -> false
            ThemeMode.Dark -> true
        }
    val themeStyle: MaiThemeStyle = themeStyleOf(preferences.themeStyle)
    val diagnostics = LocalBenchmarkRunner.current
    val configuration = LocalConfiguration.current
    val liveAvailable: Boolean = sessionState is SessionState.Ready
    val sessionEditing: Boolean = sessionState is SessionState.SetupRequired
    SideEffect {
        diagnostics?.updateEnvironment(
            themeStyle.name,
            configuration.locales.toLanguageTags(),
            liveAvailable,
            darkTheme,
            sessionEditing = sessionEditing,
        )
    }
    MaiTheme(style = themeStyle, darkTheme = darkTheme, dynamicColor = preferences.dynamicColor) {
        CompositionLocalProvider(
            LocalUnlockGate provides unlockGate,
            LocalLinkOpener provides rememberLinkOpener(),
        ) {
            LockSecureWindow(lockEnabled = preferences.appLockEnabled) {
                ShellLayout(
                    overlay = shellOverlayFor(lockState = lockState),
                    availability = shellViewModel.lockAvailability,
                    startupFailed = lockStartupFailed,
                    onRetryStartup = shellViewModel::retryLockStartup,
                    onDisableLock = shellViewModel::disableLock,
                    modifier = modifier,
                ) {
                    ShellContentHost(
                        page =
                            shellContentFor(
                                sessionState = sessionState,
                                hasSignedInProfile = signedInProfile != null,
                            ),
                        profile = signedInProfile,
                        mainContent = { profile: BackendProfile ->
                            val currentSessionId: String? = sessionId
                            if (currentSessionId != null) {
                                MainShell(
                                    profile = profile,
                                    sessionId = currentSessionId,
                                    installers = shellViewModel.entryInstallers,
                                    modules = shellViewModel.modules,
                                    navModules = navModules,
                                    unverified =
                                        (sessionState as? SessionState.Ready)?.compatibility == CoreSupport.Unverified,
                                    appViewModel = appViewModel,
                                    dispatchers = shellViewModel.dispatchers,
                                    themeStyle = themeStyle,
                                )
                            }
                        },
                        connectionContent = {
                            ConnectionContent(
                                profileKey = profileKey,
                                sessionId = sessionId,
                                installers = shellViewModel.entryInstallers,
                                appViewModel = appViewModel,
                            )
                        },
                    )
                }
            }
        }
    }
}

/**
 * 覆盖在外壳内容之上的层。
 *
 * [ShellLayout] 用两个 `if` 分别判断 [Startup] 与 [Locked]；新增取值时必须同步修改 [ShellLayout]，
 * 否则覆盖层不会渲染，且编译器不会像 `when` 穷举那样报错。
 */
internal enum class ShellOverlay {
    /** 偏好尚未读出：只有启动页。 */
    Startup,

    /** 已锁定：锁定页覆盖在内容之上。 */
    Locked,

    /** 没有覆盖层。 */
    None,
}

/** 按锁定状态选择覆盖层。 */
internal fun shellOverlayFor(lockState: LockState): ShellOverlay =
    when (lockState) {
        LockState.Initializing -> ShellOverlay.Startup
        LockState.Locked -> ShellOverlay.Locked
        LockState.Unlocked -> ShellOverlay.None
    }

/** 内容区的两种形态。 */
internal enum class ShellContent {
    /** 已登录的主界面。 */
    MainShell,

    /** 非 `Ready` 状态的连接与登录流程。 */
    ConnectionGate,
}

/** 按会话状态与登录档案选择内容区。 */
internal fun shellContentFor(
    sessionState: SessionState,
    hasSignedInProfile: Boolean,
): ShellContent =
    if (sessionState is SessionState.Ready && hasSignedInProfile) {
        ShellContent.MainShell
    } else {
        ShellContent.ConnectionGate
    }

/**
 * 外壳的覆盖层布局：内容始终在组合中，覆盖层盖在上面。
 *
 * @param overlay 覆盖层。
 * @param availability 设备解锁能力。
 * @param startupFailed 偏好读取失败。
 * @param onRetryStartup 重试读取偏好。
 * @param onDisableLock 关闭应用锁。
 * @param modifier 修饰符。
 * @param content 内容区。
 */
@Composable
internal fun ShellLayout(
    overlay: ShellOverlay,
    availability: LockAvailability,
    startupFailed: Boolean,
    onRetryStartup: () -> Unit,
    onDisableLock: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier.fillMaxSize()) {
        val covered: Boolean = overlay != ShellOverlay.None
        Box(modifier = if (covered) Modifier.clearAndSetSemantics {} else Modifier) { content() }
        if (overlay == ShellOverlay.Startup) {
            StartupPage(modifier = Modifier.fillMaxSize())
        }
        if (overlay == ShellOverlay.Locked) {
            BackHandler(enabled = true) {}
            AppLock(
                availability = availability,
                startupFailed = startupFailed,
                onRetryStartup = onRetryStartup,
                onDisableLock = onDisableLock,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * 应用锁开启期间把内容包在 [SecureWindow] 中（docs/ARCHITECTURE.md §9.2 第 2 条）。
 *
 * 窗口标志在进入组合的第一帧设置；预览与测试没有 Activity 时 `ProvideSecureWindow` 提供 null
 * 控制器，`SecureWindow` 在预览中只显示内容。
 */
@Composable
internal fun LockSecureWindow(
    lockEnabled: Boolean,
    content: @Composable () -> Unit,
) {
    ProvideSecureWindow {
        if (lockEnabled) {
            SecureWindow(content = content)
        } else {
            content()
        }
    }
}

/** 按实例档案保存 `MainShell` 的导航状态（docs/ARCHITECTURE.md §10.3 第 5 条）。 */
@Composable
internal fun ShellContentHost(
    page: ShellContent,
    profile: BackendProfile?,
    mainContent: @Composable (BackendProfile) -> Unit,
    connectionContent: @Composable () -> Unit,
) {
    val holder = rememberSaveableStateHolder()
    when (page) {
        ShellContent.MainShell -> {
            val currentProfile: BackendProfile = profile ?: error("MainShell 需要已登录的实例档案")
            holder.SaveableStateProvider(currentProfile.id.value) {
                key(currentProfile.id) { mainContent(currentProfile) }
            }
        }

        ShellContent.ConnectionGate -> {
            connectionContent()
        }
    }
}

/** 非 `Ready` 状态的导航：以 `ConnectionGate` 为起始 key 的单条 back stack。 */
@Composable
private fun ConnectionContent(
    profileKey: String,
    sessionId: String?,
    installers: Set<EntryInstaller>,
    appViewModel: AppViewModel,
) {
    val navigation: SimpleNavigation =
        rememberSimpleNavigation(profileKey = profileKey, start = ConnectionDestination.ConnectionGate)
    val provider =
        remember(installers) {
            val production =
                entryProvider<NavKey> {
                    installers.forEach { installer -> installer.install(this) }
                }
            val decorated: (NavKey) -> androidx.navigation3.runtime.NavEntry<NavKey> = { key ->
                benchmarkEntry(key, production(key)) { navigation.currentEntry }
            }
            decorated
        }
    val scopeKey: String = sessionId ?: NO_SESSION_SCOPE
    val storeOwner: ViewModelStoreOwner =
        remember(scopeKey) { viewModelStoreOwnerOf(appViewModel.storeFor(scopeKey)) }
    val entries =
        navigation.decoratedEntries(
            entryProvider = provider,
            viewModelStoreOwner = storeOwner,
            viewModelScopeKey = scopeKey,
        )
    val sceneStrategies = rememberMaiSceneStrategies()
    val topLevels: Set<Destination> = setOf(ConnectionDestination.ConnectionGate)
    CompositionLocalProvider(LocalMaiNavigator provides navigation) {
        Box(modifier = Modifier.fillMaxSize()) {
            NavDisplay(
                entries = entries,
                onBack = { navigation.goBack() },
                sceneStrategies = sceneStrategies,
                transitionSpec = maiScreenTransition(topLevels = topLevels),
                popTransitionSpec = maiScreenPopTransition(topLevels = topLevels),
                modifier = Modifier.fillMaxSize(),
            )
            if (navigation.currentEntry == ConnectionDestination.ConnectionGate) {
                MaiIconButton(
                    icon = MaiIcons.Navigation.settings,
                    contentDescription = stringResource(R.string.benchmark_open_settings),
                    onClick = { navigation.navigate(Settings) },
                    modifier = Modifier.align(Alignment.TopEnd).padding(MaiSpacing.page),
                )
            }
        }
    }
}

/** 启动页：应用名与进度指示。 */
@Composable
private fun StartupPage(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MaiColor.background,
        contentColor = MaiColor.content,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(MaiSpacing.page),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            MaiText(text = stringResource(R.string.app_name), role = MaiTextRole.Title)
            Spacer(modifier = Modifier.height(MaiSpacing.page))
            CircularProgressIndicator(color = MaiColor.content)
            Spacer(modifier = Modifier.height(MaiSpacing.page))
            MaiText(
                text = stringResource(R.string.shell_startup_message),
                role = MaiTextRole.Body,
                tone = MaiTextTone.Secondary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}
