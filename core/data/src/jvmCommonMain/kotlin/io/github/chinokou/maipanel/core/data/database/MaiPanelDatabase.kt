package io.github.chinokou.maipanel.core.data.database

import androidx.room3.RoomDatabase
import androidx.room3.executeSQL
import androidx.room3.migration.Migration
import androidx.room3.useReaderConnection
import androidx.room3.useWriterConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogEntity
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogEntry
import io.github.chinokou.maipanel.core.data.panel.settings.DefaultUpdateMirrors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 为 [BundledSQLiteDriver] 打开的每条底层连接统一配置外键约束与忙等待超时，确保连接池内
 * 全部读写连接始终开启 `PRAGMA foreign_keys = ON`。
 */
private class ConfiguredBundledSQLiteDriver(
    private val delegate: BundledSQLiteDriver = BundledSQLiteDriver(),
    private val busyTimeoutMillis: Int = DEFAULT_BUSY_TIMEOUT_MILLIS,
) : SQLiteDriver by delegate {
    override fun open(fileName: String): SQLiteConnection {
        val connection: SQLiteConnection = delegate.open(fileName)
        try {
            connection.execSQL("PRAGMA foreign_keys = ON")
            connection.execSQL("PRAGMA busy_timeout = $busyTimeoutMillis")
            connection.execSQL("PRAGMA temp_store = MEMORY")
        } catch (error: Throwable) {
            runCatching { connection.close() }
            throw error
        }
        return connection
    }

    private companion object {
        const val DEFAULT_BUSY_TIMEOUT_MILLIS: Int = 5_000
    }
}

/**
 * MaiPanel 统一本地 SQLite 数据库句柄（docs/ARCHITECTURE.md §8）。
 *
 * 底层由 AndroidX Room 3 与 `BundledSQLiteDriver` 托管 WAL 读写连接池、Schema 校验、
 * 顺序迁移链与 `InvalidationTracker` 响应式通知；对外屏蔽 Room 类型，仅暴露数据库生命周期、
 * 体积统计、空间整理（`VACUUM`）与版本号查询。
 */
public class MaiPanelDatabase private constructor(
    private val databasePath: Path?,
    internal val room: MaiPanelRoomDatabase,
    private val schemaReady: AtomicBoolean,
) : AutoCloseable {
    private val closed: AtomicBoolean = AtomicBoolean(false)
    private val mutableCrashWriteRevision: MutableStateFlow<Long> = MutableStateFlow(0L)

    /** 崩溃旁路短连接写入成功时递增，用于通知面板日志订阅方刷新。 */
    internal val crashWriteRevision: StateFlow<Long> = mutableCrashWriteRevision.asStateFlow()

    /** 读取当前数据库文件头的 Schema 版本号（`PRAGMA user_version`）。 */
    public suspend fun schemaVersion(): Int =
        room.useReaderConnection { transactor ->
            transactor.usePrepared("PRAGMA user_version") { stmt ->
                check(stmt.step()) { "无法读取数据库 user_version" }
                stmt.getLong(0).toInt()
            }
        }

    /** 计算数据库文件总字节数（包含 `-wal` 与 `-shm` 伴随文件）；内存模式返回 0。 */
    public fun databaseSizeBytes(): Long {
        val path: Path = databasePath ?: return 0L
        val parent: Path? = path.parent
        val baseName: String = path.fileName.toString()
        val files: List<Path> =
            if (parent != null) {
                listOf(
                    path,
                    parent.resolve("$baseName-wal"),
                    parent.resolve("$baseName-shm"),
                )
            } else {
                listOf(path)
            }
        return files.sumOf { candidate ->
            if (Files.isRegularFile(candidate)) Files.size(candidate) else 0L
        }
    }

    /** 截断 WAL 日志并执行 `VACUUM` 回收物理存储空间。 */
    public suspend fun vacuum() {
        check(!closed.get()) { "数据库已经关闭" }
        room.useWriterConnection { transactor ->
            if (databasePath != null) {
                transactor.executeSQL("PRAGMA wal_checkpoint(TRUNCATE)")
                transactor.executeSQL("VACUUM")
                transactor.executeSQL("PRAGMA wal_checkpoint(TRUNCATE)")
            } else {
                transactor.executeSQL("VACUUM")
            }
        }
    }

    /**
     * 专供未捕获异常崩溃回调使用的短超时同步写入入口。
     *
     * 文件模式下通过独立短连接设置 `PRAGMA busy_timeout = timeoutMillis` 并执行 `BEGIN IMMEDIATE`
     * 写入 `panel_logs_entries`，若写锁在超时窗口内被其他事务占用则立即放弃并返回 false，
     * 绝不阻塞进程退出。
     */
    internal fun tryInsertCrashBlocking(
        entry: PanelLogEntry,
        timeoutMillis: Long = DEFAULT_CRASH_LOCK_TIMEOUT_MILLIS,
    ): Boolean {
        if (closed.get()) return false
        val safeTimeout: Long = timeoutMillis.coerceAtLeast(1L)
        val path: Path? = databasePath
        if (path == null || !schemaReady.get()) {
            val written: Boolean =
                runCatching {
                    runBlocking {
                        withTimeoutOrNull(safeTimeout) {
                            room.panelLogDao().insertAll(listOf(PanelLogEntity.fromEntry(entry)))
                            true
                        } ?: false
                    }
                }.getOrDefault(false)
            if (written) {
                mutableCrashWriteRevision.update { current -> current + 1L }
            }
            return written
        }
        val written: Boolean =
            runCatching {
                BundledSQLiteDriver().open(path.toAbsolutePath().toString()).use { connection ->
                    connection.execSQL("PRAGMA busy_timeout = $safeTimeout")
                    connection.execSQL("PRAGMA foreign_keys = ON")
                    connection.execSQL("BEGIN IMMEDIATE")
                    try {
                        connection
                            .prepare(
                                """
                                INSERT INTO ${DatabaseTables.PANEL_LOGS_ENTRIES}
                                    (entry_id, level, timestamp_ms, message, app_version, stack_trace, is_crash)
                                VALUES (?, ?, ?, ?, ?, ?, ?)
                                """.trimIndent(),
                            ).use { stmt ->
                                stmt.bindText(1, entry.id)
                                stmt.bindText(2, entry.level)
                                stmt.bindLong(3, entry.timestampEpochMillis)
                                stmt.bindText(4, entry.message)
                                stmt.bindText(5, entry.appVersion)
                                stmt.bindText(6, entry.stackTrace)
                                stmt.bindLong(7, if (entry.isCrash) 1L else 0L)
                                stmt.step()
                            }
                        connection.execSQL("COMMIT")
                    } catch (error: Throwable) {
                        runCatching { connection.execSQL("ROLLBACK") }
                        throw error
                    }
                }
                true
            }.getOrDefault(false)
        if (written) {
            mutableCrashWriteRevision.update { current -> current + 1L }
        }
        return written
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) {
            return
        }
        room.close()
    }

    public companion object {
        public const val DEFAULT_FILE_NAME: String = "maipanel.db"
        public const val DEFAULT_MAX_READERS: Int = 4
        internal const val DEFAULT_CRASH_LOCK_TIMEOUT_MILLIS: Long = 200L

        /** 打开持久化文件数据库（生产环境与并发/迁移测试使用）。 */
        public fun openFile(
            path: Path,
            maxReaders: Int = DEFAULT_MAX_READERS,
            dispatchers: AppDispatchers = DefaultAppDispatchers,
        ): MaiPanelDatabase {
            require(maxReaders >= 1) { "只读连接池上限至少为 1，收到 $maxReaders" }
            path.parent?.let { parent -> Files.createDirectories(parent) }
            MaiPanelMigrations.validateChain()
            val schemaReady = AtomicBoolean(false)
            val roomDb: MaiPanelRoomDatabase =
                buildRoomDatabase(
                    path = path,
                    maxReaders = maxReaders,
                    dispatchers = dispatchers,
                    migrations = MaiPanelMigrations.ALL_MIGRATIONS,
                    schemaReady = schemaReady,
                )
            return MaiPanelDatabase(databasePath = path, room = roomDb, schemaReady = schemaReady)
        }

        /** 打开单连接内存数据库（用于轻量纯 JVM 单测）。 */
        public fun openInMemory(dispatchers: AppDispatchers = DefaultAppDispatchers): MaiPanelDatabase {
            MaiPanelMigrations.validateChain()
            val schemaReady = AtomicBoolean(false)
            val roomDb: MaiPanelRoomDatabase =
                buildRoomDatabase(
                    path = null,
                    maxReaders = 1,
                    dispatchers = dispatchers,
                    migrations = MaiPanelMigrations.ALL_MIGRATIONS,
                    schemaReady = schemaReady,
                )
            return MaiPanelDatabase(databasePath = null, room = roomDb, schemaReady = schemaReady)
        }

        private fun buildRoomDatabase(
            path: Path?,
            maxReaders: Int,
            dispatchers: AppDispatchers,
            migrations: List<Migration>,
            schemaReady: AtomicBoolean,
        ): MaiPanelRoomDatabase {
            val builder: RoomDatabase.Builder<MaiPanelRoomDatabase> =
                createRoomDatabaseBuilder(path)
                    .setDriver(ConfiguredBundledSQLiteDriver())
                    .setQueryCoroutineContext(dispatchers.io)
                    .addCallback(DatabaseLifecycleCallback(schemaReady))
            if (path != null) {
                builder
                    .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                    .setMultipleConnectionPool(maxNumOfReaders = maxReaders, maxNumOfWriters = 1)
            } else {
                builder.setSingleConnectionPool()
            }
            if (migrations.isNotEmpty()) {
                builder.addMigrations(*migrations.toTypedArray())
            }
            return builder.build()
        }

        /** 首次建库时写入单行设置表与配置表的默认行，并在数据库打开后标记 Schema 已就绪。 */
        private class DatabaseLifecycleCallback(
            private val schemaReady: AtomicBoolean,
        ) : RoomDatabase.Callback() {
            override suspend fun onCreate(connection: SQLiteConnection) {
                connection.execSQL(
                    "INSERT OR IGNORE INTO ${DatabaseTables.PANEL_SETTINGS_GENERAL} (singleton_id) VALUES (1)",
                )
                connection.execSQL(
                    "INSERT OR IGNORE INTO ${DatabaseTables.PANEL_HOME_LAYOUT} (singleton_id) VALUES (1)",
                )
                connection.execSQL(
                    "INSERT OR IGNORE INTO ${DatabaseTables.PANEL_LOGS_CONFIG} (singleton_id) VALUES (1)",
                )
                connection.execSQL(
                    "INSERT OR IGNORE INTO ${DatabaseTables.APP_LOGS_CONFIG} (singleton_id) VALUES (1)",
                )
                connection.execSQL(
                    "INSERT OR IGNORE INTO ${DatabaseTables.APP_CHAT_CONFIG} (singleton_id) VALUES (1)",
                )
                connection.execSQL(
                    "INSERT OR IGNORE INTO ${DatabaseTables.APP_REASONING_CONFIG} (singleton_id) VALUES (1)",
                )
                connection.execSQL(
                    "INSERT OR IGNORE INTO ${DatabaseTables.APP_LEARNING_CONFIG} (singleton_id) VALUES (1)",
                )
                connection.execSQL(
                    "INSERT OR IGNORE INTO ${DatabaseTables.APP_MEMORY_CONFIG} (singleton_id) VALUES (1)",
                )
                DefaultUpdateMirrors.seedInto(connection)
            }

            override suspend fun onOpen(connection: SQLiteConnection) {
                schemaReady.set(true)
            }
        }
    }
}
