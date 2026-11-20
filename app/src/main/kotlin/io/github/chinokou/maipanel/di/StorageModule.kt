package io.github.chinokou.maipanel.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.data.draft.DataStoreDraftStore
import io.github.chinokou.maipanel.core.data.draft.DraftStore
import io.github.chinokou.maipanel.core.data.history.FileLogHistoryStore
import io.github.chinokou.maipanel.core.data.history.FileProfileHistoryCleanup
import io.github.chinokou.maipanel.core.data.history.HistoryStorageRoot
import io.github.chinokou.maipanel.core.data.history.LogHistoryStore
import io.github.chinokou.maipanel.core.data.history.ProfileHistoryCleanup
import io.github.chinokou.maipanel.core.data.preferences.DataStorePreferencesStore
import io.github.chinokou.maipanel.core.data.preferences.PreferencesStore
import io.github.chinokou.maipanel.core.data.profile.DataStoreProfileStore
import io.github.chinokou.maipanel.core.data.profile.ProfileStore
import io.github.chinokou.maipanel.platform.storage.DataFiles
import javax.inject.Singleton

/**
 * 本机存储的装配（docs/ARCHITECTURE.md §8）。
 *
 * 每个 Store 对应一个 DataStore 文件，文件位置来自 `platform/storage`；Store 与控制器是进程级单例，
 * 进程结束时不显式关闭（DataStore 的 scope 随进程结束）。
 */
@Module
@InstallIn(SingletonComponent::class)
internal object StorageModule {
    /** 实例档案与当前实例。 */
    @Provides
    @Singleton
    fun profileStore(
        @ApplicationContext context: Context,
        dispatchers: AppDispatchers,
        logger: Logger,
    ): ProfileStore = DataStoreProfileStore(file = DataFiles.profiles(context), dispatchers = dispatchers, logger = logger)

    /** 应用设置。 */
    @Provides
    @Singleton
    fun preferencesStore(
        @ApplicationContext context: Context,
        dispatchers: AppDispatchers,
        logger: Logger,
    ): PreferencesStore = DataStorePreferencesStore(file = DataFiles.preferences(context), dispatchers = dispatchers, logger = logger)

    /** 编辑器草稿。 */
    @Provides
    @Singleton
    fun draftStore(
        @ApplicationContext context: Context,
        dispatchers: AppDispatchers,
        logger: Logger,
    ): DraftStore = DataStoreDraftStore(file = DataFiles.drafts(context), dispatchers = dispatchers, logger = logger)

    /** 本机多域历史记录分目录根。 */
    @Provides
    @Singleton
    fun historyStorageRoot(
        @ApplicationContext context: Context,
    ): HistoryStorageRoot = HistoryStorageRoot(baseDir = DataFiles.historyDir(context).toPath())

    /** 本地日志持久化仓库。 */
    @Provides
    @Singleton
    fun logHistoryStore(
        storageRoot: HistoryStorageRoot,
        clock: Clock,
        dispatchers: AppDispatchers,
        logger: Logger,
    ): LogHistoryStore =
        FileLogHistoryStore(
            storageRoot = storageRoot,
            clock = clock,
            dispatchers = dispatchers,
            logger = logger,
        )

    /** 删除实例时触发的本地历史清理器。 */
    @Provides
    @Singleton
    fun profileHistoryCleanup(
        storageRoot: HistoryStorageRoot,
        logHistoryStore: LogHistoryStore,
    ): ProfileHistoryCleanup = FileProfileHistoryCleanup(storageRoot = storageRoot, logHistoryStore = logHistoryStore)
}
