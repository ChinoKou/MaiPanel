package io.github.chinokou.maipanel.core.ui.template

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.chinokou.maipanel.core.common.layout.SIDE_PANEL_MIN_WIDTH_DP
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialog
import io.github.chinokou.maipanel.core.designsystem.component.MaiSheetHeatGrille
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceDock
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.R
import kotlinx.coroutines.launch

/**
 * 通用编辑浮层面板（docs/ARCHITECTURE.md §11.2）。
 *
 * wide 宽度从右侧滑入面板，其余宽度使用原生底部抽屉面板（ModalBottomSheet），
 * 支持跟手实时拖拽滑动与拉动扩展至全屏（skipPartiallyExpanded = false）；
 * 两种模式均覆盖独立层并支持输入键盘避让。
 *
 * @param visible 是否显示浮层。
 * @param title 浮层标题。
 * @param onDismiss 关闭回调。
 * @param modifier 修饰符。
 * @param confirmLabel 确认/完成按钮文字；提供时在头部右上角渲染操作按钮。
 * @param onConfirm 确认/完成回调。
 * @param confirmEnabled 确认按钮是否可用。
 * @param dismissOnConfirm 点击右上角确认按钮后是否自动收起浮层；需要校验后由状态控制关闭时传 false。
 * @param dirty 是否存在未保存的修改内容；为 true 时向下滑动或点击外部触发放弃修改确认弹窗。
 * @param headerActions 头部右上角确认按钮左侧的附加操作区。
 * @param scrollable 内容区是否默认套用纵向滚动；内置惰性列表时传 false。
 * @param content 浮层内部内容。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun MaiEditorSheet(
    visible: Boolean,
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    confirmLabel: String? = null,
    onConfirm: (() -> Unit)? = null,
    confirmEnabled: Boolean = true,
    dismissOnConfirm: Boolean = true,
    dirty: Boolean = false,
    headerActions: (@Composable RowScope.() -> Unit)? = null,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!visible) return

    val wide: Boolean =
        with(LocalDensity.current) {
            LocalWindowInfo.current.containerSize.width
                .toDp() >= SIDE_PANEL_MIN_WIDTH_DP.dp
        }
    val coroutineScope = rememberCoroutineScope()

    if (wide) {
        SidePanelEditor(
            title = title,
            onDismiss = onDismiss,
            modifier = modifier,
            confirmLabel = confirmLabel,
            onConfirm = onConfirm,
            confirmEnabled = confirmEnabled,
            dismissOnConfirm = dismissOnConfirm,
            dirty = dirty,
            headerActions = headerActions,
            scrollable = scrollable,
            content = content,
        )
    } else {
        val themeTokens = LocalMaiThemeTokens.current
        val isMillennium = themeTokens.texture != null
        var showDiscardConfirm by remember { mutableStateOf(false) }
        var allowDismiss by remember { mutableStateOf(false) }
        val latestDirty: Boolean by rememberUpdatedState(dirty)
        val latestOnDismiss: () -> Unit by rememberUpdatedState(onDismiss)

        val sheetState: SheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                confirmValueChange = { targetValue ->
                    if (targetValue == SheetValue.Hidden && latestDirty && !allowDismiss) {
                        showDiscardConfirm = true
                        false
                    } else {
                        true
                    }
                },
            )

        ModalBottomSheet(
            onDismissRequest = {
                if (latestDirty && !allowDismiss) {
                    showDiscardConfirm = true
                } else {
                    latestOnDismiss()
                }
            },
            sheetState = sheetState,
            shape = if (isMillennium) MaiShape.sheet else BottomSheetDefaults.ExpandedShape,
            containerColor = MaiColor.surface,
            scrimColor = MaiColor.floatShadow,
            dragHandle =
                if (isMillennium) {
                    {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = MaiSpacing.inline, bottom = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            MaiSheetHeatGrille()
                        }
                    }
                } else {
                    null
                },
            modifier = modifier,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .imePadding(),
            ) {
                // 头部区域：标题与操作按钮
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(
                                start = MaiSpacing.page,
                                end = MaiSpacing.page,
                                top = if (isMillennium) MaiSpacing.inline else MaiSpacing.page,
                                bottom = MaiSpacing.inline,
                            ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    MaiText(
                        text = title,
                        role = MaiTextRole.Subtitle,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (headerActions != null) {
                        headerActions()
                    }
                    if (onConfirm != null && confirmLabel != null) {
                        MaiButton(
                            text = confirmLabel,
                            onClick = {
                                if (dismissOnConfirm) {
                                    coroutineScope.launch {
                                        try {
                                            allowDismiss = true
                                            sheetState.hide()
                                        } finally {
                                            onConfirm()
                                        }
                                    }
                                } else {
                                    onConfirm()
                                }
                            },
                            size = MaiButtonSize.Small,
                            enabled = confirmEnabled,
                        )
                    }
                }

                // 内容区域：默认独立滚动，内置 LazyColumn 时关闭外层滚动避免嵌套冲突
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                            .padding(
                                horizontal = MaiSpacing.page,
                                vertical = MaiSpacing.inline,
                            ),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                ) {
                    content()
                }
            }
        }

        if (showDiscardConfirm) {
            MaiDialog(
                title = stringResource(R.string.mai_editor_discard_title),
                text = stringResource(R.string.mai_editor_discard_message),
                confirmLabel = stringResource(R.string.mai_editor_discard_confirm),
                dismissLabel = stringResource(R.string.mai_editor_discard_cancel),
                onConfirm = {
                    showDiscardConfirm = false
                    allowDismiss = true
                    coroutineScope.launch {
                        try {
                            sheetState.hide()
                        } finally {
                            onDismiss()
                        }
                    }
                },
                onDismiss = {
                    showDiscardConfirm = false
                },
            )
        }
    }
}

/**
 * 宽窗口右侧编辑面板。
 */
@Composable
private fun SidePanelEditor(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    confirmLabel: String? = null,
    onConfirm: (() -> Unit)? = null,
    confirmEnabled: Boolean = true,
    dismissOnConfirm: Boolean = true,
    dirty: Boolean = false,
    headerActions: (@Composable RowScope.() -> Unit)? = null,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val motionMedium: Int = MaiMotion.medium
    val motionShort: Int = MaiMotion.short
    val motionEasing = MaiMotion.mediumEasing
    var animatedVisible by remember { mutableStateOf(false) }
    var hasEntered by remember { mutableStateOf(false) }
    var isExiting by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var pendingConfirmOnExit by remember { mutableStateOf(false) }
    val latestDirty: Boolean by rememberUpdatedState(dirty)
    val latestOnDismiss: () -> Unit by rememberUpdatedState(onDismiss)
    val latestOnConfirm: (() -> Unit)? by rememberUpdatedState(onConfirm)

    LaunchedEffect(Unit) {
        animatedVisible = true
    }

    val requestDismiss: () -> Unit = {
        if (!isExiting) {
            if (latestDirty) {
                showDiscardConfirm = true
            } else {
                pendingConfirmOnExit = false
                isExiting = true
                animatedVisible = false
            }
        }
    }

    Dialog(
        onDismissRequest = requestDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val transition = updateTransition(targetState = animatedVisible, label = "SidePanelEditorTransition")

        LaunchedEffect(transition.currentState, transition.targetState, animatedVisible) {
            if (transition.currentState || transition.targetState) {
                hasEntered = true
            }
            if (hasEntered && isExiting && !transition.currentState && !transition.targetState && !animatedVisible) {
                isExiting = false
                val shouldConfirm: Boolean = pendingConfirmOnExit
                pendingConfirmOnExit = false
                val confirmCallback: (() -> Unit)? = latestOnConfirm
                if (shouldConfirm && confirmCallback != null) {
                    confirmCallback()
                } else {
                    latestOnDismiss()
                }
            }
        }

        BoxWithConstraints(
            modifier =
                modifier
                    .fillMaxSize()
                    .imePadding(),
        ) {
            val panelWidth: Dp = minOf(SIDE_PANEL_MAX_WIDTH, maxWidth * SIDE_PANEL_WIDTH_FRACTION)
            // 背景遮罩
            transition.AnimatedVisibility(
                visible = { target -> target },
                enter = fadeIn(tween(durationMillis = motionMedium, easing = motionEasing)),
                exit = fadeOut(tween(durationMillis = motionShort, easing = motionEasing)),
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(MaiColor.floatShadow)
                            .pointerInput(Unit) {
                                detectTapGestures {
                                    requestDismiss()
                                }
                            },
                )
            }

            // 面板主体
            transition.AnimatedVisibility(
                visible = { target -> target },
                enter =
                    slideInHorizontally(
                        initialOffsetX = { fullWidth -> fullWidth },
                        animationSpec = tween(durationMillis = motionMedium, easing = motionEasing),
                    ) + fadeIn(tween(durationMillis = motionMedium, easing = motionEasing)),
                exit =
                    slideOutHorizontally(
                        targetOffsetX = { fullWidth -> fullWidth },
                        animationSpec = tween(durationMillis = motionShort, easing = motionEasing),
                    ) + fadeOut(tween(durationMillis = motionShort, easing = motionEasing)),
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                val sideCorner: Dp = LocalMaiThemeTokens.current.depth.cornerLarge
                val shape: Shape =
                    if (sideCorner == 0.dp) {
                        RectangleShape
                    } else {
                        RoundedCornerShape(topStart = sideCorner, bottomStart = sideCorner)
                    }

                MaiSurface(
                    kind = MaiSurfaceKind.Panel,
                    dock = MaiSurfaceDock.End,
                    shape = shape,
                    modifier =
                        Modifier
                            .width(panelWidth)
                            .fillMaxHeight()
                            .clip(shape)
                            .pointerInput(Unit) { detectTapGestures { } },
                ) {
                    val panelInsets: WindowInsets =
                        WindowInsets.systemBars
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Top + WindowInsetsSides.End + WindowInsetsSides.Bottom)
                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(panelInsets),
                    ) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal = MaiSpacing.page,
                                        vertical = MaiSpacing.inline,
                                    ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                        ) {
                            MaiText(
                                text = title,
                                role = MaiTextRole.Subtitle,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (headerActions != null) {
                                headerActions()
                            }
                            if (onConfirm != null && confirmLabel != null) {
                                MaiButton(
                                    text = confirmLabel,
                                    onClick = {
                                        if (dismissOnConfirm) {
                                            if (!isExiting) {
                                                pendingConfirmOnExit = true
                                                isExiting = true
                                                animatedVisible = false
                                            }
                                        } else {
                                            onConfirm()
                                        }
                                    },
                                    size = MaiButtonSize.Small,
                                    enabled = confirmEnabled,
                                )
                            }
                        }

                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                                    .padding(
                                        horizontal = MaiSpacing.page,
                                        vertical = MaiSpacing.inline,
                                    ),
                            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                        ) {
                            content()
                        }
                    }
                }
            }
        }

        if (showDiscardConfirm) {
            MaiDialog(
                title = stringResource(R.string.mai_editor_discard_title),
                text = stringResource(R.string.mai_editor_discard_message),
                confirmLabel = stringResource(R.string.mai_editor_discard_confirm),
                dismissLabel = stringResource(R.string.mai_editor_discard_cancel),
                onConfirm = {
                    showDiscardConfirm = false
                    pendingConfirmOnExit = false
                    isExiting = true
                    animatedVisible = false
                },
                onDismiss = {
                    showDiscardConfirm = false
                },
            )
        }
    }
}

private val SIDE_PANEL_MAX_WIDTH: Dp = 440.dp
private const val SIDE_PANEL_WIDTH_FRACTION: Float = 0.6f
