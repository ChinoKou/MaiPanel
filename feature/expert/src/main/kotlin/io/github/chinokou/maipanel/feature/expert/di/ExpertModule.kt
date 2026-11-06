package io.github.chinokou.maipanel.feature.expert.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.expert.EndpointCatalog
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.feature.expert.R
import io.github.chinokou.maipanel.feature.expert.domain.ExpertRepository
import io.github.chinokou.maipanel.feature.expert.navigation.expertEntries
import javax.inject.Singleton

/**
 * 专家模式的依赖注入（docs/ARCHITECTURE.md §10.2、§10.3、§11.5）。
 *
 * 条目与模块描述都以 multibinding 提供；`SessionController` 由应用级装配提供。专家模式没有独立的
 * 底栏页面，因此 `mountable = false`。
 */
@Module
@InstallIn(SingletonComponent::class)
internal object ExpertModule {
    /** 专家模式的条目。 */
    @Provides
    @IntoSet
    fun entries(): EntryInstaller = EntryInstaller { scope -> scope.expertEntries() }

    /** "全部应用"页中的专家模式模块。 */
    @Provides
    @IntoSet
    fun module(): ModuleDescriptor =
        ModuleDescriptor(
            id = "expert",
            group = AreaGroup.Tools,
            title = R.string.expert_area_title,
            shortTitle = R.string.expert_area_short_title,
            icon = MaiIcons.Domain.expert,
            keywords = R.array.expert_area_keywords,
            entry = EndpointCatalog,
            mountable = false,
        )

    /** 专家模式的领域入口。 */
    @Provides
    @Singleton
    fun expertRepository(sessionController: SessionController): ExpertRepository = ExpertRepository(sessionController = sessionController)
}
