package io.github.chinokou.maipanel.feature.home.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.core.designsystem.component.MaiBadge
import io.github.chinokou.maipanel.core.designsystem.component.MaiBottomSheet
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.ui.home.HOME_MODULE_GRID_LEADING_ITEMS
import io.github.chinokou.maipanel.core.ui.home.MaiHomeTemplate
import io.github.chinokou.maipanel.core.ui.home.MaiReorderableGridItem
import io.github.chinokou.maipanel.core.ui.home.homeCards
import io.github.chinokou.maipanel.core.ui.home.homeGridColumns
import io.github.chinokou.maipanel.core.ui.home.homeModuleCapacity
import io.github.chinokou.maipanel.core.ui.home.rememberMaiReorderableGridState
import io.github.chinokou.maipanel.feature.home.R
import io.github.chinokou.maipanel.feature.home.ui.HomeTestTags

/** 首页的回调；由 Route 传给无状态的页面。 */
internal class HomeCallbacks(
    val onOpenSettings: () -> Unit,
    val onOpenSearch: () -> Unit,
    val onOpenNotifications: () -> Unit,
    val onOpenModule: (Destination) -> Unit,
    val onOpenCatalog: () -> Unit,
    val onOpenCardSettings: () -> Unit,
    val onOpenProfileSwitcher: () -> Unit,
    val onStartEdit: () -> Unit,
    val onCancelEdit: () -> Unit,
    val onCompleteEdit: () -> Unit,
    val onMoveModule: (fromIndex: Int, toIndex: Int) -> Unit,
    val onMoveModuleUp: (String) -> Unit,
    val onMoveModuleDown: (String) -> Unit,
    val onToggleModuleHidden: (String) -> Unit,
    val onHiddenPanelExpandedChange: (Boolean) -> Unit,
)

/**
 * 首页（docs/ARCHITECTURE.md §10.2、§11.2）。
 *
 * 顶部行在网格之外，实例行、模块格子与卡片在同一个 `LazyVerticalGrid` 里。长按任一模块格子进入
 * 编辑态，编辑态在顶部提供"完成"与"取消"，返回键等同取消；隐藏的模块放在底部面板里可以恢复。
 * 长按卡片区打开"全部模块"页的卡片分段。
 *
 * @param state 页面状态。
 * @param callbacks 页面回调。
 * @param modifier 修饰符。
 */
@Composable
internal fun HomeScreen(
    state: HomeUiState,
    callbacks: HomeCallbacks,
    modifier: Modifier = Modifier,
) {
    val configuration = LocalConfiguration.current
    val fontScale: Float = LocalDensity.current.fontScale
    val columns: Int = homeGridColumns(widthDp = configuration.screenWidthDp, fontScale = fontScale)
    val capacity: Int = homeModuleCapacity(columns)
    val gridState = rememberLazyGridState()
    val edit: HomeEditState? = state.edit
    val reorderState =
        rememberMaiReorderableGridState(gridState) { from, to ->
            // 库回调给出网格项下标，实例行占一个网格项；换算成模块列表下标后再交给 ViewModel。
            val fromModule: Int = from - HOME_MODULE_GRID_LEADING_ITEMS
            val toModule: Int = to - HOME_MODULE_GRID_LEADING_ITEMS
            val moduleCount: Int = edit?.moduleOrder?.take(capacity)?.size ?: 0
            if (fromModule in 0 until moduleCount && toModule in 0 until moduleCount) {
                callbacks.onMoveModule(fromModule, toModule)
            }
        }
    val editStartLabel: String = stringResource(R.string.home_action_edit)
    val cardsLongPressLabel: String = stringResource(R.string.home_cards_long_press)
    BackHandler(enabled = edit != null) { callbacks.onCancelEdit() }
    Box(modifier = modifier.fillMaxSize()) {
        MaiHomeTemplate(
            columns = columns,
            gridState = gridState,
            topBar = {
                HomeTopBar(
                    state = state,
                    editing = edit != null,
                    capacity = capacity,
                    callbacks = callbacks,
                )
            },
            instanceRow = {
                InstanceRow(state = state, onClick = callbacks.onOpenProfileSwitcher)
            },
            moduleGrid = {
                if (edit == null) {
                    state.moduleOrder.take(capacity).forEach { module ->
                        item(key = "home-module-${module.id}") {
                            ModuleCell(
                                module = module,
                                onClick = { callbacks.onOpenModule(module.entry) },
                                longPressLabel = editStartLabel,
                                onLongClick = callbacks.onStartEdit,
                            )
                        }
                    }
                    item(key = "home-module-more") {
                        MoreCell(onClick = callbacks.onOpenCatalog)
                    }
                } else {
                    edit.moduleOrder.take(capacity).forEachIndexed { index, module ->
                        item(key = "home-module-${module.id}") {
                            MaiReorderableGridItem(state = reorderState, key = "home-module-${module.id}") { _ ->
                                EditableModuleCell(
                                    module = module,
                                    onClick = { callbacks.onToggleModuleHidden(module.id) },
                                    canMoveUp = index > 0,
                                    canMoveDown = index < edit.moduleOrder.take(capacity).lastIndex,
                                    onMoveUp = { callbacks.onMoveModuleUp(module.id) },
                                    onMoveDown = { callbacks.onMoveModuleDown(module.id) },
                                    dragHandleModifier =
                                        Modifier
                                            .testTag(HomeTestTags.moduleDragHandle(module.id))
                                            .dragHandle(),
                                )
                            }
                        }
                    }
                }
            },
            cards = {
                if (edit == null) {
                    homeCards(
                        cards = state.cards,
                        modifier =
                            Modifier.combinedClickable(
                                onClick = {},
                                onLongClickLabel = cardsLongPressLabel,
                                onLongClick = callbacks.onOpenCardSettings,
                            ),
                    )
                } else {
                    item(key = "home-card-edit-entry", span = { GridItemSpan(maxLineSpan) }) {
                        MaiCard(
                            title = stringResource(R.string.home_cards_title),
                            onClick = callbacks.onOpenCardSettings,
                            modifier = Modifier.testTag(HomeTestTags.CARD_EDIT_ENTRY).fillMaxWidth(),
                        ) {
                            MaiText(
                                text = stringResource(R.string.home_cards_edit_hint),
                                role = MaiTextRole.Body,
                                tone = MaiTextTone.Secondary,
                            )
                        }
                    }
                }
            },
        )
        if (edit != null) {
            HiddenModulesPanel(
                state = edit,
                onExpandedChange = callbacks.onHiddenPanelExpandedChange,
                onRestore = callbacks.onToggleModuleHidden,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun HomeTopBar(
    state: HomeUiState,
    editing: Boolean,
    capacity: Int,
    callbacks: HomeCallbacks,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (editing) {
            MaiButton(
                text = stringResource(R.string.home_edit_cancel),
                onClick = callbacks.onCancelEdit,
                style = MaiButtonStyle.Text,
                modifier = Modifier.testTag(HomeTestTags.EDIT_CANCEL),
            )
            MaiText(
                text = stringResource(R.string.home_edit_capacity, capacity),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                modifier = Modifier.weight(1f),
            )
            MaiButton(
                text = stringResource(R.string.home_edit_complete),
                onClick = callbacks.onCompleteEdit,
                modifier = Modifier.testTag(HomeTestTags.EDIT_COMPLETE),
            )
            return
        }
        MaiIconButton(
            icon = MaiIcons.Navigation.settings,
            contentDescription = stringResource(R.string.home_open_settings),
            onClick = callbacks.onOpenSettings,
            modifier = Modifier.testTag(HomeTestTags.SETTINGS),
        )
        MaiText(
            text = stringResource(R.string.home_title),
            role = MaiTextRole.Title,
            modifier = Modifier.weight(1f),
        )
        MaiIconButton(
            icon = MaiIcons.Action.search,
            contentDescription = stringResource(R.string.home_open_search),
            onClick = callbacks.onOpenSearch,
            modifier = Modifier.testTag(HomeTestTags.SEARCH),
        )
        Box {
            MaiIconButton(
                icon = MaiIcons.Action.notifications,
                contentDescription =
                    stringResource(
                        if (state.hasNoticeBadge) {
                            R.string.home_open_notifications_unread
                        } else {
                            R.string.home_open_notifications
                        },
                    ),
                onClick = callbacks.onOpenNotifications,
                modifier = Modifier.testTag(HomeTestTags.NOTIFICATIONS),
            )
            if (state.hasNoticeBadge) {
                MaiBadge(modifier = Modifier.align(Alignment.TopEnd))
            }
        }
    }
}

@Composable
private fun InstanceRow(
    state: HomeUiState,
    onClick: () -> Unit,
) {
    MaiCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag(HomeTestTags.INSTANCE_ROW),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MaiIcon(ref = MaiIcons.Domain.connection, contentDescription = null)
            Spacer(modifier = Modifier.width(MaiSpacing.inline))
            Column(modifier = Modifier.weight(1f)) {
                MaiText(text = state.instanceName, role = MaiTextRole.Subtitle, maxLines = 1)
                MaiText(
                    text =
                        stringResource(
                            if (state.connection == HomeConnection.Connected) {
                                R.string.home_connection_connected
                            } else {
                                R.string.home_connection_connecting
                            },
                        ),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
            MaiIcon(ref = MaiIcons.Navigation.expand, contentDescription = null)
        }
    }
}

@Composable
private fun ModuleCell(
    module: ModuleDescriptor,
    onClick: () -> Unit,
    longPressLabel: String,
    onLongClick: () -> Unit,
) {
    CellSurface(
        module = module,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(HomeTestTags.moduleCell(module.id))
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.home_action_open_module),
                    onLongClickLabel = longPressLabel,
                    onClick = onClick,
                    onLongClick = onLongClick,
                ),
    )
}

@Composable
private fun MoreCell(onClick: () -> Unit) {
    MaiSurface(
        kind = MaiSurfaceKind.Panel,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(HomeTestTags.MORE_CELL)
                .combinedClickable(role = Role.Button, onClick = onClick),
        contentPadding = PaddingValues(vertical = MaiSpacing.inline, horizontal = MaiSpacing.inline / 2),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
        ) {
            MaiIcon(ref = MaiIcons.Action.more, contentDescription = null)
            MaiText(
                text = stringResource(R.string.home_module_more),
                role = MaiTextRole.Caption,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CellSurface(
    module: ModuleDescriptor,
    modifier: Modifier,
) {
    MaiSurface(
        kind = MaiSurfaceKind.Panel,
        modifier = modifier,
        contentPadding = PaddingValues(vertical = MaiSpacing.inline, horizontal = MaiSpacing.inline / 2),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
        ) {
            MaiIcon(ref = module.icon, contentDescription = null)
            MaiText(
                text = stringResource(module.shortTitle),
                role = MaiTextRole.Caption,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun EditableModuleCell(
    module: ModuleDescriptor,
    onClick: () -> Unit,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    dragHandleModifier: Modifier,
) {
    val moveUpLabel: String = stringResource(R.string.home_action_move_up)
    val moveDownLabel: String = stringResource(R.string.home_action_move_down)
    val hideLabel: String = stringResource(R.string.home_action_hide_module)
    val dragLabel: String = stringResource(R.string.home_edit_drag_handle)
    val accessibilityActions: List<CustomAccessibilityAction> =
        buildList {
            if (canMoveUp) {
                add(
                    CustomAccessibilityAction(moveUpLabel) {
                        onMoveUp()
                        true
                    },
                )
            }
            if (canMoveDown) {
                add(
                    CustomAccessibilityAction(moveDownLabel) {
                        onMoveDown()
                        true
                    },
                )
            }
            add(
                CustomAccessibilityAction(hideLabel) {
                    onClick()
                    true
                },
            )
        }
    MaiSurface(
        kind = MaiSurfaceKind.Panel,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(HomeTestTags.moduleCell(module.id))
                .semantics { customActions = accessibilityActions }
                .combinedClickable(role = Role.Button, onClick = onClick),
        contentPadding = PaddingValues(vertical = MaiSpacing.inline, horizontal = MaiSpacing.inline / 2),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
        ) {
            MaiIcon(ref = module.icon, contentDescription = null)
            MaiText(
                text = stringResource(module.shortTitle),
                role = MaiTextRole.Caption,
                maxLines = 1,
            )
            MaiIcon(
                ref = MaiIcons.Action.drag,
                contentDescription = dragLabel,
                modifier = dragHandleModifier,
            )
        }
    }
}

@Composable
private fun HiddenModulesPanel(
    state: HomeEditState,
    onExpandedChange: (Boolean) -> Unit,
    onRestore: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    MaiBottomSheet(
        expanded = state.hiddenPanelExpanded,
        onExpandedChange = onExpandedChange,
        modifier = modifier.testTag(HomeTestTags.HIDDEN_PANEL),
    ) {
        MaiText(
            text = stringResource(R.string.home_edit_hidden_title, state.hiddenModules.size),
            role = MaiTextRole.Subtitle,
        )
        MaiText(
            text = stringResource(R.string.home_edit_hidden_hint),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            state.hiddenModules.forEach { module ->
                MaiListRow(
                    title = stringResource(module.title),
                    leading = { MaiIcon(ref = module.icon, contentDescription = null) },
                    trailing = {
                        MaiText(
                            text = stringResource(R.string.home_edit_hidden_restore),
                            role = MaiTextRole.Label,
                            tone = MaiTextTone.AccentText,
                        )
                    },
                    onClick = { onRestore(module.id) },
                )
            }
        }
    }
}
