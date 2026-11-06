package io.github.chinokou.maipanel.shell

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.ViewModelStoreOwner
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.TopLevelNavigation
import io.github.chinokou.maipanel.core.navigation.decoratedEntries
import io.github.chinokou.maipanel.core.navigation.home.Home
import io.github.chinokou.maipanel.core.navigation.home.HomeModule
import io.github.chinokou.maipanel.core.navigation.home.ModuleCatalog
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.navigation.rememberMaiSceneStrategies
import io.github.chinokou.maipanel.core.navigation.rememberTopLevelNavigation
import io.github.chinokou.maipanel.core.navigation.titleRes
import io.github.chinokou.maipanel.core.ui.home.GlobalSearchController
import io.github.chinokou.maipanel.core.ui.home.LocalGlobalSearch
import io.github.chinokou.maipanel.core.ui.template.MaiWidthClass
import io.github.chinokou.maipanel.core.ui.template.currentMaiWindowClass
import androidx.lifecycle.viewmodel.ViewModelStoreOwner as viewModelStoreOwnerOf

/**
 * 已登录状态的主界面（docs/ARCHITECTURE.md §10.2、§10.3）。
 *
 * 顶层目的地是首页与底栏挂载的模块，首页固定在最前并按 [navModules] 的顺序排列其余顶层；顶层少于
 * 两项时不显示导航套件。compact 宽度是底栏、medium 宽度是侧栏，expanded 宽度是抽屉（先列顶层条目，
 * 再按分组列出全部模块，末尾是"全部模块"入口）。三者都经 [ShellScaffold] 围绕同一个内容组合位置，
 * 每次组合只有一个 `NavDisplay` 实例。未挂载的模块从首页或搜索打开时作为普通页面压进当前顶层的
 * 返回记录。
 *
 * @param profile 当前实例档案。
 * @param sessionId 当前会话 id。
 * @param installers 各 feature 的条目注册。
 * @param modules 全部模块描述，"全部模块"分组与全局搜索使用。
 * @param navModules 底栏挂载的模块，按底栏顺序；已按注册表校验。
 * @param unverified 服务端版本未经验证；显示全局提示条。
 * @param appViewModel Activity 级的会话存储持有者。
 * @param dispatchers 协程调度器。
 * @param modifier 修饰符。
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
    modifier: Modifier = Modifier,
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
    val provider =
        remember(installers) {
            entryProvider<NavKey> {
                installers.forEach { installer -> installer.install(this) }
            }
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
    val windowClass = currentMaiWindowClass()
    val navItems: List<ShellNavItem> = remember(navModules) { shellNavItems(navModules = navModules) }
    val chrome: ShellChrome =
        when {
            topLevels.size < 2 -> ShellChrome.None
            windowClass.width == MaiWidthClass.Compact -> ShellChrome.BottomBar
            windowClass.width == MaiWidthClass.Medium -> ShellChrome.Rail
            else -> ShellChrome.Drawer
        }
    CompositionLocalProvider(
        LocalMaiNavigator provides navigator,
        LocalGlobalSearch provides searchController,
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (unverified) {
                    // 提示条在最上面时承担状态栏内边距，下面的页面不再重复留白（§11.3 第 3 条）。
                    UnverifiedBanner(modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars))
                }
                ShellScaffold(
                    chrome = chrome,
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
                    bottomBar = {
                        ShellBottomBar(
                            navItems = navItems,
                            current = navigator.current,
                            onSelect = navigator::select,
                        )
                    },
                    rail = {
                        ShellRail(
                            navItems = navItems,
                            current = navigator.current,
                            onSelect = navigator::select,
                        )
                    },
                    drawer = {
                        ShellDrawer(
                            modules = modules,
                            navItems = navItems,
                            mountedIds = navModules.map { module -> module.id }.toSet(),
                            navigator = navigator,
                            onOpenCatalog = { navigator.navigate(ModuleCatalog()) },
                        )
                    },
                ) {
                    // 内容只有一个组合位置：切换窗口类别只改变周围部件与内边距，NavDisplay 保持同一个实例。
                    ShellNavDisplay(
                        entries = entries,
                        navigator = navigator,
                        topLevels = topLevels,
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .then(
                                    if (chrome == ShellChrome.BottomBar) {
                                        // 底栏自身承担导航栏的内边距，页面不再重复留白。
                                        Modifier.consumeWindowInsets(WindowInsets.navigationBars)
                                    } else {
                                        Modifier
                                    },
                                ),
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

/** 外壳的导航形态（docs/ARCHITECTURE.md §10.2）。 */
private enum class ShellChrome {
    /** 没有导航套件：顶层少于两项。 */
    None,

    /** compact 宽度的底栏。 */
    BottomBar,

    /** medium 宽度的侧栏。 */
    Rail,

    /** expanded 宽度的抽屉。 */
    Drawer,
}

/**
 * 外壳布局：导航部件按形态出现在内容周围。
 *
 * [content] 在四种形态下都是同一个组合位置，切换形态只改变导航部件与内容的内边距，
 * 交给它的 `NavDisplay` 因此保持同一个实例，转场与保存状态不因窗口宽度变化重置
 * （docs/ARCHITECTURE.md §10.2、§10.3 第 3 条）。
 *
 * @param chrome 导航形态。
 * @param modifier 修饰符。
 * @param bottomBar compact 宽度的底栏。
 * @param rail medium 宽度的侧栏。
 * @param drawer expanded 宽度的抽屉。
 * @param content 内容区。
 */
@Composable
private fun ShellScaffold(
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

/** compact 宽度的底栏；标签取简称、单行省略（docs/ARCHITECTURE.md §11.9）。 */
@Composable
private fun ShellBottomBar(
    navItems: List<ShellNavItem>,
    current: Destination,
    onSelect: (Destination) -> Unit,
) {
    NavigationBar(
        containerColor = MaiColor.background,
        contentColor = MaiColor.content,
    ) {
        navItems.forEach { shellItem ->
            NavigationBarItem(
                selected = shellItem.destination == current,
                onClick = { onSelect(shellItem.destination) },
                icon = { MaiIcon(ref = shellItem.icon, contentDescription = null) },
                label = {
                    MaiText(
                        text = stringResource(shellItem.label),
                        role = MaiTextRole.Caption,
                        maxLines = 1,
                    )
                },
            )
        }
    }
}

/** medium 宽度的侧栏；条目与选中规则与底栏相同。 */
@Composable
private fun ShellRail(
    navItems: List<ShellNavItem>,
    current: Destination,
    onSelect: (Destination) -> Unit,
) {
    NavigationRail(
        containerColor = MaiColor.background,
        contentColor = MaiColor.content,
    ) {
        navItems.forEach { shellItem ->
            NavigationRailItem(
                selected = shellItem.destination == current,
                onClick = { onSelect(shellItem.destination) },
                icon = { MaiIcon(ref = shellItem.icon, contentDescription = null) },
                label = {
                    MaiText(
                        text = stringResource(shellItem.label),
                        role = MaiTextRole.Caption,
                        maxLines = 1,
                    )
                },
            )
        }
    }
}

/** 导航套件的条目：简称、标题、图标与目的地。 */
private data class ShellNavItem(
    @param:StringRes val label: Int,
    @param:StringRes val title: Int,
    val icon: MaiIconRef,
    val destination: Destination,
)

/** 首页与底栏挂载模块的条目，首页固定在最前。 */
private fun shellNavItems(navModules: List<ModuleDescriptor>): List<ShellNavItem> =
    listOf(
        ShellNavItem(
            label = HomeModule.shortTitle,
            title = HomeModule.title,
            icon = HomeModule.icon,
            destination = Home,
        ),
    ) +
        navModules.map { module ->
            ShellNavItem(
                label = module.shortTitle,
                title = module.title,
                icon = module.icon,
                destination = module.entry,
            )
        }

/** 交给 `NavDisplay` 的条目与转场；导航套件换形态时保持同一个实例。 */
@Composable
private fun ShellNavDisplay(
    entries: List<NavEntry<NavKey>>,
    navigator: TopLevelNavigation,
    topLevels: List<Destination>,
    modifier: Modifier,
) {
    val topLevelSet: Set<Destination> = remember(topLevels) { topLevels.toSet() }
    val sceneStrategies = rememberMaiSceneStrategies()
    NavDisplay(
        entries = entries,
        onBack = { navigator.goBack() },
        sceneStrategies = sceneStrategies,
        transitionSpec = maiScreenTransition(topLevels = topLevelSet),
        popTransitionSpec = maiScreenPopTransition(topLevels = topLevelSet),
        modifier = modifier,
    )
}

/**
 * expanded 宽度的抽屉。
 *
 * 先列顶层条目（首页与挂载模块），再按分组列出全部模块，末尾是"全部模块"入口。顶层条目的选中项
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
                DrawerRow(
                    title = stringResource(shellItem.title),
                    icon = shellItem.icon,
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
                            role = MaiTextRole.Subtitle,
                            tone = MaiTextTone.Secondary,
                            modifier = Modifier.padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
                        )
                    }
                    items(count = groupModules.size, key = { index -> "shell-module-${groupModules[index].id}" }) { index ->
                        val module: ModuleDescriptor = groupModules[index]
                        DrawerRow(
                            title = stringResource(module.title),
                            icon = module.icon,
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
                DrawerRow(
                    title = stringResource(R.string.shell_nav_all_modules),
                    icon = MaiIcons.Action.more,
                    selected = false,
                    onClick = onOpenCatalog,
                )
            }
        }
    }
}

/** 抽屉中的一行：图标与标题，选中时用底色与强调文字表达。 */
@Composable
private fun DrawerRow(
    title: String,
    icon: MaiIconRef,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .selectable(selected = selected, role = Role.Tab, onClick = onClick)
                .background(if (selected) MaiColor.surfaceSunken else Color.Transparent)
                .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.listItem),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MaiIcon(
            ref = icon,
            contentDescription = null,
            tint = if (selected) MaiColor.accentText else MaiColor.content,
        )
        Spacer(modifier = Modifier.width(MaiSpacing.inline))
        MaiText(
            text = title,
            role = MaiTextRole.Body,
            tone = if (selected) MaiTextTone.AccentText else MaiTextTone.Content,
            maxLines = 1,
        )
    }
}

/** expanded 抽屉的宽度。 */
private val DRAWER_WIDTH: Dp
    @Composable get() = MaiSpacing.page * 15
