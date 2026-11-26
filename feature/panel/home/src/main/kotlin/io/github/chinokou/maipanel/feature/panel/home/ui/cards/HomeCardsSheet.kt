package io.github.chinokou.maipanel.feature.panel.home.ui.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadge
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import io.github.chinokou.maipanel.core.ui.reorder.MaiDragHandleGrip
import io.github.chinokou.maipanel.core.ui.reorder.MaiReorderableColumn
import io.github.chinokou.maipanel.feature.panel.home.R
import io.github.chinokou.maipanel.feature.panel.home.ui.HomeTestTags

/** 编辑小组件面板的回调；由 Route 传给无状态的页面。 */
internal class HomeCardsCallbacks(
    val onDone: () -> Unit,
    val onAddCard: (String) -> Unit,
    val onRemoveCard: (String) -> Unit,
    val onMoveCardUp: (String) -> Unit,
    val onMoveCardDown: (String) -> Unit,
    val onReorderCards: (List<String>) -> Unit = {},
)

/**
 * 编辑小组件底部弹层（docs/ARCHITECTURE.md §10.2、§11.2）。
 *
 * 上方为已添加到首页的小组件，按住右侧手柄即可上下拖拽排序并即时生效；下方列出其余可添加小组件。
 */
@Composable
internal fun HomeCardsSheet(
    state: HomeCardsUiState,
    callbacks: HomeCardsCallbacks,
    modifier: Modifier = Modifier,
) {
    val totalCount: Int = state.visibleCards.size + state.hiddenCards.size
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag(HomeTestTags.CARDS_SHEET),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            MaiText(
                text = stringResource(R.string.home_cards_sheet_title),
                role = MaiTextRole.Subtitle,
                modifier = Modifier.weight(1f),
            )
            if (totalCount > 0) {
                MaiTag(
                    text = "${state.visibleCards.size} / $totalCount",
                    tone = MaiTagTone.Accent,
                )
            }
            MaiButton(
                text = stringResource(R.string.home_cards_action_done),
                onClick = callbacks.onDone,
                style = MaiButtonStyle.Text,
                size = MaiButtonSize.Small,
            )
        }
        MaiDivider(engraved = false)

        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.field),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.section),
        ) {
            // 已添加小组件：支持按住手柄拖拽重排 + 一键移除
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MaiText(
                        text = stringResource(R.string.home_cards_section_visible),
                        role = MaiTextRole.Label,
                    )
                    if (state.visibleCards.size > 1) {
                        MaiText(
                            text = stringResource(R.string.home_cards_drag_hint),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                    }
                }

                if (state.visibleCards.isEmpty()) {
                    MaiCard(modifier = Modifier.fillMaxWidth()) {
                        MaiText(
                            text = stringResource(R.string.home_cards_empty_visible),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                    }
                } else {
                    MaiReorderableColumn(
                        scopeKey = "home_cards_sheet",
                        items = state.visibleCards,
                        keyOf = { card -> card.id },
                        onReorder = callbacks.onReorderCards,
                        onMoveUp = callbacks.onMoveCardUp,
                        onMoveDown = callbacks.onMoveCardDown,
                    ) { index, card, dragState ->
                        VisibleWidgetReorderRow(
                            card = card,
                            rankNumber = index + 1,
                            isDragging = dragState.isDragging,
                            dragEnabled = dragState.dragEnabled,
                            dragHandleModifier = dragState.dragHandleModifier,
                            onRemove = { callbacks.onRemoveCard(card.id) },
                        )
                    }
                }
            }

            // 未添加小组件：整齐列表卡片，一键添加进入上方排序列表
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                MaiText(
                    text = stringResource(R.string.home_cards_section_hidden),
                    role = MaiTextRole.Label,
                )
                if (state.hiddenCards.isEmpty()) {
                    MaiCard(modifier = Modifier.fillMaxWidth()) {
                        MaiText(
                            text = stringResource(R.string.home_cards_empty_hidden),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                    }
                } else {
                    MaiCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = MaiSpacing.inline / 2),
                    ) {
                        state.hiddenCards.forEachIndexed { index, card ->
                            HiddenWidgetRow(
                                card = card,
                                onAdd = { callbacks.onAddCard(card.id) },
                            )
                            if (index < state.hiddenCards.lastIndex) {
                                MaiDivider(horizontalInset = MaiSpacing.card)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VisibleWidgetReorderRow(
    card: HomeCard,
    rankNumber: Int,
    isDragging: Boolean,
    dragEnabled: Boolean,
    dragHandleModifier: Modifier,
    onRemove: () -> Unit,
) {
    val domain = card.accentDomain
    val accentColor: Color =
        when {
            isDragging -> MaiColor.accent
            domain != null -> MaiColor.domain(domain)
            else -> MaiColor.accent
        }
    val badgeTone: MaiIconBadgeTone =
        if (domain != null) {
            MaiIconBadgeTone.Domain(domain)
        } else {
            MaiIconBadgeTone.Accent
        }

    MaiCard(
        modifier = Modifier.fillMaxWidth(),
        accentColor = accentColor,
        contentPadding = PaddingValues(horizontal = MaiSpacing.card, vertical = MaiSpacing.inline),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = ROW_MIN_HEIGHT_DP.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            Box(
                modifier = Modifier.width(RANK_WIDTH_DP.dp),
                contentAlignment = Alignment.Center,
            ) {
                MaiText(
                    text = rankNumber.toString(),
                    role = MaiTextRole.Number,
                    tone = if (isDragging) MaiTextTone.AccentText else MaiTextTone.Secondary,
                )
            }

            MaiIconBadge(
                icon = card.icon ?: MaiIcons.Domain.statistics,
                size = MaiIconBadgeSize.Small,
                tone = badgeTone,
            )

            MaiText(
                text = stringResource(card.title),
                role = MaiTextRole.Body,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            MaiIconButton(
                icon = MaiIcons.Navigation.close,
                contentDescription = stringResource(R.string.home_cards_action_remove),
                onClick = onRemove,
                size = MaiButtonSize.Small,
                style = MaiButtonStyle.Text,
            )

            if (dragEnabled) {
                MaiDragHandleGrip(modifier = dragHandleModifier)
            }
        }
    }
}

@Composable
private fun HiddenWidgetRow(
    card: HomeCard,
    onAdd: () -> Unit,
) {
    val domain = card.accentDomain
    val badgeTone: MaiIconBadgeTone =
        if (domain != null) {
            MaiIconBadgeTone.Domain(domain)
        } else {
            MaiIconBadgeTone.Neutral
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = MaiSpacing.card, vertical = MaiSpacing.inline),
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MaiIconBadge(
            icon = card.icon ?: MaiIcons.Domain.statistics,
            size = MaiIconBadgeSize.Small,
            tone = badgeTone,
        )
        MaiText(
            text = stringResource(card.title),
            role = MaiTextRole.Body,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        MaiButton(
            text = stringResource(R.string.home_cards_action_add),
            onClick = onAdd,
            style = MaiButtonStyle.Secondary,
            size = MaiButtonSize.Small,
        )
    }
}

private const val ROW_MIN_HEIGHT_DP: Int = 36
private const val RANK_WIDTH_DP: Int = 22
