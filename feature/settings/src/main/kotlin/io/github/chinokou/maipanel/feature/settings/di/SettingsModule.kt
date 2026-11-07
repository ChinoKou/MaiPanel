package io.github.chinokou.maipanel.feature.settings.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkWorkload
import io.github.chinokou.maipanel.feature.settings.navigation.settingsEntries
import io.github.chinokou.maipanel.feature.settings.ui.diagnostics.SettingsBenchmarkWorkload

/**
 * 设置的依赖注入（docs/ARCHITECTURE.md §10.3、§11.5）。
 *
 * 条目以 multibinding 提供；`PreferencesStore`、`LocaleController`、`LockAvailabilityProbe` 与
 * `AppVersion` 由应用级装配提供。
 */
@Module
@InstallIn(SingletonComponent::class)
internal object SettingsModule {
    /** 设置的条目。 */
    @Provides
    @IntoSet
    fun entries(): EntryInstaller = EntryInstaller { scope -> scope.settingsEntries() }

    @Provides
    @IntoSet
    fun benchmarkWorkload(workload: SettingsBenchmarkWorkload): BenchmarkWorkload = workload
}
