package io.github.chinokou.maipanel.feature.system.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import io.github.chinokou.maipanel.feature.system.R
import io.github.chinokou.maipanel.feature.system.domain.SystemStorageRepository
import io.github.chinokou.maipanel.feature.system.ui.cards.storagePresentation
import javax.inject.Singleton

/** 系统领域的依赖注入；存储卡以 multibinding 加入首页注册表（docs/ARCHITECTURE.md §11.2）。 */
@Module
@InstallIn(SingletonComponent::class)
internal object SystemModule {
    /** 服务端存储仓库。 */
    @Provides
    @Singleton
    fun systemStorageRepository(sessionController: SessionController): SystemStorageRepository =
        SystemStorageRepository(sessionController = sessionController)

    /** 服务端存储卡。 */
    @Provides
    @IntoSet
    fun storageCard(): HomeCard =
        HomeCard(
            id = "server-storage",
            title = R.string.system_card_storage_title,
            icon = null,
            defaultOrder = 30,
            defaultVisible = true,
            prepare = { scope -> storagePresentation(scope) },
        )
}
