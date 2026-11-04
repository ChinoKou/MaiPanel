package io.github.chinokou.maipanel.feature.expert.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.AreaDescriptor
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.expert.EndpointCatalog
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.feature.expert.R
import io.github.chinokou.maipanel.feature.expert.domain.ExpertRepository
import io.github.chinokou.maipanel.feature.expert.navigation.expertEntries
import javax.inject.Singleton

/**
 * 专家模式的依赖注入（docs/ARCHITECTURE.md §10.2、§10.3、§11.5）。
 *
 * 条目与功能目录的区域描述都以 multibinding 提供；`SessionController` 由应用级装配提供。
 */
@Module
@InstallIn(SingletonComponent::class)
internal object ExpertModule {
    /** 专家模式的条目。 */
    @Provides
    @IntoSet
    fun entries(): EntryInstaller = EntryInstaller { scope -> scope.expertEntries() }

    /** 功能目录中的专家模式区域。 */
    @Provides
    @IntoSet
    fun area(): AreaDescriptor =
        AreaDescriptor(
            id = "expert",
            group = AreaGroup.Tools,
            title = R.string.expert_area_title,
            icon = MaiIcons.Domain.expert,
            keywords = R.array.expert_area_keywords,
            entry = EndpointCatalog,
        )

    /** 专家模式的领域入口。 */
    @Provides
    @Singleton
    fun expertRepository(sessionController: SessionController): ExpertRepository = ExpertRepository(sessionController = sessionController)
}
