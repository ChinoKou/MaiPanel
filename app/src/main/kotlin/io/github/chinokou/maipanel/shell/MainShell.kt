package io.github.chinokou.maipanel.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModelStoreOwner
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.AreaDescriptor
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.TopLevelNavigation
import io.github.chinokou.maipanel.core.navigation.decoratedEntries
import io.github.chinokou.maipanel.core.navigation.destination
import io.github.chinokou.maipanel.core.navigation.openArea
import io.github.chinokou.maipanel.core.navigation.overview.Overview
import io.github.chinokou.maipanel.core.navigation.rememberMaiSceneStrategies
import io.github.chinokou.maipanel.core.navigation.rememberTopLevelNavigation
import io.github.chinokou.maipanel.core.navigation.settings.Settings
import io.github.chinokou.maipanel.core.navigation.shell.Catalog
import io.github.chinokou.maipanel.core.navigation.titleRes
import io.github.chinokou.maipanel.core.ui.template.MaiWidthClass
import io.github.chinokou.maipanel.core.ui.template.currentMaiWindowClass
import androidx.lifecycle.viewmodel.ViewModelStoreOwner as viewModelStoreOwnerOf

/**
 * 已登录状态的主界面（docs/ARCHITECTURE.md §10.2、§10.3）。
 *
 * 三个顶层目的地各有自己的 back stack；compact 用底部导航栏、medium 用侧边导航栏、expanded 用
 * 常驻抽屉并直接列出功能目录。条目由各 feature 的 [EntryInstaller] 装入，功能目录的条目由外壳注册。
 * 条目级 ViewModel 的存储按会话 id 由 [AppViewModel] 提供，跨 Activity 重建存活。
 *
 * @param profile 当前实例档案。
 * @param sessionId 当前会话 id。
 * @param installers 各 feature 的条目注册。
 * @param areas 功能目录的区域描述。
 * @param unverified 服务端版本未经验证；显示全局提示条。
 * @param appViewModel Activity 级的会话存储持有者。
 * @param modifier 修饰符。
 */
@Composable
internal fun MainShell(
    profile: BackendProfile,
    sessionId: String,
    installers: Set<EntryInstaller>,
    areas: List<AreaDescriptor>,
    unverified: Boolean,
    appViewModel: AppViewModel,
    dispatchers: AppDispatchers,
    modifier: Modifier = Modifier,
) {
    val navigator: TopLevelNavigation =
        rememberTopLevelNavigation(
            profileKey = profile.id.value,
            start = Overview,
            topLevels = TOP_LEVELS,
        )
    val resources = LocalResources.current
    val groups: List<AreaGroupAreas> =
        orderedAreaGroups(areas = areas) { area -> resources.getString(area.title) }
    val provider =
        remember(installers, areas) {
            entryProvider<NavKey> {
                installers.forEach { installer -> installer.install(this) }
                destination<Catalog> { CatalogPage(areas = areas) }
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
    val sceneStrategies = rememberMaiSceneStrategies()
    var searchVisible: Boolean by rememberSaveable { mutableStateOf(false) }
    val suiteType: NavigationSuiteType = currentMaiWindowClass().width.toNavigationSuiteType()
    CompositionLocalProvider(LocalMaiNavigator provides navigator) {
        NavigationSuiteScaffold(
            modifier = modifier,
            navigationSuiteType = suiteType,
            navigationItems = {
                if (suiteType == NavigationSuiteType.NavigationDrawer) {
                    ShellDrawer(navigator = navigator, groups = groups)
                } else {
                    TOP_LEVELS.forEach { topLevel ->
                        TopLevelItem(navigator = navigator, topLevel = topLevel, suiteType = suiteType)
                    }
                }
            },
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    TopBar(title = profile.displayName, onOpenSearch = { searchVisible = true })
                    if (unverified) {
                        UnverifiedBanner()
                    }
                    NavDisplay(
                        entries = entries,
                        onBack = { navigator.goBack() },
                        sceneStrategies = sceneStrategies,
                        transitionSpec = maiScreenTransition(topLevels = TOP_LEVEL_SET),
                        popTransitionSpec = maiScreenPopTransition(topLevels = TOP_LEVEL_SET),
                        modifier =
                            Modifier
                                .fillMaxSize()
                                // 状态栏内边距已由外壳顶栏处理，页面模板不再重复留白（§11.3 第 3 条）。
                                .consumeWindowInsets(WindowInsets.statusBars),
                    )
                }
                if (searchVisible) {
                    GlobalSearchOverlay(
                        areas = areas,
                        dispatchers = dispatchers,
                        onDismiss = { searchVisible = false },
                        onSelect = { destination ->
                            searchVisible = false
                            navigator.openArea(Catalog, destination)
                        },
                    )
                }
            }
        }
    }
}

/** 顶部导航条目：只有顶层目的地参与选中状态。 */
@Composable
private fun TopLevelItem(
    navigator: TopLevelNavigation,
    topLevel: Destination,
    suiteType: NavigationSuiteType,
) {
    NavigationSuiteItem(
        selected = navigator.current == topLevel,
        onClick = { navigator.select(topLevel) },
        icon = { MaiIcon(ref = topLevelIcon(topLevel), contentDescription = null) },
        label = { Text(text = topLevelLabel(topLevel)) },
        navigationSuiteType = suiteType,
    )
}

/** expanded 宽度的常驻抽屉：三个顶层之后按分组列出全部能力区域。 */
@Composable
private fun ShellDrawer(
    navigator: TopLevelNavigation,
    groups: List<AreaGroupAreas>,
) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TOP_LEVELS.forEach { topLevel ->
            TopLevelItem(navigator = navigator, topLevel = topLevel, suiteType = NavigationSuiteType.NavigationDrawer)
        }
        groups.forEach { group ->
            MaiText(
                text = stringResource(group.group.titleRes),
                role = MaiTextRole.Caption,
                modifier = Modifier.padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
            )
            group.areas.forEach { area ->
                NavigationSuiteItem(
                    selected = navigator.current == Catalog && navigator.currentEntry == area.entry,
                    onClick = { navigator.openArea(Catalog, area.entry) },
                    icon = { MaiIcon(ref = area.icon, contentDescription = null) },
                    label = { Text(text = stringResource(area.title)) },
                    navigationSuiteType = NavigationSuiteType.NavigationDrawer,
                )
            }
        }
    }
}

/** 窗口宽度类别对应的导航形态；expanded 必须显式传入抽屉（docs/ARCHITECTURE.md §11.3）。 */
private fun MaiWidthClass.toNavigationSuiteType(): NavigationSuiteType =
    when (this) {
        MaiWidthClass.Compact -> NavigationSuiteType.NavigationBar
        MaiWidthClass.Medium -> NavigationSuiteType.NavigationRail
        MaiWidthClass.Expanded -> NavigationSuiteType.NavigationDrawer
    }

@Composable
private fun topLevelLabel(destination: Destination): String =
    when (destination) {
        Overview -> stringResource(R.string.shell_top_level_overview)
        Catalog -> stringResource(R.string.shell_catalog_title)
        Settings -> stringResource(R.string.shell_top_level_settings)
        else -> throw IllegalArgumentException("未知的顶层目的地：$destination")
    }

private fun topLevelIcon(destination: Destination): MaiIconRef =
    when (destination) {
        Overview -> MaiIcons.Domain.statistics
        Catalog -> MaiIcons.Navigation.menu
        Settings -> MaiIcons.Status.info
        else -> throw IllegalArgumentException("未知的顶层目的地：$destination")
    }

/** 三个顶层目的地：概览、功能目录、设置（docs/ARCHITECTURE.md §10.2）。 */
private val TOP_LEVELS: List<Destination> = listOf(Overview, Catalog, Settings)

/** 顶层目的地的集合形式，转场按它判断是否属于顶层切换。 */
private val TOP_LEVEL_SET: Set<Destination> = TOP_LEVELS.toSet()
