package io.github.chinokou.maipanel.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.platform.AppVersion
import io.github.chinokou.maipanel.core.common.platform.BackgroundKeepAliveController
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileStore
import io.github.chinokou.maipanel.core.data.panel.settings.PreferencesStore
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.core.network.bridge.BridgeKeyStore
import io.github.chinokou.maipanel.core.network.bridge.BridgePairingClient
import io.github.chinokou.maipanel.core.network.bridge.BridgeTunnelEngine
import io.github.chinokou.maipanel.core.network.bridge.BridgeTunnelManager
import io.github.chinokou.maipanel.core.network.session.BackendSessionFactory
import io.github.chinokou.maipanel.core.network.session.IssuedSecretSink
import io.github.chinokou.maipanel.core.network.session.SecretProvider
import io.github.chinokou.maipanel.core.session.LocalNetworkGate
import io.github.chinokou.maipanel.core.session.RealtimeCoordinator
import io.github.chinokou.maipanel.core.session.SessionBackgroundCollector
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.session.SessionCredentialCache
import io.github.chinokou.maipanel.platform.bridge.AndroidBridgeKeyStore
import io.github.chinokou.maipanel.platform.bridge.EasyTierBridgeTunnelEngine
import io.github.chinokou.maipanel.platform.network.AndroidLocalNetworkGate
import javax.inject.Singleton

/**
 * 会话与凭证的装配（docs/ARCHITECTURE.md §6.1、§9.1）。
 *
 * `SessionCredentialCache` 只有一个实例，同时作为 `BackendSessionFactory` 的 [SecretProvider] 与
 * [IssuedSecretSink] 以及 `SessionController` 的缓存：三者因此引用同一份凭证。
 * 实例连接自己的 `CertificateProbe` 与 `ConnectionTester` 由 `feature:connection` 的模块绑定。
 */
@Module
@InstallIn(SingletonComponent::class)
internal object SessionModule {
    /** 凭证的内存缓存；工厂与控制器共用。 */
    @Provides
    @Singleton
    fun credentialCache(): SessionCredentialCache = SessionCredentialCache()

    /** 请求管线的凭证来源；与缓存是同一个实例。 */
    @Provides
    @Singleton
    fun secretProvider(credentialCache: SessionCredentialCache): SecretProvider = credentialCache

    /** 签发凭证的接收方；与缓存是同一个实例。 */
    @Provides
    @Singleton
    fun issuedSecretSink(credentialCache: SessionCredentialCache): IssuedSecretSink = credentialCache

    /** 远程接入桥隧道引擎。 */
    @Provides
    @Singleton
    fun bridgeTunnelEngine(logger: Logger): BridgeTunnelEngine = EasyTierBridgeTunnelEngine(logger = logger)

    /** 远程接入桥隧道管理器。 */
    @Provides
    @Singleton
    fun bridgeTunnelManager(
        engine: BridgeTunnelEngine,
        logger: Logger,
        dispatchers: AppDispatchers,
    ): BridgeTunnelManager =
        BridgeTunnelManager(
            engine = engine,
            logger = logger,
            dispatchers = dispatchers,
        )

    /** 远程接入桥设备密钥存储。 */
    @Provides
    @Singleton
    fun bridgeKeyStore(): BridgeKeyStore = AndroidBridgeKeyStore()

    /** 远程接入桥设备配对客户端。 */
    @Provides
    @Singleton
    fun bridgePairingClient(
        tunnelManager: BridgeTunnelManager,
        keyStore: BridgeKeyStore,
        appVersion: AppVersion,
        clock: Clock,
        logger: Logger,
        dispatchers: AppDispatchers,
    ): BridgePairingClient =
        BridgePairingClient(
            tunnelManager = tunnelManager,
            keyStore = keyStore,
            userAgent = "MaiPanel/${appVersion.name}",
            clock = clock,
            logger = logger,
            dispatchers = dispatchers,
        )

    /** 会话工厂；User-Agent 为 `MaiPanel/<应用版本>`（docs/ARCHITECTURE.md §6.4 第 2 条）。 */
    @Provides
    @Singleton
    fun backendSessionFactory(
        logger: Logger,
        clock: Clock,
        authEvents: AuthEvents,
        appVersion: AppVersion,
        secretProvider: SecretProvider,
        issuedSecretSink: IssuedSecretSink,
        dispatchers: AppDispatchers,
        bridgeTunnelManager: BridgeTunnelManager,
        bridgeKeyStore: BridgeKeyStore,
    ): BackendSessionFactory =
        BackendSessionFactory(
            logger = logger,
            clock = clock,
            authEvents = authEvents,
            userAgent = "MaiPanel/${appVersion.name}",
            secretProvider = secretProvider,
            issuedSecretSink = issuedSecretSink,
            dispatchers = dispatchers,
            bridgeTunnelManager = bridgeTunnelManager,
            bridgeKeyStore = bridgeKeyStore,
        )

    /** 本地网络授权门禁。 */
    @Provides
    @Singleton
    fun localNetworkGate(
        @ApplicationContext context: Context,
        dispatchers: AppDispatchers,
        logger: Logger,
    ): LocalNetworkGate = AndroidLocalNetworkGate(context = context, dispatchers = dispatchers, logger = logger)

    /** 会话状态机；唯一的活动会话持有者。 */
    @Provides
    @Singleton
    fun sessionController(
        profileStore: ProfileStore,
        credentialCache: SessionCredentialCache,
        sessionFactory: BackendSessionFactory,
        authEvents: AuthEvents,
        localNetworkGate: LocalNetworkGate,
        dispatchers: AppDispatchers,
        logger: Logger,
        clock: Clock,
        bridgeKeyStore: BridgeKeyStore,
    ): SessionController =
        SessionController(
            profileStore = profileStore,
            credentialCache = credentialCache,
            sessionFactory = sessionFactory,
            authEvents = authEvents,
            localNetworkGate = localNetworkGate,
            dispatchers = dispatchers,
            logger = logger,
            clock = clock,
            bridgeKeyStore = bridgeKeyStore,
        )

    /** 统一实时连接与后台保活协调器。 */
    @Provides
    @Singleton
    fun realtimeCoordinator(
        sessionController: SessionController,
        preferencesStore: PreferencesStore,
        backgroundKeepAliveController: BackgroundKeepAliveController,
        dispatchers: AppDispatchers,
        logger: Logger,
        collectors: Set<@JvmSuppressWildcards SessionBackgroundCollector>,
    ): RealtimeCoordinator =
        RealtimeCoordinator(
            sessionController = sessionController,
            preferencesStore = preferencesStore,
            backgroundKeepAliveController = backgroundKeepAliveController,
            dispatchers = dispatchers,
            logger = logger,
            collectors = collectors,
        )
}

/** 声明后台采集器多重绑定集合，允许空集起步。 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class SessionCollectorMultibindingsModule {
    @Multibinds
    abstract fun sessionBackgroundCollectors(): Set<SessionBackgroundCollector>
}
