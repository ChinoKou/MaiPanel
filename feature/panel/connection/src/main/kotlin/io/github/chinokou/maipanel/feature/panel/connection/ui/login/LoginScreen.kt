package io.github.chinokou.maipanel.feature.panel.connection.ui.login

import android.content.ClipData
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.common.platform.LinkOpener
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.designsystem.component.LocalMaiTopBarLeading
import io.github.chinokou.maipanel.core.designsystem.component.LocalMaiTopBarTrailing
import io.github.chinokou.maipanel.core.designsystem.component.LocalShellManagedTopBarHeight
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactCheckbox
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiFieldLabelPlacement
import io.github.chinokou.maipanel.core.designsystem.component.MaiHighlightState
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiSecretField
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentItem
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.component.maiHighlightBorder
import io.github.chinokou.maipanel.core.designsystem.component.maiOrbitHighlightBorder
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.mascot.MaiMascot
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.core.ui.scanner.MaiQrScannerOverlay
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.core.ui.state.rememberCountdown
import io.github.chinokou.maipanel.core.ui.state.summaryText
import io.github.chinokou.maipanel.feature.panel.connection.R
import io.github.chinokou.maipanel.feature.panel.connection.ui.ConnectionTestTags
import io.github.chinokou.maipanel.feature.panel.connection.ui.component.BridgeInstanceMetaPanel
import io.github.chinokou.maipanel.feature.panel.connection.ui.component.CertificateDetails
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.CertificateUi
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.NetworkFailureUi
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.messageResource
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.textResource
import kotlinx.coroutines.launch
import java.time.Duration

/**
 * 登录一级页（docs/ARCHITECTURE.md §6.3 第 2 条、§10.1）。
 *
 * 顶栏保留应用菜单与通知中心入口；主体划分为「自动登录实例」单槽区与「实例列表」区：
 * - 实例列表右上角提供弹窗形态的「新建连接」入口与统一批量删除入口；
 * - 卡片支持整卡长按拖拽排序及跨区拖入/拖出自动登录槽位、左滑露出右侧删除按钮、原地折叠展开编辑与边缘环绕登录动画。
 */
@Composable
internal fun LoginScreen(
    state: LoginUiState,
    createTokenState: TextFieldState,
    editTokenState: TextFieldState,
    callbacks: LoginCallbacks,
    modifier: Modifier = Modifier,
) {
    val countdown: Duration? by
        rememberCountdown(
            duration = state.retryAfter,
            restartKey = state.attempt,
        )
    val bridgeLoginCountdown: Duration? by
        rememberCountdown(
            duration = state.bridgeLoginRetryAfter,
            restartKey = state.bridgeLoginAttempt,
        )
    val dragController: InstanceDragController =
        rememberInstanceDragController(otherInstances = state.otherInstances)
    val scrollState = rememberScrollState()
    val trailingAction: (@Composable () -> Unit)? = LocalMaiTopBarTrailing.current
    val managedTopBarHeight: Dp? = LocalShellManagedTopBarHeight.current
    val layoutDirection: LayoutDirection = LocalLayoutDirection.current

    // 监听展开卡片令牌输入变化，用户输入新令牌后立即清除令牌框错误红框动效
    val editTokenText: CharSequence = editTokenState.text
    LaunchedEffect(state.expandedProfileId, editTokenText) {
        if (state.expandedProfileId != null && editTokenText.isNotEmpty()) {
            callbacks.onEditTokenChanged()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        MaiScaffold(
            transparentShell = managedTopBarHeight != null,
            topBar = {
                if (managedTopBarHeight == null) {
                    MaiTopBar(
                        title = "",
                        leading = LocalMaiTopBarLeading.current,
                        actions = { trailingAction?.invoke() },
                    )
                }
            },
        ) { innerPadding ->
            val topInset: Dp = managedTopBarHeight ?: innerPadding.calculateTopPadding()
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(
                            start = innerPadding.calculateStartPadding(layoutDirection),
                            top = topInset,
                            end = innerPadding.calculateEndPadding(layoutDirection),
                            bottom = innerPadding.calculateBottomPadding(),
                        ).verticalScroll(state = scrollState, enabled = dragController.draggingId == null),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .widthIn(max = LOGIN_CONTENT_MAX_WIDTH)
                            .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.field),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.section),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MaiMascot(modifier = Modifier.size(width = 76.dp, height = 56.dp))
                        MaiText(
                            text = stringResource(R.string.connection_login_headline),
                            role = MaiTextRole.Title,
                        )
                    }

                    AnimatedVisibility(
                        visible = state.localWriteFailed,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        CompactLoginFeedbackStrip(
                            text = stringResource(R.string.connection_editor_local_write_failed),
                            highlight = MaiHighlightState.Modified,
                            icon = MaiIcons.Status.warning,
                            tone = MaiTextTone.WarningText,
                        )
                    }

                    // 上区：自动登录实例单槽区（固定高度，杜绝拖拽悬停抽搐）
                    AutoLoginSection(
                        state = state,
                        editTokenState = editTokenState,
                        countdown = countdown,
                        dragController = dragController,
                        callbacks = callbacks,
                    )

                    // 下区：实例列表（标题旁显示数量，右上角提供新建连接弹窗与统一删除管理）
                    InstancesListSection(
                        state = state,
                        editTokenState = editTokenState,
                        countdown = countdown,
                        dragController = dragController,
                        callbacks = callbacks,
                    )

                    Spacer(modifier = Modifier.height(MaiSpacing.section))
                }
            }
        }

        // 新建连接弹窗（扫码器全屏开启期间暂隐弹窗以防遮挡相机）
        if (state.createDialogOpen && !state.scannerOpen) {
            CreateConnectionDialog(
                state = state,
                createTokenState = createTokenState,
                bridgeLoginCountdown = bridgeLoginCountdown,
                callbacks = callbacks,
            )
        }

        // 单删与批量删除统一确认弹窗
        if (state.pendingDeleteProfileIds.isNotEmpty()) {
            val count: Int = state.pendingDeleteProfileIds.size
            MaiDialogContent(
                title =
                    if (count > 1) {
                        stringResource(R.string.connection_profile_batch_delete_title, count)
                    } else {
                        stringResource(R.string.connection_profile_delete_title)
                    },
                onDismiss = callbacks.onDismissDeleteProfiles,
                body = {
                    MaiText(
                        text =
                            if (count > 1) {
                                stringResource(R.string.connection_profile_batch_delete_summary, count)
                            } else {
                                buildString {
                                    if (state.pendingDeleteProfileName.isNotBlank()) {
                                        append("「${state.pendingDeleteProfileName}」\n")
                                    }
                                    append(stringResource(R.string.connection_profile_delete_summary))
                                }
                            },
                        role = MaiTextRole.Body,
                        tone = MaiTextTone.Secondary,
                    )
                },
                buttons = {
                    Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                        MaiButton(
                            text = stringResource(R.string.connection_action_cancel),
                            onClick = callbacks.onDismissDeleteProfiles,
                            style = MaiButtonStyle.Text,
                            size = MaiButtonSize.Small,
                        )
                        MaiButton(
                            text = stringResource(R.string.connection_profile_delete_confirm),
                            onClick = callbacks.onConfirmDeleteProfiles,
                            style = MaiButtonStyle.Danger,
                            size = MaiButtonSize.Small,
                        )
                    }
                },
            )
        }

        // 服务端证书信任确认弹窗
        if (state.certificate != null || state.certificateLoading || state.certificateFailed) {
            CertificateConfirmationDialog(
                certificate = state.certificate,
                loading = state.certificateLoading,
                failed = state.certificateFailed,
                onConfirm = callbacks.onConfirmCertificate,
                onRetry = callbacks.onShowCertificate,
                onDismiss = callbacks.onDismissCertificate,
            )
        }

        // 二维码扫描遮罩
        if (state.scannerOpen) {
            MaiQrScannerOverlay(
                onScanned = callbacks.onQrScanned,
                onDismiss = callbacks.onDismissScanner,
            )
        }
    }
}

/** 上区：自动登录单槽区（空槽采用主题下沉凹槽材质，固定高度不跳变）。 */
@Composable
private fun AutoLoginSection(
    state: LoginUiState,
    editTokenState: TextFieldState,
    countdown: Duration?,
    dragController: InstanceDragController,
    callbacks: LoginCallbacks,
) {
    val hoveringAccept: Boolean = dragController.hoveringAutoSlot
    val slotHighlight: MaiHighlightState =
        if (hoveringAccept) MaiHighlightState.Running else MaiHighlightState.None

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coordinates ->
                    dragController.reportAutoSlotBounds(coordinates.boundsInRoot())
                },
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        MaiText(
            text = stringResource(R.string.connection_login_auto_section_title),
            role = MaiTextRole.Subtitle,
        )

        val autoItem: SavedInstanceUi? = state.autoLoginInstance
        if (autoItem == null) {
            EmptyAutoLoginDropZone(
                highlighted = hoveringAccept,
                modifier = Modifier.testTag(ConnectionTestTags.LOGIN_AUTO_LOGIN),
            )
        } else {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .maiHighlightBorder(highlight = slotHighlight, shape = MaiShape.card),
            ) {
                InteractiveInstanceCardHost(
                    profileId = autoItem.id,
                    inAutoLoginSlot = true,
                    cardClickEnabled = !autoItem.isExpanded && !autoItem.isConnecting,
                    dragEnabled = !state.selectionMode && !autoItem.isExpanded && state.connectingProfileId == null,
                    swipeDeleteEnabled = !state.selectionMode && !autoItem.isExpanded && state.connectingProfileId == null,
                    controller = dragController,
                    onCardClick = { callbacks.onToggleExpandProfile(autoItem.id) },
                    onSetAutoLogin = callbacks.onSetAutoLoginProfile,
                    onReorderOther = callbacks.onReorderOtherInstances,
                    onMoveOutOfAutoLogin = callbacks.onMoveOutOfAutoLogin,
                    onRequestDelete = { callbacks.onRequestDeleteProfile(autoItem.id) },
                ) { isDragging, swipeOpen, onCloseSwipe ->
                    SavedInstanceCard(
                        item = autoItem,
                        inAutoLoginSlot = true,
                        isDragging = isDragging,
                        swipeOpen = swipeOpen,
                        onCloseSwipe = onCloseSwipe,
                        state = state,
                        editTokenState = editTokenState,
                        countdown = countdown,
                        callbacks = callbacks,
                    )
                }
            }
        }
    }
}

/** 未设置自动登录实例时的固定高度下沉凹槽接纳位：使用主题原生 Screen 材质，悬停时仅变色换字且高度恒定。 */
@Composable
private fun EmptyAutoLoginDropZone(
    highlighted: Boolean,
    modifier: Modifier = Modifier,
) {
    val highlightState: MaiHighlightState =
        if (highlighted) MaiHighlightState.Running else MaiHighlightState.None
    MaiSurface(
        kind = MaiSurfaceKind.Screen,
        shape = MaiShape.card,
        modifier =
            modifier
                .fillMaxWidth()
                .height(AUTO_SLOT_FIXED_HEIGHT)
                .maiHighlightBorder(highlight = highlightState, shape = MaiShape.card),
        contentPadding = PaddingValues(horizontal = MaiSpacing.card, vertical = MaiSpacing.inline),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            MaiIcon(
                ref = MaiIcons.Action.play,
                contentDescription = null,
                tint = if (highlighted) MaiColor.accentText else MaiColor.screenTextSecondary,
                modifier = Modifier.size(16.dp),
            )
            MaiText(
                text =
                    stringResource(
                        if (highlighted) {
                            R.string.connection_login_auto_slot_drop_hint
                        } else {
                            R.string.connection_login_auto_slot_empty_hint
                        },
                    ),
                role = MaiTextRole.Caption,
                tone = if (highlighted) MaiTextTone.AccentText else MaiTextTone.ScreenSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** 下区：实例列表（标题旁展示总数，右上角提供「新建连接」弹窗触发键与统一批量删除入口）。 */
@Composable
private fun InstancesListSection(
    state: LoginUiState,
    editTokenState: TextFieldState,
    countdown: Duration?,
    dragController: InstanceDragController,
    callbacks: LoginCallbacks,
) {
    val hoveringRemove: Boolean = dragController.hoveringRemoveFromAutoSlot
    val visibleOthers: List<SavedInstanceUi> = dragController.localOtherItems

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coordinates ->
                    dragController.reportListZoneTop(coordinates.boundsInRoot().top)
                },
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // 左侧：标题 + 紧贴其旁的实例总数胶囊
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MaiText(
                    text = stringResource(R.string.connection_login_instances_section_title),
                    role = MaiTextRole.Subtitle,
                )
                if (state.savedInstances.isNotEmpty()) {
                    MaiTag(
                        text = state.savedInstances.size.toString(),
                        tone = MaiTagTone.Neutral,
                    )
                }
            }

            // 右侧：与模型管理「功能分配」一致的多选交互；正常态展示「多选」与「新建」，多选态平滑切换为「完成」与所选计数/删除
            val motionShort: Int = MaiMotion.short
            AnimatedContent(
                targetState = state.selectionMode,
                transitionSpec = {
                    fadeIn(tween(durationMillis = motionShort)) togetherWith
                        fadeOut(tween(durationMillis = motionShort))
                },
                label = "instanceListToolbarMode",
            ) { inSelectionMode ->
                if (inSelectionMode) {
                    val selectedCount: Int = state.selectedProfileIds.size
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                    ) {
                        MaiButton(
                            text = stringResource(R.string.connection_login_action_multi_select_done),
                            onClick = callbacks.onToggleSelectionMode,
                            style = MaiButtonStyle.Secondary,
                            size = MaiButtonSize.Small,
                        )
                        if (selectedCount > 0) {
                            MaiButton(
                                text = stringResource(R.string.connection_login_action_delete_count, selectedCount),
                                onClick = callbacks.onRequestBatchDelete,
                                style = MaiButtonStyle.Danger,
                                size = MaiButtonSize.Small,
                            )
                        } else {
                            MaiTag(
                                text = stringResource(R.string.connection_login_selected_count, 0),
                                tone = MaiTagTone.Neutral,
                            )
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        if (state.savedInstances.isNotEmpty()) {
                            MaiButton(
                                text = stringResource(R.string.connection_login_action_multi_select),
                                onClick = {
                                    dragController.closeSwipe()
                                    callbacks.onToggleSelectionMode()
                                },
                                style = MaiButtonStyle.Secondary,
                                size = MaiButtonSize.Small,
                                enabled = state.connectingProfileId == null,
                            )
                        }
                        MaiButton(
                            text = stringResource(R.string.connection_login_new_action),
                            onClick = {
                                dragController.closeSwipe()
                                callbacks.onOpenCreateDialog()
                            },
                            style = if (state.savedInstances.isEmpty()) MaiButtonStyle.Primary else MaiButtonStyle.Secondary,
                            size = MaiButtonSize.Small,
                            enabled = state.connectingProfileId == null,
                            icon = MaiIcons.Action.add,
                            modifier = Modifier.testTag(ConnectionTestTags.HISTORY_NEW),
                        )
                    }
                }
            }
        }

        // 从自动登录槽位向下拖出时在列表外框给柔和接纳提示，不改变页面高度
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(
                        if (hoveringRemove) {
                            Modifier.maiHighlightBorder(highlight = MaiHighlightState.Modified, shape = MaiShape.card)
                        } else {
                            Modifier
                        },
                    ),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            if (visibleOthers.isEmpty() && state.autoLoginInstance == null) {
                MaiRecessedCard(contentPadding = PaddingValues(MaiSpacing.field)) {
                    MaiText(
                        text = stringResource(R.string.connection_login_instances_empty_hint),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
            } else {
                visibleOthers.forEach { item ->
                    key(item.id) {
                        InteractiveInstanceCardHost(
                            profileId = item.id,
                            inAutoLoginSlot = false,
                            cardClickEnabled = !item.isExpanded && !item.isConnecting,
                            dragEnabled = !state.selectionMode && !item.isExpanded && state.connectingProfileId == null,
                            swipeDeleteEnabled = !state.selectionMode && !item.isExpanded && state.connectingProfileId == null,
                            controller = dragController,
                            onCardClick = { callbacks.onToggleExpandProfile(item.id) },
                            onSetAutoLogin = callbacks.onSetAutoLoginProfile,
                            onReorderOther = callbacks.onReorderOtherInstances,
                            onMoveOutOfAutoLogin = callbacks.onMoveOutOfAutoLogin,
                            onRequestDelete = { callbacks.onRequestDeleteProfile(item.id) },
                        ) { isDragging, swipeOpen, onCloseSwipe ->
                            SavedInstanceCard(
                                item = item,
                                inAutoLoginSlot = false,
                                isDragging = isDragging,
                                swipeOpen = swipeOpen,
                                onCloseSwipe = onCloseSwipe,
                                state = state,
                                editTokenState = editTokenState,
                                countdown = countdown,
                                callbacks = callbacks,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 右上角按钮触发的「新建连接」弹窗：支持地址直连与隧道桥接两类模式，均要求填写访问令牌方可保存。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateConnectionDialog(
    state: LoginUiState,
    createTokenState: TextFieldState,
    bridgeLoginCountdown: Duration?,
    callbacks: LoginCallbacks,
) {
    val canSaveForm: Boolean = state.createMode == LoginMode.Direct || state.awaitingBridgeLogin
    val isBusy: Boolean =
        state.createSaving ||
            state.pairingStep == BridgePairingStepUi.VerifyingLogin ||
            state.connectingProfileId != null
    val isPairingRunning: Boolean = state.pairingStep != null

    val dialogButtons: (@Composable () -> Unit)? =
        when {
            canSaveForm -> {
                {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        MaiButton(
                            text = stringResource(R.string.connection_login_action_save_only),
                            onClick = {
                                if (state.createMode == LoginMode.Direct) {
                                    callbacks.onSaveNewDirect(false)
                                } else {
                                    callbacks.onCompleteBridgePairing(false)
                                }
                            },
                            style = MaiButtonStyle.Secondary,
                            size = MaiButtonSize.Small,
                            enabled = !isBusy && bridgeLoginCountdown == null,
                        )
                        MaiButton(
                            text = stringResource(R.string.connection_login_action_save_and_login),
                            onClick = {
                                if (state.createMode == LoginMode.Direct) {
                                    callbacks.onSaveNewDirect(true)
                                } else {
                                    callbacks.onCompleteBridgePairing(true)
                                }
                            },
                            style = MaiButtonStyle.Primary,
                            size = MaiButtonSize.Small,
                            enabled = !isBusy && bridgeLoginCountdown == null,
                            modifier = Modifier.testTag(ConnectionTestTags.LOGIN_SUBMIT),
                        )
                    }
                }
            }

            state.pairingStep != null -> {
                {
                    MaiButton(
                        text = stringResource(R.string.connection_bridge_cancel_pairing),
                        onClick = callbacks.onCancelBridgePairing,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                    )
                }
            }

            state.pendingPairFingerprintShort != null -> {
                {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        MaiButton(
                            text = stringResource(R.string.connection_bridge_reenter),
                            onClick = callbacks.onClearPendingPairing,
                            style = MaiButtonStyle.Text,
                            size = MaiButtonSize.Small,
                        )
                        MaiButton(
                            text = stringResource(R.string.connection_bridge_confirm_action),
                            onClick = callbacks.onConfirmPairing,
                            style = MaiButtonStyle.Primary,
                            size = MaiButtonSize.Small,
                        )
                    }
                }
            }

            else -> {
                null
            }
        }

    MaiDialogContent(
        title = stringResource(R.string.connection_login_new_card_title),
        onDismiss = {
            if (!isPairingRunning) {
                callbacks.onDismissCreateDialog()
            }
        },
        body = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = CREATE_DIALOG_BODY_MAX_HEIGHT)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                MaiSegmentedBar(
                    items =
                        listOf(
                            MaiSegmentItem(
                                id = LoginMode.Direct.name,
                                label = stringResource(R.string.connection_mode_direct),
                            ),
                            MaiSegmentItem(
                                id = LoginMode.Bridge.name,
                                label = stringResource(R.string.connection_mode_bridge),
                            ),
                        ),
                    selectedId = state.createMode.name,
                    onSelect = { id -> callbacks.onCreateModeChange(LoginMode.valueOf(id)) },
                )

                when (state.createMode) {
                    LoginMode.Direct -> {
                        CreateDirectFormBody(
                            state = state,
                            createTokenState = createTokenState,
                            callbacks = callbacks,
                        )
                    }

                    LoginMode.Bridge -> {
                        CreateBridgeFormBody(
                            state = state,
                            createTokenState = createTokenState,
                            countdown = bridgeLoginCountdown,
                            callbacks = callbacks,
                        )
                    }
                }
            }
        },
        buttons = dialogButtons,
    )
}

/** 新建连接弹窗——地址直连表单区。 */
@Composable
private fun CreateDirectFormBody(
    state: LoginUiState,
    createTokenState: TextFieldState,
    callbacks: LoginCallbacks,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
        MaiTextField(
            value = state.createDisplayName,
            onValueChange = callbacks.onCreateDisplayNameChange,
            label = stringResource(R.string.connection_editor_display_name),
            helperText = stringResource(R.string.connection_editor_display_name_helper),
            errorText = state.createDisplayNameError?.let { error -> stringResource(error.textResource()) },
            placeholder = stringResource(R.string.connection_login_name_placeholder),
            labelPlacement = MaiFieldLabelPlacement.Above,
            modifier = Modifier.testTag(ConnectionTestTags.LOGIN_NAME),
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            MaiTextField(
                value = state.createAddress,
                onValueChange = callbacks.onCreateAddressChange,
                onFocusChange = { focused ->
                    if (!focused) {
                        callbacks.onCreateAddressFocusLost()
                    }
                },
                label = stringResource(R.string.connection_editor_address),
                warningText =
                    if (state.createCleartext && state.createAddressError == null) {
                        stringResource(R.string.connection_login_cleartext_warning)
                    } else {
                        null
                    },
                errorText = state.createAddressError?.let { error -> stringResource(error.textResource()) },
                placeholder = stringResource(R.string.connection_login_address_placeholder),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                labelPlacement = MaiFieldLabelPlacement.Above,
                modifier = Modifier.testTag(ConnectionTestTags.LOGIN_ADDRESS),
            )
            if (state.createCleartext && state.createAddressError == null) {
                HttpDirectSwitchToBridgeHint(
                    onSwitchToBridge = { callbacks.onCreateModeChange(LoginMode.Bridge) },
                )
            }
        }
        MaiSecretField(
            state = createTokenState,
            label = stringResource(R.string.connection_login_token_label),
            placeholder = stringResource(R.string.connection_login_token_placeholder),
            errorText = state.createTokenError?.let { error -> stringResource(error.textResource()) },
            labelPlacement = MaiFieldLabelPlacement.Above,
            modifier = Modifier.testTag(ConnectionTestTags.LOGIN_TOKEN),
        )
    }
}

/** 新建连接弹窗——隧道桥接表单区（技术原理与插件安装要求 -> 扫码/粘贴 -> 确认 -> 一体化握手 -> 阶段 2 输入令牌）。 */
@Composable
private fun CreateBridgeFormBody(
    state: LoginUiState,
    createTokenState: TextFieldState,
    countdown: Duration?,
    callbacks: LoginCallbacks,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var clipboardEmptyHint: Boolean by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
        when {
            state.awaitingBridgeLogin -> {
                BridgePairingVisualCard(
                    step = state.pairingStep,
                    awaitingLogin = true,
                    hostName = state.pendingBridgeServerName,
                    certFingerprintShort = state.pendingBridgeFingerprintShort,
                    deviceId = state.pendingBridgeDeviceId,
                )
                MaiTextField(
                    value = state.createBridgeDisplayName,
                    onValueChange = callbacks.onCreateBridgeDisplayNameChange,
                    label = stringResource(R.string.connection_bridge_instance_name_label),
                    errorText = state.createBridgeDisplayNameError?.let { err -> stringResource(err.textResource()) },
                    placeholder = state.pendingBridgeServerName,
                    labelPlacement = MaiFieldLabelPlacement.Above,
                )
                MaiSecretField(
                    state = createTokenState,
                    label = stringResource(R.string.connection_login_token_label),
                    placeholder = stringResource(R.string.connection_login_token_placeholder),
                    errorText =
                        state.createTokenError?.let { error -> stringResource(error.textResource()) }
                            ?: state.bridgeLoginTokenError,
                    errorPulse = state.bridgeLoginTokenError != null || state.createTokenError != null,
                    labelPlacement = MaiFieldLabelPlacement.Above,
                    modifier = Modifier.testTag(ConnectionTestTags.LOGIN_TOKEN),
                )
                countdown?.let { remaining ->
                    MaiBanner(
                        title = stringResource(R.string.connection_login_rate_limited, countdownSeconds(remaining)),
                        status = MaiStatus.Warning,
                    )
                }
            }

            state.pairingStep != null -> {
                BridgePairingVisualCard(
                    step = state.pairingStep,
                    awaitingLogin = false,
                    hostName = null,
                    certFingerprintShort = state.pendingPairFingerprintShort,
                    deviceId = null,
                )
            }

            state.pendingPairFingerprintShort != null -> {
                MaiRecessedCard(contentPadding = PaddingValues(MaiSpacing.listItem)) {
                    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                        MaiText(
                            text = stringResource(R.string.connection_bridge_confirm_title),
                            role = MaiTextRole.Subtitle,
                        )
                        MaiText(
                            text = "${stringResource(R.string.connection_bridge_cert_fp_label)}：${state.pendingPairFingerprintShort}",
                            role = MaiTextRole.Code,
                            tone = MaiTextTone.Secondary,
                        )
                        state.pendingPairPeersSummary?.takeIf(String::isNotBlank)?.let { peers ->
                            MaiText(
                                text = "${stringResource(R.string.connection_bridge_peers_label)}：\n$peers",
                                role = MaiTextRole.Code,
                                tone = MaiTextTone.Secondary,
                            )
                        }
                    }
                }
                state.pairingErrorMessage?.let { errorText ->
                    MaiBanner(title = errorText, status = MaiStatus.Danger)
                }
            }

            else -> {
                BridgeIntroCard()
                MaiButton(
                    text = stringResource(R.string.connection_bridge_scan_qr),
                    onClick = {
                        clipboardEmptyHint = false
                        callbacks.onOpenScanner()
                    },
                    style = MaiButtonStyle.Primary,
                    modifier = Modifier.fillMaxWidth(),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MaiText(
                        text = stringResource(R.string.connection_bridge_code_label),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                        modifier = Modifier.padding(start = MaiSpacing.card),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                    ) {
                        MaiTextField(
                            value = state.pairingCodeInput,
                            onValueChange = {
                                clipboardEmptyHint = false
                                callbacks.onPairingCodeInputChange(it)
                            },
                            label = stringResource(R.string.connection_bridge_code_label),
                            placeholder = stringResource(R.string.connection_bridge_code_placeholder),
                            errorPulse = state.pairingCodeError,
                            labelPlacement = MaiFieldLabelPlacement.Above,
                            showLabel = false,
                            modifier = Modifier.weight(1f),
                        )
                        MaiButton(
                            text = stringResource(R.string.connection_bridge_paste_short),
                            onClick = {
                                scope.launch {
                                    val clip: ClipData? = clipboard.getClipEntry()?.clipData
                                    val text: String =
                                        if (clip != null && clip.itemCount > 0) {
                                            clip
                                                .getItemAt(0)
                                                .text
                                                ?.toString()
                                                .orEmpty()
                                                .trim()
                                        } else {
                                            ""
                                        }
                                    if (text.isEmpty()) {
                                        clipboardEmptyHint = true
                                    } else {
                                        clipboardEmptyHint = false
                                        callbacks.onPastePairingCode(text)
                                    }
                                }
                            },
                            style = MaiButtonStyle.Secondary,
                            size = MaiButtonSize.Medium,
                        )
                    }
                    val pairingInputError: String? =
                        when {
                            state.pairingCodeError -> stringResource(R.string.connection_bridge_code_invalid)
                            clipboardEmptyHint -> stringResource(R.string.connection_bridge_clipboard_empty)
                            else -> null
                        }
                    if (pairingInputError != null) {
                        MaiText(
                            text = pairingInputError,
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.DangerText,
                            modifier = Modifier.padding(start = MaiSpacing.card),
                        )
                    }
                }
                if (state.pairingCodeInput.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        MaiButton(
                            text = stringResource(R.string.connection_bridge_code_parse),
                            onClick = callbacks.onParsePairingCode,
                            style = MaiButtonStyle.Secondary,
                            size = MaiButtonSize.Small,
                        )
                    }
                }
                state.pairingErrorMessage?.let { errorText ->
                    MaiBanner(title = errorText, status = MaiStatus.Danger)
                }
            }
        }
    }
}

/**
 * 单个已保存实例卡片：
 * - 无左侧摇杆图标与实例名前导圆圈、无「直连」标签、无右上角删除键，给实例名与地址留出最大空间；
 * - 仅隧道桥接实例在名称旁标注紧凑「隧道桥」标签；
 * - 右侧为紧凑「登录」键帽（展开态切换为「保存」）与 16dp 旋转折叠箭头（同 `MaiFoldCard`）；
 * - 整卡外缘在登录中呈现环绕扫光动画（不改变高度），出错时保持红色外框并在展开态对具体错误字段做红框动效。
 */
@Composable
private fun SavedInstanceCard(
    item: SavedInstanceUi,
    inAutoLoginSlot: Boolean,
    isDragging: Boolean,
    swipeOpen: Boolean,
    onCloseSwipe: () -> Unit,
    state: LoginUiState,
    editTokenState: TextFieldState,
    countdown: Duration?,
    callbacks: LoginCallbacks,
) {
    val isConnecting: Boolean = item.isConnecting
    val hasError: Boolean = state.errorProfileId == item.id
    val anyConnecting: Boolean = state.connectingProfileId != null
    val isSelected: Boolean = item.id in state.selectedProfileIds
    val chevronRotation: Float by animateFloatAsState(
        targetValue = if (item.isExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = MaiMotion.medium, easing = MaiMotion.mediumEasing),
        label = "instanceCardChevron",
    )

    val pinLabel: String =
        stringResource(
            if (inAutoLoginSlot) {
                R.string.connection_login_auto_action_unpin
            } else {
                R.string.connection_login_auto_action_pin
            },
        )
    val deleteLabel: String = stringResource(R.string.connection_action_delete)
    val a11yActions: List<CustomAccessibilityAction> =
        listOf(
            CustomAccessibilityAction(pinLabel) {
                callbacks.onSetAutoLoginProfile(if (inAutoLoginSlot) null else item.id)
                true
            },
            CustomAccessibilityAction(deleteLabel) {
                callbacks.onRequestDeleteProfile(item.id)
                true
            },
        )

    val cardModifier: Modifier =
        Modifier
            .fillMaxWidth()
            .testTag(ConnectionTestTags.HISTORY_ITEM_PREFIX + item.id)
            .semantics { customActions = a11yActions }
            .then(
                when {
                    isConnecting -> {
                        Modifier.maiOrbitHighlightBorder(
                            active = true,
                            shape = MaiShape.card,
                            accentColor = MaiColor.accent,
                        )
                    }

                    isDragging -> {
                        Modifier.maiHighlightBorder(
                            highlight = MaiHighlightState.Running,
                            shape = MaiShape.card,
                        )
                    }

                    hasError -> {
                        Modifier.maiHighlightBorder(
                            highlight = MaiHighlightState.Error,
                            shape = MaiShape.card,
                        )
                    }

                    else -> {
                        Modifier
                    }
                },
            )

    MaiCard(
        modifier = cardModifier,
        accentColor =
            when {
                inAutoLoginSlot -> MaiColor.accent
                item.isBridge -> MaiColor.info
                else -> null
            },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                if (state.selectionMode) {
                    MaiCompactCheckbox(
                        checked = isSelected,
                        onCheckedChange = { callbacks.onToggleSelectProfile(item.id) },
                        contentDescription = item.displayName,
                        compactSize = true,
                    )
                }

                // 主体信息区：折叠态与多选态由外层整卡手势统一承接点击/左滑/长按拖拽，展开态点此收起编辑
                val headerClickModifier: Modifier =
                    if (item.isExpanded) {
                        Modifier.clickable(
                            enabled = !isConnecting,
                            role = Role.Button,
                            onClick = { callbacks.onToggleExpandProfile(item.id) },
                        )
                    } else {
                        Modifier
                    }
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .then(headerClickModifier),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    MaiText(
                        text = item.displayName,
                        role = MaiTextRole.Subtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.isBridge) {
                        MaiTag(
                            text = stringResource(R.string.connection_badge_bridge),
                            tone = MaiTagTone.Status(MaiStatus.Info),
                        )
                    } else {
                        MaiText(
                            text = item.address,
                            role = MaiTextRole.Code,
                            tone = MaiTextTone.Secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // 右侧操作区（管理态隐藏）：连接中提供即时「取消」按钮；收起态空闲时显示「登录」+ 折叠箭头
                if (!state.selectionMode) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isConnecting) {
                            MaiButton(
                                text = stringResource(R.string.connection_action_cancel),
                                onClick = callbacks.onCancelLogin,
                                style = MaiButtonStyle.Secondary,
                                size = MaiButtonSize.Small,
                                enabled = true,
                            )
                        } else if (!item.isExpanded) {
                            MaiButton(
                                text = stringResource(R.string.connection_login_action_login),
                                onClick = {
                                    if (swipeOpen) {
                                        onCloseSwipe()
                                    } else {
                                        callbacks.onLoginProfile(item.id)
                                    }
                                },
                                style = MaiButtonStyle.Primary,
                                size = MaiButtonSize.Small,
                                enabled = !anyConnecting && (countdown == null || !hasError),
                            )
                        }
                        Box(
                            modifier =
                                Modifier
                                    .size(FOLD_ICON_HIT_SIZE)
                                    .clip(MaiShape.field)
                                    .clickable(
                                        enabled = !isConnecting,
                                        role = Role.Button,
                                        onClick = {
                                            if (swipeOpen) {
                                                onCloseSwipe()
                                            } else {
                                                callbacks.onToggleExpandProfile(item.id)
                                            }
                                        },
                                    ),
                            contentAlignment = Alignment.Center,
                        ) {
                            MaiIcon(
                                ref = MaiIcons.Navigation.expand,
                                contentDescription = null,
                                tint = MaiColor.contentSecondary,
                                modifier = Modifier.size(FOLD_ICON_SIZE).rotate(chevronRotation),
                            )
                        }
                    }
                }
            }

            // 失败卡片内联轻量诊断提示（登录进行中不插入额外区块，常规失败定时自动收起）
            val showCardFeedback: Boolean =
                hasError &&
                    !isConnecting &&
                    !state.selectionMode &&
                    hasInstanceCardFeedbackContent(state = state, countdown = countdown)
            AnimatedVisibility(
                visible = showCardFeedback,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                InstanceCardErrorFeedback(
                    state = state,
                    countdown = countdown,
                    callbacks = callbacks,
                )
            }

            if (!item.hasSavedToken && !item.isExpanded && !state.selectionMode) {
                MaiText(
                    text = stringResource(R.string.connection_login_card_token_missing_hint),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.WarningText,
                )
            }

            // 原地折叠展开编辑面板
            AnimatedVisibility(
                visible = item.isExpanded && !state.selectionMode,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                ExpandedInstanceEditorBody(
                    state = state,
                    hasCardError = hasError,
                    editTokenState = editTokenState,
                    callbacks = callbacks,
                )
            }
        }
    }
}

/** 已有实例原地展开后的内联编辑表单：右下角与新建弹窗统一为「保存」与「保存并登录」。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpandedInstanceEditorBody(
    state: LoginUiState,
    hasCardError: Boolean,
    editTokenState: TextFieldState,
    callbacks: LoginCallbacks,
) {
    val addressErrorPulse: Boolean =
        !state.editIsBridge &&
            (state.editAddressError != null || (hasCardError && state.errorField == InstanceErrorField.Address))
    val tokenErrorPulse: Boolean =
        state.editTokenError != null || (hasCardError && state.errorField == InstanceErrorField.Token)

    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
        MaiDivider()
        if (state.editIsBridge) {
            BridgeInstanceMetaPanel(
                deviceId = state.editBridgeDeviceId,
                peers = state.editBridgePeers,
            )
        }
        MaiTextField(
            value = state.editDisplayName,
            onValueChange = callbacks.onEditDisplayNameChange,
            label = stringResource(R.string.connection_editor_display_name),
            errorText = state.editDisplayNameError?.let { error -> stringResource(error.textResource()) },
            labelPlacement = MaiFieldLabelPlacement.Above,
        )
        if (!state.editIsBridge) {
            MaiTextField(
                value = state.editAddress,
                onValueChange = callbacks.onEditAddressChange,
                onFocusChange = { focused ->
                    if (!focused) {
                        callbacks.onEditAddressFocusLost()
                    }
                },
                label = stringResource(R.string.connection_editor_address),
                warningText =
                    if (state.editCleartext && state.editAddressError == null && !addressErrorPulse) {
                        stringResource(R.string.connection_login_cleartext_warning)
                    } else {
                        null
                    },
                errorText = state.editAddressError?.let { error -> stringResource(error.textResource()) },
                errorPulse = addressErrorPulse,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                labelPlacement = MaiFieldLabelPlacement.Above,
            )
        }
        MaiSecretField(
            state = editTokenState,
            label = stringResource(R.string.connection_login_token_label),
            placeholder =
                stringResource(
                    if (state.editHasSavedToken) {
                        R.string.connection_login_card_token_saved_placeholder
                    } else {
                        R.string.connection_login_token_placeholder
                    },
                ),
            errorText = state.editTokenError?.let { error -> stringResource(error.textResource()) },
            errorPulse = tokenErrorPulse,
            labelPlacement = MaiFieldLabelPlacement.Above,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            MaiButton(
                text = stringResource(R.string.connection_login_action_save_only),
                onClick = { callbacks.onSaveExpandedProfile(false) },
                style = MaiButtonStyle.Secondary,
                size = MaiButtonSize.Small,
                enabled = !state.editSaving && state.connectingProfileId == null,
                loading = state.editSaving,
            )
            MaiButton(
                text = stringResource(R.string.connection_login_action_save_and_login),
                onClick = { callbacks.onSaveExpandedProfile(true) },
                style = MaiButtonStyle.Primary,
                size = MaiButtonSize.Small,
                enabled = !state.editSaving && state.connectingProfileId == null,
            )
        }
    }
}

private fun hasInstanceCardFeedbackContent(
    state: LoginUiState,
    countdown: Duration?,
): Boolean =
    countdown != null ||
        state.submitState is SubmitState.Failed ||
        !state.sessionMessage.isNullOrBlank() ||
        state.notice != null

/** 失败实例卡片内的轻量内联提示条（参照模型管理下沉子卡片风格，无需显式关闭按钮）。 */
@Composable
private fun InstanceCardErrorFeedback(
    state: LoginUiState,
    countdown: Duration?,
    callbacks: LoginCallbacks,
) {
    val resources = LocalResources.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        countdown?.let { remaining ->
            CompactLoginFeedbackStrip(
                text = stringResource(R.string.connection_login_rate_limited, countdownSeconds(remaining)),
                highlight = MaiHighlightState.Modified,
                icon = MaiIcons.Status.warning,
                tone = MaiTextTone.WarningText,
            )
        }
        val submitFailed: SubmitState.Failed? = state.submitState as? SubmitState.Failed
        val suppressDuplicateRateLimit: Boolean =
            countdown != null && submitFailed?.error is ApiError.RateLimited
        if (submitFailed != null && !suppressDuplicateRateLimit) {
            val detail: String = submitFailed.error.summaryText(resources)
            if (detail.isNotBlank()) {
                CompactLoginFeedbackStrip(
                    text = detail,
                    highlight = MaiHighlightState.Error,
                    icon = MaiIcons.Status.error,
                    tone = MaiTextTone.DangerText,
                )
            }
        } else if (submitFailed == null && !state.sessionMessage.isNullOrBlank()) {
            CompactLoginFeedbackStrip(
                text = state.sessionMessage,
                highlight = MaiHighlightState.Error,
                icon = MaiIcons.Status.error,
                tone = MaiTextTone.DangerText,
            )
        }
        when (val notice: ConnectionNoticeUi? = state.notice) {
            is ConnectionNoticeUi.Unreachable -> {
                val isCertError: Boolean = notice.failure == NetworkFailureUi.UntrustedCertificate
                CompactLoginFeedbackStrip(
                    text =
                        stringResource(
                            notice.failure?.messageResource() ?: R.string.connection_gate_unreachable_unknown,
                        ),
                    highlight = MaiHighlightState.Error,
                    icon = MaiIcons.Status.error,
                    tone = MaiTextTone.DangerText,
                    actionLabel =
                        if (isCertError) stringResource(R.string.connection_action_view_certificate) else null,
                    onAction = if (isCertError) callbacks.onShowCertificate else null,
                )
            }

            ConnectionNoticeUi.NotMaiBot -> {
                CompactLoginFeedbackStrip(
                    text =
                        "${stringResource(R.string.connection_gate_not_maibot_title)} · " +
                            stringResource(R.string.connection_gate_not_maibot_body),
                    highlight = MaiHighlightState.Error,
                    icon = MaiIcons.Status.error,
                    tone = MaiTextTone.DangerText,
                )
            }

            is ConnectionNoticeUi.Incompatible -> {
                CompactLoginFeedbackStrip(
                    text =
                        stringResource(
                            R.string.connection_gate_incompatible_body,
                            notice.serverVersion,
                            notice.minSupported,
                            notice.maxSupported,
                        ),
                    highlight = MaiHighlightState.Error,
                    icon = MaiIcons.Status.error,
                    tone = MaiTextTone.DangerText,
                )
            }

            ConnectionNoticeUi.LocalNetworkPermissionRequired -> {
                CompactLoginFeedbackStrip(
                    text = stringResource(R.string.connection_gate_local_network_title),
                    highlight = MaiHighlightState.Modified,
                    icon = MaiIcons.Status.warning,
                    tone = MaiTextTone.WarningText,
                    actionLabel = stringResource(R.string.connection_gate_local_network_action),
                    onAction = callbacks.onRequestLocalNetworkPermission,
                )
            }

            null -> {}
        }
    }
}

/** 紧凑单条诊断反馈卡片，图标 + 摘要文字，必要时在右侧提供紧凑内联操作按钮。 */
@Composable
private fun CompactLoginFeedbackStrip(
    text: String,
    highlight: MaiHighlightState,
    icon: MaiIconRef,
    tone: MaiTextTone,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val iconTint =
        when (tone) {
            MaiTextTone.WarningText -> MaiColor.warningText
            else -> MaiColor.dangerText
        }
    MaiRecessedCard(
        highlight = highlight,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MaiIcon(
                ref = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(15.dp),
            )
            MaiText(
                text = text,
                role = MaiTextRole.Caption,
                tone = tone,
                modifier = Modifier.weight(1f),
            )
            if (actionLabel != null && onAction != null) {
                MaiButton(
                    text = actionLabel,
                    onClick = onAction,
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                )
            }
        }
    }
}

@Composable
private fun CertificateConfirmationDialog(
    certificate: CertificateUi?,
    loading: Boolean,
    failed: Boolean,
    onConfirm: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    MaiDialogContent(
        title = stringResource(R.string.connection_login_certificate_title),
        onDismiss = onDismiss,
        body = {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                when {
                    loading -> {
                        MaiText(
                            text = stringResource(R.string.connection_login_certificate_loading),
                            role = MaiTextRole.Body,
                            tone = MaiTextTone.Secondary,
                        )
                    }

                    failed -> {
                        MaiBanner(
                            title = stringResource(R.string.connection_login_certificate_failed),
                            status = MaiStatus.Warning,
                        )
                    }

                    certificate != null -> {
                        MaiText(
                            text = stringResource(R.string.connection_login_certificate_hint),
                            role = MaiTextRole.Body,
                            tone = MaiTextTone.Secondary,
                        )
                        CertificateDetails(certificate = certificate)
                    }
                }
            }
        },
        buttons = {
            Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                MaiButton(
                    text = stringResource(R.string.connection_action_close),
                    onClick = onDismiss,
                    style = MaiButtonStyle.Text,
                    size = MaiButtonSize.Small,
                )
                if (failed) {
                    MaiButton(
                        text = stringResource(R.string.connection_login_certificate_retry),
                        onClick = onRetry,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                    )
                } else if (certificate != null && certificate.hostMatches) {
                    MaiButton(
                        text = stringResource(R.string.connection_login_certificate_confirm),
                        onClick = onConfirm,
                        style = MaiButtonStyle.Primary,
                        size = MaiButtonSize.Small,
                    )
                }
            }
        },
    )
}

private fun countdownSeconds(remaining: Duration): Long = ((remaining.toMillis() + 999L) / 1000L).coerceAtLeast(1L)

private val LOGIN_CONTENT_MAX_WIDTH = 520.dp
private val AUTO_SLOT_FIXED_HEIGHT = 60.dp
private val CREATE_DIALOG_BODY_MAX_HEIGHT = 440.dp
private val FOLD_ICON_SIZE = 16.dp
private val FOLD_ICON_HIT_SIZE = 28.dp

@MaiPreviews
@Composable
private fun LoginScreenPreview() {
    val opener: LinkOpener = remember { LinkOpener { LinkResult.Opened } }
    CompositionLocalProvider(LocalLinkOpener provides opener) {
        MaiPreviewSurface {
            LoginScreen(
                state =
                    LoginUiState(
                        savedInstances =
                            listOf(
                                SavedInstanceUi(
                                    id = "p1",
                                    displayName = "远程测试实例",
                                    address = "wss://relay.example.invalid",
                                    autoLogin = true,
                                    isBridge = true,
                                    deviceId = "maipanel-0123456789ab",
                                ),
                                SavedInstanceUi(
                                    id = "p2",
                                    displayName = "测试服 MaiBot",
                                    address = "https://maibot.example.invalid:8001",
                                    isBridge = false,
                                ),
                            ),
                        autoLoginInstance =
                            SavedInstanceUi(
                                id = "p1",
                                displayName = "远程测试实例",
                                address = "wss://relay.example.invalid",
                                autoLogin = true,
                                isBridge = true,
                                deviceId = "maipanel-0123456789ab",
                            ),
                        otherInstances =
                            listOf(
                                SavedInstanceUi(
                                    id = "p2",
                                    displayName = "测试服 MaiBot",
                                    address = "https://maibot.example.invalid:8001",
                                    isBridge = false,
                                ),
                            ),
                    ),
                createTokenState = remember { TextFieldState() },
                editTokenState = remember { TextFieldState() },
                callbacks = LoginCallbacks(),
            )
        }
    }
}
