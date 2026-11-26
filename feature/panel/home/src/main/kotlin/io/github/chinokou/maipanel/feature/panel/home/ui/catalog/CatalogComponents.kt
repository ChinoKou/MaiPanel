package io.github.chinokou.maipanel.feature.panel.home.ui.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadge
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiDomain
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.apps.AreaGroup
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.navigation.apps.NAV_MODULE_LIMIT
import io.github.chinokou.maipanel.core.ui.reorder.MaiDragHandleGrip
import io.github.chinokou.maipanel.core.ui.reorder.MaiReorderableColumn
import io.github.chinokou.maipanel.feature.panel.home.R
import io.github.chinokou.maipanel.feature.panel.home.ui.HomeTestTags
import kotlin.math.min

/** 将应用所属能力区域映射为设计系统识别领域色。 */
internal fun AreaGroup.toDomain(): MaiDomain =
    when (this) {
        AreaGroup.Run -> MaiDomain.Monitor
        AreaGroup.Configure -> MaiDomain.Connection
        AreaGroup.Extend -> MaiDomain.Plugins
        AreaGroup.Data -> MaiDomain.Memory
        AreaGroup.Interact -> MaiDomain.Chat
        AreaGroup.Tools -> MaiDomain.Statistics
    }

/** 固定在顶栏下方的三分区切换栏：全部、首页排序与导航排序。 */
@Composable
internal fun CatalogTopTabBar(
    selectedTab: CatalogTab,
    onSelectTab: (CatalogTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        MaiFilterBar(
            options =
                listOf(
                    MaiFilterOption(
                        id = CatalogTab.All.name,
                        label = stringResource(R.string.home_catalog_tab_all),
                    ),
                    MaiFilterOption(
                        id = CatalogTab.DrawerOrder.name,
                        label = stringResource(R.string.home_catalog_tab_drawer),
                    ),
                    MaiFilterOption(
                        id = CatalogTab.NavOrder.name,
                        label = stringResource(R.string.home_catalog_tab_nav),
                    ),
                ),
            selectedId = selectedTab.name,
            onSelect = { id -> onSelectTab(CatalogTab.valueOf(id)) },
            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
        )
        MaiDivider(engraved = false)
    }
}

/**
 * 全部应用页签中的单个应用卡片：
 * 展示领域徽章、标题与首页/导航栏当前状态，点击卡片打开应用，底部快捷控制条提供首页显示与固定导航开关。
 */
@Composable
internal fun CatalogAppCard(
    app: ModuleDescriptor,
    status: CatalogAppStatus,
    onOpen: () -> Unit,
    onSetVisible: (Boolean) -> Unit,
    onMountNav: () -> Unit,
    onUnmountNav: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val domain: MaiDomain = app.group.toDomain()
    val title: String = stringResource(app.title)

    MaiCard(
        modifier = modifier.fillMaxWidth().testTag(HomeTestTags.catalogModuleRow(app.id)),
        accentColor = MaiColor.domain(domain),
        onClick = onOpen,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                MaiIconBadge(
                    icon = app.icon,
                    size = MaiIconBadgeSize.Medium,
                    tone = MaiIconBadgeTone.Domain(domain),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 3),
                ) {
                    MaiText(
                        text = title,
                        role = MaiTextRole.Subtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    AppStatusTagRow(
                        app = app,
                        status = status,
                    )
                }
                MaiIcon(
                    ref = MaiIcons.Navigation.forward,
                    contentDescription = null,
                    tint = MaiColor.contentSecondary,
                    modifier = Modifier.size(FORWARD_ICON_DP.dp),
                )
            }

            CatalogAppQuickControlBar(
                app = app,
                status = status,
                onSetVisible = onSetVisible,
                onMountNav = onMountNav,
                onUnmountNav = onUnmountNav,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppStatusTagRow(
    app: ModuleDescriptor,
    status: CatalogAppStatus,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 4),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            status.overflowOnHome -> {
                MaiTag(
                    text = stringResource(R.string.home_catalog_overflow),
                    tone = MaiTagTone.Status(MaiStatus.Warning),
                    leadingDotColor = MaiColor.warning,
                )
            }

            status.visibleOnHome -> {
                MaiTag(
                    text = stringResource(R.string.home_catalog_badge_home_slot, status.drawerIndex + 1),
                    tone = MaiTagTone.Status(MaiStatus.Success),
                    leadingDotColor = MaiColor.success,
                )
            }

            else -> {
                MaiTag(
                    text = stringResource(R.string.home_catalog_badge_hidden),
                    tone = MaiTagTone.Neutral,
                )
            }
        }

        if (status.pinnedToNav) {
            MaiTag(
                text = stringResource(R.string.home_catalog_badge_nav_slot, status.navIndex + 2),
                tone = MaiTagTone.Accent,
            )
        } else if (!app.mountable) {
            MaiTag(
                text = stringResource(R.string.home_catalog_badge_unmountable),
                tone = MaiTagTone.Muted,
            )
        }
    }
}

@Composable
private fun CatalogAppQuickControlBar(
    app: ModuleDescriptor,
    status: CatalogAppStatus,
    onSetVisible: (Boolean) -> Unit,
    onMountNav: () -> Unit,
    onUnmountNav: () -> Unit,
) {
    val lineWidth = LocalMaiThemeTokens.current.depth.lineWidth

    MaiSurface(
        kind = MaiSurfaceKind.Screen,
        shape = MaiShape.field,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = MaiSpacing.inline, vertical = MaiSpacing.inline / 3),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MaiInlineSwitch(
                checked = status.visibleOnHome,
                onCheckedChange = onSetVisible,
                label = stringResource(R.string.home_catalog_switch_home_short),
                compact = true,
                enforceTouchMinHeight = false,
                modifier = Modifier.weight(1f),
            )

            Box(
                modifier =
                    Modifier
                        .width(lineWidth)
                        .fillMaxHeight()
                        .padding(vertical = MaiSpacing.inline / 3)
                        .background(MaiColor.divider),
            )

            MaiInlineSwitch(
                checked = status.pinnedToNav,
                onCheckedChange = { pinned ->
                    if (pinned) {
                        onMountNav()
                    } else {
                        onUnmountNav()
                    }
                },
                label =
                    stringResource(
                        if (app.mountable) {
                            R.string.home_catalog_switch_nav_short
                        } else {
                            R.string.home_catalog_badge_unmountable
                        },
                    ),
                enabled = app.mountable,
                compact = true,
                enforceTouchMinHeight = false,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** 首页排序页签内容：拖动右侧手柄调整展示顺序，容量超出时标注警示。 */
@Composable
internal fun CatalogHomeOrderContent(
    entries: List<ModuleDescriptor>,
    homeCapacity: Int,
    onMoveUp: (String) -> Unit,
    onMoveDown: (String) -> Unit,
    onReorder: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (entries.isEmpty()) {
        MaiEmptyState(
            title = stringResource(R.string.home_catalog_order_home_empty),
            description = stringResource(R.string.home_catalog_switch_hint),
            icon = MaiIcons.Navigation.home,
            modifier = modifier,
        )
        return
    }

    val shownCount: Int = min(entries.size, homeCapacity)
    val overflowCount: Int = (entries.size - homeCapacity).coerceAtLeast(0)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        if (overflowCount > 0) {
            MaiCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = MaiColor.warning,
                contentPadding = PaddingValues(horizontal = MaiSpacing.card, vertical = MaiSpacing.inline),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    MaiIcon(
                        ref = MaiIcons.Status.warning,
                        contentDescription = null,
                        tint = MaiColor.warningText,
                        modifier = Modifier.size(WARNING_ICON_DP.dp),
                    )
                    MaiText(
                        text = stringResource(R.string.home_catalog_order_home_cutoff, shownCount, overflowCount),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.WarningText,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        ReorderableModuleList(
            scopeKey = "home_order",
            entries = entries,
            onMoveUp = onMoveUp,
            onMoveDown = onMoveDown,
            onReorder = onReorder,
            rankNumberProvider = { index -> index + 1 },
            overflowPredicate = { index -> index >= homeCapacity },
            badgeProvider = { index ->
                if (index >= homeCapacity) {
                    MaiTag(
                        text = stringResource(R.string.home_catalog_overflow),
                        tone = MaiTagTone.Status(MaiStatus.Warning),
                    )
                }
            },
        )
    }
}

/** 导航排序页签内容：第 1 位固定首页，下方通过右侧手柄拖拽排列已固定应用。 */
@Composable
internal fun CatalogNavOrderContent(
    pinnedModules: List<ModuleDescriptor>,
    onMoveUp: (String) -> Unit,
    onMoveDown: (String) -> Unit,
    onReorder: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        PinnedHomeAnchorRow()

        if (pinnedModules.isEmpty()) {
            MaiEmptyState(
                title = stringResource(R.string.home_catalog_order_nav_empty),
                description =
                    stringResource(
                        R.string.home_catalog_nav_capacity,
                        NAV_MODULE_LIMIT,
                        NAV_MODULE_LIMIT + 1,
                    ),
                icon = MaiIcons.Action.sort,
            )
        } else {
            ReorderableModuleList(
                scopeKey = "nav_order",
                entries = pinnedModules,
                onMoveUp = onMoveUp,
                onMoveDown = onMoveDown,
                onReorder = onReorder,
                rankNumberProvider = { index -> index + 2 },
                overflowPredicate = { false },
                badgeProvider = null,
            )
        }
    }
}

@Composable
private fun PinnedHomeAnchorRow() {
    MaiCard(
        modifier = Modifier.fillMaxWidth(),
        accentColor = MaiColor.accent,
        contentPadding = PaddingValues(horizontal = MaiSpacing.card, vertical = MaiSpacing.inline),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = ORDER_ROW_CONTENT_MIN_HEIGHT_DP.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            Box(
                modifier = Modifier.width(ORDER_RANK_WIDTH_DP.dp),
                contentAlignment = Alignment.Center,
            ) {
                MaiText(
                    text = "1",
                    role = MaiTextRole.Number,
                    tone = MaiTextTone.AccentText,
                )
            }
            MaiIconBadge(
                icon = MaiIcons.Navigation.home,
                size = MaiIconBadgeSize.Small,
                tone = MaiIconBadgeTone.Accent,
            )
            MaiText(
                text = stringResource(R.string.home_title),
                role = MaiTextRole.Body,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            MaiTag(
                text = stringResource(R.string.home_catalog_nav_fixed),
                tone = MaiTagTone.Accent,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReorderableModuleList(
    scopeKey: String,
    entries: List<ModuleDescriptor>,
    onMoveUp: (String) -> Unit,
    onMoveDown: (String) -> Unit,
    onReorder: (List<String>) -> Unit,
    rankNumberProvider: (Int) -> Int,
    overflowPredicate: (Int) -> Boolean,
    badgeProvider: (@Composable (Int) -> Unit)?,
) {
    val dragDesc: String = stringResource(R.string.home_catalog_order_drag_desc)
    MaiReorderableColumn(
        scopeKey = scopeKey,
        items = entries,
        keyOf = { module -> module.id },
        onReorder = onReorder,
        onMoveUp = onMoveUp,
        onMoveDown = onMoveDown,
    ) { index, module, dragState ->
        val overflowed: Boolean = overflowPredicate(index)
        val domain: MaiDomain = module.group.toDomain()
        val accentColor: Color =
            when {
                dragState.isDragging -> MaiColor.accent
                overflowed -> MaiColor.warning
                else -> MaiColor.domain(domain)
            }
        MaiCard(
            modifier = Modifier.fillMaxWidth(),
            accentColor = accentColor,
            contentPadding = PaddingValues(horizontal = MaiSpacing.card, vertical = MaiSpacing.inline),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = ORDER_ROW_CONTENT_MIN_HEIGHT_DP.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                Box(
                    modifier = Modifier.width(ORDER_RANK_WIDTH_DP.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MaiText(
                        text = rankNumberProvider(index).toString(),
                        role = MaiTextRole.Number,
                        tone =
                            when {
                                dragState.isDragging -> MaiTextTone.AccentText
                                overflowed -> MaiTextTone.WarningText
                                else -> MaiTextTone.SuccessText
                            },
                    )
                }

                MaiIconBadge(
                    icon = module.icon,
                    size = MaiIconBadgeSize.Small,
                    tone = MaiIconBadgeTone.Domain(domain),
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 4),
                ) {
                    MaiText(
                        text = stringResource(module.title),
                        role = MaiTextRole.Body,
                        tone = if (overflowed) MaiTextTone.Secondary else MaiTextTone.Content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (badgeProvider != null && overflowed) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 4),
                        ) {
                            badgeProvider(index)
                        }
                    }
                }

                if (dragState.dragEnabled) {
                    MaiDragHandleGrip(
                        modifier = dragState.dragHandleModifier,
                        contentDescription = dragDesc,
                    )
                }
            }
        }
    }
}

private const val FORWARD_ICON_DP: Int = 18
private const val WARNING_ICON_DP: Int = 15
private const val ORDER_ROW_CONTENT_MIN_HEIGHT_DP: Int = 36
private const val ORDER_RANK_WIDTH_DP: Int = 24
