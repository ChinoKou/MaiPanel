package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiFoldCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadge
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusDot
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.chunkSummaryGridRows
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.editor.rememberHubScrollProgress
import io.github.chinokou.maipanel.feature.apps.modelmanager.ConfigTestTags
import io.github.chinokou.maipanel.feature.apps.modelmanager.R
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.ModelWarning
import kotlinx.coroutines.delay

/**
 * 模型管理模块主页面（docs/ARCHITECTURE.md §11.2）。
 *
 * 首屏直接展示厂商与模型概要卡片及二级管理入口，下方紧接功能分配总控卡片与任务卡片；
 * 上滑过程功能分配标题朝左上角缩小渐隐，待高级开关所在控制行贴合页面顶部时切换顶栏标题并平滑展开吸顶控制条。
 */
@Composable
internal fun ModelOverviewView(
    state: ModelConfigUiState,
    wide: Boolean,
    onOpenLibrary: (ModelLibrarySection, String?, Boolean) -> Unit,
    onOpenTaskInfo: (String) -> Unit,
    onOpenTaskParams: (String) -> Unit,
    onOpenTaskModelPicker: (String) -> Unit,
    onRemoveTaskModel: (String, String) -> Unit,
    onRemoveTaskModels: (Set<TaskModelSelectionKey>) -> Unit,
    onReorderTaskModels: (String, List<String>) -> Unit,
    onCleanInvalid: () -> Unit,
    onOpenVersionHub: () -> Unit,
    onTaskStickyChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAdvancedTasks: Boolean by rememberSaveable { mutableStateOf(false) }
    var advancedToggleGeneration: Int by remember { mutableIntStateOf(0) }
    var expandedTasks: Set<String> by rememberSaveable(stateSaver = ExpandedTasksSaver) {
        mutableStateOf(emptySet())
    }
    var batchSelectMode: Boolean by rememberSaveable { mutableStateOf(false) }
    var rawSelection: Set<TaskModelSelectionKey> by rememberSaveable(stateSaver = TaskSelectionSaver) {
        mutableStateOf(emptySet())
    }
    var revealedSwipeKey: TaskModelSelectionKey? by remember { mutableStateOf(null) }
    var hubHeaderHeightPx: Int by remember { mutableIntStateOf(0) }
    var highlightedTaskName: String? by remember { mutableStateOf(null) }
    val density = LocalDensity.current

    val visibleTasks: List<TaskUi> =
        remember(state.tasks, showAdvancedTasks) {
            filterVisibleTasks(tasks = state.tasks, showAdvancedTasks = showAdvancedTasks)
        }
    val validSelectionKeys: Set<TaskModelSelectionKey> =
        remember(visibleTasks) {
            buildSet {
                visibleTasks.forEach { task ->
                    task.modelNames.forEach { target ->
                        add(TaskModelSelectionKey(taskName = task.name, modelName = target))
                    }
                }
            }
        }
    val effectiveSelection: Set<TaskModelSelectionKey> =
        remember(rawSelection, validSelectionKeys) {
            rawSelection.intersect(validSelectionKeys)
        }
    val hasSelectableTargets: Boolean = validSelectionKeys.isNotEmpty()

    val modelsByName: Map<String, ModelUi> =
        remember(state.allModels) {
            state.allModels.associateBy { model -> model.name }
        }
    val webServiceAdapters: Map<String, String> =
        remember(state.webServices) {
            state.webServices.associate { service -> service.name to service.adapter }
        }
    val brokenWarnings: List<ModelWarning> =
        remember(state.warnings) {
            state.warnings.filter { warning -> warning !is ModelWarning.TaskWithoutModels }
        }

    val listState = rememberLazyListState()
    val hasVersionBanner: Boolean = !state.activeVersionValid
    val tasksHubIndex: Int = (if (hasVersionBanner) 1 else 0) + 1
    val hubScroll =
        rememberHubScrollProgress(
            listState = listState,
            hubKey = KEY_TASKS_HUB,
            hubItemIndex = tasksHubIndex,
            headerHeightPx = hubHeaderHeightPx,
            enabled = state.tasks.isNotEmpty(),
        )
    val hubCollapseProgress: Float = hubScroll.collapseProgress
    val tasksHeaderPinned: Boolean = hubScroll.sticky

    LaunchedEffect(tasksHeaderPinned) {
        onTaskStickyChanged(tasksHeaderPinned)
    }
    DisposableEffect(Unit) {
        onDispose { onTaskStickyChanged(false) }
    }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress && revealedSwipeKey != null) {
            revealedSwipeKey = null
        }
    }

    LaunchedEffect(state.focusTaskToken, state.focusTaskName, state.tasks.isNotEmpty(), wide) {
        val targetTask: String = state.focusTaskName ?: return@LaunchedEffect
        if (state.focusTaskToken <= 0L || state.tasks.none { task -> task.name == targetTask }) {
            return@LaunchedEffect
        }
        val needAdvanced: Boolean = isAdvancedTask(targetTask) && !showAdvancedTasks
        if (needAdvanced) {
            advancedToggleGeneration += 1
            showAdvancedTasks = true
        }
        val targetVisibleTasks: List<TaskUi> =
            filterVisibleTasks(
                tasks = state.tasks,
                showAdvancedTasks = showAdvancedTasks || isAdvancedTask(targetTask),
            )
        val baseIndex: Int = (if (hasVersionBanner) 1 else 0) + 2
        val targetItemOffset: Int =
            if (wide) {
                chunkSummaryGridRows(items = targetVisibleTasks, columns = WIDE_TASK_COLUMNS)
                    .indexOfFirst { row -> row.any { task -> task.name == targetTask } }
            } else {
                targetVisibleTasks.indexOfFirst { task -> task.name == targetTask }
            }
        if (targetItemOffset < 0) {
            return@LaunchedEffect
        }
        expandedTasks = expandedTasks + targetTask
        highlightedTaskName = targetTask
        val scrollTopPaddingPx: Int = with(density) { FOCUS_TASK_SCROLL_TOP_OFFSET_DP.dp.roundToPx() }
        if (needAdvanced) {
            delay(FOCUS_TASK_SETTLE_DELAY_MS)
        }
        listState.animateScrollToItem(
            index = baseIndex + targetItemOffset,
            scrollOffset = -scrollTopPaddingPx,
        )
        delay(FOCUS_TASK_HIGHLIGHT_DURATION_MS)
        if (highlightedTaskName == targetTask) {
            highlightedTaskName = null
        }
    }

    val toggleTaskExpanded: (String) -> Unit = { taskName ->
        revealedSwipeKey = null
        expandedTasks =
            if (taskName in expandedTasks) {
                expandedTasks - taskName
            } else {
                expandedTasks + taskName
            }
    }

    val enterBatchModeExplicit: () -> Unit = {
        revealedSwipeKey = null
        batchSelectMode = true
    }

    val enterBatchModeWithKey: (TaskModelSelectionKey) -> Unit = { initialKey ->
        revealedSwipeKey = null
        batchSelectMode = true
        rawSelection = effectiveSelection + initialKey
    }

    val toggleBatchSelect: (TaskModelSelectionKey) -> Unit = { key ->
        rawSelection =
            if (key in effectiveSelection) {
                effectiveSelection - key
            } else {
                effectiveSelection + key
            }
    }

    val exitBatchMode: () -> Unit = {
        batchSelectMode = false
        rawSelection = emptySet()
    }

    val deleteBatchSelected: () -> Unit = {
        if (effectiveSelection.isNotEmpty()) {
            onRemoveTaskModels(effectiveSelection)
            rawSelection = emptySet()
            batchSelectMode = false
        }
    }

    val toggleAdvancedTasks: (Boolean) -> Unit = { enabled ->
        revealedSwipeKey = null
        advancedToggleGeneration += 1
        showAdvancedTasks = enabled
    }

    val stickyMorphProgress: Float by animateFloatAsState(
        targetValue = if (tasksHeaderPinned && state.tasks.isNotEmpty()) 1f else 0f,
        animationSpec =
            spring(
                dampingRatio = STICKY_SPRING_DAMPING,
                stiffness = STICKY_SPRING_STIFFNESS,
            ),
        label = "tasksStickyMorphProgress",
    )

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.field),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            if (hasVersionBanner) {
                item(key = "version_banner") {
                    MaiBanner(
                        title = stringResource(R.string.config_model_version_invalid),
                        status = MaiStatus.Danger,
                        actionLabel = stringResource(R.string.config_model_versions_title),
                        onAction = onOpenVersionHub,
                    )
                }
            }

            item(key = "resources_summary") {
                ModelResourcesSummaryCard(
                    state = state,
                    onOpenLibrary = onOpenLibrary,
                )
            }

            if (state.tasks.isNotEmpty()) {
                item(key = KEY_TASKS_HUB) {
                    TaskAssignmentHubCard(
                        showAdvancedTasks = showAdvancedTasks,
                        onToggleAdvanced = toggleAdvancedTasks,
                        batchSelectMode = batchSelectMode,
                        hasSelectableTargets = hasSelectableTargets,
                        selectedCount = effectiveSelection.size,
                        onEnterBatchMode = enterBatchModeExplicit,
                        onBatchDelete = deleteBatchSelected,
                        onExitBatchMode = exitBatchMode,
                        collapseProgress = hubCollapseProgress,
                        controlsPinned = tasksHeaderPinned || stickyMorphProgress > STICKY_HIDE_CARD_ROW_THRESHOLD,
                        onHeaderHeightMeasured = { measured -> hubHeaderHeightPx = measured },
                    )
                }
            }

            if (state.tasks.isEmpty()) {
                item(key = "tasks_empty") {
                    MaiEmptyState(
                        title = stringResource(R.string.config_model_empty),
                        description = stringResource(R.string.config_model_tasks_subtitle),
                        icon = MaiIcons.Domain.config,
                    )
                }
            } else if (wide) {
                val rows: List<List<TaskUi>> = chunkSummaryGridRows(items = visibleTasks, columns = WIDE_TASK_COLUMNS)
                items(
                    items = rows,
                    key = { row -> row.joinToString(separator = "|") { task -> task.name } },
                ) { rowTasks ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .animateItem(
                                    fadeInSpec = tween(durationMillis = TASK_APPEAR_MS, delayMillis = TASK_APPEAR_DELAY_MS),
                                    placementSpec =
                                        spring(
                                            dampingRatio = TASK_BOUNCE_DAMPING,
                                            stiffness = TASK_BOUNCE_STIFFNESS,
                                        ),
                                    fadeOutSpec = tween(durationMillis = TASK_DISAPPEAR_MS),
                                ),
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                        verticalAlignment = Alignment.Top,
                    ) {
                        rowTasks.forEach { task ->
                            TaskAnimatedCardWrapper(
                                taskName = task.name,
                                isAdvanced = isAdvancedTask(task.name),
                                toggleGeneration = advancedToggleGeneration,
                                modifier = Modifier.weight(1f),
                            ) {
                                TaskFoldCard(
                                    task = task,
                                    expanded = task.name in expandedTasks,
                                    dirty = task.name in state.dirtyTasks,
                                    focusHighlighted = highlightedTaskName == task.name,
                                    modelsByName = modelsByName,
                                    webServiceAdapters = webServiceAdapters,
                                    batchSelectMode = batchSelectMode,
                                    selection = effectiveSelection,
                                    revealedSwipeKey = revealedSwipeKey,
                                    onToggleExpand = { toggleTaskExpanded(task.name) },
                                    onOpenInfo = { onOpenTaskInfo(task.name) },
                                    onEditParams = { onOpenTaskParams(task.name) },
                                    onOpenModelPicker = { onOpenTaskModelPicker(task.name) },
                                    onRevealSwipeChange = { key -> revealedSwipeKey = key },
                                    onEnterBatchMode = enterBatchModeWithKey,
                                    onToggleBatchSelect = toggleBatchSelect,
                                    onRemoveModel = { modelName -> onRemoveTaskModel(task.name, modelName) },
                                    onReorderModels = { ordered -> onReorderTaskModels(task.name, ordered) },
                                )
                            }
                        }
                        repeat(WIDE_TASK_COLUMNS - rowTasks.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(
                    items = visibleTasks,
                    key = { task -> "task_${task.name}" },
                ) { task ->
                    TaskAnimatedCardWrapper(
                        taskName = task.name,
                        isAdvanced = isAdvancedTask(task.name),
                        toggleGeneration = advancedToggleGeneration,
                        modifier =
                            Modifier.animateItem(
                                fadeInSpec = tween(durationMillis = TASK_APPEAR_MS, delayMillis = TASK_APPEAR_DELAY_MS),
                                placementSpec =
                                    spring(
                                        dampingRatio = TASK_BOUNCE_DAMPING,
                                        stiffness = TASK_BOUNCE_STIFFNESS,
                                    ),
                                fadeOutSpec = tween(durationMillis = TASK_DISAPPEAR_MS),
                            ),
                    ) {
                        TaskFoldCard(
                            task = task,
                            expanded = task.name in expandedTasks,
                            dirty = task.name in state.dirtyTasks,
                            focusHighlighted = highlightedTaskName == task.name,
                            modelsByName = modelsByName,
                            webServiceAdapters = webServiceAdapters,
                            batchSelectMode = batchSelectMode,
                            selection = effectiveSelection,
                            revealedSwipeKey = revealedSwipeKey,
                            onToggleExpand = { toggleTaskExpanded(task.name) },
                            onOpenInfo = { onOpenTaskInfo(task.name) },
                            onEditParams = { onOpenTaskParams(task.name) },
                            onOpenModelPicker = { onOpenTaskModelPicker(task.name) },
                            onRevealSwipeChange = { key -> revealedSwipeKey = key },
                            onEnterBatchMode = enterBatchModeWithKey,
                            onToggleBatchSelect = toggleBatchSelect,
                            onRemoveModel = { modelName -> onRemoveTaskModel(task.name, modelName) },
                            onReorderModels = { ordered -> onReorderTaskModels(task.name, ordered) },
                        )
                    }
                }
            }

            if (brokenWarnings.isNotEmpty()) {
                item(key = "broken_warnings") {
                    CompactWarningsBar(
                        brokenWarnings = brokenWarnings,
                        onCleanInvalid = onCleanInvalid,
                        modifier = Modifier.padding(top = MaiSpacing.inline),
                    )
                }
            }
        }

        if (state.tasks.isNotEmpty() && (tasksHeaderPinned || stickyMorphProgress > STICKY_MIN_VISIBLE_PROGRESS)) {
            PinnedControlsMorphBar(
                morphProgress = stickyMorphProgress,
                showAdvancedTasks = showAdvancedTasks,
                onToggleAdvanced = toggleAdvancedTasks,
                batchSelectMode = batchSelectMode,
                hasSelectableTargets = hasSelectableTargets,
                selectedCount = effectiveSelection.size,
                onEnterBatchMode = enterBatchModeExplicit,
                onBatchDelete = deleteBatchSelected,
                onExitBatchMode = exitBatchMode,
                modifier = Modifier.align(Alignment.TopCenter).zIndex(1f),
            )
        }
    }
}

/**
 * 顶部吸顶控制条：在接触顶栏的瞬间从卡片宽度平滑延展贴合至屏幕左右边缘，并在回滑时反向收拢归位。
 */
@Composable
private fun PinnedControlsMorphBar(
    morphProgress: Float,
    showAdvancedTasks: Boolean,
    onToggleAdvanced: (Boolean) -> Unit,
    batchSelectMode: Boolean,
    hasSelectableTargets: Boolean,
    selectedCount: Int,
    onEnterBatchMode: () -> Unit,
    onBatchDelete: () -> Unit,
    onExitBatchMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val clamped: Float = morphProgress.coerceIn(0f, 1f)
    val outerHorizontalPadding: Dp = MaiSpacing.page * (1f - clamped)
    val innerHorizontalPadding: Dp = MaiSpacing.card + (MaiSpacing.page * clamped)
    val cornerRadius: Dp = (STICKY_CARD_CORNER_DP * (1f - clamped)).dp
    val shape = RoundedCornerShape(cornerRadius)
    val slideOffsetPx: Float = with(density) { (-STICKY_LATCH_SLIDE_DP * (1f - clamped)).dp.toPx() }
    val elevationPx: Float = with(density) { (STICKY_ELEVATION_DP * clamped).dp.toPx() }
    val borderColor = MaiColor.border.copy(alpha = (1f - clamped) * STICKY_BORDER_ALPHA)

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = outerHorizontalPadding)
                .graphicsLayer {
                    translationY = slideOffsetPx
                    shadowElevation = elevationPx
                    this.shape = shape
                    clip = false
                    alpha = (clamped * STICKY_ALPHA_SPEED).coerceIn(0f, 1f)
                },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(MaiColor.surface)
                    .border(width = 1.dp, color = borderColor, shape = shape),
        ) {
            TaskControlsBarRow(
                showAdvancedTasks = showAdvancedTasks,
                onToggleAdvanced = onToggleAdvanced,
                batchSelectMode = batchSelectMode,
                hasSelectableTargets = hasSelectableTargets,
                selectedCount = selectedCount,
                onEnterBatchMode = onEnterBatchMode,
                onBatchDelete = onBatchDelete,
                onExitBatchMode = onExitBatchMode,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = innerHorizontalPadding, vertical = MaiSpacing.inline / 2),
            )
            MaiDivider(engraved = false)
        }
    }
}

/**
 * 为打开高级开关后新插入的高级任务卡片提供弹簧浮现与缩放动效。
 */
@Composable
private fun TaskAnimatedCardWrapper(
    taskName: String,
    isAdvanced: Boolean,
    toggleGeneration: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val animateEntrance: Boolean = remember(taskName) { isAdvanced && toggleGeneration > 0 }
    val entranceProgress = remember(taskName) { Animatable(if (animateEntrance) 0f else 1f) }
    val density = LocalDensity.current
    val slideInPx: Float = with(density) { ADVANCED_ENTRANCE_SLIDE_DP.dp.toPx() }

    LaunchedEffect(taskName, animateEntrance) {
        if (animateEntrance && entranceProgress.value < 1f) {
            entranceProgress.animateTo(
                targetValue = 1f,
                animationSpec =
                    spring(
                        dampingRatio = ADVANCED_ENTRANCE_DAMPING,
                        stiffness = ADVANCED_ENTRANCE_STIFFNESS,
                    ),
            )
        }
    }

    val p: Float = entranceProgress.value
    Box(
        modifier =
            modifier.graphicsLayer {
                val scale: Float = ADVANCED_INITIAL_SCALE + (1f - ADVANCED_INITIAL_SCALE) * p
                scaleX = scale
                scaleY = scale
                translationY = (1f - p) * -slideInPx
                alpha = p.coerceIn(0f, 1f)
            },
    ) {
        content()
    }
}

/** 厂商与模型库摘要及二级入口卡片：紧密排布三栏计数与管理入口，保持与下方功能分配区的统一节奏。 */
@Composable
private fun ModelResourcesSummaryCard(
    state: ModelConfigUiState,
    onOpenLibrary: (ModelLibrarySection, String?, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val libraryHasUnsaved: Boolean =
        ModelUnsavedArea.Providers in state.unsavedAreas ||
            ModelUnsavedArea.Models in state.unsavedAreas ||
            ModelUnsavedArea.WebServices in state.unsavedAreas

    MaiCard(
        onClick = { onOpenLibrary(ModelLibrarySection.All, null, true) },
        modifier =
            modifier
                .fillMaxWidth()
                .testTag(ConfigTestTags.MODEL_ENTRY_CARD)
                .panelHighlightBorder(
                    if (libraryHasUnsaved) ModelCardHighlight.Modified else ModelCardHighlight.None,
                ),
        contentPadding = PaddingValues(MaiSpacing.card),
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
                    icon = MaiIcons.Domain.models,
                    size = MaiIconBadgeSize.Small,
                    tone =
                        if (libraryHasUnsaved) {
                            MaiIconBadgeTone.Custom(MaiColor.warning)
                        } else {
                            MaiIconBadgeTone.Accent
                        },
                )
                MaiText(
                    text = stringResource(R.string.config_model_overview_card_title),
                    role = MaiTextRole.Subtitle,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 4),
                ) {
                    MaiText(
                        text = stringResource(R.string.config_model_overview_card_cta),
                        role = MaiTextRole.Label,
                        tone = MaiTextTone.AccentText,
                    )
                    MaiIcon(
                        ref = MaiIcons.Navigation.forward,
                        contentDescription = null,
                        tint = MaiColor.accentText,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            MaiSurface(
                kind = MaiSurfaceKind.Screen,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = MaiSpacing.inline),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OverviewMetricCell(
                        label = stringResource(R.string.config_model_overview_stat_providers),
                        value =
                            stringResource(
                                R.string.config_model_overview_stat_providers_value,
                                state.providers.size,
                            ),
                        valueTone = MaiTextTone.ScreenContent,
                        modifier = Modifier.weight(1f),
                    )
                    OverviewMetricDivider()
                    OverviewMetricCell(
                        label = stringResource(R.string.config_model_overview_stat_models),
                        value =
                            stringResource(
                                R.string.config_model_overview_stat_models_value,
                                state.allModels.size,
                            ),
                        valueTone =
                            if (state.allModels.isNotEmpty()) {
                                MaiTextTone.SuccessText
                            } else {
                                MaiTextTone.WarningText
                            },
                        modifier = Modifier.weight(1f),
                    )
                    OverviewMetricDivider()
                    OverviewMetricCell(
                        label = stringResource(R.string.config_model_overview_stat_web),
                        value =
                            stringResource(
                                R.string.config_model_overview_stat_web_value,
                                state.webServices.size,
                            ),
                        valueTone = MaiTextTone.ScreenContent,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun OverviewMetricCell(
    label: String,
    value: String,
    valueTone: MaiTextTone,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = MaiSpacing.inline / 2),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        MaiText(
            text = label,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.ScreenSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        MaiText(
            text = value,
            role = MaiTextRole.Subtitle,
            tone = valueTone,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun OverviewMetricDivider() {
    Box(
        modifier =
            Modifier
                .width(1.dp)
                .height(METRIC_DIVIDER_HEIGHT_DP.dp)
                .background(MaiColor.divider),
    )
}

/**
 * 失效引用提醒栏：仅在存在失效模型、提供商或联网服务引用时展示。
 */
@Composable
private fun CompactWarningsBar(
    brokenWarnings: List<ModelWarning>,
    onCleanInvalid: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (brokenWarnings.isEmpty()) {
        return
    }
    var expanded: Boolean by rememberSaveable { mutableStateOf(false) }
    val hasCleanableTaskRefs: Boolean =
        brokenWarnings.any { warning ->
            warning is ModelWarning.InvalidModelReference || warning is ModelWarning.InvalidWebServiceReference
        }

    MaiFoldCard(
        title = stringResource(R.string.config_model_warnings_broken_summary, brokenWarnings.size),
        expanded = expanded,
        onToggle = { expanded = !expanded },
        compact = true,
        accentColor = MaiColor.warning,
        leading = {
            MaiStatusDot(status = MaiStatus.Warning)
        },
        trailing = {
            if (hasCleanableTaskRefs) {
                MaiButton(
                    text = stringResource(R.string.config_model_clean_invalid_short),
                    onClick = onCleanInvalid,
                    style = MaiButtonStyle.Text,
                    size = MaiButtonSize.Small,
                )
            }
        },
        modifier = modifier.testTag(ConfigTestTags.MODEL_WARNINGS_BAR),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = WARNING_LIST_MAX_HEIGHT_DP.dp)
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
        ) {
            MaiText(
                text = stringResource(R.string.config_model_warnings_invalid_group),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.DangerText,
            )
            brokenWarnings.forEach { warning ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    MaiStatusDot(status = MaiStatus.Danger)
                    MaiText(
                        text = warningText(warning),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Content,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** 按高级开关过滤可见任务；所有归类在高级开关下的任务严格跟随开关切换显示与隐藏。 */
internal fun filterVisibleTasks(
    tasks: List<TaskUi>,
    showAdvancedTasks: Boolean,
): List<TaskUi> = tasks.filter { task -> showAdvancedTasks || !isAdvancedTask(task.name) }

private const val KEY_TASKS_HUB: String = "tasks_hub"
private const val WIDE_TASK_COLUMNS: Int = 2
private const val STICKY_SPRING_DAMPING: Float = 0.82f
private const val STICKY_SPRING_STIFFNESS: Float = 460f
private const val STICKY_HIDE_CARD_ROW_THRESHOLD: Float = 0.15f
private const val STICKY_MIN_VISIBLE_PROGRESS: Float = 0.01f
private const val STICKY_CARD_CORNER_DP: Float = 12f
private const val STICKY_LATCH_SLIDE_DP: Float = 4f
private const val STICKY_ELEVATION_DP: Float = 6f
private const val STICKY_BORDER_ALPHA: Float = 0.55f
private const val STICKY_ALPHA_SPEED: Float = 1.4f
private const val TASK_APPEAR_MS: Int = 260
private const val TASK_APPEAR_DELAY_MS: Int = 55
private const val TASK_DISAPPEAR_MS: Int = 170
private const val TASK_BOUNCE_DAMPING: Float = 0.68f
private const val TASK_BOUNCE_STIFFNESS: Float = 320f
private const val ADVANCED_ENTRANCE_SLIDE_DP: Int = 12
private const val ADVANCED_INITIAL_SCALE: Float = 0.90f
private const val ADVANCED_ENTRANCE_DAMPING: Float = Spring.DampingRatioMediumBouncy
private const val ADVANCED_ENTRANCE_STIFFNESS: Float = 380f
private const val METRIC_DIVIDER_HEIGHT_DP: Int = 28
private const val WARNING_LIST_MAX_HEIGHT_DP: Int = 220
private const val FOCUS_TASK_SCROLL_TOP_OFFSET_DP: Int = 64
private const val FOCUS_TASK_SETTLE_DELAY_MS: Long = 120L
private const val FOCUS_TASK_HIGHLIGHT_DURATION_MS: Long = 2_200L
