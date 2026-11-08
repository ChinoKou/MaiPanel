package io.github.chinokou.maipanel.feature.expert.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.feature.expert.domain.ExpertRepository
import io.github.chinokou.maipanel.feature.expert.navigation.expertEntries
import javax.inject.Singleton

/**
 * 专家模式的依赖注入（docs/ARCHITECTURE.md §10.2、§10.3、§11.5）。
 *
 * 端点目录与请求编辑器由开发者工具页进入，不注册模块、不出现在导航与"全部应用"里；条目仍以
 * multibinding 提供，`SessionController` 由应用级装配提供。
 */
@Module
@InstallIn(SingletonComponent::class)
internal object ExpertModule {
    /** 端点目录与请求编辑器的条目。 */
    @Provides
    @IntoSet
    fun entries(): EntryInstaller = EntryInstaller { scope -> scope.expertEntries() }

    /** 专家模式的领域入口。 */
    @Provides
    @Singleton
    fun expertRepository(sessionController: SessionController): ExpertRepository = ExpertRepository(sessionController = sessionController)
}
