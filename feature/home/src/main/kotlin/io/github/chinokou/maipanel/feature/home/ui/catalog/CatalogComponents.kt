package io.github.chinokou.maipanel.feature.home.ui.catalog

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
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
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.navigation.module.NAV_MODULE_LIMIT
import io.github.chinokou.maipanel.feature.home.R
import io.github.chinokou.maipanel.feature.home.ui.HomeTestTags
import kotlinx.coroutines.launch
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
    var localEntries: List<ModuleDescriptor> by remember(scopeKey) { mutableStateOf(entries) }
    var draggingId: String? by remember(scopeKey) { mutableStateOf(null) }
    var dragDeltaY: Float by remember(scopeKey) { mutableFloatStateOf(0f) }
    val siblingAnimOffsets = remember(scopeKey) { mutableStateMapOf<String, Animatable<Float, AnimationVector1D>>() }
    val itemHeightsPx = remember(scopeKey) { mutableStateMapOf<String, Int>() }
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val spacingPx: Float = with(density) { MaiSpacing.inline.toPx() }
    val defaultRowHeightPx: Int = with(density) { DEFAULT_ORDER_ROW_HEIGHT_DP.dp.roundToPx() }
    val upLabel: String = stringResource(R.string.home_action_move_up)
    val downLabel: String = stringResource(R.string.home_action_move_down)
    val latestEntries by rememberUpdatedState(localEntries)
    val latestExternalEntries by rememberUpdatedState(entries)
    val latestOnReorder by rememberUpdatedState(onReorder)

    LaunchedEffect(scopeKey, entries) {
        if (draggingId == null && localEntries.map { it.id } != entries.map { it.id }) {
            localEntries = entries
            siblingAnimOffsets.clear()
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        localEntries.forEachIndexed { index, module ->
            key(module.id) {
                val isDragging: Boolean = draggingId == module.id
                val animOffset: Animatable<Float, AnimationVector1D>? = siblingAnimOffsets[module.id]
                val siblingY: Float = animOffset?.value ?: 0f
                val translationY: Float = if (isDragging) dragDeltaY else siblingY
                val hasActiveMotion: Boolean = siblingY > MOTION_EPSILON_PX || siblingY < -MOTION_EPSILON_PX
                val overflowed: Boolean = overflowPredicate(index)

                val dragHandleModifier: Modifier =
                    Modifier.pointerInput(module.id, localEntries.size) {
                        if (localEntries.size <= 1) {
                            return@pointerInput
                        }
                        detectVerticalDragGestures(
                            onDragStart = {
                                draggingId = module.id
                                dragDeltaY = 0f
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onVerticalDrag = { change, dragAmount ->
                                if (draggingId != module.id) {
                                    return@detectVerticalDragGestures
                                }
                                change.consume()
                                dragDeltaY += dragAmount
                                val currentList = latestEntries
                                val currentIndex = currentList.indexOfFirst { it.id == module.id }
                                if (currentIndex < 0) {
                                    return@detectVerticalDragGestures
                                }
                                val draggedHeight = (itemHeightsPx[module.id] ?: defaultRowHeightPx).toFloat()

                                if (currentIndex < currentList.lastIndex) {
                                    val below = currentList[currentIndex + 1]
                                    val belowHeight = (itemHeightsPx[below.id] ?: defaultRowHeightPx).toFloat()
                                    val swapThreshold = belowHeight * DRAG_SWAP_FRACTION + spacingPx * HALF_FACTOR
                                    if (dragDeltaY > swapThreshold) {
                                        val shift = draggedHeight + spacingPx
                                        localEntries =
                                            currentList.toMutableList().apply {
                                                add(currentIndex + 1, removeAt(currentIndex))
                                            }
                                        dragDeltaY -= (belowHeight + spacingPx)
                                        val siblingAnim = siblingAnimOffsets.getOrPut(below.id) { Animatable(0f) }
                                        coroutineScope.launch {
                                            siblingAnim.snapTo(siblingAnim.value + shift)
                                            siblingAnim.animateTo(
                                                targetValue = 0f,
                                                animationSpec =
                                                    spring(
                                                        dampingRatio = DRAG_SPRING_DAMPING,
                                                        stiffness = DRAG_SPRING_STIFFNESS,
                                                    ),
                                            )
                                        }
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }

                                if (currentIndex > 0 && draggingId == module.id) {
                                    val listAfterDown = latestEntries
                                    val idx = listAfterDown.indexOfFirst { it.id == module.id }
                                    if (idx > 0) {
                                        val above = listAfterDown[idx - 1]
                                        val aboveHeight = (itemHeightsPx[above.id] ?: defaultRowHeightPx).toFloat()
                                        val swapThreshold = aboveHeight * DRAG_SWAP_FRACTION + spacingPx * HALF_FACTOR
                                        if (dragDeltaY < -swapThreshold) {
                                            val shift = draggedHeight + spacingPx
                                            localEntries =
                                                listAfterDown.toMutableList().apply {
                                                    add(idx - 1, removeAt(idx))
                                                }
                                            dragDeltaY += (aboveHeight + spacingPx)
                                            val siblingAnim = siblingAnimOffsets.getOrPut(above.id) { Animatable(0f) }
                                            coroutineScope.launch {
                                                siblingAnim.snapTo(siblingAnim.value - shift)
                                                siblingAnim.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec =
                                                        spring(
                                                            dampingRatio = DRAG_SPRING_DAMPING,
                                                            stiffness = DRAG_SPRING_STIFFNESS,
                                                        ),
                                                )
                                            }
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                            },
                            onDragEnd = {
                                if (draggingId == module.id) {
                                    val finalIds = latestEntries.map { it.id }
                                    draggingId = null
                                    dragDeltaY = 0f
                                    latestOnReorder(finalIds)
                                }
                            },
                            onDragCancel = {
                                if (draggingId == module.id) {
                                    draggingId = null
                                    dragDeltaY = 0f
                                    localEntries = latestExternalEntries
                                }
                            },
                        )
                    }

                val accessibilityActions: List<CustomAccessibilityAction> =
                    buildList {
                        if (index > 0) {
                            add(
                                CustomAccessibilityAction(upLabel) {
                                    onMoveUp(module.id)
                                    true
                                },
                            )
                        }
                        if (index < localEntries.lastIndex) {
                            add(
                                CustomAccessibilityAction(downLabel) {
                                    onMoveDown(module.id)
                                    true
                                },
                            )
                        }
                    }

                DraggableOrderModuleCard(
                    module = module,
                    rankNumber = rankNumberProvider(index),
                    isDragging = isDragging,
                    anyDragging = draggingId != null,
                    overflowed = overflowed,
                    translationY = translationY,
                    hasActiveSiblingMotion = hasActiveMotion,
                    dragEnabled = localEntries.size > 1,
                    dragHandleModifier = dragHandleModifier,
                    accessibilityActions = accessibilityActions,
                    onSizeMeasured = { height -> itemHeightsPx[module.id] = height },
                    badge = badgeProvider?.let { provider -> { provider(index) } },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DraggableOrderModuleCard(
    module: ModuleDescriptor,
    rankNumber: Int,
    isDragging: Boolean,
    anyDragging: Boolean,
    overflowed: Boolean,
    translationY: Float,
    hasActiveSiblingMotion: Boolean,
    dragEnabled: Boolean,
    dragHandleModifier: Modifier,
    accessibilityActions: List<CustomAccessibilityAction>,
    onSizeMeasured: (Int) -> Unit,
    badge: (@Composable () -> Unit)?,
) {
    val density = LocalDensity.current
    val domain = module.group.toDomain()

    val liftProgress: Float by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = LIFT_SPRING_DAMPING, stiffness = DRAG_SPRING_STIFFNESS),
        label = "catalogOrderLiftProgress",
    )
    val siblingDimProgress: Float by animateFloatAsState(
        targetValue = if (anyDragging && !isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = DRAG_SPRING_STIFFNESS),
        label = "catalogOrderSiblingDim",
    )

    val scale: Float =
        if (liftProgress > 0f) {
            1f + DRAG_LIFT_SCALE_DELTA * liftProgress
        } else {
            1f - SIBLING_DIM_SCALE_DELTA * siblingDimProgress
        }
    val rowAlpha: Float = 1f - SIBLING_DIM_ALPHA_DELTA * siblingDimProgress
    val elevationPx: Float = with(density) { (DRAG_LIFT_ELEVATION_DP * liftProgress).dp.toPx() }
    val blurRadius = (SIBLING_BLUR_MAX_DP * siblingDimProgress).dp
    val blurModifier: Modifier =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurRadius > MIN_BLUR_DP.dp) {
            Modifier.blur(blurRadius)
        } else {
            Modifier
        }

    val rowShape = MaiShape.card
    val accentColor: Color =
        when {
            isDragging -> MaiColor.accent
            overflowed -> MaiColor.warning
            else -> MaiColor.domain(domain)
        }

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .zIndex(
                    when {
                        isDragging -> Z_INDEX_DRAGGING
                        hasActiveSiblingMotion -> Z_INDEX_SETTLING
                        else -> 0f
                    },
                ).graphicsLayer {
                    this.translationY = translationY
                    scaleX = scale
                    scaleY = scale
                    alpha = rowAlpha
                    shadowElevation = elevationPx
                    shape = rowShape
                    clip = false
                }.semantics {
                    if (accessibilityActions.isNotEmpty()) {
                        customActions = accessibilityActions
                    }
                }.onSizeChanged { size -> onSizeMeasured(size.height) },
    ) {
        MaiCard(
            modifier = Modifier.fillMaxWidth().then(blurModifier),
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
                        text = rankNumber.toString(),
                        role = MaiTextRole.Number,
                        tone =
                            when {
                                isDragging -> MaiTextTone.AccentText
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
                    if (badge != null && overflowed) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 4),
                        ) {
                            badge()
                        }
                    }
                }

                if (dragEnabled) {
                    CatalogDragHandleGrip(modifier = dragHandleModifier)
                }
            }
        }
    }
}

@Composable
private fun CatalogDragHandleGrip(modifier: Modifier = Modifier) {
    val description: String = stringResource(R.string.home_catalog_order_drag_desc)
    val dotColor: Color = MaiColor.contentSecondary
    Box(
        modifier =
            modifier
                .size(width = DRAG_HANDLE_WIDTH_DP.dp, height = DRAG_HANDLE_HEIGHT_DP.dp)
                .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(width = 10.dp, height = 14.dp)) {
            val dotRadius: Float = 1.4.dp.toPx()
            val leftX: Float = size.width * 0.28f
            val rightX: Float = size.width * 0.72f
            val ys: List<Float> = listOf(size.height * 0.18f, size.height * 0.5f, size.height * 0.82f)
            ys.forEach { y ->
                drawCircle(color = dotColor, radius = dotRadius, center = Offset(leftX, y))
                drawCircle(color = dotColor, radius = dotRadius, center = Offset(rightX, y))
            }
        }
    }
}

private const val FORWARD_ICON_DP: Int = 18
private const val WARNING_ICON_DP: Int = 15
private const val ORDER_ROW_CONTENT_MIN_HEIGHT_DP: Int = 36
private const val ORDER_RANK_WIDTH_DP: Int = 24
private const val DEFAULT_ORDER_ROW_HEIGHT_DP: Int = 64
private const val DRAG_SWAP_FRACTION: Float = 0.5f
private const val HALF_FACTOR: Float = 0.5f
private const val DRAG_SPRING_DAMPING: Float = 0.82f
private const val DRAG_SPRING_STIFFNESS: Float = 480f
private const val LIFT_SPRING_DAMPING: Float = 0.78f
private const val DRAG_LIFT_SCALE_DELTA: Float = 0.032f
private const val SIBLING_DIM_SCALE_DELTA: Float = 0.015f
private const val SIBLING_DIM_ALPHA_DELTA: Float = 0.28f
private const val DRAG_LIFT_ELEVATION_DP: Float = 10f
private const val SIBLING_BLUR_MAX_DP: Float = 1.2f
private const val MIN_BLUR_DP: Float = 0.05f
private const val MOTION_EPSILON_PX: Float = 0.5f
private const val Z_INDEX_DRAGGING: Float = 2f
private const val Z_INDEX_SETTLING: Float = 1f
private const val DRAG_HANDLE_WIDTH_DP: Int = 28
private const val DRAG_HANDLE_HEIGHT_DP: Int = 34
