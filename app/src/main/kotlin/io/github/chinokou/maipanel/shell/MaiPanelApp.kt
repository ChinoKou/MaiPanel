package io.github.chinokou.maipanel.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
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
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialog
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.theme.MaiStartupTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.AppMenuController
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.LocalAppMenu
import io.github.chinokou.maipanel.core.navigation.LocalAppMenuTriggerFocus
import io.github.chinokou.maipanel.core.navigation.LocalBottomSheetAppearance
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.LocalSidePanelAppearance
import io.github.chinokou.maipanel.core.navigation.MaiNavDisplay
import io.github.chinokou.maipanel.core.navigation.MaiPageHost
import io.github.chinokou.maipanel.core.navigation.SimpleNavigation
import io.github.chinokou.maipanel.core.navigation.apps.LocalNotificationTargetHandler
import io.github.chinokou.maipanel.core.navigation.apps.NotificationTargetHandler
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
import io.github.chinokou.maipanel.core.ui.media.LocalMaiImageLoader
import io.github.chinokou.maipanel.core.ui.media.LocalMediaPicker
import io.github.chinokou.maipanel.core.ui.media.MaiImageLoader
import io.github.chinokou.maipanel.core.ui.media.rememberMaiImageLoader
import io.github.chinokou.maipanel.core.ui.media.rememberMediaPicker
import io.github.chinokou.maipanel.core.ui.platform.LocalBackgroundKeepAliveController
import io.github.chinokou.maipanel.core.ui.platform.PreviewBackgroundKeepAliveController
import io.github.chinokou.maipanel.core.ui.webhost.LocalSandboxedHtmlRenderer
import io.github.chinokou.maipanel.feature.panel.connection.ui.maintenance.ConnectionMaintenanceHost
import io.github.chinokou.maipanel.platform.background.NotificationTapAction
import io.github.chinokou.maipanel.platform.image.SessionImageLoaderFactory
import io.github.chinokou.maipanel.platform.webview.AndroidSandboxedHtmlRenderer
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
    val pendingPostSwitchTarget by shellViewModel.pendingPostSwitchTarget.collectAsStateWithLifecycle()
    val pendingSwitchProfileName by shellViewModel.pendingSwitchTargetProfileName.collectAsStateWithLifecycle()
    val immediateAppNavigation by shellViewModel.immediateAppNavigation.collectAsStateWithLifecycle()
    val immediateSystemDestination by shellViewModel.immediateSystemDestination.collectAsStateWithLifecycle()

    var activeLeaveRequester: (((() -> Unit) -> Unit)?) by remember { mutableStateOf(null) }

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
            LocalSidePanelAppearance provides shellSidePanelAppearance(),
            LocalBottomSheetAppearance provides shellBottomSheetAppearance(themeStyle),
            LocalNotificationTargetHandler provides notificationTargetHandler,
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
                                    pendingPostSwitchTarget = pendingPostSwitchTarget,
                                    onConsumePendingPostSwitchTarget = shellViewModel::consumePendingPostSwitchTarget,
                                    immediateAppNavigation = immediateAppNavigation,
                                    onConsumeImmediateAppNavigation = shellViewModel::consumeImmediateAppNavigation,
                                    immediateSystemDestination = immediateSystemDestination,
                                    onConsumeImmediateSystemDestination = shellViewModel::consumeImmediateSystemDestination,
                                    onHandleNotificationTap = shellViewModel::handleNotificationTap,
                                    onRegisterLeaveRequester = { requester -> activeLeaveRequester = requester },
                                    onLogout = shellViewModel::logout,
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
                                pendingSwitchProfileName = pendingSwitchProfileName,
                                onCancelPendingSwitch = shellViewModel::cancelPendingPostSwitchTarget,
                                immediateSystemDestination = immediateSystemDestination,
                                onConsumeImmediateSystemDestination = shellViewModel::consumeImmediateSystemDestination,
                            )
                        },
                    )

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
        color = MaiColor.surfaceVariant,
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

/** 非 `Ready` 状态的导航：以 `ConnectionGate` 为起始 key 的单条 back stack。 */
@Composable
private fun ConnectionContent(
    installers: Set<EntryInstaller>,
    appViewModel: AppViewModel,
    pendingSwitchProfileName: String? = null,
    onCancelPendingSwitch: () -> Unit = {},
    immediateSystemDestination: Destination? = null,
    onConsumeImmediateSystemDestination: () -> Unit = {},
) {
    val navigation: SimpleNavigation =
        rememberSimpleNavigation(profileKey = CONNECTION_SCOPE_KEY, start = ConnectionDestination.ConnectionGate)
    LaunchedEffect(immediateSystemDestination, navigation) {
        val target: Destination = immediateSystemDestination ?: return@LaunchedEffect
        if (target == io.github.chinokou.maipanel.core.navigation.settings.PanelLogs || target is LocalStorage) {
            navigation.navigate(target)
        }
        onConsumeImmediateSystemDestination()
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
        val appMenu: AppMenuController? = LocalAppMenu.current
        Column(modifier = Modifier.fillMaxSize()) {
            if (!pendingSwitchProfileName.isNullOrBlank()) {
                PendingNotificationSwitchBanner(
                    targetProfileName = pendingSwitchProfileName,
                    onCancel = onCancelPendingSwitch,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
                )
            }
            AppMenuHost(
                selectedItem = appMenuItemFor(navigation.currentEntry),
                onOpenSettings = { navigation.navigate(Settings) },
                onOpenProfiles = { navigation.navigate(ConnectionDestination.ProfileList) },
                onOpenStorage = { navigation.navigate(LocalStorage()) },
                onOpenAbout = { navigation.navigate(About) },
                modifier =
                    Modifier
                        .fillMaxSize()
                        .then(
                            if (!pendingSwitchProfileName.isNullOrBlank()) {
                                Modifier.consumeWindowInsets(WindowInsets.statusBars)
                            } else {
                                Modifier
                            },
                        ),
            ) {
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
