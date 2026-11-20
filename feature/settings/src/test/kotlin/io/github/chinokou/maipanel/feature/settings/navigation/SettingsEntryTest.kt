package io.github.chinokou.maipanel.feature.settings.navigation

import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.navigation.settings.About
import io.github.chinokou.maipanel.core.navigation.settings.AppLockSettings
import io.github.chinokou.maipanel.core.navigation.settings.AppearanceSettings
import io.github.chinokou.maipanel.core.navigation.settings.Benchmarks
import io.github.chinokou.maipanel.core.navigation.settings.DeveloperTools
import io.github.chinokou.maipanel.core.navigation.settings.LanguageSettings
import io.github.chinokou.maipanel.core.navigation.settings.License
import io.github.chinokou.maipanel.core.navigation.settings.LicenseText
import io.github.chinokou.maipanel.core.navigation.settings.RealtimeSettings
import io.github.chinokou.maipanel.core.navigation.settings.Settings
import io.github.chinokou.maipanel.feature.settings.di.SettingsModule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertTrue

/**
 * 设置的条目注册（docs/ARCHITECTURE.md §10.3 第 2 条）。
 *
 * 直接调用 `SettingsModule.entries()` 取得 multibinding 提供的安装器，按目的地 key 取条目：
 * 没有注册的 key 会走 `entryProvider` 的默认兜底并抛出，因此取到条目即说明已注册。四个条目都要求
 * `EntryMetadata.None`（空 map）。条目内容的 Route 需要应用级 Hilt 绑定，页面行为由
 * `SettingsScreenTest` 与 `LicenseScreenTest` 覆盖。
 */
@RunWith(AndroidJUnit4::class)
class SettingsEntryTest {
    private val provider: (NavKey) -> NavEntry<NavKey> =
        entryProvider<NavKey> {
            SettingsModule.entries().install(this)
        }

    @Test
    fun settingsIsRegisteredWithoutPaneMetadata() {
        val entry: NavEntry<NavKey> = provider(Settings)

        assertTrue(entry.metadata.isEmpty(), "设置是普通条目，不带窗格或浮层 metadata")
    }

    @Test
    fun settingsSubPagesAreRegistered() {
        assertTrue(provider(AppearanceSettings).metadata.isEmpty())
        assertTrue(provider(LanguageSettings).metadata.isEmpty())
        assertTrue(provider(AppLockSettings).metadata.isEmpty())
        assertTrue(provider(RealtimeSettings).metadata.isEmpty())
    }

    @Test
    fun developerToolsAndBenchmarksAreRegistered() {
        assertTrue(provider(DeveloperTools).metadata.isEmpty())
        assertTrue(provider(Benchmarks).metadata.isEmpty())
    }

    @Test
    fun aboutIsRegisteredWithoutPaneMetadata() {
        val entry: NavEntry<NavKey> = provider(About)

        assertTrue(entry.metadata.isEmpty(), "关于是普通条目，不带窗格或浮层 metadata")
    }

    @Test
    fun licenseIsRegisteredWithoutPaneMetadata() {
        val entry: NavEntry<NavKey> = provider(License)

        assertTrue(entry.metadata.isEmpty(), "开源许可是普通条目，不带窗格或浮层 metadata")
    }

    @Test
    fun licenseTextIsRegisteredWithoutPaneMetadata() {
        val entry: NavEntry<NavKey> = provider(LicenseText(textAsset = "licenses/apache-2.0.txt"))

        assertTrue(entry.metadata.isEmpty(), "许可全文是普通条目，不带窗格或浮层 metadata")
    }
}
