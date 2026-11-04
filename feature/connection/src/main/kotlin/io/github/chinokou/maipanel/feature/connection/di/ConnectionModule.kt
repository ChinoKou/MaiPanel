package io.github.chinokou.maipanel.feature.connection.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.data.draft.DraftStore
import io.github.chinokou.maipanel.core.data.profile.ProfileStore
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.network.endpoint.CertificateProbe
import io.github.chinokou.maipanel.core.network.session.BackendSessionFactory
import io.github.chinokou.maipanel.core.session.LocalNetworkGate
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.feature.connection.domain.ConnectionTester
import io.github.chinokou.maipanel.feature.connection.domain.ProfileRepository
import io.github.chinokou.maipanel.feature.connection.domain.TokenRepository
import io.github.chinokou.maipanel.feature.connection.domain.setup.SetupRepository
import io.github.chinokou.maipanel.feature.connection.navigation.connectionEntries
import javax.inject.Singleton

/**
 * 实例连接区域的依赖注入（docs/ARCHITECTURE.md §10.3、§11.5）。
 *
 * 条目以 multibinding 提供；`CertificateProbe` 与 `ConnectionTester` 的绑定只在本模块。其余构造参数
 * （`ProfileStore`、`SessionController`、`BackendSessionFactory`、`Logger`、`AppDispatchers`、
 * `LocalNetworkGate`）由应用级装配提供。
 */
@Module
@InstallIn(SingletonComponent::class)
internal object ConnectionModule {
    /** 实例连接区域的条目。 */
    @Provides
    @IntoSet
    fun entries(): EntryInstaller = EntryInstaller { scope -> scope.connectionEntries() }

    /** 实例档案的领域入口。 */
    @Provides
    @Singleton
    fun profileRepository(
        profileStore: ProfileStore,
        sessionController: SessionController,
        draftStore: DraftStore,
        logger: Logger,
    ): ProfileRepository =
        ProfileRepository(
            profileStore = profileStore,
            sessionController = sessionController,
            draftStore = draftStore,
            logger = logger,
        )

    /** 证书探测。 */
    @Provides
    @Singleton
    fun certificateProbe(
        logger: Logger,
        dispatchers: AppDispatchers,
    ): CertificateProbe = CertificateProbe(logger = logger, dispatchers = dispatchers)

    /** 连接测试。 */
    @Provides
    @Singleton
    fun connectionTester(
        sessionFactory: BackendSessionFactory,
        certificateProbe: CertificateProbe,
        localNetworkGate: LocalNetworkGate,
    ): ConnectionTester =
        ConnectionTester(
            sessionFactory = sessionFactory,
            certificateProbe = certificateProbe,
            localNetworkGate = localNetworkGate,
        )

    /** 首次配置向导的领域入口。 */
    @Provides
    @Singleton
    fun setupRepository(
        sessionController: SessionController,
        profileStore: ProfileStore,
    ): SetupRepository = SetupRepository(sessionController = sessionController, profileStore = profileStore)

    /** 访问令牌管理的领域入口。 */
    @Provides
    @Singleton
    fun tokenRepository(sessionController: SessionController): TokenRepository = TokenRepository(sessionController = sessionController)
}
