package io.github.chinokou.maipanel.feature.panel.home.ui.catalog

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialog
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.component.chunkSummaryGridRows
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.navigation.LocalNavigationLeaveHost
import io.github.chinokou.maipanel.core.navigation.NavigationLeaveEffect
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.ui.editor.ConfigCapsuleStatus
import io.github.chinokou.maipanel.core.ui.editor.ConfigSaveCapsule
import io.github.chinokou.maipanel.core.ui.home.homeGridColumns
import io.github.chinokou.maipanel.core.ui.home.homeModuleCapacity
import io.github.chinokou.maipanel.core.ui.template.MaiWidthClass
import io.github.chinokou.maipanel.core.ui.template.currentMaiWindowClass
import io.github.chinokou.maipanel.feature.panel.home.R
import kotlinx.coroutines.launch

/**
 * "全部应用"页的操作回调（docs/ARCHITECTURE.md §10.2、§11.2）。
 *
 * 三个页签共享同一份草稿与保存状态，开关切换、导航固定与排序均由右上角保存状态胶囊统一提交。
 */
internal class ModuleCatalogCallbacks(
    val onBack: () -> Unit,
    val onOpen: (ModuleDescriptor) -> Unit,
    val onSave: () -> Unit,
    val onDiscard: () -> Unit,
    val onMoveDrawerModuleUp: (String) -> Unit,
    val onMoveDrawerModuleDown: (String) -> Unit,
    val onReorderDrawerModules: (List<String>) -> Unit = {},
    val onSetModuleVisible: (String, Boolean) -> Unit,
    val onMountNavModule: (String) -> Unit,
    val onUnmountNavModule: (String) -> Unit,
    val onMoveNavModuleUp: (String) -> Unit,
    val onMoveNavModuleDown: (String) -> Unit,
    val onReorderNavModules: (List<String>) -> Unit = {},
    val onDismissNavMessage: () -> Unit,
)

/**
 * "全部应用"管理页（docs/ARCHITECTURE.md §10.2、§11.2）。
 *
 * 顶栏右侧常驻统一保存状态胶囊；页面顶部固定全部、首页排序与导航排序三个页签，
 * 切换至后两个页签即可直接编辑顺序，离开（返回首页或进入具体应用）前对未保存改动进行提醒。
 */
@Composable
internal fun ModuleCatalogScreen(
    state: ModuleCatalogUiState,
    callbacks: ModuleCatalogCallbacks,
    modifier: Modifier = Modifier,
) {
    var selectedTab: CatalogTab by rememberSaveable { mutableStateOf(CatalogTab.All) }
    var pendingLeaveProceed: (() -> Unit)? by remember { mutableStateOf(null) }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val resources = LocalResources.current
    val density = LocalDensity.current
    val wide: Boolean = currentMaiWindowClass().width == MaiWidthClass.Expanded
    val hasLeaveHost: Boolean = LocalNavigationLeaveHost.current != null

    val hasUnsaved: Boolean = state.hasUnsavedChanges
    val effectiveDrawer: List<ModuleDescriptor> = state.effectiveDrawerModules
    val effectiveHidden: List<ModuleDescriptor> = state.effectiveHiddenModules
    val effectiveNav: List<ModuleDescriptor> = state.effectiveNavModules

    val allModules: List<ModuleDescriptor> =
        remember(effectiveDrawer, effectiveHidden, resources) {
            catalogBrowseModules(
                effectiveDrawerModules = effectiveDrawer,
                effectiveHiddenModules = effectiveHidden,
                titleOf = { module -> resources.getString(module.title) },
            )
        }

    NavigationLeaveEffect(
        enabled = hasUnsaved,
        onRequestLeave = { proceed ->
            pendingLeaveProceed = if (hasLeaveHost) proceed else callbacks.onBack
        },
    )

    BackHandler(enabled = pendingLeaveProceed != null) {
        pendingLeaveProceed = null
    }

    val leaveOrRun: (() -> Unit) -> Unit = { action ->
        if (hasLeaveHost || !hasUnsaved) {
            action()
        } else {
            pendingLeaveProceed = action
        }
    }

    if (pendingLeaveProceed != null) {
        MaiDialog(
            title = stringResource(R.string.home_catalog_discard_title),
            text = stringResource(R.string.home_catalog_discard_message),
            confirmLabel = stringResource(R.string.home_catalog_discard_confirm),
            dismissLabel = stringResource(R.string.home_catalog_discard_cancel),
            onConfirm = {
                val proceed: (() -> Unit)? = pendingLeaveProceed
                pendingLeaveProceed = null
                callbacks.onDiscard()
                proceed?.invoke()
            },
            onDismiss = {
                pendingLeaveProceed = null
            },
        )
    }

    val capsuleStatus: ConfigCapsuleStatus =
        when (state.saveState) {
            CatalogSaveState.Saving -> {
                ConfigCapsuleStatus.Submitting
            }

            CatalogSaveState.Saved -> {
                ConfigCapsuleStatus.Saved
            }

            CatalogSaveState.Synced -> {
                if (hasUnsaved) ConfigCapsuleStatus.Unsaved else ConfigCapsuleStatus.Synced
            }
        }

    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.home_catalog_title),
                onBack = { leaveOrRun(callbacks.onBack) },
                actions = {
                    ConfigSaveCapsule(
                        status = capsuleStatus,
                        onStatusClick = {},
                        onSaveClick = callbacks.onSave,
                        modifier = Modifier.padding(end = MaiSpacing.field),
                    )
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            CatalogTopTabBar(
                selectedTab = selectedTab,
                onSelectTab = { nextTab ->
                    if (selectedTab != nextTab) {
                        selectedTab = nextTab
                        coroutineScope.launch { listState.scrollToItem(0) }
                    }
                },
            )

            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val homeColumns: Int = homeGridColumns(widthDp = maxWidth.value.toInt(), fontScale = density.fontScale)
                val homeCapacity: Int = homeModuleCapacity(homeColumns)

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.field),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                ) {
                    state.navMessage?.let { messageRes ->
                        item(key = KEY_NAV_MESSAGE) {
                            MaiBanner(
                                title = stringResource(messageRes),
                                status = MaiStatus.Warning,
                                actionLabel = stringResource(R.string.home_catalog_nav_dismiss),
                                onAction = callbacks.onDismissNavMessage,
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }

                    when (selectedTab) {
                        CatalogTab.All -> {
                            if (allModules.isEmpty()) {
                                item(key = KEY_EMPTY_CATALOG) {
                                    MaiEmptyState(
                                        title = stringResource(R.string.home_catalog_empty_all),
                                        description = stringResource(R.string.home_catalog_switch_hint),
                                        icon = MaiIcons.Domain.plugins,
                                    )
                                }
                            } else if (wide) {
                                val rows: List<List<ModuleDescriptor>> =
                                    chunkSummaryGridRows(items = allModules, columns = WIDE_APP_COLUMNS)
                                items(
                                    items = rows,
                                    key = { row -> row.joinToString(separator = "|") { app -> app.id } },
                                ) { rowApps ->
                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .animateItem(
                                                    fadeInSpec = tween(durationMillis = ITEM_FADE_IN_MS),
                                                    placementSpec =
                                                        spring(
                                                            dampingRatio = ITEM_BOUNCE_DAMPING,
                                                            stiffness = ITEM_BOUNCE_STIFFNESS,
                                                        ),
                                                    fadeOutSpec = tween(durationMillis = ITEM_FADE_OUT_MS),
                                                ),
                                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        rowApps.forEach { app ->
                                            val appStatus =
                                                resolveAppStatus(
                                                    module = app,
                                                    effectiveDrawerModules = effectiveDrawer,
                                                    effectiveNavModules = effectiveNav,
                                                    homeCapacity = homeCapacity,
                                                )
                                            CatalogAppCard(
                                                app = app,
                                                status = appStatus,
                                                onOpen = { leaveOrRun { callbacks.onOpen(app) } },
                                                onSetVisible = { visible ->
                                                    callbacks.onSetModuleVisible(app.id, visible)
                                                },
                                                onMountNav = { callbacks.onMountNavModule(app.id) },
                                                onUnmountNav = { callbacks.onUnmountNavModule(app.id) },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        repeat(WIDE_APP_COLUMNS - rowApps.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            } else {
                                items(
                                    items = allModules,
                                    key = { app -> "app_${app.id}" },
                                ) { app ->
                                    val appStatus =
                                        resolveAppStatus(
                                            module = app,
                                            effectiveDrawerModules = effectiveDrawer,
                                            effectiveNavModules = effectiveNav,
                                            homeCapacity = homeCapacity,
                                        )
                                    CatalogAppCard(
                                        app = app,
                                        status = appStatus,
                                        onOpen = { leaveOrRun { callbacks.onOpen(app) } },
                                        onSetVisible = { visible -> callbacks.onSetModuleVisible(app.id, visible) },
                                        onMountNav = { callbacks.onMountNavModule(app.id) },
                                        onUnmountNav = { callbacks.onUnmountNavModule(app.id) },
                                        modifier =
                                            Modifier.animateItem(
                                                fadeInSpec = tween(durationMillis = ITEM_FADE_IN_MS),
                                                placementSpec =
                                                    spring(
                                                        dampingRatio = ITEM_BOUNCE_DAMPING,
                                                        stiffness = ITEM_BOUNCE_STIFFNESS,
                                                    ),
                                                fadeOutSpec = tween(durationMillis = ITEM_FADE_OUT_MS),
                                            ),
                                    )
                                }
                            }
                        }

                        CatalogTab.DrawerOrder -> {
                            item(key = KEY_HOME_ORDER_SECTION) {
                                CatalogHomeOrderContent(
                                    entries = effectiveDrawer,
                                    homeCapacity = homeCapacity,
                                    onMoveUp = callbacks.onMoveDrawerModuleUp,
                                    onMoveDown = callbacks.onMoveDrawerModuleDown,
                                    onReorder = callbacks.onReorderDrawerModules,
                                )
                            }
                        }

                        CatalogTab.NavOrder -> {
                            item(key = KEY_NAV_ORDER_SECTION) {
                                CatalogNavOrderContent(
                                    pinnedModules = effectiveNav,
                                    onMoveUp = callbacks.onMoveNavModuleUp,
                                    onMoveDown = callbacks.onMoveNavModuleDown,
                                    onReorder = callbacks.onReorderNavModules,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val KEY_NAV_MESSAGE: String = "catalog_nav_message"
private const val KEY_EMPTY_CATALOG: String = "catalog_empty"
private const val KEY_HOME_ORDER_SECTION: String = "catalog_home_order_section"
private const val KEY_NAV_ORDER_SECTION: String = "catalog_nav_order_section"
private const val WIDE_APP_COLUMNS: Int = 2
private const val ITEM_FADE_IN_MS: Int = 220
private const val ITEM_FADE_OUT_MS: Int = 180
private const val ITEM_BOUNCE_DAMPING: Float = 0.78f
private const val ITEM_BOUNCE_STIFFNESS: Float = 420f
