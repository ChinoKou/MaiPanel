package io.github.chinokou.maipanel.diagnostics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkActionParameter
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkNavigationBinding
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkPhase
import io.github.chinokou.maipanel.core.common.platform.UnlockGate
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.LocalBottomSheetAppearance
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.LocalNavigationMotionSettled
import io.github.chinokou.maipanel.core.navigation.LocalNavigationWindowObserver
import io.github.chinokou.maipanel.core.navigation.LocalSidePanelAppearance
import io.github.chinokou.maipanel.core.navigation.MaiOverlays
import io.github.chinokou.maipanel.core.navigation.NavigationWindowObserver
import io.github.chinokou.maipanel.core.navigation.TopLevelNavigation
import io.github.chinokou.maipanel.core.navigation.chat.ChatDestination.Chat
import io.github.chinokou.maipanel.core.navigation.connection.ConnectionDestination
import io.github.chinokou.maipanel.core.navigation.decoratedEntries
import io.github.chinokou.maipanel.core.navigation.destination
import io.github.chinokou.maipanel.core.navigation.diagnostics.BenchmarkPage
import io.github.chinokou.maipanel.core.navigation.diagnostics.BenchmarkWindowPage
import io.github.chinokou.maipanel.core.navigation.home.Home
import io.github.chinokou.maipanel.core.navigation.home.HomeModule
import io.github.chinokou.maipanel.core.navigation.journal.JournalDestination.Journal
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.navigation.rememberMaiSceneStrategies
import io.github.chinokou.maipanel.core.navigation.rememberTopLevelNavigation
import io.github.chinokou.maipanel.core.navigation.settings.License
import io.github.chinokou.maipanel.core.navigation.settings.Settings
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkAction
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkScene
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkWorkload
import io.github.chinokou.maipanel.core.ui.diagnostics.LocalBenchmarkActions
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.platform.diagnostics.AndroidBenchmarkPlatform
import io.github.chinokou.maipanel.shell.ShellNavItem
import io.github.chinokou.maipanel.shell.ShellNavigationLayout
import io.github.chinokou.maipanel.shell.instantSceneTransition
import io.github.chinokou.maipanel.shell.shellBottomSheetAppearance
import io.github.chinokou.maipanel.shell.shellSidePanelAppearance

internal val LocalBenchmarkRunner: ProvidableCompositionLocal<BenchmarkRunner?> = staticCompositionLocalOf { null }

/** 诊断期间固定负载独占内容区，业务导航状态由相同的 SaveableStateHolder 保存。 */
@Composable
internal fun BenchmarkApplicationHost(
    runner: BenchmarkRunner,
    platform: AndroidBenchmarkPlatform,
    workloads: Set<BenchmarkWorkload>,
    modules: List<ModuleDescriptor>,
    unlockGate: UnlockGate,
    content: @Composable () -> Unit,
) {
    val presentation by runner.presentation.collectAsState()
    val state by runner.state.collectAsState()
    val holder = rememberSaveableStateHolder()
    val windowObserver: NavigationWindowObserver =
        remember(platform) {
            NavigationWindowObserver { window -> platform.registerWindow("overlay", window) }
        }
    CompositionLocalProvider(
        LocalBenchmarkRunner provides runner,
        LocalBenchmarkActions provides runner.actions,
        LocalNavigationWindowObserver provides windowObserver,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val fixed: BenchmarkPresentation? = presentation
            if (fixed == null) {
                holder.SaveableStateProvider("application") { content() }
            } else {
                MaiTheme(style = MaiThemeStyle.valueOf(fixed.theme), darkTheme = fixed.darkTheme, dynamicColor = false) {
                    CompositionLocalProvider(
                        LocalBenchmarkActions provides runner.fixedActions(fixed.runId),
                        LocalUnlockGate provides unlockGate,
                    ) {
                        BenchmarkWorkloadHost(runner, workloads, modules, fixed.runId, MaiThemeStyle.valueOf(fixed.theme))
                    }
                }
            }
            state.progress?.let { progress ->
                val chrome: BenchmarkPresentation = runner.chromePresentation()
                MaiTheme(style = MaiThemeStyle.valueOf(chrome.theme), darkTheme = chrome.darkTheme, dynamicColor = false) {
                    MaiCard(modifier = Modifier.align(Alignment.TopEnd).padding(MaiSpacing.inline)) {
                        Column {
                            MaiText(stringResource(benchmarkPhaseLabel(progress.phase)))
                            if (progress.totalRounds > 0) {
                                MaiText(stringResource(R.string.benchmark_workload_round, progress.round, progress.totalRounds))
                            }
                            MaiButton(text = stringResource(R.string.benchmark_stop), onClick = runner::cancel)
                        }
                    }
                }
            }
        }
    }
}

private fun benchmarkPhaseLabel(phase: BenchmarkPhase): Int =
    when (phase) {
        BenchmarkPhase.Environment -> R.string.benchmark_workload_environment
        BenchmarkPhase.Preparing -> R.string.benchmark_workload_preparing
        BenchmarkPhase.FirstRun -> R.string.benchmark_workload_first
        BenchmarkPhase.Warmup -> R.string.benchmark_workload_warmup
        BenchmarkPhase.Measuring -> R.string.benchmark_workload_measuring
        BenchmarkPhase.Restoring -> R.string.benchmark_workload_restoring
        BenchmarkPhase.Reporting -> R.string.benchmark_workload_reporting
    }

@Composable
internal fun BenchmarkWorkloadHost(
    runner: BenchmarkRunner,
    workloads: Set<BenchmarkWorkload>,
    modules: List<ModuleDescriptor>,
    runId: String,
    themeStyle: MaiThemeStyle,
) {
    val byId: Map<String, BenchmarkWorkload> = remember(workloads) { workloads.associateBy { workload -> workload.id } }
    val topLevels: List<Destination> = remember { listOf(BenchmarkPage("home"), BenchmarkPage("chat"), BenchmarkPage("journal")) }
    val navigation: TopLevelNavigation = rememberTopLevelNavigation(runId, BenchmarkPage("home"), topLevels)
    val fixedModules =
        remember(modules) {
            modules
                .filter { module -> module.id in setOf("chat", "journal") }
                .sortedBy { module -> module.id }
                .map { module -> module.copy(entry = BenchmarkPage(module.id)) }
        }
    val navItems =
        remember(fixedModules) {
            listOf(ShellNavItem(HomeModule.id, HomeModule.shortTitle, HomeModule.title, HomeModule.icon, BenchmarkPage("home"))) +
                fixedModules.map { module -> ShellNavItem(module.id, module.shortTitle, module.title, module.icon, module.entry) }
        }
    val owner = checkNotNull(LocalViewModelStoreOwner.current)
    BenchmarkNavigationActions(runner, navigation, fixed = true, runId = runId) {
        byId[(navigation.currentEntry as? BenchmarkPage)?.workloadId]?.contentMetadata.orEmpty()
    }
    val provider =
        remember(byId) {
            entryProvider<NavKey> {
                destination<BenchmarkPage> { page ->
                    BenchmarkScene(page.workloadId, active = navigation.currentEntry == page, modifier = Modifier.fillMaxSize()) {
                        checkNotNull(byId[page.workloadId]) { "缺少固定负载：${page.workloadId}" }.Content(
                            onBack = { navigation.goBack() },
                            onNavigate = { target -> navigation.navigate(workloadDestination(target)) },
                        )
                    }
                }
                destination<BenchmarkWindowPage>(metadata = MaiOverlays.bottomSheet()) { page ->
                    BenchmarkScene(
                        page.workloadId,
                        active = navigation.currentEntry == page,
                        motionSettled = LocalNavigationMotionSettled.current,
                    ) {
                        checkNotNull(byId[page.workloadId]).Content(
                            onBack = { navigation.goBack() },
                            onNavigate = { target -> navigation.navigate(workloadDestination(target)) },
                        )
                    }
                }
            }
        }
    val entries = navigation.decoratedEntries(provider, owner, "benchmark-$runId")
    val strategies = rememberMaiSceneStrategies()
    CompositionLocalProvider(
        LocalMaiNavigator provides navigation,
        LocalBottomSheetAppearance provides shellBottomSheetAppearance(themeStyle),
        LocalSidePanelAppearance provides shellSidePanelAppearance(),
    ) {
        ShellNavigationLayout(
            navItems = navItems,
            modules = fixedModules,
            navigator = navigation,
            onOpenCatalog = { navigation.navigate(BenchmarkPage("catalog")) },
            modifier = Modifier.fillMaxSize(),
        ) { contentModifier ->
            val sceneTransition = instantSceneTransition<NavKey>()
            NavDisplay(
                entries = entries,
                onBack = { navigation.goBack() },
                sceneStrategies = strategies,
                transitionSpec = sceneTransition,
                popTransitionSpec = sceneTransition,
                modifier = contentModifier.background(MaiColor.background),
            )
        }
    }
}

private fun workloadDestination(target: String): Destination =
    if (target ==
        "instances"
    ) {
        BenchmarkWindowPage(target)
    } else {
        BenchmarkPage(target)
    }

/** 自动执行与生产导航共用同一导航器；普通返回仍经 goBack。 */
@Composable
internal fun BenchmarkNavigationActions(
    runner: BenchmarkRunner,
    navigation: TopLevelNavigation,
    fixed: Boolean = false,
    runId: String? = null,
    metadata: () -> Map<String, String> = { emptyMap() },
) {
    val binding: BenchmarkNavigationBinding =
        remember(navigation) {
            object : BenchmarkNavigationBinding {
                override val editInProgress: Boolean
                    get() =
                        navigation.snapshot().entries.values.flatten().any { destination ->
                            destination is ConnectionDestination.ProfileEditor
                        }

                override fun captureRestore(): () -> Unit {
                    val snapshot = navigation.snapshot()
                    return { navigation.restore(snapshot) }
                }

                override fun unavailableReason(preconditionId: String): String? {
                    require(preconditionId == "top-level:home,chat,journal") { "未知的场景前置条件：$preconditionId" }
                    val required: List<Destination> =
                        if (fixed) {
                            listOf(BenchmarkPage("home"), BenchmarkPage("chat"), BenchmarkPage("journal"))
                        } else {
                            listOf(Home, Chat, Journal)
                        }
                    return if (required.all(navigation::isTopLevel)) null else "顶层切换需要首页、聊天与日志均已挂载到主导航。"
                }
            }
        }
    DisposableEffect(runner, binding) {
        val handle: AutoCloseable = runner.bindNavigation(binding, runId, metadata)
        onDispose { handle.close() }
    }
    val destinations: Map<String, Destination> =
        if (fixed) {
            listOf("home", "chat", "journal", "settings", "components", "instances").associateWith(::workloadDestination)
        } else {
            mapOf(
                "home" to Home,
                "chat" to Chat,
                "journal" to Journal,
                "settings" to Settings,
                "license" to License,
                "instances" to ConnectionDestination.ProfileSwitcher,
                "instance-edit" to ConnectionDestination.ProfileList,
            )
        }
    destinations.forEach { (target, destination) ->
        if (!fixed && target in setOf("chat", "journal") && !navigation.isTopLevel(destination)) return@forEach
        BenchmarkAction("nav.$target") { parameter, invocation ->
            require(parameter.targetId == target)
            invocation.accept {
                if (navigation.isTopLevel(destination)) {
                    navigation.select(destination)
                    navigation.popToStart()
                } else if (navigation.currentEntry != destination) {
                    navigation.navigate(destination)
                }
            }
        }
    }
    BenchmarkAction("nav.back") { _, invocation -> invocation.accept { check(navigation.goBack()) } }
    if (fixed) {
        listOf("Original", "Millennium").forEach { theme ->
            BenchmarkAction("theme.$theme") { parameter, invocation ->
                require(parameter is BenchmarkActionParameter.Click)
                invocation.accept { runner.setWorkloadTheme(theme) }
            }
        }
    }
}

/** 原始条目保留 key、metadata 与生产内容，确认器位于实际场景生命周期内部。 */
internal fun benchmarkEntry(
    key: NavKey,
    entry: NavEntry<NavKey>,
    active: () -> Destination?,
): NavEntry<NavKey> =
    NavEntry(key = key, contentKey = entry.contentKey, metadata = entry.metadata) { currentKey ->
        val destination: Destination = currentKey as Destination
        val target: String = benchmarkTarget(destination)
        BenchmarkScene(
            targetId = target,
            active = active() == destination,
            registeredDataRequired = destination == Home || destination == ConnectionDestination.ProfileSwitcher,
            motionSettled = LocalNavigationMotionSettled.current,
            modifier = if (destination == ConnectionDestination.ProfileSwitcher) Modifier else Modifier.fillMaxSize(),
        ) { entry.Content() }
    }

private fun benchmarkTarget(destination: Destination): String =
    when (destination) {
        Home -> "home"
        Chat -> "chat"
        Journal -> "journal"
        Settings -> "settings"
        ConnectionDestination.ProfileSwitcher -> "instances"
        else -> destination::class.simpleName ?: error("目的地没有类型名称")
    }
