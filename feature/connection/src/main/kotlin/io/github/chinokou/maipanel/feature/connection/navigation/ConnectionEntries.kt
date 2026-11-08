package io.github.chinokou.maipanel.feature.connection.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiOverlays
import io.github.chinokou.maipanel.core.navigation.connection.ConnectionDestination
import io.github.chinokou.maipanel.core.navigation.destination
import io.github.chinokou.maipanel.feature.connection.ui.editor.ProfileEditorRoute
import io.github.chinokou.maipanel.feature.connection.ui.gate.ConnectionGateRoute
import io.github.chinokou.maipanel.feature.connection.ui.profiles.ProfileListRoute
import io.github.chinokou.maipanel.feature.connection.ui.switcher.ProfileSwitcherRoute

/**
 * 实例连接区域的条目注册（docs/ARCHITECTURE.md §10.3 第 2 条）。
 *
 * 导航器只在条目内容中读取，以回调参数交给 Route；实例切换是底部面板浮层，必须压在普通条目之上。
 * 实例编辑页的 reset 成功后回到连接根页面，由会话状态显示配置向导。
 */
internal fun EntryProviderScope<NavKey>.connectionEntries() {
    destination<ConnectionDestination.ConnectionGate> {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        ConnectionGateRoute(
            onOpenProfileEditor = { profileId: String? ->
                navigator.navigate(ConnectionDestination.ProfileEditor(profileId))
            },
            onOpenProfileList = { navigator.navigate(ConnectionDestination.ProfileList) },
            onOpenProfileSwitcher = { navigator.navigate(ConnectionDestination.ProfileSwitcher) },
        )
    }
    destination<ConnectionDestination.ProfileList> {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        ProfileListRoute(
            onAddProfile = { navigator.navigate(ConnectionDestination.ProfileEditor(null)) },
            onEditProfile = { profileId: String ->
                navigator.navigate(ConnectionDestination.ProfileEditor(profileId))
            },
        )
    }
    destination<ConnectionDestination.ProfileEditor> { key: ConnectionDestination.ProfileEditor ->
        val navigator: MaiNavigator = LocalMaiNavigator.current
        ProfileEditorRoute(
            destination = key,
            onDone = { navigator.goBack() },
            onEnterSetupWizard = { navigator.popToStart() },
        )
    }
    destination<ConnectionDestination.ProfileSwitcher>(metadata = MaiOverlays.bottomSheet()) {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        ProfileSwitcherRoute(
            onClose = { navigator.goBack() },
            onAddProfile = { navigator.navigate(ConnectionDestination.ProfileEditor(null)) },
            onManageProfiles = { navigator.navigate(ConnectionDestination.ProfileList) },
        )
    }
}
