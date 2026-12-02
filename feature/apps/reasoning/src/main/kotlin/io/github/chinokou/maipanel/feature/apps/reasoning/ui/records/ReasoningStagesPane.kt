package io.github.chinokou.maipanel.feature.apps.reasoning.ui.records

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiPullToRefresh
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.chunkSummaryGridRows
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.safe.MaiRiskLevel
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.risk.RiskAction
import io.github.chinokou.maipanel.core.ui.risk.rememberRiskConfirmation
import io.github.chinokou.maipanel.core.ui.template.MaiWidthClass
import io.github.chinokou.maipanel.core.ui.template.currentMaiWindowClass
import io.github.chinokou.maipanel.feature.apps.reasoning.R
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningStageCard
import io.github.chinokou.maipanel.feature.apps.reasoning.ui.ReasoningRecordsUiState
import io.github.chinokou.maipanel.feature.apps.reasoning.ui.ReasoningScreenCallbacks

@Composable
internal fun ReasoningStagesPane(
    state: ReasoningRecordsUiState,
    callbacks: ReasoningScreenCallbacks,
    modifier: Modifier = Modifier,
    bottomInset: Dp = 0.dp,
) {
    val riskConfirmation = rememberRiskConfirmation()

    if (state.loadingStages && state.stageGroups.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            MaiText(text = stringResource(R.string.reasoning_loading_stages), tone = MaiTextTone.Secondary)
        }
        return
    }

    if (state.stageGroups.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            MaiEmptyState(
                title = stringResource(R.string.reasoning_stages_empty_title),
                description = stringResource(R.string.reasoning_stages_empty_desc),
                icon = MaiIcons.Domain.brain,
                actionLabel = stringResource(R.string.reasoning_action_refresh),
                onAction = callbacks.onRefreshStages,
            )
        }
        return
    }

    val columns: Int =
        when (currentMaiWindowClass().width) {
            MaiWidthClass.Expanded -> 4
            MaiWidthClass.Medium -> 3
            MaiWidthClass.Compact -> 2
        }

    val clearTitle: String = stringResource(R.string.reasoning_clear_stage_title)
    val clearLabel: String = stringResource(R.string.reasoning_action_clear_stage)

    MaiPullToRefresh(
        isRefreshing = state.loadingStages,
        onRefresh = callbacks.onRefreshStages,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    start = MaiSpacing.page,
                    top = MaiSpacing.inline,
                    end = MaiSpacing.page,
                    bottom = MaiSpacing.inline + bottomInset,
                ),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            items(state.stageGroups, key = { it.key }) { group ->
                var expanded by rememberSaveable(group.key) { mutableStateOf(!group.collapsedByDefault) }
                val isCoreGroup: Boolean = group.key == "core"
                val rows: List<List<ReasoningStageCard>> =
                    remember(group.stages, columns) { chunkSummaryGridRows(group.stages, columns) }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(MaiShape.field)
                                .clickable(role = Role.Button) { expanded = !expanded }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MaiText(
                            text = group.label,
                            role = MaiTextRole.Label,
                            tone = if (isCoreGroup) MaiTextTone.Content else MaiTextTone.Secondary,
                        )
                        MaiTag(
                            text = "${group.stages.size}",
                            tone = if (isCoreGroup) MaiTagTone.Accent else MaiTagTone.Neutral,
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        MaiIcon(
                            ref = if (expanded) MaiIcons.Navigation.collapse else MaiIcons.Navigation.expand,
                            contentDescription = null,
                            tint = MaiColor.contentSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    AnimatedVisibility(
                        visible = expanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                        ) {
                            rows.forEach { rowCards ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                                ) {
                                    rowCards.forEach { card ->
                                        StageGridTile(
                                            card = card,
                                            highlighted = isCoreGroup,
                                            onOpen = { callbacks.onOpenStageFiles(card.name) },
                                            onRequestClear = {
                                                riskConfirmation.request(
                                                    action =
                                                        RiskAction(
                                                            level = MaiRiskLevel.Irreversible,
                                                            title = clearTitle,
                                                            summary = "将永久删除「${card.displayLabel}（${card.name}）」下的全部推理日志文件，无法撤销。",
                                                            confirmLabel = clearLabel,
                                                        ),
                                                    onConfirmed = { callbacks.onClearStage(card.name) },
                                                )
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(columns - rowCards.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    riskConfirmation.Host()
}

@Composable
private fun StageGridTile(
    card: ReasoningStageCard,
    highlighted: Boolean,
    onOpen: () -> Unit,
    onRequestClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val timeText: String = formatStageTime(card.latestModifiedEpochMillis)
    val metaLine: String =
        buildString {
            append(stringResource(R.string.reasoning_stage_short_count, card.sessionCount))
            if (timeText.isNotBlank()) {
                append(" · ").append(timeText)
            }
        }

    MaiCard(
        onClick = onOpen,
        accentColor = if (highlighted) MaiColor.accent else null,
        contentPadding = PaddingValues(10.dp),
        contentSpacing = 4.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MaiText(
                text = card.displayLabel,
                role = MaiTextRole.Subtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            MaiCompactActionButton(
                icon = MaiIcons.Action.delete,
                contentDescription = stringResource(R.string.reasoning_action_clear_stage),
                onClick = onRequestClear,
                tint = MaiColor.contentSecondary,
            )
        }
        if (card.name != card.displayLabel) {
            MaiText(
                text = card.name,
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        MaiText(
            text = metaLine,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
