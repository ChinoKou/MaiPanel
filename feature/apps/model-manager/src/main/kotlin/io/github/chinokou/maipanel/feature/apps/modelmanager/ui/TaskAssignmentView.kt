package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactCheckbox
import io.github.chinokou.maipanel.core.designsystem.component.MaiFoldCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.editor.ConfigSectionHubHeaderContent
import io.github.chinokou.maipanel.core.ui.editor.hubTitleCollapseGraphicsLayer
import io.github.chinokou.maipanel.feature.apps.modelmanager.R
import io.github.chinokou.maipanel.feature.apps.modelmanager.domain.WEB_SEARCH_TASK
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

internal val ExpandedTasksSaver =
    listSaver<Set<String>, String>(
        save = { set -> set.toList() },
        restore = { list -> list.toSet() },
    )

internal val TaskSelectionSaver =
    listSaver<Set<TaskModelSelectionKey>, String>(
        save = { keys -> keys.map { key -> "${key.taskName}$SELECTION_KEY_SEPARATOR${key.modelName}" } },
        restore = { encoded ->
            encoded
                .mapNotNull { raw ->
                    val splitAt: Int = raw.indexOf(SELECTION_KEY_SEPARATOR)
                    if (splitAt <= 0 || splitAt >= raw.lastIndex) {
                        null
                    } else {
                        TaskModelSelectionKey(
                            taskName = raw.substring(0, splitAt),
                            modelName = raw.substring(splitAt + 1),
                        )
                    }
                }.toSet()
        },
    )

/**
 * 功能分配总控卡片：上半部为居中标题与说明，中间以显式白线分隔，下半部内嵌左侧多选控制与右侧高级开关；
 * 上滑过程标题区块朝左上角平滑缩小渐隐，直至控制行贴合页面顶部。
 */
@Composable
internal fun TaskAssignmentHubCard(
    showAdvancedTasks: Boolean,
    onToggleAdvanced: (Boolean) -> Unit,
    batchSelectMode: Boolean,
    hasSelectableTargets: Boolean,
    selectedCount: Int,
    onEnterBatchMode: () -> Unit,
    onBatchDelete: () -> Unit,
    onExitBatchMode: () -> Unit,
    collapseProgress: Float,
    controlsPinned: Boolean,
    onHeaderHeightMeasured: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val explicitDividerColor: Color =
        if (MaiColor.background.luminance() > LIGHT_THEME_LUMINANCE_THRESHOLD) {
            Color.White.copy(alpha = LIGHT_EXPLICIT_LINE_ALPHA)
        } else {
            Color.White.copy(alpha = DARK_EXPLICIT_LINE_ALPHA)
        }

    MaiCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(0.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .onSizeChanged { size -> onHeaderHeightMeasured(size.height) }
                        .hubTitleCollapseGraphicsLayer(collapseProgress = collapseProgress),
            ) {
                ConfigSectionHubHeaderContent(
                    title = stringResource(R.string.config_model_tasks),
                    subtitle = stringResource(R.string.config_model_tasks_subtitle),
                    icon = MaiIcons.BotSettings.capabilities,
                )

                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(EXPLICIT_WHITE_LINE_HEIGHT_DP.dp)
                            .background(explicitDividerColor),
                )
            }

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
                        .padding(horizontal = MaiSpacing.card, vertical = MaiSpacing.inline / 2)
                        .alpha(if (controlsPinned) 0f else 1f),
            )
        }
    }
}

/** 左侧显式多选入口及多选状态操作 + 右侧高级开关。 */
@Composable
internal fun TaskControlsBarRow(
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
    val motionShort: Int = MaiMotion.short
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        AnimatedContent(
            targetState = batchSelectMode,
            transitionSpec = {
                fadeIn(tween(durationMillis = motionShort)) togetherWith
                    fadeOut(tween(durationMillis = motionShort))
            },
            label = "taskBatchModeControls",
        ) { inBatchMode ->
            if (inBatchMode) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                ) {
                    MaiButton(
                        text = stringResource(R.string.config_model_batch_mode_exit),
                        onClick = onExitBatchMode,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                    )
                    if (selectedCount > 0) {
                        MaiButton(
                            text = stringResource(R.string.config_model_batch_delete_short, selectedCount),
                            onClick = onBatchDelete,
                            style = MaiButtonStyle.Danger,
                            size = MaiButtonSize.Small,
                        )
                    } else {
                        MaiTag(
                            text = stringResource(R.string.config_model_batch_selected_count, 0),
                            tone = MaiTagTone.Neutral,
                        )
                    }
                }
            } else {
                MaiButton(
                    text = stringResource(R.string.config_model_tasks_batch_enter),
                    onClick = onEnterBatchMode,
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                    enabled = hasSelectableTargets,
                )
            }
        }

        MaiInlineSwitch(
            checked = showAdvancedTasks,
            onCheckedChange = onToggleAdvanced,
            label = stringResource(R.string.config_model_tasks_advanced),
            compact = true,
            enforceTouchMinHeight = false,
        )
    }
}

private data class OrderedTaskTarget(
    val uid: Int,
    val name: String,
)

/**
 * 功能分配单个任务卡片：
 * 标题右侧依次排列英文标识胶囊、数量或配置状态胶囊、以及高级任务突出色胶囊；
 * 下方参数胶囊分为第一行（策略、超时）与第二行（温度含 .0、最大 Token）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TaskFoldCard(
    task: TaskUi,
    expanded: Boolean,
    dirty: Boolean,
    modelsByName: Map<String, ModelUi>,
    webServiceAdapters: Map<String, String>,
    batchSelectMode: Boolean,
    selection: Set<TaskModelSelectionKey>,
    revealedSwipeKey: TaskModelSelectionKey?,
    onToggleExpand: () -> Unit,
    onOpenInfo: () -> Unit,
    onEditParams: () -> Unit,
    onOpenModelPicker: () -> Unit,
    onRevealSwipeChange: (TaskModelSelectionKey?) -> Unit,
    onEnterBatchMode: (TaskModelSelectionKey) -> Unit,
    onToggleBatchSelect: (TaskModelSelectionKey) -> Unit,
    onRemoveModel: (String) -> Unit,
    onReorderModels: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    focusHighlighted: Boolean = false,
) {
    val isWebSearch: Boolean = task.name == WEB_SEARCH_TASK
    val isSingleTarget: Boolean = taskSupportsSingleTarget(task.name)
    val isAdvanced: Boolean = isAdvancedTask(task.name)
    val hasInvalidRef: Boolean =
        task.modelNames.any { target ->
            if (isWebSearch) target !in webServiceAdapters else target !in modelsByName
        }
    val description: String = taskDescription(task.name)
    val strategy: String? = task.selectionStrategy?.takeIf { taskSupportsSelectionStrategy(task.name) }
    val timeout: Double? = task.hardTimeout?.takeIf { !isSingleTarget && taskSupportsHardTimeout(task.name) }
    val temperature: Double? = task.temperature?.takeIf { taskSupportsTemperature(task.name) }
    val maxTokens: Int? = task.maxTokens?.takeIf { taskSupportsMaxTokens(task.name) }
    val hasFirstParamRow: Boolean = !isSingleTarget && (strategy != null || timeout != null)
    val hasSecondParamRow: Boolean = !isSingleTarget && (temperature != null || maxTokens != null)
    val hasParamTags: Boolean = hasFirstParamRow || hasSecondParamRow

    val focusHighlightAlpha: Float by animateFloatAsState(
        targetValue = if (focusHighlighted) 1f else 0f,
        animationSpec = tween(durationMillis = MaiMotion.medium, easing = MaiMotion.mediumEasing),
        label = "taskFocusHighlight",
    )
    val focusHighlightWidth = LocalMaiThemeTokens.current.depth.lineWidth * 2
    val focusBorderModifier: Modifier =
        if (focusHighlightAlpha > 0f) {
            Modifier.border(
                width = focusHighlightWidth,
                color = MaiColor.primaryAction.copy(alpha = focusHighlightAlpha),
                shape = MaiShape.card,
            )
        } else {
            Modifier
        }
    val cardHighlight: ModelCardHighlight =
        when {
            dirty -> ModelCardHighlight.Modified
            hasInvalidRef -> ModelCardHighlight.TestFailed
            else -> ModelCardHighlight.None
        }
    val accentColor =
        when {
            hasInvalidRef -> MaiColor.danger
            focusHighlighted -> MaiColor.primaryAction
            dirty -> MaiColor.warning
            expanded -> MaiColor.accent
            else -> MaiColor.contentSecondary
        }
    val cardPadding =
        if (hasParamTags) {
            PaddingValues(horizontal = TASK_CARD_HORIZONTAL_DP.dp, vertical = TASK_PARAM_CARD_VERTICAL_DP.dp)
        } else {
            PaddingValues(horizontal = TASK_CARD_HORIZONTAL_DP.dp, vertical = TASK_COMPACT_CARD_VERTICAL_DP.dp)
        }

    MaiFoldCard(
        title = taskLabel(task.name),
        subtitle = null,
        expanded = expanded,
        onToggle = onToggleExpand,
        accentColor = accentColor,
        titleMaxLines = TASK_TITLE_MAX_LINES,
        contentPadding = cardPadding,
        enforceHeaderTouchMinHeight = false,
        modifier = modifier.panelHighlightBorder(cardHighlight).then(focusBorderModifier),
        titleBadge = {
            MaiTag(
                text = task.name,
                tone = MaiTagTone.Neutral,
            )
            if (isSingleTarget) {
                SingleTargetStatusBadge(
                    configured = task.modelNames.isNotEmpty(),
                    hasInvalidRef = hasInvalidRef,
                )
            } else {
                MaiTag(
                    text = task.modelNames.size.toString(),
                    tone =
                        when {
                            hasInvalidRef -> MaiTagTone.Status(MaiStatus.Danger)
                            task.modelNames.isEmpty() -> MaiTagTone.Neutral
                            else -> MaiTagTone.Accent
                        },
                )
            }
            if (isAdvanced) {
                MaiTag(
                    text = stringResource(R.string.config_model_task_advanced_badge),
                    tone = MaiTagTone.Status(MaiStatus.Warning),
                )
            }
        },
        headerExtra =
            if (hasParamTags) {
                {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = MaiSpacing.inline / 3),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                    ) {
                        if (hasFirstParamRow) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (strategy != null) {
                                    MaiTag(
                                        text = selectionStrategyLabel(strategy),
                                        tone = MaiTagTone.Accent,
                                    )
                                }
                                if (timeout != null) {
                                    MaiTag(
                                        text =
                                            stringResource(
                                                R.string.config_model_task_param_timeout,
                                                formatCompactNumber(timeout),
                                            ),
                                    )
                                }
                            }
                        }
                        if (hasSecondParamRow) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (temperature != null) {
                                    MaiTag(
                                        text =
                                            stringResource(
                                                R.string.config_model_task_param_temp,
                                                formatTemperatureDisplay(temperature),
                                            ),
                                    )
                                }
                                if (maxTokens != null) {
                                    MaiTag(
                                        text = stringResource(R.string.config_model_task_param_tokens, maxTokens),
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                null
            },
        trailing = {
            CompactActionIconButton(
                icon = MaiIcons.Status.info,
                contentDescription = stringResource(R.string.config_model_task_info),
                onClick = onOpenInfo,
                tint = MaiColor.contentSecondary,
            )
            if (!isWebSearch) {
                CompactActionIconButton(
                    icon = MaiIcons.Action.edit,
                    contentDescription = stringResource(R.string.config_model_task_edit_params),
                    onClick = onEditParams,
                    tint = MaiColor.accentText,
                )
            }
        },
    ) {
        if (description.isNotBlank()) {
            MaiText(
                text = description,
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        }

        LibraryListAddButton(
            text =
                stringResource(
                    if (isWebSearch) R.string.config_model_task_configure_web else R.string.config_model_task_configure,
                ),
            onClick = onOpenModelPicker,
        )

        if (task.modelNames.isNotEmpty()) {
            TaskModelsReorderableList(
                taskName = task.name,
                isWebSearch = isWebSearch,
                modelNames = task.modelNames,
                modelsByName = modelsByName,
                webServiceAdapters = webServiceAdapters,
                batchSelectMode = batchSelectMode,
                selection = selection,
                revealedSwipeKey = revealedSwipeKey,
                onRevealSwipeChange = onRevealSwipeChange,
                onEnterBatchMode = onEnterBatchMode,
                onToggleBatchSelect = onToggleBatchSelect,
                onRemoveModel = onRemoveModel,
                onReorderModels = onReorderModels,
            )
        }
    }
}

@Composable
private fun SingleTargetStatusBadge(
    configured: Boolean,
    hasInvalidRef: Boolean,
) {
    when {
        hasInvalidRef -> {
            MaiTag(
                text = stringResource(R.string.config_model_task_invalid_ref),
                tone = MaiTagTone.Status(MaiStatus.Danger),
                leadingDotColor = MaiColor.danger,
            )
        }

        configured -> {
            MaiTag(
                text = stringResource(R.string.config_model_task_status_configured),
                tone = MaiTagTone.Status(MaiStatus.Success),
                leadingDotColor = MaiColor.success,
            )
        }

        else -> {
            MaiTag(
                text = stringResource(R.string.config_model_task_status_unconfigured),
                tone = MaiTagTone.Neutral,
            )
        }
    }
}

@Composable
private fun TaskModelsReorderableList(
    taskName: String,
    isWebSearch: Boolean,
    modelNames: List<String>,
    modelsByName: Map<String, ModelUi>,
    webServiceAdapters: Map<String, String>,
    batchSelectMode: Boolean,
    selection: Set<TaskModelSelectionKey>,
    revealedSwipeKey: TaskModelSelectionKey?,
    onRevealSwipeChange: (TaskModelSelectionKey?) -> Unit,
    onEnterBatchMode: (TaskModelSelectionKey) -> Unit,
    onToggleBatchSelect: (TaskModelSelectionKey) -> Unit,
    onRemoveModel: (String) -> Unit,
    onReorderModels: (List<String>) -> Unit,
) {
    var localEntries: List<OrderedTaskTarget> by remember(taskName) {
        mutableStateOf(modelNames.mapIndexed { index, name -> OrderedTaskTarget(uid = index, name = name) })
    }
    var draggingUid: Int? by remember(taskName) { mutableStateOf(null) }
    var dragDeltaY: Float by remember(taskName) { mutableFloatStateOf(0f) }
    val siblingAnimOffsets = remember(taskName) { mutableStateMapOf<Int, Animatable<Float, AnimationVector1D>>() }
    val itemHeightsPx = remember(taskName) { mutableStateMapOf<Int, Int>() }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(taskName, modelNames) {
        if (draggingUid == null && localEntries.map { item -> item.name } != modelNames) {
            localEntries = modelNames.mapIndexed { index, name -> OrderedTaskTarget(uid = index, name = name) }
            siblingAnimOffsets.clear()
        }
    }

    val animatableFor: (Int) -> Animatable<Float, AnimationVector1D> = { uid ->
        siblingAnimOffsets.getOrPut(uid) { Animatable(0f) }
    }

    val animateSlotShift: (Int, Float) -> Unit = { uid, offsetDelta ->
        val anim = animatableFor(uid)
        coroutineScope.launch {
            anim.snapTo(anim.value + offsetDelta)
            anim.animateTo(
                targetValue = 0f,
                animationSpec =
                    spring(
                        dampingRatio = DRAG_SPRING_DAMPING,
                        stiffness = DRAG_SPRING_STIFFNESS,
                    ),
            )
        }
    }

    val density = LocalDensity.current
    val fallbackHeightPx: Int = with(density) { DEFAULT_MODEL_ROW_HEIGHT_DP.dp.roundToPx() }
    val spacingPx: Int = with(density) { MaiSpacing.inline.roundToPx() }
    val haptic = LocalHapticFeedback.current
    val latestReorder by rememberUpdatedState(onReorderModels)
    val latestServerOrder by rememberUpdatedState(modelNames)
    val dragEnabled: Boolean = !isWebSearch && !batchSelectMode && localEntries.size > 1
    val anyDragging: Boolean = draggingUid != null

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        localEntries.forEachIndexed { displayIndex, entry ->
            key(entry.uid) {
                val targetName: String = entry.name
                val selectionKey = TaskModelSelectionKey(taskName = taskName, modelName = targetName)
                val missing: Boolean =
                    if (isWebSearch) targetName !in webServiceAdapters else targetName !in modelsByName
                val isDragging: Boolean = draggingUid == entry.uid
                val isSelected: Boolean = selectionKey in selection
                val siblingOffsetY: Float = animatableFor(entry.uid).value
                val totalTranslationY: Float = if (isDragging) dragDeltaY else siblingOffsetY

                SwipeableTaskModelRow(
                    rowKey = selectionKey,
                    orderNumber = displayIndex + 1,
                    targetName = targetName,
                    missing = missing,
                    batchSelectMode = batchSelectMode,
                    selected = isSelected,
                    dragEnabled = dragEnabled,
                    isDragging = isDragging,
                    anyDragging = anyDragging,
                    hasActiveSiblingMotion = abs(siblingOffsetY) > MOTION_EPSILON_PX,
                    translationY = totalTranslationY,
                    revealedSwipeKey = revealedSwipeKey,
                    onRevealSwipeChange = onRevealSwipeChange,
                    onClick = {
                        if (batchSelectMode) {
                            onToggleBatchSelect(selectionKey)
                        }
                    },
                    onLongClick = {
                        if (!batchSelectMode) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onRevealSwipeChange(null)
                            onEnterBatchMode(selectionKey)
                        }
                    },
                    onToggleCheckbox = { onToggleBatchSelect(selectionKey) },
                    onRemove = { onRemoveModel(targetName) },
                    dragHandleModifier =
                        Modifier.pointerInput(taskName, entry.uid, dragEnabled) {
                            if (!dragEnabled) {
                                return@pointerInput
                            }
                            detectVerticalDragGestures(
                                onDragStart = {
                                    onRevealSwipeChange(null)
                                    draggingUid = entry.uid
                                    dragDeltaY = 0f
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    dragDeltaY += dragAmount
                                    var index: Int = localEntries.indexOfFirst { item -> item.uid == entry.uid }
                                    if (index < 0) {
                                        return@detectVerticalDragGestures
                                    }
                                    while (dragDeltaY > 0f && index < localEntries.lastIndex) {
                                        val nextEntry: OrderedTaskTarget = localEntries[index + 1]
                                        val stepHeight: Float =
                                            ((itemHeightsPx[nextEntry.uid] ?: fallbackHeightPx) + spacingPx).toFloat()
                                        if (dragDeltaY >= stepHeight * DRAG_SWAP_FRACTION) {
                                            val updated: MutableList<OrderedTaskTarget> = localEntries.toMutableList()
                                            val moving: OrderedTaskTarget = updated.removeAt(index)
                                            updated.add(index + 1, moving)
                                            localEntries = updated
                                            dragDeltaY -= stepHeight
                                            animateSlotShift(nextEntry.uid, stepHeight)
                                            index += 1
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        } else {
                                            break
                                        }
                                    }
                                    while (dragDeltaY < 0f && index > 0) {
                                        val prevEntry: OrderedTaskTarget = localEntries[index - 1]
                                        val stepHeight: Float =
                                            ((itemHeightsPx[prevEntry.uid] ?: fallbackHeightPx) + spacingPx).toFloat()
                                        if (dragDeltaY <= -stepHeight * DRAG_SWAP_FRACTION) {
                                            val updated: MutableList<OrderedTaskTarget> = localEntries.toMutableList()
                                            val moving: OrderedTaskTarget = updated.removeAt(index)
                                            updated.add(index - 1, moving)
                                            localEntries = updated
                                            dragDeltaY += stepHeight
                                            animateSlotShift(prevEntry.uid, -stepHeight)
                                            index -= 1
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        } else {
                                            break
                                        }
                                    }
                                },
                                onDragEnd = {
                                    val residualDelta: Float = dragDeltaY
                                    draggingUid = null
                                    dragDeltaY = 0f
                                    if (abs(residualDelta) > MOTION_EPSILON_PX) {
                                        animateSlotShift(entry.uid, residualDelta)
                                    }
                                    val reordered: List<String> = localEntries.map { item -> item.name }
                                    if (reordered != latestServerOrder) {
                                        latestReorder(reordered)
                                    }
                                },
                                onDragCancel = {
                                    val residualDelta: Float = dragDeltaY
                                    draggingUid = null
                                    dragDeltaY = 0f
                                    if (abs(residualDelta) > MOTION_EPSILON_PX) {
                                        animateSlotShift(entry.uid, residualDelta)
                                    }
                                    if (localEntries.map { item -> item.name } != latestServerOrder) {
                                        localEntries =
                                            latestServerOrder.mapIndexed { idx, name ->
                                                OrderedTaskTarget(uid = idx, name = name)
                                            }
                                    }
                                },
                            )
                        },
                    onSizeMeasured = { height -> itemHeightsPx[entry.uid] = height },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SwipeableTaskModelRow(
    rowKey: TaskModelSelectionKey,
    orderNumber: Int,
    targetName: String,
    missing: Boolean,
    batchSelectMode: Boolean,
    selected: Boolean,
    dragEnabled: Boolean,
    isDragging: Boolean,
    anyDragging: Boolean,
    hasActiveSiblingMotion: Boolean,
    translationY: Float,
    revealedSwipeKey: TaskModelSelectionKey?,
    onRevealSwipeChange: (TaskModelSelectionKey?) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleCheckbox: () -> Unit,
    onRemove: () -> Unit,
    dragHandleModifier: Modifier,
    onSizeMeasured: (Int) -> Unit,
) {
    val density = LocalDensity.current
    val actionWidthPx: Float = with(density) { SWIPE_DELETE_WIDTH_DP.dp.toPx() }
    val offsetX = remember(rowKey) { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()
    val swipeEnabled: Boolean = !batchSelectMode && !isDragging
    val latestRevealChange by rememberUpdatedState(onRevealSwipeChange)

    val liftProgress: Float by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = LIFT_SPRING_DAMPING, stiffness = DRAG_SPRING_STIFFNESS),
        label = "dragRowLiftProgress",
    )
    val siblingDimProgress: Float by animateFloatAsState(
        targetValue = if (anyDragging && !isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = DRAG_SPRING_STIFFNESS),
        label = "dragSiblingDimProgress",
    )

    val scale: Float =
        when {
            liftProgress > 0f -> 1f + DRAG_LIFT_SCALE_DELTA * liftProgress
            else -> 1f - SIBLING_DIM_SCALE_DELTA * siblingDimProgress
        }
    val rowAlpha: Float = 1f - SIBLING_DIM_ALPHA_DELTA * siblingDimProgress
    val elevationPx: Float = with(density) { (DRAG_LIFT_ELEVATION_DP * liftProgress).dp.toPx() }
    val blurRadius = (SIBLING_BLUR_MAX_DP * siblingDimProgress).dp

    LaunchedEffect(revealedSwipeKey, batchSelectMode, isDragging) {
        if ((revealedSwipeKey != rowKey || batchSelectMode || isDragging) && offsetX.value != 0f) {
            offsetX.animateTo(0f)
        }
    }

    val highlight: ModelCardHighlight =
        when {
            isDragging -> ModelCardHighlight.Testing
            missing -> ModelCardHighlight.TestFailed
            selected && batchSelectMode -> ModelCardHighlight.Modified
            else -> ModelCardHighlight.None
        }

    val blurModifier: Modifier =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurRadius > MIN_BLUR_DP.dp) {
            Modifier.blur(blurRadius)
        } else {
            Modifier
        }

    val rowShape = MaiShape.field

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
                }.onSizeChanged { size -> onSizeMeasured(size.height) },
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(blurModifier)
                    .clip(rowShape),
        ) {
            if (offsetX.value < -SWIPE_REVEAL_EPSILON_PX && !batchSelectMode) {
                Box(
                    modifier = Modifier.matchParentSize(),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .width(SWIPE_DELETE_WIDTH_DP.dp)
                                .fillMaxHeight()
                                .background(MaiColor.danger)
                                .clickable(
                                    enabled = offsetX.value <= -actionWidthPx * SWIPE_CLICK_THRESHOLD,
                                    role = Role.Button,
                                ) {
                                    latestRevealChange(null)
                                    onRemove()
                                },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 3),
                        ) {
                            MaiIcon(
                                ref = MaiIcons.Action.delete,
                                contentDescription = stringResource(R.string.config_model_remove_model),
                                tint = Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                            MaiText(
                                text = stringResource(R.string.config_model_task_remove_item),
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.OnAccent,
                            )
                        }
                    }
                }
            }

            val swipeModifier: Modifier =
                Modifier.pointerInput(rowKey, swipeEnabled) {
                    if (!swipeEnabled) {
                        return@pointerInput
                    }
                    detectHorizontalDragGestures(
                        onDragStart = {
                            latestRevealChange(rowKey)
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val next: Float = (offsetX.value + dragAmount).coerceIn(-actionWidthPx, 0f)
                            coroutineScope.launch { offsetX.snapTo(next) }
                        },
                        onDragEnd = {
                            val open: Boolean = offsetX.value <= -actionWidthPx * SWIPE_SNAP_THRESHOLD
                            coroutineScope.launch {
                                offsetX.animateTo(if (open) -actionWidthPx else 0f)
                                latestRevealChange(if (open) rowKey else null)
                            }
                        },
                        onDragCancel = {
                            coroutineScope.launch {
                                offsetX.animateTo(0f)
                                if (revealedSwipeKey == rowKey) {
                                    latestRevealChange(null)
                                }
                            }
                        },
                    )
                }

            RecessedSubCard(
                highlight = highlight,
                modifier =
                    Modifier
                        .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                        .then(swipeModifier)
                        .combinedClickable(
                            onClick = {
                                if (offsetX.value < -SWIPE_REVEAL_EPSILON_PX) {
                                    coroutineScope.launch { offsetX.animateTo(0f) }
                                    latestRevealChange(null)
                                } else {
                                    onClick()
                                }
                            },
                            onLongClick = onLongClick,
                        ),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = MODEL_ROW_CONTENT_MIN_HEIGHT_DP.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    Box(
                        modifier = Modifier.width(MODEL_ROW_LEADING_WIDTH_DP.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (batchSelectMode) {
                            MaiCompactCheckbox(
                                checked = selected,
                                onCheckedChange = { onToggleCheckbox() },
                                contentDescription = "$targetName ${stringResource(R.string.config_model_selected)}",
                                compactSize = true,
                            )
                        } else {
                            MaiText(
                                text = orderNumber.toString(),
                                role = MaiTextRole.Number,
                                tone = if (missing) MaiTextTone.Danger else MaiTextTone.Secondary,
                                maxLines = 1,
                            )
                        }
                    }

                    if (missing) {
                        MaiTag(
                            text = stringResource(R.string.config_model_task_invalid_ref),
                            tone = MaiTagTone.Status(MaiStatus.Danger),
                        )
                    }

                    MaiText(
                        text = targetName,
                        role = MaiTextRole.Body,
                        tone = if (missing) MaiTextTone.Danger else MaiTextTone.Content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )

                    if (dragEnabled) {
                        DragHandleGrip(modifier = dragHandleModifier)
                    }
                }
            }
        }
    }
}

@Composable
private fun DragHandleGrip(modifier: Modifier = Modifier) {
    val handleDesc: String = stringResource(R.string.config_model_task_drag_handle_desc)
    val dotColor = MaiColor.contentSecondary
    Box(
        modifier =
            modifier
                .size(width = DRAG_HANDLE_WIDTH_DP.dp, height = DRAG_HANDLE_HEIGHT_DP.dp)
                .semantics { contentDescription = handleDesc },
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

private const val SELECTION_KEY_SEPARATOR: Char = '\u0000'
private const val LIGHT_THEME_LUMINANCE_THRESHOLD: Float = 0.5f
private const val LIGHT_EXPLICIT_LINE_ALPHA: Float = 0.92f
private const val DARK_EXPLICIT_LINE_ALPHA: Float = 0.24f
private const val EXPLICIT_WHITE_LINE_HEIGHT_DP: Int = 1
private const val TASK_TITLE_MAX_LINES: Int = 2
private const val TASK_CARD_HORIZONTAL_DP: Int = 12
private const val TASK_PARAM_CARD_VERTICAL_DP: Int = 12
private const val TASK_COMPACT_CARD_VERTICAL_DP: Int = 10
private const val DEFAULT_MODEL_ROW_HEIGHT_DP: Int = 46
private const val MODEL_ROW_CONTENT_MIN_HEIGHT_DP: Int = 30
private const val MODEL_ROW_LEADING_WIDTH_DP: Int = 24
private const val DRAG_SWAP_FRACTION: Float = 0.5f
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
private const val DRAG_HANDLE_WIDTH_DP: Int = 24
private const val DRAG_HANDLE_HEIGHT_DP: Int = 30
private const val SWIPE_DELETE_WIDTH_DP: Int = 76
private const val SWIPE_REVEAL_EPSILON_PX: Float = 1f
private const val SWIPE_SNAP_THRESHOLD: Float = 0.45f
private const val SWIPE_CLICK_THRESHOLD: Float = 0.5f
