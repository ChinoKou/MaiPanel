package io.github.chinokou.maipanel.feature.home.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiBadge
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.LocalAppMenuTriggerFocus
import io.github.chinokou.maipanel.feature.home.R
import io.github.chinokou.maipanel.feature.home.ui.HomeTestTags

/**
 * 首页顶部行（docs/ARCHITECTURE.md §10.2）。
 *
 * 左侧三横线打开应用菜单，右侧是搜索与通知两个入口；通知入口带未读角标。顶部行在网格之外，不随首页
 * 内容滚动。应用设置、实例管理与关于在菜单里，顶部行不再重复设置入口。
 *
 * @param state 首页状态，决定通知角标。
 * @param onOpenMenu 打开应用菜单。
 * @param onOpenSearch 打开全局搜索。
 * @param onOpenNotifications 打开通知页。
 * @param modifier 修饰符。
 */
@Composable
internal fun HomeTopBar(
    state: HomeUiState,
    onOpenMenu: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MaiIconButton(
            icon = MaiIcons.Navigation.menu,
            contentDescription = stringResource(R.string.home_open_menu),
            onClick = onOpenMenu,
            modifier =
                Modifier
                    .testTag(HomeTestTags.MENU)
                    .then(LocalAppMenuTriggerFocus.current?.let { focus -> Modifier.focusRequester(focus) } ?: Modifier),
        )
        MaiText(
            text = stringResource(R.string.home_title),
            role = MaiTextRole.Title,
            modifier = Modifier.weight(1f),
        )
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
    }
}
