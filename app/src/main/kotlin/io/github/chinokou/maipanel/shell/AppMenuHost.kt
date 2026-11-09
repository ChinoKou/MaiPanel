package io.github.chinokou.maipanel.shell

import androidx.activity.compose.BackHandler
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkActionParameter
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkSignalKind
import io.github.chinokou.maipanel.core.designsystem.component.MaiAppDrawer
import io.github.chinokou.maipanel.core.designsystem.component.MaiAppMenuEntry
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.AppMenuController
import io.github.chinokou.maipanel.core.navigation.LocalAppMenu
import io.github.chinokou.maipanel.core.navigation.LocalAppMenuTriggerFocus
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkActionRegistry
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkRegistration
import io.github.chinokou.maipanel.core.ui.diagnostics.LocalBenchmarkActions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 应用菜单的三个主条目（docs/ARCHITECTURE.md §10.2）。 */
internal enum class AppMenuItem {
    /** 应用设置：外观、语言、应用锁与开发者工具。 */
    Settings,

    /** 实例管理：实例列表与实例编辑。 */
    Profiles,

    /** 关于 MaiPanel：版本、支持的 Core 范围与开源许可。 */
    About,
}

/**
 * 应用菜单的外壳（docs/ARCHITECTURE.md §10.2）。
 *
 * 菜单状态由外壳持有：选择条目时先等抽屉收起，再导航一次；遮罩点击与水平拖动由 Material 3 的抽屉
 * 语义处理，系统返回在菜单打开时只关闭菜单。三个主条目固定为应用设置、实例管理、关于 MaiPanel；
 * 主界面在抽屉底部另有退出登录。
 *
 * @param selectedItem 当前页面对应的条目；没有对应页面时为 null。
 * @param menuEnabled 菜单是否可以打开；应用锁定时为 false。
 * @param onOpenSettings 打开应用设置。
 * @param onOpenProfiles 打开实例管理。
 * @param onOpenAbout 打开关于页。
 * @param onLogout 退出当前实例的登录；为空时不显示底部操作。
 * @param modifier 修饰符。
 * @param content 各导航场景的内容。
 */
@Composable
internal fun AppMenuHost(
    selectedItem: AppMenuItem?,
    menuEnabled: Boolean,
    onOpenSettings: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenAbout: () -> Unit,
    onLogout: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val drawerState: DrawerState = rememberDrawerState(DrawerValue.Closed)
    val scope: CoroutineScope = rememberCoroutineScope()
    val triggerFocus: FocusRequester = remember { FocusRequester() }
    var wasOpen: Boolean by remember { mutableStateOf(false) }
    // 抽屉关闭后把焦点交回打开菜单的入口（docs/ARCHITECTURE.md §10.2）。
    LaunchedEffect(drawerState.isOpen) {
        if (wasOpen && !drawerState.isOpen) {
            runCatching { triggerFocus.requestFocus() }
        }
        wasOpen = drawerState.isOpen
    }
    val controller: AppMenuController =
        remember(drawerState, scope, menuEnabled) {
            object : AppMenuController {
                override fun open() {
                    if (menuEnabled) {
                        scope.launch { drawerState.open() }
                    }
                }

                override fun close() {
                    scope.launch { drawerState.close() }
                }
            }
        }
    LaunchedEffect(menuEnabled) {
        if (!menuEnabled) {
            drawerState.close()
        }
    }
    val entries: List<MaiAppMenuEntry> =
        listOf(
            MaiAppMenuEntry(
                id = MENU_SETTINGS,
                label = stringResource(R.string.shell_menu_settings),
                icon = MaiIcons.Navigation.settings,
                selected = selectedItem == AppMenuItem.Settings,
                onClick = { closeThen(scope = scope, drawerState = drawerState, action = onOpenSettings) },
            ),
            MaiAppMenuEntry(
                id = MENU_PROFILES,
                label = stringResource(R.string.shell_menu_profiles),
                icon = MaiIcons.Domain.connection,
                selected = selectedItem == AppMenuItem.Profiles,
                onClick = { closeThen(scope = scope, drawerState = drawerState, action = onOpenProfiles) },
            ),
            MaiAppMenuEntry(
                id = MENU_ABOUT,
                label = stringResource(R.string.shell_menu_about),
                icon = MaiIcons.Status.info,
                selected = selectedItem == AppMenuItem.About,
                onClick = { closeThen(scope = scope, drawerState = drawerState, action = onOpenAbout) },
            ),
        )
    val footer: (@Composable () -> Unit)? =
        onLogout?.let { logout ->
            {
                MaiListRow(
                    title = stringResource(R.string.shell_menu_logout),
                    leading = { MaiIcon(ref = MaiIcons.Navigation.back, contentDescription = null) },
                    onClick = { closeThen(scope = scope, drawerState = drawerState, action = logout) },
                )
            }
        }
    CompositionLocalProvider(
        LocalAppMenu provides controller,
        LocalAppMenuTriggerFocus provides triggerFocus,
    ) {
        MaiAppDrawer(drawerState = drawerState, entries = entries, footer = footer, modifier = modifier) { content() }
    }
    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }
    BenchmarkMenuAction(drawerState = drawerState, scope = scope)
}

/**
 * 菜单开关的基准动作：抽屉按 `DrawerState` 收束，收束完成后发出场景就绪信号。
 *
 * @param drawerState 抽屉状态。
 * @param scope 界面协程作用域。
 */
@Composable
private fun BenchmarkMenuAction(
    drawerState: DrawerState,
    scope: CoroutineScope,
) {
    val registry: BenchmarkActionRegistry = LocalBenchmarkActions.current ?: return
    DisposableEffect(registry, drawerState, scope) {
        val registration: BenchmarkRegistration =
            registry.register(MENU_ACTION) { parameter, invocation ->
                val window: BenchmarkActionParameter.Window = parameter as BenchmarkActionParameter.Window
                invocation.accept {
                    scope.launch {
                        if (window.open) drawerState.open() else drawerState.close()
                    }
                }
                val target: DrawerValue = if (window.open) DrawerValue.Open else DrawerValue.Closed
                snapshotFlow { drawerState.currentValue }.first { value -> value == target }
                BenchmarkSignalKind.entries.forEach(invocation::signal)
            }
        onDispose { registration.close() }
    }
}

/** 菜单开关的动作标识。 */
internal const val MENU_ACTION: String = "menu.toggle"

/** 等抽屉收起之后再执行一次导航，菜单与目标页面不同时运动。 */
private fun closeThen(
    scope: CoroutineScope,
    drawerState: DrawerState,
    action: () -> Unit,
) {
    scope.launch {
        drawerState.close()
        action()
    }
}

/** 菜单条目的稳定标识。 */
private const val MENU_SETTINGS: String = "app-settings"
private const val MENU_PROFILES: String = "instances"
private const val MENU_ABOUT: String = "about"
