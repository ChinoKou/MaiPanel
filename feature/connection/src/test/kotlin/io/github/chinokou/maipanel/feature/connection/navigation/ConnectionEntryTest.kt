package io.github.chinokou.maipanel.feature.connection.navigation

import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.navigation.connection.ConnectionDestination
import io.github.chinokou.maipanel.feature.connection.di.ConnectionModule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertTrue

/**
 * 实例连接区域的条目注册（docs/ARCHITECTURE.md §10.3 第 2 条）。
 *
 * 直接调用 `ConnectionModule.entries()` 取得 multibinding 提供的安装器，装到 `EntryProviderScope` 后按
 * 目的地 key 取条目：没有注册的 key 会走 `entryProvider` 的默认兜底并抛出，因此取到条目即说明已注册。
 * `:app` 的 Hilt 组件在后续计划接入，本模块的测试组件会因缺少应用级绑定而无法生成。
 */
@RunWith(AndroidJUnit4::class)
class ConnectionEntryTest {
    private val provider: (NavKey) -> NavEntry<NavKey> =
        entryProvider<NavKey> {
            ConnectionModule.entries().install(this)
        }

    @Test
    fun connectionGateIsRegistered() {
        provider(ConnectionDestination.ConnectionGate)
    }

    @Test
    fun profileListIsRegistered() {
        provider(ConnectionDestination.ProfileList)
    }

    @Test
    fun profileEditorIsRegistered() {
        provider(ConnectionDestination.ProfileEditor("profile-1"))
    }

    @Test
    fun profileSwitcherIsRegisteredAsOverlay() {
        val entry: NavEntry<NavKey> = provider(ConnectionDestination.ProfileSwitcher)

        assertTrue(entry.metadata.isNotEmpty(), "实例切换是底部面板浮层，条目应带浮层 metadata")
    }

    @Test
    fun connectionHistoryIsRegisteredAsOverlay() {
        val entry: NavEntry<NavKey> = provider(ConnectionDestination.ConnectionHistory)

        assertTrue(entry.metadata.isNotEmpty(), "历史连接是底部面板浮层，条目应带浮层 metadata")
    }
}
