package io.github.chinokou.maipanel.shell

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.common.lock.LockState
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.designsystem.component.MaiNavigationEntry
import io.github.chinokou.maipanel.core.designsystem.component.MaiNavigationItem
import io.github.chinokou.maipanel.core.designsystem.component.MaiNavigationLayout
import io.github.chinokou.maipanel.core.designsystem.component.MaiNavigationSuite
import io.github.chinokou.maipanel.core.designsystem.component.MaiSheetHeatGrille
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.BottomSheetAppearance
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.LocalBottomSheetAppearance
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.TopLevelNavigation
import io.github.chinokou.maipanel.core.navigation.connection.ConnectionDestination
import io.github.chinokou.maipanel.core.navigation.decoratedEntries
import io.github.chinokou.maipanel.core.navigation.home.Home
import io.github.chinokou.maipanel.core.navigation.home.HomeModule
import io.github.chinokou.maipanel.core.navigation.home.ModuleCatalog
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.navigation.rememberMaiSceneStrategies
import io.github.chinokou.maipanel.core.navigation.rememberTopLevelNavigation
import io.github.chinokou.maipanel.core.navigation.settings.About
import io.github.chinokou.maipanel.core.navigation.settings.Benchmarks
import io.github.chinokou.maipanel.core.navigation.settings.DeveloperTools
import io.github.chinokou.maipanel.core.navigation.settings.License
import io.github.chinokou.maipanel.core.navigation.settings.LicenseText
import io.github.chinokou.maipanel.core.navigation.settings.Settings
import io.github.chinokou.maipanel.core.navigation.titleRes
import io.github.chinokou.maipanel.core.ui.home.GlobalSearchController
import io.github.chinokou.maipanel.core.ui.home.LocalGlobalSearch
import io.github.chinokou.maipanel.core.ui.template.MaiWidthClass
import io.github.chinokou.maipanel.core.ui.template.currentMaiWindowClass
import io.github.chinokou.maipanel.diagnostics.BenchmarkNavigationActions
import io.github.chinokou.maipanel.diagnostics.LocalBenchmarkRunner
import io.github.chinokou.maipanel.diagnostics.benchmarkEntry
import io.github.chinokou.maipanel.feature.connection.ui.maintenance.ConnectionMaintenanceController
import io.github.chinokou.maipanel.feature.connection.ui.maintenance.ConnectionMaintenanceState
import androidx.lifecycle.viewmodel.ViewModelStoreOwner as viewModelStoreOwnerOf

/**
 * 已登录状态的主界面（docs/ARCHITECTURE.md §10.2、§10.3）。
 *
 * 顶层目的地是首页与底栏挂载的模块，首页固定在最前并按 [navModules] 的顺序排列其余顶层。外层布局让
 * 同一个 `NavDisplay` 占据完整内容区域：主导航的测量放在顶层根场景自己的展示包装里，普通二级页面的
 * 包装没有导航且占满区域，两种页面作为独立场景参与转场。compact 宽度是底栏、medium 宽度是侧栏，
 * expanded 宽度是模块抽屉；三者都只出现在顶层根页面。
 *
 * 左侧应用菜单在外层包裹全部场景，首页顶部行的三横线打开它；菜单条目在抽屉收起后导航一次。未挂载的
 * 模块从首页、菜单或搜索打开时作为普通页面压进当前顶层的返回记录。
 *
 * @param profile 当前实例档案。
 * @param sessionId 当前会话 id。
 * @param installers 各 feature 的条目注册。
 * @param modules 全部模块描述，首页应用区、"全部应用"页与全局搜索使用。
 * @param navModules 底栏挂载的模块，按底栏顺序；已按注册表校验。
 * @param unverified 服务端版本未经验证；显示全局提示条。
 * @param appViewModel Activity 级的会话存储持有者。
 * @param dispatchers 协程调度器。
 * @param lockState 应用锁状态；锁定时关闭应用菜单。
 * @param wizardReturnProfileId 配置向导完成后要恢复到编辑页的实例 id；为空表示没有待恢复的目标。
 * @param onWizardReturnHandled 编辑页恢复之后清除待恢复目标。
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
    lockState: LockState = LockState.Unlocked,
    wizardReturnProfileId: String? = null,
    onWizardReturnHandled: () -> Unit = {},
    modifier: Modifier = Modifier,
    themeStyle: MaiThemeStyle = MaiThemeStyle.Millennium,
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
    val navItems: List<ShellNavItem> = remember(navModules) { shellNavItems(navModules = navModules) }
    val mountedIds: Set<String> = remember(navModules) { navModules.map { module -> module.id }.toSet() }
    val provider =
        remember(installers, navItems, modules, mountedIds) {
            val production: (NavKey) -> NavEntry<NavKey> =
                entryProvider<NavKey> {
                    installers.forEach { installer -> installer.install(this) }
                }
            val decorated: (NavKey) -> NavEntry<NavKey> = { key ->
                val productionEntry: NavEntry<NavKey> = production(key)
                val sceneEntry: NavEntry<NavKey> = benchmarkEntry(key, productionEntry) { navigator.currentEntry }
                val destination: Destination? = key as? Destination
                val metadata: Map<String, Any> =
                    if (destination == null) {
                        sceneEntry.metadata
                    } else {
                        sceneEntry.metadata + (SCENE_DESTINATION_KEY to destination)
                    }
                NavEntry(key = key, contentKey = sceneEntry.contentKey, metadata = metadata) { currentKey ->
                    ShellPageContainer(
                        destination = currentKey as Destination,
                        navigator = navigator,
                        navItems = navItems,
                        modules = modules,
                        mountedIds = mountedIds,
                        onOpenCatalog = { navigator.navigate(ModuleCatalog) },
                    ) {
                        sceneEntry.Content()
                    }
                }
            }
            decorated
        }
    LocalBenchmarkRunner.current?.let { runner -> BenchmarkNavigationActions(runner, navigator) }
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
    CompositionLocalProvider(
        LocalMaiNavigator provides navigator,
        LocalGlobalSearch provides searchController,
        LocalBottomSheetAppearance provides sheetAppearance,
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (unverified) {
                    // 提示条在最上面时承担状态栏内边距，下面的全部场景不再重复留白（§11.3 第 3 条）。
                    UnverifiedBanner(modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars))
                }
                AppMenuHost(
                    selectedItem = appMenuItemFor(navigator.currentEntry),
                    menuEnabled = lockState == LockState.Unlocked,
                    onOpenSettings = { navigator.navigate(Settings) },
                    onOpenProfiles = { navigator.navigate(ConnectionDestination.ProfileList) },
                    onOpenAbout = { navigator.navigate(About) },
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
                    ShellNavDisplay(
                        entries = entries,
                        navigator = navigator,
                        topLevels = topLevels,
                        modifier = Modifier.fillMaxSize(),
                    )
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
                )
            }
        }
    }
}

/** 当前页面对应的菜单条目；普通页面保持没有对应条目。 */
internal fun appMenuItemFor(destination: Destination?): AppMenuItem? =
    when (destination) {
        Settings, DeveloperTools, Benchmarks, License, LicenseText -> AppMenuItem.Settings
        About -> AppMenuItem.About
        ConnectionDestination.ProfileList, is ConnectionDestination.ProfileEditor -> AppMenuItem.Profiles
        else -> null
    }

/**
 * 一个导航场景的展示包装（docs/ARCHITECTURE.md §10.2）。
 *
 * 顶层根页面在自己的包装里为导航留出空间，普通二级页面的包装没有导航并占满区域；两种页面都是独立
 * 场景，离开根页面时导航与内容一起被新页覆盖，返回时一起显露。`NavDisplay` 的测量约束因此不随导航
 * 形态变化。
 */
@Composable
private fun ShellPageContainer(
    destination: Destination,
    navigator: TopLevelNavigation,
    navItems: List<ShellNavItem>,
    modules: List<ModuleDescriptor>,
    mountedIds: Set<String>,
    onOpenCatalog: () -> Unit,
    content: @Composable () -> Unit,
) {
    val rootPage: Boolean = navigator.isTopLevelRoot(destination)
    if (!rootPage) {
        Box(modifier = Modifier.fillMaxSize()) { content() }
        return
    }
    ShellNavigationLayout(
        navItems = navItems,
        modules = modules,
        mountedIds = mountedIds,
        navigator = navigator,
        onOpenCatalog = onOpenCatalog,
    ) { contentModifier ->
        Box(modifier = contentModifier) { content() }
    }
}

/** 外壳的导航形态（docs/ARCHITECTURE.md §10.2）。 */
internal enum class ShellChrome {
    /** 没有导航套件：顶层少于两项。 */
    None,

    /** compact 宽度的底栏。 */
    BottomBar,

    /** medium 宽度的侧栏。 */
    Rail,

    /** expanded 宽度的抽屉。 */
    Drawer,
}

/** 顶层根页面共用的导航部件与安全区处理。 */
@Composable
internal fun ShellNavigationLayout(
    navItems: List<ShellNavItem>,
    modules: List<ModuleDescriptor>,
    mountedIds: Set<String>,
    navigator: TopLevelNavigation,
    onOpenCatalog: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (Modifier) -> Unit,
) {
    val chrome: ShellChrome = shellChromeFor(navItems.size, currentMaiWindowClass().width)
    ShellScaffold(
        chrome = chrome,
        modifier = modifier,
        bottomBar = { ShellBottomBar(navItems, navigator.current, navigator::select) },
        rail = { ShellRail(navItems, navigator.current, navigator::select) },
        drawer = { ShellDrawer(modules, navItems, mountedIds, navigator, onOpenCatalog) },
    ) {
        content(
            Modifier.fillMaxSize().then(
                if (chrome == ShellChrome.BottomBar) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier,
            ),
        )
    }
}

internal fun shellChromeFor(
    topLevelCount: Int,
    widthClass: MaiWidthClass,
): ShellChrome =
    when {
        topLevelCount < 2 -> ShellChrome.None
        widthClass == MaiWidthClass.Compact -> ShellChrome.BottomBar
        widthClass == MaiWidthClass.Medium -> ShellChrome.Rail
        else -> ShellChrome.Drawer
    }

/**
 * 外壳布局：导航部件按形态出现在内容周围。
 *
 * [content] 在四种形态下都是同一个组合位置，切换形态只改变导航部件与内容的内边距。
 *
 * @param chrome 导航形态。
 * @param modifier 修饰符。
 * @param bottomBar compact 宽度的底栏。
 * @param rail medium 宽度的侧栏。
 * @param drawer expanded 宽度的抽屉。
 * @param content 内容区。
 */
@Composable
internal fun ShellScaffold(
    chrome: ShellChrome,
    modifier: Modifier = Modifier,
    bottomBar: @Composable () -> Unit = {},
    rail: @Composable () -> Unit = {},
    drawer: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    Layout(
        modifier = modifier,
        contents =
            listOf(
                {
                    when (chrome) {
                        ShellChrome.BottomBar -> bottomBar()
                        ShellChrome.Rail -> rail()
                        ShellChrome.Drawer -> drawer()
                        ShellChrome.None -> Unit
                    }
                },
                content,
            ),
    ) { (chromeContent, contentMeasurables), constraints ->
        val width: Int = constraints.maxWidth
        val height: Int = constraints.maxHeight
        val chromePlaceable: Placeable? =
            chromeContent.firstOrNull()?.let { measurable ->
                when (chrome) {
                    ShellChrome.BottomBar -> {
                        measurable.measure(Constraints(minWidth = width, maxWidth = width, maxHeight = height))
                    }

                    ShellChrome.Rail -> {
                        measurable.measure(Constraints(maxWidth = width, minHeight = height, maxHeight = height))
                    }

                    ShellChrome.Drawer -> {
                        measurable.measure(Constraints(maxWidth = width, maxHeight = height))
                    }

                    ShellChrome.None -> {
                        null
                    }
                }
            }
        val contentWidth: Int =
            when (chrome) {
                ShellChrome.Rail, ShellChrome.Drawer -> (width - (chromePlaceable?.width ?: 0)).coerceAtLeast(0)
                ShellChrome.BottomBar, ShellChrome.None -> width
            }
        val contentHeight: Int =
            when (chrome) {
                ShellChrome.BottomBar -> (height - (chromePlaceable?.height ?: 0)).coerceAtLeast(0)
                ShellChrome.Rail, ShellChrome.Drawer, ShellChrome.None -> height
            }
        val contentPlaceable: Placeable? =
            contentMeasurables.firstOrNull()?.measure(Constraints.fixed(contentWidth, contentHeight))
        layout(width, height) {
            when (chrome) {
                ShellChrome.BottomBar -> {
                    contentPlaceable?.placeRelative(0, 0)
                    chromePlaceable?.placeRelative(0, height - (chromePlaceable.height))
                }

                ShellChrome.Rail, ShellChrome.Drawer -> {
                    chromePlaceable?.placeRelative(0, 0)
                    contentPlaceable?.placeRelative(chromePlaceable?.width ?: 0, 0)
                }

                ShellChrome.None -> {
                    contentPlaceable?.placeRelative(0, 0)
                }
            }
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

/** medium 宽度的侧栏；条目与选中规则与底栏相同。 */
@Composable
private fun ShellRail(
    navItems: List<ShellNavItem>,
    current: Destination,
    onSelect: (Destination) -> Unit,
) {
    val topInset: Dp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset: Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(modifier = Modifier.fillMaxHeight()) {
        MaiSurface(kind = MaiSurfaceKind.Shell, modifier = Modifier.fillMaxHeight()) {
            MaiNavigationSuite(
                items = navItems.map { shellItem -> shellItem.toNavigationItem() },
                selectedId = navItems.firstOrNull { shellItem -> shellItem.destination == current }?.id.orEmpty(),
                onSelect = { id -> navItems.firstOrNull { shellItem -> shellItem.id == id }?.let { onSelect(it.destination) } },
                layout = MaiNavigationLayout.Rail,
                contentPadding =
                    PaddingValues(
                        start = NAV_CONTENT_PADDING,
                        top = NAV_CONTENT_PADDING + topInset,
                        end = NAV_CONTENT_PADDING,
                        bottom = NAV_CONTENT_PADDING + bottomInset,
                    ),
            )
        }
    }
}

/** 展开抽屉；抽屉条目的宽度与标签样式由设计系统给出，选择由调用方处理。 */
@Composable
private fun ShellDrawerEntry(
    item: ShellNavItem,
    selected: Boolean,
    onClick: () -> Unit,
) {
    MaiNavigationEntry(
        item = item.toDrawerItem(),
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

/** 抽屉使用的条目：文字取完整标题。 */
@Composable
private fun ShellNavItem.toDrawerItem(): MaiNavigationItem =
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
        navModules.map { module ->
            ShellNavItem(
                id = module.id,
                label = module.shortTitle,
                title = module.title,
                icon = module.icon,
                destination = module.entry,
            )
        }

/** 导航容器的基础内边距；系统栏安全区由外壳加在它上面。 */
private val NAV_CONTENT_PADDING: Dp = 10.dp

/** 交给 `NavDisplay` 的条目与转场；外层布局让同一个实例占据完整内容区域。 */
@Composable
private fun ShellNavDisplay(
    entries: List<NavEntry<NavKey>>,
    navigator: TopLevelNavigation,
    topLevels: List<Destination>,
    modifier: Modifier,
) {
    val sceneStrategies = rememberMaiSceneStrategies()
    val enterTransition = maiScreenTransition<NavKey>(topLevels = topLevels)
    val popTransition = maiScreenPopTransition<NavKey>(topLevels = topLevels)
    NavDisplay(
        entries = entries,
        onBack = { navigator.goBack() },
        sceneStrategies = sceneStrategies,
        transitionSpec = enterTransition,
        popTransitionSpec = popTransition,
        predictivePopTransitionSpec = { popTransition.invoke(this) },
        modifier = modifier,
    )
}

/**
 * expanded 宽度的抽屉。
 *
 * 先列顶层条目（首页与挂载模块），再按分组列出全部模块，末尾是"全部应用"入口。顶层条目的选中项
 * 是当前顶层；未挂载模块按当前顶层的最后一项判断，因此同一个模块在两处都能看到选中状态。
 */
@Composable
private fun ShellDrawer(
    modules: List<ModuleDescriptor>,
    navItems: List<ShellNavItem>,
    mountedIds: Set<String>,
    navigator: TopLevelNavigation,
    onOpenCatalog: () -> Unit,
) {
    val current: Destination = navigator.current
    val currentEntry: Destination? = navigator.currentEntry
    val context = LocalContext.current
    val dividerHeight: Dp = LocalMaiThemeTokens.current.depth.lineWidth
    val groupedModules: List<Pair<AreaGroup, List<ModuleDescriptor>>> =
        AreaGroup.entries.map { group ->
            group to
                modules
                    .filter { module -> module.group == group }
                    .sortedBy { module -> context.resources.getString(module.title) }
        }
    MaiSurface(
        kind = MaiSurfaceKind.Panel,
        modifier =
            Modifier
                .width(DRAWER_WIDTH)
                .fillMaxHeight()
                .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(count = navItems.size, key = { index -> "shell-top-$index" }) { index ->
                val shellItem: ShellNavItem = navItems[index]
                ShellDrawerEntry(
                    item = shellItem,
                    selected = shellItem.destination == current,
                    onClick = { navigator.select(shellItem.destination) },
                )
            }
            item(key = "shell-drawer-divider") {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = MaiSpacing.inline)
                            .height(dividerHeight)
                            .background(MaiColor.divider),
                ) {}
            }
            groupedModules.forEach { (group, groupModules) ->
                if (groupModules.isNotEmpty()) {
                    item(key = "shell-group-${group.name}") {
                        MaiText(
                            text = stringResource(group.titleRes),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline)
                                    .semantics { heading() },
                        )
                    }
                    items(count = groupModules.size, key = { index -> "shell-module-${groupModules[index].id}" }) { index ->
                        val module: ModuleDescriptor = groupModules[index]
                        ShellDrawerEntry(
                            item = module.toShellNavItem(),
                            selected =
                                if (module.id in mountedIds) {
                                    current == module.entry
                                } else {
                                    currentEntry == module.entry
                                },
                            onClick = { navigator.navigate(module.entry) },
                        )
                    }
                }
            }
            item(key = "shell-all-modules") {
                ShellDrawerEntry(
                    item =
                        ShellNavItem(
                            id = "all-apps",
                            label = R.string.shell_nav_all_apps,
                            title = R.string.shell_nav_all_apps,
                            icon = MaiIcons.Action.more,
                            destination = ModuleCatalog,
                        ),
                    selected = false,
                    onClick = onOpenCatalog,
                )
            }
        }
    }
}

/** 模块在抽屉里的条目描述。 */
private fun ModuleDescriptor.toShellNavItem(): ShellNavItem =
    ShellNavItem(
        id = id,
        label = shortTitle,
        title = title,
        icon = icon,
        destination = entry,
    )

/** expanded 抽屉的宽度。 */
private val DRAWER_WIDTH: Dp
    @Composable get() = MaiSpacing.page * 15
