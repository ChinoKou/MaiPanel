package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusPill
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.core.ui.state.MaiSubmitFeedback
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.ChatTargetOption
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.RULE_TYPE_PRIVATE
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.SharedGroupKind
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScopeContent
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.SharedGroupUi
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.SharedTargetUi
import io.github.chinokou.maipanel.feature.config.R

/** 共享组视图的回调。 */
internal data class SharedGroupsCallbacks(
    val onSelectKind: (SharedGroupKind) -> Unit,
    val onSearchChange: (String) -> Unit,
    val onOpenAddTarget: (Int) -> Unit,
    val onCloseAddTarget: () -> Unit,
    val onAddTarget: (ChatTargetOption) -> Unit,
    val onRemoveTarget: (Int, String) -> Unit,
    val onAddGroup: () -> Unit,
    val onRemoveGroup: (Int) -> Unit,
    val onRetry: () -> Unit,
)

/** 共享组页面（docs/ARCHITECTURE.md §7.1 的配置行）。 */
@Composable
internal fun SharedGroupsView(
    load: ContentState<Unit>,
    content: EditScopeContent.SharedGroups?,
    callbacks: SharedGroupsCallbacks,
    modifier: Modifier = Modifier,
    failure: ApiError? = null,
    onDismissFeedback: () -> Unit = {},
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.field),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        MaiSubmitFeedback(
            state = failure?.let { error -> SubmitState.Failed(error) } ?: SubmitState.Idle,
            onDismiss = onDismissFeedback,
            contentPadding = PaddingValues(0.dp),
        )
        val shared: EditScopeContent.SharedGroups? = content
        MaiStateContainer(
            state = load,
            onRetry = callbacks.onRetry,
            empty = {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = MaiSpacing.page),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                ) {
                    MaiText(
                        text = stringResource(R.string.config_bot_shared_empty),
                        role = MaiTextRole.Body,
                        tone = MaiTextTone.Secondary,
                    )
                    MaiButton(
                        text = stringResource(R.string.config_bot_shared_add_group),
                        onClick = callbacks.onAddGroup,
                        style = MaiButtonStyle.Secondary,
                    )
                }
            },
        ) {
            if (shared == null) {
                MaiText(text = stringResource(R.string.config_bot_section_loading), role = MaiTextRole.Caption)
                return@MaiStateContainer
            }
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                MaiFilterBar(
                    options = sharedKindOptions(),
                    selectedId = shared.kind.name,
                    onSelect = { id -> callbacks.onSelectKind(SharedGroupKind.valueOf(id)) },
                    contentPadding = PaddingValues(vertical = MaiSpacing.inline / 2),
                )
                MaiText(
                    text = stringResource(R.string.config_bot_shared_hint),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                shared.groups.forEach { group ->
                    SharedGroupCard(group = group, callbacks = callbacks)
                }
                MaiButton(
                    text = stringResource(R.string.config_bot_shared_add_group),
                    onClick = callbacks.onAddGroup,
                    style = MaiButtonStyle.Primary,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
    val shared: EditScopeContent.SharedGroups = content ?: return
    val addTargetIndex: Int? = shared.addTargetGroupIndex
    if (addTargetIndex != null) {
        AddTargetDialog(content = shared, callbacks = callbacks)
    }
}

@Composable
private fun SharedGroupCard(
    group: SharedGroupUi,
    callbacks: SharedGroupsCallbacks,
) {
    MaiCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MaiText(text = stringResource(R.string.config_bot_shared_group_index, group.index + 1), role = MaiTextRole.Subtitle)
                MaiStatusPill(
                    text = stringResource(R.string.config_bot_shared_target_count, group.targets.size),
                    status = if (group.targets.isNotEmpty()) MaiStatus.Info else MaiStatus.Neutral,
                )
            }
            MaiIconButton(
                icon = MaiIcons.Action.delete,
                contentDescription = stringResource(R.string.config_bot_shared_remove_group),
                onClick = { callbacks.onRemoveGroup(group.index) },
            )
        }
        if (group.targets.isEmpty()) {
            MaiText(
                text = stringResource(R.string.config_bot_shared_group_empty),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                modifier = Modifier.padding(vertical = MaiSpacing.inline),
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
                group.targets.forEach { target -> TargetRow(group = group, target = target, callbacks = callbacks) }
            }
        }
        MaiButton(
            text = stringResource(R.string.config_bot_shared_add_target),
            onClick = { callbacks.onOpenAddTarget(group.index) },
            style = MaiButtonStyle.Secondary,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TargetRow(
    group: SharedGroupUi,
    target: SharedTargetUi,
    callbacks: SharedGroupsCallbacks,
) {
    val isPrivate: Boolean = target.ruleType == RULE_TYPE_PRIVATE
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(MaiShape.field)
                .background(MaiColor.surfaceSunken.copy(alpha = 0.35f))
                .padding(horizontal = MaiSpacing.field, vertical = MaiSpacing.inline / 2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MaiStatusPill(text = target.platform, status = MaiStatus.Neutral)
                MaiStatusPill(
                    text =
                        stringResource(
                            if (isPrivate) {
                                R.string.config_bot_shared_chat_private
                            } else {
                                R.string.config_bot_shared_chat_group
                            },
                        ),
                    status = if (isPrivate) MaiStatus.Info else MaiStatus.Neutral,
                )
            }
            MaiText(text = target.displayName.ifBlank { target.itemId }, role = MaiTextRole.Body)
        }
        MaiIconButton(
            icon = MaiIcons.Navigation.close,
            contentDescription = stringResource(R.string.config_bot_shared_remove_target),
            onClick = { callbacks.onRemoveTarget(group.index, targetKeyOf(target = target)) },
        )
    }
}

@Composable
private fun AddTargetDialog(
    content: EditScopeContent.SharedGroups,
    callbacks: SharedGroupsCallbacks,
) {
    val group: SharedGroupUi? = content.groups.firstOrNull { candidate -> candidate.index == content.addTargetGroupIndex }
    val existing: Set<String> =
        group
            ?.targets
            ?.map { target -> targetKeyOf(target = target) }
            ?.toSet()
            .orEmpty()
    val keyword: String = content.search.trim().lowercase()
    val candidates: List<ChatTargetOption> =
        content.chats.filter { option ->
            targetKeyOf(platform = option.platform, itemId = option.targetId, ruleType = option.ruleType) !in existing &&
                (
                    keyword.isEmpty() ||
                        "${option.displayName} ${option.accountId.orEmpty()} ${option.platform} ${option.targetId}".lowercase().contains(
                            keyword,
                        )
                )
        }
    MaiDialogContent(
        title = stringResource(R.string.config_bot_shared_add_target),
        onDismiss = callbacks.onCloseAddTarget,
        body = {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                MaiTextField(
                    value = content.search,
                    onValueChange = callbacks.onSearchChange,
                    label = stringResource(R.string.config_bot_shared_search),
                )
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                    items(candidates, key = { option -> option.sessionId + option.key }) { option ->
                        MaiListRow(
                            title = option.label,
                            subtitle = "${option.platform} · ${option.targetId}",
                            onClick = { callbacks.onAddTarget(option) },
                        )
                    }
                    if (candidates.isEmpty()) {
                        item {
                            MaiText(
                                text = stringResource(R.string.config_bot_shared_no_candidate),
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                            )
                        }
                    }
                }
            }
        },
        buttons = {
            MaiButton(
                text = stringResource(R.string.config_bot_shared_close),
                onClick = callbacks.onCloseAddTarget,
                style = MaiButtonStyle.Text,
            )
        },
    )
}

@Composable
private fun sharedKindOptions(): List<MaiFilterOption> =
    listOf(
        MaiFilterOption(id = SharedGroupKind.Expression.name, label = stringResource(R.string.config_bot_shared_expression)),
        MaiFilterOption(id = SharedGroupKind.Jargon.name, label = stringResource(R.string.config_bot_shared_jargon)),
        MaiFilterOption(id = SharedGroupKind.Memory.name, label = stringResource(R.string.config_bot_shared_memory)),
    )

private fun targetKeyOf(target: SharedTargetUi): String =
    targetKeyOf(platform = target.platform, itemId = target.itemId, ruleType = target.ruleType)

private fun targetKeyOf(
    platform: String,
    itemId: String,
    ruleType: String,
): String = "${platform.lowercase()}:$itemId:$ruleType"
