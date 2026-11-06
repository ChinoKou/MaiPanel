package io.github.chinokou.maipanel.feature.home.ui.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiSection
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import io.github.chinokou.maipanel.feature.home.R
import io.github.chinokou.maipanel.feature.home.ui.HomeTestTags

/** 编辑小组件面板的回调；由 Route 传给无状态的页面。 */
internal class HomeCardsCallbacks(
    val onDone: () -> Unit,
    val onAddCard: (String) -> Unit,
    val onRemoveCard: (String) -> Unit,
    val onMoveCardUp: (String) -> Unit,
    val onMoveCardDown: (String) -> Unit,
)

/**
 * 编辑小组件面板的内容（docs/ARCHITECTURE.md §10.2、§11.2）。
 *
 * 浮层容器由 `MaiOverlays.bottomSheet()` 的场景提供，内容不再嵌套 `MaiBottomSheet`。两段：已添加的
 * 小组件与可添加的小组件；顺序与显示立即写入，面板不提供跨度选择，也不出现任何应用条目。
 *
 * @param state 面板状态。
 * @param callbacks 面板回调。
 * @param modifier 修饰符。
 */
@Composable
internal fun HomeCardsSheet(
    state: HomeCardsUiState,
    callbacks: HomeCardsCallbacks,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline)
                .testTag(HomeTestTags.CARDS_SHEET),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MaiText(
                text = stringResource(R.string.home_cards_sheet_title),
                role = MaiTextRole.Subtitle,
                modifier = Modifier.weight(1f),
            )
            MaiButton(
                text = stringResource(R.string.home_cards_action_done),
                onClick = callbacks.onDone,
                style = MaiButtonStyle.Text,
            )
        }
        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            MaiSection(title = stringResource(R.string.home_cards_section_visible)) {
                if (state.visibleCards.isEmpty()) {
                    MaiText(
                        text = stringResource(R.string.home_cards_empty_visible),
                        role = MaiTextRole.Body,
                        tone = MaiTextTone.Secondary,
                        modifier = Modifier.padding(horizontal = MaiSpacing.page),
                    )
                }
                state.visibleCards.forEachIndexed { index, card ->
                    VisibleCardRow(
                        card = card,
                        canMoveUp = index > 0,
                        canMoveDown = index < state.visibleCards.lastIndex,
                        onMoveUp = { callbacks.onMoveCardUp(card.id) },
                        onMoveDown = { callbacks.onMoveCardDown(card.id) },
                        onRemove = { callbacks.onRemoveCard(card.id) },
                    )
                }
            }
            MaiSection(title = stringResource(R.string.home_cards_section_hidden)) {
                if (state.hiddenCards.isEmpty()) {
                    MaiText(
                        text = stringResource(R.string.home_cards_empty_hidden),
                        role = MaiTextRole.Body,
                        tone = MaiTextTone.Secondary,
                        modifier = Modifier.padding(horizontal = MaiSpacing.page),
                    )
                }
                state.hiddenCards.forEach { card ->
                    HiddenCardRow(
                        card = card,
                        onAdd = { callbacks.onAddCard(card.id) },
                    )
                }
            }
        }
    }
}

/** 一个已添加的小组件：标题、上移、下移与移除。 */
@Composable
private fun VisibleCardRow(
    card: HomeCard,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.listItem),
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MaiText(
            text = stringResource(card.title),
            role = MaiTextRole.Body,
            modifier = Modifier.weight(1f),
        )
        MaiIconButton(
            icon = MaiIcons.Navigation.collapse,
            contentDescription = stringResource(R.string.home_action_move_up),
            onClick = onMoveUp,
            enabled = canMoveUp,
        )
        MaiIconButton(
            icon = MaiIcons.Navigation.expand,
            contentDescription = stringResource(R.string.home_action_move_down),
            onClick = onMoveDown,
            enabled = canMoveDown,
        )
        MaiButton(
            text = stringResource(R.string.home_cards_action_remove),
            onClick = onRemove,
            style = MaiButtonStyle.Text,
        )
    }
}

/** 一个可添加的小组件：标题与添加。 */
@Composable
private fun HiddenCardRow(
    card: HomeCard,
    onAdd: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.listItem),
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MaiText(
            text = stringResource(card.title),
            role = MaiTextRole.Body,
            modifier = Modifier.weight(1f),
        )
        MaiButton(
            text = stringResource(R.string.home_cards_action_add),
            onClick = onAdd,
            style = MaiButtonStyle.Secondary,
        )
    }
}
