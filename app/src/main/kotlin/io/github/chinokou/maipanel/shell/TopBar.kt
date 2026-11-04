package io.github.chinokou.maipanel.shell

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.connection.ConnectionDestination

/**
 * 应用外壳的顶栏（docs/ARCHITECTURE.md §10.2）。
 *
 * 显示当前实例的显示名，提供实例切换入口与全局搜索。实例切换经 `LocalMaiNavigator` 打开
 * `ProfileSwitcher` 底部面板；搜索入口的显示状态由外壳管理，经回调交给这里。
 *
 * @param title 当前实例的显示名。
 * @param onOpenSearch 打开全局搜索。
 * @param modifier 修饰符。
 */
@Composable
internal fun TopBar(
    title: String,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val navigator: MaiNavigator = LocalMaiNavigator.current
    MaiTopBar(
        title = title,
        modifier = modifier,
        actions = {
            MaiIconButton(
                icon = MaiIcons.Action.search,
                contentDescription = stringResource(R.string.shell_search),
                onClick = onOpenSearch,
            )
            MaiIconButton(
                icon = MaiIcons.Domain.connection,
                contentDescription = stringResource(R.string.shell_switch_profile),
                onClick = { navigator.navigate(ConnectionDestination.ProfileSwitcher) },
            )
        },
    )
}
