package io.github.chinokou.maipanel.feature.home.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiBadge
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.ui.home.MaiHomeTemplate
import io.github.chinokou.maipanel.core.ui.home.homeCards
import io.github.chinokou.maipanel.core.ui.home.homeGridColumns
import io.github.chinokou.maipanel.feature.home.R
import io.github.chinokou.maipanel.feature.home.ui.HomeTestTags

/** 首页的回调；由 Route 传给无状态的页面。 */
internal class HomeCallbacks(
    val onOpenSettings: () -> Unit,
    val onOpenSearch: () -> Unit,
    val onOpenNotifications: () -> Unit,
    val onOpenModule: (Destination) -> Unit,
    val onOpenCatalog: () -> Unit,
    val onOpenCards: () -> Unit,
    val onOpenProfileSwitcher: () -> Unit,
)

/**
 * 首页（docs/ARCHITECTURE.md §10.2、§11.2）。
 *
 * 顶部行在网格之外；网格里是实例卡、固定抽屉卡、可动小组件与底部的"编辑小组件"入口。抽屉卡由
 * [HomeDrawerCard] 提供，末尾的"更多"格打开"全部应用"页；编辑小组件入口打开浮层面板。
 *
 * @param state 页面状态。
 * @param callbacks 页面回调。
 * @param modifier 修饰符。
 */
@Composable
internal fun HomeScreen(
    state: HomeUiState,
    callbacks: HomeCallbacks,
    modifier: Modifier = Modifier,
) {
    val configuration = LocalConfiguration.current
    val fontScale: Float = LocalDensity.current.fontScale
    val columns: Int = homeGridColumns(widthDp = configuration.screenWidthDp, fontScale = fontScale)
    Box(modifier = modifier.fillMaxSize()) {
        MaiHomeTemplate(
            columns = columns,
            topBar = { HomeTopBar(state = state, callbacks = callbacks) },
            instanceRow = { InstanceCard(state = state, onClick = callbacks.onOpenProfileSwitcher) },
            drawerCard = {
                HomeDrawerCard(
                    modules = state.moduleOrder,
                    columns = columns,
                    onOpenModule = callbacks.onOpenModule,
                    onOpenCatalog = callbacks.onOpenCatalog,
                )
            },
            cards = { homeCards(cards = state.cards) },
            cardEntry = { CardEntry(onClick = callbacks.onOpenCards) },
        )
    }
}

@Composable
private fun HomeTopBar(
    state: HomeUiState,
    callbacks: HomeCallbacks,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MaiIconButton(
            icon = MaiIcons.Navigation.settings,
            contentDescription = stringResource(R.string.home_open_settings),
            onClick = callbacks.onOpenSettings,
            modifier = Modifier.testTag(HomeTestTags.SETTINGS),
        )
        MaiText(
            text = stringResource(R.string.home_title),
            role = MaiTextRole.Title,
            modifier = Modifier.weight(1f),
        )
        MaiIconButton(
            icon = MaiIcons.Action.search,
            contentDescription = stringResource(R.string.home_open_search),
            onClick = callbacks.onOpenSearch,
            modifier = Modifier.testTag(HomeTestTags.SEARCH),
        )
        Box {
            MaiIconButton(
                icon = MaiIcons.Action.notifications,
                contentDescription =
                    stringResource(
                        if (state.hasNoticeBadge) {
                            R.string.home_open_notifications_unread
                        } else {
                            R.string.home_open_notifications
                        },
                    ),
                onClick = callbacks.onOpenNotifications,
                modifier = Modifier.testTag(HomeTestTags.NOTIFICATIONS),
            )
            if (state.hasNoticeBadge) {
                MaiBadge(modifier = Modifier.align(Alignment.TopEnd))
            }
        }
    }
}

@Composable
private fun InstanceCard(
    state: HomeUiState,
    onClick: () -> Unit,
) {
    MaiCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag(HomeTestTags.INSTANCE_ROW),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MaiIcon(ref = MaiIcons.Domain.connection, contentDescription = null)
            Spacer(modifier = Modifier.width(MaiSpacing.inline))
            Column(modifier = Modifier.weight(1f)) {
                MaiText(text = state.instanceName, role = MaiTextRole.Subtitle, maxLines = 1)
                MaiText(
                    text =
                        stringResource(
                            if (state.connection == HomeConnection.Connected) {
                                R.string.home_connection_connected
                            } else {
                                R.string.home_connection_connecting
                            },
                        ),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
            MaiIcon(ref = MaiIcons.Navigation.expand, contentDescription = null)
        }
    }
}

@Composable
private fun CardEntry(onClick: () -> Unit) {
    MaiCard(
        title = stringResource(R.string.home_card_entry_title),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag(HomeTestTags.CARD_ENTRY),
    ) {
        MaiText(
            text = stringResource(R.string.home_card_entry_hint),
            role = MaiTextRole.Body,
            tone = MaiTextTone.Secondary,
        )
    }
}
