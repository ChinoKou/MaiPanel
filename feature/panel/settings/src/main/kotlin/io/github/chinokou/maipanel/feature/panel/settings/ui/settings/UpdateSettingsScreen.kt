package io.github.chinokou.maipanel.feature.panel.settings.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.common.update.AppUpdateChannel
import io.github.chinokou.maipanel.core.common.update.MirrorProbeResult
import io.github.chinokou.maipanel.core.common.update.UpdateMirror
import io.github.chinokou.maipanel.core.data.panel.settings.DefaultUpdateMirrors
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiHighlightState
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiSettingSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusLed
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.reorder.MaiDragHandleGrip
import io.github.chinokou.maipanel.core.ui.reorder.MaiReorderableColumn
import io.github.chinokou.maipanel.core.ui.reorder.MaiSwipeRevealCard
import io.github.chinokou.maipanel.feature.panel.settings.R

/** 自动更新设置页回调集合。 */
internal class UpdateSettingsCallbacks(
    val onAutoCheckChange: (Boolean) -> Unit,
    val onChannelSelect: (AppUpdateChannel) -> Unit,
    val onSaveMirror: (existingId: String?, name: String, urlPrefix: String) -> Boolean,
    val onDeleteMirror: (String) -> Unit,
    val onReorderMirrors: (List<String>) -> Unit,
    val onMoveMirrorUp: (String) -> Unit,
    val onMoveMirrorDown: (String) -> Unit,
    val onResetMirrors: () -> Unit,
    val onProbeAllMirrors: () -> Unit,
    val onProbeMirror: (String) -> Unit,
    val onClearFormError: () -> Unit,
)

/** 自动更新设置页 Route。 */
@Composable
internal fun UpdateSettingsRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: UpdateSettingsViewModel = hiltViewModel(),
) {
    val state: UpdateSettingsUiState by viewModel.state.collectAsStateWithLifecycle()
    val callbacks =
        remember(viewModel) {
            UpdateSettingsCallbacks(
                onAutoCheckChange = viewModel::setAutoCheckEnabled,
                onChannelSelect = viewModel::setChannel,
                onSaveMirror = viewModel::saveMirror,
                onDeleteMirror = viewModel::deleteMirror,
                onReorderMirrors = viewModel::reorderMirrors,
                onMoveMirrorUp = viewModel::moveMirrorUp,
                onMoveMirrorDown = viewModel::moveMirrorDown,
                onResetMirrors = viewModel::resetMirrorsToDefaults,
                onProbeAllMirrors = viewModel::probeAllMirrors,
                onProbeMirror = viewModel::probeMirror,
                onClearFormError = viewModel::clearFormError,
            )
        }
    UpdateSettingsScreen(
        state = state,
        callbacks = callbacks,
        onBack = onBack,
        modifier = modifier,
    )
}

/**
 * 自动更新与 GitHub 镜像源管理页面（docs/ARCHITECTURE.md §8、§11.2）。
 *
 * 按功能分为自动检查开关、更新通道与 GitHub 镜像源三张卡片；镜像源列表采用序号行、
 * 内嵌列表新增按钮、左滑删除、手柄拖拽调序与 15 秒自动淡出的测速反馈。
 */
@Composable
internal fun UpdateSettingsScreen(
    state: UpdateSettingsUiState,
    callbacks: UpdateSettingsCallbacks,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingMirror: UpdateMirror? by remember { mutableStateOf(null) }
    var showAddDialog: Boolean by remember { mutableStateOf(false) }
    var showResetConfirm: Boolean by remember { mutableStateOf(false) }
    var revealedSwipeId: String? by remember { mutableStateOf(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress && revealedSwipeId != null) {
            revealedSwipeId = null
        }
    }

    val channelOptions: List<MaiSegmentedOption> =
        listOf(
            MaiSegmentedOption(
                id = AppUpdateChannel.Stable.name,
                label = stringResource(R.string.settings_update_channel_stable),
            ),
            MaiSegmentedOption(
                id = AppUpdateChannel.Nightly.name,
                label = stringResource(R.string.settings_update_channel_nightly),
            ),
        )

    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.settings_update_title),
                onBack = onBack,
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding),
            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.field),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.section),
        ) {
            item(key = "update-auto-check") {
                MaiCard {
                    MaiSettingSwitch(
                        title = stringResource(R.string.settings_update_auto_check_label),
                        subtitle = stringResource(R.string.settings_update_policy_desc),
                        checked = state.autoCheckEnabled,
                        onCheckedChange = callbacks.onAutoCheckChange,
                        contained = false,
                    )
                }
            }

            item(key = "update-channel") {
                MaiCard(
                    title = stringResource(R.string.settings_update_channel_label),
                    contentSpacing = MaiSpacing.inline,
                ) {
                    MaiSegmentedBar(
                        options = channelOptions,
                        selectedId = state.channel.name,
                        onSelect = { id ->
                            AppUpdateChannel.entries
                                .firstOrNull { entry -> entry.name == id }
                                ?.let(callbacks.onChannelSelect)
                        },
                        compact = true,
                    )
                    MaiText(
                        text =
                            stringResource(
                                if (state.channel == AppUpdateChannel.Nightly) {
                                    R.string.settings_update_channel_nightly_hint
                                } else {
                                    R.string.settings_update_channel_stable_hint
                                },
                            ),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
            }

            item(key = "update-mirrors") {
                MaiCard(
                    title = stringResource(R.string.settings_update_mirrors_title),
                    subtitle = stringResource(R.string.settings_update_mirrors_summary, state.mirrors.size),
                    contentSpacing = MaiSpacing.inline,
                    headerTrailing = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MaiCompactActionButton(
                                icon = MaiIcons.Action.refresh,
                                contentDescription = stringResource(R.string.settings_update_mirror_reset_defaults),
                                enabled = state.canResetMirrors && !state.probingAny,
                                tint = MaiColor.contentSecondary,
                                onClick = {
                                    revealedSwipeId = null
                                    showResetConfirm = true
                                },
                            )
                            MaiCompactActionButton(
                                icon = MaiIcons.Action.test,
                                contentDescription = stringResource(R.string.settings_update_mirror_probe_all),
                                label =
                                    stringResource(
                                        if (state.probingAny) {
                                            R.string.settings_update_mirror_probing_short
                                        } else {
                                            R.string.settings_update_mirror_probe_short
                                        },
                                    ),
                                loading = state.probingAny,
                                tint = MaiColor.accentText,
                                onClick = {
                                    revealedSwipeId = null
                                    callbacks.onProbeAllMirrors()
                                },
                            )
                        }
                    },
                ) {
                    MirrorListAddButton(
                        text = stringResource(R.string.settings_update_mirror_add),
                        onClick = {
                            revealedSwipeId = null
                            callbacks.onClearFormError()
                            showAddDialog = true
                        },
                    )
                    MaiReorderableColumn(
                        scopeKey = "update_mirrors_list",
                        items = state.mirrors,
                        keyOf = UpdateMirror::id,
                        onReorder = callbacks.onReorderMirrors,
                        onMoveUp = callbacks.onMoveMirrorUp,
                        onMoveDown = callbacks.onMoveMirrorDown,
                        itemSpacing = MaiSpacing.inline,
                    ) { index, mirror, dragState ->
                        LaunchedEffect(dragState.anyDragging) {
                            if (dragState.anyDragging && revealedSwipeId != null) {
                                revealedSwipeId = null
                            }
                        }
                        MirrorCompactRow(
                            orderNumber = index + 1,
                            mirror = mirror,
                            probing = mirror.id in state.probingMirrorIds,
                            probe = state.probeResults[mirror.id],
                            swipeRevealed = revealedSwipeId == mirror.id,
                            swipeEnabled = !mirror.isOfficial && !dragState.anyDragging,
                            dragEnabled = dragState.dragEnabled,
                            isDragging = dragState.isDragging,
                            dragHandle = { MaiDragHandleGrip(modifier = dragState.dragHandleModifier) },
                            onSwipeRevealChange = { revealed ->
                                revealedSwipeId =
                                    when {
                                        revealed -> mirror.id
                                        revealedSwipeId == mirror.id -> null
                                        else -> revealedSwipeId
                                    }
                            },
                            onEdit = {
                                if (!mirror.isOfficial) {
                                    callbacks.onClearFormError()
                                    editingMirror = mirror
                                }
                            },
                            onDelete = {
                                revealedSwipeId = null
                                callbacks.onDeleteMirror(mirror.id)
                            },
                            onProbeSingle = { callbacks.onProbeMirror(mirror.id) },
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        MirrorEditorDialog(
            initial = null,
            errorText = state.formError,
            onDismiss = {
                callbacks.onClearFormError()
                showAddDialog = false
            },
            onConfirm = { name, urlPrefix ->
                if (callbacks.onSaveMirror(null, name, urlPrefix)) {
                    showAddDialog = false
                }
            },
        )
    }

    editingMirror?.let { target ->
        MirrorEditorDialog(
            initial = target,
            errorText = state.formError,
            onDismiss = {
                callbacks.onClearFormError()
                editingMirror = null
            },
            onConfirm = { name, urlPrefix ->
                if (callbacks.onSaveMirror(target.id, name, urlPrefix)) {
                    editingMirror = null
                }
            },
        )
    }

    if (showResetConfirm) {
        MaiDialogContent(
            title = stringResource(R.string.settings_update_mirror_reset_defaults),
            onDismiss = { showResetConfirm = false },
            body = {
                MaiText(
                    text = stringResource(R.string.settings_update_mirror_reset_confirm),
                    role = MaiTextRole.Body,
                    tone = MaiTextTone.Secondary,
                )
            },
            buttons = {
                MaiButton(
                    text = stringResource(R.string.settings_update_mirror_cancel),
                    onClick = { showResetConfirm = false },
                    style = MaiButtonStyle.Text,
                )
                MaiButton(
                    text = stringResource(R.string.settings_update_mirror_reset_confirm_action),
                    onClick = {
                        showResetConfirm = false
                        callbacks.onResetMirrors()
                    },
                    style = MaiButtonStyle.Danger,
                )
            },
        )
    }
}

/** 列表内嵌等宽矮新增入口，与模型管理列表添加按钮保持一致视觉密度。 */
@Composable
private fun MirrorListAddButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(LIST_ADD_BUTTON_HEIGHT)
                .clip(MaiShape.field)
                .background(MaiColor.surface.copy(alpha = ADD_BUTTON_FILL_ALPHA))
                .border(
                    width = ADD_BUTTON_BORDER_WIDTH,
                    color = MaiColor.border.copy(alpha = ADD_BUTTON_BORDER_ALPHA),
                    shape = MaiShape.field,
                ).clickable(
                    role = Role.Button,
                    onClick = onClick,
                ).padding(horizontal = MaiSpacing.field),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2, Alignment.CenterHorizontally),
    ) {
        MaiIcon(
            ref = MaiIcons.Action.add,
            contentDescription = null,
            tint = MaiColor.accentText,
            modifier = Modifier.size(ADD_BUTTON_ICON_SIZE),
        )
        MaiText(
            text = text,
            role = MaiTextRole.Label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MirrorCompactRow(
    orderNumber: Int,
    mirror: UpdateMirror,
    probing: Boolean,
    probe: MirrorProbeResult?,
    swipeRevealed: Boolean,
    swipeEnabled: Boolean,
    dragEnabled: Boolean,
    isDragging: Boolean,
    dragHandle: @Composable () -> Unit,
    onSwipeRevealChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onProbeSingle: () -> Unit,
) {
    val highlight: MaiHighlightState =
        when {
            isDragging || probing -> MaiHighlightState.Running
            probe?.reachable == true -> MaiHighlightState.Success
            probe?.reachable == false -> MaiHighlightState.Error
            else -> MaiHighlightState.None
        }
    val displayAddress: String =
        if (mirror.isOfficial) {
            GITHUB_OFFICIAL_HOST
        } else {
            mirror.urlPrefix
                .removePrefix("https://")
                .removePrefix("http://")
                .removeSuffix("/")
        }
    val showSecondaryAddress: Boolean =
        displayAddress.isNotBlank() && !displayAddress.equals(mirror.name, ignoreCase = true)

    MaiSwipeRevealCard(
        revealed = swipeRevealed,
        onRevealChange = onSwipeRevealChange,
        actionWidth = SWIPE_DELETE_WIDTH_DP.dp,
        enabled = swipeEnabled,
        shape = MaiShape.field,
        actions = { canTriggerAction ->
            Box(
                modifier =
                    Modifier
                        .width(SWIPE_DELETE_WIDTH_DP.dp)
                        .fillMaxHeight()
                        .background(MaiColor.danger)
                        .clickable(enabled = canTriggerAction, role = Role.Button, onClick = onDelete),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 3),
                ) {
                    MaiIcon(
                        ref = MaiIcons.Action.delete,
                        contentDescription = stringResource(R.string.settings_update_mirror_delete),
                        tint = MaiColor.onDanger,
                        modifier = Modifier.size(15.dp),
                    )
                    MaiText(
                        text = stringResource(R.string.settings_update_mirror_delete_short),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.OnDanger,
                    )
                }
            }
        },
    ) { isSwipeOpen, closeSwipe, swipeModifier ->
        MaiRecessedCard(
            highlight = highlight,
            contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = MaiSpacing.inline),
            modifier =
                swipeModifier.clickable(
                    enabled = isSwipeOpen || !mirror.isOfficial,
                    role = Role.Button,
                ) {
                    if (isSwipeOpen) {
                        closeSwipe()
                    } else {
                        onEdit()
                    }
                },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                Box(
                    modifier = Modifier.width(ORDER_NUMBER_WIDTH_DP.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MaiText(
                        text = orderNumber.toString(),
                        role = MaiTextRole.Number,
                        tone = MaiTextTone.Secondary,
                        maxLines = 1,
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    MaiText(
                        text = mirror.name,
                        role = MaiTextRole.Body,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (showSecondaryAddress) {
                        MaiText(
                            text = displayAddress,
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                MirrorProbeSlot(
                    probing = probing,
                    probe = probe,
                    onProbeSingle = onProbeSingle,
                )

                if (dragEnabled) {
                    dragHandle()
                }
            }
        }
    }
}

@Composable
private fun MirrorProbeSlot(
    probing: Boolean,
    probe: MirrorProbeResult?,
    onProbeSingle: () -> Unit,
) {
    val latencyMillis: Long? = probe?.latencyMillis
    when {
        probing -> {
            MaiTag(
                text = stringResource(R.string.settings_update_mirror_probing_short),
                tone = MaiTagTone.Status(MaiStatus.Info),
                leading = {
                    MaiStatusLed(
                        active = true,
                        activeColor = MaiColor.info,
                    )
                },
            )
        }

        probe != null && probe.reachable && latencyMillis != null -> {
            val status: MaiStatus = if (latencyMillis < SLOW_LATENCY_THRESHOLD_MS) MaiStatus.Success else MaiStatus.Warning
            val ledColor = if (latencyMillis < SLOW_LATENCY_THRESHOLD_MS) MaiColor.success else MaiColor.warning
            MaiTag(
                text = "${latencyMillis}ms",
                tone = MaiTagTone.Status(status),
                leading = {
                    MaiStatusLed(
                        active = true,
                        activeColor = ledColor,
                    )
                },
                modifier =
                    Modifier
                        .clip(MaiShape.pill)
                        .clickable(role = Role.Button, onClick = onProbeSingle),
            )
        }

        probe != null -> {
            MaiTag(
                text = stringResource(R.string.settings_update_mirror_probe_unreachable),
                tone = MaiTagTone.Status(MaiStatus.Danger),
                modifier =
                    Modifier
                        .clip(MaiShape.pill)
                        .clickable(role = Role.Button, onClick = onProbeSingle),
            )
        }

        else -> {
            MaiCompactActionButton(
                icon = MaiIcons.Action.test,
                contentDescription = stringResource(R.string.settings_update_mirror_probe_single),
                tint = MaiColor.contentSecondary,
                onClick = onProbeSingle,
            )
        }
    }
}

@Composable
private fun MirrorEditorDialog(
    initial: UpdateMirror?,
    errorText: String?,
    onDismiss: () -> Unit,
    onConfirm: (name: String, urlPrefix: String) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var urlPrefix by remember(initial) { mutableStateOf(initial?.urlPrefix.orEmpty()) }
    MaiDialogContent(
        title =
            stringResource(
                if (initial == null) {
                    R.string.settings_update_mirror_add_title
                } else {
                    R.string.settings_update_mirror_edit_title
                },
            ),
        onDismiss = onDismiss,
        body = {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                MaiTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = stringResource(R.string.settings_update_mirror_name_label),
                    placeholder = stringResource(R.string.settings_update_mirror_name_placeholder),
                )
                MaiTextField(
                    value = urlPrefix,
                    onValueChange = { urlPrefix = it },
                    label = stringResource(R.string.settings_update_mirror_url_label),
                    placeholder = "https://gh-proxy.org/",
                    errorText = errorText,
                )
            }
        },
        buttons = {
            MaiButton(
                text = stringResource(R.string.settings_update_mirror_cancel),
                onClick = onDismiss,
                style = MaiButtonStyle.Text,
            )
            MaiButton(
                text = stringResource(R.string.settings_update_mirror_save),
                onClick = { onConfirm(name, urlPrefix) },
            )
        },
    )
}

@MaiPreviews
@Composable
private fun UpdateSettingsScreenPreview() {
    MaiPreviewSurface {
        UpdateSettingsScreen(
            state =
                UpdateSettingsUiState(
                    autoCheckEnabled = true,
                    channel = AppUpdateChannel.Stable,
                    mirrors = DefaultUpdateMirrors.BUILT_IN,
                    probingMirrorIds = setOf("cdn-gh-proxy-org"),
                    probeResults =
                        mapOf(
                            UpdateMirror.OFFICIAL_ID to
                                MirrorProbeResult(
                                    UpdateMirror.OFFICIAL_ID,
                                    reachable = true,
                                    latencyMillis = 1280L,
                                ),
                            "ghfast-top" to MirrorProbeResult("ghfast-top", reachable = false, latencyMillis = null),
                        ),
                ),
            callbacks = PreviewUpdateCallbacks,
            onBack = {},
        )
    }
}

private val PreviewUpdateCallbacks: UpdateSettingsCallbacks =
    UpdateSettingsCallbacks(
        onAutoCheckChange = {},
        onChannelSelect = {},
        onSaveMirror = { _, _, _ -> true },
        onDeleteMirror = {},
        onReorderMirrors = {},
        onMoveMirrorUp = {},
        onMoveMirrorDown = {},
        onResetMirrors = {},
        onProbeAllMirrors = {},
        onProbeMirror = {},
        onClearFormError = {},
    )

private const val GITHUB_OFFICIAL_HOST: String = "github.com"
private const val ORDER_NUMBER_WIDTH_DP: Int = 22
private const val SWIPE_DELETE_WIDTH_DP: Int = 76
private const val SLOW_LATENCY_THRESHOLD_MS: Long = 1_500L
private const val ADD_BUTTON_FILL_ALPHA: Float = 0.78f
private const val ADD_BUTTON_BORDER_ALPHA: Float = 0.45f
private val ADD_BUTTON_BORDER_WIDTH: Dp = 0.75.dp
private val LIST_ADD_BUTTON_HEIGHT: Dp = 34.dp
private val ADD_BUTTON_ICON_SIZE: Dp = 15.dp
