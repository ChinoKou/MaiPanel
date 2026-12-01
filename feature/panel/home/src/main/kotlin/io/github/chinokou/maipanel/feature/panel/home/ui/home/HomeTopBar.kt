package io.github.chinokou.maipanel.feature.panel.home.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiBadge
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.LocalAppMenuTriggerFocus
import io.github.chinokou.maipanel.feature.panel.home.R
import io.github.chinokou.maipanel.feature.panel.home.ui.HomeTestTags

/**
 * 首页顶部栏（docs/ARCHITECTURE.md §10.2）。
 *
 * 直接复用设计系统 [MaiTopBar]；处于隧道桥接模式时，在标题右侧渲染紧凑 EasyTier 状态胶囊，
 * 点击可弹出完整的 EasyTier 网络与 NAT 拓扑详情。
 */
@Composable
internal fun HomeTopBar(
    state: HomeUiState,
    onOpenMenu: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenBridgeDialog: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val triggerFocus = LocalAppMenuTriggerFocus.current
    val bridgeTunnel: HomeBridgeTunnelUi? = state.bridgeTunnel
    MaiTopBar(
        title = stringResource(R.string.home_title),
        modifier = modifier,
        titleSuffix =
            bridgeTunnel?.let { tunnel ->
                {
                    EasyTierTopBarPill(
                        tunnel = tunnel,
                        onClick = onOpenBridgeDialog,
                    )
                }
            },
        leading = {
            MaiIconButton(
                icon = MaiIcons.Navigation.menu,
                contentDescription = stringResource(R.string.home_open_menu),
                onClick = onOpenMenu,
                modifier =
                    Modifier
                        .testTag(HomeTestTags.MENU)
                        .then(triggerFocus?.let { focus -> Modifier.focusRequester(focus) } ?: Modifier),
            )
        },
        actions = {
            MaiIconButton(
                icon = MaiIcons.Action.search,
                contentDescription = stringResource(R.string.home_open_search),
                onClick = onOpenSearch,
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
                    onClick = onOpenNotifications,
                    modifier = Modifier.testTag(HomeTestTags.NOTIFICATIONS),
                )
                if (state.hasNoticeBadge) {
                    MaiBadge(modifier = Modifier.align(Alignment.TopEnd))
                }
            }
        },
    )
}
