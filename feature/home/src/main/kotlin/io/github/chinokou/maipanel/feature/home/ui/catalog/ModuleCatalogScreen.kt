package io.github.chinokou.maipanel.feature.home.ui.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiSection
import io.github.chinokou.maipanel.core.designsystem.component.MaiSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.home.HomeModule
import io.github.chinokou.maipanel.core.navigation.home.ModuleCatalogSection
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.navigation.module.NAV_MODULE_LIMIT
import io.github.chinokou.maipanel.core.navigation.titleRes
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import io.github.chinokou.maipanel.core.ui.home.homeModuleCapacity
import io.github.chinokou.maipanel.core.ui.template.MaiCollectionTemplate
import io.github.chinokou.maipanel.feature.home.R

/** "全部模块"页的回调；由 Route 传给无状态的页面。 */
internal class ModuleCatalogCallbacks(
    val onBack: () -> Unit,
    val onOpenHomeEdit: () -> Unit,
    val onSaveDrawerOrder: () -> Unit,
    val onCancelDrawerOrder: () -> Unit,
    val onMoveDrawerModuleUp: (String) -> Unit,
    val onMoveDrawerModuleDown: (String) -> Unit,
    val onSetModuleVisible: (moduleId: String, visible: Boolean) -> Unit,
    val onMoveCardUp: (String) -> Unit,
    val onMoveCardDown: (String) -> Unit,
    val onSetCardVisible: (cardId: String, visible: Boolean) -> Unit,
    val onMountNavModule: (String) -> Unit,
    val onUnmountNavModule: (String) -> Unit,
    val onMoveNavModuleUp: (String) -> Unit,
    val onMoveNavModuleDown: (String) -> Unit,
    val onSaveNavOrder: () -> Unit,
    val onCancelNavOrder: () -> Unit,
    val onDismissNavMessage: () -> Unit,
)

/**
 * "全部模块"页（docs/ARCHITECTURE.md §11.2、§10.2）。
 *
 * 四段：首页抽屉（排序与编辑入口）、首页卡片（轻量列表）、首页底部栏（挂载与排序）、全部模块
 * （分组与显示开关）。开关、卡片排序与底栏挂载立即生效；抽屉排序与底栏排序有"保存"与"取消"，
 * 取消只丢弃本次排序。
 *
 * @param state 页面状态。
 * @param columns 首页当前列数，用于说明容量。
 * @param callbacks 页面回调。
 * @param initialSection 打开时定位到的分段。
 * @param listState 列表的滚动状态；测试用它断言分段定位。
 * @param modifier 修饰符。
 */
@Composable
internal fun ModuleCatalogScreen(
    state: ModuleCatalogUiState,
    columns: Int,
    callbacks: ModuleCatalogCallbacks,
    modifier: Modifier = Modifier,
    initialSection: ModuleCatalogSection = ModuleCatalogSection.Drawer,
    listState: LazyListState = rememberLazyListState(),
) {
    val capacity: Int = homeModuleCapacity(columns)
    val overflowIds: Set<String> =
        state.drawerModules
            .drop(capacity)
            .map { module -> module.id }
            .toSet()
    val draft: List<ModuleDescriptor>? = state.draftOrder
    // 打开时定位到请求的分段。内容在首帧之后才到达时再定位一次，此时分段的高度才足够停在顶部；
    // 定位一次后不再随列表更新重新滚动，避免覆盖用户的滚动位置。
    val contentReady: Boolean =
        state.drawerModules.isNotEmpty() ||
            state.hiddenModules.isNotEmpty() ||
            state.cards.isNotEmpty() ||
            state.navModules.isNotEmpty()
    var positioned: Boolean by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(initialSection, contentReady) {
        if (!positioned && contentReady) {
            listState.scrollToItem(initialSection.ordinal)
            positioned = true
        }
    }
    MaiCollectionTemplate(
        title = stringResource(R.string.home_catalog_title),
        modifier = modifier,
        onBack = callbacks.onBack,
        listState = listState,
        items = {
            item(key = "catalog-drawer") {
                MaiSection(
                    title = stringResource(R.string.home_catalog_section_drawer),
                    titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page),
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MaiButton(
                            text = stringResource(R.string.home_catalog_edit_home),
                            onClick = callbacks.onOpenHomeEdit,
                            style = MaiButtonStyle.Secondary,
                        )
                        if (draft != null) {
                            MaiButton(
                                text = stringResource(R.string.home_catalog_save_order),
                                onClick = callbacks.onSaveDrawerOrder,
                            )
                            MaiButton(
                                text = stringResource(R.string.home_catalog_cancel_order),
                                onClick = callbacks.onCancelDrawerOrder,
                                style = MaiButtonStyle.Text,
                            )
                        }
                    }
                    MaiText(
                        text = stringResource(R.string.home_catalog_capacity, capacity, columns),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                        modifier = Modifier.padding(horizontal = MaiSpacing.page),
                    )
                    val ordered: List<ModuleDescriptor> = draft ?: state.drawerModules
                    ordered.forEachIndexed { index, module ->
                        DrawerOrderRow(
                            module = module,
                            canMoveUp = index > 0,
                            canMoveDown = index < ordered.lastIndex,
                            overflow = module.id in overflowIds,
                            onMoveUp = { callbacks.onMoveDrawerModuleUp(module.id) },
                            onMoveDown = { callbacks.onMoveDrawerModuleDown(module.id) },
                        )
                    }
                }
            }
            item(key = "catalog-cards") {
                MaiSection(
                    title = stringResource(R.string.home_catalog_section_cards),
                    titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
                ) {
                    val cards: List<HomeCard> = state.cards + state.hiddenCards
                    cards.forEachIndexed { index, card ->
                        CardOrderRow(
                            card = card,
                            visible = state.cards.any { visible -> visible.id == card.id },
                            canMoveUp = index > 0,
                            canMoveDown = index < cards.lastIndex,
                            onVisibilityChange = { visible -> callbacks.onSetCardVisible(card.id, visible) },
                            onMoveUp = { callbacks.onMoveCardUp(card.id) },
                            onMoveDown = { callbacks.onMoveCardDown(card.id) },
                        )
                    }
                }
            }
            item(key = "catalog-bottom-bar") {
                MaiSection(
                    title = stringResource(R.string.home_catalog_section_bottom_bar),
                    titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
                ) {
                    BottomBarSection(state = state, callbacks = callbacks)
                }
            }
            item(key = "catalog-all-modules") {
                MaiSection(
                    title = stringResource(R.string.home_catalog_section_all),
                    titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
                ) {
                    val allModules: List<ModuleDescriptor> = state.drawerModules + state.hiddenModules
                    AreaGroup.entries.forEach { group ->
                        val groupModules: List<ModuleDescriptor> = allModules.filter { module -> module.group == group }
                        if (groupModules.isNotEmpty()) {
                            MaiText(
                                text = stringResource(group.titleRes),
                                role = MaiTextRole.Subtitle,
                                modifier =
                                    Modifier
                                        .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline)
                                        .semantics { heading() },
                            )
                            groupModules.forEach { module ->
                                val visible: Boolean =
                                    state.drawerModules.any { candidate -> candidate.id == module.id }
                                Box(modifier = Modifier.padding(horizontal = MaiSpacing.page)) {
                                    MaiSwitch(
                                        checked = visible,
                                        onCheckedChange = { checked -> callbacks.onSetModuleVisible(module.id, checked) },
                                        label = stringResource(module.title),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun DrawerOrderRow(
    module: ModuleDescriptor,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    overflow: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.listItem),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MaiIcon(ref = module.icon, contentDescription = null)
        Spacer(modifier = Modifier.width(MaiSpacing.inline))
        Column(modifier = Modifier.weight(1f)) {
            MaiText(text = stringResource(module.title), role = MaiTextRole.Body)
            if (overflow) {
                MaiText(
                    text = stringResource(R.string.home_catalog_overflow),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
        }
        MaiIconButton(
            icon = MaiIcons.Navigation.collapse,
            contentDescription = stringResource(R.string.home_action_move_up),
            onClick = onMoveUp,
            enabled = canMoveUp,
        )
        MaiIconButton(
            icon = MaiIcons.Navigation.expand,
            contentDescription = stringResource(R.string.home_action_move_down),
            onClick = onMoveDown,
            enabled = canMoveDown,
        )
    }
}

@Composable
private fun CardOrderRow(
    card: HomeCard,
    visible: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onVisibilityChange: (Boolean) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.listItem),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            MaiSwitch(
                checked = visible,
                onCheckedChange = onVisibilityChange,
                label = stringResource(card.title),
            )
        }
        MaiIconButton(
            icon = MaiIcons.Navigation.collapse,
            contentDescription = stringResource(R.string.home_action_move_up),
            onClick = onMoveUp,
            enabled = canMoveUp,
        )
        MaiIconButton(
            icon = MaiIcons.Navigation.expand,
            contentDescription = stringResource(R.string.home_action_move_down),
            onClick = onMoveDown,
            enabled = canMoveDown,
        )
    }
}

/**
 * 首页底部栏段：固定在最前的首页、已挂载模块的排序与移出、可加入的模块。
 *
 * 挂载与移出立即写入；底栏排序先改草稿，"保存"写入、"取消"只丢弃本次排序。
 */
@Composable
private fun BottomBarSection(
    state: ModuleCatalogUiState,
    callbacks: ModuleCatalogCallbacks,
) {
    val draft: List<ModuleDescriptor>? = state.draftNavOrder
    MaiListRow(
        title = stringResource(HomeModule.title),
        leading = { MaiIcon(ref = HomeModule.icon, contentDescription = null) },
        trailing = {
            MaiText(
                text = stringResource(R.string.home_catalog_nav_fixed),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        },
    )
    MaiText(
        text = stringResource(R.string.home_catalog_nav_capacity, NAV_MODULE_LIMIT, NAV_MODULE_LIMIT + 1),
        role = MaiTextRole.Caption,
        tone = MaiTextTone.Secondary,
        modifier = Modifier.padding(horizontal = MaiSpacing.page),
    )
    val ordered: List<ModuleDescriptor> = draft ?: state.navModules
    ordered.forEachIndexed { index, module ->
        NavOrderRow(
            module = module,
            canMoveUp = index > 0,
            canMoveDown = index < ordered.lastIndex,
            onMoveUp = { callbacks.onMoveNavModuleUp(module.id) },
            onMoveDown = { callbacks.onMoveNavModuleDown(module.id) },
            onRemove = { callbacks.onUnmountNavModule(module.id) },
        )
    }
    if (draft != null) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page),
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MaiButton(
                text = stringResource(R.string.home_catalog_save_order),
                onClick = callbacks.onSaveNavOrder,
            )
            MaiButton(
                text = stringResource(R.string.home_catalog_cancel_order),
                onClick = callbacks.onCancelNavOrder,
                style = MaiButtonStyle.Text,
            )
        }
    }
    if (state.navMessage != null) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page),
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MaiText(
                text = stringResource(state.navMessage),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Danger,
                modifier = Modifier.weight(1f),
            )
            MaiButton(
                text = stringResource(R.string.home_catalog_nav_dismiss),
                onClick = callbacks.onDismissNavMessage,
                style = MaiButtonStyle.Text,
            )
        }
    }
    MaiText(
        text = stringResource(R.string.home_catalog_nav_available),
        role = MaiTextRole.Caption,
        tone = MaiTextTone.Secondary,
        modifier = Modifier.padding(horizontal = MaiSpacing.page),
    )
    if (state.mountableModules.isEmpty()) {
        MaiText(
            text = stringResource(R.string.home_catalog_nav_none),
            role = MaiTextRole.Body,
            tone = MaiTextTone.Secondary,
            modifier = Modifier.padding(horizontal = MaiSpacing.page),
        )
    }
    state.mountableModules.forEach { module ->
        MaiListRow(
            title = stringResource(module.title),
            leading = { MaiIcon(ref = module.icon, contentDescription = null) },
            trailing = {
                MaiButton(
                    text = stringResource(R.string.home_catalog_nav_add),
                    onClick = { callbacks.onMountNavModule(module.id) },
                    style = MaiButtonStyle.Secondary,
                )
            },
        )
    }
}

/** 一个已挂载的底栏条目：图标、标题、上下移与移出。 */
@Composable
private fun NavOrderRow(
    module: ModuleDescriptor,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.listItem),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MaiIcon(ref = module.icon, contentDescription = null)
        Spacer(modifier = Modifier.width(MaiSpacing.inline))
        MaiText(
            text = stringResource(module.title),
            role = MaiTextRole.Body,
            modifier = Modifier.weight(1f),
        )
        MaiIconButton(
            icon = MaiIcons.Navigation.collapse,
            contentDescription = stringResource(R.string.home_action_nav_move_up),
            onClick = onMoveUp,
            enabled = canMoveUp,
        )
        MaiIconButton(
            icon = MaiIcons.Navigation.expand,
            contentDescription = stringResource(R.string.home_action_nav_move_down),
            onClick = onMoveDown,
            enabled = canMoveDown,
        )
        MaiButton(
            text = stringResource(R.string.home_catalog_nav_remove),
            onClick = onRemove,
            style = MaiButtonStyle.Text,
        )
    }
}
