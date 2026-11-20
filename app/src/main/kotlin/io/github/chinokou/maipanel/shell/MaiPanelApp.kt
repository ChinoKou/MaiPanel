package io.github.chinokou.maipanel.shell

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.ViewModelStoreOwner
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.lock.LockState
import io.github.chinokou.maipanel.core.common.platform.BackgroundKeepAliveController
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.common.platform.UnlockGate
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.data.preferences.AppPreferences
import io.github.chinokou.maipanel.core.data.preferences.ThemeMode
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.designsystem.component.LocalMaiTopBarLeading
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.theme.MaiStartupTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.AppMenuController
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.LocalAppMenu
import io.github.chinokou.maipanel.core.navigation.LocalAppMenuTriggerFocus
import io.github.chinokou.maipanel.core.navigation.LocalBottomSheetAppearance
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.LocalSidePanelAppearance
import io.github.chinokou.maipanel.core.navigation.SimpleNavigation
import io.github.chinokou.maipanel.core.navigation.connection.ConnectionDestination
import io.github.chinokou.maipanel.core.navigation.decoratedEntries
import io.github.chinokou.maipanel.core.navigation.rememberMaiSceneStrategies
import io.github.chinokou.maipanel.core.navigation.rememberSimpleNavigation
import io.github.chinokou.maipanel.core.navigation.settings.About
import io.github.chinokou.maipanel.core.navigation.settings.Settings
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.ui.export.LocalTextDocumentExporter
import io.github.chinokou.maipanel.core.ui.export.rememberTextDocumentExporter
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.core.ui.link.rememberLinkOpener
import io.github.chinokou.maipanel.core.ui.platform.LocalBackgroundKeepAliveController
import io.github.chinokou.maipanel.core.ui.platform.PreviewBackgroundKeepAliveController
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.core.ui.secure.ProvideSecureWindow
import io.github.chinokou.maipanel.core.ui.secure.SecureWindow
import io.github.chinokou.maipanel.diagnostics.LocalBenchmarkRunner
import io.github.chinokou.maipanel.diagnostics.benchmarkEntry
import io.github.chinokou.maipanel.feature.connection.ui.maintenance.ConnectionMaintenanceHost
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
    backgroundKeepAliveController: BackgroundKeepAliveController = remember { PreviewBackgroundKeepAliveController() },
    pendingNotificationTarget: String? = null,
    onNotificationNavHandled: () -> Unit = {},
) {
    val preferencesState by shellViewModel.preferencesState.collectAsStateWithLifecycle()
    when (val read: PreferencesReadState = preferencesState) {
        PreferencesReadState.Loading -> {
            // 设置尚未读出：只有中性启动外观，不按默认设置构造看似已初始化的界面。
            MaiStartupTheme {
                StartupPage(modifier = modifier.fillMaxSize())
            }
        }

        PreferencesReadState.Failed -> {
            MaiStartupTheme {
                StartupFailurePage(
                    onRetry = shellViewModel::retryPreferences,
                    modifier = modifier.fillMaxSize(),
                )
            }
        }

        is PreferencesReadState.Ready -> {
            LoadedShell(
                preferences = read.preferences,
                shellViewModel = shellViewModel,
                appViewModel = appViewModel,
                unlockGate = unlockGate,
                backgroundKeepAliveController = backgroundKeepAliveController,
                pendingNotificationTarget = pendingNotificationTarget,
                onNotificationNavHandled = onNotificationNavHandled,
                modifier = modifier,
            )
        }
    }
}

/** 读到设置之后的外壳：内容主题按读到的风格与明暗创建。 */
@Composable
private fun LoadedShell(
    preferences: AppPreferences,
    shellViewModel: ShellViewModel,
    appViewModel: AppViewModel,
    unlockGate: UnlockGate,
    backgroundKeepAliveController: BackgroundKeepAliveController,
    pendingNotificationTarget: String?,
    onNotificationNavHandled: () -> Unit,
    modifier: Modifier,
) {
    val navModules by shellViewModel.navModules.collectAsStateWithLifecycle()
    val lockState by shellViewModel.lockState.collectAsStateWithLifecycle()
    val sessionState by shellViewModel.sessionState.collectAsStateWithLifecycle()
    val signedInProfile by shellViewModel.signedInProfile.collectAsStateWithLifecycle()
    val profileKey by shellViewModel.profileKey.collectAsStateWithLifecycle()
    val sessionId by shellViewModel.sessionId.collectAsStateWithLifecycle()
    val lockStartupFailed by shellViewModel.lockStartupFailed.collectAsStateWithLifecycle()
    val maintenanceState by shellViewModel.connectionMaintenance.state.collectAsStateWithLifecycle()
    // 配置向导完成后回到来源实例的编辑页显示结果：结果跨过 session id 的变化仍保留在维护状态里。
    val wizardReturnProfileId: String? = maintenanceState.targetProfileId.takeIf { maintenanceState.wizardCompleted }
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
            LocalBackgroundKeepAliveController provides backgroundKeepAliveController,
            LocalTextDocumentExporter provides rememberTextDocumentExporter(),
            LocalSidePanelAppearance provides shellSidePanelAppearance(),
            LocalBottomSheetAppearance provides shellBottomSheetAppearance(themeStyle),
        ) {
            LockSecureWindow(lockEnabled = preferences.appLockEnabled) {
                ConnectionMaintenanceHost(
                    controller = shellViewModel.connectionMaintenance,
                    targetProfileId = profileKey.ifEmpty { null },
                ) {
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
                                        lockState = lockState,
                                        wizardReturnProfileId = wizardReturnProfileId,
                                        onWizardReturnHandled = shellViewModel.connectionMaintenance::consumeWizardReturn,
                                        pendingNotificationTarget = pendingNotificationTarget,
                                        onNotificationNavHandled = onNotificationNavHandled,
                                        onLogout = shellViewModel::logout,
                                    )
                                }
                            },
                            connectionContent = {
                                ConnectionContent(
                                    installers = shellViewModel.entryInstallers,
                                    appViewModel = appViewModel,
                                    lockState = lockState,
                                )
                            },
                        )
                    }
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
    // 呈现种类改变时整页移动 16dp 并从 0.98 放大；数据刷新与轮询只更新内容，不触发整页运动。
    val contentTransform: ContentTransform = shellContentTransform()
    AnimatedContent(
        targetState = page,
        transitionSpec = { contentTransform },
        label = "shellContent",
    ) { target: ShellContent ->
        when (target) {
            ShellContent.MainShell -> {
                val currentProfile: BackendProfile? = profile
                if (currentProfile == null) {
                    // 会话关闭后出场内容不再访问档案，只保留底色直到转场结束。
                    Box(modifier = Modifier.fillMaxSize().background(MaiColor.background))
                } else {
                    holder.SaveableStateProvider(currentProfile.id.value) {
                        key(currentProfile.id) { mainContent(currentProfile) }
                    }
                }
            }

            ShellContent.ConnectionGate -> {
                connectionContent()
            }
        }
    }
}

/** 连接与主界面之间的转场：移动 16dp、缩放 0.98 到 1，辅以透明度。 */
@Composable
private fun shellContentTransform(): ContentTransform {
    val slideSpec = tween<IntOffset>(durationMillis = MaiMotion.medium, easing = MaiMotion.mediumEasing)
    val fadeSpec = tween<Float>(durationMillis = MaiMotion.medium, easing = MaiMotion.mediumEasing)
    val shiftPx: Int = with(LocalDensity.current) { MaiShellMotion.SHIFT_DP.dp.roundToPx() }
    return fadeIn(animationSpec = fadeSpec) +
        scaleIn(animationSpec = fadeSpec, initialScale = MaiShellMotion.START_SCALE) +
        slideInVertically(animationSpec = slideSpec) { shiftPx } togetherWith
        fadeOut(animationSpec = fadeSpec) + scaleOut(animationSpec = fadeSpec, targetScale = MaiShellMotion.START_SCALE)
}

/**
 * 非 `Ready` 状态的导航：以 `ConnectionGate` 为起始 key 的单条 back stack。
 *
 * 连接流程的根页面同样提供左侧应用菜单：被删除或暂时连不上的实例需要在这里进入实例管理补充连接信息。
 * 普通二级页面只提供返回，导航部件只在根页面出现。
 *
 * @param installers 各 feature 的条目注册。
 * @param appViewModel Activity 级的会话存储持有者。
 * @param lockState 应用锁状态；锁定时关闭应用菜单。
 */
@Composable
private fun ConnectionContent(
    installers: Set<EntryInstaller>,
    appViewModel: AppViewModel,
    lockState: LockState,
) {
    // 连接流程的导航与 ViewModel 只随连接流程本身存在。登录会创建实例并切换当前实例，
    // 若这里跟随实例 id，新建实例时登录页会重建，正在进行的握手会被取消。
    val navigation: SimpleNavigation =
        rememberSimpleNavigation(profileKey = CONNECTION_SCOPE_KEY, start = ConnectionDestination.ConnectionGate)
    val provider =
        remember(installers) {
            val production =
                entryProvider<NavKey> {
                    installers.forEach { installer -> installer.install(this) }
                }
            val decorated: (NavKey) -> androidx.navigation3.runtime.NavEntry<NavKey> = { key ->
                val productionEntry: androidx.navigation3.runtime.NavEntry<NavKey> = production(key)
                val sceneEntry: androidx.navigation3.runtime.NavEntry<NavKey> =
                    benchmarkEntry(key, productionEntry) { navigation.currentEntry }
                androidx.navigation3.runtime.NavEntry(
                    key = key,
                    contentKey = sceneEntry.contentKey,
                    metadata = sceneEntry.metadata,
                ) { sceneEntry.Content() }
            }
            decorated
        }
    // 连接流程的 ViewModel 只随连接流程本身存在。登录成功会在握手期间创建会话、切换会话 id；
    // 若这里跟随会话 id，登录页的 ViewModel 会在握手进行中被清除，连接停在 Connecting。
    val scopeKey: String = CONNECTION_SCOPE_KEY
    val storeOwner: ViewModelStoreOwner =
        remember(scopeKey) { viewModelStoreOwnerOf(appViewModel.storeFor(scopeKey)) }
    val entries =
        navigation.decoratedEntries(
            entryProvider = provider,
            viewModelStoreOwner = storeOwner,
            viewModelScopeKey = scopeKey,
        )
    val sceneStrategies = rememberMaiSceneStrategies()
    CompositionLocalProvider(LocalMaiNavigator provides navigation) {
        val appMenu: AppMenuController? = LocalAppMenu.current
        AppMenuHost(
            selectedItem = appMenuItemFor(navigation.currentEntry),
            menuEnabled = lockState == LockState.Unlocked,
            onOpenSettings = { navigation.navigate(Settings) },
            onOpenProfiles = { navigation.navigate(ConnectionDestination.ProfileList) },
            onOpenAbout = { navigation.navigate(About) },
            modifier = Modifier.fillMaxSize(),
        ) {
            // 连接流程的根页面在顶栏放应用菜单入口；普通二级页面只提供返回。
            val rootPage: Boolean = navigation.currentEntry == ConnectionDestination.ConnectionGate
            val triggerFocus: FocusRequester? = LocalAppMenuTriggerFocus.current
            val menuButton: (@Composable () -> Unit)? =
                if (appMenu != null && rootPage) {
                    {
                        MaiIconButton(
                            icon = MaiIcons.Navigation.menu,
                            contentDescription = stringResource(R.string.shell_open_app_menu),
                            onClick = { appMenu.open() },
                            modifier = triggerFocus?.let { focus -> Modifier.focusRequester(focus) } ?: Modifier,
                        )
                    }
                } else {
                    null
                }
            CompositionLocalProvider(LocalMaiTopBarLeading provides menuButton) {
                val sceneTransition = instantSceneTransition<NavKey>()
                NavDisplay(
                    entries = entries,
                    onBack = { navigation.goBack() },
                    sceneStrategies = sceneStrategies,
                    transitionSpec = sceneTransition,
                    popTransitionSpec = sceneTransition,
                    modifier = Modifier.fillMaxSize().background(MaiColor.background),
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

/**
 * 读取设置失败时的启动错误页：说明原因并提供重试，应用锁门禁同时生效。
 *
 * 读取失败不显示主界面：没有读到的设置就无法确定主题、语言与应用锁，直接进入内容会让用户在一个
 * 看似已完成初始化的界面上看到错误的外观。
 */
@Composable
private fun StartupFailurePage(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
            MaiText(
                text = stringResource(R.string.shell_startup_failed_title),
                role = MaiTextRole.Title,
            )
            Spacer(modifier = Modifier.height(MaiSpacing.page))
            MaiText(
                text = stringResource(R.string.shell_startup_failed_message),
                role = MaiTextRole.Body,
                tone = MaiTextTone.Secondary,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite },
            )
            Spacer(modifier = Modifier.height(MaiSpacing.page))
            MaiButton(
                text = stringResource(R.string.shell_startup_retry),
                onClick = onRetry,
                modifier = Modifier.testTag(STARTUP_RETRY_TAG),
            )
        }
    }
}

/** 启动失败页重试按钮的稳定标记。 */
internal const val STARTUP_RETRY_TAG: String = "shell-startup-retry"

/** 连接流程的 ViewModel 作用域，不随登录过程中创建的会话 id 变化。 */
private const val CONNECTION_SCOPE_KEY: String = "connection"
