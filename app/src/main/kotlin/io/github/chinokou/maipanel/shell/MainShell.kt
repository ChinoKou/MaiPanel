package io.github.chinokou.maipanel.shell

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.common.platform.ApplicationNotificationTarget
import io.github.chinokou.maipanel.core.common.platform.InAppAlertBus
import io.github.chinokou.maipanel.core.common.platform.SystemNotificationRoutes
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.designsystem.component.MaiNavigationEntry
import io.github.chinokou.maipanel.core.designsystem.component.MaiNavigationItem
import io.github.chinokou.maipanel.core.designsystem.component.MaiNavigationLayout
import io.github.chinokou.maipanel.core.designsystem.component.MaiNavigationSuite
import io.github.chinokou.maipanel.core.designsystem.component.MaiSheetHeatGrille
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceDock
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.BottomSheetAppearance
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.LocalBottomSheetAppearance
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.LocalSidePanelAppearance
import io.github.chinokou.maipanel.core.navigation.MaiNavDisplay
import io.github.chinokou.maipanel.core.navigation.SidePanelAppearance
import io.github.chinokou.maipanel.core.navigation.TopLevelNavigation
import io.github.chinokou.maipanel.core.navigation.apps.AreaGroup
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.navigation.apps.resolveNotification
import io.github.chinokou.maipanel.core.navigation.apps.titleRes
import io.github.chinokou.maipanel.core.navigation.connection.ConnectionDestination
import io.github.chinokou.maipanel.core.navigation.decoratedEntries
import io.github.chinokou.maipanel.core.navigation.home.Home
import io.github.chinokou.maipanel.core.navigation.home.HomeModule
import io.github.chinokou.maipanel.core.navigation.home.ModuleCatalog
import io.github.chinokou.maipanel.core.navigation.home.notifications.Notifications
import io.github.chinokou.maipanel.core.navigation.rememberMaiSceneStrategies
import io.github.chinokou.maipanel.core.navigation.rememberTopLevelNavigation
import io.github.chinokou.maipanel.core.navigation.search.GlobalSearchSource
import io.github.chinokou.maipanel.core.navigation.settings.About
import io.github.chinokou.maipanel.core.navigation.settings.AppearanceSettings
import io.github.chinokou.maipanel.core.navigation.settings.CrashLab
import io.github.chinokou.maipanel.core.navigation.settings.DeveloperTools
import io.github.chinokou.maipanel.core.navigation.settings.LanguageSettings
import io.github.chinokou.maipanel.core.navigation.settings.License
import io.github.chinokou.maipanel.core.navigation.settings.LicenseText
import io.github.chinokou.maipanel.core.navigation.settings.LocalStorage
import io.github.chinokou.maipanel.core.navigation.settings.NotificationSettings
import io.github.chinokou.maipanel.core.navigation.settings.PanelLogs
import io.github.chinokou.maipanel.core.navigation.settings.RealtimeSettings
import io.github.chinokou.maipanel.core.navigation.settings.Settings
import io.github.chinokou.maipanel.core.ui.home.GlobalSearchController
import io.github.chinokou.maipanel.core.ui.home.LocalGlobalSearch
import io.github.chinokou.maipanel.core.ui.template.MaiWidthClass
import io.github.chinokou.maipanel.core.ui.template.currentMaiWindowClass
import io.github.chinokou.maipanel.platform.background.NotificationTapAction
import androidx.lifecycle.viewmodel.ViewModelStoreOwner as viewModelStoreOwnerOf

/**
 * 已登录状态的主界面（docs/ARCHITECTURE.md §10.2、§10.3）。
 *
 * 顶层目的地是首页与导航栏固定的应用，首页固定在最前并按 [navModules] 的顺序排列其余顶层。
 * compact 宽度是底栏，在顶层根场景里常驻；medium 与 expanded 宽度是左侧常驻的侧导航，列出首页、
 * 固定应用与"全部应用"，普通二级页面在右侧内容区切换、导航保持原位。
 *
 * 左侧应用菜单在外层包裹全部场景，首页顶部行的三横线打开它；菜单条目在抽屉收起后导航一次。未挂载的
 * 应用从首页、全部应用或搜索打开时作为普通页面压进当前顶层的返回记录；切换顶层、返回、跳转或退出登录前
 * 都会询问当前活跃页面的离场守卫。
 *
 * @param profile 当前实例档案。
 * @param sessionId 当前会话 id。
 * @param installers 各 feature 的条目注册。
 * @param modules 全部模块描述，首页应用区、"全部应用"页与全局搜索使用。
 * @param navModules 底栏挂载的模块，按底栏顺序；已按注册表校验。
 * @param unverified 服务端版本未经验证；显示全局提示条。
 * @param appViewModel Activity 级的会话存储持有者。
 * @param dispatchers 协程调度器。
 * @param wizardReturnProfileId 配置向导完成后要恢复到编辑页的实例 id；为空表示没有待恢复的目标。
 * @param onWizardReturnHandled 编辑页恢复之后清除待恢复目标。
 * @param onLogout 退出当前实例的登录。
 * @param modifier 修饰符。
 * @param themeStyle 当前主题风格；导航底部面板的外观按它选择。
 */
@Composable
internal fun MainShell(
    profile: BackendProfile,
    sessionId: String,
    installers: Set<EntryInstaller>,
    modules: List<ModuleDescriptor>,
    navModules: List<ModuleDescriptor>,
    unverified: Boolean,
    appViewModel: AppViewModel,
    dispatchers: AppDispatchers,
    wizardReturnProfileId: String? = null,
    onWizardReturnHandled: () -> Unit = {},
    pendingNotificationTarget: ApplicationNotificationTarget? = null,
    onNotificationNavHandled: () -> Unit = {},
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier,
    themeStyle: MaiThemeStyle = MaiThemeStyle.Millennium,
    pendingNotificationTap: NotificationTapAction? = null,
    searchSources: Set<GlobalSearchSource> = emptySet(),
    savedProfiles: List<BackendProfile> = emptyList(),
    onSelectProfile: (ProfileId) -> Unit = {},
    inAppAlertBus: InAppAlertBus? = null,
    onMarkNotificationRead: (String) -> Unit = {},
) {
    val topLevels: List<Destination> =
        remember(navModules) {
            listOf(Home) + navModules.map { module -> module.entry }
        }
    val navigator: TopLevelNavigation =
        rememberTopLevelNavigation(
            profileKey = profile.id.value,
            start = Home,
            topLevels = topLevels,
        )
    LaunchedEffect(wizardReturnProfileId) {
        val target: String = wizardReturnProfileId ?: return@LaunchedEffect
        navigator.navigate(ConnectionDestination.ProfileEditor(target))
        onWizardReturnHandled()
    }
    LaunchedEffect(pendingNotificationTarget, pendingNotificationTap, navigator) {
        val tap: NotificationTapAction =
            pendingNotificationTap
                ?: pendingNotificationTarget?.let { target -> NotificationTapAction(appTarget = target) }
                ?: return@LaunchedEffect
        tap.alertId?.let(onMarkNotificationRead)
        val destination: Destination? =
            resolveNotificationDestination(
                appTarget = tap.appTarget,
                systemRoute = tap.systemRoute,
                modules = modules,
                currentProfileId = profile.id.value,
            )
        (destination ?: Notifications()).let(navigator::selectRoot)
        onNotificationNavHandled()
    }
    val navItems: List<ShellNavItem> = remember(navModules) { shellNavItems(navModules = navModules) }
    val provider =
        remember(installers) {
            val production: (NavKey) -> NavEntry<NavKey> =
                entryProvider<NavKey>(
                    fallback = { key ->
                        NavEntry(key) {
                            val currentNav = LocalMaiNavigator.current
                            UnavailableModuleScreen(
                                moduleId = key.toString(),
                                onBack = {
                                    if (currentNav.canGoBack()) currentNav.goBack() else currentNav.select(Home)
                                },
                            )
                        }
                    },
                ) {
                    installers.forEach { installer -> installer.install(this) }
                }
            val decorated: (NavKey) -> NavEntry<NavKey> = { key ->
                val sceneEntry: NavEntry<NavKey> = production(key)
                NavEntry(key = key, contentKey = sceneEntry.contentKey, metadata = sceneEntry.metadata) { currentKey ->
                    // 经 CompositionLocal 动态读取当前导航器与底栏顺序，防止被缓存的 NavEntry 沿用旧顺序。
                    val liveNavigator: TopLevelNavigation = LocalMaiNavigator.current as TopLevelNavigation
                    val liveNavItems: List<ShellNavItem> = LocalShellNavItems.current
                    ShellPageContainer(
                        destination = currentKey as Destination,
                        navigator = liveNavigator,
                        navItems = liveNavItems,
                    ) {
                        sceneEntry.Content()
                    }
                }
            }
            decorated
        }
    val storeOwner: ViewModelStoreOwner =
        remember(sessionId) { viewModelStoreOwnerOf(appViewModel.storeFor(sessionId)) }
    val entries =
        navigator.decoratedEntries(
            entryProvider = provider,
            viewModelStoreOwner = storeOwner,
            viewModelScopeKey = sessionId,
        )
    var searchVisible: Boolean by rememberSaveable { mutableStateOf(false) }
    val searchController: GlobalSearchController =
        remember {
            object : GlobalSearchController {
                override fun open() {
                    searchVisible = true
                }
            }
        }
    val sheetAppearance: BottomSheetAppearance? = shellBottomSheetAppearance(themeStyle)
    val sidePanelAppearance: SidePanelAppearance = shellSidePanelAppearance()
    CompositionLocalProvider(
        LocalMaiNavigator provides navigator,
        LocalShellNavItems provides navItems,
        LocalGlobalSearch provides searchController,
        LocalBottomSheetAppearance provides sheetAppearance,
        LocalSidePanelAppearance provides sidePanelAppearance,
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (unverified) {
                    // 提示条在最上面时承担状态栏内边距，下面的全部场景不再重复留白（§11.3 第 3 条）。
                    UnverifiedBanner(modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars))
                }
                AppMenuHost(
                    selectedItem = appMenuItemFor(navigator.currentEntry),
                    onOpenSettings = { navigator.navigate(Settings) },
                    onOpenProfiles = { navigator.navigate(ConnectionDestination.ProfileList) },
                    onOpenStorage = { navigator.navigate(LocalStorage()) },
                    onOpenAbout = { navigator.navigate(About) },
                    onLogout = { navigator.requestLeave(onLogout) },
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .then(
                                if (unverified) {
                                    Modifier.consumeWindowInsets(WindowInsets.statusBars)
                                } else {
                                    Modifier
                                },
                            ),
                ) {
                    ShellNavigationLayout(
                        navItems = navItems,
                        navigator = navigator,
                        onOpenCatalog = { navigator.navigate(ModuleCatalog) },
                    ) { contentModifier ->
                        ShellNavDisplay(
                            entries = entries,
                            navigator = navigator,
                            modifier = contentModifier,
                        )
                    }
                }
            }
            if (searchVisible) {
                GlobalSearchOverlay(
                    modules = modules,
                    dispatchers = dispatchers,
                    onDismiss = { searchVisible = false },
                    onSelect = { destination ->
                        searchVisible = false
                        navigator.navigate(destination)
                    },
                    searchSources = searchSources,
                    profiles = savedProfiles,
                    currentProfileId = profile.id,
                    onSwitchProfile = { profileId ->
                        searchVisible = false
                        onSelectProfile(profileId)
                    },
                )
            }
            InAppAlertBannerHost(
                bus = inAppAlertBus,
                onOpenAlert = { event ->
                    onMarkNotificationRead(event.id)
                    val targetDestination: Destination? =
                        resolveNotificationDestination(
                            appTarget = event.target,
                            systemRoute = event.systemRoute,
                            modules = modules,
                            currentProfileId = profile.id.value,
                        )
                    (targetDestination ?: Notifications()).let(navigator::selectRoot)
                },
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }
}

private fun resolveNotificationDestination(
    appTarget: ApplicationNotificationTarget?,
    systemRoute: String?,
    modules: List<ModuleDescriptor>,
    currentProfileId: String,
): Destination? {
    appTarget?.let { target ->
        modules.resolveNotification(target, currentProfileId)?.let { resolved -> return resolved }
    }
    return when (systemRoute) {
        SystemNotificationRoutes.PANEL_LOGS -> PanelLogs
        SystemNotificationRoutes.STORAGE -> LocalStorage(profileId = currentProfileId)
        else -> null
    }
}

/** 当前页面对应的菜单条目；普通页面保持没有对应条目。 */
internal fun appMenuItemFor(destination: Destination?): AppMenuItem? =
    when (destination) {
        Settings, AppearanceSettings, LanguageSettings, RealtimeSettings, NotificationSettings -> {
            AppMenuItem.Settings
        }

        is LocalStorage -> {
            AppMenuItem.Storage
        }

        About, License, LicenseText, DeveloperTools, CrashLab, PanelLogs -> {
            AppMenuItem.About
        }

        ConnectionDestination.ProfileList, is ConnectionDestination.ProfileEditor -> {
            AppMenuItem.Profiles
        }

        else -> {
            null
        }
    }

/**
 * 一个导航场景的展示包装（docs/ARCHITECTURE.md §10.2）。
 *
 * compact 宽度下，顶层根页面在自己的包装里放底栏，普通二级页面占满区域；wide 宽度下导航常驻在场景之外，
 * 场景只放内容。内容始终是外层 [Column] 的第一个子项，宽度类别变化只改变底栏是否出现，内容槽的位置不变。
 */
@Composable
private fun ShellPageContainer(
    destination: Destination,
    navigator: TopLevelNavigation,
    navItems: List<ShellNavItem>,
    content: @Composable () -> Unit,
) {
    val wide: Boolean = currentMaiWindowClass().width != MaiWidthClass.Compact
    val rootPage: Boolean = !wide && navItems.size > 1 && navigator.isTopLevelRoot(destination)
    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(
                        if (rootPage) {
                            Modifier.consumeWindowInsets(WindowInsets.navigationBars)
                        } else {
                            Modifier
                        },
                    ),
        ) {
            content()
        }
        if (rootPage) {
            ShellBottomBar(navItems = navItems, current = navigator.current, onSelect = navigator::select)
        }
    }
}

/**
 * wide 宽度的常驻侧导航（docs/ARCHITECTURE.md §10.2）。
 *
 * 按保存顺序显示首页、固定应用和目录入口。
 */
@Composable
private fun ShellSideNavigation(
    navItems: List<ShellNavItem>,
    navigator: TopLevelNavigation,
    onOpenCatalog: () -> Unit,
) {
    val currentEntry: Destination? = navigator.currentEntry
    val dividerHeight: Dp = LocalMaiThemeTokens.current.depth.lineWidth
    val homeItem: ShellNavItem? = navItems.firstOrNull()
    MaiSurface(
        kind = MaiSurfaceKind.Panel,
        dock = MaiSurfaceDock.Start,
        modifier =
            Modifier
                .width(SIDE_NAV_WIDTH)
                .fillMaxHeight(),
    ) {
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            if (homeItem != null) {
                item(key = "shell-side-home") {
                    ShellNavigationEntry(
                        item = homeItem.toSideItem(),
                        selected = currentEntry == homeItem.destination,
                        onClick = { navigator.selectRoot(homeItem.destination) },
                    )
                }
                item(key = "shell-side-divider") {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = MaiSpacing.inline)
                                .height(dividerHeight)
                                .background(MaiColor.divider),
                    ) {}
                }
            }
            navItems.drop(1).forEach { shortcut ->
                item(key = "shell-side-module-${shortcut.id}") {
                    ShellNavigationEntry(
                        item = shortcut.toSideItem(),
                        selected = currentEntry == shortcut.destination,
                        onClick = { navigator.selectRoot(shortcut.destination) },
                    )
                }
            }
            item(key = "shell-side-catalog") {
                ShellNavigationEntry(
                    item =
                        ShellNavItem(
                            id = "all-apps",
                            label = R.string.shell_nav_all_apps,
                            title = R.string.shell_nav_all_apps,
                            icon = MaiIcons.Action.more,
                            destination = ModuleCatalog,
                        ).toSideItem(),
                    selected = currentEntry == ModuleCatalog,
                    onClick = onOpenCatalog,
                )
            }
        }
    }
}

/** wide 形态侧导航的宽度，medium 比 expanded 窄。 */
private val SIDE_NAV_WIDTH: Dp
    @Composable get() =
        if (currentMaiWindowClass().width == MaiWidthClass.Medium) {
            MaiSpacing.page * 12
        } else {
            MaiSpacing.page * 15
        }

/**
 * 外壳导航的放置（docs/ARCHITECTURE.md §10.2）。
 *
 * wide 宽度在左侧常驻侧导航，内容占据剩余区域；compact 宽度的底栏由顶层根场景的包装提供，侧导航的槽位
 * 宽度为 0。两种宽度下的子项顺序固定，内容槽位不随窗口宽度移动，`NavDisplay` 的组合不会重建。
 */
@Composable
internal fun ShellNavigationLayout(
    navItems: List<ShellNavItem>,
    navigator: TopLevelNavigation,
    onOpenCatalog: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (Modifier) -> Unit,
) {
    val wide: Boolean = currentMaiWindowClass().width != MaiWidthClass.Compact
    Row(modifier = modifier.fillMaxSize()) {
        Box(
            modifier =
                Modifier
                    .width(if (wide) SIDE_NAV_WIDTH else 0.dp)
                    .fillMaxHeight(),
        ) {
            if (wide) {
                ShellSideNavigation(
                    navItems = navItems,
                    navigator = navigator,
                    onOpenCatalog = onOpenCatalog,
                )
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            content(Modifier.fillMaxSize())
        }
    }
}

/** compact 宽度的底栏；键帽条目由导航套件渲染，标签取简称、单行省略（docs/ARCHITECTURE.md §11.9）。 */
@Composable
private fun ShellBottomBar(
    navItems: List<ShellNavItem>,
    current: Destination,
    onSelect: (Destination) -> Unit,
) {
    val bottomInset: Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    MaiNavigationSuite(
        items = navItems.map { shellItem -> shellItem.toNavigationItem() },
        selectedId = navItems.firstOrNull { shellItem -> shellItem.destination == current }?.id.orEmpty(),
        onSelect = { id -> navItems.firstOrNull { shellItem -> shellItem.id == id }?.let { onSelect(it.destination) } },
        modifier = Modifier.fillMaxWidth(),
        layout = MaiNavigationLayout.Bottom,
        contentPadding =
            PaddingValues(
                start = NAV_CONTENT_PADDING,
                top = NAV_CONTENT_PADDING,
                end = NAV_CONTENT_PADDING,
                bottom = NAV_CONTENT_PADDING + bottomInset,
            ),
    )
}

/** 侧导航条目；条目样式由设计系统给出，选择由调用方处理。 */
@Composable
private fun ShellNavigationEntry(
    item: MaiNavigationItem,
    selected: Boolean,
    onClick: () -> Unit,
) {
    MaiNavigationEntry(
        item = item,
        selected = selected,
        onClick = onClick,
    )
}

/** 导航底部面板的外观：千禧取方角、面板底、token 遮罩与散热栅格；原版返回空，沿用 Material3 默认外观。 */
@Composable
internal fun shellBottomSheetAppearance(themeStyle: MaiThemeStyle): BottomSheetAppearance? =
    if (themeStyle == MaiThemeStyle.Millennium) {
        BottomSheetAppearance(
            shape = MaiShape.sheet,
            containerColor = MaiColor.surface,
            scrimColor = MaiColor.floatShadow,
            dragHandle = { MaiSheetHeatGrille() },
        )
    } else {
        null
    }

/** 大屏面板的外观：面板底与遮罩取主题 token，圆角取对话框的形状（docs/ARCHITECTURE.md §10.3）。 */
@Composable
internal fun shellSidePanelAppearance(): SidePanelAppearance =
    SidePanelAppearance(
        containerColor = MaiColor.surface,
        scrimColor = MaiColor.floatShadow,
        shape = MaiShape.dialog,
    )

/** 导航套件的条目：简称、标题、图标与目的地。 */
internal data class ShellNavItem(
    val id: String,
    @param:StringRes val label: Int,
    @param:StringRes val title: Int,
    val icon: MaiIconRef,
    val destination: Destination,
)

/** 底栏与侧栏使用的条目：文字取简称。 */
@Composable
private fun ShellNavItem.toNavigationItem(): MaiNavigationItem =
    MaiNavigationItem(
        id = id,
        label = stringResource(label),
        icon = icon,
    )

/** 侧导航使用的条目：文字取完整标题。 */
@Composable
private fun ShellNavItem.toSideItem(): MaiNavigationItem =
    MaiNavigationItem(
        id = id,
        label = stringResource(title),
        icon = icon,
    )

/** 首页与底栏挂载模块的条目，首页固定在最前。 */
private fun shellNavItems(navModules: List<ModuleDescriptor>): List<ShellNavItem> =
    listOf(
        ShellNavItem(
            id = HomeModule.id,
            label = HomeModule.shortTitle,
            title = HomeModule.title,
            icon = HomeModule.icon,
            destination = Home,
        ),
    ) +
        navModules.map { module -> module.toShellNavItem() }

/** 当前主界面的导航栏条目列表；供各顶层场景动态读取最新固定顺序。 */
private val LocalShellNavItems: ProvidableCompositionLocal<List<ShellNavItem>> =
    compositionLocalOf { emptyList() }

/** 导航容器的基础内边距；系统栏安全区由外壳加在它上面。 */
private val NAV_CONTENT_PADDING: Dp = 10.dp

/** 交给 `NavDisplay` 的条目；外层布局让同一个实例占据完整内容区域，页面切换不带转场动画。 */
@Composable
private fun ShellNavDisplay(
    entries: List<NavEntry<NavKey>>,
    navigator: TopLevelNavigation,
    modifier: Modifier,
) {
    val sceneStrategies = rememberMaiSceneStrategies(onOverlayRemoved = navigator::onOverlaySceneRemoved)
    MaiNavDisplay(
        entries = entries,
        onBack = { navigator.goBack() },
        sceneStrategies = sceneStrategies,
        modifier = modifier.background(MaiColor.background),
    )
}

/** 模块在侧导航里的条目描述。 */
private fun ModuleDescriptor.toShellNavItem(): ShellNavItem =
    ShellNavItem(
        id = id,
        label = shortTitle,
        title = title,
        icon = icon,
        destination = entry,
    )
