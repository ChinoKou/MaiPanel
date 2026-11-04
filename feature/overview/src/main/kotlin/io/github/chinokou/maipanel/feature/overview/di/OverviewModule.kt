package io.github.chinokou.maipanel.feature.overview.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import dagger.multibindings.Multibinds
import io.github.chinokou.maipanel.core.navigation.AreaDescriptor
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.feature.overview.domain.OverviewRepository
import io.github.chinokou.maipanel.feature.overview.navigation.overviewEntries
import javax.inject.Singleton

/**
 * 概览的依赖注入（docs/ARCHITECTURE.md §10.3、§11.5）。
 *
 * 条目以 multibinding 提供；`PreferencesStore`、`SessionController` 与 `AreaDescriptor` 集合由应用级
 * 装配提供。
 */
@Module
@InstallIn(SingletonComponent::class)
internal object OverviewModule {
    /** 概览的条目。 */
    @Provides
    @IntoSet
    fun entries(): EntryInstaller = EntryInstaller { scope -> scope.overviewEntries() }

    /** 概览的领域入口。 */
    @Provides
    @Singleton
    fun overviewRepository(sessionController: SessionController): OverviewRepository =
        OverviewRepository(sessionController = sessionController)
}

/**
 * 功能目录条目的多绑定声明。
 *
 * 当前还没有能力区域；这条声明让空的 `AreaDescriptor` 集合可以被注入，各能力区域建成后由自己的
 * 模块以 `@IntoSet` 提供条目。
 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class OverviewBindings {
    /** 功能目录条目集合。 */
    @Multibinds
    abstract fun areaDescriptors(): Set<AreaDescriptor>
}
