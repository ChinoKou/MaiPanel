package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.data.database.MaiPanelDatabase
import java.nio.file.Files
import java.nio.file.Path

/**
 * 供纯 JVM 单元测试构造 [MaiPanelDatabase] 的工厂（docs/ARCHITECTURE.md §8）。
 *
 * - [create] 在临时目录建立文件数据库，完整覆盖 Room 3 + WAL 1 写多读连接池与文件大小统计；
 * - [inMemory] 使用单连接内存数据库，用于无需验证 WAL 与并发的轻量单测。
 */
public object TestMaiPanelDatabase {
    /** 在给定目录内创建与生产模式一致的文件数据库。 */
    public fun create(
        directory: Path,
        fileName: String = MaiPanelDatabase.DEFAULT_FILE_NAME,
        maxReaders: Int = MaiPanelDatabase.DEFAULT_MAX_READERS,
        dispatchers: AppDispatchers = DefaultAppDispatchers,
    ): MaiPanelDatabase =
        MaiPanelDatabase.openFile(
            path = directory.resolve(fileName),
            maxReaders = maxReaders,
            dispatchers = dispatchers,
        )

    /** 在系统临时目录下创建隔离的文件数据库；测试结束后需关闭并清理目录。 */
    public fun createTemp(dispatchers: AppDispatchers = DefaultAppDispatchers): Pair<Path, MaiPanelDatabase> {
        val dir: Path = Files.createTempDirectory("maipanel-test-db-")
        return dir to create(directory = dir, dispatchers = dispatchers)
    }

    /** 创建单连接轻量内存数据库。 */
    public fun inMemory(dispatchers: AppDispatchers = DefaultAppDispatchers): MaiPanelDatabase =
        MaiPanelDatabase.openInMemory(dispatchers = dispatchers)
}
