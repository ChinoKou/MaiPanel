package io.github.chinokou.maipanel.shell

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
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
import io.github.chinokou.maipanel.core.designsystem.component.LocalShellManagedTopBarHeight
import io.github.chinokou.maipanel.core.designsystem.component.MaiBadge
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialog
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.mascot.rememberReduceMotionEnabled
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.theme.MaiStartupTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.AppMenuController
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.LocalAppMenu
import io.github.chinokou.maipanel.core.navigation.LocalAppMenuTriggerFocus
import io.github.chinokou.maipanel.core.navigation.LocalBottomSheetAppearance
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.LocalShellLogoutHandler
import io.github.chinokou.maipanel.core.navigation.LocalSidePanelAppearance
import io.github.chinokou.maipanel.core.navigation.MaiNavDisplay
import io.github.chinokou.maipanel.core.navigation.ShellLogoutHandler
import io.github.chinokou.maipanel.core.navigation.SimpleNavigation
import io.github.chinokou.maipanel.core.navigation.apps.LocalNotificationTargetHandler
import io.github.chinokou.maipanel.core.navigation.apps.NotificationTargetHandler
import io.github.chinokou.maipanel.core.navigation.connection.ConnectionDestination
import io.github.chinokou.maipanel.core.navigation.decoratedEntries
import io.github.chinokou.maipanel.core.navigation.home.HomeModule
import io.github.chinokou.maipanel.core.navigation.home.notifications.Notifications
import io.github.chinokou.maipanel.core.navigation.rememberMaiSceneStrategies
import io.github.chinokou.maipanel.core.navigation.rememberSimpleNavigation
import io.github.chinokou.maipanel.core.navigation.settings.About
import io.github.chinokou.maipanel.core.navigation.settings.LocalStorage
import io.github.chinokou.maipanel.core.navigation.settings.PanelLogs
import io.github.chinokou.maipanel.core.navigation.settings.Settings
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.ui.export.LocalTextDocumentExporter
import io.github.chinokou.maipanel.core.ui.export.rememberTextDocumentExporter
import io.github.chinokou.maipanel.core.ui.home.HomeCardsMotion
import io.github.chinokou.maipanel.core.ui.home.HomeCardsPhase
import io.github.chinokou.maipanel.core.ui.home.HomeRootTopBarBridge
import io.github.chinokou.maipanel.core.ui.home.LocalHomeCardsMotion
import io.github.chinokou.maipanel.core.ui.home.LocalHomeRootTopBarBridge
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.core.ui.link.rememberLinkOpener
import io.github.chinokou.maipanel.core.ui.media.LocalMaiImageLoader
import io.github.chinokou.maipanel.core.ui.media.LocalMediaPicker
import io.github.chinokou.maipanel.core.ui.media.MaiImageLoader
import io.github.chinokou.maipanel.core.ui.media.rememberMaiImageLoader
import io.github.chinokou.maipanel.core.ui.media.rememberMediaPicker
import io.github.chinokou.maipanel.core.ui.platform.LocalBackgroundKeepAliveController
import io.github.chinokou.maipanel.core.ui.platform.PreviewBackgroundKeepAliveController
import io.github.chinokou.maipanel.core.ui.scanner.LocalQrScannerHost
import io.github.chinokou.maipanel.core.ui.template.MaiWidthClass
import io.github.chinokou.maipanel.core.ui.template.currentMaiWindowClass
import io.github.chinokou.maipanel.core.ui.webhost.LocalSandboxedHtmlRenderer
import io.github.chinokou.maipanel.feature.panel.connection.ui.maintenance.ConnectionMaintenanceHost
import io.github.chinokou.maipanel.platform.background.NotificationTapAction
import io.github.chinokou.maipanel.platform.image.SessionImageLoaderFactory
import io.github.chinokou.maipanel.platform.qr.CameraXQrScannerHost
import io.github.chinokou.maipanel.platform.webview.AndroidSandboxedHtmlRenderer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.ViewModelStoreOwner as viewModelStoreOwnerOf

/**
 * 应用外壳（docs/ARCHITECTURE.md §10.1、§11.3）。
 *
 * 按 [PreferencesReadState] 与 [SessionState] 选择显示内容：偏好未读出时只有启动页；`Ready` 且已登录时
 * 显示 [MainShell]，其余状态显示以 `ConnectionGate` 为起始 key 的导航。`LocalLinkOpener` 等宿主服务
 * 在外层提供，两种状态都能用。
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
    val activeSession by shellViewModel.activeSession.collectAsStateWithLifecycle()
    val maintenanceState by shellViewModel.connectionMaintenance.state.collectAsStateWithLifecycle()
    val notificationSwitchPrompt by shellViewModel.notificationSwitchPrompt.collectAsStateWithLifecycle()
    val unverifiedCorePrompt by shellViewModel.unverifiedCorePrompt.collectAsStateWithLifecycle()
    val appUpdateSnapshot by shellViewModel.appUpdateCoordinator.snapshot.collectAsStateWithLifecycle()
    val pendingPostSwitchTarget by shellViewModel.pendingPostSwitchTarget.collectAsStateWithLifecycle()
    val pendingSwitchProfileName by shellViewModel.pendingSwitchTargetProfileName.collectAsStateWithLifecycle()
    val immediateAppNavigation by shellViewModel.immediateAppNavigation.collectAsStateWithLifecycle()
    val immediateSystemDestination by shellViewModel.immediateSystemDestination.collectAsStateWithLifecycle()
    val unreadNotificationCount by shellViewModel.unreadNotificationCount.collectAsStateWithLifecycle()

    var activeLeaveRequester: (((() -> Unit) -> Unit)?) by remember { mutableStateOf(null) }
    var mainShellBridge: MainShellBridge? by remember { mutableStateOf(null) }
    var connectionNavigate: ((Destination) -> Unit)? by remember { mutableStateOf(null) }
    var mainOnHomeRoot: Boolean by remember { mutableStateOf(true) }
    var mainSelectedMenuItem: AppMenuItem? by remember { mutableStateOf(null) }
    var connectionOnLoginRoot: Boolean by remember { mutableStateOf(true) }
    var connectionSelectedMenuItem: AppMenuItem? by remember { mutableStateOf(null) }
    val homeRootTopBarBridge: HomeRootTopBarBridge = remember { HomeRootTopBarBridge() }
    val shellScope = rememberCoroutineScope()
    val reduceMotion: Boolean = rememberReduceMotionEnabled()

    val page: ShellContent =
        shellContentFor(
            sessionState = sessionState,
            hasSignedInProfile = signedInProfile != null,
        )
    var stage: ShellTransitionStage by remember {
        mutableStateOf(
            if (page == ShellContent.MainShell) ShellTransitionStage.MainOnly else ShellTransitionStage.ConnectionOnly,
        )
    }
    var motionGeneration: Int by remember { mutableIntStateOf(0) }
    var previousPage: ShellContent by remember { mutableStateOf(page) }
    var logoutSequenceRunning: Boolean by remember { mutableStateOf(false) }

    LaunchedEffect(page, reduceMotion) {
        if (page == previousPage) {
            return@LaunchedEffect
        }
        val prev: ShellContent = previousPage
        previousPage = page
        when {
            prev == ShellContent.ConnectionGate && page == ShellContent.MainShell -> {
                if (reduceMotion) {
                    stage = ShellTransitionStage.MainOnly
                } else {
                    motionGeneration += 1
                    stage = ShellTransitionStage.Entering
                }
            }

            prev == ShellContent.MainShell && page == ShellContent.ConnectionGate -> {
                if (reduceMotion) {
                    stage = ShellTransitionStage.ConnectionOnly
                } else if (stage != ShellTransitionStage.Exiting) {
                    mainShellBridge?.returnToHomeIfNeeded()
                    motionGeneration += 1
                    stage = ShellTransitionStage.Exiting
                }
            }
        }
    }

    LaunchedEffect(stage, page) {
        when (stage) {
            ShellTransitionStage.Entering -> {
                delay(SHELL_ENTER_SETTLE_MS)
                if (stage == ShellTransitionStage.Entering && page == ShellContent.MainShell) {
                    stage = ShellTransitionStage.MainOnly
                }
            }

            ShellTransitionStage.Exiting -> {
                delay(SHELL_EXIT_SETTLE_MS)
                if (stage == ShellTransitionStage.Exiting && page == ShellContent.ConnectionGate) {
                    stage = ShellTransitionStage.ConnectionOnly
                }
            }

            ShellTransitionStage.ConnectionOnly, ShellTransitionStage.MainOnly -> {}
        }
    }

    val requestAnimatedLogout: () -> Unit =
        remember(shellViewModel, reduceMotion) {
            {
                if (!logoutSequenceRunning) {
                    val proceed: () -> Unit = {
                        logoutSequenceRunning = true
                        shellScope.launch {
                            try {
                                val returnedFromSubPage: Boolean = mainShellBridge?.returnToHomeIfNeeded() == true
                                if (returnedFromSubPage && !reduceMotion) {
                                    delay(RETURN_TO_HOME_SETTLE_MS)
                                }
                                if (!reduceMotion) {
                                    motionGeneration += 1
                                    stage = ShellTransitionStage.Exiting
                                }
                                shellViewModel.logout()
                            } finally {
                                logoutSequenceRunning = false
                            }
                        }
                    }
                    val leaveRequester: (((() -> Unit) -> Unit)?) = activeLeaveRequester
                    if (leaveRequester != null) {
                        leaveRequester(proceed)
                    } else {
                        proceed()
                    }
                }
            }
        }
    val shellLogoutHandler: ShellLogoutHandler =
        remember(requestAnimatedLogout) {
            ShellLogoutHandler { requestAnimatedLogout() }
        }

    LaunchedEffect(pendingNotificationTarget, pendingNotificationTap) {
        val tap: NotificationTapAction =
            pendingNotificationTap
                ?: pendingNotificationTarget?.let { target -> NotificationTapAction(appTarget = target) }
                ?: return@LaunchedEffect
        shellViewModel.handleNotificationTap(tap)
        onNotificationNavHandled()
    }

    val notificationTargetHandler: NotificationTargetHandler =
        remember(shellViewModel) {
            NotificationTargetHandler { target ->
                shellViewModel.handleNotificationTarget(target)
            }
        }

    val context = LocalContext.current
    val fallbackImageLoader: MaiImageLoader = rememberMaiImageLoader()
    val sessionImageLoader: MaiImageLoader? =
        remember(activeSession?.id, signedInProfile?.id) {
            val session = activeSession
            val profile = signedInProfile
            if (session != null && profile != null) {
                SessionImageLoaderFactory.create(
                    context = context,
                    profileId = profile.id.value,
                    session = session,
                    dispatchers = shellViewModel.dispatchers,
                )
            } else {
                null
            }
        }
    DisposableEffect(sessionImageLoader) {
        onDispose {
            sessionImageLoader?.shutdown()
        }
    }
    val sandboxedHtmlRenderer = remember { AndroidSandboxedHtmlRenderer() }
    val qrScannerHost = remember { CameraXQrScannerHost() }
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
            LocalMediaPicker provides rememberMediaPicker(),
            LocalMaiImageLoader provides (sessionImageLoader ?: fallbackImageLoader),
            LocalSandboxedHtmlRenderer provides sandboxedHtmlRenderer,
            LocalQrScannerHost provides qrScannerHost,
            LocalSidePanelAppearance provides shellSidePanelAppearance(),
            LocalBottomSheetAppearance provides shellBottomSheetAppearance(themeStyle),
            LocalNotificationTargetHandler provides notificationTargetHandler,
            LocalShellLogoutHandler provides shellLogoutHandler,
            LocalHomeRootTopBarBridge provides homeRootTopBarBridge,
        ) {
            ConnectionMaintenanceHost(
                controller = shellViewModel.connectionMaintenance,
                targetProfileId = profileKey.ifEmpty { null },
            ) {
                var lastSessionId: String? by remember { mutableStateOf(null) }
                if (sessionId != null) {
                    lastSessionId = sessionId
                }
                val showHomeChrome: Boolean =
                    stage == ShellTransitionStage.Entering || stage == ShellTransitionStage.MainOnly
                val unverified: Boolean =
                    (sessionState as? SessionState.Ready)?.compatibility == CoreSupport.Unverified
                val rootTopBarVisible: Boolean =
                    when (stage) {
                        ShellTransitionStage.Entering, ShellTransitionStage.Exiting -> true
                        ShellTransitionStage.MainOnly -> mainOnHomeRoot
                        ShellTransitionStage.ConnectionOnly -> connectionOnLoginRoot && sessionState !is SessionState.SetupRequired
                    }
                val navigateFromMenu: (Destination) -> Unit = { destination ->
                    if (showHomeChrome) {
                        mainShellBridge?.navigate(destination)
                    } else {
                        connectionNavigate?.invoke(destination)
                    }
                }
                AppMenuHost(
                    selectedItem = if (showHomeChrome) mainSelectedMenuItem else connectionSelectedMenuItem,
                    showProfilesEntry = showHomeChrome,
                    onOpenSettings = { navigateFromMenu(Settings) },
                    onOpenProfiles = { navigateFromMenu(ConnectionDestination.ProfileList) },
                    onOpenStorage = { navigateFromMenu(LocalStorage()) },
                    onOpenAbout = { navigateFromMenu(About) },
                    onLogout = if (showHomeChrome) requestAnimatedLogout else null,
                    modifier = modifier.fillMaxSize(),
                ) {
                    val density = LocalDensity.current
                    val defaultTopBarHeight: Dp =
                        WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + DEFAULT_TOP_BAR_HEIGHT
                    var measuredTopBarHeightPx: Int by remember { mutableIntStateOf(0) }
                    val managedTopBarHeight: Dp =
                        if (measuredTopBarHeightPx > 0) {
                            with(density) { measuredTopBarHeightPx.toDp() }
                        } else {
                            defaultTopBarHeight
                        }
                    val wide: Boolean = currentMaiWindowClass().width != MaiWidthClass.Compact
                    val sideNavInset: Dp by animateDpAsState(
                        targetValue = if (wide && showHomeChrome) SIDE_NAV_WIDTH else 0.dp,
                        animationSpec =
                            if (reduceMotion) {
                                tween(durationMillis = 0)
                            } else {
                                tween(durationMillis = MaiMotion.medium, easing = MaiMotion.mediumEasing)
                            },
                        label = "shellTopBarSideInset",
                    )
                    val cardsMotion =
                        HomeCardsMotion(
                            phase =
                                when (stage) {
                                    ShellTransitionStage.Entering -> HomeCardsPhase.Entering
                                    ShellTransitionStage.Exiting -> HomeCardsPhase.Exiting
                                    ShellTransitionStage.MainOnly, ShellTransitionStage.ConnectionOnly -> HomeCardsPhase.Settled
                                },
                            generation = motionGeneration,
                        )
                    MaiSurface(
                        kind = MaiSurfaceKind.Shell,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            CompositionLocalProvider(
                                LocalShellManagedTopBarHeight provides managedTopBarHeight,
                                LocalHomeCardsMotion provides cardsMotion,
                            ) {
                                ShellContentHost(
                                    stage = stage,
                                    profile = signedInProfile,
                                    reduceMotion = reduceMotion,
                                    mainContent = { profile: BackendProfile ->
                                        val currentSessionId: String? = sessionId ?: lastSessionId
                                        if (currentSessionId != null) {
                                            MainShell(
                                                profile = profile,
                                                sessionId = currentSessionId,
                                                installers = shellViewModel.entryInstallers,
                                                modules = shellViewModel.modules,
                                                navModules = navModules,
                                                unverified = unverified,
                                                appViewModel = appViewModel,
                                                dispatchers = shellViewModel.dispatchers,
                                                themeStyle = themeStyle,
                                                wizardReturnProfileId = wizardReturnProfileId,
                                                onWizardReturnHandled = shellViewModel.connectionMaintenance::consumeWizardReturn,
                                                pendingPostSwitchTarget = pendingPostSwitchTarget,
                                                onConsumePendingPostSwitchTarget = shellViewModel::consumePendingPostSwitchTarget,
                                                immediateAppNavigation = immediateAppNavigation,
                                                onConsumeImmediateAppNavigation = shellViewModel::consumeImmediateAppNavigation,
                                                immediateSystemDestination = immediateSystemDestination,
                                                onConsumeImmediateSystemDestination = shellViewModel::consumeImmediateSystemDestination,
                                                onHandleNotificationTap = shellViewModel::handleNotificationTap,
                                                onRegisterLeaveRequester = { requester -> activeLeaveRequester = requester },
                                                onRegisterShellBridge = { bridge -> mainShellBridge = bridge },
                                                onRootStateChanged = { onHomeRoot, menuItem ->
                                                    mainOnHomeRoot = onHomeRoot
                                                    mainSelectedMenuItem = menuItem
                                                },
                                                navChromeVisible = showHomeChrome,
                                                animateNavEntry = stage == ShellTransitionStage.Entering,
                                                transparentHomeBackdrop = true,
                                                searchSources = shellViewModel.globalSearchSources,
                                                savedProfiles = savedProfiles,
                                                onSelectProfile = shellViewModel::selectProfile,
                                                inAppAlertBus = shellViewModel.inAppAlertBus,
                                            )
                                        }
                                    },
                                    connectionContent = {
                                        ConnectionContent(
                                            installers = shellViewModel.entryInstallers,
                                            appViewModel = appViewModel,
                                            immediateSystemDestination = immediateSystemDestination,
                                            onConsumeImmediateSystemDestination = shellViewModel::consumeImmediateSystemDestination,
                                            onRegisterNavigate = { nav -> connectionNavigate = nav },
                                            onRootStateChanged = { onLoginRoot, menuItem ->
                                                connectionOnLoginRoot = onLoginRoot
                                                connectionSelectedMenuItem = menuItem
                                            },
                                        )
                                    },
                                )
                            }

                            if (rootTopBarVisible) {
                                Column(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .align(Alignment.TopStart)
                                            .padding(start = sideNavInset)
                                            .zIndex(2f),
                                ) {
                                    ShellRootTopBar(
                                        showHomeChrome = showHomeChrome,
                                        hasNoticeBadge =
                                            unreadNotificationCount > 0 || (showHomeChrome && homeRootTopBarBridge.hasNoticeBadge),
                                        homeTitleSuffix = homeRootTopBarBridge.titleSuffix,
                                        onOpenSearch = { mainShellBridge?.openSearch() },
                                        onOpenNotifications = {
                                            if (showHomeChrome) {
                                                mainShellBridge?.openNotifications()
                                            } else {
                                                connectionNavigate?.invoke(Notifications())
                                            }
                                        },
                                        modifier =
                                            Modifier.onSizeChanged { size ->
                                                if (size.height > 0) {
                                                    measuredTopBarHeightPx = size.height
                                                }
                                            },
                                    )
                                    AnimatedVisibility(
                                        visible = !showHomeChrome && !pendingSwitchProfileName.isNullOrBlank(),
                                        enter = expandVertically() + fadeIn(),
                                        exit = shrinkVertically() + fadeOut(),
                                    ) {
                                        pendingSwitchProfileName?.let { targetName ->
                                            PendingNotificationSwitchBanner(
                                                targetProfileName = targetName,
                                                onCancel = shellViewModel::cancelPendingPostSwitchTarget,
                                            )
                                        }
                                    }
                                    AnimatedVisibility(
                                        visible = showHomeChrome && unverified,
                                        enter = expandVertically() + fadeIn(),
                                        exit = shrinkVertically() + fadeOut(),
                                    ) {
                                        UnverifiedBanner()
                                    }
                                }
                            }

                            notificationSwitchPrompt?.let { prompt ->
                                CrossProfileNotificationDialog(
                                    prompt = prompt,
                                    onDismiss = shellViewModel::dismissNotificationPrompt,
                                    onConfirmSwitch = {
                                        val target: ApplicationNotificationTarget = prompt.target
                                        shellViewModel.dismissNotificationPrompt()
                                        val leaveRequester: (((() -> Unit) -> Unit)?) = activeLeaveRequester
                                        if (leaveRequester != null) {
                                            leaveRequester {
                                                shellViewModel.confirmSwitchToNotificationTarget(target)
                                            }
                                        } else {
                                            shellViewModel.confirmSwitchToNotificationTarget(target)
                                        }
                                    },
                                )
                            }

                            unverifiedCorePrompt?.let { prompt ->
                                UnverifiedCoreCheckDialog(
                                    prompt = prompt,
                                    onDismiss = shellViewModel::dismissUnverifiedCorePrompt,
                                    onRetryCheck = shellViewModel::retryUnverifiedCoreCheck,
                                    onStartUpdate = shellViewModel::startUpdateFromUnverifiedPrompt,
                                )
                            }

                            val updateCandidate = appUpdateSnapshot.activeCandidate
                            if (appUpdateSnapshot.showUpdateDialog && updateCandidate != null) {
                                AppUpdateDialog(
                                    candidate = updateCandidate,
                                    downloadState = appUpdateSnapshot.downloadState,
                                    onDismiss = shellViewModel.appUpdateCoordinator::dismissDialog,
                                    onIgnore = { shellViewModel.appUpdateCoordinator.ignoreVersion(updateCandidate.versionName) },
                                    onStartDownload = { shellViewModel.appUpdateCoordinator.startDownloadAndInstall(updateCandidate) },
                                    onOpenInstallPermission = {
                                        shellViewModel.appUpdateCoordinator.openInstallPermissionSettings()
                                    },
                                    onRetryInstall = shellViewModel.appUpdateCoordinator::retryInstallAfterPermission,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 跨实例通知确认对话框：来源实例存在时仅提供「取消」与「切换并打开」两个按钮。 */
@Composable
private fun CrossProfileNotificationDialog(
    prompt: CrossProfileNotificationPrompt,
    onDismiss: () -> Unit,
    onConfirmSwitch: () -> Unit,
) {
    if (prompt.profileMissing) {
        MaiDialogContent(
            title = stringResource(R.string.notification_profile_missing_title),
            onDismiss = onDismiss,
            body = {
                MaiText(
                    text = stringResource(R.string.notification_profile_missing_message),
                    role = MaiTextRole.Body,
                    tone = MaiTextTone.Secondary,
                )
            },
            buttons = {
                MaiButton(
                    text = stringResource(R.string.notification_profile_missing_ack),
                    onClick = onDismiss,
                )
            },
        )
        return
    }
    val currentName: String? = prompt.currentProfileName
    val title: String =
        if (currentName != null) {
            stringResource(R.string.notification_cross_profile_title)
        } else {
            stringResource(R.string.notification_cross_profile_title_signed_out)
        }
    val message: String =
        if (currentName != null) {
            stringResource(R.string.notification_cross_profile_message, prompt.targetProfileName, currentName)
        } else {
            stringResource(R.string.notification_cross_profile_message_signed_out, prompt.targetProfileName)
        }
    MaiDialog(
        title = title,
        text = message,
        confirmLabel = stringResource(R.string.notification_cross_profile_confirm),
        dismissLabel = stringResource(R.string.notification_cross_profile_cancel),
        onConfirm = onConfirmSwitch,
        onDismiss = onDismiss,
    )
}

/** 连接与登录页顶部的待跳转提示条：目标实例需要手动完成登录时告知后续会自动直达。 */
@Composable
private fun PendingNotificationSwitchBanner(
    targetProfileName: String,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaiColor.surfaceSunken,
        contentColor = MaiColor.content,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MaiIcon(ref = MaiIcons.Action.notifications, contentDescription = null, tint = MaiColor.accent)
            MaiText(
                text = stringResource(R.string.notification_pending_switch_banner, targetProfileName),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                modifier = Modifier.weight(1f),
            )
            MaiButton(
                text = stringResource(R.string.notification_pending_switch_cancel),
                onClick = onCancel,
                style = MaiButtonStyle.Text,
            )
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

/** 根页面过渡的四个阶段：连接静止、登录弹入覆盖、主界面静止、退场回归连接页。 */
internal enum class ShellTransitionStage {
    ConnectionOnly,
    Entering,
    MainOnly,
    Exiting,
}

/**
 * 登录页与首页共用的常驻根顶栏（docs/ARCHITECTURE.md §10.2）。
 *
 * 左侧应用菜单与右侧通知中心按钮始终保持同一个组件实例与位置；标题采用与模型管理一致的
 * `animateTitle = true` 纵向淡滑切换（未登录留空，登录成功后浮现“首页”）；搜索入口与
 * EasyTier 隧道状态胶囊以局部渐现缩放加入或收起，不引起整栏重绘。
 */
@Composable
private fun ShellRootTopBar(
    showHomeChrome: Boolean,
    hasNoticeBadge: Boolean,
    homeTitleSuffix: (@Composable () -> Unit)?,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appMenu: AppMenuController? = LocalAppMenu.current
    val triggerFocus: FocusRequester? = LocalAppMenuTriggerFocus.current
    val shortDuration: Int = MaiMotion.short
    val mediumDuration: Int = MaiMotion.medium
    val shortEasing = MaiMotion.shortEasing
    val mediumEasing = MaiMotion.mediumEasing
    val reduceMotion: Boolean = rememberReduceMotionEnabled()
    MaiTopBar(
        title = if (showHomeChrome) stringResource(HomeModule.title) else "",
        animateTitle = !reduceMotion,
        modifier = modifier,
        titleSuffix = {
            AnimatedVisibility(
                visible = showHomeChrome && homeTitleSuffix != null,
                enter =
                    if (reduceMotion) {
                        EnterTransition.None
                    } else {
                        fadeIn(tween(durationMillis = mediumDuration, easing = mediumEasing)) +
                            scaleIn(
                                initialScale = 0.88f,
                                animationSpec = tween(durationMillis = mediumDuration, easing = mediumEasing),
                            ) +
                            expandHorizontally(
                                expandFrom = Alignment.Start,
                                animationSpec = tween(durationMillis = mediumDuration, easing = mediumEasing),
                            )
                    },
                exit =
                    if (reduceMotion) {
                        ExitTransition.None
                    } else {
                        fadeOut(tween(durationMillis = shortDuration, easing = shortEasing)) +
                            scaleOut(
                                targetScale = 0.88f,
                                animationSpec = tween(durationMillis = shortDuration, easing = shortEasing),
                            ) +
                            shrinkHorizontally(
                                shrinkTowards = Alignment.Start,
                                animationSpec = tween(durationMillis = shortDuration, easing = shortEasing),
                            )
                    },
            ) {
                homeTitleSuffix?.invoke()
            }
        },
        leading = {
            MaiIconButton(
                icon = MaiIcons.Navigation.menu,
                contentDescription = stringResource(R.string.shell_open_app_menu),
                onClick = { appMenu?.open() },
                modifier = triggerFocus?.let { focus -> Modifier.focusRequester(focus) } ?: Modifier,
            )
        },
        actions = {
            AnimatedVisibility(
                visible = showHomeChrome,
                enter =
                    if (reduceMotion) {
                        EnterTransition.None
                    } else {
                        fadeIn(tween(durationMillis = mediumDuration, easing = mediumEasing)) +
                            scaleIn(
                                initialScale = 0.86f,
                                animationSpec = tween(durationMillis = mediumDuration, easing = mediumEasing),
                            ) +
                            expandHorizontally(
                                expandFrom = Alignment.End,
                                animationSpec = tween(durationMillis = mediumDuration, easing = mediumEasing),
                            )
                    },
                exit =
                    if (reduceMotion) {
                        ExitTransition.None
                    } else {
                        fadeOut(tween(durationMillis = shortDuration, easing = shortEasing)) +
                            scaleOut(
                                targetScale = 0.86f,
                                animationSpec = tween(durationMillis = shortDuration, easing = shortEasing),
                            ) +
                            shrinkHorizontally(
                                shrinkTowards = Alignment.End,
                                animationSpec = tween(durationMillis = shortDuration, easing = shortEasing),
                            )
                    },
            ) {
                MaiIconButton(
                    icon = MaiIcons.Action.search,
                    contentDescription = stringResource(R.string.shell_open_search),
                    onClick = onOpenSearch,
                )
            }
            Box {
                MaiIconButton(
                    icon = MaiIcons.Action.notifications,
                    contentDescription =
                        stringResource(
                            if (hasNoticeBadge) {
                                R.string.shell_open_notifications_unread
                            } else {
                                R.string.shell_open_notifications
                            },
                        ),
                    onClick = onOpenNotifications,
                )
                if (hasNoticeBadge) {
                    MaiBadge(modifier = Modifier.align(Alignment.TopEnd))
                }
            }
        },
    )
}

/**
 * 分层承载连接页与主界面（docs/ARCHITECTURE.md §10.3 第 5 条）。
 *
 * 登录成功时底层连接页温和缩小淡出被遮蔽，上层主界面卡片逐个弹入、导航栏独立滑入；
 * 退出登录时首页卡片逆序收起、导航栏滑出，底层连接页同步从微缩半透明浮回清晰原位。
 */
@Composable
internal fun ShellContentHost(
    stage: ShellTransitionStage,
    profile: BackendProfile?,
    reduceMotion: Boolean,
    mainContent: @Composable (BackendProfile) -> Unit,
    connectionContent: @Composable () -> Unit,
) {
    val holder = rememberSaveableStateHolder()
    var lastSignedInProfile: BackendProfile? by remember { mutableStateOf(null) }
    if (profile != null) {
        lastSignedInProfile = profile
    }
    val showConnectionLayer: Boolean =
        stage == ShellTransitionStage.ConnectionOnly ||
            stage == ShellTransitionStage.Entering ||
            stage == ShellTransitionStage.Exiting
    val showMainLayer: Boolean =
        stage == ShellTransitionStage.Entering ||
            stage == ShellTransitionStage.MainOnly ||
            stage == ShellTransitionStage.Exiting
    val connectionTargetVisible: Boolean =
        stage == ShellTransitionStage.ConnectionOnly || stage == ShellTransitionStage.Exiting
    val connectionProgress: Float by animateFloatAsState(
        targetValue = if (connectionTargetVisible) 1f else 0f,
        animationSpec =
            if (reduceMotion) {
                tween(durationMillis = 0)
            } else {
                tween(durationMillis = MaiMotion.long, easing = MaiMotion.mediumEasing)
            },
        label = "connectionBackdropProgress",
    )
    Box(modifier = Modifier.fillMaxSize()) {
        if (showConnectionLayer) {
            val blockConnectionTouch: Boolean = stage == ShellTransitionStage.Entering
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val scale: Float = LOGIN_BACKDROP_MIN_SCALE + (1f - LOGIN_BACKDROP_MIN_SCALE) * connectionProgress
                            scaleX = scale
                            scaleY = scale
                            alpha = connectionProgress.coerceIn(0f, 1f)
                        }.then(
                            if (blockConnectionTouch) {
                                Modifier.pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            val event = awaitPointerEvent(PointerEventPass.Initial)
                                            event.changes.forEach { change -> change.consume() }
                                        }
                                    }
                                }
                            } else {
                                Modifier
                            },
                        ),
            ) {
                connectionContent()
            }
        }
        if (showMainLayer) {
            val currentProfile: BackendProfile? = profile ?: lastSignedInProfile
            if (currentProfile != null) {
                Box(modifier = Modifier.fillMaxSize().zIndex(1f)) {
                    holder.SaveableStateProvider(currentProfile.id.value) {
                        key(currentProfile.id) { mainContent(currentProfile) }
                    }
                }
            }
        }
    }
}

/** 非 `Ready` 状态的导航：以 `ConnectionGate` 为起始 key 的单条导航序列。 */
@Composable
private fun ConnectionContent(
    installers: Set<EntryInstaller>,
    appViewModel: AppViewModel,
    immediateSystemDestination: Destination? = null,
    onConsumeImmediateSystemDestination: () -> Unit = {},
    onRegisterNavigate: (((Destination) -> Unit)?) -> Unit = {},
    onRootStateChanged: (isOnLoginRoot: Boolean, selectedMenuItem: AppMenuItem?) -> Unit = { _, _ -> },
) {
    val navigation: SimpleNavigation =
        rememberSimpleNavigation(profileKey = CONNECTION_SCOPE_KEY, start = ConnectionDestination.ConnectionGate)
    LaunchedEffect(immediateSystemDestination, navigation) {
        val target: Destination = immediateSystemDestination ?: return@LaunchedEffect
        if (target == PanelLogs || target is LocalStorage || target is Notifications) {
            navigation.navigate(target)
        }
        onConsumeImmediateSystemDestination()
    }
    val contentEntry: Destination? = navigation.currentContentEntry
    val onLoginRoot: Boolean = contentEntry == ConnectionDestination.ConnectionGate
    val selectedMenuItem: AppMenuItem? = appMenuItemFor(contentEntry)
    LaunchedEffect(onLoginRoot, selectedMenuItem) {
        onRootStateChanged(onLoginRoot, selectedMenuItem)
    }
    DisposableEffect(navigation) {
        onRegisterNavigate { destination -> navigation.navigate(destination) }
        onDispose {
            onRegisterNavigate(null)
        }
    }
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
        MaiNavDisplay(
            entries = entries,
            onBack = { navigation.goBack() },
            sceneStrategies = sceneStrategies,
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(if (onLoginRoot) Color.Transparent else MaiColor.background),
        )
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

/** 读取设置失败时的启动错误页：说明原因并提供重试。 */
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

/** 首帧尚未测量出真实常驻顶栏高度时的 Material TopAppBar 标准高度。 */
private val DEFAULT_TOP_BAR_HEIGHT: Dp = 64.dp

/** 登录成功后底层连接页退后遮蔽的最小缩放比例。 */
private const val LOGIN_BACKDROP_MIN_SCALE: Float = 0.94f

/** 登录成功后首页卡片错峰弹入的落定等待时长。 */
private const val SHELL_ENTER_SETTLE_MS: Long = 480L

/** 退出登录时首页卡片逆序退场与导航栏滑出的等待时长。 */
private const val SHELL_EXIT_SETTLE_MS: Long = 340L

/** 从非首页位置退出登录时先回到首页后的短暂视觉落稳时长。 */
private const val RETURN_TO_HOME_SETTLE_MS: Long = 130L
