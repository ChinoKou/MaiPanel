package io.github.chinokou.maipanel.shell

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.platform.ApplicationNotificationTarget
import io.github.chinokou.maipanel.core.common.platform.BackgroundKeepAliveController
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.data.panel.settings.ThemeMode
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
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.AppMenuController
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.LocalAppMenu
import io.github.chinokou.maipanel.core.navigation.LocalAppMenuTriggerFocus
import io.github.chinokou.maipanel.core.navigation.LocalBottomSheetAppearance
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.LocalSidePanelAppearance
import io.github.chinokou.maipanel.core.navigation.MaiNavDisplay
import io.github.chinokou.maipanel.core.navigation.MaiPageHost
import io.github.chinokou.maipanel.core.navigation.SimpleNavigation
import io.github.chinokou.maipanel.core.navigation.connection.ConnectionDestination
import io.github.chinokou.maipanel.core.navigation.decoratedEntries
import io.github.chinokou.maipanel.core.navigation.rememberMaiSceneStrategies
import io.github.chinokou.maipanel.core.navigation.rememberSimpleNavigation
import io.github.chinokou.maipanel.core.navigation.settings.About
import io.github.chinokou.maipanel.core.navigation.settings.LocalStorage
import io.github.chinokou.maipanel.core.navigation.settings.Settings
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.ui.export.LocalTextDocumentExporter
import io.github.chinokou.maipanel.core.ui.export.rememberTextDocumentExporter
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.core.ui.link.rememberLinkOpener
import io.github.chinokou.maipanel.core.ui.platform.LocalBackgroundKeepAliveController
import io.github.chinokou.maipanel.core.ui.platform.PreviewBackgroundKeepAliveController
import io.github.chinokou.maipanel.feature.panel.connection.ui.maintenance.ConnectionMaintenanceHost
import io.github.chinokou.maipanel.platform.background.NotificationTapAction
import androidx.lifecycle.viewmodel.ViewModelStoreOwner as viewModelStoreOwnerOf

/**
 * 应用外壳（docs/ARCHITECTURE.md §10.1、§11.3）。
 *
 * 按 [PreferencesReadState] 与 [SessionState] 选择显示内容：偏好未读出时只有启动页；`Ready` 且已登录时
 * 显示 [MainShell]，其余状态显示以 `ConnectionGate` 为起始 key 的导航。`LocalLinkOpener` 等宿主服务
 * 在外层提供，两种状态都能用。
 *
 * @param shellViewModel 外壳状态来源。
 * @param appViewModel 按会话 id 持有条目级 ViewModel 的存储。
 * @param modifier 修饰符。
 */
@Composable
internal fun MaiPanelApp(
    shellViewModel: ShellViewModel,
    appViewModel: AppViewModel,
    modifier: Modifier = Modifier,
    backgroundKeepAliveController: BackgroundKeepAliveController = remember { PreviewBackgroundKeepAliveController() },
    pendingNotificationTarget: ApplicationNotificationTarget? = null,
    pendingNotificationTap: NotificationTapAction? = null,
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
                backgroundKeepAliveController = backgroundKeepAliveController,
                pendingNotificationTarget = pendingNotificationTarget,
                pendingNotificationTap = pendingNotificationTap,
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
    backgroundKeepAliveController: BackgroundKeepAliveController,
    pendingNotificationTarget: ApplicationNotificationTarget?,
    pendingNotificationTap: NotificationTapAction?,
    onNotificationNavHandled: () -> Unit,
    modifier: Modifier,
) {
    val navModules by shellViewModel.navModules.collectAsStateWithLifecycle()
    val sessionState by shellViewModel.sessionState.collectAsStateWithLifecycle()
    val signedInProfile by shellViewModel.signedInProfile.collectAsStateWithLifecycle()
    val savedProfiles by shellViewModel.savedProfiles.collectAsStateWithLifecycle()
    val profileKey by shellViewModel.profileKey.collectAsStateWithLifecycle()
    val sessionId by shellViewModel.sessionId.collectAsStateWithLifecycle()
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
    MaiTheme(style = themeStyle, darkTheme = darkTheme, dynamicColor = preferences.dynamicColor) {
        CompositionLocalProvider(
            LocalLinkOpener provides rememberLinkOpener(),
            LocalBackgroundKeepAliveController provides backgroundKeepAliveController,
            LocalTextDocumentExporter provides rememberTextDocumentExporter(),
            LocalSidePanelAppearance provides shellSidePanelAppearance(),
            LocalBottomSheetAppearance provides shellBottomSheetAppearance(themeStyle),
        ) {
            ConnectionMaintenanceHost(
                controller = shellViewModel.connectionMaintenance,
                targetProfileId = profileKey.ifEmpty { null },
            ) {
                Box(modifier = modifier.fillMaxSize()) {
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
                                    wizardReturnProfileId = wizardReturnProfileId,
                                    onWizardReturnHandled = shellViewModel.connectionMaintenance::consumeWizardReturn,
                                    pendingNotificationTarget = pendingNotificationTarget,
                                    pendingNotificationTap = pendingNotificationTap,
                                    onNotificationNavHandled = onNotificationNavHandled,
                                    onLogout = shellViewModel::logout,
                                    searchSources = shellViewModel.globalSearchSources,
                                    savedProfiles = savedProfiles,
                                    onSelectProfile = shellViewModel::selectProfile,
                                    inAppAlertBus = shellViewModel.inAppAlertBus,
                                    onMarkNotificationRead = shellViewModel::markNotificationRead,
                                )
                            }
                        },
                        connectionContent = {
                            ConnectionContent(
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

/** 按实例档案保存 `MainShell` 的导航状态（docs/ARCHITECTURE.md §10.3 第 5 条）。 */
@Composable
internal fun ShellContentHost(
    page: ShellContent,
    profile: BackendProfile?,
    mainContent: @Composable (BackendProfile) -> Unit,
    connectionContent: @Composable () -> Unit,
) {
    val holder = rememberSaveableStateHolder()
    MaiPageHost(
        targetState = page,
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

/**
 * 非 `Ready` 状态的导航：以 `ConnectionGate` 为起始 key 的单条 back stack。
 *
 * 连接流程的根页面同样提供左侧应用菜单：被删除或暂时连不上的实例需要在这里进入实例管理补充连接信息。
 * 普通二级页面只提供返回，导航部件只在根页面出现。
 *
 * @param installers 各 feature 的条目注册。
 * @param appViewModel Activity 级的会话存储持有者。
 */
@Composable
private fun ConnectionContent(
    installers: Set<EntryInstaller>,
    appViewModel: AppViewModel,
) {
    // 连接流程的导航与 ViewModel 只随连接流程本身存在。登录会创建实例并切换当前实例，
    // 若这里跟随实例 id，新建实例时登录页会重建，正在进行的握手会被取消。
    val navigation: SimpleNavigation =
        rememberSimpleNavigation(profileKey = CONNECTION_SCOPE_KEY, start = ConnectionDestination.ConnectionGate)
    val provider =
        remember(installers) {
            entryProvider<NavKey>(
                fallback = { key ->
                    androidx.navigation3.runtime.NavEntry(key) {
                        UnavailableModuleScreen(
                            moduleId = key.toString(),
                            onBack = {
                                if (!navigation.goBack()) {
                                    navigation.popToStart()
                                }
                            },
                        )
                    }
                },
            ) {
                installers.forEach { installer -> installer.install(this) }
            }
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
            onOpenSettings = { navigation.navigate(Settings) },
            onOpenProfiles = { navigation.navigate(ConnectionDestination.ProfileList) },
            onOpenStorage = { navigation.navigate(LocalStorage()) },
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
                MaiNavDisplay(
                    entries = entries,
                    onBack = { navigation.goBack() },
                    sceneStrategies = sceneStrategies,
                    modifier = Modifier.fillMaxSize().background(MaiColor.background),
                )
            }
        }
    }
}

/** 启动页：应用名与进度指示。 */
@Composable
internal fun StartupPage(modifier: Modifier = Modifier) {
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
 * 读取设置失败时的启动错误页：说明原因并提供重试。
 *
 * 读取失败不显示主界面：没有读到的设置就无法确定主题与语言，直接进入内容会让用户在一个
 * 看似已完成初始化的界面上看到错误的外观。
 */
@Composable
internal fun StartupFailurePage(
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
