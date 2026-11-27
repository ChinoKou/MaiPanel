package io.github.chinokou.maipanel.feature.apps.reasoning.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.MaiPageHost
import io.github.chinokou.maipanel.core.navigation.PageChange
import io.github.chinokou.maipanel.core.ui.media.MaiImageLightboxDialog
import io.github.chinokou.maipanel.core.ui.media.MediaSource
import io.github.chinokou.maipanel.feature.apps.reasoning.R
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.EditableReplayItem
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.EditableReplayToolDef
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.PromptRecordTarget
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningRecordSummary
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReplayToolMode
import io.github.chinokou.maipanel.feature.apps.reasoning.ui.records.ReasoningDetailPane
import io.github.chinokou.maipanel.feature.apps.reasoning.ui.records.ReasoningFilesPane
import io.github.chinokou.maipanel.feature.apps.reasoning.ui.records.ReasoningReplayScreen
import io.github.chinokou.maipanel.feature.apps.reasoning.ui.records.ReasoningStagesPane
import kotlinx.coroutines.isActive

internal data class ReasoningScreenCallbacks(
    val onRefresh: () -> Unit,
    val onRefreshStages: () -> Unit,
    val onClearStage: (String) -> Unit,
    val onOpenStageFiles: (String) -> Unit,
    val onUpdateRecordFilters: (String, String, String) -> Unit,
    val onUpdatePageSize: (Int) -> Unit,
    val onGoToRecordsPage: (Int) -> Unit,
    val onSelectRecord: (ReasoningRecordSummary, Boolean) -> Unit,
    val onSwitchDetailTab: (ReasoningDetailTab) -> Unit,
    val onJumpToPromptRecord: (PromptRecordTarget) -> Unit,
    val onReturnToCaller: () -> Unit,
    val onNavigateBackInRecords: () -> Unit,
    val onUpdateEraseNicknameOnExport: (Boolean) -> Unit,
    val onExportRecordJson: () -> Unit,
    val onCopyRecordJson: () -> Unit,
    val onCopyText: (String, String) -> Unit,
    val onOpenExternalLink: (String) -> Unit,
    val onOpenReplayWorkbench: () -> Unit,
    val onSwitchReplayTab: (ReplayWorkbenchTab) -> Unit,
    val onUpdateReplayModel: (String) -> Unit,
    val onUpdateReplayTemperature: (String) -> Unit,
    val onUpdateReplayMaxTokens: (String) -> Unit,
    val onUpdateReplayRepeatCount: (Int) -> Unit,
    val onResetReplayParams: () -> Unit,
    val onResetReplayItems: () -> Unit,
    val onToggleReplayItemEnabled: (String) -> Unit,
    val onSaveEditedReplayItem: (EditableReplayItem) -> Unit,
    val onInsertReplayItemAt: (EditableReplayItem, Int) -> Unit,
    val onDuplicateReplayItem: (String) -> Unit,
    val onMoveReplayItem: (String, Int) -> Unit,
    val onReorderReplayItems: (List<String>) -> Unit,
    val onRemoveReplayItem: (String) -> Unit,
    val onUpdateReplayToolMode: (ReplayToolMode) -> Unit,
    val onToggleReplayToolEnabled: (String) -> Unit,
    val onSaveEditedReplayTool: (EditableReplayToolDef) -> Unit,
    val onAddBlankReplayTool: () -> EditableReplayToolDef,
    val onRemoveReplayTool: (String) -> Unit,
    val onAppendOutcomeOutputsToReplay: (Int) -> Unit,
    val onRunReplayBatch: () -> Unit,
    val onCancelReplayBatch: () -> Unit,
    val onRequestLeaveReplay: () -> Unit,
    val onOpenLightbox: (MediaSource, String) -> Unit,
    val onCloseLightbox: () -> Unit,
    val onDismissFeedback: () -> Unit,
    val reasoningImageSource: (String) -> MediaSource.SessionPath,
)

@Composable
internal fun ReasoningScreen(
    state: ReasoningUiState,
    callbacks: ReasoningScreenCallbacks,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (!state.hasActiveProfile) {
        MaiScaffold(
            modifier = modifier,
            topBar = { MaiTopBar(title = stringResource(R.string.reasoning_title), onBack = onBack) },
        ) { innerPadding ->
            Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                MaiEmptyState(
                    title = stringResource(R.string.reasoning_empty_no_profile_title),
                    description = stringResource(R.string.reasoning_empty_no_profile_desc),
                    icon = MaiIcons.Domain.brain,
                )
            }
        }
        return
    }

    val records: ReasoningRecordsUiState = state.records
    if (records.subPage == ReasoningSubPage.ReplayWorkbench) {
        ReasoningReplayScreen(
            state = state.replay,
            callbacks = callbacks,
            modifier = modifier,
        )
        return
    }

    var actionFilterOpen by rememberSaveable(records.selectedStage) { mutableStateOf(false) }
    var exportDialogOpen by rememberSaveable(records.selectedRecord?.stem) { mutableStateOf(false) }

    val topBarTitle: String =
        when (records.subPage) {
            ReasoningSubPage.StageCatalog -> {
                stringResource(R.string.reasoning_title)
            }

            ReasoningSubPage.FileBrowser,
            ReasoningSubPage.FileDetail,
            -> {
                records.selectedStageLabel.ifBlank { records.selectedStage.ifBlank { stringResource(R.string.reasoning_title) } }
            }

            ReasoningSubPage.ReplayWorkbench -> {
                stringResource(R.string.reasoning_replay_title)
            }
        }

    val canExportDetailJson: Boolean =
        (records.subPage == ReasoningSubPage.FileDetail || records.subPage == ReasoningSubPage.FileBrowser) &&
            records.selectedRecord != null &&
            records.parsedPrompt != null

    MaiScaffold(
        modifier = modifier,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                MaiTopBar(
                    title = topBarTitle,
                    animateTitle = true,
                    onBack =
                        if (records.subPage != ReasoningSubPage.StageCatalog) {
                            {
                                callbacks.onNavigateBackInRecords()
                                Unit
                            }
                        } else {
                            onBack
                        },
                    actions = {
                        when (records.subPage) {
                            ReasoningSubPage.StageCatalog -> {
                                RotatingRefreshIconButton(
                                    loading = records.loadingStages,
                                    onClick = callbacks.onRefresh,
                                )
                            }

                            ReasoningSubPage.FileBrowser -> {
                                ActionFilterIconButton(
                                    active = records.actionFilter.isNotBlank(),
                                    expanded = actionFilterOpen,
                                    onClick = { actionFilterOpen = !actionFilterOpen },
                                )
                                RotatingRefreshIconButton(
                                    loading = records.loadingFiles,
                                    onClick = callbacks.onRefresh,
                                )
                            }

                            ReasoningSubPage.FileDetail -> {
                                if (canExportDetailJson) {
                                    MaiButton(
                                        text = stringResource(R.string.reasoning_action_export),
                                        onClick = { exportDialogOpen = true },
                                        style = MaiButtonStyle.Secondary,
                                        size = MaiButtonSize.Medium,
                                        icon = MaiIcons.Action.download,
                                        modifier = Modifier.padding(end = 6.dp),
                                    )
                                }
                                if (records.parsedPrompt != null) {
                                    MaiButton(
                                        text = stringResource(R.string.reasoning_action_replay),
                                        onClick = callbacks.onOpenReplayWorkbench,
                                        style = MaiButtonStyle.Secondary,
                                        size = MaiButtonSize.Medium,
                                        icon = MaiIcons.Action.play,
                                        modifier = Modifier.padding(end = 6.dp),
                                    )
                                } else {
                                    RotatingRefreshIconButton(
                                        loading = records.loadingDetail,
                                        onClick = callbacks.onRefresh,
                                    )
                                }
                            }

                            ReasoningSubPage.ReplayWorkbench -> {}
                        }
                    },
                )

                state.feedback?.let { fb ->
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = MaiSpacing.page, vertical = 4.dp),
                    ) {
                        MaiBanner(
                            title = fb.message,
                            status = if (fb.isError) MaiStatus.Danger else MaiStatus.Info,
                            actionLabel = stringResource(R.string.reasoning_action_dismiss),
                            onAction = callbacks.onDismissFeedback,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        val bottomInset: Dp = innerPadding.calculateBottomPadding()
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(
                        top = innerPadding.calculateTopPadding(),
                        start = innerPadding.calculateStartPadding(layoutDirection),
                        end = innerPadding.calculateEndPadding(layoutDirection),
                    ),
        ) {
            MaiPageHost(
                targetState = records.subPage,
                label = "reasoningRecordsHost",
                direction = { from, to ->
                    when {
                        to.ordinal > from.ordinal -> PageChange.Enter
                        to.ordinal < from.ordinal -> PageChange.Return
                        else -> PageChange.Replace
                    }
                },
            ) { page ->
                when (page) {
                    ReasoningSubPage.StageCatalog -> {
                        ReasoningStagesPane(
                            state = records,
                            callbacks = callbacks,
                            bottomInset = bottomInset,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    ReasoningSubPage.FileBrowser -> {
                        ReasoningFilesPane(
                            state = records,
                            actionFilterOpen = actionFilterOpen,
                            callbacks = callbacks,
                            onOpenExportDialog = { exportDialogOpen = true },
                            bottomInset = bottomInset,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    ReasoningSubPage.FileDetail -> {
                        ReasoningDetailPane(
                            state = records,
                            callbacks = callbacks,
                            bottomInset = bottomInset,
                            showInlineActionBar = false,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    ReasoningSubPage.ReplayWorkbench -> {}
                }
            }
        }
    }

    if (exportDialogOpen && canExportDetailJson) {
        val selectedRecord: ReasoningRecordSummary? = records.selectedRecord
        if (selectedRecord != null) {
            ReasoningExportDialog(
                record = selectedRecord,
                eraseNickname = state.config.eraseNicknameOnExport,
                onToggleEraseNickname = callbacks.onUpdateEraseNicknameOnExport,
                onCopyJson = {
                    exportDialogOpen = false
                    callbacks.onCopyRecordJson()
                },
                onExportFile = {
                    exportDialogOpen = false
                    callbacks.onExportRecordJson()
                },
                onDismiss = { exportDialogOpen = false },
            )
        }
    }

    state.lightbox?.let { lb ->
        MaiImageLightboxDialog(
            source = lb.source,
            title = lb.title,
            onDismiss = callbacks.onCloseLightbox,
        )
    }
}

@Composable
private fun ReasoningExportDialog(
    record: ReasoningRecordSummary,
    eraseNickname: Boolean,
    onToggleEraseNickname: (Boolean) -> Unit,
    onCopyJson: () -> Unit,
    onExportFile: () -> Unit,
    onDismiss: () -> Unit,
) {
    val fileNamePreview: String =
        remember(record.stage, record.stem, eraseNickname) {
            val suffix = if (eraseNickname) "-anon" else ""
            "reasoning-${record.stage}-${record.stem}$suffix.json"
        }

    MaiDialogContent(
        title = stringResource(R.string.reasoning_export_dialog_title),
        onDismiss = onDismiss,
        body = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                MaiRecessedCard(
                    contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = 8.dp),
                ) {
                    MaiText(
                        text = fileNamePreview,
                        role = MaiTextRole.Code,
                        tone = MaiTextTone.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                MaiRecessedCard(
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        MaiSwitch(
                            checked = eraseNickname,
                            onCheckedChange = onToggleEraseNickname,
                            label = stringResource(R.string.reasoning_export_erase_nicknames),
                        )
                        MaiText(
                            text = stringResource(R.string.reasoning_export_erase_nicknames_hint),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                            modifier = Modifier.padding(start = MaiSpacing.field, end = MaiSpacing.field, bottom = 6.dp),
                        )
                    }
                }
            }
        },
        buttons = {
            MaiButton(
                text = stringResource(R.string.reasoning_action_copy_json),
                icon = MaiIcons.Action.copy,
                style = MaiButtonStyle.Secondary,
                size = MaiButtonSize.Small,
                onClick = onCopyJson,
            )
            Spacer(modifier = Modifier.width(MaiSpacing.inline))
            MaiButton(
                text = stringResource(R.string.reasoning_export_action_file),
                icon = MaiIcons.Action.download,
                style = MaiButtonStyle.Primary,
                size = MaiButtonSize.Small,
                onClick = onExportFile,
            )
        },
    )
}

@Composable
private fun ActionFilterIconButton(
    active: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    Box(contentAlignment = Alignment.Center) {
        MaiIconButton(
            icon = MaiIcons.Action.filter,
            contentDescription = stringResource(R.string.reasoning_filter_action),
            tint = if (active || expanded) MaiColor.accentText else null,
            onClick = onClick,
        )
        if (active) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 8.dp, end = 8.dp)
                        .size(6.dp)
                        .clip(MaiShape.pill)
                        .background(MaiColor.accent),
            )
        }
    }
}

/** 与麦麦设置一致的顶栏旋转刷新按钮，带标准触摸热区与右侧呼吸边距。 */
@Composable
private fun RotatingRefreshIconButton(
    loading: Boolean,
    onClick: () -> Unit,
) {
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(loading) {
        if (loading) {
            while (isActive) {
                rotation.animateTo(
                    targetValue = rotation.value + 360f,
                    animationSpec = tween(durationMillis = 800, easing = LinearEasing),
                )
            }
        } else {
            val current = rotation.value
            val remainder = current % 360f
            if (remainder > 0f) {
                rotation.animateTo(
                    targetValue = current + (360f - remainder),
                    animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
                )
            }
            rotation.snapTo(0f)
        }
    }

    MaiIconButton(
        icon = MaiIcons.Action.refresh,
        contentDescription = stringResource(R.string.reasoning_action_refresh),
        onClick = onClick,
        enabled = !loading,
        modifier = Modifier.graphicsLayer { rotationZ = rotation.value % 360f },
    )
}
